package com.bydmate.app.fork.bricks

import android.content.Context
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.GraphiteTile

/**
 * fork: the home screens retired for their bricks (owner 2026-12-10). The Graphite and «Две энергии» homes live on as
 * the «Graphite» and «Две энергии» bricks of «Моя панель»; whoever had one, and the stacks once moved to Graphite
 * («Стойка RS», «Стойка C-Drive»), opens «Моя панель» with that brick first ([BrickLayoutStore.requestFrontTile]).
 */
object RetiredHomes {
    private const val HOME_PREFS = "bydmate_home"

    /** The Graphite home's «Плеер слева» and «Погода вместо фото»; carried into the brick, then dropped. */
    private const val KEY_MEDIA_LEFT = "graphite_media_left"
    private const val KEY_WEATHER = "weather_card"

    private val TILES = mapOf(
        "graphite" to BrickTypes.GRAPHITE,
        "hybrid" to BrickTypes.GRAPHITE,
        "cdrive" to BrickTypes.GRAPHITE,
        "layers" to BrickTypes.TWO_ENERGIES,
    )

    /** The brick standing for the retired home [homeId]; null for a home that is still offered, or none. */
    fun tileFor(homeId: String?): String? = TILES[homeId]

    /** Once, when the stored home [homeId] is a retired one: its brick goes first on «Моя панель». */
    fun migrate(context: Context, homeId: String?) {
        val tile = tileFor(homeId) ?: return
        runCatching {
            val home = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
            val extra = if (tile == BrickTypes.GRAPHITE) {
                GraphiteTile.fromHome(home.getBoolean(KEY_MEDIA_LEFT, false), home.getBoolean(KEY_WEATHER, false))
                    .write(emptyMap())
            } else {
                emptyMap()
            }
            BrickLayoutStore(context.getSharedPreferences(BrickLayoutStore.PREFS_NAME, Context.MODE_PRIVATE))
                .requestFrontTile(tile, extra)
            home.edit().remove(KEY_MEDIA_LEFT).remove(KEY_WEATHER).apply()
        }
    }
}
