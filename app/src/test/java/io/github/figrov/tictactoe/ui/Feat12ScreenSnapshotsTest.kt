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
 * FEAT-12 (AC-POLISH-03/04, SPEC §7.4) — скриншот-тесты Portrait Release Polish v2.
 * FEAT-13 (SPEC §T3.1/§T4.1): домик резиденции УДАЛЁН с карты и из модалки рейтинга —
 * сцены карты рендерят чистую тропицу L1–L7, модалка показывает карьерную лестницу НИИ
 * ([UiTags.RATING_CAREER]). Ассерты ступеней переведены с houseTier на careerTier.
 * PNG с префиксом feat12_ копируются в docs/screens/ (фильтр updateDocsScreens).
 * Landscape-сцены — в Feat12LandscapeSnapshotsTest ниже.
 */
class Feat12ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    /** Карта-сага с заданным рейтингом (ступень карьеры = max(totalScore, bestCampaignScore)). */
    private fun mapState(rating: RatingStats, lives: Int = 3, currentLevel: Int = 3) = CampaignUiState(
        campaignState = CampaignState(
            lives = lives,
            currentLevel = currentLevel,
            completedLevels = (1 until currentLevel).toSet()
        ),
        rating = rating.copy(playerName = "Петрович"),
        soundEnabled = true
    )

    // ===== Кадр 1: карта Portrait — чистая тропица L1–L7 без домика (FEAT-13) =====

    @Test
    fun feat12_01_map_portrait() {
        val state = mapState(RatingStats())
        assertEquals(1, state.careerTier, "Score 0 → ступень 1 карьеры НИИ")
        assertEquals(
            io.github.figrov.tictactoe.domain.engine.CareerLadder.CAREER_TITLES.first().first(),
            state.careerTitleText,
            "Дефолтная должность ступени 1 (вариант 0)"
        )
        assertEquals("До повышения: 1500 очков", state.careerHintText)

        paparazzi.snapshot("feat12_01_map_portrait") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: карта Landscape (отдельный класс ниже — Feat12LandscapeSnapshotsTest) =====
    // Здесь только Portrait-сцены; feat12_02 снимается в landscape-классе.

    // ===== Кадр 3: ступень 1 карьеры — score 0 (дубль ракурса карты для регресса тропицы) =====

    @Test
    fun feat12_03_house_tier1() {
        val state = mapState(RatingStats(bestCampaignScore = 0))
        assertEquals(1, state.careerTier)

        paparazzi.snapshot("feat12_03_house_tier1") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: ступень 3 карьеры — score 3500 =====

    @Test
    fun feat12_04_house_tier3() {
        val state = mapState(RatingStats(levelBestScores = mapOf(1 to 3500)))
        assertEquals(3, state.careerTier, "3500 → ступень 3 карьеры НИИ")
        assertEquals("До повышения: 1500 очков", state.careerHintText, "5000 − 3500 = 1500")

        paparazzi.snapshot("feat12_04_house_tier3") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: ступень 6 карьеры — score 9000, высшая должность =====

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
        assertEquals(9000, state.careerScore)
        assertEquals(6, state.careerTier, "9000 → вершина карьеры НИИ")
        assertEquals(
            io.github.figrov.tictactoe.domain.engine.CareerLadder.TOP_TIER_HINT,
            state.careerHintText
        )

        paparazzi.snapshot("feat12_05_house_tier6") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 6: модалка рейтинга — карьерная лестница НИИ и хинт до следующей ступени =====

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
        ).copy(
            showRatingScreen = true,
            // FEAT-13: в боевом потоке должность роллается VM при открытии рейтинга —
            // сцена снимает согласованное состояние ступени 5 (careerTier — производная)
            careerTitleText = io.github.figrov.tictactoe.domain.engine.CareerLadder.titleFor(5, 2)
        )
        assertEquals(5, state.careerTier, "max(7300, 7300) → ступень 5 карьеры НИИ")
        assertEquals("До повышения: 1200 очков", state.careerHintText, "8500 − 7300 = 1200")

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
        assertEquals(3, state.careerTier, "3475 → ступень 3 карьеры НИИ (FEAT-13: домик убран)")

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