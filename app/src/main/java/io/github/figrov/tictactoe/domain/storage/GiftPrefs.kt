package io.github.figrov.tictactoe.domain.storage

import io.github.figrov.tictactoe.domain.gift.GiftPhase
import io.github.figrov.tictactoe.domain.gift.GiftType
import io.github.figrov.tictactoe.domain.gift.PendingBuffs

/**
 * FEAT-14 (SPEC §6.2): снапшот состояния подарков для персистентности между
 * перезапусками приложения. Кулдаун НЕ сбрасывается рестартом — timestamps
 * АБСОЛЮТНЫЕ (`nextActivationAt`/`offerExpiresAt` — момент на оси SystemClock).
 * `adState`/`dialogOpen` НЕ сохраняются (транзиентный UI, SPEC §6.3 шаг 4).
 */
data class GiftPersistedState(
    val phase: GiftPhase = GiftPhase.IDLE,
    val nextActivationAt: Long? = null,
    val offerExpiresAt: Long? = null,
    val offeredGift: GiftType? = null,
    val buffs: PendingBuffs = PendingBuffs(),
    val undoCharges: Int = 0,
    val hintCharges: Int = 0
)

/**
 * FEAT-14 (SPEC §6.2): порт персистентности подарков (по образцу [RatingStorage]).
 *
 * Реализации: [InMemoryGiftPrefs] (юнит-тесты и дефолт) и SharedPreferencesGiftPrefs
 * из слоя `data` (переживает перезапуск приложения).
 */
interface GiftPrefs {
    fun load(): GiftPersistedState
    fun save(state: GiftPersistedState)
}

/**
 * In-memory реализация — свежий экземпляр на каждый тест, никаких статических
 * синглтонов, чтобы тесты не наследовали состояние друг друга.
 */
class InMemoryGiftPrefs(initial: GiftPersistedState = GiftPersistedState()) : GiftPrefs {
    private var state: GiftPersistedState = initial

    override fun load(): GiftPersistedState = state

    override fun save(state: GiftPersistedState) {
        this.state = state
    }
}