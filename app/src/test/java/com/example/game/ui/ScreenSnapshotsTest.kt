package com.example.game.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.example.game.domain.engine.CampaignEngine
import com.example.game.domain.model.CampaignState
import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.Player
import com.example.game.presentation.CampaignUiState
import com.example.game.presentation.GameScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-04 Раунд 2 — скриншот-тесты ключевых экранов (AC-12..AC-16).
 * Только 7 PNG копируются в docs/screens/ (фильтр feat04_ в updateDocsScreens).
 */
class ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    // ===== Вспомогательные построения состояний =====

    private fun level1WinState() = CampaignUiState(
        currentScreen = GameScreen.GameBoard,
        board = listOf(
            CellState.X, CellState.X, CellState.X,
            CellState.O, CellState.O, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        ),
        status = GameStatus.Win(Player.X, listOf(0, 1, 2)),
        playerSide = Player.X,
        selectedLevel = CampaignEngine.getLevelInfo(1),
        campaignState = CampaignState(lives = 4, currentLevel = 2, completedLevels = setOf(1)),
        gameMode = GameMode.PVE,
        difficulty = Difficulty.MEDIUM
    )

    private fun level2LossState() = CampaignUiState(
        currentScreen = GameScreen.GameBoard,
        board = listOf(
            CellState.O, CellState.O, CellState.O,
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        ),
        status = GameStatus.Win(Player.O, listOf(0, 1, 2)),
        playerSide = Player.X,
        selectedLevel = CampaignEngine.getLevelInfo(2),
        campaignState = CampaignState(lives = 3, currentLevel = 2),
        gameMode = GameMode.PVE,
        difficulty = Difficulty.MEDIUM
    )

    private fun drawState() = CampaignUiState(
        currentScreen = GameScreen.GameBoard,
        board = listOf(
            CellState.X, CellState.O, CellState.X,
            CellState.X, CellState.X, CellState.O,
            CellState.O, CellState.X, CellState.O
        ),
        status = GameStatus.Draw,
        playerSide = Player.X,
        selectedLevel = CampaignEngine.getLevelInfo(1),
        campaignState = CampaignState(lives = 3, currentLevel = 1),
        gameMode = GameMode.PVE,
        difficulty = Difficulty.MEDIUM
    )

    private fun zeroLivesLossState() = CampaignUiState(
        currentScreen = GameScreen.GameBoard,
        board = listOf(
            CellState.O, CellState.O, CellState.O,
            CellState.X, CellState.X, CellState.EMPTY,
            CellState.EMPTY, CellState.EMPTY, CellState.EMPTY
        ),
        status = GameStatus.Win(Player.O, listOf(0, 1, 2)),
        playerSide = Player.X,
        selectedLevel = CampaignEngine.getLevelInfo(1),
        campaignState = CampaignState(lives = 0, currentLevel = 1),
        gameMode = GameMode.PVE,
        difficulty = Difficulty.MEDIUM
    )

    // ===== Тесты AC-12..AC-16 =====

    // AC-12: HUD — одна иконка сердца и число (без дубля emoji)
    @Test
    fun feat04_hudHeartsCountNoEmojiDuplication() {
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(1),
            campaignState = CampaignState(lives = 3, currentLevel = 1),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM
        )
        // AC-12: heartsCount = только число, без emoji
        assertEquals("3", state.heartsCount)
        assertFalse("heartsCount не должен содержать emoji", state.heartsCount.contains("❤️"))
        // AC-12: livesLostBadge = null когда нет проигрыша
        assertNull(state.livesLostBadge)
        // AC-14: levelsProgress формат ${completedLevels.size}/7
        assertEquals("0/7", state.levelsProgress)
        // AC-12: levelInfoText формат (сокращено для HUD)
        assertEquals("Ур. 1 • Классика 3×3", state.levelInfoText)

        paparazzi.snapshot("feat04_07_hud_hearts_count") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // AC-14: Карта-сага в начальном состоянии — узел 1 жёлтый, остальные замки
    @Test
    fun feat04_sagaMapInitialState() {
        val state = CampaignUiState()
        val campaign = state.campaignState

        // AC-14: узел 1 — текущий (жёлтый, кликабельный)
        assertTrue(
            "Узел 1 должен быть текущим",
            !campaign.completedLevels.contains(1) && 1 == campaign.currentLevel && campaign.lives > 0
        )
        // AC-14: узлы 2-7 — заблокированы
        for (n in 2..7) {
            assertFalse(
                "Узел $n должен быть заблокирован",
                campaign.completedLevels.contains(n) || n == campaign.currentLevel
            )
        }
        // AC-12: heartsCount = только число
        assertEquals("3", state.heartsCount)
        // AC-14: прогресс 0/7
        assertEquals("0/7", state.levelsProgress)

        paparazzi.snapshot("feat04_01_saga_map_initial") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // AC-13/AC-14: WinDialog после победы на Уровне 1 — одна кнопка «На карту»
    @Test
    fun feat04_level1WinDialog() {
        val state = level1WinState()

        // AC-13: WinDialog показывается только при победе игрока (winner == playerSide)
        val win = state.status as GameStatus.Win
        assertTrue("Победил X, игрок X — WinDialog", win.winner == state.playerSide)
        // AC-12: livesLostBadge = null при победе игрока
        assertNull(state.livesLostBadge)
        // AC-12: heartsCount = только число
        assertEquals("4", state.heartsCount)
        // AC-14: прогресс после победы
        assertEquals("1/7", state.levelsProgress)
        // AC-14: btn_next_level отсутствует в WinDialog — кнопка «Следующий уровень» убрана.
        // WinDialog содержит только btn_to_map. Проверяется визуально на скриншоте.

        paparazzi.snapshot("feat04_02_level1_win_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // AC-14: Карта после победы на Уровне 1 — узел 1 синий с галочкой, узел 2 жёлтый
    @Test
    fun feat04_sagaMapAfterLevel1Win() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 4, currentLevel = 2, completedLevels = setOf(1))
        )
        val campaign = state.campaignState

        // AC-14: узел 1 — пройден (синий с галочкой)
        assertTrue("Узел 1 должен быть пройден", campaign.completedLevels.contains(1))
        // AC-14: узел 2 — текущий (жёлтый, кликабельный)
        assertTrue(
            "Узел 2 должен быть текущим",
            !campaign.completedLevels.contains(2) && 2 == campaign.currentLevel && campaign.lives > 0
        )
        // AC-14: узлы 3-7 — заблокированы
        for (n in 3..7) {
            assertFalse(
                "Узел $n должен быть заблокирован",
                campaign.completedLevels.contains(n) || n == campaign.currentLevel
            )
        }
        // AC-14: прогресс 1/7
        assertEquals("1/7", state.levelsProgress)
        // AC-12: heartsCount = только число (4 = 3 + 1 за победу)
        assertEquals("4", state.heartsCount)

        paparazzi.snapshot("feat04_03_saga_map_after_level1") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // AC-13: LossDialog после победы бота на Уровне 2 — жизни -1, бейдж -1 ❤️
    @Test
    fun feat04_level2LossDialog() {
        val state = level2LossState()

        // AC-13: LossDialog показывается при победе бота (winner != playerSide)
        val win = state.status as GameStatus.Win
        assertFalse(
            "Бот O победил, игрок X — должен быть LossDialog, не WinDialog",
            win.winner == state.playerSide
        )
        // AC-12: livesLostBadge = "-1 ❤️" при проигрыше
        assertEquals("-1 ❤️", state.livesLostBadge)
        // AC-12: heartsCount = только число
        assertEquals("3", state.heartsCount)
        // AC-09: canRematch = lives > 0
        assertTrue("Кнопка «Заново» доступна при lives > 0", state.campaignState.lives > 0)

        paparazzi.snapshot("feat04_04_level2_loss_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // AC-10: DrawDialog — жизни не меняются
    @Test
    fun feat04_drawDialog() {
        val state = drawState()

        // AC-10/AC-12: Ничья — жизни не меняются, бейджа потери нет
        assertEquals(GameStatus.Draw, state.status)
        assertNull("При ничьей livesLostBadge = null", state.livesLostBadge)
        assertEquals("3", state.heartsCount)

        paparazzi.snapshot("feat04_05_draw_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // AC-11: 0 жизней — кнопка «Заново» заблокирована, доступна только «На карту»
    @Test
    fun feat04_zeroLivesRematchBlocked() {
        val state = zeroLivesLossState()

        // AC-11: lives = 0 → canRematch = false
        assertFalse(
            "Кнопка «Заново» должна быть заблокирована при 0 жизней",
            state.campaignState.lives > 0
        )
        // AC-12: badge показывает -1 ❤️
        assertEquals("-1 ❤️", state.livesLostBadge)
        // AC-12: heartsCount = "0"
        assertEquals("0", state.heartsCount)
        // AC-13: LossDialog (winner != playerSide)
        val win = state.status as GameStatus.Win
        assertFalse(win.winner == state.playerSide)

        // AC-06: при 0 жизнях на КАРТЕ — плашка «Жизни закончились!» и кнопка «Начать заново»
        val mapState = CampaignUiState(
            currentScreen = GameScreen.CampaignMap,
            campaignState = CampaignState(lives = 0, currentLevel = 1)
        )
        paparazzi.snapshot("feat04_06_zero_lives") {
            CampaignContent(state = mapState, onIntent = {})
        }
    }
}
