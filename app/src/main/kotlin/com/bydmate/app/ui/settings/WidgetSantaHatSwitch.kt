package com.bydmate.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.bydmate.app.R
import com.bydmate.app.fork.widget.SantaHatPrefs

/** Settings › Widget: the December decoration switch (on by default); the widget picks it up live. fork-local. */
@Composable
internal fun WidgetSantaHatSwitch(enabled: Boolean) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(SantaHatPrefs.isEnabled(context)) }
    SettingToggleRow(
        title = stringResource(R.string.fork_widget_santa_hat),
        description = stringResource(R.string.fork_widget_santa_hat_hint),
        checked = on,
        onCheckedChange = { on = it; SantaHatPrefs.setEnabled(context, it) },
        enabled = enabled,
        traceId = "widget_santa_hat",
    )
}
