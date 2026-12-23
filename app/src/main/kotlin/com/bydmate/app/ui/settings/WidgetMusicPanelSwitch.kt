package com.bydmate.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.widget.WidgetMusicPanelPrefs

/** fork: «Панель плеера» of the floating widget — the player panel beside the card, off by default. */
@Composable
internal fun WidgetMusicPanelSwitch(enabled: Boolean) {
    val context = LocalContext.current
    val on by remember(context) { WidgetMusicPanelPrefs.enabled(context) }.collectAsStateWithLifecycle()
    SettingToggleRow(
        title = stringResource(R.string.fork_widget_music_panel),
        description = stringResource(R.string.fork_widget_music_panel_hint),
        checked = on == true,
        onCheckedChange = { WidgetMusicPanelPrefs.setEnabled(context, it) },
        enabled = enabled,
        traceId = "widget_music_panel",
    )
}
