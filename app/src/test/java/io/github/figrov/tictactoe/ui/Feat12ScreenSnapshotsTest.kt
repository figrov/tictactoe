package io.github.figrov.tictactoe.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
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
 * FEAT-12 (AC-POLISH-03/04, SPEC §7.4) — скриншот-тесты Portrait Release Polish v2:
 * карта-сага с домом резиденции и подписью ранга, три ступени дома (0/3500/9000),
 * модалка рейтинга с резиденцией и доска после закрытия LossDialog с линией бота.
 * PNG с префиксом feat12_ копируются в docs/screens/ (фильтр updateDocsScreens).
 * Landscape-сцены — в Feat12LandscapeSnapshotsTest ниже.
 */
class Feat12ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    /** Карта-сага с заданным рейтингом (ступень дома = max(totalScore, bestCampaignScore)). */
    private fun mapState(rating: RatingStats, lives: Int = 3, currentLevel: Int = 3) = CampaignUiState(
        campaignState = CampaignState(
            lives = lives,
            currentLevel = currentLevel,
            completedLevels = (1 until currentLevel).toSet()
        ),
        rating = rating.copy(playerName = "Петрович"),
        soundEnabled = true
    )

    // ===== Кадр 1: карта Portrait — дом резиденции (ступень 1) + подпись ранга =====

    @Test
    fun feat12_01_map_portrait() {
        val state = mapState(RatingStats())
        assertEquals(1, state.houseTier, "Score 0 → Шалаш новичка")
        assertEquals("Шалаш новичка", state.houseNameText)
        assertEquals("до следующей ступени: 1500 очков", state.nextTierHint)

        paparazzi.snapshot("feat12_01_map_portrait") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: карта Landscape (отдельный класс ниже — Feat12LandscapeSnapshotsTest) =====
    // Здесь только Portrait-сцены; feat12_02 снимается в landscape-классе.

    // ===== Кадр 3: ступень 1 дома — score 0 (дубль ракурса карты для регресса иконки) =====

    @Test
    fun feat12_03_house_tier1() {
        val state = mapState(RatingStats(bestCampaignScore = 0))
        assertEquals(1, state.houseTier)

        paparazzi.snapshot("feat12_03_house_tier1") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: ступень 3 дома — score 3500 «Особняк стратега» =====

    @Test
    fun feat12_04_house_tier3() {
        val state = mapState(RatingStats(levelBestScores = mapOf(1 to 3500)))
        assertEquals(3, state.houseTier, "3500 → Особняк стратега")
        assertEquals("Особняк стратега", state.houseNameText)
        assertEquals("до следующей ступени: 1500 очков", state.nextTierHint, "5000 − 3500 = 1500")

        paparazzi.snapshot("feat12_04_house_tier3") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: ступень 6 дома — score 9000 «Цитадель ИИ», высший ранг =====

    @Test
    fun feat12_05_house_tier6() {
        val state = mapState(
            RatingStats(
                bestCampaignScore = 9000,
                campaignHistory = listOf(9000)
            ),
            lives = 5,
            currentLevel = 7
        )
        assertEquals(9000, state.houseScore)
        assertEquals(6, state.houseTier, "9000 → Цитадель ИИ")
        assertEquals(io.github.figrov.tictactoe.presentation.CampaignUiState.HIGHEST_TIER_HINT, state.nextTierHint)

        paparazzi.snapshot("feat12_05_house_tier6") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 6: модалка рейтинга — резиденция, подпись и хинт до следующей ступени =====

    @Test
    fun feat12_06_rating_modal_house() {
        val state = mapState(
            RatingStats(
                levelBestScores = mapOf(1 to 4200, 2 to 3100),
                bestCampaignScore = 7300,
                campaignHistory = listOf(7300)
            ),
            lives = 4,
            currentLevel = 5
        ).copy(showRatingScreen = true)
        assertEquals(5, state.houseTier, "max(7300, 7300) → Королевский дворец")
        assertEquals("до следующей ступени: 1200 очков", state.nextTierHint, "8500 − 7300 = 1200")

        paparazzi.snapshot("feat12_06_rating_modal_house") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 7: доска после закрытия LossDialog — линия бота + «Заново»/«На карту» =====

    @Test
    fun feat12_07_board_after_loss() {
        val board = MutableList(9) { CellState.EMPTY }
        board[0] = CellState.O; board[1] = CellState.O; board[2] = CellState.O
        board[3] = CellState.X; board[4] = CellState.X
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.O, listOf(0, 1, 2)),
            playerSide = Player.X,
            gameMode = GameMode.PVE,
            difficulty = Difficulty.EASY,
            selectedLevel = CampaignEngine.getLevelInfo(1),
            campaignState = CampaignState(lives = 2, currentLevel = 1),
            xMoves = listOf(3, 4),
            oMoves = listOf(0, 1, 2),
            // AC-POLISH-02: диалог закрыт — чистая доска с линией бота и кнопки под полем
            isLossDialogDismissed = true,
            soundEnabled = true
        )
        assertTrue(state.isLossScreen)
        assertEquals("Поражение. Бот собрал линию.", state.statusText)
        assertEquals(2, state.campaignState.lives, "lives > 0 → «Заново» видна")

        paparazzi.snapshot("feat12_07_board_after_loss") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}

/**
 * FEAT-12 Landscape: карта с домом и узлами (feat12_02) и доска после закрытия
 * LossDialog с кнопками в правой колонке (feat12_08).
 */
class Feat12LandscapeSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE)
    )

    // ===== Кадр 2: карта Landscape — узлы на тропе, дом в конце, без наложений =====

    @Test
    fun feat12_02_map_landscape() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 3,
                currentLevel = 4,
                completedLevels = setOf(1, 2, 3)
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325),
                xWins = 3,
                playerName = "Петрович",
                bestCampaignScore = 3475,
                campaignHistory = listOf(3475)
            ),
            soundEnabled = true
        )
        assertEquals(3, state.houseTier, "3475 → Особняк стратега")

        paparazzi.snapshot("feat12_02_map_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 8: доска после поражения Landscape — кнопки в правой колонке =====

    @Test
    fun feat12_08_board_after_loss_landscape() {
        val board = MutableList(9) { CellState.EMPTY }
        board[0] = CellState.O; board[1] = CellState.O; board[2] = CellState.O
        board[3] = CellState.X; board[4] = CellState.X
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.O, listOf(0, 1, 2)),
            playerSide = Player.X,
            gameMode = GameMode.PVE,
            difficulty = Difficulty.EASY,
            selectedLevel = CampaignEngine.getLevelInfo(1),
            campaignState = CampaignState(lives = 0, currentLevel = 1),
            xMoves = listOf(3, 4),
            oMoves = listOf(0, 1, 2),
            // lives == 0: «Заново» НЕ показывается (AC-POLISH-02c), только «На карту»
            isLossDialogDismissed = true,
            soundEnabled = true
        )
        assertEquals(0, state.campaignState.lives, "lives == 0 → только «На карту»")

        paparazzi.snapshot("feat12_08_board_after_loss_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}