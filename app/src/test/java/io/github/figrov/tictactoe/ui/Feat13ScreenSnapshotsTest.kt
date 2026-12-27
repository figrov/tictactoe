package io.github.figrov.tictactoe.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.CareerLadder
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
 * FEAT-13 (SPEC §5/§8, AC-MAP1/AC-DLG1..DLG3/AC-ZOOM1) — скриншот-тесты фичи:
 * чистая карта-сага без домика (Portrait/Landscape), модалка рейтинга с карьерной
 * лестницей НИИ, DrawDialog в стиле WinDialog (Portrait/Landscape), LossDialog
 * «Игра провалена» при lives == 0 и Гомоку при зуме 75% с гашеной панорамой.
 * PNG с префиксом feat13_ копируются в docs/screens/ (фильтр updateDocsScreens).
 */
class Feat13ScreenSnapshotsTest {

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

    // ===== Кадр 1: карта Portrait — тропица L1–L7 ЧИСТАЯ, домика нет (AC-MAP1) =====

    @Test
    fun feat13_01_map_portrait() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 4,
                currentLevel = 3,
                completedLevels = setOf(1, 2)
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100),
                playerName = "Петрович"
            ),
            soundEnabled = true
        )
        assertEquals(2, state.careerTier, "1050+1100 = 2150 → ступень 2 карьеры НИИ")

        paparazzi.snapshot("feat13_01_map_portrait") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: модалка рейтинга — карьерная лестница НИИ (RATING_CAREER) =====

    @Test
    fun feat13_02_rating_career() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 4,
                currentLevel = 4,
                completedLevels = setOf(1, 2, 3)
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325),
                playerName = "Петрович",
                bestCampaignScore = 3475
            ),
            showRatingScreen = true,
            ratingQuote = QuoteDatabase.quotes[15],
            // Боевой ролл VM при открытии рейтинга: ступень 3 (3475 ∈ 3000–4999), вариант 1
            // (careerTier — производная от careerScore, в состояние не пишется)
            careerTitleText = CareerLadder.titleFor(3, 1),
            soundEnabled = true
        )
        assertEquals(3, state.careerTier, "3475 → ступень 3 карьеры НИИ (3000–4999)")
        assertEquals("До повышения: 1525 очков", state.careerHintText, "5000 − 3475 = 1525")
        assertTrue(state.careerTitleText in CareerLadder.CAREER_TITLES[2])

        paparazzi.snapshot("feat13_02_rating_career") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: DrawDialog — стиль WinDialog, плашка «Жизни сохранены» (AC-DLG2) =====

    @Test
    fun feat13_03_draw_dialog() {
        // Заполненная 5×5 без четырёх в ряд — честная ничья (та же доска, что в Feat05)
        val row0 = listOf(CellState.X, CellState.O, CellState.X, CellState.O, CellState.X)
        val row1 = listOf(CellState.O, CellState.O, CellState.X, CellState.X, CellState.O)
        val row2 = listOf(CellState.X, CellState.X, CellState.O, CellState.O, CellState.X)
        val row3 = listOf(CellState.O, CellState.X, CellState.X, CellState.O, CellState.O)
        val row4 = listOf(CellState.X, CellState.X, CellState.X, CellState.O, CellState.X)
        val board = (row0 + row1 + row2 + row3 + row4).toList()
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Draw,
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(3),
            campaignState = CampaignState(lives = 3, currentLevel = 3, completedLevels = setOf(1, 2)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM,
            rating = RatingStats(levelBestScores = mapOf(1 to 1050, 2 to 1100), xWins = 2, draws = 1),
            soundEnabled = true
        )
        assertEquals(GameStatus.Draw, state.status)
        assertEquals(3, state.campaignState.lives, "Ничья — жизни сохранены (плашка DRAW_NEUTRAL_PLATE)")

        paparazzi.snapshot("feat13_03_draw_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: LossDialog при lives == 0 — «Игра провалена» (AC-DLG1) =====

    @Test
    fun feat13_04_loss_dialog_lives0() {
        // FEAT-13 §3: L4 — победа 4 в ряд. O: {5,6,7,8}, жизни кончились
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
            campaignState = CampaignState(lives = 0, currentLevel = 4, completedLevels = setOf(1, 2, 3)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325),
                losses = 3,
                xWins = 3,
                oWins = 3,
                playerName = "Петрович"
            ),
            lossQuote = QuoteDatabase.quotes[3],
            soundEnabled = true
        )
        assertEquals(0, state.campaignState.lives, "lives == 0 → заголовок «Игра провалена»")
        assertTrue(state.isLossScreen)

        paparazzi.snapshot("feat13_04_loss_dialog_lives0") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: Гомоку при зуме 75% — панорама гашена, контент центрирован (AC-ZOOM1) =====

    @Test
    fun feat13_05_gomoku_zoom_75() {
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
            // Старый pan «уехал» за старый contentSize — ре-кламп гасит его при 75%
            boardZoomPercent = 75,
            boardPanX = -200,
            boardPanY = -300,
            lastMoveIndex = 59,
            soundEnabled = true
        )
        assertEquals(75, state.boardZoomPercent)
        // Рендер-арифметика: 44×11×0.75 = 363dp < вьюпорт → контент центрирован, pan гашен
        val contentSize = 44f * 11 * 0.75f
        assertTrue(contentSize < 400f, "Контент 363dp меньше вьюпорта — поле видимо ЦЕЛИКОМ")
        assertEquals(0, clampBoardPanDp(-200, contentSize, 400f), "Pan гашен ре-клампом (T5.1)")

        paparazzi.snapshot("feat13_05_gomoku_zoom_75") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}

/**
 * FEAT-13 Landscape: чистая карта-сага без домика (feat13_map_landscape)
 * и DrawDialog, помещающийся без скролла (AC-DLG3).
 */
class Feat13LandscapeSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE)
    )

    private fun board5(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(25) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    // ===== Кадр 6: карта Landscape — тропица ЧИСТАЯ, узлы 40.dp без наложений =====

    @Test
    fun feat13_06_map_landscape() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 4,
                currentLevel = 4,
                completedLevels = setOf(1, 2, 3)
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325),
                playerName = "Петрович",
                bestCampaignScore = 3475
            ),
            soundEnabled = true
        )
        assertEquals(3, state.careerTier, "3475 → ступень 3 карьеры НИИ (домик убран — карта чистая)")

        paparazzi.snapshot("feat13_06_map_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 7: DrawDialog Landscape — помещается без скролла (AC-DLG3) =====

    @Test
    fun feat13_07_draw_dialog_landscape() {
        // Заполненная 3×3 без трёх в ряд (L1) — честная ничья на малом поле
        val board = MutableList(9) { CellState.EMPTY }.also {
            it[0] = CellState.X; it[1] = CellState.O; it[2] = CellState.X
            it[3] = CellState.X; it[4] = CellState.O; it[5] = CellState.O
            it[6] = CellState.O; it[7] = CellState.X; it[8] = CellState.X
        }
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Draw,
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(1),
            campaignState = CampaignState(lives = 3, currentLevel = 2, completedLevels = setOf(1)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.EASY,
            rating = RatingStats(levelBestScores = mapOf(1 to 1050), xWins = 1, draws = 1),
            soundEnabled = true
        )
        assertEquals(GameStatus.Draw, state.status)

        paparazzi.snapshot("feat13_07_draw_dialog_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}