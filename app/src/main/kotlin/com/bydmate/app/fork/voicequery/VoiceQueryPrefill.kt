package com.bydmate.app.fork.voicequery

import android.content.Context
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.fork.automation.YAMUSIC_CAR_KIND
import com.bydmate.app.fork.automation.YAMUSIC_CAR_SEARCH
import com.bydmate.app.fork.automation.YamusicCarPayload
import com.bydmate.app.fork.automation.yamusicCarLine
import org.json.JSONObject

// fork: voice query — the «🎤 запрос» block goes into the actions by itself, so the driver does not add it by hand.

private fun List<TriggerDef>.hasVoiceQuery() = any { it.kind == VOICE_QUERY_KIND }

/** A YouTube action with a blank query, or a Я.Музыка Car search with a blank text, gets [QUERY_TOKEN]. */
internal fun prefillQuery(a: ActionDef): ActionDef = when (a.kind) {
    "youtube" -> {
        val json = runCatching { JSONObject(a.payload ?: "{}") }.getOrNull()
        if (json == null || json.optString("query").isNotBlank()) a
        else a.copy(payload = json.put("query", QUERY_TOKEN).toString())
    }
    YAMUSIC_CAR_KIND -> {
        val p = YamusicCarPayload.fromPayload(a.payload)
        if (p == null || p.command != YAMUSIC_CAR_SEARCH || p.text.isNotBlank()) a
        else a.copy(payload = p.copy(text = QUERY_TOKEN).toPayload())
    }
    else -> a
}

/**
 * An action just added to a rule with a «Голос с запросом» trigger: a fresh Я.Музыка Car action becomes the search,
 * and the query field holds the block. Other rules and actions are untouched.
 */
fun prefillNewAction(a: ActionDef, triggers: List<TriggerDef>, context: Context): ActionDef {
    if (!triggers.hasVoiceQuery()) return a
    if (a.kind != YAMUSIC_CAR_KIND) return prefillQuery(a)
    val p = YamusicCarPayload.fromPayload(a.payload) ?: return a
    val search = p.withCommand(YAMUSIC_CAR_SEARCH).copy(text = QUERY_TOKEN).toPayload()
    return a.copy(payload = search, displayName = yamusicCarLine(search, context) ?: a.displayName)
}

/** A «Голос с запросом» trigger just added: the actions already in the rule get the block in their blank query fields. */
fun prefillOnTriggerAdded(actions: List<ActionDef>, added: TriggerDef): List<ActionDef> =
    if (added.kind == VOICE_QUERY_KIND) actions.map(::prefillQuery) else actions

/** The Я.Музыка Car dialog switched to the search in a voice-query rule: a blank text becomes the block. */
internal fun YamusicCarPayload.prefilledSearch(hasVoiceQuery: Boolean): YamusicCarPayload =
    if (hasVoiceQuery && command == YAMUSIC_CAR_SEARCH && text.isBlank()) copy(text = QUERY_TOKEN) else this

/** A text for people: each [QUERY_TOKEN] reads as «🎤 запрос» (rule lines, import preview). */
fun queryForDisplay(text: String, lc: Context): String =
    if (QUERY_TOKEN in text) text.replace(QUERY_TOKEN, lc.getString(com.bydmate.app.R.string.fork_vq_token_label)) else text

/** The rule line of a YouTube action: «YouTube: «🎤 запрос»» or the typed query; null for an unreadable payload. */
fun youtubeLine(payload: String?, lc: Context): String? {
    val json = runCatching { JSONObject(payload ?: return null) }.getOrNull() ?: return null
    val name = lc.getString(com.bydmate.app.R.string.widget_button_icon_youtube)
    val q = queryForDisplay(json.optString("query"), lc).trim()
    return if (q.isEmpty()) name else lc.getString(com.bydmate.app.R.string.auto_ui_act_quoted, name, q)
}
