package com.example.game.domain.engine

import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.Player
import kotlin.random.Random

class BotEngine(
    private val random: Random = Random.Default
) {
    fun chooseMove(board: List<CellState>, difficulty: Difficulty, botPlayer: Player = Player.O): Int? {
        val moves = availableMoves(board)
        if (moves.isEmpty()) return null
        return when (difficulty) {
            Difficulty.EASY -> moves[random.nextInt(moves.size)]
            Difficulty.MEDIUM -> mediumMove(board, moves, botPlayer)
            Difficulty.UNBEATABLE -> minimaxBestMove(board, botPlayer)
        }
    }

    private fun mediumMove(board: List<CellState>, moves: List<Int>, botPlayer: Player): Int {
        val opponent = botPlayer.opponent()
        findWinningMove(board, botPlayer)?.let { return it }
        findWinningMove(board, opponent)?.let { return it }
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

    private fun minimaxBestMove(board: List<CellState>, botPlayer: Player): Int? {
        val opponent = botPlayer.opponent()
        var bestScore = Int.MIN_VALUE
        var bestMove: Int? = null
        for (index in availableMoves(board)) {
            val next = board.toMutableList().also { it[index] = CellState.fromPlayer(botPlayer) }
            val score = minimax(next, isMaximizing = false, botPlayer = botPlayer, opponent = opponent, depth = 1)
            if (score > bestScore) {
                bestScore = score
                bestMove = index
            }
        }
        return bestMove
    }

    private fun minimax(
        board: List<CellState>,
        isMaximizing: Boolean,
        botPlayer: Player,
        opponent: Player,
        depth: Int
    ): Int {
        when (val status = GameRules.evaluate(board)) {
            is GameStatus.Win -> return if (status.winner == botPlayer) 10 - depth else depth - 10
            GameStatus.Draw -> return 0
            GameStatus.Idle -> return 0
            is GameStatus.Playing -> Unit
        }

        return if (isMaximizing) {
            var best = Int.MIN_VALUE
            for (index in availableMoves(board)) {
                val next = board.toMutableList().also { it[index] = CellState.fromPlayer(botPlayer) }
                best = maxOf(best, minimax(next, false, botPlayer, opponent, depth + 1))
                if (best == 10 - (depth + 1)) break
            }
            best
        } else {
            var best = Int.MAX_VALUE
            for (index in availableMoves(board)) {
                val next = board.toMutableList().also { it[index] = CellState.fromPlayer(opponent) }
                best = minOf(best, minimax(next, true, botPlayer, opponent, depth + 1))
                if (best == depth + 1 - 10) break
            }
            best
        }
    }

    private fun availableMoves(board: List<CellState>): List<Int> =
        board.indices.filter { board[it] == CellState.EMPTY }
}
