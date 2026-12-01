package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.clockStyleRes
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.ClockStyle

/** «Стиль» of a «Дата и время» brick: one item, the styles as chips. */
internal fun LazyListScope.clockItems(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    item(key = "clockStyle") { ClockStyleRow(instance, onChange) }
}

/** The clock's styles (ruling 14) as keys; the chosen one is in the accent. Writes `extra["style"]`. */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun ClockStyleRow(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    val s = instance.settings
    val chosen = ClockStyle.of(s.extra)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.bricks_set_clock_style))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (style in ClockStyle.entries) {
                EditTextKey(stringResource(clockStyleRes(style)), accent = style == chosen) {
                    onChange(s.copy(extra = s.extra + (ClockStyle.EXTRA_KEY to style.id)))
                }
            }
        }
    }
}
