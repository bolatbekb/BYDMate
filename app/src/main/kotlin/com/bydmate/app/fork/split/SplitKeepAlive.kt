package com.bydmate.app.fork.split

import com.bydmate.app.data.automation.RouteNavigatorUris

// fork: the split never force-stops a navigator. The author's split kills a pane app whose window will not turn
// freeform and starts it again; for a navigator that drops the route guidance and reads as a crash (car log
// 2026-12-27: Я.Музыка Car + the navigator, recents fallback). A navigator is left running as it is.

object SplitKeepAlive {
    /** Every navigator BYDMate knows (the route navigator choices and their package variants). */
    val NAVIGATORS: Set<String> = RouteNavigatorUris.UI_ORDER.flatMap(RouteNavigatorUris::packagesOf).toSet()

    fun protects(pkg: String): Boolean = pkg in NAVIGATORS
}
