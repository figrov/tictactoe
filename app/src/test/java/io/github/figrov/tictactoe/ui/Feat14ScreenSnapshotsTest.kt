package io.github.figrov.tictactoe.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.gift.GiftOffer
import io.github.figrov.tictactoe.domain.gift.GiftOfferState
import io.github.figrov.tictactoe.domain.gift.GiftPhase
import io.github.figrov.tictactoe.domain.gift.GiftToolCharges
import io.github.figrov.tictactoe.domain.gift.GiftType
import io.github.figrov.tictactoe.domain.gift.PendingBuffs
import io.github.figrov.tictactoe.domain.gift.UndoSnapshot
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.GameScreen
import io.github.figrov.tictactoe.presentation.GiftAdUiState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-14 (SPEC §8/§9/§10) — скриншот-тесты «Rewarded Gift Box»:
 * кнопка-подарок на карте-саге (Portrait/Landscape), диалог предложения
 * (OFFER/LOADING/SUCCESS) и игровой HUD с чипами баффов + тактической кнопкой.
 * Состояние подставляется напрямую в CampaignUiState — детерминированно, без таймеров.
 * PNG с префиксом feat14_ копируются в docs/screens/ (фильтр updateDocsScreens).
 */
class Feat14ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    /** Карта-сага с АКТИВНЫМ предложением (кнопка подарка видна). */
    private fun mapWithGift() = CampaignUiState(
        campaignState = CampaignState(
            lives = 4,
            currentLevel = 3,
            completedLevels = setOf(1, 2)
        ),
        rating = RatingStats(
            levelBestScores = mapOf(1 to 1050, 2 to 1100),
            playerName = "Петрович"
        ),
        soundEnabled = true,
        giftOfferState = GiftOfferState(
            phase = GiftPhase.ACTIVE,
            offerExpiresAt = 200_000L,
            offer = GiftOffer(GiftType.LIFE_PLUS_2, generatedAt = 0L)
        )
    )

    // ===== Кадр 1: карта Portrait — кнопка подарка у правого края (BTN_GIFT_BOX) =====

    @Test
    fun feat14_01_map_gift_active_portrait() {
        val state = mapWithGift()
        assertTrue(state.giftOfferActive, "ACTIVE-предложение → кнопка рисуется")
        assertEquals(GiftType.LIFE_PLUS_2.displayName, state.giftOfferTitle)

        paparazzi.snapshot("feat14_01_map_gift_active_portrait") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: диалог предложения OFFER — иконка, приз, CTA «Смотреть рекламу» =====

    @Test
    fun feat14_03_gift_offer_dialog() {
        val state = mapWithGift().copy(
            giftDialogOpen = true,
            giftAdState = GiftAdUiState.OFFER
        )
        assertEquals(GiftType.LIFE_PLUS_2.displayName, state.giftOfferTitle)
        assertTrue(state.giftOfferDescription!!.isNotBlank())

        paparazzi.snapshot("feat14_03_gift_offer_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: LOADING — спиннер + «Загрузка рекламы…» (дабл-тап невозможен) =====

    @Test
    fun feat14_05_ad_loading() {
        val state = mapWithGift().copy(
            giftDialogOpen = true,
            giftAdState = GiftAdUiState.LOADING
        )
        assertEquals(GiftAdUiState.LOADING, state.giftAdState)

        paparazzi.snapshot("feat14_05_ad_loading") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 6: SUCCESS — «Подарок получен!» + кнопка «Отлично!» (BTN_GIFT_OK) =====

    @Test
    fun feat14_06_gift_success() {
        val state = mapWithGift().copy(
            // После начисления предложение сброшено (IDLE), плашка успеха живёт в диалоге
            giftOfferState = GiftOfferState(),
            giftDialogOpen = true,
            giftAdState = GiftAdUiState.SUCCESS,
            giftSuccessTitle = GiftType.LIFE_PLUS_2.displayName,
            campaignState = CampaignState(
                lives = 5,
                currentLevel = 3,
                completedLevels = setOf(1, 2)
            )
        )
        assertEquals(GiftAdUiState.SUCCESS, state.giftAdState)
        assertEquals(GiftType.LIFE_PLUS_2.displayName, state.giftSuccessTitle)

        paparazzi.snapshot("feat14_06_gift_success") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 7: игровой HUD — чипы баффов (ACTIVE_BUFF_BADGE) + тактическая кнопка =====

    @Test
    fun feat14_07_hud_buff_and_tool() {
        // L2 VANISHING_3X3: X@0, O@4 — ход у игрока; баффы в pendingBuffs (чипы),
        // заряды Undo/Hint по 1 (кнопка «Отмена» ×1 + инфор-чип «Подсказка ×1»),
        // подсказка на пустой клетке 8 (золотое кольцо), бафф +1 фигуры (лимит 4)
        val board = MutableList(9) { CellState.EMPTY }.also {
            it[0] = CellState.X
            it[4] = CellState.O
        }
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            campaignState = CampaignState(
                lives = 4,
                currentLevel = 2,
                completedLevels = setOf(1)
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050),
                playerName = "Петрович"
            ),
            soundEnabled = true,
            selectedLevel = CampaignEngine.getLevelInfo(2),
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            gameMode = GameMode.PVE,
            difficulty = io.github.figrov.tictactoe.domain.model.Difficulty.UNBEATABLE,
            xMoves = listOf(0),
            oMoves = listOf(4),
            movesMade = 1,
            pendingBuffs = PendingBuffs(
                defenseShield = true,
                extraFigure = true
            ),
            giftExtraFigureApplied = true,
            toolCharges = GiftToolCharges(undoCharges = 1, hintCharges = 1),
            hintCellIndex = 8,
            // FEAT-15 (SPEC §2.2): canUseUndo теперь требует undoSnapshot (прямое восстановление
            // вместо replay) — снапшот «до последнего раунда» для кнопки «Отмена» в HUD
            undoSnapshot = UndoSnapshot(
                board = MutableList(9) { CellState.EMPTY }.also {
                    it[0] = CellState.X
                    it[4] = CellState.O
                },
                xMoves = listOf(0),
                oMoves = listOf(4),
                movesMade = 1
            )
        )
        assertEquals(2, state.activeBuffChips.size, "Два чипа баффов в HUD")
        assertEquals("Отмена", state.giftActionLabel, "Приоритет Undo → Подсказка")
        assertTrue(state.canUseUndo && state.canUseHint)
        assertEquals(4, state.figuresLimit, "VANISHING 3 + 1 из баффа «Запасная фигура»")
        assertEquals(CellState.EMPTY, state.board[state.hintCellIndex!!])

        paparazzi.snapshot("feat14_07_hud_buff_and_tool") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}

/**
 * FEAT-14 Landscape-сцены (SPEC §8.1): кнопка подарка — у ЛЕВОГО края
 * (CenterStart, start = 12.dp), правая колонка 176.dp («Играть»/game-over) не тронута.
 * Отдельный класс — свой DeviceConfig с orientation = LANDSCAPE (образец Feat07/Feat13).
 */
class Feat14LandscapeSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE)
    )

    private fun mapWithGift() = CampaignUiState(
        campaignState = CampaignState(
            lives = 4,
            currentLevel = 3,
            completedLevels = setOf(1, 2)
        ),
        rating = RatingStats(
            levelBestScores = mapOf(1 to 1050, 2 to 1100),
            playerName = "Петрович"
        ),
        soundEnabled = true,
        giftOfferState = GiftOfferState(
            phase = GiftPhase.ACTIVE,
            offerExpiresAt = 200_000L,
            offer = GiftOffer(GiftType.HEAD_START, generatedAt = 0L)
        )
    )

    // ===== Кадр 2: карта Landscape — кнопка подарка у левого края =====

    @Test
    fun feat14_02_map_gift_active_landscape() {
        val state = mapWithGift()
        assertTrue(state.giftOfferActive)
        assertEquals(GiftType.HEAD_START.displayName, state.giftOfferTitle)

        paparazzi.snapshot("feat14_02_map_gift_active_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: диалог предложения Landscape — центрированная карточка =====

    @Test
    fun feat14_04_gift_offer_dialog_landscape() {
        val state = mapWithGift().copy(
            giftDialogOpen = true,
            giftAdState = GiftAdUiState.OFFER
        )
        assertTrue(state.giftDialogOpen)

        paparazzi.snapshot("feat14_04_gift_offer_dialog_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}