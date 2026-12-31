package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.engine.CareerLadder
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.domain.storage.InMemoryRatingStorage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-13 (SPEC §6, AC-CAR1..CAR4) — карьерная лестница НИИ в CampaignViewModel:
 * ступень 1 по умолчанию, ролл должности через инжектируемый Random при смене ступени,
 * стабильность текста при повторном открытии и переживание поворота через SavedStateHandle.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat13CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    /** Детерминированный Random с последовательностью возвращаемых индексов (T4.3). */
    private class SeqRandom(vararg values: Int) : Random() {
        private val sequence = ArrayDeque(values.toList())
        override fun nextInt(bound: Int): Int =
            if (sequence.isNotEmpty()) sequence.removeFirst() else 0
        override fun nextBits(bitCount: Int): Int = 0
    }

    private fun mockBot(vararg moves: Int): BotEngine {
        val bot = mockk<BotEngine>()
        every { bot.chooseMove(any(), any(), any(), any(), any(), any(), any(), any()) } answers {
            val board = arg<List<CellState>>(0)
            val availableMoves = board.indices.filter { board[it] == CellState.EMPTY }
            moves.filter { it in availableMoves }.firstOrNull() ?: availableMoves.firstOrNull()
        }
        return bot
    }

    // ===== AC-CAR1: score 0 → ступень 1, дефолтная должность, хинт 1500 =====

    @Test
    fun `AC-CAR1 score 0 — ступень 1, дефолтная должность и «До повышения 1500 очков»`() = runTest(dispatcher) {
        val model = CampaignViewModel(
            savedStateHandle = SavedStateHandle(),
            botEngine = mockBot(5),
            botDispatcher = dispatcher,
            botDelayMs = 0L,
            ratingStorage = InMemoryRatingStorage(),
            careerRandom = Random(0)
        )
        // Первый ShowRating без имени → диалог имени → сохранение открывает рейтинг сразу
        model.onIntent(UiIntent.SavePlayerName("Петрович"))
        advanceUntilIdle()

        val state = model.uiState.value
        assertTrue(state.showRatingScreen, "Рейтинг открыт после ввода имени")
        assertEquals(1, state.careerTier, "Score 0 → ступень 1 карьеры НИИ")
        assertEquals(
            CareerLadder.CAREER_TITLES.first().first(),
            state.careerTitleText,
            "Дефолт ступени 1 — вариант 0 (детерминированный, seed-независимый)"
        )
        assertEquals("До повышения: 1500 очков", state.careerHintText)
        assertTrue(
            state.careerTitleText in CareerLadder.CAREER_TITLES.first(),
            "Должность ∈ 4 вариантам ступени 1"
        )
    }

    // ===== AC-CAR2: score 3200 → ступень 3; повторное открытие НЕ перебрасывает =====

    @Test
    fun `AC-CAR2 score 3200 — ступень 3, повторное открытие держит тот же текст`() = runTest(dispatcher) {
        val storage = InMemoryRatingStorage(
            RatingStats(levelBestScores = mapOf(1 to 3200), playerName = "Петрович")
        )
        // SeqRandom(2): первый ролл → индекс 2 ступени 3; повторный вызов НЕ происходит (стабильность)
        val model = CampaignViewModel(
            savedStateHandle = SavedStateHandle(),
            botEngine = mockBot(5),
            botDispatcher = dispatcher,
            botDelayMs = 0L,
            ratingStorage = storage,
            careerRandom = SeqRandom(2)
        )
        model.onIntent(UiIntent.ShowRating)
        advanceUntilIdle()

        val first = model.uiState.value
        assertTrue(first.showRatingScreen)
        assertEquals(3200, first.rating.totalScore)
        assertEquals(3, first.careerTier, "3200 → ступень 3 (3000–4999)")
        assertEquals(
            CareerLadder.titleFor(3, 2),
            first.careerTitleText,
            "Должность ступени 3, вариант 2 (SeqRandom)"
        )
        assertEquals("До повышения: 1800 очков", first.careerHintText, "5000 − 3200 = 1800")

        // Повторное открытие при том же рейтинге и ступени — ТОТ ЖЕ текст (без переброса)
        model.onIntent(UiIntent.HideRating)
        model.onIntent(UiIntent.ShowRating)
        advanceUntilIdle()
        val second = model.uiState.value
        assertEquals(first.careerTitleText, second.careerTitleText, "AC-CAR2: повторный показ не перебрасывает")
    }

    // ===== AC-CAR3: score пересёк 5000 → должность перебрасывается заново =====

    @Test
    fun `AC-CAR3 пересечение порога 5000 перебрасывает должность на новую ступень`() = runTest(dispatcher) {
        // Рекорд серии 4900 (ступень 3); победы L1–L4 нарастили totalScore до 5700 → ступень 4
        val storage = InMemoryRatingStorage(
            RatingStats(playerName = "Петрович", bestCampaignScore = 4900)
        )
        val model = CampaignViewModel(
            savedStateHandle = SavedStateHandle(),
            botEngine = mockBot(5, 6, 7, 8),
            botDispatcher = dispatcher,
            botDelayMs = 0L,
            ratingStorage = storage,
            levelClock = { 0L },
            careerRandom = SeqRandom(0, 3)
        )

        // Первый показ: careerScore = max(0, 4900) = 4900 → ступень 3 → ролл (индекс 0)
        model.onIntent(UiIntent.ShowRating)
        advanceUntilIdle()
        val beforeCross = model.uiState.value
        assertEquals(3, beforeCross.careerTier)
        val titleBefore = beforeCross.careerTitleText
        assertEquals(CareerLadder.titleFor(3, 0), titleBefore)

        // Победы L1–L4: 1050 + 1250 + 1625 + 1775 = 5700 > 5000
        winLevel(model, 1, moves = listOf(0, 1, 2))
        winLevel(model, 2, moves = listOf(0, 1, 2))
        winLevel(model, 3, moves = listOf(0, 1, 2, 3))
        winLevel(model, 4, moves = listOf(0, 1, 2, 3))
        assertEquals(5700, model.uiState.value.rating.totalScore, "Сумма LevelScore L1–L4")

        // Второй показ: careerScore = max(5700, 4900) = 5700 → ступень 4 → ПОВТОРНЫЙ ролл (индекс 3)
        model.onIntent(UiIntent.ShowRating)
        advanceUntilIdle()
        val afterCross = model.uiState.value
        assertEquals(5700, afterCross.careerScore)
        assertEquals(4, afterCross.careerTier, "5700 → ступень 4 (5000–6999)")
        val titleAfter = afterCross.careerTitleText
        assertEquals(CareerLadder.titleFor(4, 3), titleAfter, "Новый ролл: вариант 3 ступени 4")
        assertNotEquals(titleBefore, titleAfter, "AC-CAR3: должность перебрасывается при смене ступени")
        assertTrue(titleAfter in CareerLadder.CAREER_TITLES[3])
        assertEquals("До повышения: 1300 очков", afterCross.careerHintText, "7000 − 5700 = 1300")
    }

    /** Победа игрока X на уровне [level] за [moves] ходов (бот ходит по mock-очереди). */
    private fun TestScope.winLevel(model: CampaignViewModel, level: Int, moves: List<Int>) {
        model.onIntent(UiIntent.CampaignLevelSelect(level))
        advanceUntilIdle()
        moves.forEach { move ->
            model.onIntent(UiIntent.CellClicked(move))
            advanceUntilIdle()
        }
        val state = model.uiState.value
        assertTrue(
            state.status is GameStatus.Win &&
                (state.status as GameStatus.Win).winner == Player.X,
            "Уровень $level должен быть выигран X: ${state.status}"
        )
    }

    // ===== AC-CAR4: поворот экрана — должность не прыгает =====

    @Test
    fun `AC-CAR4 поворот экрана — careerTitleText идентичен из SavedStateHandle`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val storage = InMemoryRatingStorage(
            RatingStats(levelBestScores = mapOf(1 to 3200), playerName = "Петрович")
        )
        val first = CampaignViewModel(
            savedStateHandle = handle,
            botEngine = mockBot(5),
            botDispatcher = dispatcher,
            botDelayMs = 0L,
            ratingStorage = storage,
            careerRandom = SeqRandom(1)
        )
        first.onIntent(UiIntent.ShowRating)
        advanceUntilIdle()
        val before = first.uiState.value
        assertEquals(3, before.careerTier)
        assertEquals(CareerLadder.titleFor(3, 1), before.careerTitleText)

        // Пересоздание ViewModel = поворот экрана: текст НЕ прыгает
        val second = CampaignViewModel(
            savedStateHandle = handle,
            botEngine = mockBot(5),
            botDispatcher = dispatcher,
            botDelayMs = 0L,
            ratingStorage = storage,
            careerRandom = SeqRandom(3) // другой Random — но повторный ролл не требуется
        )
        advanceUntilIdle()
        val after = second.uiState.value
        assertEquals(before.careerTitleText, after.careerTitleText, "AC-CAR4: текст идентичен после поворота")
        assertEquals(3, after.careerTier, "Ступень карьеры переживает поворот")
        assertTrue(after.showRatingScreen, "Открытый рейтинг переживает поворот")
        assertEquals(3200, after.rating.totalScore, "Рейтинг переживает поворот")
    }
}