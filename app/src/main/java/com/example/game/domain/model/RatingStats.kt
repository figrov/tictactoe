package com.example.game.domain.model

import com.example.game.domain.engine.RatingEngine

/**
 * FEAT-09 (SPEC §6.1): сквозные метрики рейтинга кампании, переживающие перезапуск приложения.
 *
 * Ключевое изменение FEAT-08 → FEAT-09: рейтинг больше НЕ копится аддитивно (перепрохождение
 * уровня накручивало очки). Теперь хранится ЛУЧШИЙ LevelScore за каждый пройденный уровень
 * (`levelBestScores`) и число поражений (`losses`).
 *
 * Сквозной рейтинг = Σ(levelBestScores.values) − LOSS_PENALTY × losses.
 * Поражение (LOSS) уровня-очков НЕ даёт (уровень не пройден) — только −150 в сквозном рейтинге.
 *
 * @param levelBestScores лучший LevelScore за каждый пройденный уровень (WIN/DRAW)
 * @param losses общее число поражений в кампании (штраф −150 за каждое)
 * @param levelTimesSec время чистого прохождения каждого завершённого уровня, сек
 * @param xWins победы игрока X (сессия/кампания)
 * @param oWins победы стороны O (бота)
 * @param draws ничьи
 * @param lastShownIndices индексы последних показанных фраз (анти-повтор, окно 15)
 */
data class RatingStats(
    val levelBestScores: Map<Int, Int> = emptyMap(),
    val losses: Int = 0,
    val levelTimesSec: Map<Int, Int> = emptyMap(),
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0,
    val lastShownIndices: List<Int> = emptyList()
) {
    /**
     * Сквозной рейтинг кампании (SPEC §6.1): сумма лучших очков уровней минус штраф за поражения.
     * Вычисляемое свойство — всегда согласовано с levelBestScores/losses, рассинхрон невозможен.
     */
    val totalScore: Int
        get() = levelBestScores.values.sum() - RatingEngine.LOSS_PENALTY * losses

    /** Сколько уровней уже принесло очки (для UI и тестов Кузьмича). */
    val clearedLevels: Int get() = levelBestScores.size
}