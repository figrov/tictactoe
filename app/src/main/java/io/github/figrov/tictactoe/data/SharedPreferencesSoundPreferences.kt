package io.github.figrov.tictactoe.data

import android.content.Context
import io.github.figrov.tictactoe.domain.storage.SoundPreferences

/**
 * FEAT-09 (SPEC §7.3): состояние звука в SharedPreferences — переживает
 * полный перезапуск приложения (process death).
 */
class SharedPreferencesSoundPreferences(context: Context) : SoundPreferences {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

    override fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "sound_prefs"
        private const val KEY_ENABLED = "sound.enabled"
    }
}