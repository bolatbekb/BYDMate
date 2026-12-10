package com.bydmate.app.fork.bricks

import com.bydmate.bricks.ExtraNeed
import com.bydmate.bricks.MetricValue
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * fork: what «Моя панель» showed last, for the whole process (owner 2026-12-10, the open lag): a new screen starts
 * from a page's last values instead of «—» everywhere, and each extra source from its last value instead of holding
 * the whole page until the slowest one (a database read, the helper) answers. In memory only; safe from any thread.
 */
object BrickWarm {
    /** How long a part with nothing remembered may stay silent before it reads null («—») and lets the page go. */
    const val GRACE_MS = 150L

    /** How long a remembered value outlives a source's «no reading yet» at the start ([warmPart] pending). */
    const val HOLD_MS = 3_000L

    private class Held(val value: Any?)

    private val pages = ConcurrentHashMap<Int, Map<String, MetricValue?>>()
    private val extras = ConcurrentHashMap<ExtraNeed, Held>()

    /** The last values page [index] showed in this process; null: none yet. */
    fun page(index: Int): Map<String, MetricValue?>? = pages[index]

    fun keepPage(index: Int, values: Map<String, MetricValue?>) {
        pages[index] = values
    }

    internal fun held(need: ExtraNeed): Any? = extras[need]?.value

    internal fun has(need: ExtraNeed): Boolean = extras.containsKey(need)

    internal fun keep(need: ExtraNeed, value: Any?) {
        extras[need] = Held(value)
    }

    internal fun clear() {
        pages.clear()
        extras.clear()
    }
}

/**
 * [this] extra part, starting at once: with its last value in this process, or, with none, with null once [graceMs]
 * pass without an answer (a quick source never shows it). [pending] marks a source's «no reading yet» (a StateFlow
 * that restarts empty): at the start it does not replace the remembered value for [holdMs], so a reopened page shows
 * the last reading instead of «—» until the fresh one. Every other value is shown and remembered for the next start.
 */
@Suppress("LongMethod") // one small state machine: the remembered start, the grace null, the held-back pending value
fun <T> Flow<T>.warmPart(
    need: ExtraNeed,
    graceMs: Long = BrickWarm.GRACE_MS,
    pending: (T) -> Boolean = { false },
    holdMs: Long = BrickWarm.HOLD_MS,
): Flow<T?> = channelFlow {
    val lock = Mutex()
    var answered = false // something is shown: the remembered value, a fresh one or the grace null
    var holding = false // the remembered value is shown and a pending one may not replace it yet
    var waiting: Any? = NOTHING // the latest pending value held back
    if (BrickWarm.has(need)) {
        answered = true
        holding = true
        @Suppress("UNCHECKED_CAST")
        send(BrickWarm.held(need) as T?)
    }
    val timer = launch {
        delay(if (holding) holdMs else graceMs)
        lock.withLock {
            if (holding) {
                holding = false
                @Suppress("UNCHECKED_CAST")
                if (waiting !== NOTHING) send(waiting as T?)
            } else if (!answered) {
                answered = true
                send(null)
            }
        }
    }
    collect { value ->
        lock.withLock {
            if (holding && pending(value)) {
                waiting = value
            } else {
                holding = false
                waiting = NOTHING
                answered = true
                if (!pending(value)) BrickWarm.keep(need, value)
                send(value)
            }
        }
    }
    // A finished source: nothing more to wait for, unless the timer still owes the grace null or a held-back value.
    lock.withLock { if (answered && !holding) timer.cancel() }
}

/** No value held back ([warmPart]). */
private val NOTHING = Any()
