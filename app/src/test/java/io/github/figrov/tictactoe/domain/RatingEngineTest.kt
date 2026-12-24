package io.github.figrov.tictactoe.domain

import io.github.figrov.tictactoe.domain.engine.LevelOutcome
import io.github.figrov.tictactoe.domain.engine.RatingEngine
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.RatingStats
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * FEAT-09 (SPEC §6.1/§6.2): юнит-тесты формулы рейтинга, процентилей и тиров фраз.
 * Ключевой контракт из ТЗ Семёныча: L4 UNBEATABLE, 100s, 3 жизни, WIN, 15 ходов → 1175.
 * Сквозной рейтинг = Σ(levelBestScores) − 150 × losses.
 */
class RatingEngineTest {

    @Test
    fun `SPEC example L4 gives exactly 1175 points`() {
        val score = RatingEngine.levelScore(
            levelNumber = 4,
            difficulty = Difficulty.UNBEATABLE,
            actualTimeSec = 100,
            lives = 3,
            outcome = LevelOutcome.WIN,
            actualMoves = 15,
            isRematch = false
        )
        // 350*1.5=525 + (120/100)*500=600→кэп 150 + 3*150=450 + 200 − (15−12)*50=150 → 1175
        assertEquals(1175, score)
    }

    @Test
    fun `base points match FEAT-09 devaluation table`() {
        assertEquals(250, RatingEngine.basePoints(1))
        assertEquals(250, RatingEngine.basePoints(2))
        assertEquals(350, RatingEngine.basePoints(3))
        assertEquals(350, RatingEngine.basePoints(4))
        assertEquals(450, RatingEngine.basePoints(5))
        assertEquals(500, RatingEngine.basePoints(6))
        assertEquals(1400, RatingEngine.basePoints(7))
    }

    @Test
    fun `par times match SPEC table`() {
        assertEquals(45, RatingEngine.parTimeSec(1))
        assertEquals(60, RatingEngine.parTimeSec(2))
        assertEquals(90, RatingEngine.parTimeSec(3))
        assertEquals(120, RatingEngine.parTimeSec(4))
        assertEquals(180, RatingEngine.parTimeSec(5))
        assertEquals(240, RatingEngine.parTimeSec(6))
        assertEquals(300, RatingEngine.parTimeSec(7))
    }

    @Test
    fun `difficulty coefficients match SPEC`() {
        assertEquals(1.0, RatingEngine.difficultyCoeff(Difficulty.EASY))
        assertEquals(1.2, RatingEngine.difficultyCoeff(Difficulty.MEDIUM))
        assertEquals(1.5, RatingEngine.difficultyCoeff(Difficulty.UNBEATABLE))
    }

    @Test
    fun `speed bonus is capped at plus 150 per level`() {
        // FEAT-09 (SPEC §6.1): кэп +150 — Par/Actual=1 даёт 500, но не больше 150
        assertEquals(150, RatingEngine.speedBonus(120, 120))
        assertEquals(150, RatingEngine.speedBonus(60, 120), "Два раза быстрее Par — всё равно кэп")
        assertEquals(150, RatingEngine.speedBonus(0, 45), "Нулевое время = ParTime, кэп")
        assertEquals(150, RatingEngine.speedBonus(144, 90), "(90/144)*500=313 > кэпа → 150")
    }

    @Test
    fun `speed bonus below cap scales linearly`() {
        // (ParTime/ActualTime)*500 < 150 → ActualTime > ParTime*500/150 ≈ 3.33*Par
        assertEquals(125, RatingEngine.speedBonus(360, 90)) // (90/360)*500 = 125
        assertEquals(50, RatingEngine.speedBonus(900, 90)) // (90/900)*500 = 50
        assertEquals(0, RatingEngine.speedBonus(1_000_000, 45), "Очень медленный проход — бонус 0")
    }

    @Test
    fun `lives bonus and win-loss balance with rematch`() {
        assertEquals(450, RatingEngine.livesBonus(3))
        assertEquals(0, RatingEngine.livesBonus(-2), "Отрицательные жизни не дают бонус")
        assertEquals(200, RatingEngine.winLossBalance(LevelOutcome.WIN, false))
        assertEquals(100, RatingEngine.winLossBalance(LevelOutcome.DRAW, false))
        assertEquals(100, RatingEngine.winLossBalance(LevelOutcome.WIN, true), "REMATCH: +200 − 100")
    }

    @Test
    fun `inefficiency penalty counts only extra moves`() {
        assertEquals(150, RatingEngine.inefficiencyPenalty(15, 12))
        assertEquals(0, RatingEngine.inefficiencyPenalty(10, 12), "Меньше ParMoves — штрафа нет")
        assertEquals(0, RatingEngine.inefficiencyPenalty(12, 12))
    }

    @Test
    fun `rematch reduces level score by exactly 100`() {
        val plain = RatingEngine.levelScore(4, Difficulty.UNBEATABLE, 100, 3, LevelOutcome.WIN, 15, false)
        val rematch = RatingEngine.levelScore(4, Difficulty.UNBEATABLE, 100, 3, LevelOutcome.WIN, 15, true)
        assertEquals(plain - 100, rematch)
    }

    // ===== Сквозной рейтинг: Σbest − 150 × losses =====

