package com.example.game.domain.engine

import com.example.game.domain.model.Difficulty
import kotlin.math.roundToInt

/**
 * Исход завершения уровня для формулы рейтинга (SPEC FEAT-08 §2.2).
 */
enum class LevelOutcome { WIN, DRAW, LOSS }

/**
 * FEAT-08 (SPEC §2.2): чистый детерминированный расчёт LevelScore.
 *
 * `LevelScore = (BasePoints * DifficultyCoeff) + SpeedBonus + LivesBonus + WinLossBalance - InefficiencyPenalty`
 *
 * Все параметры — константы из ТЗ Семёныча; ParMoves — среднее число ходов для победы
 * (для L4 зафиксировано в примере SPEC §2.2, остальные — инженерная оценка Петровича).
 */
object RatingEngine {

    const val LIVES_BONUS_PER_LIFE = 150
    const val WIN_BALANCE = 200
    const val DRAW_BALANCE = 100
    const val LOSS_BALANCE = -400
    const val REMATCH_PENALTY = -100
    const val INEFFICIENCY_PENALTY_PER_MOVE = 50
    const val SPEED_BONUS_FACTOR = 500

    /** BasePoints по номеру уровня: L1-L2 = 1000, L3-L4 = 1500, L5-L6 = 2500, L7 = 5000. */
    fun basePoints(levelNumber: Int): Int = when {
        levelNumber <= 2 -> 1000
        levelNumber <= 4 -> 1500
        levelNumber <= 6 -> 2500
        else -> 5000
    }

    /** Эталонное время (ParTime), сек: 45/60/90/120/180/240/300. */
    fun parTimeSec(levelNumber: Int): Int = when (levelNumber) {
        1 -> 45
        2 -> 60
        3 -> 90
        4 -> 120
        5 -> 180
        6 -> 240
        7 -> 300
        else -> 300
    }

    /**
     * ParMoves — среднее число ходов игрока для победы. L4 = 12 зафиксировано в примере SPEC §2.2;
     * остальные уровни — инженерная оценка Петровича (минимум для победы + запас на FIFO/отход бота).
     */
    fun parMoves(levelNumber: Int): Int = when (levelNumber) {
        1 -> 5
        2 -> 6
        3 -> 7
        4 -> 12
        5 -> 12
        6 -> 16
        7 -> 12
        else -> 12
    }

    /** DifficultyCoeff: EASY 1.0, MEDIUM 1.2, UNBEATABLE 1.5. */
    fun difficultyCoeff(difficulty: Difficulty): Double = when (difficulty) {
        Difficulty.EASY -> 1.0
        Difficulty.MEDIUM -> 1.2
        Difficulty.UNBEATABLE -> 1.5
    }

    /** SpeedBonus = Max(0, (ParTime / ActualTime) * 500). ActualTime <= 0 считаем равным ParTime. */
    fun speedBonus(actualTimeSec: Int, parTimeSec: Int): Int {
        val actual = if (actualTimeSec <= 0) parTimeSec else actualTimeSec
        val safePar = if (parTimeSec <= 0) 1 else parTimeSec
        return ((safePar.toDouble() / actual) * SPEED_BONUS_FACTOR).roundToInt().coerceAtLeast(0)
    }

    /** LivesBonus = lives * 150 (жизни на момент завершения уровня). */
    fun livesBonus(lives: Int): Int = lives.coerceAtLeast(0) * LIVES_BONUS_PER_LIFE

    /**
     * WinLossBalance: WIN +200 / DRAW +100 / LOSS -400; повторный запуск того же уровня — ещё -100.
     */
    fun winLossBalance(outcome: LevelOutcome, isRematch: Boolean): Int {
        val base = when (outcome) {
            LevelOutcome.WIN -> WIN_BALANCE
            LevelOutcome.DRAW -> DRAW_BALANCE
            LevelOutcome.LOSS -> LOSS_BALANCE
        }
        return base + if (isRematch) REMATCH_PENALTY else 0
    }

    /** InefficiencyPenalty = Max(0, (ActualMoves - ParMoves) * 50). */
    fun inefficiencyPenalty(actualMoves: Int, parMoves: Int): Int =
        (actualMoves - parMoves).coerceAtLeast(0) * INEFFICIENCY_PENALTY_PER_MOVE

    /**
     * Полный LevelScore по формуле SPEC §2.2.
     * Пример из ТЗ: L4 MEDIUM, 100s (Par 120), 3 жизни, WIN, 15 ходов (Par 12) → 2900.
     */
    fun levelScore(
        levelNumber: Int,
        difficulty: Difficulty,
        actualTimeSec: Int,
        lives: Int,
        outcome: LevelOutcome,
        actualMoves: Int,
        isRematch: Boolean
    ): Int {
        val base = (basePoints(levelNumber) * difficultyCoeff(difficulty)).roundToInt()
        val speed = speedBonus(actualTimeSec, parTimeSec(levelNumber))
        val livesPart = livesBonus(lives)
        val balance = winLossBalance(outcome, isRematch)
        val penalty = inefficiencyPenalty(actualMoves, parMoves(levelNumber))
        return base + speed + livesPart + balance - penalty
    }

    /**
     * SPEC §2.3: пороговая таблица процентилей.
     * < 5000 → 5%; ≥ 15000 → 30%; ≥ 35000 → 65%; ≥ 55000 → 90%; ≥ 75000 → 99.8%.
     */
    fun percentile(totalScore: Int): Double = when {
        totalScore >= 75000 -> 99.8
        totalScore >= 55000 -> 90.0
        totalScore >= 35000 -> 65.0
        totalScore >= 15000 -> 30.0
        else -> 5.0
    }

    /** «Вы лучше XX% игроков» — 65.0 → «65», 99.8 → «99.8». */
    fun formatPercentile(value: Double): String {
        val rounded = (value * 10).roundToInt() / 10.0
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    fun percentileText(totalScore: Int): String =
        "Вы лучше ${formatPercentile(percentile(totalScore))}% игроков"

    /**
     * Тиры фраз (SPEC §3): 5–20% → T1, 21–40% → T2, 41–60% → T3, 61–80% → T4, 81–95% → T5, 96–99.8% → T6.
     */
    fun tierForPercentile(percentileValue: Double): Int = when {
        percentileValue <= 20.0 -> 1
        percentileValue <= 40.0 -> 2
        percentileValue <= 60.0 -> 3
        percentileValue <= 80.0 -> 4
        percentileValue <= 95.0 -> 5
        else -> 6
    }
}