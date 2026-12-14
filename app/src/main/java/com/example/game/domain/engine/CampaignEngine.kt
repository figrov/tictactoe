package com.example.game.domain.engine

import com.example.game.domain.model.CampaignState
import com.example.game.domain.model.LevelResult
import com.example.game.domain.model.LevelType
import com.example.game.domain.model.Player
import com.example.game.domain.model.CellState
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.LevelInfo
import com.example.game.domain.engine.GameRules
import kotlin.random.Random

data class CampaignEngineResult(
    val board: List<CellState>,
    val removedFigureIndex: Int? = null
)

object CampaignEngine {
    
    fun applyLevelResult(
        current: CampaignState,
        result: LevelResult,
        levelNumber: Int
    ): CampaignState {
        // Убираем строгую проверку levelNumber == current.currentLevel
        // Это позволяет применять результаты для пройденных уровней и автоматически обновлять currentLevel
        
        // Защита при 0 жизней - не начисляем жизни и не открываем уровни
        if (current.lives <= 0) {
            return current
        }
        
        val newLives = when (result) {
            LevelResult.WIN -> current.lives + 1
            LevelResult.DRAW -> current.lives
            LevelResult.LOSS -> current.lives - 1
        }
        
        val newCompleted = if (result == LevelResult.WIN) {
            current.completedLevels + levelNumber
        } else {
            current.completedLevels
        }
        
        val newScores = current.levelScores + (levelNumber to result)
        
        val nextLevel = if (result == LevelResult.WIN) {
            levelNumber + 1
        } else {
            levelNumber
        }
        
        return current.copy(
            lives = newLives,
            currentLevel = nextLevel,
            completedLevels = newCompleted,
            levelScores = newScores
        )
    }
    
    fun createInitialCampaignState(): CampaignState = CampaignState()
    
    fun getLevelInfo(levelNumber: Int): LevelInfo {
        return LevelInfo.all().first { it.number == levelNumber }
    }
    
    fun evaluateVanishingBoard(
        board: List<CellState>,
        player: Player,
        index: Int,
        levelType: LevelType,
        moveHistory: List<Int> = emptyList()
    ): CampaignEngineResult? {
        println("DEBUG evaluateVanishingBoard: player=$player, index=$index, levelType=$levelType")
        println("DEBUG board: $board")
        println("DEBUG moveHistory: $moveHistory")
        // Для классического уровня 1 механика FIFO не применяется
        if (levelType == LevelType.CLASSIC_3X3) {
            return GameRules.applyMove(board, index, player)?.let { CampaignEngineResult(it, null) }
        }
        
        // Для исчезающих уровней применяем механику FIFO при необходимости
        if (levelType !in listOf(
            LevelType.VANISHING_3X3,
            LevelType.VANISHING_5X5,
            LevelType.VANISHING_9X9
        )) {
            return GameRules.applyMove(board, index, player)?.let { CampaignEngineResult(it, null) }
        }
        
        // Убираем привязку к номерам уровней, используем только LevelType
        val levelInfo = LevelInfo.all().first { it.type == levelType }
        val maxFigures = levelInfo.maxFigures ?: return null
        
        // Проверяем, что клетка не занята
        if (board[index] != CellState.EMPTY) {
            println("DEBUG Cell $index is not empty: ${board[index]}")
            return null
        }
        
        // Создаем копию доски и ставим новую фигуру
        val boardCopy = board.toMutableList()
        boardCopy[index] = CellState.fromPlayer(player)
        val playerFigures = boardCopy.withIndex().filter { it.value == CellState.fromPlayer(player) }
        var removedFigureIndex: Int? = null
        if (playerFigures.size > maxFigures) {
            val validHistory = moveHistory.filter { it in boardCopy.indices && boardCopy[it] == CellState.fromPlayer(player) }
            if (validHistory.isNotEmpty()) {
                val vanishingIndex = validHistory.first()
                boardCopy[vanishingIndex] = CellState.EMPTY
                removedFigureIndex = vanishingIndex
                println("DEBUG Removed figure at index $vanishingIndex (FIFO from move history)")
            } else {
                val currentPlayerFigures = boardCopy.withIndex()
                    .filter { it.value == CellState.fromPlayer(player) && it.index != index }
                    .map { it.index }
                    .sorted()
                if (currentPlayerFigures.isNotEmpty()) {
                    val vanishingIndex = currentPlayerFigures.first()
                    boardCopy[vanishingIndex] = CellState.EMPTY
                    removedFigureIndex = vanishingIndex
                    println("DEBUG Removed figure at index $vanishingIndex (FIFO from current figures)")
                }
            }
        }

        val result = CampaignEngineResult(boardCopy, removedFigureIndex)
        // AC-01: победа засчитывается только после проверки ограничения фигур
        if (removedFigureIndex != null && !boardCopy.any { it == CellState.fromPlayer(player) }) {
            return null
        }
        return result
    }
    
    private fun List<CellState>.applyMove(index: Int, player: Player): List<CellState>? {
        if (index !in indices) return null
        if (this[index] != CellState.EMPTY) return null
        
        return toMutableList().also { it[index] = CellState.fromPlayer(player) }
    }
}