    @Test
    fun `campaign rating sums best scores minus loss penalty`() {
        val stats = RatingStats(
            levelBestScores = mapOf(1 to 650, 2 to 700, 3 to 925, 4 to 1175),
            losses = 2
        )
        // 3450 − 150*2 = 3150
        assertEquals(3150, stats.totalScore)
    }

    @Test
    fun `best-per-level never inflates on replay`() {
        val first = RatingStats(levelBestScores = mapOf(4 to 1175))
        // Перепрохождение L4 с худшим результатом НЕ увеличивает best
        val worse = RatingStats(
            levelBestScores = first.levelBestScores + (4 to maxOf(1175, 900))
        )
        assertEquals(1175, worse.totalScore)
        val better = RatingStats(
            levelBestScores = first.levelBestScores + (4 to maxOf(1175, 1300))
        )
        assertEquals(1300, better.totalScore)
    }

    @Test
    fun `each loss subtracts exactly 150 from campaign rating`() {
        val zero = RatingStats(levelBestScores = mapOf(1 to 600, 2 to 600), losses = 0)
        val one = zero.copy(losses = 1)
        val two = zero.copy(losses = 2)
        assertEquals(1200, zero.totalScore)
        assertEquals(1050, one.totalScore)
        assertEquals(900, two.totalScore)
    }

    @Test
    fun `scenario L1-L4 good play lands in 2500-4000 (AC-05)`() {
        // Умеренная игра: скорость ниже кэпа, +3 лишних хода, 2 жизни
        val l1 = RatingEngine.levelScore(1, Difficulty.EASY, 180, 2, LevelOutcome.WIN, 8, false)
        val l2 = RatingEngine.levelScore(2, Difficulty.MEDIUM, 240, 2, LevelOutcome.WIN, 9, false)
        val l3 = RatingEngine.levelScore(3, Difficulty.UNBEATABLE, 360, 2, LevelOutcome.WIN, 10, false)
        val l4 = RatingEngine.levelScore(4, Difficulty.UNBEATABLE, 360, 2, LevelOutcome.WIN, 15, false)
        val total = l1 + l2 + l3 + l4
        assertTrue(total in 2500..4000, "L1–L4 хорошая игра = $total, ожидалось 2500–4000")
        val pct = RatingEngine.percentile(total)
        assertTrue(pct in 45.0..55.0, "Процентиль $pct в диапазоне 45–55%")
    }

    @Test
    fun `scenario L1-L7 ideal play reaches at least 8500 (AC-06)`() {
        // Быстрая игра без поражений: скорость в кэпе, все жизни, ходы в пар
        val perfect = listOf(1, 2, 3, 4, 5, 6, 7).sumOf { lvl ->
            RatingEngine.levelScore(
                levelNumber = lvl,
                difficulty = if (lvl <= 2) Difficulty.MEDIUM else Difficulty.UNBEATABLE,
                actualTimeSec = RatingEngine.parTimeSec(lvl),
                lives = 3,
                outcome = LevelOutcome.WIN,
                actualMoves = RatingEngine.parMoves(lvl),
                isRematch = false
            )
        }
        assertTrue(perfect >= 8500, "Идеальная кампания = $perfect ≥ 8500")
        assertTrue(RatingEngine.percentile(perfect) >= 90.0, "Процентиль ≥ 90%")
    }

    // ===== Таблица процентилей FEAT-09 (SPEC §6.2) =====

    @Test
    fun `percentile table matches FEAT-09 spec`() {
        assertEquals(5.0, RatingEngine.percentile(0))
        assertEquals(45.0, RatingEngine.percentile(2500))
        assertEquals(50.0, RatingEngine.percentile(3250))
        assertEquals(55.0, RatingEngine.percentile(4000))
        assertEquals(70.0, RatingEngine.percentile(5500))
        assertEquals(80.0, RatingEngine.percentile(7000))
        assertEquals(90.0, RatingEngine.percentile(8500))
        assertEquals(99.8, RatingEngine.percentile(10_725), "Идеальная кампания — потолок 99.8%")
        assertEquals(99.8, RatingEngine.percentile(999_999), "Потолок никогда не пробивается")
    }

    @Test
    fun `percentile text renders properly`() {
        assertEquals("Вы лучше 5% игроков", RatingEngine.percentileText(0))
        assertEquals("Вы лучше 90% игроков", RatingEngine.percentileText(8500))
        assertEquals("Вы лучше 99.8% игроков", RatingEngine.percentileText(11_000))
    }

    @Test
    fun `percentile formatting drops trailing zero`() {
        assertEquals("65", RatingEngine.formatPercentile(65.0))
        assertEquals("99.8", RatingEngine.formatPercentile(99.8))
        assertEquals("5", RatingEngine.formatPercentile(5.0))
    }

    @Test
    fun `quote tiers by percentile boundaries`() {
        assertEquals(1, RatingEngine.tierForPercentile(5.0))
        assertEquals(1, RatingEngine.tierForPercentile(20.0))
        assertEquals(2, RatingEngine.tierForPercentile(21.0))
        assertEquals(2, RatingEngine.tierForPercentile(40.0))
        assertEquals(4, RatingEngine.tierForPercentile(65.0))
        assertEquals(3, RatingEngine.tierForPercentile(60.0))
        assertEquals(5, RatingEngine.tierForPercentile(90.0))
        assertEquals(5, RatingEngine.tierForPercentile(95.0))
        assertEquals(6, RatingEngine.tierForPercentile(99.8))
    }
}