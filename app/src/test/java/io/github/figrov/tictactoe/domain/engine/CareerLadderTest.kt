package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.presentation.CampaignUiState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * FEAT-13 (SPEC §6, T4.2/T4.5/T4.6) — карьерная лестница НИИ:
 * все 6 границ порогов ±1 (AC-CAR6), источник очков max(totalScore, bestCampaignScore),
 * 4×6 должностей, подсказки «До повышения: N очков» / «Высшая должность достигнута».
 * Заменяет удалённый RatingEngineHouseTierTest (резиденция FEAT-12 мёртв).
 */
class CareerLadderTest {

    // ===== AC-CAR6: все границы 1499/1500 … 8499/8500 =====

    @Test
    fun `границы ступеней карьеры — переключение ровно на порогах 1500 3000 5000 7000 8500`() {
        // Ступень 1: < 1500
        assertEquals(1, CareerLadder.careerTierFor(0))
        assertEquals(1, CareerLadder.careerTierFor(-100), "Отрицательный счёт — ступень 1, без исключений")
        assertEquals(1, CareerLadder.careerTierFor(1499), "1499 — ещё стажёр")
        // Ступень 2: 1500..2999
        assertEquals(2, CareerLadder.careerTierFor(1500), "1500 — ровно порог: научный сотрудник")
        assertEquals(2, CareerLadder.careerTierFor(2999))
        // Ступень 3: 3000..4999
        assertEquals(3, CareerLadder.careerTierFor(3000))
        assertEquals(3, CareerLadder.careerTierFor(4999))
        // Ступень 4: 5000..6999
        assertEquals(4, CareerLadder.careerTierFor(5000))
        assertEquals(4, CareerLadder.careerTierFor(6999))
        // Ступень 5: 7000..8499
        assertEquals(5, CareerLadder.careerTierFor(7000))
        assertEquals(5, CareerLadder.careerTierFor(8499))
        // Ступень 6: >= 8500
        assertEquals(6, CareerLadder.careerTierFor(8500))
        assertEquals(6, CareerLadder.careerTierFor(99999), "Счёт за горизонтом — по-прежнему вершина")
    }

    // ===== AC-CAR5: источник очков — max(totalScore, bestCampaignScore) =====

    @Test
    fun `карьера по max из текущей серии и вечного рекорда`() {
        // Серия сброшена (totalScore = 0), но рекорд 9000 — ступень 6 (карьера не «демонтируется»)
        val state = CampaignUiState(
            rating = RatingStats(bestCampaignScore = 9000, campaignHistory = listOf(9000))
        )
        assertEquals(0, state.rating.totalScore)
        assertEquals(9000, state.careerScore, "careerScore = max(0, 9000)")
        assertEquals(6, state.careerTier, "AC-CAR5: рекорд 9000 → вершина карьеры")

        // Наоборот: текущая серия выше рекорда
        val fresh = CampaignUiState(
            rating = RatingStats(
                levelBestScores = mapOf(1 to 5200),
                bestCampaignScore = 100
            )
        )
        assertEquals(5200, fresh.careerScore)
        assertEquals(4, CareerLadder.careerTierFor(fresh.careerScore), "5200 → ступень 4")

        // Одинаковые значения — max не ломается
        val equal = CampaignUiState(
            rating = RatingStats(levelBestScores = mapOf(1 to 3000), bestCampaignScore = 3000)
        )
        assertEquals(3, CareerLadder.careerTierFor(equal.careerScore))
    }

    @Test
    fun `пустой рейтинг — ступень 1 и дефолтная должность без конфликта с честным нулём`() {
        val state = CampaignUiState()
        assertEquals(0, state.careerScore)
        assertEquals(1, state.careerTier, "SPEC §10.3: при score = 0 — ступень 1")
        assertEquals(
            CareerLadder.CAREER_TITLES.first().first(),
            state.careerTitleText,
            "Дефолт — вариант 0 ступени 1 (детерминированный, seed-независимый)"
        )
        assertEquals("До повышения: 1500 очков", state.careerHintText)
    }

