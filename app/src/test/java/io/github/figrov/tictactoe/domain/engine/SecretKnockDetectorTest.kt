package io.github.figrov.tictactoe.domain.engine

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-11 S5 (SPEC §3.1/§7.1) — юнит-тесты детектора пасхалки «1 — пауза — 5 — пауза — 7».
 *
 * Чистая логика: таймстемпы инжектируются явно — wall-clock в тестах отсутствует,
 * полная детерминированность (контракт тестируемости Кузьмича).
 *
 * Семантика групп (SPEC §3.1, таблица переходов): тап, завершающий паузу, — ПЕРВЫЙ тап
 * новой burst-серии (burstCount = 1). Поэтому группа «5» = пауза-тап + 4 быстрых тапа,
 * группа «7» = пауза-тап + 6 быстрых тапов; true возвращается на 7-м тапе финальной группы.
 */
class SecretKnockDetectorTest {

    /**
     * Полная последовательность пасхалки: тап(1) — пауза — группа из 5 тапов — пауза —
     * группа из 7 тапов. Возвращает true, если срабатывание случилось на 7-м тапе финала.
     */
    private fun easterEggSequence(
        detector: SecretKnockDetector,
        firstPauseMs: Long = 1000L,
        secondPauseMs: Long = 1000L,
        fastGapMs: Long = 100L
    ): Boolean {
        var t = 0L
        // Тап №1 (единичная серия)
        detector.onTap(t)
        // Пауза №1: тап по её завершении фиксирует серию [1] и начинает новую (burst = 1)
        t += firstPauseMs
        detector.onTap(t)
        // Ещё 4 быстрых тапа — серия замыкается на [5]
        repeat(4) {
            t += fastGapMs
            detector.onTap(t)
        }
        // Пауза №2: тап фиксирует [1, 5] → armed = true, burst = 1 (первый тап финальной группы)
        t += secondPauseMs
        detector.onTap(t)
        // Ещё 6 быстрых тапов — на 7-м (armed && burstCount == 7) срабатывание
        var triggered = false
        repeat(6) {
            t += fastGapMs
            triggered = detector.onTap(t)
        }
        return triggered
    }

    @Test
    fun `точная последовательность 1-пауза-5-пауза-7 срабатывает`() {
        val detector = SecretKnockDetector()
        assertTrue(easterEggSequence(detector), "Канонический ритм пасхалки — true")
    }

    @Test
    fun `граница 700 мс — пауза фиксирует серию, пасхалка срабатывает`() {
        // FEAT-12 (AC-POLISH-01): gap == FAST_TAP_MAX_MS (700) включительно — это ПАУЗА (серия фиксируется)
        val detector = SecretKnockDetector()
        assertTrue(
            easterEggSequence(detector, firstPauseMs = 700L, secondPauseMs = 700L),
            "Пауза ровно 700 мс — граница включительно"
        )
    }

    @Test
    fun `граница 699 мс — тап слишком быстрый, серия не фиксируется, пасхалка НЕ срабатывает`() {
        // FEAT-12: gap == 699 < 700 — быстрый тап: вторая серия становится [6], armed не достигается
        val detector = SecretKnockDetector()
        assertFalse(
            easterEggSequence(detector, firstPauseMs = 699L, secondPauseMs = 1000L),
            "699 мс — ещё burst, последовательность ломается"
        )
    }

    @Test
    fun `граница 3000 мс — пауза ещё связная, пасхалка срабатывает`() {
        // FEAT-12 (AC-POLISH-01): PAUSE_MAX_MS 2000 → 3000
        val detector = SecretKnockDetector()
        assertTrue(
            easterEggSequence(detector, firstPauseMs = 3000L, secondPauseMs = 3000L),
            "Пауза ровно 3000 мс — включительно"
        )
    }

    @Test
    fun `пауза 3001 мс — сброс прогресса, пасхалка НЕ срабатывает`() {
        val detector = SecretKnockDetector()
        assertFalse(
            easterEggSequence(detector, firstPauseMs = 3001L, secondPauseMs = 1000L),
            "Пауза > 3000 мс обнуляет последовательность"
        )
    }

    @Test
    fun `длинная пауза перед финальным burst-ом деармит последовательность`() {
        // Серия [1, 5] уже armed, но между группами — гигантская пауза: сброс, armed = false
        val detector = SecretKnockDetector()
        var t = 0L
        detector.onTap(t)                  // burst = 1
        t += 1000L
        detector.onTap(t)                  // sequence = [1], burst = 1
        repeat(4) { t += 100L; detector.onTap(t) } // burst = 5
        t += 5000L                         // > 3000 (FEAT-12) — ПОЛНЫЙ сброс
        var triggered = false
        repeat(7) {
            t += 100L
            if (detector.onTap(t)) triggered = true
        }
        assertFalse(triggered, "Длинная пауза деармит последовательность")
    }

    @Test
    fun `хаотичные тапы никогда не срабатывают`() {
        val detector = SecretKnockDetector()
        val random = Random(12345)
        var t = 0L
        var triggered = false
        repeat(500) {
            // FEAT-12: диапазон расширен 1..3000 → 1..4500 — при новых порогах (пауза ≤ 3000)
            // хаос обязан включать и сбрасывающие паузы > 3000 мс, иначе тест терял бы смысл
            t += random.nextLong(1L, 4500L)
            if (detector.onTap(t)) triggered = true
        }
        assertFalse(triggered, "Случайный ритм не открывает пасхалку")
    }

    @Test
    fun `лишние тапы в сериях ломают последовательность`() {
        // Вторая группа из 6 тапов (пауза-тап + 5 быстрых вместо 4) → sequence = [1, 6], armed не достигается
        val detector = SecretKnockDetector()
        var t = 0L
        detector.onTap(t)
        t += 1000L
        detector.onTap(t)
        repeat(5) { t += 100L; detector.onTap(t) } // серия из 6 тапов вместо 5
        t += 1000L
        detector.onTap(t) // sequence = [1, 6]
        var triggered = false
        repeat(6) { t += 100L; if (detector.onTap(t)) triggered = true }
        t += 100L
        triggered = detector.onTap(t) || triggered
        assertFalse(triggered, "Серия из 6 вместо 5 — деарм")
    }

    @Test
    fun `после успеха детектор сбрасывается — повторное срабатывание невозможно`() {
        val detector = SecretKnockDetector()
        assertTrue(easterEggSequence(detector), "Первое срабатывание")
        // Сразу после true — ещё burst из 7 быстрых тапов: armed == false, true снова невозможен
        var t = 10000L
        var secondTrigger = false
        repeat(6) { t += 100L; detector.onTap(t) }
        secondTrigger = detector.onTap(t + 100)
        assertFalse(secondTrigger, "После успеха детектор в IDLE — спама не будет")
    }
}