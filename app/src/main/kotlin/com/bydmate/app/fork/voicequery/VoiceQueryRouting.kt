package com.bydmate.app.fork.voicequery

import android.content.Context
import com.bydmate.app.R
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.data.local.entity.TriggerDef
import kotlin.coroutines.cancellation.CancellationException

/**
 * Where «Голос с запросом» stands in the voice session and how a test run stands in for the voice.
 * Order: agent follow-up → exact «Голос» phrase → built-in parser → «Голос с запросом» → agent.
 */
object VoiceQueryRouting {
    enum class Route { NLU, QUERY, AGENT }

    /** A query rule only takes what the built-in parser would hand to the agent. */
    fun routeOrder(nluGoesToAgent: Boolean, query: VoiceQueryMatch?): Route = when {
        !nluGoesToAgent -> Route.NLU
        query != null -> Route.QUERY
        else -> Route.AGENT
    }

    /** The enabled rule with a «Голос с запросом» start that [heard] begins with, and the tail. */
    fun match(heard: String, rules: List<RuleEntity>): VoiceQueryMatch? {
        val starts = rules.filter { it.enabled }.flatMap { rule ->
            TriggerDef.listFromJson(rule.triggers)
                .filter { it.kind == VOICE_QUERY_KIND && it.value.isNotBlank() }
                .map { VoiceQueryRule(rule.id, rule.name, it.value) }
        }
        return if (starts.isEmpty()) null else VoiceQuery.match(heard, starts)
    }

    /**
     * The query match the session acts on: [rules] is read only when the parser gives the phrase
     * up; any failure is «no match», so the phrase goes to the agent as before.
     */
    suspend fun pick(heard: String, nluGoesToAgent: Boolean, rules: suspend () -> List<RuleEntity>): VoiceQueryMatch? {
        if (!nluGoesToAgent) return null
        val m = try {
            match(heard, rules())
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            null
        }
        return m.takeIf { routeOrder(nluGoesToAgent, it) == Route.QUERY }
    }

    /** The voice window line of a fired query rule; nothing is said aloud. */
    fun overlayText(query: String): String = "🎤 $query"

    /**
     * The tail a test run puts in place of the voice: null without a «Голос с запросом» trigger or
     * without an action holding [QUERY_TOKEN]; else the trigger's own example, or a sample by that action.
     */
    fun exampleFor(triggers: List<TriggerDef>, actions: List<ActionDef>): String? {
        val t = triggers.firstOrNull { it.kind == VOICE_QUERY_KIND } ?: return null
        val first = actions.firstOrNull { it.payload?.contains(QUERY_TOKEN) == true } ?: return null
        t.example?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        return if (first.kind == "youtube") DEFAULT_EXAMPLE_VIDEO else DEFAULT_EXAMPLE
    }

    /** «Проверка: вместо голоса подставлен пример «…»» in the app language [lc]. */
    fun testRunNote(example: String, lc: Context): String = lc.getString(R.string.fork_vq_test_example, example)
}
