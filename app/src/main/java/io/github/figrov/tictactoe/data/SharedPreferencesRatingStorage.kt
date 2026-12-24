package io.github.figrov.tictactoe.data

import android.content.Context
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.domain.storage.RatingStorage

/**
 * FEAT-09 (SPEC §6.1): персистентность рейтинга через SharedPreferences —
 * данные переживают полный перезапуск приложения (process death).
 *
 * Формат сериализации примитивов (Bundle-safe):
 * - levelBestScores — строка "1:650,4:1175" (лучший LevelScore за каждый уровень);
 * - losses — Int;
 * - levelTimesSec — строка "1:95,3:120";
 * - lastShownIndices — строка "3,17,42".
 *
 * totalScore больше НЕ хранится — это вычисляемое свойство RatingStats
 * (Σ best − 150 × losses), рассинхрон исключён архитектурно.
 */
class SharedPreferencesRatingStorage(context: Context) : RatingStorage {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): RatingStats {
        val bestScores = parsePairs(prefs.getString(KEY_BEST_SCORES, ""))
        val levelTimes = parsePairs(prefs.getString(KEY_TIMES, ""))
        val lastShown = (prefs.getString(KEY_LAST_SHOWN, "") ?: "")
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0 until io.github.figrov.tictactoe.domain.engine.QuoteDatabase.TOTAL_QUOTES }
        return RatingStats(
            levelBestScores = bestScores,
            losses = prefs.getInt(KEY_LOSSES, 0),
            levelTimesSec = levelTimes,
            xWins = prefs.getInt(KEY_X_WINS, 0),
            oWins = prefs.getInt(KEY_O_WINS, 0),
            draws = prefs.getInt(KEY_DRAWS, 0),
            lastShownIndices = lastShown,
            // FEAT-10 (SPEC §3.1/§3.3): имя игрока, лучший рекорд и история серий —
            // переживают полный перезапуск приложения
            playerName = prefs.getString(KEY_PLAYER_NAME, "") ?: "",
            bestCampaignScore = prefs.getInt(KEY_BEST_CAMPAIGN, 0),
            campaignHistory = (prefs.getString(KEY_CAMPAIGN_HISTORY, "") ?: "")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
        )
    }

    override fun save(stats: RatingStats) {
        val bestRaw = stats.levelBestScores.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        val timesRaw = stats.levelTimesSec.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        prefs.edit()
            .putString(KEY_BEST_SCORES, bestRaw)
            .putInt(KEY_LOSSES, stats.losses)
            .putString(KEY_TIMES, timesRaw)
            .putInt(KEY_X_WINS, stats.xWins)
            .putInt(KEY_O_WINS, stats.oWins)
            .putInt(KEY_DRAWS, stats.draws)
            .putString(KEY_LAST_SHOWN, stats.lastShownIndices.joinToString(","))
            .putString(KEY_PLAYER_NAME, stats.playerName)
            .putInt(KEY_BEST_CAMPAIGN, stats.bestCampaignScore)
            .putString(KEY_CAMPAIGN_HISTORY, stats.campaignHistory.joinToString(","))
            .apply()
    }

    /** Парсинг «1:650,4:1175» → Map<Int, Int>. */
    private fun parsePairs(raw: String?): Map<Int, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(",").mapNotNull { pair ->
            val parts = pair.split(":")
            if (parts.size == 2) {
                val key = parts[0].trim().toIntOrNull()?.takeIf { it > 0 }
                val value = parts[1].trim().toIntOrNull()
                if (key != null && value != null) key to value else null
            } else {
                null
            }
        }.toMap()
    }

    companion object {
        private const val PREFS_NAME = "campaign_rating_prefs"
        private const val KEY_BEST_SCORES = "rating.bestScores"
        private const val KEY_LOSSES = "rating.losses"
        private const val KEY_TIMES = "rating.levelTimes"
        private const val KEY_X_WINS = "rating.xWins"
        private const val KEY_O_WINS = "rating.oWins"
        private const val KEY_DRAWS = "rating.draws"
        private const val KEY_LAST_SHOWN = "rating.lastShownIndices"
        // FEAT-10 (SPEC §3.1/§3.3)
        private const val KEY_PLAYER_NAME = "rating.playerName"
        private const val KEY_BEST_CAMPAIGN = "rating.bestCampaignScore"
        private const val KEY_CAMPAIGN_HISTORY = "rating.campaignHistory"
    }
}