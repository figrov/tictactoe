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
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.GameScreen
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-09 — скриншот-тесты ключевых сцен (SPEC §3–§7, feat09_*).
 * PNG с префиксом feat09_ копируются в docs/screens/ (фильтр updateDocsScreens).
 * Landscape-сцены — в Feat09LandscapeSnapshotsTest ниже.
 */
class Feat09ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun board11(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(121) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    // ===== Кадр 1: карта-сага Portrait — crop-фон на весь экран, S-тропа, тумблер звука =====

    @Test
    fun feat09_mapPortrait() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 3, currentLevel = 3, completedLevels = setOf(1, 2)),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100),
                levelTimesSec = mapOf(1 to 95, 2 to 140),
                xWins = 2,
                oWins = 0,
                draws = 0
            ),
            soundEnabled = true
        )
        assertEquals("2/7", state.levelsProgress)
        assertEquals(2150, state.rating.totalScore)

        paparazzi.snapshot("feat09_01_map_portrait") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: Гомоку с крупными кнопками «−»/«+» (SPEC §5: feat09_03) =====

    @Test
    fun feat09_gomokuZoomButtons() {
        val board = board11(
            59 to CellState.X, 60 to CellState.X, 61 to CellState.X,
            37 to CellState.O, 49 to CellState.O, 81 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(7),
            campaignState = CampaignState(lives = 3, currentLevel = 7, completedLevels = setOf(1, 2, 3, 4, 5, 6)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            xMoves = listOf(59, 60, 61),
            oMoves = listOf(37, 49, 81),
            boardZoomPercent = 100,
            lastMoveIndex = 61,
            soundEnabled = true
        )

        paparazzi.snapshot("feat09_03_gomoku_zoom_buttons") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: LossDialog со сломанным кубком при 0 жизней (SPEC §4.2: feat09_05) =====

    @Test
    fun feat09_lossBrokenTrophyZeroLives() {
        // FEAT-13 §3: L4 — победа 4 в ряд. O: {5,6,7,8}
        val board = MutableList(25) { CellState.EMPTY }
        board[5] = CellState.O; board[6] = CellState.O; board[7] = CellState.O; board[8] = CellState.O
        board[0] = CellState.X; board[12] = CellState.X; board[14] = CellState.X
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.O, listOf(5, 6, 7, 8)),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(4),
            campaignState = CampaignState(lives = 0, currentLevel = 4, completedLevels = setOf(1, 2, 3)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325),
                losses = 1,
                xWins = 3,
                oWins = 1,
                draws = 0
            ),
            lossQuote = QuoteDatabase.quotes[3]
        )
        assertEquals(0, state.campaignState.lives, "Жизни кончились — «Игра провалена» (FEAT-13)")

        paparazzi.snapshot("feat09_05_loss_broken_trophy_zero_lives") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: экран рейтинга — новые баллы + LLM-фраза (SPEC §6.2/§6.3: feat09_06) =====

    @Test
    fun feat09_ratingScreenLlmQuote() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 3,
                currentLevel = 5,
                completedLevels = setOf(1, 2, 3, 4),
                levelScores = mapOf(
                    1 to io.github.figrov.tictactoe.domain.model.LevelResult.WIN,
                    2 to io.github.figrov.tictactoe.domain.model.LevelResult.WIN,
                    3 to io.github.figrov.tictactoe.domain.model.LevelResult.WIN,
                    4 to io.github.figrov.tictactoe.domain.model.LevelResult.DRAW
                )
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325, 4 to 1175),
                losses = 1,
                levelTimesSec = mapOf(1 to 95, 2 to 140, 3 to 160, 4 to 100),
                xWins = 3,
                oWins = 0,
                draws = 1
            ),
            showRatingScreen = true,
            ratingQuote = QuoteDatabase.quotes[12],
            soundEnabled = true
        )
        // 4650 − 150 = 4500 → 55%+ (SPEC §6.2: 4000–5500 → 60–70%)
        assertEquals(4500, state.rating.totalScore)
        assertEquals("Вы лучше 60% игроков", state.ratingPercentileText)

        paparazzi.snapshot("feat09_06_rating_screen_llm_quote") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}

/**
 * Landscape-сцены FEAT-09: карта-сага во весь экран (SPEC §3.1)
 * и LossDialog с разбитым сердцем, полностью помещающийся без скролла (SPEC §4.2).
 */
class Feat09LandscapeSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE)
    )

    // ===== Кадр 5: карта-сага Landscape — crop на весь экран, HUD не перекрывает узлы (feat09_02) =====

    @Test
    fun feat09_mapLandscape() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 4, currentLevel = 5, completedLevels = setOf(1, 2, 3, 4)),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325, 4 to 1175),
                levelTimesSec = mapOf(1 to 50, 2 to 88, 3 to 120, 4 to 100),
                xWins = 4,
                oWins = 0,
                draws = 0
            ),
            soundEnabled = true
        )
        assertEquals("4/7", state.levelsProgress)

        paparazzi.snapshot("feat09_02_map_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 6: LossDialog с разбитым сердцем в Landscape — кнопки видны без скролла (feat09_04) =====

    @Test
    fun feat09_lossBrokenHeartLandscape() {
        // FEAT-13 §3: L4 — победа 4 в ряд. O: {5,6,7,8}
        val board = MutableList(25) { CellState.EMPTY }
        board[5] = CellState.O; board[6] = CellState.O; board[7] = CellState.O; board[8] = CellState.O
        board[0] = CellState.X; board[12] = CellState.X; board[14] = CellState.X
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.O, listOf(5, 6, 7, 8)),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(4),
            campaignState = CampaignState(lives = 2, currentLevel = 4, completedLevels = setOf(1, 2, 3)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325),
                losses = 1,
                xWins = 3,
                oWins = 1,
                draws = 0
            ),
            lossQuote = QuoteDatabase.quotes[7]
        )
        assertTrue(state.campaignState.lives > 0, "Жизни остались — разбитое сердце")

        paparazzi.snapshot("feat09_04_loss_broken_heart_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}