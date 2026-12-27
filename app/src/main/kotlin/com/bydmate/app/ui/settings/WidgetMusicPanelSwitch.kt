package com.bydmate.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.widget.MusicPanelSidePref
import com.bydmate.app.fork.widget.MusicPanelStyle
import com.bydmate.app.fork.widget.WidgetMusicPanelPrefs

/**
 * fork: «Панель плеера» of the floating widget — the player panel beside the card, off by default; with it on, its look
 * (twin / strip) and the side (owner 2026-12-27).
 */
@Composable
internal fun WidgetMusicPanelSwitch(enabled: Boolean) {
    val context = LocalContext.current
    val on by remember(context) { WidgetMusicPanelPrefs.enabled(context) }.collectAsStateWithLifecycle()
    val look by remember(context) { WidgetMusicPanelPrefs.look(context) }.collectAsStateWithLifecycle()
    SettingToggleRow(
        title = stringResource(R.string.fork_widget_music_panel),
        description = stringResource(R.string.fork_widget_music_panel_hint),
        checked = on == true,
        onCheckedChange = { WidgetMusicPanelPrefs.setEnabled(context, it) },
        enabled = enabled,
        traceId = "widget_music_panel",
    )
    if (on != true) return
    val (style, side) = look ?: return
    val styles = MusicPanelStyle.entries
    SettingChipRow(
        title = stringResource(R.string.fork_widget_music_panel_look),
        options = styles.map { stringResource(it.label) },
        selectedIndex = styles.indexOf(style),
        onSelect = { WidgetMusicPanelPrefs.setStyle(context, styles[it]) },
        enabled = enabled,
    )
    val sides = style.sides
    SettingChipRow(
        title = stringResource(R.string.fork_widget_music_panel_side),
        options = sides.map { stringResource(it.label) },
        selectedIndex = sides.indexOf(side),
        onSelect = { WidgetMusicPanelPrefs.setSide(context, sides[it]) },
        enabled = enabled,
    )
}

private val MusicPanelStyle.label: Int
    @StringRes get() = when (this) {
        MusicPanelStyle.TWIN -> R.string.fork_widget_music_panel_twin
        MusicPanelStyle.STRIP -> R.string.fork_widget_music_panel_strip
    }

private val MusicPanelSidePref.label: Int
    @StringRes get() = when (this) {
        MusicPanelSidePref.AUTO -> R.string.fork_widget_music_panel_auto
        MusicPanelSidePref.RIGHT -> R.string.fork_widget_music_panel_right
        MusicPanelSidePref.LEFT -> R.string.fork_widget_music_panel_left
        MusicPanelSidePref.BELOW -> R.string.fork_widget_music_panel_below
        MusicPanelSidePref.ABOVE -> R.string.fork_widget_music_panel_above
    }
