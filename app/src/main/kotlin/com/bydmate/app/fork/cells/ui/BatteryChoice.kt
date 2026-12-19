package com.bydmate.app.fork.cells.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.bydmate.app.R
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.theme.BydTheme
import com.bydmate.app.ui.theme.CardBorder
import com.bydmate.app.ui.theme.CardSurface
import com.bydmate.app.ui.theme.CardSurfaceElevated
import com.bydmate.app.ui.theme.ScaledDialogContent
import com.bydmate.app.ui.theme.TextPrimary
import com.bydmate.app.ui.theme.TextSecondary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The «what to open» question, raised by the author's battery cards (their onOpenCells). */
object BatteryChoice {
    private val state = MutableStateFlow(false)
    val open: StateFlow<Boolean> = state.asStateFlow()
    fun show() { state.value = true }
    fun close() { state.value = false }
}

/**
 * «Батарея: что открыть?» — the author's live cells window or the fork's battery check, asked on a tap on the
 * «Машина» battery cards (owner 2026-12-20). fork-local.
 */
@Composable
internal fun BatteryChoiceDialog(onAuthor: () -> Unit, onFork: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        ScaledDialogContent {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.widthIn(max = 640.dp),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.fork_cells_choice_title),
                        color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                    )
                    ChoiceRow(
                        Icons.Outlined.BatteryChargingFull,
                        stringResource(R.string.fork_cells_choice_author),
                        stringResource(R.string.fork_cells_choice_author_desc),
                        onAuthor,
                    )
                    ChoiceRow(
                        Icons.Outlined.QueryStats,
                        stringResource(R.string.fork_cells_choice_fork),
                        stringResource(R.string.fork_cells_choice_fork_desc),
                        onFork,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(shape)
            .background(CardSurfaceElevated, shape).border(1.dp, CardBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = BydTheme.colors.accentGreen, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = TextSecondary, fontSize = 14.sp, lineHeight = 19.sp)
        }
    }
}
