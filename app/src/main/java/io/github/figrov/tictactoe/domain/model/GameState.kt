package io.github.figrov.tictactoe.domain.model

data class GameState(
    val board: List<CellState> = List(9) { CellState.EMPTY },
    val status: GameStatus = GameStatus.Idle,
    val gameMode: GameMode? = null,
    val difficulty: Difficulty? = null,
    val isBoardLocked: Boolean = false
) {
    val isGameOver: Boolean
        get() = status is GameStatus.Win || status is GameStatus.Draw

    val winningLine: List<Int>?
        get() = (status as? GameStatus.Win)?.winningLine
}
