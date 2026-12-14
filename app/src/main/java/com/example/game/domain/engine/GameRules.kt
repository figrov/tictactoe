package com.example.game.domain.engine

import com.example.game.domain.model.CellState
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.Player

object GameRules {

    fun evaluate(board: List<CellState>, currentPlayer: Player? = null): GameStatus {
        for (line in WinLines.ALL) {
            val first = board[line[0]]
            val second = board[line[1]]
            val third = board[line[2]]
            if (first != CellState.EMPTY && first == second && second == third) {
                val winner = when (first) {
                    CellState.X -> Player.X
                    CellState.O -> Player.O
                    CellState.EMPTY -> error("Empty cell cannot win")
                }
                return GameStatus.Win(winner = winner, winningLine = line)
            }
        }
        if (board.none { it == CellState.EMPTY }) return GameStatus.Draw
        
        // Если передан текущий игрок, переключаем его
        if (currentPlayer != null) {
            val next = if (currentPlayer == Player.X) Player.O else Player.X
            return GameStatus.Playing(currentPlayer = next)
        }
        
        // Иначе используем старую логику для совместимости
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
