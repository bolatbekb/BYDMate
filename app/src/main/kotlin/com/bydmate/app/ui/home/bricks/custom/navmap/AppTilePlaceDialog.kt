package com.bydmate.app.ui.home.bricks.custom.navmap

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.home.bricks.edit.EditScrim
import com.bydmate.app.ui.home.bricks.edit.EditTextKey
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState

/**
 * Before a new app tile is placed (owner 2026-12-24): its two choices — «Отдавать системе» (on by default) and
 * «Запускать сразу» (off) — and how the fingers work in it. «Поставить» places it; the app is picked in the tile's
 * grid after «Готово». A tap beside the card cancels.
 */
@Composable
internal fun AppTilePlaceDialog(onCancel: () -> Unit, onPlace: (giveBack: Boolean, autoStart: Boolean) -> Unit) {
    val p = SkinState.palette
    var giveBack by rememberSaveable { mutableStateOf(true) }
    var autoStart by rememberSaveable { mutableStateOf(false) }
    EditScrim(onCancel) {
        Card(
            modifier = Modifier.align(Alignment.Center).widthIn(min = 460.dp, max = 720.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) {},
            shape = LocalBrickSkin.current.card,
            colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        ) {
            Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(stringResource(R.string.navtile_place_title), style = brickText(p.textPrimary, FontWeight.SemiBold).copy(fontSize = 22.sp))
                CheckRow(giveBack, R.string.navtile_giveback_title, R.string.navtile_giveback_desc) { giveBack = !giveBack }
                CheckRow(autoStart, R.string.navtile_auto_title, R.string.navtile_auto_desc) { autoStart = !autoStart }
                Text(stringResource(R.string.navtile_place_gestures), style = brickText(p.accentTeal, FontWeight.Medium).copy(fontSize = 16.sp))
                Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditTextKey(stringResource(R.string.bricks_edit_cancel), onClick = onCancel)
                    EditTextKey(stringResource(R.string.navtile_place_ok), accent = true) { onPlace(giveBack, autoStart) }
                }
            }
        }
    }
}

@Composable
private fun CheckRow(on: Boolean, title: Int, desc: Int, onToggle: () -> Unit) {
    val p = SkinState.palette
    Row(
        Modifier.clickable(onClick = onToggle).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, contentDescription = null,
            tint = if (on) p.accentTeal else p.textMuted, modifier = Modifier.size(32.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), style = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = 19.sp))
            Text(stringResource(desc), style = brickText(p.textSecondary, FontWeight.Normal).copy(fontSize = 15.sp))
        }
    }
}
