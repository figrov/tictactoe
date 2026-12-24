package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.engine.GameRules
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    private fun vm(handle: SavedStateHandle = SavedStateHandle(), random: Random = Random(0), delayMs: Long = 300L) =
        GameViewModel(handle, BotEngine(random), dispatcher, delayMs)

    @Test
    fun `initial state shows mode selection`() = runTest(dispatcher) {
        val state = vm().uiState.value
        assertEquals(GameStatus.Idle, state.status)
        assertEquals(null, state.gameMode)
        assertTrue(state.showModeSelection)
        assertFalse(state.isBoardLocked)
    }

    @Test
    fun `select PvP starts game with X`() = runTest(dispatcher) {
        val vm = vm()
        vm.onIntent(UiIntent.SelectMode(GameMode.PVP))
        assertEquals(GameMode.PVP, vm.uiState.value.gameMode)
        assertEquals(GameStatus.Playing(Player.X), vm.uiState.value.status)
    }

    @Test
    fun `select PvE opens difficulty selection`() = runTest(dispatcher) {
        val vm = vm()
        vm.onIntent(UiIntent.SelectMode(GameMode.PVE))
        assertEquals(GameMode.PVE, vm.uiState.value.gameMode)
        assertTrue(vm.uiState.value.showDifficultySelection)
        assertEquals(GameStatus.Idle, vm.uiState.value.status)
    }

    @Test
    fun `select difficulty then side starts PvE with player X`() = runTest(dispatcher) {
        val vm = vm()
        vm.onIntent(UiIntent.SelectMode(GameMode.PVE))
        vm.onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
        assertTrue(vm.uiState.value.showSideSelection)
        vm.onIntent(UiIntent.SelectSide(Player.X))
        assertEquals(Difficulty.EASY, vm.uiState.value.difficulty)
        assertEquals(Player.X, vm.uiState.value.playerSide)
        assertEquals(GameStatus.Playing(Player.X), vm.uiState.value.status)
    }

    @Test
    fun `bot move is delayed and board locked during bot turn`() = runTest(dispatcher) {
        val vm = vm(delayMs = 300L)
        vm.onIntent(UiIntent.SelectMode(GameMode.PVE))
        vm.onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
        vm.onIntent(UiIntent.SelectSide(Player.X))
        vm.onIntent(UiIntent.CellClicked(0))

        assertTrue(vm.uiState.value.isBoardLocked)
        assertEquals(CellState.X, vm.uiState.value.board[0])
        advanceTimeBy(299)
        assertTrue(vm.uiState.value.isBoardLocked)
        advanceTimeBy(2)
        advanceUntilIdle()

        val after = vm.uiState.value
        assertFalse(after.isBoardLocked)
        assertEquals(1, after.board.count { it == CellState.O })
        assertEquals(GameStatus.Playing(Player.X), after.status)
    }

    @Test
    fun `clicks ignored while board locked`() = runTest(dispatcher) {
        val vm = vm(delayMs = 300L)
        vm.onIntent(UiIntent.SelectMode(GameMode.PVE))
        vm.onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
        vm.onIntent(UiIntent.SelectSide(Player.X))
        vm.onIntent(UiIntent.CellClicked(0))
        assertTrue(vm.uiState.value.isBoardLocked)
        vm.onIntent(UiIntent.CellClicked(1))
        assertEquals(CellState.EMPTY, vm.uiState.value.board[1])
        assertEquals(1, vm.uiState.value.board.count { it == CellState.X })
    }

    @Test
    fun `new game resets to mode selection`() = runTest(dispatcher) {
        val vm = vm()
        vm.onIntent(UiIntent.SelectMode(GameMode.PVP))
        vm.onIntent(UiIntent.CellClicked(0))
        vm.onIntent(UiIntent.NewGame)
        val state = vm.uiState.value
        assertTrue(state.showModeSelection)
        assertEquals(GameStatus.Idle, state.status)
        assertEquals(null, state.gameMode)
        assertTrue(state.board.all { it == CellState.EMPTY })
    }

    @Test
    fun `unbeatable bot never loses full game simulation`() = runTest(dispatcher) {
        val engine = BotEngine(Random(0))
        val losses = mutableListOf<String>()
        simulateHumanGames(List(9) { CellState.EMPTY }, humanTurn = true, engine = engine, path = emptyList(), losses = losses)
        assertTrue(losses.isEmpty(), "Unbeatable bot lost: ${losses.firstOrNull()}")
    }

    private fun simulateHumanGames(board: List<CellState>, humanTurn: Boolean, engine: BotEngine, path: List<Int>, losses: MutableList<String>) {
        when (val status = GameRules.evaluate(board)) {
            is GameStatus.Win -> { if (status.winner == Player.X) losses += "Loss path=$path"; return }
            GameStatus.Draw, GameStatus.Idle -> return
            is GameStatus.Playing -> Unit
        }
        if (humanTurn) {
            for (i in board.indices) {
                if (board[i] != CellState.EMPTY) continue
                val next = board.toMutableList().also { it[i] = CellState.X }
                simulateHumanGames(next, false, engine, path + i, losses)
                if (losses.isNotEmpty()) return
            }
        } else {
            val move = engine.chooseMove(board, Difficulty.UNBEATABLE) ?: return
            val next = board.toMutableList().also { it[move] = CellState.O }
            simulateHumanGames(next, true, engine, path + (100 + move), losses)
        }
    }

    @Test
    fun `saved state restores mode difficulty and board`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val vm1 = vm(handle = handle)
        vm1.onIntent(UiIntent.SelectMode(GameMode.PVE))
        vm1.onIntent(UiIntent.SelectDifficulty(Difficulty.MEDIUM))
        vm1.onIntent(UiIntent.SelectSide(Player.X))
        vm1.onIntent(UiIntent.CellClicked(4))
        advanceUntilIdle()

        val vm2 = vm(handle = handle)
        val restored = vm2.uiState.value
        assertEquals(GameMode.PVE, restored.gameMode)
        assertEquals(Difficulty.MEDIUM, restored.difficulty)
        assertEquals(CellState.X, restored.board[4])
    }

    @Test
    fun `process death during bot turn restores locked state and reschedules bot move`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val vm1 = vm(handle = handle, delayMs = 300L)
        vm1.onIntent(UiIntent.SelectMode(GameMode.PVE))
        vm1.onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
        vm1.onIntent(UiIntent.SelectSide(Player.X))
        vm1.onIntent(UiIntent.CellClicked(0))

        // Bot turn is pending: X placed, board locked, O not moved yet.
        assertTrue(vm1.uiState.value.isBoardLocked)
        assertEquals(GameStatus.Playing(Player.O), vm1.uiState.value.status)
        assertEquals(0, vm1.uiState.value.board.count { it == CellState.O })

        // Snapshot persisted state as process death would preserve it; vm1 coroutine is abandoned.
        val snapshot = snapshotHandle(handle)
        val vm2 = vm(handle = snapshot, delayMs = 300L)
        val restored = vm2.uiState.value
        assertEquals(GameMode.PVE, restored.gameMode)
        assertEquals(Difficulty.EASY, restored.difficulty)
        assertEquals(GameStatus.Playing(Player.O), restored.status)
        assertTrue(restored.isBoardLocked, "Restored bot turn must be locked until bot moves")

        // Human clicks must be ignored while bot move is pending after restore.
        vm2.onIntent(UiIntent.CellClicked(1))
        assertEquals(CellState.EMPTY, vm2.uiState.value.board[1])

        advanceTimeBy(299)
        assertTrue(vm2.uiState.value.isBoardLocked)
        assertEquals(0, vm2.uiState.value.board.count { it == CellState.O })

        advanceTimeBy(2)
        advanceUntilIdle()

        val after = vm2.uiState.value
        assertFalse(after.isBoardLocked)
        assertEquals(1, after.board.count { it == CellState.O })
        assertTrue(after.status is GameStatus.Playing || after.status is GameStatus.Win || after.status is GameStatus.Draw)
        if (after.status is GameStatus.Playing) {
            assertEquals(Player.X, (after.status as GameStatus.Playing).currentPlayer)
        }
    }

    private fun snapshotHandle(handle: SavedStateHandle): SavedStateHandle {
        val copy = SavedStateHandle()
        for (key in handle.keys()) {
            copy[key] = handle.get<Any?>(key)
        }
        return copy
    }

    @Test
    fun `restore from deadlocked saved state reschedules bot move`() = runTest(dispatcher) {
        // Exact DEF-01 shape: persisted PVE + Playing(O), lock accidentally false after old restore.
        val handle = SavedStateHandle(
            mapOf(
                "game.board" to arrayOf("X", "EMPTY", "EMPTY", "EMPTY", "EMPTY", "EMPTY", "EMPTY", "EMPTY", "EMPTY"),
                "game.statusType" to "playing",
                "game.currentPlayer" to "O",
                "game.winner" to null,
                "game.winLine" to null,
                "game.mode" to "PVE",
                "game.difficulty" to "EASY",
                "game.locked" to false
            )
        )

        val vm = vm(handle = handle, delayMs = 300L)
        val restored = vm.uiState.value
        assertEquals(GameMode.PVE, restored.gameMode)
        assertEquals(GameStatus.Playing(Player.O), restored.status)
        assertTrue(restored.isBoardLocked, "Deadlocked restore must be normalized to locked bot turn")

        vm.onIntent(UiIntent.CellClicked(1))
        assertEquals(CellState.EMPTY, vm.uiState.value.board[1], "Human click must be ignored during restored bot turn")

        advanceUntilIdle()
        val after = vm.uiState.value
        assertFalse(after.isBoardLocked)
        assertEquals(1, after.board.count { it == CellState.O })
        assertEquals(Player.X, (after.status as GameStatus.Playing).currentPlayer)
    }

    @Test
    fun `selecting side O makes bot play as X and move first`() = runTest(dispatcher) {
        val vm = vm(delayMs = 300L)
        vm.onIntent(UiIntent.SelectMode(GameMode.PVE))
        vm.onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
        vm.onIntent(UiIntent.SelectSide(Player.O))

        assertEquals(Player.O, vm.uiState.value.playerSide)
        assertEquals(GameStatus.Playing(Player.X), vm.uiState.value.status)
        assertTrue(vm.uiState.value.isBoardLocked)

        advanceUntilIdle()

        val after = vm.uiState.value
        assertFalse(after.isBoardLocked)
        assertEquals(1, after.board.count { it == CellState.X })
        assertEquals(0, after.board.count { it == CellState.O })
        assertEquals(GameStatus.Playing(Player.O), after.status)
    }

    @Test
    fun `rematch keeps score mode difficulty and side and bot moves first when playing as O`() = runTest(dispatcher) {
        val vm = vm(delayMs = 0L)
        vm.onIntent(UiIntent.SelectMode(GameMode.PVP))
        vm.onIntent(UiIntent.CellClicked(0))
        vm.onIntent(UiIntent.CellClicked(3))
        vm.onIntent(UiIntent.CellClicked(1))
        vm.onIntent(UiIntent.CellClicked(4))
        vm.onIntent(UiIntent.CellClicked(2)) // X wins

        assertEquals(1, vm.uiState.value.xWins)
        vm.onIntent(UiIntent.Rematch)
        val rematch = vm.uiState.value
        assertEquals(GameMode.PVP, rematch.gameMode)
        assertEquals(GameStatus.Playing(Player.X), rematch.status)
        assertEquals(1, rematch.xWins)
        assertTrue(rematch.board.all { it == CellState.EMPTY })

        val vmPve = vm(delayMs = 0L)
        vmPve.onIntent(UiIntent.SelectMode(GameMode.PVE))
        vmPve.onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
        vmPve.onIntent(UiIntent.SelectSide(Player.O))
        advanceUntilIdle()
        vmPve.onIntent(UiIntent.Rematch)
        advanceUntilIdle()
        val afterRematch = vmPve.uiState.value
        assertEquals(Player.O, afterRematch.playerSide)
        assertEquals(Difficulty.EASY, afterRematch.difficulty)
        assertEquals(1, afterRematch.board.count { it == CellState.X })
        assertEquals(GameStatus.Playing(Player.O), afterRematch.status)
    }

    @Test
    fun `back to menu resets score and returns to mode selection`() = runTest(dispatcher) {
        val vm = vm()
        vm.onIntent(UiIntent.SelectMode(GameMode.PVP))
        vm.onIntent(UiIntent.CellClicked(0))
        vm.onIntent(UiIntent.CellClicked(3))
        vm.onIntent(UiIntent.CellClicked(1))
        vm.onIntent(UiIntent.CellClicked(4))
        vm.onIntent(UiIntent.CellClicked(2))
        assertEquals(1, vm.uiState.value.xWins)

        vm.onIntent(UiIntent.BackToMenu)
        val state = vm.uiState.value
        assertTrue(state.showModeSelection)
        assertEquals(0, state.xWins)
        assertEquals(0, state.oWins)
        assertEquals(0, state.draws)
        assertEquals(GameStatus.Idle, state.status)
    }

    @Test
    fun `saved state restores score and player side`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val vm1 = vm(handle = handle, delayMs = 0L)
        vm1.onIntent(UiIntent.SelectMode(GameMode.PVP))
        vm1.onIntent(UiIntent.CellClicked(0))
        vm1.onIntent(UiIntent.CellClicked(3))
        vm1.onIntent(UiIntent.CellClicked(1))
        vm1.onIntent(UiIntent.CellClicked(4))
        vm1.onIntent(UiIntent.CellClicked(2))
        assertEquals(1, vm1.uiState.value.xWins)

        val vm2 = vm(handle = handle)
        val restored = vm2.uiState.value
        assertEquals(1, restored.xWins)
        assertEquals(0, restored.oWins)
        assertEquals(0, restored.draws)
        assertEquals(Player.X, restored.playerSide)
    }

    @Test
    fun `process death while bot is first move as X restores and completes move`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val vm1 = vm(handle = handle, delayMs = 300L)
        vm1.onIntent(UiIntent.SelectMode(GameMode.PVE))
        vm1.onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
        vm1.onIntent(UiIntent.SelectSide(Player.O))
        assertTrue(vm1.uiState.value.isBoardLocked)
        assertEquals(GameStatus.Playing(Player.X), vm1.uiState.value.status)

        val snapshot = snapshotHandle(handle)
        val vm2 = vm(handle = snapshot, delayMs = 300L)
        assertTrue(vm2.uiState.value.isBoardLocked)
        assertEquals(Player.O, vm2.uiState.value.playerSide)
        advanceUntilIdle()
        assertFalse(vm2.uiState.value.isBoardLocked)
        assertEquals(1, vm2.uiState.value.board.count { it == CellState.X })
        assertEquals(GameStatus.Playing(Player.O), vm2.uiState.value.status)
    }
}
