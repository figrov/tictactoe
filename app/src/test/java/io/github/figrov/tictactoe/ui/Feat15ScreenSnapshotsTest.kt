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
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.GameScreen
import io.github.figrov.tictactoe.presentation.GiftAdUiState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-15 (SPEC §4.2/§9.8, AC-15-07/AC-15-08) — скриншот-тесты «Vanishing FIFO Fix & Gift HUD»:
 * кнопка подарка BTN_GIFT_BOX ВЕРНУТА в верхний HUD карты-саги (Portrait/Landscape — в один Row
 * с жизнями, прогрессом, звуком и рейтингом, 48×48.dp, золотая рамка 1.5.dp, подложка
 * TrophyGold@16%, иконка 28.dp, мягкая пульсация); диалог предложения; VANISHING-партия
 * с активной FIFO-очередью (счётчик фигур + предупреждение о вытеснении старейшей).
 * Состояние подставляется напрямую в CampaignUiState — детерминированно, без таймеров.
 * PNG с префиксом feat15_ копируются в docs/screens/ (фильтр updateDocsScreens).
 * В IDLE кнопка в дереве ОТСУТСТВУЕТ вовсе (anti-ui-slop: никаких серых заглушек ожидания).
 */
class Feat15ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    /** Карта-сага с АКТИВНЫМ предложением — кнопка подарка видна в верхнем HUD. */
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

    // ===== Кадр feat15_01: карта Portrait — кнопка подарка ВНУТРИ верхнего HUD-карточки =====

    @Test
    fun feat15_01_map_gift_in_hud_portrait() {
        val state = mapWithGift()
        assertTrue(state.giftOfferActive, "ACTIVE-предложение → кнопка в HUD рисуется")
        assertEquals(GiftType.LIFE_PLUS_2.displayName, state.giftOfferTitle)

        paparazzi.snapshot("feat15_01_map_gift_in_hud_portrait") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр feat15_03: диалог предложения OFFER поверх карты с кнопкой в HUD =====

    @Test
    fun feat15_03_gift_offer_dialog() {
        val state = mapWithGift().copy(
            giftDialogOpen = true,
            giftAdState = GiftAdUiState.OFFER
        )
        assertEquals(GiftType.LIFE_PLUS_2.displayName, state.giftOfferTitle)
        assertTrue(state.giftOfferDescription!!.isNotBlank())

        paparazzi.snapshot("feat15_03_gift_offer_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр feat15_04: VANISHING-партия с активной FIFO-очередью =====
    //
    // L2 VANISHING_3X3: у обеих сторон набран лимит 3 фигуры — HUD показывает счётчик
    // «Фигур на поле: 3 / 3» и предупреждение «Старейшая фигура исчезнет на следующем
    // ходу» (AC-04/FEAT-08); очереди xMoves/oMoves зеркалят доску (INV-15-1, FEAT-15);
    // тактическая кнопка «Отмена» ×1 активна через undoSnapshot (прямое восстановление).

    @Test
    fun feat15_04_vanishing_game_with_fifo_queues() {
        val board = MutableList(9) { CellState.EMPTY }.also {
            it[0] = CellState.X
            it[5] = CellState.X
            it[7] = CellState.X
            it[2] = CellState.O
            it[3] = CellState.O
            it[6] = CellState.O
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
            selectedLevel = CampaignEngine.getLevelInfo(2), // L2 — VANISHING_3X3, лимит 3
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            // FEAT-15 INV-15-1: очереди 1-в-1 зеркалят фигуры на доске (последние 3 хода)
            xMoves = listOf(0, 5, 7),
            oMoves = listOf(2, 3, 6),
            movesMade = 3,
            pendingBuffs = PendingBuffs(defenseShield = true),
            toolCharges = GiftToolCharges(undoCharges = 1, hintCharges = 1),
            undoSnapshot = UndoSnapshot(
                board = board,
                xMoves = listOf(0, 5, 7),
                oMoves = listOf(2, 3, 6),
                movesMade = 3
            )
        )
        // Контроль инвариантов FEAT-15 до рендера
        assertEquals(3, state.figuresLimit, "VANISHING_3X3: лимит 3")
        assertEquals(
            state.board.indices.filter { state.board[it] == CellState.X }.toSet(),
            state.xMoves.toSet(),
            "INV-15-1: очередь X ⇔ фигуры X на доске"
        )
        assertEquals(
            state.board.indices.filter { state.board[it] == CellState.O }.toSet(),
            state.oMoves.toSet(),
            "INV-15-1: очередь O ⇔ фигура O на доске"
        )
        assertTrue(state.showFiguresCounter, "VANISHING: HUD-счётчик фигур виден")
        assertTrue(state.showVanishingWarning, "Лимит набран и ход игрока — предупреждение о вытеснении")
        assertEquals(0, state.vanishingOldestFigureIndex, "Пульсация старейшей X@0 (head очереди)")
        assertTrue(state.canUseUndo, "Undo доступен через undoSnapshot (FEAT-15)")
        assertEquals("Отмена", state.giftActionLabel)

        paparazzi.snapshot("feat15_04_vanishing_game_with_fifo_queues") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Контроль anti-ui-slop: в IDLE кнопки подарка в дереве НЕТ =====

    @Test
    fun giftButtonAbsentWhenOfferIdle() {
        val idle = CampaignUiState(
            campaignState = CampaignState(lives = 3, currentLevel = 1, completedLevels = emptySet()),
            rating = RatingStats(playerName = "Петрович"),
            soundEnabled = true
        )
        assertFalse(idle.giftOfferActive, "В IDLE предложение не активно — кнопка не рисуется вовсе")
    }
}

/**
 * FEAT-15 Landscape-сцены (SPEC §4.2, AC-15-07): кнопка подарка в верхнем HUD —
 * requiredSize(48.dp) НЕ сжимается строкой; текстовые элементы ужимаются Ellipsis;
 * правая колонка 176.dp («Играть») не затрагивается — плавающая кнопка, которую
 * она обходила, УДАЛЕНА (_legacy FEAT-14 с боковых краёв больше нет).
 */
class Feat15LandscapeSnapshotsTest {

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

    // ===== Кадр feat15_02: карта Landscape — кнопка подарка в верхнем HUD =====

    @Test
    fun feat15_02_map_gift_in_hud_landscape() {
        val state = mapWithGift()
        assertTrue(state.giftOfferActive)
        assertEquals(GiftType.HEAD_START.displayName, state.giftOfferTitle)

        paparazzi.snapshot("feat15_02_map_gift_in_hud_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}