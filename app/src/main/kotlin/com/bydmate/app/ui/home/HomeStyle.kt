package com.bydmate.app.ui.home

import com.bydmate.app.ui.skin.AppLook
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bydmate.app.ui.home.graphite.GraphiteLookState
import com.bydmate.app.ui.home.graphite.GraphiteWarm
import com.bydmate.app.ui.home.graphite.LiveTrip

/** Which home screen the Dashboard tab shows. fork-local; stored in its own prefs file. */
enum class HomeStyle(val id: String, val title: String) {
    STANDARD("standard", "Стандартная"),
    KENWOOD("kenwood", "Стойка KX"),
    ONKYO("onkyo", "Стойка Integra"),
    GRAPHITE("graphite", "Graphite"),
    LAYERS("layers", "Две энергии"),
    BRICKS("bricks", "Моя панель"),
    ;

    companion object {
        /**
         * «Стойка RS» (hybrid) and «Стойка C-Drive» (cdrive) were removed; a profile that still names one
         * opens Graphite. Anything else unknown is the author's screen.
         */
        fun fromId(id: String?): HomeStyle =
            if (id in REMOVED) GRAPHITE else entries.firstOrNull { it.id == id } ?: STANDARD

        internal const val REMOVED_RS = "hybrid"
        private val REMOVED = setOf(REMOVED_RS, "cdrive")
    }
}

object HomeStyleState {
    private const val PREFS = "bydmate_home"
    private const val KEY = "home_style"

    var current: HomeStyle by mutableStateOf(HomeStyle.STANDARD)
        private set

    fun init(context: Context) {
        val id = runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        }.getOrNull()
        current = HomeStyle.fromId(id)
        // A removed style (hybrid, cdrive) or any stale id resolves to another screen; write the real one back.
        if (id != null && id != current.id) select(context, current)
        CassetteRotation.init(context)
        HomeBitmaps.preload(context, current)
        DayMileage.init(context)
        LiveTrip.init(context)
        GraphiteWarm.init(context)
        GraphiteLookState.init(context)
        AppLook.init(context)
        com.bydmate.app.fork.bricks.BricksHomeSettings.init(context)
    }

    fun select(context: Context, style: HomeStyle) {
        current = style
        HomeBitmaps.preload(context, style)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, style.id).apply()
        // the navigator's map tile holds only on «Моя панель»: off it, the navigator goes back home
        com.bydmate.app.fork.navtile.NavTileSession.onHomeStyle()
    }
}
