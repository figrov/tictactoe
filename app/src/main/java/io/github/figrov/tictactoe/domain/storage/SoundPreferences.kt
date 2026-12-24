package io.github.figrov.tictactoe.domain.storage

/**
 * FEAT-09 (SPEC §7.3): персистентность тумблера звука.
 *
 * Реализации: [InMemorySoundPreferences] (юнит-тесты, дефолт) и
 * [io.github.figrov.tictactoe.data.SharedPreferencesSoundPreferences] (переживает перезапуск приложения).
 */
interface SoundPreferences {
    fun isEnabled(): Boolean
    fun setEnabled(enabled: Boolean)
}

/**
 * In-memory реализация — свежий экземпляр на каждый ViewModel в тестах,
 * никаких статических синглтонов (изоляция тестов гарантирована).
 */
class InMemorySoundPreferences(initialEnabled: Boolean = true) : SoundPreferences {
    private var enabled: Boolean = initialEnabled

    override fun isEnabled(): Boolean = enabled

    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }
}