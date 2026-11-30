package com.example.game.domain.engine

import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.Player
import kotlin.random.Random

class BotEngine(
    private val random: Random = Random.Default
) {
    fun chooseMove(board: List<CellState>, difficulty: Difficulty): Int? {
        val moves = availableMoves(board)
        if (moves.isEmpty()) return null
        return when (difficulty) {
            Difficulty.EASY -> moves[random.nextInt(moves.size)]
            Difficulty.MEDIUM -> mediumMove(board, moves)
            Difficulty.UNBEATABLE -> minimaxBestMove(board)
        }
    }

    private fun mediumMove(board: List<CellState>, moves: List<Int>): Int {
        findWinningMove(board, Player.O)?.let { return it }
        findWinningMove(board, Player.X)?.let { return it }
        return moves[random.nextInt(moves.size)]
    }

    private fun findWinningMove(board: List<CellState>, player: Player): Int? {
        for (index in availableMoves(board)) {
            val next = board.toMutableList().also { it[index] = CellState.fromPlayer(player) }
            val status = GameRules.evaluate(next)
            if (status is GameStatus.Win && status.winner == player) return index
        }
        return null
    }

    private fun minimaxBestMove(board: List<CellState>): Int? {
        var bestScore = Int.MIN_VALUE
        var bestMove: Int? = null
        for (index in availableMoves(board)) {
            val next = board.toMutableList().also { it[index] = CellState.O }
            val score = minimax(next, isMaximizing = false)
            if (score > bestScore) {
                bestScore = score
                bestMove = index
            }
        }
        return bestMove
    }

    private fun minimax(board: List<CellState>, isMaximizing: Boolean): Int {
        when (val status = GameRules.evaluate(board)) {
            is GameStatus.Win -> return if (status.winner == Player.O) 10 else -10
            GameStatus.Draw -> return 0
            GameStatus.Idle -> return 0
            is GameStatus.Playing -> Unit
        }

        if (isMaximizing) {
            var best = Int.MIN_VALUE
            for (index in availableMoves(board)) {
                val next = board.toMutableList().also { it[index] = CellState.O }
                best = maxOf(best, minimax(next, false))
            }
            return best
        } else {
            var best = Int.MAX_VALUE
            for (index in availableMoves(board)) {
                val next = board.toMutableList().also { it[index] = CellState.X }
                best = minOf(best, minimax(next, true))
            }
            return best
        }
    }

    private fun availableMoves(board: List<CellState>): List<Int> =
        board.indices.filter { board[it] == CellState.EMPTY }
}
