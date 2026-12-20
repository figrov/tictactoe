package com.example.game.data

import android.content.Context
import com.example.game.domain.model.RatingStats
import com.example.game.domain.storage.RatingStorage

/**
 * FEAT-08 (SPEC §2.1): персистентность рейтинга через SharedPreferences —
 * данные переживают полный перезапуск приложения (process death).
 *
 * Формат сериализации примитивов (Bundle-safe):
 * - totalScore/xWins/oWins/draws — Int;
 * - levelTimesSec — строка "1:95,3:120";
 * - lastShownIndices — строка "3,17,42".
 */
class SharedPreferencesRatingStorage(context: Context) : RatingStorage {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): RatingStats {
        val levelTimes = parseLevelTimes(prefs.getString(KEY_TIMES, ""))
        val lastShown = (prefs.getString(KEY_LAST_SHOWN, "") ?: "")
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0 until com.example.game.domain.engine.QuoteDatabase.TOTAL_QUOTES }
        return RatingStats(
            totalScore = prefs.getInt(KEY_TOTAL_SCORE, 0),
            levelTimesSec = levelTimes,
            xWins = prefs.getInt(KEY_X_WINS, 0),
            oWins = prefs.getInt(KEY_O_WINS, 0),
            draws = prefs.getInt(KEY_DRAWS, 0),
            lastShownIndices = lastShown
        )
    }

    override fun save(stats: RatingStats) {
        val timesRaw = stats.levelTimesSec.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        prefs.edit()
            .putInt(KEY_TOTAL_SCORE, stats.totalScore)
            .putString(KEY_TIMES, timesRaw)
            .putInt(KEY_X_WINS, stats.xWins)
            .putInt(KEY_O_WINS, stats.oWins)
            .putInt(KEY_DRAWS, stats.draws)
            .putString(KEY_LAST_SHOWN, stats.lastShownIndices.joinToString(","))
            .apply()
    }

    private fun parseLevelTimes(raw: String?): Map<Int, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(",").mapNotNull { pair ->
            val parts = pair.split(":")
            if (parts.size == 2) {
                val level = parts[0].trim().toIntOrNull()?.takeIf { it > 0 }
                val seconds = parts[1].trim().toIntOrNull()?.takeIf { it >= 0 }
                if (level != null && seconds != null) level to seconds else null
            } else {
                null
            }
        }.toMap()
    }

    companion object {
        private const val PREFS_NAME = "campaign_rating_prefs"
        private const val KEY_TOTAL_SCORE = "rating.totalScore"
        private const val KEY_TIMES = "rating.levelTimes"
        private const val KEY_X_WINS = "rating.xWins"
        private const val KEY_O_WINS = "rating.oWins"
        private const val KEY_DRAWS = "rating.draws"
        private const val KEY_LAST_SHOWN = "rating.lastShownIndices"
    }
}