package com.bydmate.app.fork.library

import com.bydmate.app.data.automation.RuleParseResult
import com.bydmate.app.data.automation.RuleShare
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.fork.automation.YAMUSIC_CAR_PACKAGE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.io.path.createTempDirectory

/** The repository's `scenarios/` folder is a valid library, and the check and the source behave. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ScenarioLibraryTest {
    private val root = File("../scenarios")
    private val langs = listOf("ru", "en", "zh", "pt", "pl", "be", "es")

    private fun index(): LibraryIndex =
        (ScenarioLibrary.parse(File(root, "index.json").readText()) as ScenarioLibrary.Parsed.Ok).index

    @Test fun `the index lists every file, ids are unique, all texts in seven languages`() {
        val items = index().groups.flatMap { it.items }
        assertEquals(items.size, items.map { it.id }.toSet().size)
        val onDisk = root.walkTopDown().filter { it.isFile && it.name.endsWith(".json") && it.name != "index.json" }
            .map { it.relativeTo(root).path }.toSet()
        assertEquals(onDisk, items.map { it.file }.toSet())
        index().groups.forEach { g -> langs.forEach { assertTrue("${g.id} title $it", !g.title.byLang[it].isNullOrBlank()) } }
        items.forEach { i ->
            langs.forEach { l ->
                assertTrue("${i.id} title $l", !i.title.byLang[l].isNullOrBlank())
                assertTrue("${i.id} description $l", !i.description.byLang[l].isNullOrBlank())
            }
        }
    }

    @Test fun `every scenario imports through the share format`() {
        index().groups.flatMap { it.items }.forEach { i ->
            val r = RuleShare.parse(File(root, i.file).readText(), "call")
            assertTrue("${i.file}: $r", r is RuleParseResult.Ok)
        }
    }

    @Test fun `a newer index format is refused, broken entries are dropped`() {
        assertEquals(ScenarioLibrary.Parsed.Newer, ScenarioLibrary.parse("""{"format":"bydmate_library","version":99,"groups":[]}"""))
        assertEquals(ScenarioLibrary.Parsed.Invalid, ScenarioLibrary.parse("nope"))
        val ok = ScenarioLibrary.parse(
            """{"format":"bydmate_library","version":1,"groups":[{"id":"g","title":{"ru":"Г"},"items":[
               {"id":"good","file":"g/good.json"},{"id":"Bad Id","file":"g/x.json"},{"id":"evil","file":"../x.json"}]}]}""",
        ) as ScenarioLibrary.Parsed.Ok
        assertEquals(listOf("good"), ok.index.groups.single().items.map { it.id })
    }

    private fun env(
        app: String = "5.2.1.1", kind: VehicleKind = VehicleKind.EV, data: Boolean = true,
        values: Map<String, Double> = emptyMap(), apps: Map<String, String> = emptyMap(),
    ) = object : CompatEnv {
        override val appVersion = app
        override val vehicle = kind
        override val hasCarData = data
        override fun paramValue(param: String) = values[param]
        override fun commandKnown(command: String) = command != "未知"
        override fun installedVersion(pkg: String) = apps[pkg]
    }

    private fun item(id: String) = index().groups.flatMap { it.items }.single { it.id == id }
    private fun rule(i: LibraryItem) = (RuleShare.parse(File(root, i.file).readText(), "call") as RuleParseResult.Ok).rule

    @Test fun `old app blocks, missing sensor and app warn, no car data is unknown`() {
        val pm = item("pm25-dirty-recirculation")
        assertEquals(CompatLevel.BLOCK, ScenarioCompat.verdict(ScenarioCompat.check(pm, rule(pm), env(app = "5.2.0.6", values = mapOf("PM25Out" to 10.0)))))
        assertEquals(CompatLevel.OK, ScenarioCompat.verdict(ScenarioCompat.check(pm, rule(pm), env(values = mapOf("PM25Out" to 10.0)))))
        assertEquals(listOf(CompatFinding.NoSensor("PM25Out")), ScenarioCompat.check(pm, rule(pm), env()))
        assertEquals(listOf(CompatFinding.NoCarData), ScenarioCompat.check(pm, rule(pm), env(data = false)))

        val ym = item("ym-play-track")
        assertEquals(listOf(CompatFinding.AppMissing("Я.Музыка Car")), ScenarioCompat.check(ym, rule(ym), env()))
        assertEquals(listOf(CompatFinding.AppOld("Я.Музыка Car", "1.1.47", "1.1.50")),
            ScenarioCompat.check(ym, rule(ym), env(apps = mapOf(YAMUSIC_CAR_PACKAGE to "1.1.47"))))
        assertEquals(emptyList<CompatFinding>(), ScenarioCompat.check(ym, rule(ym), env(apps = mapOf(YAMUSIC_CAR_PACKAGE to "1.1.50"))))
    }

    @Test fun `a PHEV scenario on an EV warns`() {
        val i = item("drl-on-driving").copy(vehicle = LibraryVehicle.PHEV)
        assertTrue(ScenarioCompat.check(i, null, env(kind = VehicleKind.EV)).contains(CompatFinding.WrongVehicle(LibraryVehicle.PHEV)))
        assertTrue(ScenarioCompat.check(i, null, env(kind = VehicleKind.UNKNOWN)).isEmpty())
    }

    @Test fun `the source keeps the last good index and serves it offline`() = kotlinx.coroutines.runBlocking {
        val dir = createTempDirectory().toFile()
        val text = File(root, "index.json").readText()
        val online = ScenarioLibrarySource(dir) { url -> if (url.endsWith("index.json")) text else null }
        val first = online.loadIndex()
        assertEquals(false, first.fromCache)
        val offline = ScenarioLibrarySource(dir) { null }
        val second = offline.loadIndex()
        assertEquals(true, second.fromCache)
        assertEquals(first.index, second.index)
        assertNull(ScenarioLibrarySource(createTempDirectory().toFile()) { null }.loadIndex().index)
    }

    @Test fun `the author's starter rules are found as already there, by what they do`() {
        val starters = com.bydmate.app.ui.automation.starterTemplates("ru")
        val byName = starters.associateBy { it.name }
        mapOf(
            "winter-start" to "Зимний старт", "summer-cooling" to "Летнее охлаждение",
            "close-windows-highway" to "Закрыть окна на трассе", "eco-low-soc" to "Эко при низком заряде",
        ).forEach { (id, starter) ->
            val rule = rule(item(id))
            assertEquals(id, starter, ScenarioMatch.existing(rule, starters)?.name)
            // Another name, other captions, another cooldown: still the same rule.
            val renamed = byName.getValue(starter).copy(name = "Моё", cooldownSeconds = 5, enabled = true)
            assertEquals(id, "Моё", ScenarioMatch.existing(rule, listOf(renamed))?.name)
        }
        assertNull(ScenarioMatch.existing(rule(item("rain-defog")), starters))
    }

    @Test fun `built-in notes are read from the index`() {
        assertTrue(item("trunk").builtin!!.of("ru").contains("Встроенная"))
        assertNull(item("rain-defog").builtin)
    }
}
