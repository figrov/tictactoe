package io.github.figrov.tictactoe.presentation

import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.LevelInfo

data class GameUiState(
    val board: List<CellState> = List(9) { CellState.EMPTY },
    val status: GameStatus = GameStatus.Idle,
    val gameMode: GameMode? = null,
    val difficulty: Difficulty? = null,
    val isBoardLocked: Boolean = false,
    val playerSide: Player = Player.X,
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0,
    val campaignState: CampaignState? = null,
    val currentLevel: LevelInfo? = null
) {
    val botPlayer: Player get() = playerSide.opponent()
    val isBotThinking: Boolean
        get() = gameMode == GameMode.PVE && isBoardLocked && status is GameStatus.Playing

    val showModeSelection: Boolean get() = gameMode == null
    val showDifficultySelection: Boolean get() = gameMode == GameMode.PVE && difficulty == null
    val showSideSelection: Boolean
        get() = gameMode == GameMode.PVE && difficulty != null && status == GameStatus.Idle
    val isGameActive: Boolean
        get() = gameMode == GameMode.PVP || (gameMode == GameMode.PVE && difficulty != null && status != GameStatus.Idle)
    val isGameOver: Boolean get() = status is GameStatus.Win || status is GameStatus.Draw

    val statusText: String
        get() = when (val s = status) {
            GameStatus.Idle -> when {
                showSideSelection -> "Выберите сторону"
                showDifficultySelection -> "Выберите сложность"
                else -> if (campaignState != null) "Кампания" else "Выберите режим игры"
            }
            is GameStatus.Playing -> if (isBotThinking) "Бот думает…" else "Ход: ${s.currentPlayer.name}"
            is GameStatus.Win -> "Победил ${s.winner.name}!"
            GameStatus.Draw -> "Ничья!"
        }

    val difficultyText: String?
        get() = when (difficulty) {
            Difficulty.EASY -> "Сложность: Лёгкий"
            Difficulty.MEDIUM -> "Сложность: Средний"
            Difficulty.UNBEATABLE -> "Сложность: Непобедимый"
            null -> null
        }

    val winningLine: List<Int>? get() = (status as? GameStatus.Win)?.winningLine
    
    val showCampaignMap: Boolean get() = campaignState != null
    val showGameBoard: Boolean get() = !showCampaignMap && !showModeSelection && !showDifficultySelection && !showSideSelection
}
