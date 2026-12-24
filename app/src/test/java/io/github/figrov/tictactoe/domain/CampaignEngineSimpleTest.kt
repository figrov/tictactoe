package io.github.figrov.tictactoe.domain

import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CampaignEngineSimpleTest {

    @Test
    fun `test simple vanishing scenario`() {
        // Начальная доска
        var board = listOf(
            CellState.X, CellState.O, CellState.X,
            CellState.EMPTY, CellState.O, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        
        // История ходов X: [0, 2]
        val xMoveHistory = listOf(0, 2)
        
        println("=== ДО ХОДА ===")
        println("Доска: $board")
        println("X фигур: ${board.count { it == CellState.X }}")
        println("O фигур: ${board.count { it == CellState.O }}")
        println("История X: $xMoveHistory")
        
        // Следующий ход X в клетку 6
        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 6,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = xMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")
        
        board = result.board
        
        println("=== ПОСЛЕ ХОДА ===")
        println("Доска: $board")
        println("X фигур: ${board.count { it == CellState.X }}")
        println("O фигур: ${board.count { it == CellState.O }}")
        
        // Должно быть 3 фигуры X (удалили самую старую - 0, добавили новую - 6)
        assertEquals(3, board.count { it == CellState.X })
        assertEquals(2, board.count { it == CellState.O })
    }
}