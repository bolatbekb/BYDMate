package com.bydmate.app.ui.home.bricks.custom.navmap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.edit.EditTextKey
import com.bydmate.app.ui.home.bricks.edit.RowNote
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.NavMap

/** «Сменить приложение» in the app tile's settings: the tile forgets its app and shows the app grid again (after «Готово»). */
@Composable
internal fun AppTileChangeRow(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    val s = instance.settings
    val chosen = s.extra[NavMap.KEY_APP] != ""
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EditTextKey(stringResource(R.string.navtile_change_app), enabled = chosen) {
            onChange(s.copy(extra = s.extra + (NavMap.KEY_APP to "")))
        }
        RowNote(stringResource(R.string.navtile_change_app_desc))
    }
}
