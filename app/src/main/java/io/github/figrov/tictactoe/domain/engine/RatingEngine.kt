package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.Difficulty
import kotlin.math.roundToInt

/**
 * Исход завершения уровня для формулы рейтинга (SPEC FEAT-08 §2.2, FEAT-09 §6.1).
 */
enum class LevelOutcome { WIN, DRAW, LOSS }

/**
 * FEAT-09 (SPEC §6.1): чистый детерминированный расчёт LevelScore.
 *
 * `LevelScore = (BasePoints * DifficultyCoeff) + SpeedBonus + LivesBonus + ResultBonus - InefficiencyPenalty`
 *
 * LevelScore фиксируется ТОЛЬКО при WIN/DRAW (уровень пройден). Поражение уровня-очков
 * не приносит (штраф за поражение живёт в сквозном рейтинге: [LOSS_PENALTY] × losses).
 *
 * Ключевые отличия от FEAT-08 (девальвация рейтинга Семёныча):
 * - BasePoints снижены (250..1400 вместо 1000..5000) — таргет L1–L4 ≈ 2500–4000;
 * - SpeedBonus ограничен кэпом +150 за уровень (быстрее ParTime не накручивается);
 * - скриншот-пример ТЗ: L4 UNBEATABLE, 100s, 3 жизни, WIN, 15 ходов → 525 + 150 + 450 + 200 − 150 = 1175.
 */
object RatingEngine {

    const val LIVES_BONUS_PER_LIFE = 150
    const val WIN_BALANCE = 200
    const val DRAW_BALANCE = 100
    const val LOSS_BALANCE = -400
    const val REMATCH_PENALTY = -100
    const val INEFFICIENCY_PENALTY_PER_MOVE = 50
    const val SPEED_BONUS_FACTOR = 500

    /** FEAT-09 (SPEC §6.1): кэп SpeedBonus — максимум +150 очков за уровень. */
    const val SPEED_BONUS_CAP = 150

    /** FEAT-09 (SPEC §6.1): штраф за поражение в СКВОЗНОМ рейтинге — −150 за каждое. */
    const val LOSS_PENALTY = 150

