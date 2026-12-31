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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-06 — QA: CampaignViewModel на Уровнях 5–6 (9×9, 81 клетка).
 * AC-01 (победа 5 в ряд через MVI), AC-02 (FIFO лимит 5), AC-03 (пульсация старейшей),
 * AC-05 (восстановление 9×9 из SavedStateHandle без рассинхрона).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat06CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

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
    fun `AC-05 level 6 state survives recreation from SavedStateHandle without desync`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val first = vm(handle, botEngine = mockBot(3, 8, 13))
        first.onIntent(UiIntent.CampaignLevelSelect(6))
        advanceUntilIdle()

        // 3 раунда: X в 40/41/42, бот O в 3/8/13
        first.onIntent(UiIntent.CellClicked(40)); advanceUntilIdle()
        first.onIntent(UiIntent.CellClicked(41)); advanceUntilIdle()
        first.onIntent(UiIntent.CellClicked(42)); advanceUntilIdle()

        val before = first.uiState.value
        assertEquals(81, before.board.size, "Уровень 6 обязан давать доску 9x9 = 81 клетка")
        assertEquals(CellState.X, before.board[40])
        assertEquals(CellState.X, before.board[41])
        assertEquals(CellState.X, before.board[42])
        assertEquals(CellState.O, before.board[3])
        assertEquals(CellState.O, before.board[8])
        assertEquals(CellState.O, before.board[13])
        assertEquals(listOf(40, 41, 42), before.xMoves)
        assertEquals(listOf(3, 8, 13), before.oMoves)
        assertEquals(6, before.selectedLevel?.number)
        assertFalse(before.isBoardLocked, "Ход X — блокировки после ответа бота нет")
        assertTrue(before.status is GameStatus.Playing && (before.status as GameStatus.Playing).currentPlayer == Player.X)

        // Доказательство в самом SavedStateHandle: 81 клетка + уровень 6
        assertEquals(81, handle.get<Array<String>>("game.board")?.size, "В handle сохранено 81 значение доски")
        assertEquals(6, handle.get<Int>("game.selectedLevel"), "В handle сохранён выбранный уровень 6")

        // Пересоздание ViewModel = поворот экрана / рестарт Activity
        val second = vm(handle, botEngine = BotEngine(Random(0)))
        advanceUntilIdle()
        val after = second.uiState.value

        assertEquals(81, after.board.size, "AC-05: после восстановления доска остаётся 9x9 = 81 клетка")
        assertEquals(before.board, after.board, "AC-05: позиции фигур восстановлены без рассинхрона")
        assertEquals(before.xMoves, after.xMoves, "История X восстановлена")
        assertEquals(before.oMoves, after.oMoves, "История O восстановлена")
        assertEquals(6, after.selectedLevel?.number)
        assertEquals(9, after.selectedLevel?.boardSize)
        assertEquals(5, after.selectedLevel?.winCondition)
        assertEquals(6, after.selectedLevel?.maxFigures, "FEAT-13: L6 maxFigures = winCondition + 1")
        assertTrue(after.status is GameStatus.Playing, "Статус игры восстановлен: ${after.status}")
        assertEquals(Player.X, (after.status as GameStatus.Playing).currentPlayer, "Очередь хода сохранена")
        assertEquals("Ур. 6 • Исчезающие фигуры 9×9", after.levelInfoText)
    }

    @Test
    fun `AC-05 level 5 classic 9x9 board is 81 cells at start`() = runTest(dispatcher) {
        val model = vm(botEngine = mockBot(30))
        model.onIntent(UiIntent.CampaignLevelSelect(5))
        advanceUntilIdle()

        val state = model.uiState.value
        assertEquals(81, state.board.size, "Уровень 5 обязан давать доску 9x9 = 81 клетка")
        assertTrue(state.board.all { it == CellState.EMPTY }, "Доска на старте пуста")
        assertTrue(state.status is GameStatus.Playing)
        assertEquals(Player.X, (state.status as GameStatus.Playing).currentPlayer)
        assertEquals(5, state.selectedLevel?.number)
        assertEquals(9, state.selectedLevel?.boardSize)
        assertEquals(5, state.selectedLevel?.winCondition)
        assertEquals("Ур. 5 • Большое поле 9×9", state.levelInfoText)
    }

    @Test
    fun `AC-01 level 5 player wins 5-in-a-row through MVI flow`() = runTest(dispatcher) {
        // O: 40,50,60,70 — диагональная угроза, но не победа (нужно 5)
        val model = vm(botEngine = mockBot(40, 50, 60, 70))
        model.onIntent(UiIntent.CampaignLevelSelect(5))
        advanceUntilIdle()

        // X: 0,1,2,3,4 — верхний ряд 9x9
        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(3)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(4)); advanceUntilIdle()

        val state = model.uiState.value
        assertTrue(state.status is GameStatus.Win, "5 в ряд на 9x9 должно быть победой: ${state.status}")
        val win = state.status as GameStatus.Win
        assertEquals(Player.X, win.winner)
        assertEquals(listOf(0, 1, 2, 3, 4), win.winningLine)
        assertEquals(1, state.xWins)
        assertTrue(state.campaignState.completedLevels.contains(5), "Уровень 5 засчитан пройденным")
        assertEquals(6, state.campaignState.currentLevel, "После победы — Уровень 6")
    }

    @Test
    fun `AC-02 AC-03 level 6 pulses oldest at six figures and FIFO removes it on seventh move`() = runTest(dispatcher) {
        // FEAT-13 §3: лимит L6 теперь 6 (winCondition + 1). FIFO срабатывает на 7-м ходе.
        // О бота: 36,45,54,40,42,61 — явная очередь (fallback-бот перехватил бы освобождённую 0)
        val model = vm(botEngine = mockBot(36, 45, 54, 40, 42, 61))
        model.onIntent(UiIntent.CampaignLevelSelect(6))
        advanceUntilIdle()

        // X: 0,1,2,10,11,20 — ровно лимит 6 фигур
        model.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(10)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(11)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(20)); advanceUntilIdle()

        val beforeSeventh = model.uiState.value
        assertEquals(6, beforeSeventh.board.count { it == CellState.X }, "У X ровно 6 фигур (лимит FEAT-13)")
        assertEquals(6, beforeSeventh.board.count { it == CellState.O }, "У O ровно 6 фигур (лимит FEAT-13)")
        assertTrue(beforeSeventh.status is GameStatus.Playing && (beforeSeventh.status as GameStatus.Playing).currentPlayer == Player.X)
        assertEquals(0, beforeSeventh.vanishingOldestFigureIndex, "AC-03: старейшая фигура (0) пульсирует перед 7-м ходом")

        // 7-й ход X: новая фигура в 60, самая старая (0) исчезает ПЕРЕД ней
        model.onIntent(UiIntent.CellClicked(60)); advanceUntilIdle()

        val state = model.uiState.value
        // FIFO доказан: клетка 0 больше не X, история без 0, у X ровно 6 фигур {1,2,10,11,20,60}
        assertEquals(CellState.X, state.board[60], "Новая фигура X стоит в 60")
        assertFalse(state.board[0] == CellState.X, "AC-02: старейшая фигура X стёрта FIFO — клетка 0 не X")
        assertEquals(CellState.O, state.board[0], "Освобождённую FIFO клетку 0 бот занял своим ходом")
        assertEquals(6, state.board.count { it == CellState.X }, "Лимит X: не больше 6 фигур")
        assertEquals(listOf(1, 2, 10, 11, 20, 60), state.xMoves, "История X сдвинута по FIFO")

        // Бот O тоже на лимите: его 7-й ход (0) прошёл через свой FIFO — старейшая (36) стёрта
        assertEquals(6, state.board.count { it == CellState.O }, "Лимит O: не больше 6 фигур")
        assertEquals(listOf(45, 54, 40, 42, 61, 0), state.oMoves, "История O сдвинута по FIFO (36 стёрта, бот занял 0)")
        assertEquals(CellState.EMPTY, state.board[36], "Старейшая фигура O (36) стёрта FIFO")
        assertTrue(state.status is GameStatus.Playing, "После 7-го хода партия продолжается: ${state.status}")
    }
}
