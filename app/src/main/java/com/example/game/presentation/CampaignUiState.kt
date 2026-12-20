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

    // AC-G3 (FEAT-07): абсолютный offset панорамы поля 11×11+ в dp (панорамирование drag-жестом)
    data class BoardPan(val xDp: Int, val yDp: Int) : UiIntent()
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
    val oMoves: List<Int> = emptyList(),
    // AC-F5 (FEAT-06-FIX): индекс клетки, с которой только что исчезла фигура (fade-out 300 мс)
    val vanishFlashCellIndex: Int? = null,
    // AC-G3 (FEAT-07): offset панорамы поля 11×11+ в dp (реставрируется после поворота)
    val boardPanX: Int = 0,
    val boardPanY: Int = 0
) {
    val isGameActive: Boolean get() = status is GameStatus.Playing
    val isGameOver: Boolean get() = status is GameStatus.Win || status is GameStatus.Draw
    val isBotThinking: Boolean get() = isGameActive && gameMode == GameMode.PVE && isBoardLocked
    val botPlayer: Player get() = if (playerSide == Player.X) Player.O else Player.X

    /**
     * Сторона текущего квадратного поля (3/5/9/11/15). После расширения Гомоку
     * 11×11 → 15×15 автоматически становится 15.
     */
    val boardSide: Int get() {
        val side = kotlin.math.sqrt(board.size.toDouble()).toInt()
        return if (side * side == board.size && side > 0) side else 3
    }

    /**
     * AC-04 / AC-F4: индекс старейшей фигуры игрока для пульсации (VANISHING уровни).
     * Возвращается ВСЕГДА, пока у текущего игрока набрано ровно [LevelInfo.maxFigures]
     * фигур на доске и его ход — не «в долю секунды до клика».
     * Индекс гарантированно указывает на фигуру, реально стоящую на доске
     * (устойчивость к рассинхрону истории после FIFO).
     */
    val vanishingOldestFigureIndex: Int? get() {
        val levelType = selectedLevel?.type ?: return null
        if (levelType !in listOf(LevelType.VANISHING_3X3, LevelType.VANISHING_5X5, LevelType.VANISHING_9X9)) return null
        val maxFigures = selectedLevel?.maxFigures ?: return null
        val currentPlayer = (status as? GameStatus.Playing)?.currentPlayer ?: return null

        val cell = CellState.fromPlayer(currentPlayer)
        val figuresOnBoard = board.count { it == cell }
        if (figuresOnBoard != maxFigures) return null

        val history = if (currentPlayer == Player.X) xMoves else oMoves
        return history.firstOrNull { it in board.indices && board[it] == cell }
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