package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.engine.QuoteDatabase
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.domain.storage.RatingStorage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-08 — тесты ViewModel: формула рейтинга (AC-01), проценты и фразы (AC-02/AC-03),
 * пауза секундомера на модалках, персистентность (handle + storage), рематч-штраф,
 * кламп зума Гомоку (AC-05), финальный экран L7 и «новая кампания» с сохранением рейтинга.
 *
 * Все внешние зависимости (хранилище, Random фраз, часы) — через конструктор:
 * никаких System.currentTimeMillis и статических синглтонов в этих тестах.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat08CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeRatingStorage : RatingStorage {
        var saved: RatingStats? = null
        private var current = RatingStats()
        override fun load(): RatingStats = current
        override fun save(stats: RatingStats) {
            current = stats
            saved = stats
        }
    }

    private fun vm(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        botEngine: BotEngine = BotEngine(Random(0)),
        delayMs: Long = 0L,
        storage: RatingStorage = FakeRatingStorage(),
        quoteRandom: Random = Random(42),
        clock: () -> Long = { 0L }
    ) = CampaignViewModel(
        savedStateHandle = savedStateHandle,
        botEngine = botEngine,
        botDispatcher = dispatcher,
        botDelayMs = delayMs,
        ratingStorage = storage,
        quoteRandom = quoteRandom,
        levelClock = clock
    )

    private fun mockBot(vararg moves: Int): BotEngine {
        val bot = mockk<BotEngine>()
        every { bot.chooseMove(any(), any(), any(), any(), any(), any(), any(), any()) } answers {
            val board = arg<List<CellState>>(0)
            val availableMoves = board.indices.filter { board[it] == CellState.EMPTY }
            moves.filter { it in availableMoves }.firstOrNull() ?: availableMoves.firstOrNull()
        }
        return bot
    }

    @Test
    fun `AC-01 уровень завершён — счёт по формуле, время записано, storage сохранён`() = runTest(dispatcher) {
        var now = 0L
        val storage = FakeRatingStorage()
        val model = vm(botEngine = mockBot(3, 4), storage = storage, clock = { now })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        now = 0L
        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // секундомер стартовал с первого хода
        now = 50_000L
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        now = 100_000L
        model.onIntent(UiIntent.CellClicked(2)) // победа [0,1,2] через 100 секунд
        advanceUntilIdle()

        val state = model.uiState.value
        assertTrue(state.status is GameStatus.Win)
        assertEquals(100, state.levelElapsedSec, "Секундомер: 100 секунд чистого времени")
        assertEquals(100, state.rating.levelTimesSec[1], "Время уровня записано в рейтинг")
        // FEAT-09 формула: L1 EASY = 250*1.0 + min(150, (45/100)*500=225→150) + 3*150=450 + 200 = 1050
        assertEquals(1050, state.rating.levelBestScores[1])
        assertEquals(1050, state.rating.totalScore)
        assertEquals(1, state.xWins)
        val saved = storage.saved
        assertNotNull(saved, "AC-01: данные сохранены в хранилище")
        assertEquals(1050, saved!!.totalScore)
        assertEquals(1050, saved.levelBestScores[1])
        assertEquals(100, saved.levelTimesSec[1])
    }

    @Test
    fun `при поражении выбрана едкая фраза Tier 1-2 и сохранён рейтинг`() = runTest(dispatcher) {
        val storage = FakeRatingStorage()
        val model = vm(botEngine = mockBot(0, 1, 2), storage = storage, clock = { 0L })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        // Бот собирает [0,1,2]: X ходит 3,5,6 — сам линию не закрывает
        model.onIntent(UiIntent.CellClicked(3)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(6)); advanceUntilIdle()

        val state = model.uiState.value
        assertTrue(state.status is GameStatus.Win)
        assertEquals(Player.O, (state.status as GameStatus.Win).winner)
        val quote = state.lossQuote
        assertNotNull(quote, " LossDialog получает фразу")
        val idx = QuoteDatabase.quotes.indexOf(quote)
        assertTrue(idx in 0..39, "SPEC §4.2: Tier 1–2 при поражении, индекс $idx")
        assertTrue(state.rating.lastShownIndices.contains(idx), "Индекс фразы попал в окно анти-повтора")
        assertNotNull(storage.saved)
        // FEAT-09: поражение не даёт очков уровня — только losses++ → штраф −150.
        // FEAT-10-FIX: totalScore коэрсится до 0 — отрицательный сквозной счёт в UI не показывается.
        assertEquals(1, state.rating.losses)
        assertTrue(state.rating.levelBestScores.isEmpty(), "LOSS не фиксирует LevelScore")
        assertEquals(0, state.rating.totalScore, "totalScore >= 0: −150 коэрсится в честный 0")
    }

    @Test
    fun `победа на уровне 7 включает финальный экран и фразу Tier 6`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(37, 49, 81, 70), clock = { 0L })
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()

        // X собирает ряд 5, колонки 3..7 (индексы 58..62) — все вдали от края, расширение не нужно
        listOf(58, 59, 60, 61, 62).forEach {
            model.onIntent(UiIntent.CellClicked(it)); advanceUntilIdle()
        }

        val state = model.uiState.value
        assertTrue(state.status is GameStatus.Win)
        assertEquals(Player.X, (state.status as GameStatus.Win).winner)
        assertTrue(state.isFinalVictory, "L7 (7/7) — финальный торжественный экран")
        val quote = state.finalQuote
        assertNotNull(quote)
        val idx = QuoteDatabase.quotes.indexOf(quote)
        assertTrue(idx >= 100, "SPEC §4.2: Tier 6 на финале, индекс $idx")
        assertEquals(7, state.campaignState.maxCompleted)
        // FEAT-09: L7 UNBEATABLE = 1400*1.5=2100 + 150 (кэп скорости, время 0 = ParTime) + 450 + 200 = 2900
        assertEquals(2900, state.rating.totalScore)
    }

    @Test
    fun `AC-05 зум Гомоку клампится в диапазон 75-150 процентов`() = runTest(dispatcher) {
        val model = vm()
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()
        assertEquals(100, model.uiState.value.boardZoomPercent)

        model.onIntent(UiIntent.BoardZoom(-50))
        assertEquals(75, model.uiState.value.boardZoomPercent)
        model.onIntent(UiIntent.BoardZoom(-25))
        assertEquals(75, model.uiState.value.boardZoomPercent, "Кламп снизу: 75%")

        model.onIntent(UiIntent.BoardZoom(100))
        assertEquals(150, model.uiState.value.boardZoomPercent)
        model.onIntent(UiIntent.BoardZoom(25))
        assertEquals(150, model.uiState.value.boardZoomPercent, "Кламп сверху: 150%")
    }

    @Test
    fun `секундомер паузится на модалке результата и не копит время`() = runTest(dispatcher) {
        var now = 0L
        val model = vm(botEngine = mockBot(3, 4), clock = { now })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        now = 30_000L
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        now = 60_000L
        model.onIntent(UiIntent.CellClicked(2)) // победа на 60-й секунде
        advanceUntilIdle()

        assertEquals(60, model.uiState.value.levelElapsedSec)
        assertEquals(60, model.uiState.value.rating.levelTimesSec[1])

        // «Время пошло» после победы — модалка открыта, секундомер на паузе
        now = 500_000L
        model.onIntent(UiIntent.TimerTick)
        assertEquals(60, model.uiState.value.levelElapsedSec, "TimerTick на паузе не раздувает время")

        // Уход на карту сбрасывает секундомер незачётной попытки
        model.onIntent(UiIntent.CampaignBackToMap)
        assertEquals(0, model.uiState.value.levelElapsedSec)
    }

    @Test
    fun `рейтинг и время уровня переживают поворот через SavedStateHandle`() = runTest(dispatcher) {
        var now = 0L
        val handle = SavedStateHandle()
        val storage = FakeRatingStorage()
        val model = vm(savedStateHandle = handle, botEngine = mockBot(3, 4), storage = storage, clock = { now })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        now = 0L
        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        now = 40_000L
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        now = 90_000L
        model.onIntent(UiIntent.CellClicked(2)) // 250 + 150 + 450 + 200 = 1050
        advanceUntilIdle()
        assertEquals(1050, model.uiState.value.rating.totalScore)

        // «Поворот»: новый VM на том же handle и том же хранилище
        val restored = vm(savedStateHandle = handle, storage = storage, clock = { now })
        val state = restored.uiState.value
        assertEquals(1050, state.rating.totalScore, "Рейтинг пережил поворот")
        assertEquals(1050, state.rating.levelBestScores[1], "best-per-level пережил поворот")
        assertEquals(90, state.rating.levelTimesSec[1], "Время уровня пережило поворот")
        assertEquals(90, state.levelElapsedSec)
        assertEquals(1, state.xWins)
        assertTrue(state.campaignState.completedLevels.contains(1))
        assertEquals(100, state.boardZoomPercent, "Зум по умолчанию восстановлен")
    }

    @Test
    fun `повторный запуск уровня применяет штраф REMATCH минус 100`() = runTest(dispatcher) {
        val storage = FakeRatingStorage()
        val model = vm(botEngine = mockBot(3, 4), storage = storage, clock = { 0L })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(2)) // первая победа: 250 + 150 + 450 + 200 = 1050
        advanceUntilIdle()
        assertEquals(1050, model.uiState.value.rating.totalScore)

        // Повторный запуск того же уровня с карты — это рематч
        model.onIntent(UiIntent.CampaignBackToMap)
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()
        assertTrue(model.uiState.value.isRematchAttempt, "Уровень с записанным результатом = рематч")

        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(2)) // вторая: 250+150+600 (4 жизни)+100 = 1100
        advanceUntilIdle()
        // FEAT-09: best-per-level — перепрохождение НЕ накручивает: max(1050, 1100) = 1100
        assertEquals(1100, model.uiState.value.rating.totalScore)
        assertEquals(1100, model.uiState.value.rating.levelBestScores[1])
    }

    @Test
    fun `модалка рейтинга выбирает фразу тира с анти-повтором и persistит окно`() = runTest(dispatcher) {
        val storage = FakeRatingStorage()
        val model = vm(storage = storage, quoteRandom = Random(42), clock = { 0L })
        // FEAT-10 (SPEC §3.1): при пустом имени ShowRating открывает диалог имени —
        // задаём имя через сам диалог (оно же сразу открывает рейтинг)
        model.onIntent(UiIntent.SavePlayerName("Тест"))
        val state1 = model.uiState.value
        assertTrue(state1.showRatingScreen)
        assertEquals("Тест", state1.rating.playerName)
        val quote1 = state1.ratingQuote
        assertNotNull(quote1)
        val idx1 = QuoteDatabase.quotes.indexOf(quote1)
        // 0 очков → «честный 0» (FEAT-10), но тир фраз по-прежнему Tier 1 (SPEC §3)
        assertTrue(idx1 in 0..19, "Tier 1: индекс $idx1")
        assertEquals(1, state1.rating.lastShownIndices.size)

        model.onIntent(UiIntent.HideRating)
        assertFalse(model.uiState.value.showRatingScreen)

        model.onIntent(UiIntent.ShowRating)
        val state2 = model.uiState.value
        assertNotEquals(quote1, state2.ratingQuote, "AC-03: следующая фраза не повторяет предыдущую")
        assertEquals(2, state2.rating.lastShownIndices.size)
        assertEquals(2, storage.saved!!.lastShownIndices.size, "Окно анти-повтора персистит в хранилище")
    }

    @Test
    fun `новая кампания сбрасывает текущую серию, но сохраняет рекорд, историю и имя`() = runTest(dispatcher) {
        // FEAT-10 (SPEC §3.3): NewCampaign обнуляет очки текущей серии,
        // но playerName, bestCampaignScore и campaignHistory живут вечно
        val storage = io.github.figrov.tictactoe.domain.storage.InMemoryRatingStorage(
            io.github.figrov.tictactoe.domain.model.RatingStats(
                playerName = "Тест",
                bestCampaignScore = 5000,
                campaignHistory = listOf(5000)
            )
        )
        val model = vm(botEngine = mockBot(3, 4), storage = storage, clock = { 0L })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(2))
        advanceUntilIdle()
        assertEquals(1050, model.uiState.value.rating.totalScore, "Текущая серия набрала 1050")

        model.onIntent(UiIntent.NewCampaign)
        val state = model.uiState.value
        assertEquals(1, state.campaignState.currentLevel)
        assertEquals(3, state.campaignState.lives)
        assertTrue(state.campaignState.completedLevels.isEmpty())
        // FEAT-10: текущие очки серии сброшены, вечные поля — на месте
        assertEquals(0, state.rating.totalScore, "SPEC §3.3: очки текущей серии обнулены")
        assertEquals("Тест", state.rating.playerName, "Имя игрока переживает новую кампанию")
        assertEquals(5000, state.rating.bestCampaignScore, "Лучший рекорд не сбрасывается")
        assertEquals(listOf(5000), state.rating.campaignHistory, "История серий сохраняется")
        assertEquals(GameScreen.CampaignMap, state.currentScreen)
        assertFalse(state.showRatingScreen)
    }
}