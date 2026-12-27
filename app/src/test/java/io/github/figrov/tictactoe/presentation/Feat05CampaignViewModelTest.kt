package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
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
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * FEAT-05 — QA: CampaignViewModel на Уровнях 3-4 (5×5).
 * AC-02 (победа 4 в ряд), AC-03 (FIFO, лимит 4), AC-04 (vanishingOldestFigureIndex),
 * AC-07 (сетка 25 ячеек) + регрессия Уровней 1-2.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat05CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    private fun vm(botEngine: BotEngine = BotEngine(kotlin.random.Random(0)), delayMs: Long = 0L) =
        CampaignViewModel(
            savedStateHandle = SavedStateHandle(),
            botEngine = botEngine,
            botDispatcher = dispatcher,
            botDelayMs = delayMs
        )

    private fun mockBot(vararg moves: Int): BotEngine {
        val bot = mockk<BotEngine>()
        every { bot.chooseMove(any(), any(), any(), any(), any(), any()) } answers {
            val board = arg<List<CellState>>(0)
            val availableMoves = board.indices.filter { board[it] == CellState.EMPTY }
            moves.filter { it in availableMoves }.firstOrNull() ?: availableMoves.firstOrNull()
        }
        return bot
    }

    @Test
    fun `level 3 starts with empty 25 cell board and no vanishing highlight`() = runTest(dispatcher) {
        val viewModel = vm()
        viewModel.onIntent(UiIntent.CampaignLevelSelect(3))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(25, state.board.size, "Уровень 3 обязан давать доску 5x5 = 25 ячеек")
        assertTrue(state.board.all { it == CellState.EMPTY }, "Доска на старте пуста")
        assertTrue(state.status is GameStatus.Playing)
        assertEquals(Player.X, (state.status as GameStatus.Playing).currentPlayer)
        assertEquals(3, state.selectedLevel?.number)
        assertEquals(5, state.selectedLevel?.boardSize)
        assertEquals(4, state.selectedLevel?.winCondition)
        assertEquals("Ур. 3 • Среднее поле 5×5", state.levelInfoText)
        assertNull(state.vanishingOldestFigureIndex, "На пустом поле пульсации нет")
    }

    @Test
    fun `level 3 player wins 4-in-a-row through MVI flow`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(5, 6, 7))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(3))
        advanceUntilIdle()

        // X: 0,1,2,3 (верхний ряд); O: 5,6,7 — без угроз
        viewModel.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(3)); advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.status is GameStatus.Win, "4 в ряд на 5x5 должно быть победой: ${state.status}")
        val win = state.status as GameStatus.Win
        assertEquals(Player.X, win.winner)
        assertEquals(listOf(0, 1, 2, 3), win.winningLine)
        assertEquals(1, state.xWins)
        assertEquals(4, state.campaignState.lives, "Победа: 3 + 1 жизнь")
        assertEquals(4, state.campaignState.currentLevel, "После победы — Уровень 4")
        assertTrue(state.campaignState.completedLevels.contains(3))
    }

    @Test
    fun `level 4 sixth player move removes oldest figure via FIFO`() = runTest(dispatcher) {
        // FEAT-13 §3: лимит L4 теперь 5 (winCondition + 1). X делает 5 ходов (1,2,10,15,20),
        // затем 6-й (21) — FIFO стирает старейшую (1). Очередь бота закрыта ЯВНОЙ очерёдностью
        // (5,13,14,22,3,4): fallback-бот всегда берёт ПЕРКУЮ пустую клетку и перехватил бы
        // только что освобождённую 1 — явные ходы 3 и 4 этот перехват исключают (урок FEAT-08).
        val viewModel = vm(botEngine = mockBot(5, 13, 14, 22, 3, 4))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(4))
        advanceUntilIdle()

        // X: 1,2,10,15,20; O: 5,13,14,22,3(+4) — никто не выигрывает (победа — 4 в ряд)
        viewModel.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(10)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(15)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(20)); advanceUntilIdle()

        val beforeSixth = viewModel.uiState.value
        // X имеет ровно 5 фигур (== лимит FEAT-13) и его ход — старейшая фигура подсвечивается
        assertEquals(5, beforeSixth.board.count { it == CellState.X })
        assertEquals(1, beforeSixth.vanishingOldestFigureIndex, "AC-04: пульсирует старейшая фигура X (индекс 1)")

        // 6-й ход X: фигура в 21, самая старая (1) исчезает ПЕРЕД установкой новой
        viewModel.onIntent(UiIntent.CellClicked(21)); advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(CellState.EMPTY, state.board[1], "FIFO: самая старая фигура X (1) удалена")
        assertEquals(CellState.X, state.board[21])
        assertEquals(5, state.board.count { it == CellState.X }, "Лимит 5 фигур каждого игрока (FEAT-13)")
        assertEquals(5, state.board.count { it == CellState.O }, "У O свой FIFO сработал на 6-м ходе (лимит 5)")
        assertEquals(listOf(2, 10, 15, 20, 21), state.xMoves, "История X сдвинута по FIFO")
        assertTrue(state.status is GameStatus.Playing)
    }

    @Test
    fun `level 4 vanishing index is null while player has only 2 figures`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(5, 13))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(4))
        advanceUntilIdle()

        // X: 0,1; O: 5,13 — по 2 фигуры (< лимита 5), пульсации быть не должно
        viewModel.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.board.count { it == CellState.X })
        assertEquals(2, state.board.count { it == CellState.O })
        assertNull(state.vanishingOldestFigureIndex, "С 2 фигурами (< лимита 5) подсвечивать нечего")
    }

    @Test
    fun `regression level 2 vanishing 3x3 keeps limit 3 and pulses oldest`() = runTest(dispatcher) {
        // O делает 4 хода (4,6,8,2) — чтобы fallback mock-бота не занял освободившуюся клетку 0
        val viewModel = vm(botEngine = mockBot(4, 6, 8, 2))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(2))
        advanceUntilIdle()

        // X: 0,1,3; O: 4,6,8(+2) — лимит VANISHING_3X3 = 3
        viewModel.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(3)); advanceUntilIdle()

        val beforeFourth = viewModel.uiState.value
        assertEquals(3, beforeFourth.board.count { it == CellState.X })
        assertEquals(0, beforeFourth.vanishingOldestFigureIndex, "Пульсация старейшей на 3x3 сохранена")

        // 4-й ход X: 5 -> удаляем 0, остаётся <= 3 фигур
        viewModel.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(CellState.EMPTY, state.board[0])
        assertEquals(CellState.X, state.board[5])
        assertEquals(3, state.board.count { it == CellState.X }, "Лимит 3x3: не больше 3 фигур")
        assertEquals(listOf(1, 3, 5), state.xMoves)
    }

    @Test
    fun `regression level 1 classic 3x3 win flow still works`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(3, 4))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        viewModel.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.status is GameStatus.Win)
        val win = state.status as GameStatus.Win
        assertEquals(Player.X, win.winner)
        assertEquals(listOf(0, 1, 2), win.winningLine)
        assertEquals(9, state.board.size, "Уровень 1 остаётся 3x3 = 9 ячеек")
        assertEquals(4, state.campaignState.lives)
        assertEquals(2, state.campaignState.currentLevel)
        assertTrue(state.campaignState.completedLevels.contains(1))
    }

    @Test
    fun `level 4 board click on occupied cell is ignored`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(5, 13))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(4))
        advanceUntilIdle()

        viewModel.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        assertEquals(CellState.X, viewModel.uiState.value.board[0])

        // Повторный клик по занятой клетке 0 игнорируется (guard в handleCellClick)
        viewModel.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(1, state.board.count { it == CellState.X }, "Дубль хода по занятой клетке не ставится")
        assertEquals(listOf(0), state.xMoves, "История ходов не дублируется")
        assertNotNull(state.status)
    }
}
