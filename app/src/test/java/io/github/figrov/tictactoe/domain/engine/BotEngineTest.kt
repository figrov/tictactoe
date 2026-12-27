package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class BotEngineTest {

    @Test
    fun `easy returns legal move from available cells`() {
        val board = listOf(
            CellState.X, CellState.O, CellState.X,
            CellState.EMPTY, CellState.O, CellState.EMPTY,
            CellState.X, CellState.EMPTY, CellState.EMPTY
        )
        val move = BotEngine(Random(42)).chooseMove(board, Difficulty.EASY)
        assertNotNull(move)
        assertTrue(move!! in listOf(3, 5, 7, 8))
        assertEquals(CellState.EMPTY, board[move])
    }

    @Test
    fun `easy returns null on full board`() {
        val board = List(9) { CellState.X }
        assertEquals(null, BotEngine(Random(0)).chooseMove(board, Difficulty.EASY))
    }

    @Test
    fun `medium completes winning line`() {
        val board = listOf(
            CellState.O, CellState.O, CellState.EMPTY,
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        assertEquals(2, BotEngine(Random(0)).chooseMove(board, Difficulty.MEDIUM))
    }

    @Test
    fun `medium blocks player winning threat`() {
        val board = listOf(
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.O, CellState.EMPTY, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        assertEquals(2, BotEngine(Random(0)).chooseMove(board, Difficulty.MEDIUM))
    }

    @Test
    fun `medium prefers win over block`() {
        val board = listOf(
            CellState.O, CellState.O, CellState.EMPTY,
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        assertEquals(2, BotEngine(Random(0)).chooseMove(board, Difficulty.MEDIUM))
    }

    @Test
    fun `medium picks legal move when no win or block`() {
        val board = listOf(
            CellState.X, CellState.EMPTY, CellState.EMPTY,
            CellState.EMPTY, CellState.O, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        val move = BotEngine(Random(123)).chooseMove(board, Difficulty.MEDIUM)
        assertNotNull(move)
        assertEquals(CellState.EMPTY, board[move!!])
    }

    @Test
    fun `unbeatable chooses winning move immediately`() {
        val board = listOf(
            CellState.O, CellState.O, CellState.EMPTY,
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.X, CellState.EMPTY, CellState.EMPTY
        )
        assertEquals(2, BotEngine(Random(0)).chooseMove(board, Difficulty.UNBEATABLE))
    }

    @Test
    fun `unbeatable blocks immediate player win`() {
        val board = listOf(
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.O, CellState.EMPTY, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        assertEquals(2, BotEngine(Random(0)).chooseMove(board, Difficulty.UNBEATABLE))
    }

    @Test
    fun `unbeatable never loses as O when playing second - exhaustive`() {
        val engine = BotEngine(Random(0))
        val losses = mutableListOf<List<CellState>>()
        playAllGames(List(9) { CellState.EMPTY }, Player.O, botTurn = false, engine = engine, losses = losses)
        assertTrue(losses.isEmpty(), "Minimax bot lost in ${losses.size} terminal states")
    }

    @Test
    fun `unbeatable never loses as X when playing first - exhaustive`() {
        val engine = BotEngine(Random(0))
        val losses = mutableListOf<List<CellState>>()
        playAllGames(List(9) { CellState.EMPTY }, Player.X, botTurn = true, engine = engine, losses = losses)
        assertTrue(losses.isEmpty(), "Minimax bot as X lost in ${losses.size} terminal states")
    }

    private fun playAllGames(
        board: List<CellState>,
        botPlayer: Player,
        botTurn: Boolean,
        engine: BotEngine,
        losses: MutableList<List<CellState>>
    ) {
        when (val status = GameRules.evaluate(board)) {
            is GameStatus.Win -> { if (status.winner != botPlayer) losses += board; return }
            GameStatus.Draw, GameStatus.Idle -> return
            is GameStatus.Playing -> Unit
        }
        if (botTurn) {
            val move = engine.chooseMove(board, Difficulty.UNBEATABLE, botPlayer)
            assertNotNull(move)
            val next = board.toMutableList().also { it[move!!] = CellState.fromPlayer(botPlayer) }
            playAllGames(next, botPlayer, false, engine, losses)
        } else {
            val human = botPlayer.opponent()
            for (i in board.indices) {
                if (board[i] != CellState.EMPTY) continue
                val next = board.toMutableList().also { it[i] = CellState.fromPlayer(human) }
                playAllGames(next, botPlayer, true, engine, losses)
            }
        }
    }

    @Test
    fun `bot move is always legal cell`() {
        val engine = BotEngine(Random(7))
        for (difficulty in Difficulty.entries) {
            val board = listOf(
                CellState.X, CellState.EMPTY, CellState.O,
                CellState.EMPTY, CellState.X, CellState.EMPTY,
                CellState.EMPTY, CellState.EMPTY, CellState.O
            )
            val move = engine.chooseMove(board, difficulty)
            assertNotNull(move)
            assertEquals(CellState.EMPTY, board[move!!], "Illegal move for $difficulty")
        }
    }

    @Test
    fun `bot plays as X and completes winning line`() {
        val board = listOf(
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.O, CellState.O, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        assertEquals(2, BotEngine(Random(0)).chooseMove(board, Difficulty.MEDIUM, Player.X))
    }

    @Test
    fun `bot plays as X and blocks O winning threat`() {
        val board = listOf(
            CellState.O, CellState.O, CellState.EMPTY,
            CellState.X, CellState.EMPTY, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        assertEquals(2, BotEngine(Random(0)).chooseMove(board, Difficulty.MEDIUM, Player.X))
    }


}
