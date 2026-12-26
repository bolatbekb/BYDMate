package com.bydmate.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.bydmate.app.fork.automation.STREAMTUBE_PACKAGE
import com.bydmate.app.fork.automation.YoutubeApp
import com.bydmate.app.fork.automation.YoutubeAppPrefs
import com.bydmate.app.fork.automation.isLaunchable
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.skin.RoundedCornerShape
import com.bydmate.app.ui.theme.CardSurfaceElevated

/** Voice settings: the app the YouTube commands go to (auto / StreamTube / YouTube). fork-local. */
@Composable
internal fun YoutubeAppBlock() {
    val context = LocalContext.current
    var choice by remember { mutableStateOf(YoutubeAppPrefs.get(context)) }
    val missing = remember { !isLaunchable(context, STREAMTUBE_PACKAGE) }
    val apps = YoutubeApp.entries
    val labels = listOf(
        stringResource(R.string.fork_yt_app_auto),
        stringResource(R.string.fork_yt_app_streamtube),
        stringResource(R.string.fork_yt_app_youtube),
    )
    val desc = stringResource(R.string.fork_yt_app_desc) +
        if (missing) " " + stringResource(R.string.fork_yt_app_missing) else ""
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurfaceElevated),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            SettingChipRow(
                title = stringResource(R.string.fork_yt_app_title),
                description = desc,
                options = labels,
                selectedIndex = apps.indexOf(choice),
                onSelect = { i ->
                    choice = apps[i]
                    YoutubeAppPrefs.set(context, apps[i])
                },
            )
        }
    }
}
