package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelInfo
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-07 (Гомоку) + FEAT-06-FIX — тесты ViewModel:
 * старт уровня 7 (11×11), расширение 11→15 с центрированием и сдвигом истории,
 * реставрация расширенной доски после «поворота», панорама в SavedStateHandle,
 * вспышка исчезновения с автосбросом 300 мс, сложность UNBEATABLE у L6/L7 (AC-G5).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat07CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        botEngine: BotEngine = BotEngine(Random(0)),
        delayMs: Long = 0L
    ) = CampaignViewModel(
        savedStateHandle = savedStateHandle,
        botEngine = botEngine,
        botDispatcher = dispatcher,
        botDelayMs = delayMs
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
    fun `AC-G1 уровень 7 Гомоку стартует с доски 11x11 и ботом UNBEATABLE`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(60))
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()

        val state = model.uiState.value
        assertEquals(121, state.board.size, "Уровень 7 — доска 11×11 = 121 клетка")
        assertEquals(11, state.boardSide)
        assertEquals(LevelType.GOMOKU, state.selectedLevel?.type)
        assertEquals(5, state.selectedLevel?.winCondition)
        assertEquals(Difficulty.UNBEATABLE, state.difficulty, "AC-G5: L7 = UNBEATABLE")
        assertEquals("Ур. 7 • Бесконечное поле (Гомоку)", state.levelInfoText)
        assertTrue(state.status is GameStatus.Playing)
    }

    @Test
    fun `AC-G5 уровень 6 VANISHING тоже UNBEATABLE`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(40))
        model.onIntent(UiIntent.CampaignLevelSelect(6))
        advanceUntilIdle()
        assertEquals(Difficulty.UNBEATABLE, model.uiState.value.difficulty)
        assertEquals(81, model.uiState.value.board.size, "Регрессия: L6 остаётся 9×9")
    }

    @Test
    fun `AC-G2 ход у края расширяет доску до 15x15 со сдвигом истории`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(112))
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()

        // X играет клетку 0 (угол — в ≤2 клетках от границы видимой области)
        model.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()

        val state = model.uiState.value
        assertEquals(225, state.board.size, "AC-G2: доска расширена до 15×15")
        assertEquals(15, state.boardSide)
        // Угол 0 центрирован: offset 2 → (2,2) → 2*15+2 = 32
        assertEquals(CellState.X, state.board[32], "Фигура центрирована: клетка 0 → 32")
        assertEquals(listOf(32), state.xMoves, "История X сдвинута на +32")
        // Ответ бота (mock: 112) уже на 15×15 — дальнейшего расширения нет
        assertEquals(listOf(112), state.oMoves)
        assertEquals(CellState.O, state.board[112])

        // Ход в центре — доска НЕ сжимается обратно
        model.onIntent(UiIntent.CellClicked(155))
        advanceUntilIdle()
        assertEquals(225, model.uiState.value.board.size, "Доска никогда не сжимается обратно")
        assertEquals(CellState.X, model.uiState.value.board[155])
    }

    @Test
    fun `AC-G2 центральный ход на старте не расширяет доску`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(61, 73))
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()

        model.onIntent(UiIntent.CellClicked(60)) // центр (5,5)
        advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(72)) // (6,6) — далеко от краёв
        advanceUntilIdle()

        assertEquals(121, model.uiState.value.board.size, "Центральные ходы — доска остаётся 11×11")
    }

    @Test
    fun `AC-G2 расширенная доска 15x15 переживает поворот экрана`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val first = vm(handle, botEngine = mockBot(112))
        first.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()
        first.onIntent(UiIntent.CellClicked(0)) // расширение
        advanceUntilIdle()

        assertEquals(225, handle.get<Array<String>>("game.board")?.size, "В handle сохранено 225 клеток")

        // Пересоздание ViewModel = поворот экрана / рестарт Activity
        val second = vm(handle)
        advanceUntilIdle()
        val after = second.uiState.value

        assertEquals(225, after.board.size, "AC-G2: 15×15 переживает поворот")
        assertEquals(CellState.X, after.board[32])
        assertEquals(listOf(32), after.xMoves)
        assertEquals(7, after.selectedLevel?.number)
        assertEquals(15, after.boardSide)
    }

    @Test
    fun `AC-G3 offset панорамы живёт в состоянии и SavedStateHandle`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val model = vm(handle, botEngine = mockBot(60))
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()

        model.onIntent(UiIntent.BoardPan(-40, -120))
        val state = model.uiState.value
        assertEquals(-40, state.boardPanX)
        assertEquals(-120, state.boardPanY)
        assertEquals(-40, handle.get<Int>("game.boardPanX"))
        assertEquals(-120, handle.get<Int>("game.boardPanY"))

        // Повторный выбор уровня сбрасывает панораму
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()
        assertEquals(0, model.uiState.value.boardPanX)
        assertEquals(0, model.uiState.value.boardPanY)
    }

    @Test
    fun `AC-F5 вспышка исчезновения ставится при FIFO и автосбрасывается через 300 мс`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(1, 3, 5, 7))
        model.onIntent(UiIntent.CampaignLevelSelect(4)) // VANISHING_5X5, лимит 5 и победа 4 в ряд (FEAT-13)
        advanceUntilIdle()

        // X: 0, 2, 4, 8, 10 — пять фигур (== лимит FEAT-13), по диагонали через клетку победы не собирают
        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(4)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(8)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(10)); advanceUntilIdle()

        // 6-й ход X в клетку 12 → FIFO стирает старейшую (0) → вспышка на клетке 0
        model.onIntent(UiIntent.CellClicked(12))
        assertEquals(0, model.uiState.value.vanishFlashCellIndex, "AC-F5: вспышка на исчезнувшей клетке")

        advanceUntilIdle() // проигрываем корутину 300 мс
        assertNull(model.uiState.value.vanishFlashCellIndex, "AC-F5: вспышка автосброшена через 300 мс")
    }

    @Test
    fun `AC-F4 индекс старейшей фигуры стабилен и устойчив к рассинхрону истории`() {
        // 9×9 VANISHING (уровень 6): у X 6 фигур (=лимит FEAT-13: winCondition + 1), ход X — пульсация ВСЕГДА
        val board = MutableList(81) { CellState.EMPTY }.also {
            it[40] = CellState.X; it[41] = CellState.X; it[42] = CellState.X
            it[45] = CellState.X; it[46] = CellState.X; it[49] = CellState.X
        }
        val level6 = LevelInfo.all().first { it.number == 6 }
        val state = CampaignUiState(
            board = board,
            status = GameStatus.Playing(Player.X),
            selectedLevel = level6,
            xMoves = listOf(40, 41, 42, 45, 46, 49),
            oMoves = listOf(30, 31, 43, 55, 56)
        )
        assertEquals(40, state.vanishingOldestFigureIndex)

        // Рассинхрон истории: старейший индекс уже не на доске —
        // возвращаем первую фигуру, реально стоящую на доске
        val stale = state.copy(xMoves = listOf(99, 41, 42, 45, 46, 49))
        assertEquals(41, stale.vanishingOldestFigureIndex)

        // Фигур меньше лимита — подсвечивать нечего
        val board4 = board.toMutableList().also { it[40] = CellState.EMPTY }
        assertNull(state.copy(board = board4).vanishingOldestFigureIndex)
    }
}