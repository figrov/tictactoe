package com.example.game.domain

import com.example.game.domain.engine.LevelOutcome
import com.example.game.domain.engine.RatingEngine
import com.example.game.domain.model.Difficulty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * FEAT-08 (SPEC §2.2/§2.3): юнит-тесты формулы Rating Score, процентилей и тиров фраз.
 * Ключевой контракт — пример из ТЗ Семёныча: L4 MEDIUM, 100s, 3 жизни, WIN, 15 ходов → 2900.
 */
class RatingEngineTest {

    @Test
    fun `SPEC example L4 gives exactly 2900 points`() {
        val score = RatingEngine.levelScore(
            levelNumber = 4,
            difficulty = Difficulty.MEDIUM,
            actualTimeSec = 100,
            lives = 3,
            outcome = LevelOutcome.WIN,
            actualMoves = 15,
            isRematch = false
        )
        // 1500*1.2=1800 + (120/100)*500=600 + 3*150=450 + 200 − (15−12)*50=150 → 2900
        assertEquals(2900, score)
    }

    @Test
    fun `base points by level groups`() {
        assertEquals(1000, RatingEngine.basePoints(1))
        assertEquals(1000, RatingEngine.basePoints(2))
        assertEquals(1500, RatingEngine.basePoints(3))
        assertEquals(1500, RatingEngine.basePoints(4))
        assertEquals(2500, RatingEngine.basePoints(5))
        assertEquals(2500, RatingEngine.basePoints(6))
        assertEquals(5000, RatingEngine.basePoints(7))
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
    fun `speed bonus par equals 500, faster gives more, zero time is par`() {
        assertEquals(500, RatingEngine.speedBonus(120, 120))
        assertEquals(600, RatingEngine.speedBonus(100, 120))
        assertEquals(225, RatingEngine.speedBonus(100, 45))
        assertEquals(500, RatingEngine.speedBonus(0, 45), "Нулевое время траетуем как ParTime")
        assertEquals(0, RatingEngine.speedBonus(1_000_000, 45), "Очень медленный проход — бонус 0")
    }

    @Test
    fun `lives bonus and win-loss balance with rematch`() {
        assertEquals(450, RatingEngine.livesBonus(3))
        assertEquals(0, RatingEngine.livesBonus(-2), "Отрицательные жизни не дают бонус")
        assertEquals(200, RatingEngine.winLossBalance(LevelOutcome.WIN, false))
        assertEquals(100, RatingEngine.winLossBalance(LevelOutcome.DRAW, false))
        assertEquals(-400, RatingEngine.winLossBalance(LevelOutcome.LOSS, false))
        assertEquals(100, RatingEngine.winLossBalance(LevelOutcome.WIN, true), "REMATCH: +200 − 100")
        assertEquals(-500, RatingEngine.winLossBalance(LevelOutcome.LOSS, true), "REMATCH: −400 − 100")
    }

    @Test
    fun `inefficiency penalty counts only extra moves`() {
        assertEquals(150, RatingEngine.inefficiencyPenalty(15, 12))
        assertEquals(0, RatingEngine.inefficiencyPenalty(10, 12), "Меньше ParMoves — штрафа нет")
        assertEquals(0, RatingEngine.inefficiencyPenalty(12, 12))
    }

    @Test
    fun `rematch reduces level score by exactly 100`() {
        val plain = RatingEngine.levelScore(4, Difficulty.MEDIUM, 100, 3, LevelOutcome.WIN, 15, false)
        val rematch = RatingEngine.levelScore(4, Difficulty.MEDIUM, 100, 3, LevelOutcome.WIN, 15, true)
        assertEquals(plain - 100, rematch)
    }

    @Test
    fun `percentile table and AC-02 text`() {
        assertEquals(5.0, RatingEngine.percentile(0))
        assertEquals(5.0, RatingEngine.percentile(4999))
        assertEquals(30.0, RatingEngine.percentile(15000))
        assertEquals(65.0, RatingEngine.percentile(35000))
        assertEquals(90.0, RatingEngine.percentile(55000))
        assertEquals(99.8, RatingEngine.percentile(75000))
        assertEquals("Вы лучше 5% игроков", RatingEngine.percentileText(100))
        // AC-02: 35000 очков → «Вы лучше ~65% игроков»
        assertEquals("Вы лучше 65% игроков", RatingEngine.percentileText(35000))
        assertEquals("Вы лучше 99.8% игроков", RatingEngine.percentileText(80000))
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
        // SPEC §3: Tier 3 — 41–60%, Tier 4 — 61–80% → 65% это Tier 4
        assertEquals(4, RatingEngine.tierForPercentile(65.0))
        assertEquals(3, RatingEngine.tierForPercentile(60.0))
        // Tier 5 — 81–95% → 90% это Tier 5
        assertEquals(5, RatingEngine.tierForPercentile(90.0))
        assertEquals(5, RatingEngine.tierForPercentile(95.0))
        assertEquals(6, RatingEngine.tierForPercentile(99.8))
    }
}