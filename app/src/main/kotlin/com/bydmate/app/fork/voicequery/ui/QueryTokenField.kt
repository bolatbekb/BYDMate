package com.bydmate.app.fork.voicequery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.data.local.entity.ActionDef
import com.bydmate.app.data.local.entity.TriggerDef
import com.bydmate.app.fork.voicequery.QueryPiece
import com.bydmate.app.fork.voicequery.VOICE_QUERY_KIND
import com.bydmate.app.fork.voicequery.defaultExample
import com.bydmate.app.fork.voicequery.insertToken
import com.bydmate.app.fork.voicequery.QUERY_TOKEN
import com.bydmate.app.fork.voicequery.repairEdit
import com.bydmate.app.fork.voicequery.snapOutside
import com.bydmate.app.fork.voicequery.splitTokens
import com.bydmate.app.fork.voicequery.toDisplay
import com.bydmate.app.fork.voicequery.toOriginal
import com.bydmate.app.ui.automation.EDITOR_TEXT
import com.bydmate.app.ui.automation.FIELD_HEIGHT
import com.bydmate.app.ui.automation.FIELD_SHAPE
import com.bydmate.app.ui.automation.MIN_TOUCH
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.theme.BydTheme

// fork: voice query — a one-line editor field where {query} is drawn as the «🎤 запрос» block.

/** The rule in the editor has a «Голос с запросом» trigger: fields offer the «+ 🎤 запрос» button. */
val LocalRuleHasVoiceQuery = staticCompositionLocalOf { false }

/** The sample tail the editor suggests for this rule (by its first action holding the block). */
val LocalVoiceQueryDefaultExample = staticCompositionLocalOf { com.bydmate.app.fork.voicequery.DEFAULT_EXAMPLE }

/** Gives the editor's fields what they need to know about the voice query of the rule being edited. */
@Composable
fun ProvideVoiceQuery(triggers: List<TriggerDef>, actions: List<ActionDef>, content: @Composable () -> Unit) {
    val has = triggers.any { it.kind == VOICE_QUERY_KIND }
    val example = remember(actions) { defaultExample(actions) }
    CompositionLocalProvider(
        LocalRuleHasVoiceQuery provides has,
        LocalVoiceQueryDefaultExample provides example,
        content = content,
    )
}

/** The block label with no-break spaces around it, so it reads as one chip. */
@Composable
internal fun queryChipLabel(): String = "\u00A0" + stringResource(R.string.fork_vq_token_label) + "\u00A0"

/** Draws each {query} as [label] in [chip] style; the cursor steps over the label as one piece. */
internal class QueryTokenTransformation(private val label: String, private val chip: SpanStyle) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (QUERY_TOKEN !in raw) return TransformedText(text, OffsetMapping.Identity)
        val shown = buildAnnotatedString {
            splitTokens(raw).forEach { piece ->
                when (piece) {
                    is QueryPiece.Text -> append(piece.text)
                    QueryPiece.Token -> withStyle(chip) { append(label) }
                }
            }
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                toDisplay(raw, offset, label.length).coerceIn(0, shown.length)

            override fun transformedToOriginal(offset: Int): Int = toOriginal(raw, offset, label.length)
        }
        return TransformedText(shown, mapping)
    }
}

/**
 * A one-line field like the editor's own: [value] keeps `{query}` as text, the field draws it as
 * the «🎤 запрос» block, Backspace after the block removes it whole. With [tokenAllowed] a
 * «+ 🎤 запрос» button on the right puts the block at the cursor.
 */
