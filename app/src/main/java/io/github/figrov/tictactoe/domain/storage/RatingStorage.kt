package io.github.figrov.tictactoe.domain.storage

import io.github.figrov.tictactoe.domain.model.RatingStats

/**
 * FEAT-08 (SPEC §2.1): порт персистентности рейтинга.
 *
 * Реализации: [InMemoryRatingStorage] (юнит-тесты и дефолт) и
 * SharedPreferencesRatingStorage из слоя `data` (переживает перезапуск приложения).
 */
interface RatingStorage {
    fun load(): RatingStats
    fun save(stats: RatingStats)
}

/**
 * In-memory реализация — свежий экземпляр на каждый ViewModel в тестах,
 * никаких статических синглтонов, чтобы тесты не наследовали состояние друг друга.
 */
class InMemoryRatingStorage(initial: RatingStats = RatingStats()) : RatingStorage {
    private var stats: RatingStats = initial

    override fun load(): RatingStats = stats

    override fun save(stats: RatingStats) {
        this.stats = stats
    }
}