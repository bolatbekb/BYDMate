package com.bydmate.app.ui.graphite

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.bydmate.app.R
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.ui.severityColor
import com.bydmate.app.fork.nav.ForkNavRequest
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.home.common.fs
import com.bydmate.app.ui.home.common.px

/**
 * The problem-alerts badge for a home's status line: a warning triangle and the active count on a rounded
 * pill in the worst severity's colour (red critical, amber warning); a tap opens Settings › «Предупреждения».
 * Shared by the «Конструктор» status bar and the Graphite top bar, so both read the same, right after the date.
 * Shown only for [Severity.WARNING] and above — the caller gates it. fork-local.
 */
@Composable
fun AlertsBadge(count: Int, worst: Severity, graphite: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(px(28))
    val desc = stringResource(R.string.bricks_alerts_badge_desc)
    // the same build as the mode and «Онлайн» chips beside it: 56 tall, 18/24 padding, a 24 px line icon,
    // a 12 gap, the text 22/500 in the scheme's font (Graphite: grStyle; else the skin's text font)
    val style = if (graphite) {
        grStyle(22f, 500, color = Color.White)
    } else {
        brickText(Color.White, FontWeight.Medium).copy(fontSize = fs(22f))
    }
    Row(
        modifier.height(px(56))
            .clip(shape)
            .background(severityColor(worst), shape)
            .clickable { ForkNavRequest.openAlerts() }
            .padding(start = px(18), end = px(24))
            .semantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.gr_ic_warning), contentDescription = null, tint = Color.White,
            modifier = Modifier.size(px(24)),
        )
        Spacer(Modifier.width(px(12)))
        Text(count.toString(), maxLines = 1, softWrap = false, style = style)
    }
}
