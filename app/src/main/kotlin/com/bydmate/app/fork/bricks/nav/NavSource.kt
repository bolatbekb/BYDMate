package com.bydmate.app.fork.bricks.nav

import android.content.Context
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.bricks.data.retrying
import com.bydmate.app.navdata.NavGuidanceHub
import com.bydmate.bricks.NavInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/**
 * The navigator's guidance for the navigator brick (Ruling 14): the app's existing guidance snapshot
 * ([NavGuidanceHub.snapshot], read only), polled every [POLL_MS] while the brick collects it. In demo mode
 * a synthetic route ([demoNav]) instead. No new system access.
 */
object NavSource {
    const val POLL_MS = 1_000L

    fun flow(context: Context): Flow<NavInfo?> {
        val app = context.applicationContext
        return flow {
            val demo = DemoMode.isOn(app)
            while (true) {
                val now = System.currentTimeMillis()
                emit(if (demo) demoNav(now) else fromHub(NavGuidanceHub.snapshot(now)))
                delay(POLL_MS)
            }
        }.retrying("nav", null).flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    private fun fromHub(s: NavGuidanceHub.Snapshot): NavInfo =
        NavInfo(s.active, s.maneuverGaode, s.distanceMeters, s.road, s.etaSeconds, s.totalDistMeters)
}

private const val DEMO_CYCLE_S = 180L
private const val DEMO_LEG_S = 45
private const val DEMO_ETA_S = 1800
private const val DEMO_ROUTE_M = 12_000
private const val DEMO_M_PER_S = 60

/** One leg of the demo route: the manoeuvre code, the metres to it at the leg's start, and the next street. */
private class DemoLeg(val code: Int, val startM: Int, val street: String)

private val DEMO_LEGS = listOf(
    DemoLeg(1, 800, "ул. Ленина"),
    DemoLeg(11, 2400, "пр. Мира"),
    DemoLeg(13, 600, "Кольцевая"),
    DemoLeg(2, 300, "ул. Садовая"),
)

/**
 * The demo mode's route: a 180 s cycle of four 45 s legs (left, straight, roundabout, right), each counting
 * its distance down to 0; the ETA is 1800 − t s and the distance left 12 000 − 60·t m.
 */
internal fun demoNav(nowMs: Long): NavInfo {
    val t = Math.floorMod(nowMs / 1000L, DEMO_CYCLE_S).toInt()
    val leg = DEMO_LEGS[t / DEMO_LEG_S]
    val into = t % DEMO_LEG_S
    return NavInfo(
        active = true,
        code = leg.code,
        distanceM = leg.startM * (DEMO_LEG_S - into) / DEMO_LEG_S,
        street = leg.street,
        etaSec = DEMO_ETA_S - t,
        remainM = DEMO_ROUTE_M - DEMO_M_PER_S * t,
    )
}
