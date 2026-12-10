package com.example.game.domain.engine

import com.example.game.domain.model.CellState
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.Player

object GameRules {

    fun evaluate(board: List<CellState>): GameStatus {
        for (line in WinLines.ALL) {
            val a = board[line[0]]
            val b = board[line[1]]
            val c = board[line[2]]
            if (a != CellState.EMPTY && a == b && b == c) {
                val winner = when (a) {
                    CellState.X -> Player.X
                    CellState.O -> Player.O
                    CellState.EMPTY -> error("Empty cell cannot win")
                }
                return GameStatus.Win(winner = winner, winningLine = line)
            }
        }
        if (board.none { it == CellState.EMPTY }) return GameStatus.Draw
        val xCount = board.count { it == CellState.X }
        val oCount = board.count { it == CellState.O }
        val next = if (xCount == oCount) Player.X else Player.O
        return GameStatus.Playing(currentPlayer = next)
    }

    fun applyMove(board: List<CellState>, index: Int, player: Player): List<CellState>? {
        if (index !in board.indices) return null
        if (board[index] != CellState.EMPTY) return null
        return board.toMutableList().also { it[index] = when (player) {
            Player.X -> CellState.X
            Player.O -> CellState.O
        } }
    }
}
