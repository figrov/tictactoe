package com.example.game.presentation

import com.example.game.domain.model.CampaignState
import com.example.game.domain.model.LevelInfo
import com.example.game.domain.model.LevelResult
import com.example.game.domain.model.Player
import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.LevelType
import com.example.game.domain.engine.CampaignEngine

sealed class UiIntent {
    data class SelectMode(val mode: GameMode) : UiIntent()
    data class SelectDifficulty(val difficulty: Difficulty) : UiIntent()
    data class SelectSide(val side: Player) : UiIntent()
    data class CellClicked(val index: Int) : UiIntent()
    object NewGame : UiIntent()
    object Rematch : UiIntent()
    object BackToMenu : UiIntent()
    object BackToModeSelection : UiIntent()
    object StartCampaign : UiIntent()
    object PlayCurrentLevel : UiIntent()
    object BackToCampaignMap : UiIntent()
    object ResetCampaign : UiIntent()
    
    // Campaign-specific intents
    object CampaignPlayCurrent : UiIntent()
    object CampaignBackToMap : UiIntent()
    data class CampaignLevelSelect(val levelNumber: Int) : UiIntent()
}

enum class GameScreen {
    CampaignMap,
    ModeSelection,
    DifficultySelection,
    SideSelection,
    GameBoard
}

data class CampaignUiState(
    val campaignState: CampaignState = CampaignEngine.createInitialCampaignState(),
    val board: List<CellState> = List(9) { CellState.EMPTY },
    val status: GameStatus = GameStatus.Idle,
    val gameMode: GameMode? = null,
    val difficulty: Difficulty? = null,
    val isBoardLocked: Boolean = false,
    val playerSide: Player = Player.X,
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0,
    val currentScreen: GameScreen = GameScreen.CampaignMap,
    val selectedLevel: LevelInfo? = null,
    val xMoves: List<Int> = emptyList(),
    val oMoves: List<Int> = emptyList()
) {
    val isGameActive: Boolean get() = status is GameStatus.Playing
    val isGameOver: Boolean get() = status is GameStatus.Win || status is GameStatus.Draw
    val isBotThinking: Boolean get() = isGameActive && gameMode == GameMode.PVE && isBoardLocked
    val botPlayer: Player get() = if (playerSide == Player.X) Player.O else Player.X
    
    /**
     * AC-04: Индекс старейшей фигуры игрока для пульсации (VANISHING уровни).
     */
    val vanishingOldestFigureIndex: Int? get() {
        val levelType = selectedLevel?.type ?: return null
        if (levelType !in listOf(LevelType.VANISHING_3X3, LevelType.VANISHING_5X5, LevelType.VANISHING_9X9)) return null
        val maxFigures = selectedLevel?.maxFigures ?: return null
        
        val currentPlayerHistory = when ((status as? GameStatus.Playing)?.currentPlayer) {
            Player.X -> xMoves
            Player.O -> oMoves
            else -> emptyList()
        }
        
        val figuresOnBoard = if ((status as? GameStatus.Playing)?.currentPlayer == Player.X) {
            board.count { it == CellState.X }
        } else {
            board.count { it == CellState.O }
        }
        
        return if (figuresOnBoard == maxFigures && (status is GameStatus.Playing)) {
            currentPlayerHistory.firstOrNull()
        } else null
    }
    
    val statusText: String get() = when (status) {
        GameStatus.Idle -> "Выберите режим игры"
        is GameStatus.Playing -> "Ход: ${status.currentPlayer.name}"
        is GameStatus.Win -> "Победил ${status.winner.name}!"
        GameStatus.Draw -> "Ничья!"
    }
    val difficultyText: String? get() = difficulty?.let { "Сложность: ${it.displayName}" }
    
    val showModeSelection: Boolean get() = currentScreen == GameScreen.ModeSelection
    val showDifficultySelection: Boolean get() = currentScreen == GameScreen.DifficultySelection
    val showSideSelection: Boolean get() = currentScreen == GameScreen.SideSelection
    val showCampaignMap: Boolean get() = currentScreen == GameScreen.CampaignMap
    
    val heartsCount: String get() = campaignState.lives.toString()
    val levelsProgress: String get() = "${campaignState.completedLevels.size}/7"
    // AC-05: bейдж «-1 ❤️» ТОЛЬКО на GameBoard и при проигрыше игрока
    val livesLostBadge: String? get() =
        if (currentScreen == GameScreen.GameBoard && status is GameStatus.Win && status.winner != playerSide) "-1 ❤️" else null
    val levelInfoText: String get() = selectedLevel?.let { "Ур. ${it.number} • ${it.name}" } ?: "Ур. 1 • Классика 3×3"
}