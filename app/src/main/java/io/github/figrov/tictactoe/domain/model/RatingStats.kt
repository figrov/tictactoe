package io.github.figrov.tictactoe.domain.model

import io.github.figrov.tictactoe.domain.engine.RatingEngine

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
 * @param playerName FEAT-10 (SPEC §3.1): имя игрока (пусто — ещё не задано, дефолт «Игрок»)
 * @param bestCampaignScore FEAT-10 (SPEC §3.3): максимум totalScore за ВСЮ историю серий —
 *   НЕ сбрасывается при NewCampaign/ResetCampaign
 * @param campaignHistory FEAT-10 (SPEC §3.3): итоговые очки завершённых серий (7/7 победа
 *   или поражение при lives == 0) — динамика рекордов в модалке рейтинга
 */
data class RatingStats(
    val levelBestScores: Map<Int, Int> = emptyMap(),
    val losses: Int = 0,
    val levelTimesSec: Map<Int, Int> = emptyMap(),
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0,
    val lastShownIndices: List<Int> = emptyList(),
    val playerName: String = "",
    val bestCampaignScore: Int = 0,
    val campaignHistory: List<Int> = emptyList()
) {
    /**
     * Сквозной рейтинг кампании (SPEC §6.1): сумма лучших очков уровней минус штраф за поражения.
     * Вычисляемое свойство — всегда согласовано с levelBestScores/losses, рассинхрон невозможен.
     * FEAT-10-FIX: `.coerceAtLeast(0)` — отрицательный сквозной счёт (много поражений при пустых
     * уровнях) в UI показывается как честный 0, а не «−300 очков» (анти-демотивация, SPEC §3.2).
     */
    val totalScore: Int
        get() = (levelBestScores.values.sum() - RatingEngine.LOSS_PENALTY * losses).coerceAtLeast(0)

    /** Сколько уровней уже принесло очки (для UI и тестов Кузьмича). */
    val clearedLevels: Int get() = levelBestScores.size

    /**
     * FEAT-10 (SPEC §3.3): сброс ТЕКУЩЕЙ серии — очки, таблица уровней и счётчики обнуляются.
     * playerName, bestCampaignScore и история завершённых серий НЕ сбрасываются (SPEC §3.3).
     */
    fun resetCurrentSeries(): RatingStats = copy(
        levelBestScores = emptyMap(),
        losses = 0,
        levelTimesSec = emptyMap(),
        xWins = 0,
        oWins = 0,
        draws = 0
    )
}