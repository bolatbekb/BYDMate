package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.EditSession
import com.bydmate.bricks.Pages

/** The edit top bar takes the status line's place, this tall (ruling 18). */
internal val EDIT_BAR_H = 56.dp

/** A page dot: its tap target and the dot drawn in it. */
private val DOT_TAP = 32.dp
private val DOT = 10.dp

/**
 * The editor's top bar, a skin card strip: «＋ Добавить» ([onAdd]), «Шаблоны» ([onTemplates]), «Упорядочить»
 * or «Вернуть», the pages (a tap on a dot opens that page; the current page's chip moves it with ◀ ▶ and
 * deletes it with 🗑, a page with bricks only after [onAsk]), «＋ страница», «Отмена» ([onCancel]) and
 * «Готово» ([onDone]). Every change of the session goes to [onSession]; a refusal to [onHint].
 */
@Composable
// the session and the car type, its seven actions; the car type is for the templates list, which
// the bar opens through onTemplates, so the bar itself draws the same keys on both
@Suppress("LongParameterList", "UNUSED_PARAMETER", "UnusedParameter")
internal fun EditBar(
    session: EditSession,
    isPhev: Boolean,
    onSession: (EditSession) -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    onAdd: () -> Unit,
    onTemplates: () -> Unit,
    onSettings: () -> Unit = {},
    onHint: (Int) -> Unit = {},
    onAsk: (EditAsk) -> Unit = {},
) {
    val p = SkinState.palette
    Card(
        modifier = Modifier.fillMaxWidth().height(EDIT_BAR_H),
        shape = LocalBrickSkin.current.card,
        colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
        // a narrow bar (split screen) keeps only the gear of «Настройки»
        val roomy = maxWidth >= SETTINGS_WORD_MIN_W
        Row(
            Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditTextKey(stringResource(R.string.bricks_edit_add), onClick = onAdd)
            EditTextKey(stringResource(R.string.bricks_edit_templates), onClick = onTemplates)
            EditIconKey(Icons.Outlined.Settings, stringResource(R.string.bricks_edit_settings), showText = roomy, onClick = onSettings)
            Spacer(Modifier.weight(1f))
            PageIndicator(session, onSession, onAsk)
            EditIconKey(Icons.Outlined.NoteAdd, stringResource(R.string.bricks_edit_add_page), showText = false) {
                val next = Pages.add(session.current)
                if (next == null) {
                    onHint(R.string.bricks_edit_max_pages)
                } else {
                    onSession(session.apply(next).onPage(next.pages.lastIndex))
                }
            }
            Spacer(Modifier.weight(1f))
            EditTextKey(stringResource(R.string.bricks_edit_cancel), onClick = onCancel)
            EditTextKey(stringResource(R.string.bricks_edit_done), accent = true, onClick = onDone)
        }
        }
    }
}

/** The bar's width from which «Настройки» has its word beside the gear. */
private val SETTINGS_WORD_MIN_W = 1000.dp

/** A key with an icon and, when [showText], a word after it; the word is the icon's description either way. */
@Composable
private fun EditIconKey(icon: ImageVector, text: String, showText: Boolean, onClick: () -> Unit) {
    val p = SkinState.palette
    Card(
        onClick = onClick,
        modifier = Modifier.height(EDIT_KEY_H),
        shape = LocalBrickSkin.current.key,
        colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
    ) {
        Row(
            Modifier.fillMaxHeight().padding(horizontal = if (showText) 16.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = text, tint = p.textPrimary, modifier = Modifier.size(26.dp))
            if (showText) Text(text, style = brickText(p.textPrimary, FontWeight.SemiBold).copy(fontSize = 18.sp), maxLines = 1)
        }
    }
}

/** A dot per page; the current page is a chip with ◀, its number, ▶ and 🗑. */
@Composable
private fun PageIndicator(session: EditSession, onSession: (EditSession) -> Unit, onAsk: (EditAsk) -> Unit) {
    val p = SkinState.palette
    val pages = session.current.pages
    val cur = session.page
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in pages.indices) {
            if (i != cur) {
                Box(
                    Modifier.size(DOT_TAP).clickable { onSession(session.onPage(i)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(DOT).background(p.textMuted.copy(alpha = 0.6f), CircleShape))
                }
                continue
            }
            Card(
                modifier = Modifier.height(EDIT_KEY_H),
                shape = LocalBrickSkin.current.key,
                colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
                border = BorderStroke(2.dp, p.accentGreen),
            ) {
                Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                    PageKey(Icons.AutoMirrored.Filled.KeyboardArrowLeft, R.string.bricks_edit_page_left, cur > 0) {
                        onSession(session.apply(Pages.move(session.current, cur, cur - 1)).onPage(cur - 1))
                    }
                    Text(
                        "${cur + 1}",
                        style = brickText(p.accentGreen, FontWeight.Bold).copy(fontSize = 18.sp),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    val canRight = cur < pages.lastIndex
                    PageKey(Icons.AutoMirrored.Filled.KeyboardArrowRight, R.string.bricks_edit_page_right, canRight) {
                        onSession(session.apply(Pages.move(session.current, cur, cur + 1)).onPage(cur + 1))
                    }
                    PageKey(Icons.Filled.Delete, R.string.bricks_edit_delete_page, pages.size > 1) {
                        val remove = {
                            Pages.remove(session.current, cur)?.let { onSession(session.apply(it).onPage(cur)) }
                        }
                        if (pages[cur].bricks.isEmpty()) {
                            remove()
                        } else {
                            onAsk(
                                EditAsk(
                                    R.string.bricks_edit_delete_page_confirm,
                                    no = R.string.bricks_edit_cancel, yes = R.string.bricks_edit_delete,
                                    onNo = {}, onYes = { remove() },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** An icon key inside the page chip; off it is faint and takes no taps. */
@Composable
private fun PageKey(icon: ImageVector, label: Int, enabled: Boolean, onClick: () -> Unit) {
    val p = SkinState.palette
    Box(
        Modifier.size(EDIT_KEY_H).alpha(if (enabled) 1f else EDIT_OFF_ALPHA)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = stringResource(label), tint = p.textPrimary, modifier = Modifier.size(24.dp))
    }
}
