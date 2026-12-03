package com.bydmate.app.fork.alerts.watch

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.bydmate.app.R
import com.bydmate.app.data.local.LocalePreferences
import com.bydmate.app.fork.alerts.model.Severity
import com.bydmate.app.fork.alerts.ui.alertValueText
import com.bydmate.app.fork.alerts.ui.sourceTitle
import com.bydmate.app.fork.nav.openAlertsFromOutside
import com.bydmate.app.ui.overlay.OverlayLifecycleOwner
import com.bydmate.app.ui.overlay.OverlayNotificationManager
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.app.ui.theme.WithAppFontScale
import com.bydmate.app.util.appLocalizedContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The card over other windows for a [PopupBatch]: severity stripe, `источник · значение`, «и ещё N».
 * Tap opens Settings › «Предупреждения» and closes it; the cross closes it; it goes away by itself
 * after 15 s; a new batch replaces the card on screen. Window setup modelled on the author's
 * OverlayNotificationManager (whose tap only closes). All window work on the main thread. fork-local.
 */
@Suppress("TooGenericExceptionCaught") // overlay failures must never reach the service
object AlertPopup {
    private const val TAG = "AlertPopup"
    private const val AUTO_DISMISS_MS = 15_000L

    /** Closes the card currently on screen; main thread only. */
    private var dismissCurrent: (() -> Unit)? = null

    /** Shows [batch]; returns whether a card was actually shown (false: no permission or no window). */
    suspend fun show(context: Context, batch: PopupBatch): Boolean {
        // fork: a throwing permission check reads as «cannot show», never an exception into the watcher
        if (!runCatching { OverlayNotificationManager.canShow(context) }.getOrDefault(false)) {
            Log.w(TAG, "SYSTEM_ALERT_WINDOW not granted, popup skipped")
            return false
        }
        val shown = withContext(Dispatchers.Main) {
            try {
                dismissCurrent?.invoke()
                render(context.applicationContext, batch)
                true
            } catch (e: Exception) {
                Log.e(TAG, "show failed", e)
                false
            }
        }
        if (shown) {
            try {
                OverlayNotificationManager.playNotificationSound(context)
            } catch (e: Exception) { // the card is up; a failed sound only loses the chime
                Log.w(TAG, "popup sound failed: ${e.message}")
            }
        }
        return shown
    }

    private fun render(app: Context, batch: PopupBatch) {
        val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val owner = OverlayLifecycleOwner()
        owner.onCreate()
        val view = ComposeView(app).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
        }
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.CENTER }

        val handler = Handler(Looper.getMainLooper())
        var dismissed = false
        lateinit var dismiss: () -> Unit
        dismiss = {
            if (!dismissed) {
                dismissed = true
                handler.removeCallbacksAndMessages(null)
                if (dismissCurrent === dismiss) dismissCurrent = null
                try {
                    // removeView before onDestroy: detach disposes the composition first.
                    wm.removeView(view)
                    owner.onDestroy()
                } catch (e: Exception) {
                    Log.w(TAG, "dismiss failed: ${e.message}")
                }
            }
        }
        val open: () -> Unit = {
            dismiss()
            try {
                openAlertsFromOutside(app)
            } catch (e: Exception) {
                Log.w(TAG, "open alerts failed: ${e.message}")
            }
        }

        // The application context keeps the system locale; strings come from the app's chosen one.
        val localized = app.appLocalizedContext()
        val fontScale = LocalePreferences(app).getFontScale()
        view.setContent {
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration,
            ) {
                WithAppFontScale(fontScale) { Card(batch, open, dismiss) }
            }
        }

        wm.addView(view, params)
        dismissCurrent = dismiss
        handler.postDelayed({ runCatching { dismiss() } }, AUTO_DISMISS_MS) // main-thread callback: never throws
    }

    @Composable
    private fun Card(batch: PopupBatch, onOpen: () -> Unit, onClose: () -> Unit) {
        val p = SkinState.palette
        val stripe = if (batch.top.severity == Severity.CRITICAL) p.socRed else p.socYellow
        val shape = RoundedCornerShape(10.dp)
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(min = 320.dp, max = 540.dp)
                .height(IntrinsicSize.Min)
                .clip(shape)
                .background(p.cardSurface)
                .border(1.dp, p.cardBorder, shape)
                .clickable(onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(stripe))
            Column(modifier = Modifier.weight(1f).padding(start = 12.dp, top = 12.dp, bottom = 12.dp)) {
                Text(
                    text = sourceTitle(batch.top.sourceId) + " · " + alertValueText(batch.top),
                    fontSize = 15.sp,
                    color = p.textPrimary,
                )
                if (batch.more > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.fork_alerts_popup_more, batch.more),
                        fontSize = 13.sp,
                        color = p.textMuted,
                    )
                }
            }
            Text(
                text = "×",
                fontSize = 18.sp,
                color = p.textSecondary,
                modifier = Modifier.clickable(onClick = onClose).padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}
