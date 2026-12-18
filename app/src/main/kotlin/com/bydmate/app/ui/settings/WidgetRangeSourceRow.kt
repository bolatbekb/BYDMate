package com.bydmate.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.widget.WidgetRangePrefs
import com.bydmate.app.fork.widget.WidgetRangeSource

/**
 * Settings › Widget: the widget's range — the car's own number or the BYDMate forecast (the variant chosen in
 * «Мой автомобиль», the number the home shows). The widget picks it up live. fork-local.
 */
@Composable
internal fun WidgetRangeSourceRow(enabled: Boolean) {
    val context = LocalContext.current
    val source by remember(context) { WidgetRangePrefs.source(context) }.collectAsStateWithLifecycle()
    val options = WidgetRangeSource.entries
    SettingChipRow(
        title = stringResource(R.string.fork_widget_range_title),
        description = stringResource(R.string.fork_widget_range_desc),
        options = listOf(stringResource(R.string.fork_widget_range_car), stringResource(R.string.fork_widget_range_bydmate)),
        selectedIndex = options.indexOf(source),
        onSelect = { WidgetRangePrefs.set(context, options[it]) },
        enabled = enabled,
    )
}
