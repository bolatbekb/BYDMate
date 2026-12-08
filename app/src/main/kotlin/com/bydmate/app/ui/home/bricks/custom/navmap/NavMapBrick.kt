package com.bydmate.app.ui.home.bricks.custom.navmap

import android.content.Context
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.navtile.NavTileSession
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.bricks.LocalBrickEditing
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.NavMapShown
import com.bydmate.bricks.navMapAuto

/** Whether the page this brick is on is the one on screen (the home's pager settled on it, no edit session). */
internal val LocalBrickPageActive: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** The one live navigator's map of the saved layout ([com.bydmate.bricks.NavMap.liveBrickId]); null: none. */
internal val LocalNavMapLiveId: ProvidableCompositionLocal<String?> = compositionLocalOf { null }

/**
 * «Карта навигатора» (trial, spec 2026-12-08): the navigator chosen in BYDMate, live, in half the page — picture
 * only. The live copy is the first one of the saved layout, on the page on screen, outside the editor; every other
 * copy, the editor, the catalog and the settings preview show a still placeholder. Over the picture, while it is not
 * live, the reason: not running (with «Открыть навигатор»), opening, on the cluster, in a split, failed («Повторить»).
 */
@Composable
internal fun NavMapBrick(instance: BrickInstance) {
    val live = !LocalBrickEditing.current && LocalBrickPageActive.current && LocalNavMapLiveId.current == instance.id
    BrickCard {
        if (live) {
            NavMapLive(navMapAuto(instance.settings.extra))
        } else {
            NavMapNote(stringResource(R.string.navtile_preview), null) {}
        }
    }
}

@Composable
private fun NavMapLive(auto: Boolean) {
    val app = LocalContext.current.applicationContext
    val state by NavTileSession.state.collectAsStateWithLifecycle()
    DisposableEffect(auto) {
        NavTileSession.onVisible(app, auto)
        onDispose { NavTileSession.onHidden() }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { navTexture(it, app) }, modifier = Modifier.fillMaxSize())
        if (state != NavMapShown.LIVE) {
            val (text, button) = when (state) {
                NavMapShown.NOT_RUNNING -> R.string.navtile_not_running to R.string.navtile_open
                NavMapShown.OPENING -> R.string.navtile_opening to null
                NavMapShown.ON_CLUSTER -> R.string.navtile_on_cluster to null
                NavMapShown.IN_SPLIT -> R.string.navtile_in_split to null
                NavMapShown.FAILED -> R.string.navtile_failed to R.string.navtile_retry
                NavMapShown.LIVE -> R.string.navtile_preview to null
            }
            NavMapNote(stringResource(text), button?.let { stringResource(it) }) { NavTileSession.open(app) }
        }
    }
}

/** The TextureView that shows the session's kept texture; its own first texture becomes the kept one. */
private fun navTexture(context: Context, app: Context): TextureView = TextureView(context).apply {
    NavTileSession.keptTexture()?.let { setSurfaceTexture(it) }
    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = NavTileSession.adopt(app, st, w, h)
        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = NavTileSession.adopt(app, st, w, h)

        // ours is kept for the next view: the navigator keeps drawing into it while the tile is away
        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = !NavTileSession.keeps(st)
        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
    }
}

/** The placeholder: the navigator's sign, [text], and a [button] that calls [onButton] when given. */
@Composable
private fun NavMapNote(text: String, button: String?, onButton: () -> Unit) {
    val p = SkinState.palette
    Box(Modifier.fillMaxSize().background(p.cardSurface), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Icon(
                painterResource(R.drawable.bricks_nav_straight), contentDescription = null, tint = p.accentTeal,
                modifier = Modifier.size(56.dp),
            )
            Text(
                stringResource(R.string.bricks_title_navmap).uppercase(),
                style = brickText(p.textMuted, FontWeight.SemiBold).copy(fontSize = 13.sp, letterSpacing = 2.sp),
            )
            Text(text, textAlign = TextAlign.Center, style = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = 20.sp))
            if (button != null) {
                Text(
                    button,
                    style = brickText(p.accentTeal, FontWeight.SemiBold).copy(fontSize = 18.sp),
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(p.accentTeal.copy(alpha = 0.12f))
                        .clickable(onClick = onButton).padding(horizontal = 22.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** The activity behind [this] context, as the lifecycle the navigator's map watches; null outside one. */
internal tailrec fun Context.navMapActivity(): androidx.activity.ComponentActivity? = when (this) {
    is androidx.activity.ComponentActivity -> this
    is android.content.ContextWrapper -> baseContext.navMapActivity()
    else -> null
}
