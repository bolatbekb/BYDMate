package com.bydmate.app.fork.fidprobe

import com.bydmate.app.data.nativestack.FidProbe
import com.bydmate.app.data.nativestack.VehicleKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * fork: держит разрешённые адреса фронтирных сигналов и запускает разрешение. Ленивый: при создании (DI-синглтон)
 * фоновый цикл пробует разрешить, повторяя, пока демон не ответит (мёртвый транспорт → держим [Resolution.Pending]
 * и ретраим, не кэшируем ложный UNSUPPORTED). Результат кладётся в кэш по отпечатку прошивки+версии; переустановка
 * приложения стирает кэш → перепроба при первом запуске. Параметры конструктора тестируемы; Hilt-провайдер строит
 * их из `HelperClient`/`VehicleKindMonitor`/`Context`.
 */
class FrontierResolverManager(
    private val cache: FrontierCache,
    private val probe: FidProbe,
    private val kind: () -> VehicleKind,
    private val autoType: suspend () -> Int?,
    private val fingerprint: String,
    private val version: Int,
    private val scope: CoroutineScope,
    private val resolver: FrontierResolver = FrontierResolver(),
    autoStart: Boolean = true,
) {
    private val _resolved = MutableStateFlow(
        FrontierRegistry.specs.associate { it.id to (Resolution.Pending as Resolution) },
    )
    val resolved: StateFlow<Map<FrontierSignal, Resolution>> = _resolved.asStateFlow()

    init {
        if (autoStart) scope.launch { resolveLoop() }
    }

    /** Исход для сигнала; [Resolution.Pending] пока не разрешён. */
    fun resolution(id: FrontierSignal): Resolution = _resolved.value[id] ?: Resolution.Pending

    /** Разрешён ли сигнал прямо сейчас (для разового чтения). */
    fun accepted(id: FrontierSignal): Boolean = resolution(id) is Resolution.Accepted

    /** Поток «сигнал разрешён» — для гейта видимости у потребителей (ОЖ/моторы в «Машине» и т.д.). */
    fun acceptedFlow(id: FrontierSignal): Flow<Boolean> =
        resolved.map { it[id] is Resolution.Accepted }.distinctUntilChanged()

    private suspend fun resolveLoop() {
        var attempts = 0
        while (scope.isActive) {
            ensureResolved()
            if (isResolved()) return
            if (++attempts >= MAX_ATTEMPTS) return
            delay(RETRY_MS)
        }
    }

    /** Разрешить один раз: уже разрешено → ничего; попадание в кэш → установить; иначе проба. */
    suspend fun ensureResolved() {
        if (isResolved()) return
        cache.load(fingerprint, version)?.let { _resolved.value = withDefaults(it); return }
        runProbe()
    }

    /** Принудительная перепроба (игнорирует кэш) — для кнопки «Переопросить». */
    suspend fun reprobe() {
        _resolved.value = allPending()
        runProbe()
    }

    private suspend fun runProbe() {
        val outcome = resolver.resolve(kind(), autoType(), probe)
        if (outcome.transportDead) return // мёртвый транспорт: не доверяем, держим Pending, ретраим позже
        _resolved.value = outcome.resolved
        cache.save(outcome.resolved, fingerprint, version)
    }

    private fun isResolved(): Boolean = _resolved.value.values.any { it !is Resolution.Pending }

    private fun allPending(): Map<FrontierSignal, Resolution> =
        FrontierRegistry.specs.associate { it.id to (Resolution.Pending as Resolution) }

    /** Любой отсутствующий в кэше сигнал (реестр расширился) → Pending, чтобы map всегда содержал все id. */
    private fun withDefaults(loaded: Map<FrontierSignal, Resolution>): Map<FrontierSignal, Resolution> =
        FrontierRegistry.specs.associate { it.id to (loaded[it.id] ?: Resolution.Pending) }

    companion object {
        private const val RETRY_MS = 30_000L
        private const val MAX_ATTEMPTS = 10
    }
}
