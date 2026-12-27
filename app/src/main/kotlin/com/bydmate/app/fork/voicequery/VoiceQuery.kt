package com.bydmate.app.fork.voicequery

import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.voice.VoicePhrase
import com.bydmate.app.voice.VoiceText
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

const val VOICE_QUERY_KIND = "voice_query"
const val QUERY_TOKEN = "{query}"
const val MAX_QUERY = 200
const val DEFAULT_EXAMPLE = "Группа крови"
const val DEFAULT_EXAMPLE_VIDEO = "обзор BYD Seal"

data class VoiceQueryRule(val ruleId: Long, val ruleName: String, val phrase: String)

data class VoiceQueryMatch(val ruleId: Long, val ruleName: String, val query: String)

/**
 * One line of ordinary text up to [MAX_QUERY] characters, or null when blank: control characters become
 * spaces (Я.Музыка Car refuses a text with them), runs of spaces shrink to one.
 */
internal fun oneLineQuery(s: String): String? =
    s.map { if (Character.isISOControl(it)) ' ' else it }.joinToString("")
        .trim().replace(Regex("\\s+"), " ").take(MAX_QUERY).trim().ifEmpty { null }

/** Percent-encoding like android `Uri.encode` for ordinary text, usable in JVM tests. */
internal fun encodeQuery(s: String): String =
    URLEncoder.encode(s, "UTF-8")
        .replace("+", "%20")
        .replace("*", "%2A")
        .replace("%7E", "~")

object VoiceQuery {
    private val WHITESPACE = Regex("\\s+")

    /** The rule with the longest matching phrase (first one on ties) and its spoken tail. */
    fun match(heard: String, rules: List<VoiceQueryRule>): VoiceQueryMatch? =
        rules.mapNotNull { r ->
            tail(heard, r.phrase)?.let { r to it }
        }.maxByOrNull { (r, _) -> VoicePhrase.words(r.phrase).size }
            ?.let { (r, q) -> VoiceQueryMatch(r.ruleId, r.ruleName, q) }

    /** What follows [phrase] at the start of [heard], as spoken; null if no phrase or empty tail. */
    fun tail(heard: String, phrase: String): String? {
        val need = VoicePhrase.words(phrase)
        if (need.isEmpty()) return null
        val tokens = heard.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        var matched = 0
        var idx = 0
        while (idx < tokens.size && matched < need.size) {
            // «что-нибудь» folds to two words: each must match (or be a filler), the whole token is used.
            for (f in VoiceText.fold(tokens[idx]).split(' ')) {
                when {
                    f.isEmpty() || f in VoicePhrase.FILLERS -> Unit
                    matched < need.size && f == need[matched] -> matched++
                    else -> return null
                }
            }
            idx++
        }
        if (matched < need.size) return null
        val rest = tokens.drop(idx).joinToString(" ").trim()
        if (VoiceText.fold(rest).isEmpty()) return null
        return rest.take(MAX_QUERY)
    }

    /** Replaces [QUERY_TOKEN] in string values of each action payload; never throws. */
    fun substitute(actions: List<ActionDef>, query: String): List<ActionDef> =
        actions.map { a ->
            val p = a.payload
            if (p == null || QUERY_TOKEN !in p) return@map a
            val enc = if (a.kind == "url") encodeQuery(query) else query
            try {
                val out = walk(JSONObject(p), enc) as JSONObject
                a.copy(payload = out.toString())
            } catch (_: Exception) {
                a
            }
        }

    private fun walk(v: Any?, enc: String): Any? = when (v) {
        is String -> v.replace(QUERY_TOKEN, enc)
        is JSONObject -> JSONObject().also { o -> v.keys().forEach { k -> o.put(k, walk(v.get(k), enc)) } }
        is JSONArray -> JSONArray().also { arr -> for (i in 0 until v.length()) arr.put(walk(v.get(i), enc)) }
        else -> v
    }
}
