package com.bydmate.app.fork.voicequery

import com.bydmate.app.data.automation.ActionValidationError
import com.bydmate.app.data.automation.RuleShare
import com.bydmate.app.data.automation.RuleShareUrl
import com.bydmate.app.data.automation.RuleDraftValidator
import com.bydmate.app.data.automation.RuleParseResult
import com.bydmate.app.data.automation.SharedRule
import com.bydmate.app.data.automation.TriggerValidationError
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.data.local.entity.TriggerDef
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceQueryValidationTest {

    private fun t(kind: String, value: String, example: String? = null) =
        TriggerDef("", "", "", value, value, kind = kind, example = example)

    private fun rule(id: Long, name: String, vararg triggers: TriggerDef) =
        RuleEntity(id = id, name = name, triggers = TriggerDef.listToJson(triggers.toList()), actions = "[]")

    @Test fun `empty phrase start is refused`() {
        assertEquals(
            TriggerValidationError.VoiceQueryPhraseEmpty,
            VoiceQueryValidation.check(listOf(t(VOICE_QUERY_KIND, "  ")), emptyList(), 0),
        )
    }

    @Test fun `the same start after normalisation in another voice_query rule is taken`() {
        val other = rule(2, "Ютуб", t(VOICE_QUERY_KIND, "Включи видео"))
        assertEquals(
            TriggerValidationError.VoiceQueryPhraseTaken("Ютуб"),
            VoiceQueryValidation.check(listOf(t(VOICE_QUERY_KIND, "включи  ВИДЕО!")), listOf(other), 1),
        )
    }

    @Test fun `the rule being edited does not collide with itself`() {
        val me = rule(1, "Я", t(VOICE_QUERY_KIND, "найди"))
        assertNull(VoiceQueryValidation.check(listOf(t(VOICE_QUERY_KIND, "найди")), listOf(me), 1))
    }

    @Test fun `a plain voice rule with the same phrase is no collision`() {
        val voice = rule(2, "Голос", t("voice", "найди"))
        assertNull(VoiceQueryValidation.check(listOf(t(VOICE_QUERY_KIND, "найди")), listOf(voice), 1))
    }

    @Test fun `the draft validator runs the voice-query check`() {
        val other = rule(2, "Ютуб", t(VOICE_QUERY_KIND, "найди"))
        assertEquals(
            TriggerValidationError.VoiceQueryPhraseTaken("Ютуб"),
            RuleDraftValidator.validateTriggers(listOf(t(VOICE_QUERY_KIND, "найди")), 1, listOf(other)),
        )
    }

    @Test fun `example survives toJson and fromJson, absent key reads as null`() {
        val withEx = t(VOICE_QUERY_KIND, "найди", example = "обзор BYD Seal")
        assertEquals("обзор BYD Seal", TriggerDef.fromJson(withEx.toJson()).example)
        val without = t("voice", "найди")
        assertTrue(!without.toJson().has("example"))
        assertNull(TriggerDef.fromJson(without.toJson()).example)
    }

    @Test fun `a voice-query rule exports and imports without losing the trigger`() {
        val rule = SharedRule(
            name = "Ютуб", triggerLogic = "AND",
            triggers = listOf(t(VOICE_QUERY_KIND, "найди", example = "Группа крови")),
            actions = listOf(ActionDef("", "u", "url", """{"url":"https://example.com/?q={query}"}""")),
            cooldownSeconds = 0, requirePark = false, confirmBeforeExecute = false,
            fireOncePerTrip = false, playSound = false,
        )
        val text = RuleShare.exportJson(rule, "1.0")
        val parsed = RuleShare.parse(text, "call")
        assertTrue(parsed.toString(), parsed is RuleParseResult.Ok)
        val back = (parsed as RuleParseResult.Ok).rule.triggers.single()
        assertEquals(VOICE_QUERY_KIND, back.kind)
        assertEquals("найди", back.value)
        assertEquals("Группа крови", back.example)
        val action = parsed.rule.actions.single()
        assertEquals("https://example.com/?q={query}", JSONObject(action.payload!!).getString("url"))
        assertEquals("https://example.com/?q={query}", action.displayName)
    }

    @Test fun `export keeps the query token in a path and drops credentials around it`() {
        val url = VoiceQueryShare.stripUrl("https://example.com/s/{query}?token=abc&q={query}", RuleShareUrl::strip)
        assertEquals("https://example.com/s/{query}?q={query}", url.url)
        assertTrue(url.paramsStripped)
    }

    @Test fun `a url without the token is stripped as before`() {
        assertEquals(RuleShareUrl.strip("https://a.b/?key=1&x=2"), VoiceQueryShare.stripUrl("https://a.b/?key=1&x=2", RuleShareUrl::strip))
    }

    @Test fun `voice query with any other trigger is refused`() {
        assertEquals(
            TriggerValidationError.VoiceQueryNotAlone,
            VoiceQueryValidation.check(listOf(t(VOICE_QUERY_KIND, "найди"), t("voice", "найди")), emptyList(), 0),
        )
        assertEquals(
            TriggerValidationError.VoiceQueryNotAlone,
            VoiceQueryValidation.check(listOf(t(VOICE_QUERY_KIND, "найди"), t("", "1")), emptyList(), 0),
        )
        assertNull(VoiceQueryValidation.check(listOf(t("voice", "найди"), t("", "1")), emptyList(), 0))
    }

    @Test fun `a youtube action with an empty query blocks save`() {
        val empty = ActionDef("", "YouTube", "youtube", """{"query":"  ","mode":"play"}""")
        assertEquals(ActionValidationError.YoutubeQueryEmpty(2), RuleDraftValidator.validateActions(listOf(delayOk, empty)))
        assertEquals(ActionValidationError.YoutubeQueryEmpty(1), RuleDraftValidator.validateActions(listOf(ActionDef("", "", "youtube", null))))
        val ok = ActionDef("", "YouTube", "youtube", """{"query":"{query}","mode":"play"}""")
        assertNull(RuleDraftValidator.validateActions(listOf(ok)))
    }

    @Test fun `the same start twice in one rule is refused`() {
        assertEquals(
            TriggerValidationError.VoiceQueryPhraseRepeated,
            VoiceQueryValidation.check(listOf(t(VOICE_QUERY_KIND, "Включи песню"), t(VOICE_QUERY_KIND, "включи  песню!")), emptyList(), 0),
        )
        assertNull(VoiceQueryValidation.check(listOf(t(VOICE_QUERY_KIND, "включи песню"), t(VOICE_QUERY_KIND, "запусти песню")), emptyList(), 0))
    }

    private val delayOk = ActionDef("", "", "delay", "1000")
}