@Composable
fun QueryTokenField(
    value: String,
    onValueChange: (String) -> Unit,
    tokenAllowed: Boolean,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
) {
    val colors = BydTheme.colors
    val focus = remember { FocusRequester() }
    var state by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // A change from outside (a trimmed value, another draft) puts the cursor at the end.
    val shown = if (state.text == value) state else TextFieldValue(value, TextRange(value.length))
    val label = queryChipLabel()
    val chip = SpanStyle(color = colors.accentGreen, background = colors.accentGreenBg, fontWeight = FontWeight.Medium)
    val transformation = remember(label, chip) { QueryTokenTransformation(label, chip) }
    val style = TextStyle(fontSize = EDITOR_TEXT, color = colors.textPrimary)

    fun commit(next: TextFieldValue) {
        state = next
        if (next.text != value) onValueChange(next.text)
    }

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = MIN_TOUCH)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    focus.requestFocus()
                },
            contentAlignment = Alignment.Center,
        ) {
            BasicTextField(
                value = shown,
                onValueChange = { next ->
                    val fixed = repairEdit(shown.text, next.text)
                    commit(
                        when {
                            fixed != null -> TextFieldValue(fixed.text, TextRange(fixed.cursor))
                            next.text == shown.text -> next.copy(
                                selection = TextRange(
                                    snapOutside(next.text, next.selection.start),
                                    snapOutside(next.text, next.selection.end),
                                ),
                            )
                            else -> next
                        },
                    )
                },
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(colors.accentGreen),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                visualTransformation = transformation,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .heightIn(min = FIELD_HEIGHT)
                    .background(colors.cardSurface, FIELD_SHAPE)
                    .border(
                        if (isError) 1.5.dp else 1.dp,
                        if (isError) colors.accentOrange else colors.cardBorder,
                        FIELD_SHAPE,
                    ),
                decorationBox = { inner ->
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                        if (shown.text.isEmpty() && placeholder.isNotEmpty()) {
                            Text(placeholder, style = style.copy(color = colors.textSecondary, fontWeight = FontWeight.Normal))
                        }
                        inner()
                    }
                },
            )
        }
        if (tokenAllowed) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = MIN_TOUCH)
                    .clickable {
                        val at = shown.selection.end.coerceIn(0, shown.text.length)
                        val text = insertToken(shown.text, at)
                        commit(TextFieldValue(text, TextRange(at + QUERY_TOKEN.length)))
                        focus.requestFocus()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.fork_vq_add_token),
                    fontSize = EDITOR_TEXT,
                    color = colors.accentGreen,
                    modifier = Modifier
                        .heightIn(min = FIELD_HEIGHT)
                        .border(1.dp, colors.accentGreen.copy(alpha = 0.5f), FIELD_SHAPE)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
        }
    }
}

/** The fixed «🎤 запрос» chip at the end of a «Голос с запросом» phrase. */
@Composable
fun QueryChip(modifier: Modifier = Modifier) {
    val colors = BydTheme.colors
    Box(
        modifier = modifier
            .heightIn(min = FIELD_HEIGHT)
            .background(colors.accentGreenBg, FIELD_SHAPE)
            .border(1.dp, colors.accentGreen.copy(alpha = 0.5f), FIELD_SHAPE)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.fork_vq_token_label), fontSize = EDITOR_TEXT, color = colors.accentGreen)
    }
}

/**
 * The query of a search action (YouTube, Я.Музыка Car). In a «Голос с запросом» rule there is nothing to type: the
 * spoken tail is the query, so a fixed line shows the «🎤 запрос» chip and [value] is kept as `{query}`. In any other
 * rule it is a plain field for a fixed query (a leftover block is dropped).
 */
@Composable
fun SearchQueryInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    val voice = LocalRuleHasVoiceQuery.current
    androidx.compose.runtime.LaunchedEffect(voice, value) {
        val wanted = if (voice) QUERY_TOKEN else value.replace(QUERY_TOKEN, "").trim()
        if (wanted != value) onValueChange(wanted)
    }
    if (voice) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            QueryChip()
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.fork_vq_spoken_query),
                fontSize = EDITOR_TEXT,
                color = BydTheme.colors.textSecondary,
            )
        }
    } else {
        QueryTokenField(value, onValueChange, tokenAllowed = false, placeholder = placeholder, modifier = modifier, isError = isError)
    }
}
