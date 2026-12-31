package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.storage.GiftPersistedState
import io.github.figrov.tictactoe.domain.storage.GiftPrefs
import io.github.figrov.tictactoe.domain.storage.InMemoryGiftPrefs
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

    private fun vm(
        botEngine: BotEngine = BotEngine(kotlin.random.Random(0)),
        delayMs: Long = 0L,
        prefs: GiftPrefs = InMemoryGiftPrefs()
    ) =
        CampaignViewModel(
            savedStateHandle = SavedStateHandle(),
            botEngine = botEngine,
            botDispatcher = dispatcher,
            botDelayMs = delayMs,
            giftPrefs = prefs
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

    /**
     * FEAT-15: последовательно съедающий BotEngine — играет скриптовые ходы СТРОГО по порядку
     * (пропуская занятые клетки). Нужен для длинных циклических VANISHING-партий.
     */
    private fun scriptedBot(vararg moves: Int): BotEngine {
        val bot = mockk<BotEngine>()
        val queue = ArrayDeque(moves.toList())
        every { bot.chooseMove(any(), any(), any(), any(), any(), any(), any(), any()) } answers {
            val board = arg<List<CellState>>(0)
            val availableMoves = board.indices.filter { board[it] == CellState.EMPTY }
            while (queue.isNotEmpty() && queue.first() !in availableMoves) queue.removeFirst()
            if (queue.isNotEmpty()) queue.removeFirst() else availableMoves.firstOrNull()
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

    // ===== FEAT-15 (AC-15-01/AC-15-02/AC-15-03): циклическое прохождение VANISHING_5X5 =====
    //
    // Последовательности верифицированы детерминированным генератором (FIFO cap=5, win=4):
    // ни одной линии из 4 у обеих сторон за 16 раундов, 11 вытеснений X, повторное занятие
    // клеток (11 уникальных клеток на 16 ходов X) — «вечных» фигур нет, INV-15-1 держится каждый раунд.

    @Test
    fun `FEAT-15 cyclic VANISHING 5x5 keeps FIFO queues mirrored with the board for 16 rounds`() = runTest(dispatcher) {
        val xScript = intArrayOf(0, 2, 4, 6, 8, 10, 1, 3, 5, 7, 9, 0, 2, 4, 6, 8)
        val oScript = intArrayOf(1, 3, 5, 7, 9, 0, 2, 4, 6, 8, 10, 1, 3, 5, 7, 9)
        val viewModel = vm(
            botEngine = scriptedBot(*oScript),
            prefs = InMemoryGiftPrefs(GiftPersistedState(undoCharges = 1))
        )
        viewModel.onIntent(UiIntent.CampaignLevelSelect(4)) // L4 — VANISHING_5X5, лимит 5
        advanceUntilIdle()

        var evictions = 0
        for (round in xScript.indices) {
            val before = viewModel.uiState.value
            viewModel.onIntent(UiIntent.CellClicked(xScript[round])); advanceUntilIdle()
            val s = viewModel.uiState.value
            // AC-15-02: партия живая — ни одной линии из 4 за 16 раундов, «бесконечной игры» нет
            assertTrue(s.status is GameStatus.Playing, "Раунд ${round + 1}: партия должна продолжаться")
            // INV-15-1 (AC-15-01): очереди 1-в-1 зеркалят фигуры на доске
            val boardX = s.board.indices.filter { s.board[it] == CellState.X }.toSet()
            val boardO = s.board.indices.filter { s.board[it] == CellState.O }.toSet()
            assertEquals(boardX, s.xMoves.toSet(), "Раунд ${round + 1}: очередь X ⇔ фигуры X на доске")
            assertEquals(boardO, s.oMoves.toSet(), "Раунд ${round + 1}: очередь O ⇔ фигуры O на доске")
            assertTrue(s.xMoves.size <= 5 && s.oMoves.size <= 5, "Раунд ${round + 1}: лимит 5 не превышен")
            if (before.board.count { it == CellState.X } == 5) evictions++
        }
        assertTrue(evictions >= 10, "Циклическая партия гоняет вытеснения: получено $evictions")
        // Финал: очереди = последние 5 ходов каждой стороны ПОРЯДОК ХОДОВ
        val final = viewModel.uiState.value
        assertEquals(listOf(0, 2, 4, 6, 8), final.xMoves, "Порядок очереди X = порядок ходов")
        assertEquals(listOf(1, 3, 5, 7, 9), final.oMoves, "Порядок очереди O = порядок ходов")
        assertEquals(5, final.board.count { it == CellState.X })
        assertEquals(5, final.board.count { it == CellState.O })
        assertEquals(11, xScript.distinct().size, "Контроль: клетки занимались заново (AC-15-02)")

        // AC-15-03: Undo после исчезновения — ПРЯМОЕ восстановление из undoSnapshot
        viewModel.onIntent(UiIntent.UseGiftUndo)
        val u = viewModel.uiState.value
        assertEquals(listOf(9, 0, 2, 4, 6), u.xMoves, "Undo вернул очередь X до последнего раунда")
        assertEquals(listOf(10, 1, 3, 5, 7), u.oMoves, "Undo вернул очередь O до последнего раунда")
        assertEquals(CellState.X, u.board[9], "Исчезнувшая при отменённом раунде фигура X@9 вернулась на доску")
        assertEquals(CellState.O, u.board[10], "Исчезнувшая при отменённом раунде фигура O@10 вернулась на доску")
        assertEquals(CellState.EMPTY, u.board[8], "Отменённый X@8 снова пуст")
        assertEquals(15, u.movesMade, "Счётчик ходов восстановлен из снапшота")
        assertEquals(0, u.toolCharges.undoCharges, "Заряд списан")
        assertNull(u.undoSnapshot, "Снапшот израсходован")
        assertTrue(u.status is GameStatus.Playing)
        assertEquals(Player.X, (u.status as GameStatus.Playing).currentPlayer, "Ход снова у игрока")
    }
}
