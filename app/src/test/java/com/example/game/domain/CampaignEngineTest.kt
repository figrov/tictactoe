package com.example.game.domain.engine

import com.example.game.domain.model.CampaignState
import com.example.game.domain.model.LevelResult
import com.example.game.domain.model.LevelType
import com.example.game.domain.model.Player
import com.example.game.domain.model.CellState
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.LevelInfo
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CampaignEngineTest {

    @Test
    fun `победа в уровне 1 дает +1 жизнь`() = runTest {
        val current = CampaignState(currentLevel = 1, lives = 3)
        val result = CampaignEngine.applyLevelResult(current, LevelResult.WIN, 1)
        assertEquals(4, result.lives) // 3 + 1
    }

    @Test
    fun `ничья в уровне не меняет количество жизней`() = runTest {
        val current = CampaignState(currentLevel = 1, lives = 3)
        val result = CampaignEngine.applyLevelResult(current, LevelResult.DRAW, 1)
        assertEquals(3, result.lives) // без изменений
    }

    @Test
    fun `поражение в уровне отнимает -1 жизнь`() = runTest {
        val current = CampaignState(currentLevel = 1, lives = 3)
        val result = CampaignEngine.applyLevelResult(current, LevelResult.LOSS, 1)
        assertEquals(2, result.lives) // 3 - 1
    }

    @Test
    fun `0 жизней блокирует прогресс`() = runTest {
        var current = CampaignState(currentLevel = 1, lives = 3)
        
        // Доводим до 0 жизней
        current = CampaignEngine.applyLevelResult(current, LevelResult.LOSS, 1)
        current = CampaignEngine.applyLevelResult(current, LevelResult.LOSS, 1)
        current = CampaignEngine.applyLevelResult(current, LevelResult.LOSS, 1)
        
        assertEquals(0, current.lives)
        
        // Попытка продолжения с 0 жизней
        val finalResult = CampaignEngine.applyLevelResult(current, LevelResult.WIN, 1)
        assertEquals(0, finalResult.lives) // жизни не восстановятся
    }

    @Test
    fun `победа на уровне 2 открывает уровень 3`() = runTest {
        var current = CampaignState(currentLevel = 1, lives = 3)
        
        // Проходим уровень 1
        current = CampaignEngine.applyLevelResult(current, LevelResult.WIN, 1)
        assertEquals(2, current.currentLevel) // уровень 2
        
        // Проходим уровень 2
        current = CampaignEngine.applyLevelResult(current, LevelResult.WIN, 2)
        assertEquals(3, current.currentLevel) // уровень 3
    }

    @Test
    fun `поражение на уровне 2 не открывает уровень 3`() = runTest {
        var current = CampaignState(currentLevel = 1, lives = 3)
        
        // Проходим уровень 1
        current = CampaignEngine.applyLevelResult(current, LevelResult.WIN, 1)
        assertEquals(2, current.currentLevel)
        
        // Проходим уровень 2 с поражением
        current = CampaignEngine.applyLevelResult(current, LevelResult.LOSS, 2)
        assertEquals(2, current.currentLevel) // уровень остается 2
    }

    @Test
    fun `FIFO механика для уровня 2`() = runTest {
        val board = listOf(
            CellState.X, CellState.O, CellState.X,
            CellState.O, CellState.X, CellState.EMPTY, // index=5 должен быть пустым
            CellState.X, CellState.O, CellState.X
        )
        
        // Оцениваем поле с механикой FIFO для уровня 2
        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 5, // 4-й ход X
            levelType = LevelType.VANISHING_3X3
        )
        
        // Должна остаться только 3 фигуры X (последние 3)
        assertEquals(3, result?.count { it == CellState.X })
        assertTrue(result?.contains(CellState.X) == true)
    }

    @Test
    fun `FIFO не применяется для уровня 1`() = runTest {
        val board = listOf(
            CellState.X, CellState.O, CellState.X,
            CellState.O, CellState.X, CellState.EMPTY, // index=5 должен быть пустым
            CellState.X, CellState.O, CellState.X
        )
        
        // Оцениваем поле без механики FIFO для уровня 1
        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 5,
            levelType = LevelType.CLASSIC_3X3
        )
        
        // Все фигуры должны остаться
        assertEquals(9, result?.size)
        assertEquals(5, result?.count { it == CellState.X }) // Все 5 фигур X
    }

    @Test
    fun `максимальное количество фигур для уровня 2`() = runTest {
        val board = listOf(
            CellState.X, CellState.O, CellState.EMPTY,
            CellState.O, CellState.X, CellState.O,
            CellState.X, CellState.O, CellState.EMPTY
        )
        
        // Добавляем 4-ю фигуру X
        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 8, // 4-й ход X
            levelType = LevelType.VANISHING_3X3
        )
        
        // Должна остаться только 3 фигуры X
        assertEquals(3, result?.count { it == CellState.X })
    }
}