package io.github.figrov.tictactoe.domain

import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.CampaignEngineResult
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CampaignEngineTest {

    @Test
    fun `test evaluateVanishingBoard - basic functionality`() {
        // Пустая доска
        val board = List(9) { CellState.EMPTY }
        
        // Первый ход X - просто добавляем фигуру
        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 0,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = emptyList()
        )
        
        assertEquals(CellState.X, result?.board?.get(0))
        assertEquals(1, result?.board?.count { cell -> cell == CellState.X })
    }

    @Test
    fun `test evaluateVanishingBoard - when max figures exceeded`() {
        // Доска с 3 фигурами X (max для VANISHING_3X3)
        val board = listOf(
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.X, CellState.EMPTY, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        
        // История ходов: 0, 1, 3 (первые три клетки)
        val moveHistory = listOf(0, 1, 3)
        
        // Следующий ход в клетку 2 - должен удалить самую старую фигуру (0) и добавить новую в 2
        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 2,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = moveHistory
        )
        
        // Проверяем, что клетка 0 стала пустой (старая фигура удалена)
        assertEquals(CellState.EMPTY, result?.board?.get(0))
        // Проверяем, что клетка 2 стала X (новая фигура)
        assertEquals(CellState.X, result?.board?.get(2))
        // Проверяем, что всего 3 фигуры X (удалили одну, добавили одну)
        assertEquals(3, result?.board?.count { cell -> cell == CellState.X })
    }

    @Test
    fun `test evaluateVanishingBoard - when valid history is empty`() {
        // Доска с 3 фигурами X, но история ходов пуста
        val board = listOf(
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.X, CellState.EMPTY, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        )
        
        // История ходов пуста (ошибка синхронизации)
        val moveHistory = emptyList<Int>()
        
        // Следующий ход в клетку 2 - должен удалить самую старую фигуру (0) и добавить новую в 2
        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 2,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = moveHistory
        )
        
        // Проверяем, что клетка 0 стала пустой (старая фигура удалена)
        assertEquals(CellState.EMPTY, result?.board?.get(0))
        // Проверяем, что клетка 2 стала X (новая фигура)
        assertEquals(CellState.X, result?.board?.get(2))
        // Проверяем, что всего 3 фигуры X
        assertEquals(3, result?.board?.count { cell -> cell == CellState.X })
    }

    @Test
    fun `test evaluateVanishingBoard - multiple moves simulation`() {
        // Симуляция последовательности ходов из теста AC-01
        var board = List(9) { CellState.EMPTY }
        val xMoveHistory = mutableListOf<Int>()
        val oMoveHistory = mutableListOf<Int>()
        
        // Ход 1: клетка 0 (X)
        var result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 0,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = xMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")
        
        board = result.board
        xMoveHistory.add(0)
        assertEquals(1, board.count { cell -> cell == CellState.X })
        
        // Ход 2: клетка 1 (O)
        result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.O,
            index = 1,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = oMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")
        
        board = result.board
        oMoveHistory.add(1)
        assertEquals(1, board.count { cell -> cell == CellState.X })
        assertEquals(1, board.count { cell -> cell == CellState.O })
        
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
        assertEquals(2, board.count { cell -> cell == CellState.X })
        assertEquals(1, board.count { cell -> cell == CellState.O })
        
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
        assertEquals(2, board.count { cell -> cell == CellState.X })
        assertEquals(2, board.count { cell -> cell == CellState.O })
        
        // Ход 5: клетка 6 (X) - исправлено: вместо 4 используем 6
        println("=== ДО 5-го ХОДА (X в 6) ===")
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
        println("=== ПОСЛЕ 5-го ХОДА (X в 6) ===")
        println("Доска после: ${board}")
        println("X фигур после: ${board.count { cell -> cell == CellState.X }}")
        println("O фигур после: ${board.count { cell -> cell == CellState.O }}")
        println("История X: $xMoveHistory")
        println("validHistory после: ${xMoveHistory.filter { it in board.indices && board[it] == CellState.X }}")
        println("Удаленная фигура: ${result.removedFigureIndex}")
        
        // Проверяем, что после добавления у нас есть ровно 3 фигуры X (без удаления)
        assertEquals(3, board.count { cell -> cell == CellState.X }, "После 5-го хода должно быть ровно 3 фигуры X")
        assertEquals(2, board.count { cell -> cell == CellState.O })
        assertNull(result.removedFigureIndex, "На 5-м ходе не должно быть удаления фигур")
        
        // Ход 6: клетка 8 (O) - исправлено: вместо 6 используем 8
        result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.O,
            index = 8,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = oMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")

        board = result.board
        oMoveHistory.add(8)
        assertEquals(3, board.count { cell -> cell == CellState.X })
        assertEquals(3, board.count { cell -> cell == CellState.O }) // Достигли maxFigures

        // Ход 7: клетка 7 (X) - используем свободную клетку
        result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 7,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = xMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed")

        board = result.board
        xMoveHistory.add(7)
        // X удаляет самую старую фигуру (0) и добавляет новую в 7
        assertEquals(3, board.count { cell -> cell == CellState.X }) // Все еще 3 фигуры
        assertEquals(3, board.count { cell -> cell == CellState.O })

        // После 7-го хода все 9 клеток заняты. X уже удалил самую старую фигуру (0),
        // поэтому свободна только клетка 5 — последняя оставшаяся для O.
        val freeCell = board.indexOfFirst { it == CellState.EMPTY }
        result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.O,
            index = freeCell,
            levelType = LevelType.VANISHING_3X3,
            moveHistory = oMoveHistory
        ) ?: throw IllegalStateException("Board evaluation failed, free cell: $freeCell")

        board = result.board
        oMoveHistory.add(freeCell)
        assertEquals(3, board.count { cell -> cell == CellState.X })
        assertEquals(3, board.count { cell -> cell == CellState.O }) // Все еще 3 фигуры
        
        println("Итоговое состояние доски:")
        board.forEachIndexed { index, cell ->
            print("${cell.name.take(1)} ")
            if ((index + 1) % 3 == 0) println()
        }
        
        println("X ходы: $xMoveHistory")
        println("O ходы: $oMoveHistory")
        println("X фигур: ${board.count { cell -> cell == CellState.X }}")
        println("O фигур: ${board.count { cell -> cell == CellState.O }}")
        
        // Проверяем, что механика FIFO работает правильно
        // Главное, что количество фигур не превышает 3, а история может содержать меньше ходов из-за FIFO
        assertTrue(xMoveHistory.size >= 3, "X должен сделать как минимум 3 хода")
        assertTrue(oMoveHistory.size >= 3, "O должен сделать как минимум 3 хода")
        
        // Проверяем, что в финальном состоянии не более 3 фигур каждого игрока
        assertEquals(3, board.count { cell -> cell == CellState.X }, "В финале должно быть ровно 3 фигуры X")
        assertEquals(3, board.count { cell -> cell == CellState.O }, "В финале должно быть ровно 3 фигуры O")
    }
}