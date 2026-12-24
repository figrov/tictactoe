package io.github.figrov.tictactoe.domain

import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CampaignEngineDebugTest {

    @Test
    fun `debug step by step`() {
        println("=== DEBUG STEP BY STEP ===")
        
        // Ход 1: клетка 0 (X)
        var board = List(9) { CellState.EMPTY }
        val xMoveHistory = mutableListOf<Int>()
        
        var result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 0,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = xMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")
        
        board = result.board
        xMoveHistory.add(0)
        println("Ход 1 (X в 0): ${board}")
        println("X фигур: ${board.count { cell -> cell == CellState.X }}")
        println("O фигур: ${board.count { cell -> cell == CellState.O }}")
        println("История X: $xMoveHistory")
        
        // Ход 2: клетка 1 (O)
        val oMoveHistory = mutableListOf<Int>()
        result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.O,
            index = 1,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = oMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")
        
        board = result.board
        oMoveHistory.add(1)
        println("Ход 2 (O в 1): ${board}")
        println("X фигур: ${board.count { cell -> cell == CellState.X }}")
        println("O фигур: ${board.count { cell -> cell == CellState.O }}")
        println("История O: $oMoveHistory")
        
        // Ход 3: клетка 2 (X)
        result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 2,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = xMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")
        
        board = result.board
        xMoveHistory.add(2)
        println("Ход 3 (X в 2): ${board}")
        println("X фигур: ${board.count { cell -> cell == CellState.X }}")
        println("O фигур: ${board.count { cell -> cell == CellState.O }}")
        println("История X: $xMoveHistory")
        
        // Ход 4: клетка 4 (O)
        result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.O,
            index = 4,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = oMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")
        
        board = result.board
        oMoveHistory.add(4)
        println("Ход 4 (O в 4): ${board}")
        println("X фигур: ${board.count { cell -> cell == CellState.X }}")
        println("O фигур: ${board.count { cell -> cell == CellState.O }}")
        println("История O: $oMoveHistory")
        
        // Ход 5: клетка 6 (X) - здесь должно сработать удаление
        println("=== ДО 5-го ХОДА ===")
        println("Доска до: ${board}")
        println("X фигур до: ${board.count { cell -> cell == CellState.X }}")
        println("O фигур до: ${board.count { cell -> cell == CellState.O }}")
        println("История X: $xMoveHistory")
        println("validHistory до: ${xMoveHistory.filter { it in board.indices && board[it] == CellState.X }}")
        
        result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 6,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = xMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")
        
        board = result.board
        xMoveHistory.add(6)
        println("=== ПОСЛЕ 5-го ХОДА ===")
        println("Доска после: ${board}")
        println("X фигур после: ${board.count { cell -> cell == CellState.X }}")
        println("O фигур после: ${board.count { cell -> cell == CellState.O }}")
        println("История X: $xMoveHistory")
        println("validHistory после: ${xMoveHistory.filter { it in board.indices && board[it] == CellState.X }}")
        
        assertEquals(3, board.count { cell -> cell == CellState.X })
        assertEquals(2, board.count { cell -> cell == CellState.O })
    }
}