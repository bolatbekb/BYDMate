package com.bydmate.app.fork.library

import android.content.Context
import com.bydmate.app.BuildConfig
import com.bydmate.app.data.automation.AutomationParamEval
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.vehicle.CommandTranslator
import com.bydmate.app.fork.startup.VehicleKindSeed
import com.bydmate.app.service.TrackingService
import org.json.JSONObject
import java.io.File

// fork: the scenario library — what the app gives the check, which library scenarios were added, the file to import.

/** The live app as [CompatEnv]: this build, the car type, the last car data, the command table, the installed apps. */
fun liveCompatEnv(context: Context): CompatEnv {
    val data = TrackingService.lastData.value
    return object : CompatEnv {
        override val appVersion: String = BuildConfig.VERSION_NAME
        override val vehicle: VehicleKind = VehicleKindSeed.initial()
        override val hasCarData: Boolean = data != null
        override fun paramValue(param: String): Double? = data?.let { AutomationParamEval.read(it, param) }
        override fun commandKnown(command: String): Boolean = CommandTranslator.resolve(command).isNotEmpty()
        override fun installedVersion(pkg: String): String? = com.bydmate.app.fork.automation.installedVersion(context, pkg)
    }
}

/** Library scenarios added from this device: id → the version added (prefs, in the backup). */
object ScenarioLibraryAdded {
    const val PREFS = "bydmate_scenario_library"

    fun record(context: Context, item: LibraryItem) {
        prefs(context).edit().putInt(item.id, item.version).apply()
    }

    /** Added before, and the library has a newer version since. */
    fun hasNewer(context: Context, item: LibraryItem): Boolean {
        val had = prefs(context).getInt(item.id, 0)
        return had in 1 until item.version
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/**
 * The rule file of [item] for the import preview, its name in [lang] (the library's title), in the cache; null when the
 * text is not a rule file. The import itself checks everything else.
 */
fun localizedRuleFile(context: Context, item: LibraryItem, text: String, lang: String): File? = runCatching {
    val root = JSONObject(text)
    root.getJSONObject("rule").put("name", item.title.of(lang).ifBlank { root.getJSONObject("rule").getString("name") })
    val dir = File(context.cacheDir, "scenario_library_import").apply { mkdirs() }
    File(dir, "${item.id}.json").apply { writeText(root.toString()) }
}.getOrNull()
