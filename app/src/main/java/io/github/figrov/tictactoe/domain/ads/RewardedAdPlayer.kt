package io.github.figrov.tictactoe.domain.ads

import io.github.figrov.tictactoe.domain.gift.GiftEngine
import kotlinx.coroutines.delay

/** Результат просмотра rewarded-рекламы (SPEC §5). */
enum class AdResult {
    /** Награда начислена — подарок применяется (SPEC §8.3). */
    REWARD_EARNED,

    /** Реклама не засчитана (будущий реальный SDK): диалог возвращается в OFFER,
     * окно живёт до истечения, кулдаун НЕ перезапускается (SPEC §5). */
    NOT_REWARDED
}

/**
 * FEAT-14 (SPEC §5): порт просмотра rewarded-рекламы. Домен и ViewModel от
 * Android SDK НЕ зависят; реальная реализация (РСЯ/VK/AppMetrica) появится
 * в `data/ads/` отдельной задачей.
 */
interface RewardedAdPlayer {
    suspend fun showRewardedAd(): AdResult
}

/**
 * Симулятор для текущей сборки (SPEC §5 / AC-GIFT-15): чистая корутина
 * `delay(durationMs)` → гарантированный `REWARD_EARNED` (без задержки в тестах —
 * [kotlinx.coroutines.test.runTest] virtual time). Индикатор «Загрузка рекламы…»
 * рисуется по состоянию VM, а не плеером.
 */
class SimulatedRewardedAdPlayer(
    private val durationMs: Long = GiftEngine.AD_SIMULATED_DURATION_MS
) : RewardedAdPlayer {

    override suspend fun showRewardedAd(): AdResult {
        delay(durationMs)
        return AdResult.REWARD_EARNED
    }
}