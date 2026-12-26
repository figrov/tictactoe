package io.github.figrov.tictactoe.domain.engine

/**
 * FEAT-11 S5 (SPEC §3.1): детектор ритмической пасхалки «1 — пауза — 5 — пауза — 7».
 *
 * Чистый детерминированный класс без Android-зависимостей: таймстемпы тапов инжектируются
 * вызывающей стороной (wall-clock внутри отсутствует) — полная детерминированность в тестах.
 *
 * Логика:
 * - быстрый тап (gap < 700 мс) увеличивает текущую серию (burst);
 * - пауза 700..3000 мс (включительно) фиксирует серию в последовательность и начинает новую;
 * - пауза > 3000 мс сбрасывает прогресс полностью;
 * - при заармированной последовательности [1, 5] и 7-м быстром тапе — [SECRET_SEQUENCE_MATCH] и сброс.
 *
 * FEAT-12 (AC-POLISH-01): пороги расширены 450/2000 → 700/3000 — ритм пасхалки стал
 * дружелюбнее к «тянущим рукам» (старые 450 мс ловили даже медленных таперов).
 */
class SecretKnockDetector {

    companion object {
        /** Быстрый тап: gap СТРОГО меньше этого порога. FEAT-12: 450L → 700L. */
        const val FAST_TAP_MAX_MS = 700L

        /** Пауза: gap включительно до этого порога — ещё «связная» серия. FEAT-12: 2000L → 3000L. */
        const val PAUSE_MAX_MS = 3000L

        /** Целевая последовательность зафиксированных burst-серий. */
        val TARGET_SEQUENCE = listOf(1, 5)

        /** Финальный burst: семь быстрых тапов. */
        const val FINAL_BURST = 7
    }

    /** Зафиксированные завершённые burst-серии (хранятся только последние 2). */
    private var sequence: List<Int> = emptyList()

    /** armed = (sequence == TARGET_SEQUENCE). */
    private var armed: Boolean = false

    /** Текущая (ещё не зафиксированная) серия быстрых тапов. */
    private var burstCount: Int = 0

    private var lastTapAt: Long? = null

    /**
     * Обрабатывает тап с таймстемпом [timestampMs] и возвращает true, только если
     * пасхалка сработала (последовательность 1—пауза—5—пауза—7 завершена этим тапом).
     */
    fun onTap(timestampMs: Long): Boolean {
        val prev = lastTapAt
        if (prev == null) {
            // Первый тап — начало новой burst-серии.
            burstCount = 1
            lastTapAt = timestampMs
            armed = false
            return false
        }

        val gap = timestampMs - prev
        if (gap < 0) {
            // Откат часов (defensively) — полный сброс.
            resetToIdle(burstCount = 1, tapAt = timestampMs)
            return false
        }

        when {
            gap < FAST_TAP_MAX_MS -> {
                // Быстрый тап — увеличиваем текущую серию.
                burstCount++
                lastTapAt = timestampMs
                if (armed && burstCount == FINAL_BURST) {
                    resetToIdle(burstCount = 0, tapAt = timestampMs)
                    return true
                }
                return false
            }

            gap <= PAUSE_MAX_MS -> {
                // Пауза 700..3000 мс — фиксируем серию, начинаем новую.
                sequence = (sequence + burstCount).takeLast(2)
                armed = sequence == TARGET_SEQUENCE
                burstCount = 1
                lastTapAt = timestampMs
                return false
            }

            else -> {
                // Пауза > 3000 мс — полный сброс прогресса.
                resetToIdle(burstCount = 1, tapAt = timestampMs)
                return false
            }
        }
    }

    private fun resetToIdle(burstCount: Int, tapAt: Long) {
        sequence = emptyList()
        armed = false
        this.burstCount = burstCount
        lastTapAt = tapAt
    }
}