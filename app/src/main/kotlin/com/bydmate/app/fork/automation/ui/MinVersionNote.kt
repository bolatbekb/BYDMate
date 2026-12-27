package com.bydmate.app.fork.automation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.fork.automation.installedVersion
import com.bydmate.app.fork.automation.outdatedVersion
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.theme.BydTheme

// fork: voice query — «Нужна <app> <min> или новее»; an older installed version in the warning colour.

@Composable
fun MinVersionNote(appName: String, pkg: String, min: String, fontSize: TextUnit = 12.sp) {
    val context = LocalContext.current
    val old = remember(pkg, min) { outdatedVersion(installedVersion(context, pkg), min) }
    val colors = BydTheme.colors
    if (old != null) {
        Text(stringResource(R.string.fork_min_version_update, old, min), fontSize = fontSize, color = colors.accentOrange)
    } else {
        Text(stringResource(R.string.fork_min_version_need, appName, min), fontSize = fontSize, color = colors.textMuted)
    }
}
