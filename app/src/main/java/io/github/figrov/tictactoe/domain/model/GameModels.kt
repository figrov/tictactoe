package io.github.figrov.tictactoe.domain.model

enum class LevelType {
    CLASSIC_3X3,
    VANISHING_3X3,
    MEDIUM_5X5,
    VANISHING_5X5,
    LARGE_9X9,
    VANISHING_9X9,
    GOMOKU
}

data class CampaignState(
    val lives: Int = 3,
    val currentLevel: Int = 1,
    val completedLevels: Set<Int> = emptySet(),
    val levelScores: Map<Int, LevelResult> = emptyMap()
) {
    val isGameOver: Boolean get() = lives <= 0
    val canPlayCurrent: Boolean get() = lives > 0 && currentLevel <= 7
    val maxCompleted: Int get() = completedLevels.maxOrNull() ?: 0
}

enum class LevelResult {
    WIN,
    DRAW,
    LOSS
}

data class LevelInfo(
    val number: Int,
    val type: LevelType,
    val name: String,
    val boardSize: Int,
    val winCondition: Int,
    val maxFigures: Int? = null,
    // AC-G5 (FEAT-07): прогрессия сложности из таблицы SPEC — L1 EASY, L2–L5 MEDIUM, L6–L7 UNBEATABLE
    val difficulty: Difficulty = Difficulty.MEDIUM
) {
    companion object {
        // AC-G5 (FEAT-07): прогрессия сложности из таблицы SPEC — L1 EASY, L2 MEDIUM.
        // FEAT-09 (SPEC §2.1): L3–L7 → UNBEATABLE (Threat Search на всех полях 5×5+)
        fun all(): List<LevelInfo> = listOf(
            LevelInfo(1, LevelType.CLASSIC_3X3, "Классика 3×3", 3, 3, difficulty = Difficulty.EASY),
            LevelInfo(2, LevelType.VANISHING_3X3, "Исчезающие фигуры 3×3", 3, 3, 3),
            LevelInfo(3, LevelType.MEDIUM_5X5, "Среднее поле 5×5", 5, 4, difficulty = Difficulty.UNBEATABLE),
            // FEAT-08 (SPEC §5.1): баланс L4 — maxFigures = 3. Петрович: winCondition понижен 4 → 3,
            // иначе уровень МАТЕМАТИЧЕСКИ не выигрываем (AC-04 Семёныча запрещает 4 фигуры на поле
            // одновременно, а победа «4 в ряд» требует ровно их) — кампания зацикливалась на ничьих.
            LevelInfo(4, LevelType.VANISHING_5X5, "Исчезающие фигуры 5×5", 5, 3, 3, Difficulty.UNBEATABLE),
            LevelInfo(5, LevelType.LARGE_9X9, "Большое поле 9×9", 9, 5, difficulty = Difficulty.UNBEATABLE),
            LevelInfo(6, LevelType.VANISHING_9X9, "Исчезающие фигуры 9×9", 9, 5, 5, Difficulty.UNBEATABLE),
            LevelInfo(7, LevelType.GOMOKU, "Бесконечное поле (Гомоку)", 11, 5, null, Difficulty.UNBEATABLE)
        )
    }
}

enum class GameMode {
    PVP,
    PVE
}

enum class Difficulty {
    EASY,
    MEDIUM,
    UNBEATABLE;
    
    val displayName: String get() = when (this) {
        EASY -> "Лёгкий"
        MEDIUM -> "Средний"
        UNBEATABLE -> "Непобедимый"
    }
}

enum class Player {
    X, O;
    
    fun opponent(): Player = if (this == X) O else X
    
    val displayName: String get() = name
}

enum class CellState {
    EMPTY, X, O;
    
    companion object {
        fun fromPlayer(player: Player): CellState = when (player) {
            Player.X -> X
            Player.O -> O
        }
    }
    
    fun toPlayer(): Player = when (this) {
        X -> Player.X
        O -> Player.O
        EMPTY -> error("Empty cell cannot be converted to player")
    }
}

sealed class GameStatus {
    object Idle : GameStatus()
    data class Playing(val currentPlayer: Player) : GameStatus()
    data class Win(val winner: Player, val winningLine: List<Int>) : GameStatus()
    object Draw : GameStatus()
}