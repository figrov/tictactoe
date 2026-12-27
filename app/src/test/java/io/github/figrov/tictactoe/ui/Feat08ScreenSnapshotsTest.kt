package io.github.figrov.tictactoe.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.QuoteDatabase
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelResult
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.GameScreen
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-08 — скриншот-тесты ключевых сцен (SPEC §4, feat08_*).
 * PNG с префиксом feat08_ копируются в docs/screens/ (фильтр updateDocsScreens).
 * Portrait-сцены; Landscape-сцены — в Feat08LandscapeSnapshotsTest ниже.
 */
class Feat08ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun board5(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(25) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun board11(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(121) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    // ===== Кадр 1: карта-сага с кнопкой «Рейтинг» в HUD (SPEC §4.1: feat08_01) =====

    @Test
    fun feat08_mapRatingButton() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 4, currentLevel = 2, completedLevels = setOf(1)),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100),
                levelTimesSec = mapOf(1 to 95),
                xWins = 1,
                oWins = 0,
                draws = 0
            )
        )
        assertEquals("1/7", state.levelsProgress)

        paparazzi.snapshot("feat08_01_map_rating_button") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: модалка рейтинга — счёт, процентиль, уровни 1–7, W/L/D, цитата (feat08_02) =====

    @Test
    fun feat08_ratingModal() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 4,
                currentLevel = 3,
                completedLevels = setOf(1, 2),
                levelScores = mapOf(1 to LevelResult.WIN, 2 to LevelResult.DRAW)
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1100),
                levelTimesSec = mapOf(1 to 95, 2 to 140),
                xWins = 1,
                oWins = 0,
                draws = 1
            ),
            showRatingScreen = true,
            ratingQuote = QuoteDatabase.quotes[15]
        )
        // FEAT-09 (SPEC §6.2): 3250 очков → ~50%
        assertEquals("Вы лучше 50% игроков", state.ratingPercentileText)

        paparazzi.snapshot("feat08_02_rating_modal") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: финальный экран с золотым кубком при победе L7 7/7 (SPEC §4.2: feat08_03) =====

    @Test
    fun feat08_finalScreenGoldTrophy() {
        val board = board11(
            58 to CellState.X, 59 to CellState.X, 60 to CellState.X, 61 to CellState.X, 62 to CellState.X,
            37 to CellState.O, 49 to CellState.O, 81 to CellState.O
        )
        val winLine = listOf(58, 59, 60, 61, 62)
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.X, winLine),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(7),
            campaignState = CampaignState(
                lives = 5,
                currentLevel = 8,
                completedLevels = setOf(1, 2, 3, 4, 5, 6, 7)
            ),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325, 4 to 1325, 5 to 1475, 6 to 1550, 7 to 2900),
                levelTimesSec = mapOf(1 to 40, 7 to 280),
                xWins = 6,
                oWins = 1,
                draws = 0
            ),
            finalQuote = QuoteDatabase.quotes[55]
        )
        assertTrue(state.isFinalVictory, "L7 (7/7) — финальный экран")
        // FEAT-09: идеальная кампания 10725 → 99.8%
        assertEquals("Вы лучше 99.8% игроков", state.ratingPercentileText)

        paparazzi.snapshot("feat08_03_final_screen_gold_trophy") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: LossDialog со сломанным деревянным кубком (SPEC §4.2: feat08_04) =====

    @Test
    fun feat08_lossDialogBrokenTrophy() {
        // FEAT-13 §3: L4 — лимит 5, победа 4 в ряд. O: {5,6,7,8} — четвёрка (победа бота)
        val board = board5(
            5 to CellState.O, 6 to CellState.O, 7 to CellState.O, 8 to CellState.O,
            0 to CellState.X, 12 to CellState.X, 14 to CellState.X
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.O, listOf(5, 6, 7, 8)),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(4),
            campaignState = CampaignState(lives = 2, currentLevel = 4, completedLevels = setOf(1, 2, 3)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM,
            rating = RatingStats(levelBestScores = mapOf(1 to 1300, 2 to 1200), xWins = 3, oWins = 1, draws = 0),
            lossQuote = QuoteDatabase.quotes[4]
        )
        // FEAT-09 (SPEC §6.2): 2500 очков → ровно 45%
        assertEquals("Вы лучше 45% игроков", state.ratingPercentileText)

        paparazzi.snapshot("feat08_04_loss_dialog_broken_trophy") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: L4 — «Фигур на поле: 5 / 5» + предупреждение об исчезновении (FEAT-13 §3: feat08_05) =====

    @Test
    fun feat08_vanishingL4Counter() {
        // FEAT-13: L4 VANISHING_5X5 — winCondition = 4, maxFigures = 5 (winCondition + 1).
        // X: {0,1,10,15,20} — ровно 5 фигур (лимит), O: {5,13,14}
        val board = board5(
            0 to CellState.X, 1 to CellState.X, 10 to CellState.X,
            15 to CellState.X, 20 to CellState.X,
            5 to CellState.O, 13 to CellState.O, 14 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(4),
            campaignState = CampaignState(lives = 3, currentLevel = 4, completedLevels = setOf(1, 2, 3)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM,
            xMoves = listOf(0, 1, 10, 15, 20),
            oMoves = listOf(5, 13, 14),
            levelElapsedSec = 75
        )
        assertEquals(5, state.figuresLimit, "FEAT-13 §3: лимит L4 = 5 (winCondition + 1)")
        assertEquals(5, state.playerFiguresOnBoard)
        assertTrue(state.showFiguresCounter, "HUD-индикатор фигур на VANISHING-уровнях")
        assertTrue(state.showVanishingWarning, "Лимит достигнут — предупреждение об исчезновении")
        assertEquals(0, state.vanishingOldestFigureIndex)
        assertEquals("1:15", state.timerText, "Секундомер уровня в HUD")

        paparazzi.snapshot("feat08_05_vanishing_l4_counter") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 6: Гомоку с зум-контролами 125% и камерой к последнему ходу (SPEC §5.2: feat08_06) =====

    @Test
    fun feat08_gomokuZoomControls() {
        val board = board11(
            58 to CellState.X, 59 to CellState.X, 60 to CellState.X,
            37 to CellState.O, 49 to CellState.O, 81 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(7),
            campaignState = CampaignState(lives = 5, currentLevel = 7, completedLevels = setOf(1, 2, 3, 4, 5, 6)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            xMoves = listOf(58, 59, 60),
            oMoves = listOf(37, 49, 81),
            boardZoomPercent = 125,
            lastMoveIndex = 59,
            boardPanX = -30,
            boardPanY = -60
        )
        assertEquals(125, state.boardZoomPercent)
        assertEquals(59, state.lastMoveIndex, "Камера «Центр» наводится на последний ход")

        paparazzi.snapshot("feat08_06_gomoku_zoom_controls") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}

/**
 * Landscape-сцены FEAT-08: карта-сага с кнопкой «Играть» в правой колонке (AC-06)
 * и игровой экран Гомоку с зум-контролами в правой колонке (SPEC §5.3).
 */
class Feat08LandscapeSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE)
    )

    private fun board11(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(121) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    // ===== Кадр 7: Landscape карта-сага — «Играть» в правой колонке, узел L1 не перекрыт (AC-06: feat08_07) =====

    @Test
    fun feat08_mapLandscapePlayRight() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 4, currentLevel = 3, completedLevels = setOf(1, 2)),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100),
                levelTimesSec = mapOf(1 to 50, 2 to 88),
                xWins = 2,
                oWins = 0,
                draws = 0
            )
        )
        assertEquals("2/7", state.levelsProgress)

        paparazzi.snapshot("feat08_07_map_landscape_play_right") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 8: Landscape игровой экран — Гомоку слева, HUD и зум-контролы справа (feat08_08) =====

    @Test
    fun feat08_landscapeGameBoard() {
        val board = board11(
            58 to CellState.X, 59 to CellState.X,
            37 to CellState.O, 49 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(7),
            campaignState = CampaignState(
                lives = 5,
                currentLevel = 7,
                completedLevels = setOf(1, 2, 3, 4, 5, 6)
            ),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            xMoves = listOf(58, 59),
            oMoves = listOf(37, 49),
            boardZoomPercent = 100,
            lastMoveIndex = 59
        )
        assertEquals(11, state.boardSide)

        paparazzi.snapshot("feat08_08_landscape_game_board") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}