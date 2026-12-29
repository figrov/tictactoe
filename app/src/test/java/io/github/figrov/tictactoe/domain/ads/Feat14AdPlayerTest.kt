package io.github.figrov.tictactoe.domain.ads

import io.github.figrov.tictactoe.domain.gift.GiftEngine
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * FEAT-14 (SPEC §5, AC-GIFT-15) — симулятор rewarded-рекламы.
 * Кузьмич (QA): тест-класса не было в поставке Петровича, хотя SPEC §15.1
 * требовал Feat14AdPlayerTest — дописан на этапе QA.
 * Виртуальное время runTest: delay проверяется ТОЧНО, без реальных секунд.
 */
class Feat14AdPlayerTest {

    @Test
    fun `simulated ad always returns REWARD_EARNED after full duration`() = runTest {
        val player = SimulatedRewardedAdPlayer()
        val start = currentTime
        val result = player.showRewardedAd()
        assertEquals(AdResult.REWARD_EARNED, result, "Симулятор гарантирует награду (SPEC §5)")
        assertEquals(
            GiftEngine.AD_SIMULATED_DURATION_MS,
            currentTime - start,
            "Индикатор «Загрузка рекламы…» держится ровно AD_SIMULATED_DURATION_MS"
        )
        assertEquals(1_500L, GiftEngine.AD_SIMULATED_DURATION_MS, "AC-GIFT-15: загрузка ≥ 1.5 с")
    }

    @Test
    fun `custom duration is respected exactly`() = runTest {
        val player = SimulatedRewardedAdPlayer(durationMs = 700L)
        val start = currentTime
        assertEquals(AdResult.REWARD_EARNED, player.showRewardedAd())
        assertEquals(700L, currentTime - start)
    }

    @Test
    fun `repeated views are deterministic`() = runTest {
        val player = SimulatedRewardedAdPlayer(durationMs = 100L)
        repeat(5) {
            val start = currentTime
            assertEquals(AdResult.REWARD_EARNED, player.showRewardedAd())
            assertEquals(100L, currentTime - start, "Каждый просмотр детерминирован (seed-free)")
        }
    }
}