    // ===== Названия и подсказки (AC-CAR1/AC-CAR5) =====

    @Test
    fun `должности ступеней по SPEC T4-2 — 6 ступеней по 4 варианта`() {
        assertEquals(6, CareerLadder.CAREER_TITLES.size, "6 ступеней карьерной лестницы")
        assertEquals(6, CareerLadder.CAREER_RANK_NAMES.size)
        CareerLadder.CAREER_TITLES.forEachIndexed { idx, titles ->
            assertEquals(
                CareerLadder.TITLES_PER_TIER, titles.size,
                "Ступень ${idx + 1}: ровно 4 варианта должности"
            )
            titles.forEach { assertTrue(it.isNotBlank(), "Название должности не пустое") }
        }
        // Эталонные формулировки SPEC (дословно)
        assertEquals("Младший научный сотрудник (МНС)", CareerLadder.titleFor(1, 0))
        assertEquals("Научный сотрудник (НС)", CareerLadder.titleFor(2, 0))
        assertEquals("Старший научный сотрудник (СНС)", CareerLadder.titleFor(3, 0))
        assertEquals("Заведующий лабораторией ИИ", CareerLadder.titleFor(4, 0))
        assertEquals("Зам. директора НИИ по науке", CareerLadder.titleFor(5, 0))
        assertEquals("Ректор НИИ Искусственного Интеллекта", CareerLadder.titleFor(6, 0))
        // Кламп границ — titleFor не бросает исключений
        assertEquals(CareerLadder.CAREER_TITLES.first().first(), CareerLadder.titleFor(0, 0))
        assertEquals(CareerLadder.CAREER_TITLES.last().last(), CareerLadder.titleFor(7, 9))
        assertEquals(CareerLadder.CAREER_TITLES.first().first(), CareerLadder.titleFor(1, -3))
    }

    @Test
    fun `подсказка до повышения — точный остаток, ступень 6 без подсказки`() {
        // Ступень 1 при 0: до 1500 — 1500 очков
        assertEquals(1500, CareerLadder.pointsToNextTier(0))
        // Ступень 2 при 1500: до 3000 — 1500
        assertEquals(1500, CareerLadder.pointsToNextTier(1500))
        // Ступень 3 при 4999: до 5000 — ровно 1 очко
        assertEquals(1, CareerLadder.pointsToNextTier(4999))
        // Ступень 5 при 8499: до 8500 — 1 очко
        assertEquals(1, CareerLadder.pointsToNextTier(8499))
        // Ступень 6 — вершина (AC-CAR5)
        assertNull(CareerLadder.pointsToNextTier(8500))
        assertNull(CareerLadder.pointsToNextTier(9000))
    }

    @Test
    fun `nextTierHint — текст для 1-5 ступеней и высшая должность для 6-й`() {
        assertEquals("До повышения: 600 очков", CareerLadder.nextTierHint(900), "1500 − 900 = 600")
        assertEquals("До повышения: 1000 очков", CareerLadder.nextTierHint(7500), "8500 − 7500 = 1000")
        assertEquals(CareerLadder.TOP_TIER_HINT, CareerLadder.nextTierHint(8500))
        assertEquals(CareerLadder.TOP_TIER_HINT, CareerLadder.nextTierHint(12000))
        assertEquals("Высшая должность достигнута", CareerLadder.TOP_TIER_HINT)
    }

    @Test
    fun `ранги ступеней по SPEC — кламп границ без исключений`() {
        assertEquals("Стажёр / МНС", CareerLadder.rankNameFor(1))
        assertEquals("Ректор НИИ / Президент Академии", CareerLadder.rankNameFor(6))
        assertEquals("Стажёр / МНС", CareerLadder.rankNameFor(0))
        assertEquals("Ректор НИИ / Президент Академии", CareerLadder.rankNameFor(99))
    }
}