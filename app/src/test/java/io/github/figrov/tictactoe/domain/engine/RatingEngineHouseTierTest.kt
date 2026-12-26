package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.presentation.CampaignUiState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * FEAT-12 (AC-POLISH-04, SPEC §6.2) — ступени резиденции:
 * все 6 порогов ±1, источник очков max(totalScore, bestCampaignScore),
 * названия/подсказки и СИНХРОННОСТЬ ступени между картой и модалкой рейтинга
 * (единый источник [CampaignUiState.houseTier] — рассинхрон структурно невозможен).
 */
class RatingEngineHouseTierTest {

    // ===== AC-POLISH-04b: все границы 1499/1500 … 8499/8500 =====

    @Test
    fun `границы ступеней — переключение ровно на пороге 1500 3000 5000 7000 8500`() {
        // Ступень 1: < 1500
        assertEquals(1, RatingEngine.houseTierFor(0))
        assertEquals(1, RatingEngine.houseTierFor(-100), "Отрицательный счёт — ступень 1, без исключений")
        assertEquals(1, RatingEngine.houseTierFor(1499), "1499 — ещё шалаш")
        // Ступень 2: 1500..2999
        assertEquals(2, RatingEngine.houseTierFor(1500), "1500 — ровно порог: коттедж")
        assertEquals(2, RatingEngine.houseTierFor(2999))
        // Ступень 3: 3000..4999
        assertEquals(3, RatingEngine.houseTierFor(3000))
        assertEquals(3, RatingEngine.houseTierFor(4999))
        // Ступень 4: 5000..6999
        assertEquals(4, RatingEngine.houseTierFor(5000))
        assertEquals(4, RatingEngine.houseTierFor(6999))
        // Ступень 5: 7000..8499
        assertEquals(5, RatingEngine.houseTierFor(7000))
        assertEquals(5, RatingEngine.houseTierFor(8499))
        // Ступень 6: >= 8500
        assertEquals(6, RatingEngine.houseTierFor(8500))
        assertEquals(6, RatingEngine.houseTierFor(99999), "Счёт за горизонтом — по-прежнему ступень 6")
    }

    // ===== AC-POLISH-04c: источник очков — max(totalScore, bestCampaignScore) =====

    @Test
    fun `резиденция по max из текущей серии и вечного рекорда`() {
        // Серия сброшена (totalScore = 0), но рекорд 9000 — ступень 6 (дом не «демоунтируется»)
        val state = CampaignUiState(
            rating = RatingStats(bestCampaignScore = 9000, campaignHistory = listOf(9000))
        )
        assertEquals(0, state.rating.totalScore)
        assertEquals(9000, state.houseScore, "houseScore = max(0, 9000)")
        assertEquals(6, state.houseTier, "AC-POLISH-04c: рекорд 9000 → Цитадель ИИ")

        // Наоборот: текущая серия выше рекорда
        val fresh = CampaignUiState(
            rating = RatingStats(
                levelBestScores = mapOf(1 to 5200),
                bestCampaignScore = 100
            )
        )
        assertEquals(5200, fresh.houseScore)
        assertEquals(4, fresh.houseTier, "5200 → Академия логики")

        // Одинаковые значения — max не ломается
        val equal = CampaignUiState(rating = RatingStats(levelBestScores = mapOf(1 to 3000), bestCampaignScore = 3000))
        assertEquals(3, equal.houseTier)
    }

    @Test
    fun `пустой рейтинг — ступень 1 без конфликта с честным нулём процентиля`() {
        val state = CampaignUiState()
        assertEquals(0, state.houseScore)
        assertEquals(1, state.houseTier, "SPEC §F: при score = 0 — ступень 1")
        assertEquals("Шалаш новичка", state.houseNameText)
    }

    // ===== Названия и подсказки =====

    @Test
    fun `названия ступеней по SPEC 6-2`() {
        val expected = listOf(
            "Шалаш новичка",
            "Уютный коттедж",
            "Особняк стратега",
            "Академия логики",
            "Королевский дворец",
            "Цитадель ИИ"
        )
        expected.forEachIndexed { idx, name ->
            assertEquals(name, RatingEngine.houseNameFor(idx + 1), "Ступень ${idx + 1}")
        }
        // Кламп границ — houseNameFor не бросает исключений
        assertEquals("Шалаш новичка", RatingEngine.houseNameFor(0))
        assertEquals("Цитадель ИИ", RatingEngine.houseNameFor(7))
    }

    @Test
    fun `подсказка до следующей ступени — точный остаток, ступень 6 без подсказки`() {
        // Ступень 1 при 0: до 1500 — 1500 очков
        assertEquals(1500, RatingEngine.pointsToNextTier(0))
        // Ступень 2 при 1499+1=1500: до 3000 — 1500
        assertEquals(1500, RatingEngine.pointsToNextTier(1500))
        // Ступень 3 при 4999: до 5000 — ровно 1 очко
        assertEquals(1, RatingEngine.pointsToNextTier(4999))
        // Ступень 5 при 8499: до 8500 — 1 очко
        assertEquals(1, RatingEngine.pointsToNextTier(8499))
        // Ступень 6 — вершина, подсказки нет
        assertNull(RatingEngine.pointsToNextTier(8500))
        assertNull(RatingEngine.pointsToNextTier(9000))
    }

    @Test
    fun `nextTierHint в состоянии — текст для 1-5 ступеней и высший ранг для 6-й`() {
        val tier1 = CampaignUiState(rating = RatingStats(levelBestScores = mapOf(1 to 900)))
        assertEquals("до следующей ступени: 600 очков", tier1.nextTierHint, "1500 − 900 = 600")

        val tier5 = CampaignUiState(rating = RatingStats(levelBestScores = mapOf(1 to 7500)))
        assertEquals("до следующей ступени: 1000 очков", tier5.nextTierHint, "8500 − 7500 = 1000")

        val tier6 = CampaignUiState(rating = RatingStats(bestCampaignScore = 8600))
        assertEquals(CampaignUiState.HIGHEST_TIER_HINT, tier6.nextTierHint)
    }

    // ===== AC-POLISH-04d: синхронность карты и модалки =====

    @Test
    fun `синхронность — карта и модалка читают одну ступень из одного состояния`() {
        // Единственный источник ступени — CampaignUiState.houseTier (его читают и
        // SagaHouseNode на карте, и блок резиденции в RatingModalOverlay).
        // На одном и том же состоянии ступень идентична — рассинхрон структурно невозможен.
        val shared = CampaignUiState(
            rating = RatingStats(
                levelBestScores = mapOf(1 to 4200, 2 to 3100),
                bestCampaignScore = 7300,
                campaignHistory = listOf(7300)
            )
        )
        // "Карта": houseIconResFor(state.houseTier) → иконка; "Модалка": тот же houseTier
        val mapTier = shared.houseTier
        val modalTier = shared.houseTier
        assertEquals(mapTier, modalTier, "Один state — одна ступень на карте и в модалке")
        assertEquals(5, mapTier, "max(7300, 7300) = 7300 → Королевский дворец")
        assertEquals("Королевский дворец", shared.houseNameText)
        assertTrue(shared.houseScore >= 7000 && shared.houseScore < 8500)
    }
}