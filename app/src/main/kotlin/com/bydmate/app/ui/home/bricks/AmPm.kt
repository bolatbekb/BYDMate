package com.bydmate.app.ui.home.bricks

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.bydmate.app.R

/** Chinese puts the AM/PM mark before the time («下午3:05»); the other app languages after it («3:05 PM»). */
internal fun amPmFirst(language: String): Boolean = language == "zh"

/** [time] with the 12-hour [mark] (null on a 24-hour clock) on the side [language] puts it. */
internal fun withAmPm(time: String, mark: String?, language: String): String = when {
    mark == null -> time
    amPmFirst(language) -> "$mark$time"
    else -> "$time $mark"
}

/** The app language of the screen (the per-app locale MainActivity provides). */
@Composable
internal fun appLanguage(): String = LocalConfiguration.current.locales[0].language

/** [time] with the AM/PM mark for [pm] (null: a 24-hour clock, no mark) in the app language's order. */
@Composable
internal fun amPmText(time: String, pm: Boolean?): String {
    val mark = pm?.let { stringResource(if (it) R.string.bricks_clock_pm else R.string.bricks_clock_am) }
    return withAmPm(time, mark, appLanguage())
}
