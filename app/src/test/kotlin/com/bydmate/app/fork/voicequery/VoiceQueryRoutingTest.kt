package com.bydmate.app.fork.voicequery

import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.fork.voicequery.VoiceQueryRouting.Route
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceQueryRoutingTest {

    private fun vqTrigger(phrase: String, example: String? = null) = TriggerDef(
        param = "", chineseName = "", operator = "==", value = phrase, displayName = phrase,
        kind = VOICE_QUERY_KIND, example = example,
    )

    private fun voiceTrigger(phrase: String) = TriggerDef(
        param = "Voice", chineseName = "语音", operator = "==", value = phrase, displayName = phrase, kind = "voice",
    )

    private fun rule(id: Long, name: String, trigger: TriggerDef, enabled: Boolean = true) = RuleEntity(
        id = id, name = name, enabled = enabled, triggerLogic = "AND",
        triggers = TriggerDef.listToJson(listOf(trigger)),
        actions = "[]",
    )

    private fun action(kind: String, payload: String?) =
        ActionDef(command = "", displayName = kind, kind = kind, payload = payload)

    @Test fun oneRuleWithSeveralStartsFiresOnEach() {
        val r = RuleEntity(
            id = 5, name = "Песня", enabled = true, triggerLogic = "OR",
            triggers = TriggerDef.listToJson(
                listOf(vqTrigger("включи песню"), vqTrigger("запусти песню"), vqTrigger("найди и включи песню")),
            ),
            actions = "[]",
        )
        assertEquals(VoiceQueryMatch(5, "Песня", "кино"), VoiceQueryRouting.match("включи песню кино", listOf(r)))
        assertEquals(VoiceQueryMatch(5, "Песня", "кино"), VoiceQueryRouting.match("запусти песню кино", listOf(r)))
        assertEquals(VoiceQueryMatch(5, "Песня", "Группа крови"), VoiceQueryRouting.match("найди и включи песню Группа крови", listOf(r)))
        assertNull(VoiceQueryRouting.match("поставь песню кино", listOf(r)))
    }

    // --- order: built-in commands outrank a query rule ---

    @Test fun builtInCommandWinsOverQueryRule() =
        assertEquals(Route.NLU, VoiceQueryRouting.routeOrder(nluGoesToAgent = false, VoiceQueryMatch(1, "r", "обогрев")))

    @Test fun queryRuleTakesWhatTheParserGivesUp() =
        assertEquals(Route.QUERY, VoiceQueryRouting.routeOrder(nluGoesToAgent = true, VoiceQueryMatch(1, "r", "кино")))

    @Test fun nothingMatchedGoesToAgent() =
        assertEquals(Route.AGENT, VoiceQueryRouting.routeOrder(nluGoesToAgent = true, null))

    // --- match over rules ---

    @Test fun matchTakesOnlyEnabledVoiceQueryRules() {
        val rules = listOf(
            rule(1, "off", vqTrigger("найди песню"), enabled = false),
            rule(2, "exact", voiceTrigger("найди песню")),
            rule(3, "on", vqTrigger("найди")),
        )
        assertEquals(VoiceQueryMatch(3, "on", "песню кино"), VoiceQueryRouting.match("найди песню кино", rules))
    }

    @Test fun noVoiceQueryRuleNoMatch() =
        assertNull(VoiceQueryRouting.match("найди песню кино", listOf(rule(2, "exact", voiceTrigger("найди песню")))))

    @Test fun brokenTriggersJsonIsNoMatch() {
        val broken = RuleEntity(id = 4, name = "b", enabled = true, triggerLogic = "AND", triggers = "{oops", actions = "[]")
        assertNull(VoiceQueryRouting.match("найди песню кино", listOf(broken)))
    }

    @Test fun pickAsksRulesOnlyWhenTheParserGivesUp() = runBlocking {
        var asked = 0
        val rules = listOf(rule(3, "on", vqTrigger("найди песню")))
        assertNull(VoiceQueryRouting.pick("найди песню кино", nluGoesToAgent = false) { asked++; rules })
        assertEquals(0, asked)
        assertEquals(VoiceQueryMatch(3, "on", "кино"),
            VoiceQueryRouting.pick("найди песню кино", nluGoesToAgent = true) { asked++; rules })
        assertEquals(1, asked)
    }

    @Test fun pickNeverThrows() = runBlocking {
        assertNull(VoiceQueryRouting.pick("найди песню кино", nluGoesToAgent = true) { error("db gone") })
    }

    @Test fun overlayShowsTheQuery() = assertEquals("🎤 кино", VoiceQueryRouting.overlayText("кино"))

    // --- the example of a test run ---

    @Test fun noVoiceQueryTriggerNoExample() =
        assertNull(VoiceQueryRouting.exampleFor(listOf(voiceTrigger("x")), listOf(action("youtube", """{"q":"{query}"}"""))))

    @Test fun noActionWithTheTokenNoExample() = assertNull(
        VoiceQueryRouting.exampleFor(listOf(vqTrigger("найди", example = "Кино")), listOf(action("youtube", """{"q":"обзор"}"""))),
    )

    @Test fun youtubeFirstGivesVideoExample() = assertEquals(
        DEFAULT_EXAMPLE_VIDEO,
        VoiceQueryRouting.exampleFor(
            listOf(vqTrigger("включи на ютубе")),
            listOf(action("app_launch", "{}"), action("youtube", """{"q":"{query}"}"""), action("yamusic_car", """{"text":"{query}"}""")),
        ),
    )

    @Test fun yamusicFirstGivesSongExample() = assertEquals(
        DEFAULT_EXAMPLE,
        VoiceQueryRouting.exampleFor(
            listOf(vqTrigger("найди песню")),
            listOf(action("yamusic_car", """{"text":"{query}"}"""), action("youtube", """{"q":"{query}"}""")),
        ),
    )

    @Test fun ownExampleWins() = assertEquals(
        "Кино",
        VoiceQueryRouting.exampleFor(listOf(vqTrigger("найди песню", example = "  Кино ")), listOf(action("youtube", """{"q":"{query}"}"""))),
    )

    @Test fun blankExampleFallsBackToSample() = assertEquals(
        DEFAULT_EXAMPLE_VIDEO,
        VoiceQueryRouting.exampleFor(listOf(vqTrigger("найди", example = "  ")), listOf(action("youtube", """{"q":"{query}"}"""))),
    )
}
