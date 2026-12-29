package io.github.figrov.tictactoe.data

import android.content.Context
import android.content.SharedPreferences
import io.github.figrov.tictactoe.domain.gift.GiftPhase
import io.github.figrov.tictactoe.domain.gift.GiftType
import io.github.figrov.tictactoe.domain.gift.PendingBuffs
import io.github.figrov.tictactoe.domain.storage.GiftPersistedState
import io.github.figrov.tictactoe.domain.storage.GiftPrefs

/**
 * FEAT-14 (SPEC §6.2): персистентность подарков через SharedPreferences —
 * кулдаун/окно/баффы/заряды переживают полный перезапуск приложения (process death).
 * Кулдаун НЕ сбрасывается рестартом: timestamps абсолютные.
 *
 * Формат (Bundle-safe, по образцу SharedPreferencesRatingStorage): enum — имя через
 * `valueOf` с защитой от неизвестных значений; nullable Long — через `contains(key)`
 * (отсутствие ключа == null, 0 — валидное значение времени никогда не используется как sentinel).
 */
class SharedPreferencesGiftPrefs(context: Context) : GiftPrefs {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): GiftPersistedState {
        val phase = prefs.getString(KEY_PHASE, null)
            ?.let { raw -> runCatching { GiftPhase.valueOf(raw) }.getOrNull() }
            ?: GiftPhase.IDLE
        val offeredGift = prefs.getString(KEY_OFFERED_GIFT, null)
            ?.let { raw -> runCatching { GiftType.valueOf(raw) }.getOrNull() }
        return GiftPersistedState(
            phase = phase,
            nextActivationAt = optionalLong(KEY_NEXT_ACTIVATION_AT),
            offerExpiresAt = optionalLong(KEY_OFFER_EXPIRES_AT),
            offeredGift = offeredGift,
            buffs = PendingBuffs(
                sleepyBot = prefs.getBoolean(KEY_BUFF_SLEEPY, false),
                defenseShield = prefs.getBoolean(KEY_BUFF_SHIELD, false),
                headStart = prefs.getBoolean(KEY_BUFF_HEAD_START, false),
                extraFigure = prefs.getBoolean(KEY_BUFF_EXTRA_FIGURE, false)
            ),
            undoCharges = prefs.getInt(KEY_UNDO_CHARGES, 0),
            hintCharges = prefs.getInt(KEY_HINT_CHARGES, 0)
        )
    }

    override fun save(state: GiftPersistedState) {
        prefs.edit()
            .putString(KEY_PHASE, state.phase.name)
            .putOptionalLong(KEY_NEXT_ACTIVATION_AT, state.nextActivationAt)
            .putOptionalLong(KEY_OFFER_EXPIRES_AT, state.offerExpiresAt)
            .putString(KEY_OFFERED_GIFT, state.offeredGift?.name)
            .putBoolean(KEY_BUFF_SLEEPY, state.buffs.sleepyBot)
            .putBoolean(KEY_BUFF_SHIELD, state.buffs.defenseShield)
            .putBoolean(KEY_BUFF_HEAD_START, state.buffs.headStart)
            .putBoolean(KEY_BUFF_EXTRA_FIGURE, state.buffs.extraFigure)
            .putInt(KEY_UNDO_CHARGES, state.undoCharges)
            .putInt(KEY_HINT_CHARGES, state.hintCharges)
            .apply()
    }

    private fun optionalLong(key: String): Long? =
        if (prefs.contains(key)) prefs.getLong(key, 0L) else null

    private fun SharedPreferences.Editor.putOptionalLong(
        key: String,
        value: Long?
    ): SharedPreferences.Editor = if (value == null) remove(key) else putLong(key, value)

    companion object {
        private const val PREFS_NAME = "campaign_gift_prefs"
        private const val KEY_PHASE = "phase"
        private const val KEY_NEXT_ACTIVATION_AT = "next_activation_at"
        private const val KEY_OFFER_EXPIRES_AT = "offer_expires_at"
        private const val KEY_OFFERED_GIFT = "offered_gift"
        private const val KEY_BUFF_SLEEPY = "buff_sleepy_bot"
        private const val KEY_BUFF_SHIELD = "buff_defense_shield"
        private const val KEY_BUFF_HEAD_START = "buff_head_start"
        private const val KEY_BUFF_EXTRA_FIGURE = "buff_extra_figure"
        private const val KEY_UNDO_CHARGES = "undo_charges"
        private const val KEY_HINT_CHARGES = "hint_charges"
    }
}