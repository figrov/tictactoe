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
 * FEAT-10 (SPEC §2, §3, §5) — скриншот-тесты Portrait: карта-сага с узлами на тропинке,
 * HUD с кнопкой звука 48.dp, LossDialog lives=0 (одна кнопка), WinDialog («+1» белый),
 * рейтинг (имя + честный 0%) и диалог «Как тебя зовут?».
 * PNG с префиксом feat10_ копируются в docs/screens/ (фильтр updateDocsScreens).
 * Landscape-сцены — в Feat10LandscapeSnapshotsTest ниже.
 */
class Feat10ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    // ===== Кадр 1: карта-сага Portrait — узлы L1–L7 строго на тропинке (SPEC §2.1) =====

    @Test
    fun feat10_mapPortraitNodesOnPath() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 3, currentLevel = 3, completedLevels = setOf(1, 2)),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100),
                levelTimesSec = mapOf(1 to 95, 2 to 140),
                xWins = 2,
                playerName = "Петрович",
                bestCampaignScore = 4200,
                campaignHistory = listOf(4200)
            ),
            soundEnabled = true
        )
        assertEquals("2/7", state.levelsProgress)

        paparazzi.snapshot("feat10_01_map_portrait_nodes_on_path") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: игровой HUD — кнопка звука requiredSize 48.dp, levelInfo weight(1f) (SPEC §5.1) =====

    @Test
    fun feat10_gameHudSoundButton48() {
        val board = MutableList(25) { CellState.EMPTY }
        board[12] = CellState.X
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(3),
            campaignState = CampaignState(lives = 3, currentLevel = 3, completedLevels = setOf(1, 2)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            xMoves = listOf(12),
            levelElapsedSec = 42,
            soundEnabled = true
        )

        paparazzi.snapshot("feat10_02_game_hud_sound_button") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: LossDialog lives=0 — ОДНА широкая «На карту», без серого Box (SPEC §5.2) =====

    @Test
    fun feat10_lossZeroLivesSingleButton() {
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
                losses = 3,
                xWins = 3,
                oWins = 3,
                playerName = "Петрович",
                bestCampaignScore = 3475,
                campaignHistory = listOf(3475, -450)
            ),
            lossQuote = QuoteDatabase.quotes[3]
        )
        assertEquals(0, state.campaignState.lives, "Жизни кончились — одна кнопка «На карту»")

        paparazzi.snapshot("feat10_03_loss_zero_lives_single_button") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: WinDialog — «+1» белый на плашке, сердце #FF5252 (SPEC §5.2) =====

    @Test
    fun feat10_winDialogWhitePlusOne() {
        val board = MutableList(9) { CellState.EMPTY }
        board[0] = CellState.X; board[1] = CellState.X; board[2] = CellState.X
        board[4] = CellState.O; board[7] = CellState.O
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.X, listOf(0, 1, 2)),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(1),
            campaignState = CampaignState(lives = 3, currentLevel = 2, completedLevels = setOf(1)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.EASY,
            rating = RatingStats(levelBestScores = mapOf(1 to 1050), xWins = 1),
            soundEnabled = true
        )

        paparazzi.snapshot("feat10_04_win_dialog_white_plus_one") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: рейтинг — «Рейтинг: [Имя]», честный 0% + хинт, рекорд и серии (SPEC §3) =====

    @Test
    fun feat10_ratingScreenNameHonestZero() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 3, currentLevel = 1),
            rating = RatingStats(playerName = "Петрович"),
            showRatingScreen = true,
            soundEnabled = true
        )
        // AC-01 (FEAT-10): честный 0 — НИКАКОГО «Вы лучше 5%»
        assertEquals("0%", state.ratingPercentileText)
        assertEquals("Сыграй первую партию, чтобы попасть в рейтинг", state.ratingHonestHint)
        assertEquals("Рейтинг: Петрович", state.ratingTitleText)

        paparazzi.snapshot("feat10_05_rating_name_honest_zero") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 6: диалог «Как тебя зовут?» (SPEC §3.1) =====

    @Test
    fun feat10_playerNameDialog() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 3, currentLevel = 1),
            showNameDialog = true,
            soundEnabled = true
        )

        paparazzi.snapshot("feat10_06_player_name_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}

/**
 * Landscape-сцены FEAT-10: карта с узлами 44.dp вдоль тропинки (SPEC §2.2),
 * компактный HUD, LossDialog/WinDialog/рейтинг без обрезки.
 */
class Feat10LandscapeSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE)
    )

    // ===== Кадр 7: карта Landscape — узлы 44.dp на всю ширину окна, без наложений =====

    @Test
    fun feat10_mapLandscapeNodesSpread() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 3, currentLevel = 4, completedLevels = setOf(1, 2, 3)),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325),
                levelTimesSec = mapOf(1 to 95, 2 to 140, 3 to 160),
                xWins = 3,
                playerName = "Петрович",
                bestCampaignScore = 3475
            ),
            soundEnabled = true
        )
        assertEquals("3/7", state.levelsProgress)

        paparazzi.snapshot("feat10_07_map_landscape_nodes_spread") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 8: игровой HUD Landscape — краткий формат «Ур. N • Краткое название» =====

    @Test
    fun feat10_gameHudLandscapeCompact() {
        val board = MutableList(25) { CellState.EMPTY }
        board[12] = CellState.X
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(3),
            campaignState = CampaignState(lives = 3, currentLevel = 3, completedLevels = setOf(1, 2)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            xMoves = listOf(12),
            levelElapsedSec = 42,
            soundEnabled = true
        )
        assertEquals("Ур. 3 • Среднее", state.levelInfoShortText, "Краткий формат HUD (SPEC §5.1)")

        paparazzi.snapshot("feat10_08_game_hud_landscape_compact") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 9: LossDialog lives=0 Landscape — одна кнопка, без скролла =====

    @Test
    fun feat10_lossZeroLivesLandscape() {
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
                losses = 3,
                playerName = "Петрович"
            ),
            lossQuote = QuoteDatabase.quotes[3]
        )

        paparazzi.snapshot("feat10_09_loss_zero_lives_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 10: WinDialog Landscape — «+1» белый =====

    @Test
    fun feat10_winDialogLandscape() {
        val board = MutableList(9) { CellState.EMPTY }
        board[0] = CellState.X; board[1] = CellState.X; board[2] = CellState.X
        board[4] = CellState.O; board[7] = CellState.O
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.X, listOf(0, 1, 2)),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(1),
            campaignState = CampaignState(lives = 3, currentLevel = 2, completedLevels = setOf(1)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.EASY,
            rating = RatingStats(levelBestScores = mapOf(1 to 1050), xWins = 1),
            soundEnabled = true
        )

        paparazzi.snapshot("feat10_10_win_dialog_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 11: рейтинг Landscape — имя, рекорд, история серий, строки 13.sp =====

    @Test
    fun feat10_ratingLandscape() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 4,
                currentLevel = 5,
                completedLevels = setOf(1, 2, 3, 4),
                levelScores = mapOf(
                    1 to LevelResult.WIN, 2 to LevelResult.WIN,
                    3 to LevelResult.WIN, 4 to LevelResult.DRAW
                )
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325, 4 to 1175),
                levelTimesSec = mapOf(1 to 95, 2 to 140, 3 to 160, 4 to 100),
                xWins = 3,
                oWins = 0,
                draws = 1,
                playerName = "Петрович",
                bestCampaignScore = 9050,
                campaignHistory = listOf(9050, 4200, 3100)
            ),
            showRatingScreen = true,
            ratingQuote = QuoteDatabase.quotes[12],
            soundEnabled = true
        )
        assertEquals(4650, state.rating.totalScore)
        // FEAT-13 (SPEC §T4.1): блок «История серий» удалён из модалки — данные серии живут
        // в RatingStats.campaignHistory (персистентность FEAT-10 не тронута)
        assertEquals(listOf(9050, 4200, 3100), state.rating.campaignHistory, "История серий в модели рейтинга")

        paparazzi.snapshot("feat10_11_rating_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}