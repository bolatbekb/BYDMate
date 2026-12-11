package com.bydmate.app.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.theme.AccentBlue
import com.bydmate.app.ui.theme.TextSecondary

// fork-local. The fork's rows inside the author's Settings sections (5.0.0 layout); each section calls them from one
// marked line.

/** Settings › Help & About › Updates: opt-in to test (nightly/prerelease) builds, off by default. */
@Composable
internal fun ForkNightlyToggleRow(state: SettingsUiState, viewModel: SettingsViewModel) {
    SettingDivider()
    SettingToggleRow(
        title = stringResource(R.string.fork_update_nightly_toggle_label),
        traceId = "update_nightly",
        description = stringResource(R.string.fork_update_nightly_toggle_description),
        checked = state.nightlyUpdates,
        onCheckedChange = { viewModel.setNightlyUpdates(it) },
    )
}

/** Settings › Help & About › Updates: the update already downloaded in the background, with «install now». */
@Composable
internal fun ForkUpdateReadyRows() {
    SettingDivider()
    UpdateReadyRow()
}

/** Settings › Help & About › About: the fork's own repo first, and AndyShaman's as the upstream it is based on. */
@Composable
internal fun ForkAboutLinks() {
    val context = LocalContext.current
    Text(
        text = stringResource(R.string.fork_about_repo),
        color = AccentBlue,
        fontSize = 14.sp,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FORK_REPO_URL))) },
    )
    Text(
        text = stringResource(R.string.fork_about_based_on),
        color = TextSecondary,
        fontSize = 12.sp,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier.clickable {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UPSTREAM_REPO_URL)))
        },
    )
}

/** Settings › Help & About, after the author's cards: demo mode and the screenshot tool. */
@Composable
internal fun ForkHelpAboutBlocks() {
    DemoModeBlock()
    ScreenshotBlock()
}

private const val FORK_REPO_URL = "https://github.com/bolatbekb/BYDMate"
private const val UPSTREAM_REPO_URL = "https://github.com/AndyShaman/BYDMate"
