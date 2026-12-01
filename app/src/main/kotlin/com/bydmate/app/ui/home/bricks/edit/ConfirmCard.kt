package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState

/** The height of an editor key with a word on it (bar, sheets, confirm cards). */
internal val EDIT_KEY_H = 44.dp

/** A key that cannot be used here is drawn this faint. */
internal const val EDIT_OFF_ALPHA = 0.35f

/** The shade over the home behind a sheet or a confirm card: the skin's darkest background colour. */
private const val SCRIM_ALPHA = 0.55f

/**
 * A question of the editor: [text] with two answers, [no] on the left, [yes] (in the accent) on the
 * right. A tap beside the card only closes it.
 */
internal class EditAsk(
    val text: Int,
    val no: Int,
    val yes: Int,
    val onNo: () -> Unit,
    val onYes: () -> Unit,
)

/** The shade over the whole home, a tap on it calls [onDismiss]; [content] sits on it. */
@Composable
internal fun EditScrim(onDismiss: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val p = SkinState.palette
    Box(
        Modifier.fillMaxSize()
            .background(p.navyDark.copy(alpha = SCRIM_ALPHA))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        content = content,
    )
}

/** [ask] as a skin card in the middle of the home; either answer, or a tap beside it, closes it ([onClose]). */
@Composable
internal fun ConfirmCard(ask: EditAsk, onClose: () -> Unit) {
    val p = SkinState.palette
    EditScrim(onClose) {
        Card(
            modifier = Modifier.align(Alignment.Center).widthIn(min = 420.dp, max = 640.dp)
                // The card takes its own taps, so they do not reach the shade under it.
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            shape = LocalBrickSkin.current.card,
            colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        ) {
            Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text(
                    stringResource(ask.text),
                    style = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = 22.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditTextKey(stringResource(ask.no)) { onClose(); ask.onNo() }
                    EditTextKey(stringResource(ask.yes), accent = true) { onClose(); ask.onYes() }
                }
            }
        }
    }
}

/**
 * A key with a word on it, of the skin's card and key corners: [accent] outlines it and colours the
 * word in the accent; off ([enabled] false) it is faint and takes no taps.
 */
@Composable
internal fun EditTextKey(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val p = SkinState.palette
    val color = if (accent) p.accentGreen else p.textPrimary
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(EDIT_KEY_H).alpha(if (enabled) 1f else EDIT_OFF_ALPHA),
        shape = LocalBrickSkin.current.key,
        colors = CardDefaults.cardColors(
            containerColor = p.cardSurface, contentColor = color,
            disabledContainerColor = p.cardSurface, disabledContentColor = color,
        ),
        border = if (accent) BorderStroke(2.dp, p.accentGreen) else null,
    ) {
        Box(Modifier.fillMaxHeight().padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            Text(text, style = brickText(color, FontWeight.SemiBold).copy(fontSize = 18.sp), maxLines = 1)
        }
    }
}
