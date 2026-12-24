package com.bydmate.app.ui.graphite

import com.bydmate.app.ui.skin.AppLook
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.fork.weather.WeatherLocation
import com.bydmate.app.fork.weather.WeatherRuntime
import com.bydmate.app.ui.home.bricks.WxEmpty
import com.bydmate.app.ui.home.bricks.rememberWeatherState
import com.bydmate.app.ui.home.bricks.rememberWxFaceData
import com.bydmate.app.ui.home.bricks.wx.WxGlowLayer
import com.bydmate.app.ui.home.bricks.wx.WxMockFace
import com.bydmate.app.ui.home.bricks.wx.WxTitleLook
import com.bydmate.app.ui.home.common.px
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.WxArrangement
import com.bydmate.bricks.graphiteArrangement
import com.bydmate.bricks.query
import com.bydmate.bricks.wxMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The weather block of the «Graphite» brick (its low place, chosen in the brick's panel): the
 * «Погода» brick's face ([WxMockFace]) over its glow, laid out by the slot's shape ([graphiteArrangement]: the
 * centre slot is always 846 × 404 design px, 2.09:1, so FULL — WIDE's one row needs 2.43:1), in the home's font
 * and no text under the home's 19 px ([GR_WX_MIN_TEXT]). The place is the app-wide location ([WeatherLocation]).
 * Fetches only while it is composed and the home is started (not chosen, nothing here runs). Without a report: the grey cloud and the issue, or «—».
 */
@Composable
fun GraphiteWeatherCard(modifier: Modifier, fetch: Boolean = true, arrangement: WxArrangement? = null) {
    val p = LocalGr.current
    val appContext = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val setting by WeatherLocation.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { WeatherRuntime.ensureLoaded(appContext) } }
    // [fetch] off and a fixed [arrangement]: the «Graphite» brick, whose home (BricksHome, hasWeatherBrick) runs the
    // one fetch loop and whose widened row must not change the face the place has on the home
    if (fetch) {
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { WeatherRuntime.run(appContext) }
        }
    }
    val st = rememberWeatherState(setting.query().key)
    val data = rememberWxFaceData(st)
    val font = grTextFont(AppLook.font)
    BoxWithConstraints(modifier.grCard(p)) {
        val arrangement = arrangement ?: graphiteArrangement(maxWidth.value, maxHeight.value)
        if (data == null) {
            val shape = if (arrangement == WxArrangement.WIDE) SizeShape.ROW else SizeShape.BOX
            Box(Modifier.fillMaxSize().padding(horizontal = px(34), vertical = px(30))) { WxEmpty(shape, st?.issue, font, GR_WX_MIN_TEXT) }
        } else {
            WxGlowLayer(wxMood(data.now.cond, data.now.isDay), Modifier.matchParentSize(), arrangement)
            WxMockFace(
                data, arrangement, font, Modifier.fillMaxSize(), minTextPx = GR_WX_MIN_TEXT,
                titleLook = WxTitleLook(p.textSecondary, FontWeight(GR_TITLE_WEIGHT)),
            )
        }
    }
}

/** The Graphite home's smallest text (design px, FitText's unit): nothing under 19. */
internal const val GR_WX_MIN_TEXT = 19f

/** The weight of the Graphite cards' titles («Снаружи», «Салон»: grStyle 450). */
private const val GR_TITLE_WEIGHT = 450

/** The Graphite home's text font: Inter, or the system one (Roboto) under DiLink, as [grStyle] sets text. */
internal fun grTextFont(font: GrFont): FontFamily = if (font == GrFont.DILINK) FontFamily.Default else GrInter
