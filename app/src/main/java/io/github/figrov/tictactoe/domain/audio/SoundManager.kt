package io.github.figrov.tictactoe.domain.audio

/**
 * FEAT-09 (SPEC §7.2): звуковые события кампании.
 */
enum class SoundEvent {
    /** Клик игрока фигурой X — чистый тон 440 Гц. */
    CLICK_X,

    /** Клик/ход бота фигурой O — чистый тон 523 Гц (отличается от X). */
    CLICK_O,

    /** Исчезновение фигуры на VANISHING — мягкий нисходящий «свуш». */
    VANISH_SWOOSH,

    /** Победа в уровне — мажорный аккорд. */
    LEVEL_WIN,

    /** Потеря жизни (жизни остались) — минорный диссонанс. */
    LIFE_LOSS,

    /** Кампания провалена (жизни кончились) — тяжёлый минорный диссонанс. */
    GAME_LOSS,

    /** Финал L7 — масштабные фанфары. */
    L7_FINALE
}

/**
 * FEAT-09 (SPEC §7.1): порт проигрывания тонов.
 *
 * Production-реализация [io.github.figrov.tictactoe.data.AndroidSoundPlayer] генерирует PCM кодом
 * через AudioTrack (никаких внешних mp3/wav). В юнит-тестах и Paparazzi реализация НЕ
 * подставляется — SoundManager с null-плеером гарантированно no-op и не падает.
 */
interface SoundPlayer {
    fun play(event: SoundEvent)
}

/**
 * FEAT-09 (SPEC §7.1/§7.3): звуковой менеджер кампании.
 *
 * - Тоны генерируются кодом (PCM/WAV), внешние аудиофайлы запрещены;
 * - [player] = null (дефолт в unit/Paparazzi-тестах) → безопасный no-op, никаких падений;
 * - любое исключение аудио-слоя гасится runCatching (недоступность AudioTrack не роняет игру);
 * - [enabledProvider] читает актуальное состояние тумблера звука (переживает перезапуск
 *   через SharedPreferences — Wiring в MainActivity).
 */
class SoundManager(
    private val player: SoundPlayer? = null,
    private val enabledProvider: () -> Boolean = { true }
) {
    fun play(event: SoundEvent) {
        val enabled = runCatching { enabledProvider() }.getOrDefault(false)
        if (!enabled) return
        val p = player ?: return
        runCatching { p.play(event) }
    }
}