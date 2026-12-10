package com.bydmate.app.ui.home

import com.bydmate.app.ui.skin.AppLook
import android.content.Context
import com.bydmate.app.fork.bricks.RetiredHomes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bydmate.app.ui.home.graphite.GraphiteWarm
import com.bydmate.app.ui.home.graphite.LiveTrip

/** Which home screen the Dashboard tab shows. fork-local; stored in its own prefs file. */
enum class HomeStyle(val id: String, val title: String) {
    STANDARD("standard", "Стандартная"),
    KENWOOD("kenwood", "Стойка KX"),
    ONKYO("onkyo", "Стойка Integra"),
    BRICKS("bricks", "Моя панель"),
    ;

    companion object {
        /**
         * The retired homes (Graphite, «Две энергии», and the stacks «Стойка RS» and «Стойка C-Drive») open
         * «Моя панель» with their brick ([RetiredHomes]). Anything else unknown is the author's screen.
         */
        fun fromId(id: String?): HomeStyle =
            if (RetiredHomes.tileFor(id) != null) BRICKS else entries.firstOrNull { it.id == id } ?: STANDARD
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
        // A retired home or any stale id resolves to another screen: a retired home's brick goes first on
        // «Моя панель» (once: the real id is written back).
        if (id != null && id != current.id) {
            RetiredHomes.migrate(context, id)
            select(context, current)
        }
        CassetteRotation.init(context)
        HomeBitmaps.preload(context, current)
        DayMileage.init(context)
        LiveTrip.init(context)
        GraphiteWarm.init(context)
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
