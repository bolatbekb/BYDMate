package com.bydmate.app.fork.voicequery.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardVoice
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.fork.voicequery.MAX_QUERY
import com.bydmate.app.fork.voicequery.VOICE_QUERY_KIND
import com.bydmate.app.ui.automation.EDITOR_TEXT
import com.bydmate.app.ui.automation.EditorField
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.theme.BydTheme

// fork: voice query — the «Голос с запросом» trigger in the rule editor.

/** The trigger's icon in the editor list. */
val VOICE_QUERY_ICON: ImageVector get() = Icons.Outlined.KeyboardVoice

fun newVoiceQueryTrigger(context: Context): TriggerDef = TriggerDef(
    param = "VoiceQuery",
    chineseName = "语音查询",
    operator = "==",
    value = "",
    displayName = context.getString(R.string.automation_trigger_type_voice_query),
    kind = VOICE_QUERY_KIND,
)

/**
 * The phrase start with the fixed «🎤 запрос» chip after it, the sample query (empty = the sample
 * by the first action holding the block) and «Скажите: «<начало> <пример>»».
 */
@Composable
fun VoiceQueryTriggerControls(trigger: TriggerDef, onUpdate: (TriggerDef) -> Unit) {
    val colors = BydTheme.colors
    val typeLabel = stringResource(R.string.automation_trigger_type_voice_query)
    val fallback = LocalVoiceQueryDefaultExample.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EditorField(
                value = trigger.value,
                onValueChange = { phrase ->
                    val start = phrase.trim()
                    onUpdate(trigger.copy(value = phrase, displayName = if (start.isEmpty()) typeLabel else "$start …"))
                },
                placeholder = stringResource(R.string.fork_vq_phrase_start),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            QueryChip()
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.fork_vq_example_label), fontSize = EDITOR_TEXT, color = colors.textSecondary)
            Spacer(Modifier.width(12.dp))
            EditorField(
                value = trigger.example.orEmpty(),
                onValueChange = { ex -> onUpdate(trigger.copy(example = ex.take(MAX_QUERY).ifEmpty { null })) },
                placeholder = fallback,
                modifier = Modifier.weight(1f),
            )
        }
        val start = trigger.value.trim()
        if (start.isNotEmpty()) {
            val example = trigger.example?.trim()?.takeIf { it.isNotEmpty() } ?: fallback
            Text(
                stringResource(R.string.fork_vq_say_hint, start, example),
                fontSize = 14.sp,
                color = colors.textSecondary,
            )
        }
    }
}
