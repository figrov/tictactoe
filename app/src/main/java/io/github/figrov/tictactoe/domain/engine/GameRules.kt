package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player

object GameRules {

    /**
     * Оценка состояния доски.
     * @param board доска любого размера (9 для 3×3, 25 для 5×5, 81 для 9×9,
     *   121 для 11×11, 225 для 15×15 — FEAT-07 Гомоку)
     * @param winCondition количество символов в ряд для победы (по умолчанию 3)
     * @param currentPlayer текущий игрок для переключения хода
     */
    fun evaluate(board: List<CellState>, winCondition: Int = 3, currentPlayer: Player? = null): GameStatus {
        // Проверка победы по кэшированным линиям (AC-B4: не генерируем линии на каждый вызов)
        val lines = WinLines.cachedWinLines(board.size, winCondition)
        for (line in lines) {
            if (line.any { it >= board.size }) continue // Защита от выхода за границы
            val cells = line.map { board[it] }
            val first = cells.first()
            if (first != CellState.EMPTY && cells.all { it == first }) {
                val winner = when (first) {
                    CellState.X -> Player.X
                    CellState.O -> Player.O
                    CellState.EMPTY -> error("Empty cell cannot win")
                }
                return GameStatus.Win(winner = winner, winningLine = line)
            }
        }
        // Ничья при заполнении доски (для VANISHING учитывается через историю ходов)
        if (board.none { it == CellState.EMPTY }) return GameStatus.Draw
        
        // Переключение игрока
        if (currentPlayer != null) {
            val next = if (currentPlayer == Player.X) Player.O else Player.X
            return GameStatus.Playing(currentPlayer = next)
        }
        
        // Автоопределение очередного хода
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
    
    /**
     * Генерация пустой доски заданного размера.
     */
    fun emptyBoard(size: Int): List<CellState> = List(size) { CellState.EMPTY }
}
