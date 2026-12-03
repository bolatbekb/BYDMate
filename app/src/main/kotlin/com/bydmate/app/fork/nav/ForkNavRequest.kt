package com.bydmate.app.fork.nav

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import com.bydmate.app.ui.navigation.Screen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Запрос «открыть вкладку / раздел настроек» из любого места (плитка, всплывающее окно).
 * Хранится в StateFlow до тех пор, пока соответствующий экран не будет собран, затем забирается одноразово.
 */
object ForkNavRequest {
    private val _tab = MutableStateFlow<String?>(null)
    private val _settingsSection = MutableStateFlow<String?>(null)

    val tab: StateFlow<String?> = _tab.asStateFlow()
    val settingsSection: StateFlow<String?> = _settingsSection.asStateFlow()

    fun openAlerts() {
        _settingsSection.value = "ALERTS"
        _tab.value = Screen.Settings.route
    }

    fun takeTab(): String? = _tab.getAndSet(null)

    fun takeSettingsSection(): String? = _settingsSection.getAndSet(null)

    private fun MutableStateFlow<String?>.getAndSet(v: String?): String? {
        while (true) {
            val cur = value
            if (compareAndSet(cur, v)) return cur
        }
    }
}

/** Открывает Настройки › «Предупреждения»; безопасно из не-Activity контекста. */
fun openAlertsFromOutside(context: Context) {
    ForkNavRequest.openAlerts()
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
    context.startActivity(intent)
}

@Composable
fun ConsumeForkTab(switchTab: (String) -> Unit) {
    val current = rememberUpdatedState(switchTab)
    LaunchedEffect(Unit) {
        ForkNavRequest.tab.collect { if (it != null) ForkNavRequest.takeTab()?.let { t -> safely("tab $t") { current.value(t) } } }
    }
}

@Composable
fun ConsumeSettingsSection(select: (String) -> Unit) {
    val current = rememberUpdatedState(select)
    LaunchedEffect(Unit) {
        ForkNavRequest.settingsSection.collect {
            if (it != null) ForkNavRequest.takeSettingsSection()?.let { n -> safely("section $n") { current.value(n) } }
        }
    }
}

/** A failed navigation is logged and dropped: it must never end the effect or crash the screen. */
@Suppress("TooGenericExceptionCaught") // why: any navigation failure degrades to «no navigation»
private fun safely(what: String, block: () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        runCatching { Log.w(TAG, "open $what failed: ${e.javaClass.simpleName}", e) }
    }
}

private const val TAG = "ForkNavRequest"
