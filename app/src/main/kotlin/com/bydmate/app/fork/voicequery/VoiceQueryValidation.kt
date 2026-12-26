package com.bydmate.app.fork.voicequery

import android.content.Context
import androidx.annotation.StringRes
import com.bydmate.app.R
import com.bydmate.app.data.automation.TriggerValidationError
import com.bydmate.app.data.automation.VoiceQueryTriggerError
import com.bydmate.app.data.local.entity.RuleEntity
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.voice.VoicePhrase

/**
 * Checks of the «Голос с запросом» trigger: no other trigger beside it, and a phrase start must be
 * filled, not repeated inside the rule and unique among such rules.
 */
object VoiceQueryValidation {
    fun check(triggers: List<TriggerDef>, otherRules: List<RuleEntity>, editingId: Long): TriggerValidationError? {
        val mine = triggers.filter { it.kind == VOICE_QUERY_KIND }
        if (mine.isEmpty()) return null
        if (mine.size < triggers.size) return TriggerValidationError.VoiceQueryNotAlone
        val taken = buildMap {
            for (rule in otherRules) {
                if (rule.id == editingId) continue
                TriggerDef.listFromJson(rule.triggers)
                    .filter { it.kind == VOICE_QUERY_KIND }
                    .map { VoicePhrase.normalize(it.value) }
                    .filter { it.isNotBlank() }
                    .forEach { putIfAbsent(it, rule.name) }
            }
        }
        val seen = HashSet<String>()
        for (t in mine) {
            val norm = VoicePhrase.normalize(t.value)
            if (norm.isBlank()) return TriggerValidationError.VoiceQueryPhraseEmpty
            if (!seen.add(norm)) return TriggerValidationError.VoiceQueryPhraseRepeated
            taken[norm]?.let { return TriggerValidationError.VoiceQueryPhraseTaken(it) }
        }
        return null
    }
}

/** «<начало> …» as shown in rule texts and the import preview. */
fun voiceQuerySample(start: String): String = "«${start.trim()} …»"

/** The import-preview value of a «Голос с запросом» trigger; null for any other kind. */
fun voiceQueryValue(t: TriggerDef): String? = if (t.kind == VOICE_QUERY_KIND) voiceQuerySample(t.value) else null

/** The editor text of a «Голос с запросом» validation error; [otherRes] for any other error. */
fun voiceQueryErrorText(err: TriggerValidationError, ctx: Context, @StringRes otherRes: Int): String = when (err) {
    !is VoiceQueryTriggerError -> ctx.getString(otherRes)
    TriggerValidationError.VoiceQueryPhraseEmpty -> ctx.getString(R.string.fork_vq_phrase_empty)
    is TriggerValidationError.VoiceQueryPhraseTaken -> ctx.getString(R.string.fork_vq_phrase_taken, err.rule)
    TriggerValidationError.VoiceQueryNotAlone -> ctx.getString(R.string.fork_vq_not_alone)
    TriggerValidationError.VoiceQueryPhraseRepeated -> ctx.getString(R.string.fork_vq_phrase_repeated)
}

internal fun voiceQueryPhrase(t: TriggerDef, lc: Context): String =
    if (t.value.isBlank()) lc.getString(R.string.automation_trigger_type_voice_query)
    else lc.getString(R.string.fork_vq_phrase, t.value.trim())