    /**
     * BasePoints по номеру уровня (SPEC §6.1): 250/250/350/350/450/500/1400.
     */
    fun basePoints(levelNumber: Int): Int = when (levelNumber) {
        1, 2 -> 250
        3, 4 -> 350
        5 -> 450
        6 -> 500
        else -> 1400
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

    /** DifficultyCoeff: EASY 1.0, MEDIUM 1.2, UNBEATABLE 1.5 (L3–L7). */
    fun difficultyCoeff(difficulty: Difficulty): Double = when (difficulty) {
        Difficulty.EASY -> 1.0
        Difficulty.MEDIUM -> 1.2
        Difficulty.UNBEATABLE -> 1.5
    }

    /**
     * SpeedBonus = Min(150, Max(0, (ParTime / ActualTime) × 500)).
     * FEAT-09 (SPEC §6.1): кэп +150 — гонка за скорость больше не бесконечна.
     * ActualTime <= 0 считаем равным ParTime.
     */
    fun speedBonus(actualTimeSec: Int, parTimeSec: Int): Int {
        val actual = if (actualTimeSec <= 0) parTimeSec else actualTimeSec
        val safePar = if (parTimeSec <= 0) 1 else parTimeSec
        val raw = ((safePar.toDouble() / actual) * SPEED_BONUS_FACTOR).roundToInt().coerceAtLeast(0)
        return raw.coerceAtMost(SPEED_BONUS_CAP)
    }

    /** LivesBonus = lives × 150 (жизни на момент завершения уровня). */
    fun livesBonus(lives: Int): Int = lives.coerceAtLeast(0) * LIVES_BONUS_PER_LIFE

    /**
     * ResultBonus: WIN +200 / DRAW +100; повторный запуск того же уровня — ещё −100 (REMATCH).
     * FEAT-09: в формулу уровня LOSS не заходит (поражение = уровень не пройден).
     */
    fun winLossBalance(outcome: LevelOutcome, isRematch: Boolean): Int {
        val base = when (outcome) {
            LevelOutcome.WIN -> WIN_BALANCE
            LevelOutcome.DRAW -> DRAW_BALANCE
            LevelOutcome.LOSS -> LOSS_BALANCE
        }
        return base + if (isRematch) REMATCH_PENALTY else 0
    }

    /** InefficiencyPenalty = Max(0, (ActualMoves - ParMoves) × 50). */
    fun inefficiencyPenalty(actualMoves: Int, parMoves: Int): Int =
        (actualMoves - parMoves).coerceAtLeast(0) * INEFFICIENCY_PENALTY_PER_MOVE

    /**
     * Полный LevelScore по формуле SPEC §6.1 (фиксируется при WIN/DRAW).
     * Пример из ТЗ Семёныча: L4 UNBEATABLE, 100s (Par 120), 3 жизни, WIN, 15 ходов (Par 12) → 1175.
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
     * FEAT-09 (SPEC §6.2): пороговая таблица процентилей (piecewise-linear):
     * <2500 → 5–45%, 2500–4000 → ~50%, 4000–5500 → 60–70%,
     * 5500–7000 → 70–80%, 7000–8500 → 80–90%, ≥8500 → 90–99.8%.
     */
    fun percentile(totalScore: Int): Double {
        val raw = when {
            totalScore < 2500 -> 5.0 + 40.0 * totalScore / 2500.0
            totalScore < 4000 -> 45.0 + 10.0 * (totalScore - 2500) / 1500.0
            totalScore < 5500 -> 55.0 + 15.0 * (totalScore - 4000) / 1500.0
            totalScore < 7000 -> 70.0 + 10.0 * (totalScore - 5500) / 1500.0
            totalScore < 8500 -> 80.0 + 10.0 * (totalScore - 7000) / 1500.0
            // ≥8500 → 90–99.8%: 99.8% достижим только на 7/7 (идеальная кампания ≈ 10725 очков)
            else -> 90.0 + 9.8 * (totalScore - 8500).toDouble() / 2225.0
        }
        return raw.coerceIn(5.0, 99.8)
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

    // ===== FEAT-10 (SPEC §3.2): «честный 0» для игроков без единого очка =====

    /** Текст-приглашение вместо демотивирующего «Вы лучше 5%» при нулевом прогрессе. */
    const val HONEST_ZERO_HINT = "Сыграй первую партию, чтобы попасть в рейтинг"

    /**
     * FEAT-10 (SPEC §3.2): «честный ноль» — totalScore ≤ 0 ИЛИ не сыграно ни одной партии
     * (ни пройденных уровней, ни поражений). Таким игрокам показываем 0%, а не «Вы лучше 5%».
     */
    fun isHonestZero(totalScore: Int, clearedLevels: Int, losses: Int): Boolean =
        totalScore <= 0 || (clearedLevels == 0 && losses == 0)

    /** Процентиль для UI: 0.0 при «честном нуле», иначе табличная [percentile]. */
    fun honestPercentile(totalScore: Int, clearedLevels: Int, losses: Int): Double =
        if (isHonestZero(totalScore, clearedLevels, losses)) 0.0 else percentile(totalScore)

    /** «0%» при «честном нуле», иначе «Вы лучше XX% игроков». */
    fun honestPercentileText(totalScore: Int, clearedLevels: Int, losses: Int): String =
        if (isHonestZero(totalScore, clearedLevels, losses)) {
            "0%"
        } else {
            percentileText(totalScore)
        }

    /**
     * Тиры фраз (SPEC §6.3): 5–20% → T1, 21–40% → T2, 41–60% → T3, 61–80% → T4, 81–95% → T5, 96–99.8% → T6.
     */
    fun tierForPercentile(percentileValue: Double): Int = when {
        percentileValue <= 20.0 -> 1
        percentileValue <= 40.0 -> 2
        percentileValue <= 60.0 -> 3
        percentileValue <= 80.0 -> 4
        percentileValue <= 95.0 -> 5
        else -> 6
    }

    // ===== FEAT-12 (SPEC §6.2): эволюция резиденции — 6 ступеней по рейтингу =====

    /**
     * Пороговые очки ступеней резиденции (SPEC §6.2): 1500 / 3000 / 5000 / 7000 / 8500.
     * Ступень N открывается при score ≥ порога[N-1]; ступень 6 — вершина (≥ 8500).
     */
    val HOUSE_TIER_THRESHOLDS: List<Int> = listOf(1500, 3000, 5000, 7000, 8500)

    /** Названия резиденций по ступеням 1..6 (SPEC §6.2; иконки ic_house_1_hut … ic_house_6_skyscraper). */
    val HOUSE_NAMES: List<String> = listOf(
        "Шалаш новичка",    // 1: < 1500   — ic_house_1_hut
        "Уютный коттедж",   // 2: 1500..2999 — ic_house_2_cottage
        "Особняк стратега", // 3: 3000..4999 — ic_house_3_mansion
        "Академия логики",  // 4: 5000..6999 — ic_house_4_university
        "Королевский дворец", // 5: 7000..8499 — ic_house_5_palace
        "Цитадель ИИ"       // 6: ≥ 8500   — ic_house_6_skyscraper
    )

    /**
     * FEAT-12 (AC-POLISH-04): чистая детерминированная функция ступени резиденции по очкам.
     * 1499 → 1, 1500 → 2, 2999 → 2, 3000 → 3, 4999 → 3, 5000 → 4, 6999 → 4,
     * 7000 → 5, 8499 → 5, 8500 → 6. Источник очков — [io.github.figrov.tictactoe.presentation.CampaignUiState.houseScore]
     * (max текущего series и bestCampaignScore) — резиденция не «демоунтируется» после NewCampaign.
     */
    fun houseTierFor(score: Int): Int = HOUSE_TIER_THRESHOLDS.count { score >= it } + 1

    /** Название резиденции по ступени (1..6), клампится границами — без исключений. */
    fun houseNameFor(tier: Int): String =
        HOUSE_NAMES[(tier - 1).coerceIn(0, HOUSE_NAMES.lastIndex)]

    /**
     * Очков до следующей ступени (ступени 1–5); для ступени 6 (вершина) — null,
     * подсказка в модалке рейтинга скрывается. Отрицательных значений не бывает:
     * порог следующей ступени всегда строгo выше текущего score.
     */
    fun pointsToNextTier(score: Int): Int? {
        val tier = houseTierFor(score)
        if (tier >= HOUSE_TIER_THRESHOLDS.size + 1) return null
        return HOUSE_TIER_THRESHOLDS[tier - 1] - score
    }
}