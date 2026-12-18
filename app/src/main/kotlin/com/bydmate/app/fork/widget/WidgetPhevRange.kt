package com.bydmate.app.fork.widget

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/*
 * The floating widget on a PHEV (owner, 2026-12-19): the total range (battery + fuel) big in the centre, the two
 * parts — ⚡ battery and ⛽ fuel — on two smaller lines at the right. The author's widget showed the battery km in the
 * centre and no total. fork-local.
 */

/** «~637» from the battery and fuel km; a missing part counts as nothing, none known is «~—». */
fun widgetPhevTotalText(evKm: Double?, fuelKm: Int?): String {
    if (evKm == null && fuelKm == null) return "~—"
    return "~" + ((evKm ?: 0.0) + (fuelKm ?: 0)).roundToInt()
}

/** Whole km, «—» when unknown. */
fun widgetKmText(km: Double?): String = km?.roundToInt()?.toString() ?: "—"

/** «⚡ 97»: the battery line above the fuel one, in the size of the fuel line on a PHEV. */
@Composable
fun WidgetEvLine(text: String, iconTint: Color, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Bolt, contentDescription = null, tint = iconTint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(3.dp))
        Text(
            text = text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace,
            color = textColor, maxLines = 1, softWrap = false,
        )
    }
}
