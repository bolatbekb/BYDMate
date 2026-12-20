package com.bydmate.app.fork.automation

import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.data.vehicle.CommandTranslator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrlRuleTemplatesTest {

    private fun parkedRule(lang: String = "ru") =
        DrlRuleTemplates.templates(lang).first { TriggerDef.listFromJson(it.triggers).first().param == ParkedFor.PARAM }

    private fun offParkRule(lang: String = "ru") =
        DrlRuleTemplates.templates(lang).first { TriggerDef.listFromJson(it.triggers).first().param == "Gear" }

    @Test fun `both templates ship disabled`() {
        assertEquals(2, DrlRuleTemplates.templates("ru").size)
        DrlRuleTemplates.templates("ru").forEach { assertFalse(it.name, it.enabled) }
    }

    @Test fun `the parked rule waits ten minutes in P, turns the DRL off, keeps the 600 s pause`() {
        val rule = parkedRule()
        assertEquals(DrlRuleTemplates.OFF_COOLDOWN_S, rule.cooldownSeconds)
        val trigger = TriggerDef.listFromJson(rule.triggers).single()
        assertEquals(ParkedFor.PARAM, trigger.param)
        assertEquals(">=", trigger.operator)
        assertEquals("${DrlRuleTemplates.PARKED_MIN}", trigger.value)
        // the condition text reminds the driver to enable the pair (no description field on a rule)
        assertTrue(trigger.displayName, trigger.displayName.contains("вне стоянки"))
        val action = ActionDef.listFromJson(rule.actions).single()
        assertEquals("关闭日行灯", action.command)
        assertTrue(CommandTranslator.resolve(action.command).isNotEmpty())
    }

    @Test fun `the off-park rule turns the DRL on when the gear leaves P, with no cooldown`() {
        val rule = offParkRule()
        assertEquals(0, rule.cooldownSeconds) // must not miss the «left Park» edge to a pause
        val trigger = TriggerDef.listFromJson(rule.triggers).single()
        assertEquals("Gear", trigger.param)
        assertEquals("!=", trigger.operator)
        assertEquals("1", trigger.value) // 1 = P
        val action = ActionDef.listFromJson(rule.actions).single()
        assertEquals("打开日行灯", action.command)
        assertTrue(CommandTranslator.resolve(action.command).isNotEmpty())
    }

    @Test fun `names are filled in all seven languages`() {
        for (lang in listOf("ru", "en", "zh", "pt", "pl", "be", "es")) {
            DrlRuleTemplates.templates(lang).forEach { assertTrue("$lang: ${it.name}", it.name.isNotBlank()) }
        }
        assertFalse(parkedRule("ru").name == parkedRule("en").name)
    }
}
