package io.github.figrov.tictactoe.domain.engine

/**
 * FEAT-08 (SPEC §2.1): секундомер чистого игрового времени уровня.
 *
 * Стартует с первого хода игрока, пауза — при открытии модалки результата (Win/Loss/Draw)
 * и при уходе на карту (reset). Часы передаются через конструктор — детерминированность
 * для корутинных тестов (никаких System.currentTimeMillis внутри тестов).
 *
 * FEAT-10 (SPEC §4.1): [initialElapsedSec] — восстановленное значение секундомера из
 * SavedStateHandle. Передаётся при пересоздании ViewModel после поворота экрана, чтобы
 * первый TimerTick не обнулял уже накопленное время уровня.
 */
class LevelTimer(
    private val clock: () -> Long = { System.currentTimeMillis() },
    initialElapsedSec: Int = 0
) {

    private var accumulatedMs: Long = initialElapsedSec.coerceAtLeast(0) * 1000L
    private var startedAtMs: Long? = null

    val isRunning: Boolean get() = startedAtMs != null

    val elapsedMs: Long
        get() = accumulatedMs + (startedAtMs?.let { clock() - it } ?: 0L)

    val elapsedSec: Int get() = (elapsedMs / 1000).toInt()

    fun start() {
        if (startedAtMs == null) startedAtMs = clock()
    }

    fun pause() {
        startedAtMs?.let {
            accumulatedMs += clock() - it
            startedAtMs = null
        }
    }

    fun reset() {
        accumulatedMs = 0L
        startedAtMs = null
    }
}