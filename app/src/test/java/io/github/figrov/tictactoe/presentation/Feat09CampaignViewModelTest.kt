package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.domain.storage.InMemorySoundPreferences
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-09 — тесты ViewModel: тумблер звука (SPEC §7.3, переживает поворот и «перезапуск»),
 * best-per-level без накрутки, losses-штраф −150, restoreState новых полей рейтинга.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat09CampaignViewModelTest {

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
        clock: () -> Long = { 0L },
        soundPrefs: InMemorySoundPreferences = InMemorySoundPreferences()
    ) = CampaignViewModel(
        savedStateHandle = savedStateHandle,
        botEngine = botEngine,
        botDispatcher = dispatcher,
        botDelayMs = delayMs,
        ratingStorage = storage,
        quoteRandom = quoteRandom,
        levelClock = clock,
        soundPreferences = soundPrefs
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
    fun `ToggleSound переключает состояние и пишет в SoundPreferences`() = runTest(dispatcher) {
        val prefs = InMemorySoundPreferences(initialEnabled = true)
        val model = vm(soundPrefs = prefs)
        assertTrue(model.uiState.value.soundEnabled)

        model.onIntent(UiIntent.ToggleSound)
        assertFalse(model.uiState.value.soundEnabled, "Первый тап — звук выключен")
        assertFalse(prefs.isEnabled(), "Состояние записано в SharedPreferences-порт")

        model.onIntent(UiIntent.ToggleSound)
        assertTrue(model.uiState.value.soundEnabled)
        assertTrue(prefs.isEnabled())
    }

    @Test
    fun `состояние звука переживает поворот экрана через SavedStateHandle`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val prefs = InMemorySoundPreferences()
        val model = vm(savedStateHandle = handle, soundPrefs = prefs)
        model.onIntent(UiIntent.ToggleSound)
        assertFalse(model.uiState.value.soundEnabled)

        val restored = vm(savedStateHandle = handle, soundPrefs = prefs)
        assertFalse(restored.uiState.value.soundEnabled, "Звук выключен пережил поворот")
    }

    @Test
    fun `состояние звука переживает перезапуск через SoundPreferences`() = runTest(dispatcher) {
        val prefs = InMemorySoundPreferences(initialEnabled = false)
        // «Перезапуск»: свежий SavedStateHandle, но те же SharedPreferences
        val model = vm(savedStateHandle = SavedStateHandle(), soundPrefs = prefs)
        assertFalse(model.uiState.value.soundEnabled, "Выключенный звук пережил перезапуск")
    }

    @Test
    fun `поражение увеличивает losses и не фиксирует LevelScore`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(0, 1, 2), clock = { 0L })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(3)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(6)); advanceUntilIdle()

        val state = model.uiState.value
        assertTrue(state.status is GameStatus.Win)
        assertEquals(Player.O, (state.status as GameStatus.Win).winner)
        assertEquals(1, state.rating.losses)
        assertTrue(state.rating.levelBestScores.isEmpty())
        // FEAT-10-FIX: totalScore >= 0 — штраф −150 при пустых уровнях коэрсится в честный 0
        assertEquals(0, state.rating.totalScore, "Штраф −150 есть в losses, но totalScore коэрсится до 0")
    }

    @Test
    fun `два поражения подряд стоят 300 очков сквозного рейтинга`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(0, 1, 2, 3, 4, 5), clock = { 0L })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        // Поражение 1: бот собирает [0,1,2]
        model.onIntent(UiIntent.CellClicked(3)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(6)); advanceUntilIdle()
        assertEquals(1, model.uiState.value.rating.losses)

        // Поражение 2 (Rematch): бот собирает [0,1,2] снова
        model.onIntent(UiIntent.Rematch)
        advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(3)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(6)); advanceUntilIdle()

        assertEquals(2, model.uiState.value.rating.losses)
        // FEAT-10-FIX: −300 штрафа коэрсится в честный 0 (losses = 2 остаётся для расчёта)
        assertEquals(0, model.uiState.value.rating.totalScore)
    }

    @Test
    fun `лучший результат уровня сохраняется при перепрохождении`() = runTest(dispatcher) {
        var now = 0L
        val model = vm(botEngine = mockBot(3, 4), clock = { now })
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        // Быстрая победа: время 0 (= ParTime) → 250 + 150 + 450 + 200 = 1050
        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle()
        assertEquals(1050, model.uiState.value.rating.totalScore)

        // Медленный рематч: 400с чистого времени → скорость (45/400)*500=56,
        // 4 жизни (после первой победы), REMATCH-баланс +100: 250+56+600+100 = 1006 < 1050
        model.onIntent(UiIntent.CampaignBackToMap)
        model.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()
        now = 1_000_000L
        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        now = 1_200_000L
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        now = 1_400_000L
        model.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle()

        // FEAT-09: накрутки нет — best остался 1050 (худший повтор 837 не перезатёр best)
        assertEquals(1050, model.uiState.value.rating.levelBestScores[1])
        assertEquals(1050, model.uiState.value.rating.totalScore)
    }
}