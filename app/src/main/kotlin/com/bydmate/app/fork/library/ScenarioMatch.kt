package com.bydmate.app.fork.library

import com.bydmate.app.data.automation.SharedRule
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.data.local.entity.TriggerDef
import org.json.JSONObject

// fork: the scenario library — «already there» by what a rule does, not by its name: the conditions, the «Только если»
// part and the actions, without names, captions, ids, cooldowns or the on/off switch.

object ScenarioMatch {
    /** What [triggers] / [constraints] / [actions] do, as one comparable value. */
    fun fingerprint(
        triggerLogic: String,
        triggers: List<TriggerDef>,
        constraintLogic: String,
        constraints: List<TriggerDef>,
        actions: List<ActionDef>,
    ): String {
        val t = triggers.map(::condition).sorted()
        val c = constraints.map(::condition).sorted()
        // Order matters for actions (open, wait, close…); for conditions it does not.
        val a = actions.map(::action)
        val tl = if (t.size > 1) triggerLogic.uppercase() else "-"
        val cl = if (c.size > 1) constraintLogic.uppercase() else "-"
        return "T[$tl]${t.joinToString("|")} C[$cl]${c.joinToString("|")} A${a.joinToString("|")}"
    }

    fun of(rule: SharedRule): String =
        fingerprint(rule.triggerLogic, rule.triggers, rule.constraintLogic, rule.constraints, rule.actions)

    fun of(rule: RuleEntity): String = fingerprint(
        rule.triggerLogic, TriggerDef.listFromJson(rule.triggers),
        rule.constraintLogic, TriggerDef.listFromJson(rule.constraints),
        ActionDef.listFromJson(rule.actions),
    )

    /** The first of [rules] that does what [rule] does, or null. */
    fun existing(rule: SharedRule, rules: List<RuleEntity>): RuleEntity? {
        val want = of(rule)
        return rules.firstOrNull { runCatching { of(it) }.getOrNull() == want }
    }

    private fun condition(t: TriggerDef): String = listOf(
        t.kind, t.param, t.operator, t.value.trim().lowercase(), t.placeName?.trim()?.lowercase().orEmpty(),
        t.press.orEmpty(), t.holdSeconds.toString(),
    ).joinToString(",")

    private fun action(a: ActionDef): String = listOf(a.kind, a.command, payload(a.payload)).joinToString(",")

    /** A JSON payload with sorted keys (an editor may write them in another order); other text as is. */
    private fun payload(p: String?): String {
        val s = p?.trim().orEmpty()
        if (!s.startsWith("{")) return s
        return runCatching { sorted(JSONObject(s)) }.getOrDefault(s)
    }

    private fun sorted(o: JSONObject): String =
        o.keys().asSequence().sorted().joinToString(",", "{", "}") { k ->
            val v = o.get(k)
            "$k=" + if (v is JSONObject) sorted(v) else v.toString()
        }
}
