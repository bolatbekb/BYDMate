package com.bydmate.app.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.fork.look.LookSnapshot
import com.bydmate.app.fork.look.LookSnapshots
import com.bydmate.app.ui.components.AppAlertDialog
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.OutlinedTextField
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.skin.TextButton
import com.bydmate.app.ui.theme.CardSurfaceElevated
import java.text.DateFormat
import java.util.Date

/**
 * Settings › Appearance: named snapshots of «Моя панель» and the look (theme, colour scheme, «Оформление»).
 * «Вернуть» puts one back and restarts the app, as a backup restore does. fork-local.
 */
@Composable
internal fun LookSnapshotsBlock() {
    val context = LocalContext.current
    var snaps by remember { mutableStateOf(LookSnapshots.list(context)) }
    var naming by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf<LookSnapshot?>(null) }
    SectionHeader(text = stringResource(R.string.fork_look_snap_header))
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            SettingActionRow(
                title = stringResource(R.string.fork_look_snap_save_title),
                description = stringResource(R.string.fork_look_snap_save_desc, LookSnapshots.MAX),
                buttonLabel = stringResource(R.string.fork_look_snap_save),
                onClick = { naming = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date()) },
                style = SettingButtonStyle.Primary,
            )
            snaps.forEach { s ->
                SettingDivider()
                SettingActionRow(
                    title = s.name,
                    description = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(s.createdAt)),
                    buttonLabel = stringResource(R.string.fork_look_snap_restore),
                    onClick = { restoring = s },
                    secondButtonLabel = stringResource(R.string.fork_look_snap_delete),
                    onSecondClick = {
                        LookSnapshots.delete(context, s.id)
                        snaps = LookSnapshots.list(context)
                    },
                )
            }
        }
    }
    naming?.let { initial ->
        var name by remember(initial) { mutableStateOf(initial) }
        AppAlertDialog(
            onDismissRequest = { naming = null },
            title = { Text(stringResource(R.string.fork_look_snap_save_title)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.fork_look_snap_name)) },
                    keyboardOptions = KeyboardOptions.Default,
                )
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    LookSnapshots.save(context, name)
                    snaps = LookSnapshots.list(context)
                    naming = null
                }) { Text(stringResource(R.string.fork_look_snap_save)) }
            },
            dismissButton = { TextButton(onClick = { naming = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
    restoring?.let { s ->
        AppAlertDialog(
            onDismissRequest = { restoring = null },
            title = { Text(stringResource(R.string.fork_look_snap_restore_title, s.name)) },
            text = { Text(stringResource(R.string.fork_look_snap_restore_desc)) },
            confirmButton = {
                TextButton(onClick = { if (LookSnapshots.restore(context, s.id)) restartApp(context) else restoring = null }) {
                    Text(stringResource(R.string.fork_look_snap_restore))
                }
            },
            dismissButton = { TextButton(onClick = { restoring = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

/** The same restart a backup restore does: the restored prefs are read fresh by every theme and the panel. */
private fun restartApp(context: Context) {
    context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        ?.let(context::startActivity)
    Runtime.getRuntime().exit(0)
}
