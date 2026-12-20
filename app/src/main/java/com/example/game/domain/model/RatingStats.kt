package com.example.game.domain.model

/**
 * FEAT-08: сквозные метрики рейтинга кампании, переживающие перезапуск приложения.
 *
 * Хранится в [com.example.game.domain.storage.RatingStorage] (SharedPreferences на устройстве,
 * in-memory в юнит-тестах) и дублируется в SavedStateHandle для выживания поворота экрана.
 *
 * @param totalScore накопленный рейтинг (сумма LevelScore по всем завершённым уровням)
 * @param levelTimesSec время чистого прохождения каждого завершённого уровня, сек
 * @param xWins победы игрока X (сессия/кампания)
 * @param oWins победы стороны O (бота)
 * @param draws ничьи
 * @param lastShownIndices индексы последних показанных фраз (анти-повтор, окно 15)
 */
data class RatingStats(
    val totalScore: Int = 0,
    val levelTimesSec: Map<Int, Int> = emptyMap(),
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0,
    val lastShownIndices: List<Int> = emptyList()
)