package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.ads.AdResult
import io.github.figrov.tictactoe.domain.ads.RewardedAdPlayer
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.gift.GiftEngine
import io.github.figrov.tictactoe.domain.gift.GiftPhase
import io.github.figrov.tictactoe.domain.gift.GiftType
import io.github.figrov.tictactoe.domain.gift.PendingBuffs
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.domain.storage.GiftPersistedState
import io.github.figrov.tictactoe.domain.storage.GiftPrefs
import io.github.figrov.tictactoe.domain.storage.InMemoryGiftPrefs
import io.github.figrov.tictactoe.domain.storage.InMemoryRatingStorage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-14 (SPEC §4–§10, AC-GIFT-01..17) — «Rewarded Gift Box» в CampaignViewModel:
 * инициализация кулдауна при чистом старте, активация по тику, «Позже», истечение окна,
 * отмена при уходе на уровень, начисление ВСЕХ 10 призов без касания рейтинга,
 * щит/сонный бот/фора/запасная фигура/Undo/подсказка, поворот экрана (SavedStateHandle),
 * перезапуск (GiftPrefs) и игнор дабл-тапа рекламы при LOADING.
 *
 * Детерминизм: giftRandom = Random(seed), giftClock = { giftNow } (управляемый var),
 * botEngine = mockk со скриптованными ходами, adPlayer = FakeRewardedAdPlayer.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat14CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    /** Управляемое «настенное» время цикла подарков (инжектится как giftClock). */
    private var giftNow = 0L

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        giftNow = 0L
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Скриптованный BotEngine: возвращает первый подходящий ход из списка (паттерн Feat13). */
    private fun mockBot(vararg moves: Int): BotEngine {
        val bot = mockk<BotEngine>()
        every { bot.chooseMove(any(), any(), any(), any(), any(), any()) } answers {
            val board = arg<List<CellState>>(0)
            val availableMoves = board.indices.filter { board[it] == CellState.EMPTY }
            moves.filter { it in availableMoves }.firstOrNull() ?: availableMoves.firstOrNull()
        }
        return bot
    }

    /** Детерминированный фейк плеера рекламы: результат + виртуальная длительность + счётчик. */
    private class FakeRewardedAdPlayer(
        private val result: AdResult = AdResult.REWARD_EARNED,
        private val durationMs: Long = 0L
    ) : RewardedAdPlayer {
        var calls = 0
            private set

        override suspend fun showRewardedAd(): AdResult {
            calls += 1
            if (durationMs > 0) delay(durationMs)
            return result
        }
    }

    private fun makeVm(
        handle: SavedStateHandle = SavedStateHandle(),
        prefs: GiftPrefs = InMemoryGiftPrefs(),
        bot: BotEngine = mockBot(),
        ad: RewardedAdPlayer = FakeRewardedAdPlayer(),
        storage: InMemoryRatingStorage = InMemoryRatingStorage(),
        seed: Int = 0
    ) = CampaignViewModel(
        savedStateHandle = handle,
        botEngine = bot,
        botDispatcher = dispatcher,
        botDelayMs = 0L,
        ratingStorage = storage,
        giftRandom = Random(seed),
        giftClock = { giftNow },
        giftPrefs = prefs,
        adPlayer = ad
    )

    /** PREFS с активным предложением заданного типа (окно открыто, приз зафиксирован). */
    private fun activeOfferPrefs(type: GiftType, expiresAt: Long = 120_000L) =
        InMemoryGiftPrefs(
            GiftPersistedState(
                phase = GiftPhase.ACTIVE,
                offerExpiresAt = expiresAt,
                offeredGift = type
            )
        )

    // ===== 1. Инициализация кулдауна при чистом старте =====

    @Test
    fun `clean start schedules cooldown immediately without waiting for external tick`() = runTest(dispatcher) {
        val vm = makeVm(prefs = InMemoryGiftPrefs())
        val offer = vm.uiState.value.giftOfferState
        assertEquals(GiftPhase.IDLE, offer.phase)
        val nextAt = offer.nextActivationAt ?: error("Кулдаун не запланирован при чистом старте")
        val delta = nextAt - giftNow
        assertTrue(delta in GiftEngine.GIFT_COOLDOWN_MIN_MS..GiftEngine.GIFT_COOLDOWN_MAX_MS)
        assertFalse(vm.uiState.value.giftOfferActive, "В IDLE кнопка подарка не рисуется")
        assertNull(vm.uiState.value.giftOfferTitle)
    }

    // ===== 2. Активация по тику + фиксация приза в окне =====

    @Test
    fun `GiftTimerTick activates offer at cooldown with fixed prize inside window`() = runTest(dispatcher) {
        val vm = makeVm()
        val nextAt = vm.uiState.value.giftOfferState.nextActivationAt!!

        giftNow = nextAt - 1
        vm.onIntent(UiIntent.GiftTimerTick)
        assertEquals(GiftPhase.IDLE, vm.uiState.value.giftOfferState.phase, "Рано — всё ещё IDLE")

        giftNow = nextAt
        vm.onIntent(UiIntent.GiftTimerTick)
        val s = vm.uiState.value
        assertEquals(GiftPhase.ACTIVE, s.giftOfferState.phase)
        assertTrue(s.giftOfferActive)
        assertNotNull(s.giftOfferState.offer)
        assertEquals(s.giftOfferState.offer!!.type.displayName, s.giftOfferTitle)
        assertNotNull(s.giftOfferDescription)
        val window = s.giftOfferState.offerExpiresAt!! - giftNow
        assertTrue(window in GiftEngine.GIFT_WINDOW_MIN_MS..GiftEngine.GIFT_WINDOW_MAX_MS)

        // Фиксация: тики внутри окна НЕ перебрасывают приз (AC-GIFT-03)
        val frozen = s.giftOfferState.offer!!.type
        giftNow += 30_000
        vm.onIntent(UiIntent.GiftTimerTick)
        assertEquals(frozen, vm.uiState.value.giftOfferState.offer!!.type)
        assertEquals(GiftPhase.ACTIVE, vm.uiState.value.giftOfferState.phase)
    }

    // ===== 3. «Позже» + истечение окна (включая закрытие открытого диалога) =====

    @Test
    fun `decline closes dialog but offer lives until expiry then deactivates with new cooldown`() = runTest(dispatcher) {
        val vm = makeVm(prefs = activeOfferPrefs(GiftType.LIFE_PLUS_1))
        vm.onIntent(UiIntent.ShowGiftOffer)
        assertTrue(vm.uiState.value.giftDialogOpen)

        vm.onIntent(UiIntent.DeclineGiftOffer)
        val declined = vm.uiState.value
        assertFalse(declined.giftDialogOpen, "«Позже»/«✕» закрывает диалог")
        assertEquals(GiftAdUiState.OFFER, declined.giftAdState)
        assertTrue(declined.giftOfferActive, "Предложение живо до конца окна (SPEC §9.3)")

        // Окно истекло → ACTIVE→IDLE + новый кулдаун сразу
        giftNow = declined.giftOfferState.offerExpiresAt!!
        vm.onIntent(UiIntent.GiftTimerTick)
        val expired = vm.uiState.value
        assertEquals(GiftPhase.IDLE, expired.giftOfferState.phase)
        assertNull(expired.giftOfferState.offer)
        assertNotNull(expired.giftOfferState.nextActivationAt, "Новый кулдаун запланирован сразу (AC-GIFT-02)")
        assertFalse(expired.giftOfferActive)
    }

    @Test
    fun `window expiry while dialog open closes the dialog`() = runTest(dispatcher) {
        val vm = makeVm(prefs = activeOfferPrefs(GiftType.DEFENSE_SHIELD))
        vm.onIntent(UiIntent.ShowGiftOffer)
        assertTrue(vm.uiState.value.giftDialogOpen)
        giftNow = 120_000L // == offerExpiresAt → истечение
        vm.onIntent(UiIntent.GiftTimerTick)
        val s = vm.uiState.value
        assertFalse(s.giftDialogOpen, "Истечение окна закрывает диалог (SPEC §9.3/§14.3)")
        assertEquals(GiftAdUiState.OFFER, s.giftAdState)
        assertEquals(GiftPhase.IDLE, s.giftOfferState.phase)
    }

    // ===== 4. Отмена предложения при уходе на уровень (AC-GIFT-17) =====

    @Test
    fun `level start cancels active offer with new cooldown and does not grant prize`() = runTest(dispatcher) {
        val vm = makeVm(prefs = activeOfferPrefs(GiftType.LIFE_PLUS_1))
        vm.onIntent(UiIntent.ShowGiftOffer)
        assertTrue(vm.uiState.value.giftDialogOpen)
        vm.onIntent(UiIntent.CampaignPlayCurrent)
        val s = vm.uiState.value
        assertEquals(GiftPhase.IDLE, s.giftOfferState.phase)
        assertNull(s.giftOfferState.offer, "Приз сброшен при уходе на уровень")
        assertNotNull(s.giftOfferState.nextActivationAt, "Новый кулдаун запущен при уходе на уровень")
        assertFalse(s.giftDialogOpen)
        assertEquals(3, s.campaignState.lives, "Награда НЕ начислена — подарок не получен")
    }

    // ===== 5. Начисление ВСЕХ 10 призов + рейтинг НЕ тронут (AC-GIFT-06/07) =====

    @Test
    fun `all 10 prizes grant correctly and RatingStats stays untouched`() = runTest(dispatcher) {
        val initialRating = RatingStats(
            levelBestScores = mapOf(1 to 500),
            playerName = "Петрович",
            // QA-аудит Кузьмича (AC-GIFT-06): SPEC §2 запрещает трогать ТАКЖЕ
            // bestCampaignScore и campaignHistory — фиксируем в инварианте
            bestCampaignScore = 1234,
            campaignHistory = listOf(1234, 567)
        )
        val results = mutableMapOf<GiftType, io.github.figrov.tictactoe.presentation.CampaignUiState>()
        for (type in GiftType.values()) {
            giftNow = 0L
            val vm = makeVm(
                prefs = activeOfferPrefs(type),
                storage = InMemoryRatingStorage(initialRating)
            )
            val before = vm.uiState.value
            assertEquals(type, before.giftOfferState.offer?.type, "Предложение не соответствует seed'у пула")
            assertEquals(initialRating.totalScore, before.rating.totalScore)

            vm.onIntent(UiIntent.WatchGiftAd)
            assertEquals(GiftAdUiState.LOADING, vm.uiState.value.giftAdState)
            advanceUntilIdle()

            val s = vm.uiState.value
            // Железный принцип (SPEC §2): рейтинг НЕ изменился НИ ОДНИМ призом
            assertEquals(initialRating.totalScore, s.rating.totalScore, "Приз $type тронул totalScore!")
            assertEquals(initialRating.levelBestScores, s.rating.levelBestScores)
            assertEquals(initialRating.losses, s.rating.losses)
            assertEquals(initialRating.bestCampaignScore, s.rating.bestCampaignScore, "Приз $type тронул bestCampaignScore!")
            assertEquals(initialRating.campaignHistory, s.rating.campaignHistory, "Приз $type тронул campaignHistory!")
            // Общий пост-условный цикл: фаза IDLE + новый кулдаун + плашка SUCCESS
            assertEquals(GiftPhase.IDLE, s.giftOfferState.phase)
            assertNull(s.giftOfferState.offer)
            assertNotNull(s.giftOfferState.nextActivationAt)
            assertEquals(GiftAdUiState.SUCCESS, s.giftAdState)
            assertEquals(type.displayName, s.giftSuccessTitle)
            assertTrue(s.giftDialogOpen, "SUCCESS-плашка остаётся в открытом диалоге до «Отлично!»")
            results[type] = s

            // Закрытие плашки — явный интент (anti-ui-slop, BTN_GIFT_OK)
            vm.onIntent(UiIntent.CloseGiftSuccess)
            assertFalse(vm.uiState.value.giftDialogOpen)
            assertEquals(GiftAdUiState.OFFER, vm.uiState.value.giftAdState)
        }

        // Конкретные эффекты каждого из 10 призов (SPEC §8.3)
        assertEquals(4, results.getValue(GiftType.LIFE_PLUS_1).campaignState.lives)
        assertEquals(5, results.getValue(GiftType.LIFE_PLUS_2).campaignState.lives)
        assertEquals(6, results.getValue(GiftType.LIFE_PLUS_3).campaignState.lives)
        val unlockAll = results.getValue(GiftType.UNLOCK_ALL)
        assertTrue(unlockAll.allLevelsUnlocked, "UNLOCK_ALL открыл все уровни")
        assertEquals(5, unlockAll.campaignState.lives, "UNLOCK_ALL: жизни ≥ 5 (механика пасхалки FEAT-11)")
        assertTrue(results.getValue(GiftType.SLEEPY_BOT).pendingBuffs.sleepyBot)
        assertTrue(results.getValue(GiftType.DEFENSE_SHIELD).pendingBuffs.defenseShield)
        assertTrue(results.getValue(GiftType.HEAD_START).pendingBuffs.headStart)
        assertTrue(results.getValue(GiftType.EXTRA_FIGURE).pendingBuffs.extraFigure)
        assertEquals(1, results.getValue(GiftType.UNDO_CHARGE).toolCharges.undoCharges)
        assertEquals(1, results.getValue(GiftType.HINT_CHARGE).toolCharges.hintCharges)
    }

    @Test
    fun `lives bonus is capped at 7 even with LIFE_PLUS_3 from 6 lives`() = runTest(dispatcher) {
        // handle с campaign.lives = 6 → LIFE_PLUS_3 должен дать кап 7 (анти-фарм, AC-GIFT-05)
        val handle = SavedStateHandle(mapOf("campaign.lives" to 6))
        val vm = makeVm(
            handle = handle,
            prefs = activeOfferPrefs(GiftType.LIFE_PLUS_3)
        )
        assertEquals(6, vm.uiState.value.campaignState.lives)
        vm.onIntent(UiIntent.WatchGiftAd)
        advanceUntilIdle()
        assertEquals(GiftEngine.GIFT_LIVES_CAP, vm.uiState.value.campaignState.lives)
    }

    // ===== 6. Щит: поражение НЕ снимает жизнь (AC-GIFT-07) =====

    @Test
    fun `shield burns instead of a life on LOSS`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(
                GiftPersistedState(buffs = PendingBuffs(defenseShield = true))
            ),
            // Бот scripted: O забирает 0,1,2 — верхняя линия; игрок X ходит 4,6,7 без линии
            bot = mockBot(0, 1, 2)
        )
        vm.onIntent(UiIntent.CampaignPlayCurrent) // L1 — 3×3, EASY, PVE, ход у X
        assertEquals(3, vm.uiState.value.campaignState.lives)
        assertTrue(vm.uiState.value.pendingBuffs.defenseShield)

        vm.onIntent(UiIntent.CellClicked(4)); advanceUntilIdle() // X@4 → O@0
        vm.onIntent(UiIntent.CellClicked(6)); advanceUntilIdle() // X@6 → O@1
        vm.onIntent(UiIntent.CellClicked(7)); advanceUntilIdle() // X@7 → O@2 — победа O

        val s = vm.uiState.value
        assertTrue(s.status is GameStatus.Win, "Партия должна завершиться победой бота")
        assertEquals(Player.O, (s.status as GameStatus.Win).winner)
        assertEquals(3, s.campaignState.lives, "Щит сберёг жизнь — жизни НЕ сняты")
        assertFalse(s.pendingBuffs.defenseShield, "Щит сгорел вместо -1 жизни")
        assertTrue(s.shieldSavedLife, "Флаг плашки LossDialog «Щит сберёг жизнь»")
    }

    @Test
    fun `without shield a LOSS takes a life`() = runTest(dispatcher) {
        val vm = makeVm(bot = mockBot(0, 1, 2))
        vm.onIntent(UiIntent.CampaignPlayCurrent)
        vm.onIntent(UiIntent.CellClicked(4)); advanceUntilIdle()
        vm.onIntent(UiIntent.CellClicked(6)); advanceUntilIdle()
        vm.onIntent(UiIntent.CellClicked(7)); advanceUntilIdle()
        val s = vm.uiState.value
        assertTrue(s.status is GameStatus.Win)
        assertEquals(2, s.campaignState.lives, "Контроль: без щита жизнь снимается")
        assertFalse(s.shieldSavedLife)
    }

    // ===== 7. Сонный бот: сложность ↓ на не-EASY, НЕ тратится на EASY (AC-GIFT-08) =====

    @Test
    fun `sleepy bot lowers UNBEATABLE difficulty to EASY and is consumed`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(sleepyBot = true)))
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(3)) // L3 — MEDIUM_5X5, UNBEATABLE
        val s = vm.uiState.value
        assertEquals(Difficulty.EASY, s.difficulty, "Сонный бот сбросил сложность до EASY")
        assertFalse(s.pendingBuffs.sleepyBot, "Бафф израсходован на старте партии")
    }

    @Test
    fun `sleepy bot is NOT consumed on an EASY level`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(sleepyBot = true)))
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(1)) // L1 — уже EASY
        val s = vm.uiState.value
        assertEquals(Difficulty.EASY, s.difficulty)
        assertTrue(s.pendingBuffs.sleepyBot, "На EASY-уровне бафф НЕ тратится (AC-GIFT-08)")
    }

    // ===== 8. Фора на старте: своя фигура в центре, хода-мгновенной победы нет (AC-GIFT-09) =====

    @Test
    fun `head start places player figure at center without instant win`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(headStart = true)))
        )
        vm.onIntent(UiIntent.CampaignPlayCurrent) // L1 — 3×3, центр = (9−1)/2 = 4
        val s = vm.uiState.value
        assertEquals(CellState.X, s.board[4], "Фора — своя фигура в центре 3×3")
        assertTrue(s.giftHeadStartApplied, "Per-game флаг форы применён")
        assertFalse(s.pendingBuffs.headStart, "Бафф израсходован после старта партии")
        assertTrue(s.status is GameStatus.Playing, "1 фигура НЕ даёт мгновенной победы")
        assertEquals(1, s.board.count { it == CellState.X })
        assertTrue(s.xMoves.isEmpty(), "Пресет форы НЕ входит в историю ходов")
    }

    // ===== 9. Запасная фигура +1: только VANISHING, иначе хранится (AC-GIFT-10) =====

    @Test
    fun `extra figure raises figuresLimit on VANISHING level and is consumed`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(extraFigure = true)))
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(2)) // L2 — VANISHING_3X3, maxFigures = 3
        val s = vm.uiState.value
        assertTrue(s.giftExtraFigureApplied)
        assertEquals(4, s.figuresLimit, "Лимит фигур расширен: 3 + 1 из баффа")
        assertFalse(s.pendingBuffs.extraFigure, "Бафф израсходован на VANISHING-уровне")
    }

    @Test
    fun `extra figure is kept for the next VANISHING level on classic levels`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(extraFigure = true)))
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(1)) // L1 — CLASSIC_3X3, не VANISHING
        val s = vm.uiState.value
        assertFalse(s.giftExtraFigureApplied)
        assertTrue(s.pendingBuffs.extraFigure, "На не-VANISHING бафф хранится до ближайшего VANISHING")
        assertNull(s.figuresLimit, "У CLASSIC-уровня лимита фигур нет")
    }

    // ===== 10. Undo: откат раунда (доска + истории), в т.ч. на VANISHING (AC-GIFT-11) =====

    @Test
    fun `undo rolls back board and move histories by one round on classic level`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(undoCharges = 1)),
            bot = mockBot(4, 5)
        )
        vm.onIntent(UiIntent.CampaignPlayCurrent) // L1 3×3
        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // X@0 → O@4
        vm.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle() // X@1 → O@5
        val before = vm.uiState.value
        assertEquals(listOf(0, 1), before.xMoves)
        assertEquals(listOf(4, 5), before.oMoves)
        assertTrue(before.canUseUndo)

        vm.onIntent(UiIntent.UseGiftUndo)
        val s = vm.uiState.value
        assertEquals(listOf(0), s.xMoves, "История X откачена на раунд")
        assertEquals(listOf(4), s.oMoves, "История O откачена на раунд")
        assertEquals(CellState.X, s.board[0])
        assertEquals(CellState.O, s.board[4])
        assertEquals(CellState.EMPTY, s.board[1], "Отменённые клетки снова пусты")
        assertEquals(CellState.EMPTY, s.board[5])
        assertEquals(0, s.toolCharges.undoCharges, "Заряд списан")
        assertTrue(s.status is GameStatus.Playing)
        assertEquals(Player.X, (s.status as GameStatus.Playing).currentPlayer, "Ход снова у игрока")
        assertFalse(s.isBoardLocked)
    }

    @Test
    fun `undo works on VANISHING level restoring the board via replay`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(undoCharges = 1)),
            bot = mockBot(4, 5)
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(2)) // L2 — VANISHING_3X3
        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        vm.onIntent(UiIntent.CellClicked(1)); advanceUntilIdle()
        vm.onIntent(UiIntent.UseGiftUndo)
        val s = vm.uiState.value
        assertEquals(listOf(0), s.xMoves)
        assertEquals(listOf(4), s.oMoves)
        assertEquals(CellState.X, s.board[0])
        assertEquals(CellState.O, s.board[4])
        assertEquals(CellState.EMPTY, s.board[1])
        assertEquals(0, s.toolCharges.undoCharges)
    }

    @Test
    fun `undo is unavailable without charges or without a full round`() = runTest(dispatcher) {
        val vm = makeVm(prefs = InMemoryGiftPrefs()) // зарядов нет
        vm.onIntent(UiIntent.CampaignPlayCurrent)
        assertFalse(vm.uiState.value.canUseUndo, "Без зарядов Undo недоступен")
        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        assertFalse(vm.uiState.value.canUseHint, "Без зарядов подсказка недоступна")
    }

    // ===== 11. Подсказка: валидная пустая клетка через BotEngine (AC-GIFT-12) =====

    @Test
    fun `hint highlights a valid empty cell and spends a charge`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(hintCharges = 1)),
            bot = mockBot(4) // «лучший ход» для стороны игрока — центр
        )
        vm.onIntent(UiIntent.CampaignPlayCurrent)
        vm.onIntent(UiIntent.UseGiftHint)
        val s = vm.uiState.value
        assertNotNull(s.hintCellIndex, "Подсказка подсветила клетку")
        assertEquals(4, s.hintCellIndex)
        assertEquals(CellState.EMPTY, s.board[s.hintCellIndex!!], "Подсказка — только пустая клетка")
        assertEquals(0, s.toolCharges.hintCharges, "Заряд подсказки списан")
        assertTrue(s.canUseHint.not() || s.hintCharges == 0)
    }

    // ===== 12. Поворот экрана: SavedStateHandle восстанавливает цикл =====

    @Test
    fun `rotation restores phase prize window buffs and charges via SavedStateHandle`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val prefs = InMemoryGiftPrefs(
            GiftPersistedState(
                buffs = PendingBuffs(sleepyBot = true, defenseShield = true),
                undoCharges = 1,
                hintCharges = 2
            )
        )
        val vm1 = makeVm(handle = handle, prefs = prefs)
        // Активация по тику → фаза ACTIVE + приз зафиксирован (saveState пишет handle)
        val nextAt = vm1.uiState.value.giftOfferState.nextActivationAt!!
        giftNow = nextAt
        vm1.onIntent(UiIntent.GiftTimerTick)
        val s1 = vm1.uiState.value
        assertEquals(GiftPhase.ACTIVE, s1.giftOfferState.phase)

        // «Поворот»: второй VM на ТОМ ЖЕ handle — цикл восстановлен без переброса
        val vm2 = makeVm(handle = handle, prefs = prefs)
        val s2 = vm2.uiState.value
        assertEquals(s1.giftOfferState.phase, s2.giftOfferState.phase)
        assertEquals(s1.giftOfferState.offer?.type, s2.giftOfferState.offer?.type, "Приз пережил поворот")
        assertEquals(s1.giftOfferState.offerExpiresAt, s2.giftOfferState.offerExpiresAt)
        assertEquals(s1.pendingBuffs, s2.pendingBuffs, "Баффы переживают поворот")
        assertEquals(s1.toolCharges, s2.toolCharges, "Заряды переживают поворот")

        // LOADING-состояние рекламы НЕ переживает поворот — сброс в OFFER (SPEC §6.3 шаг 4)
        handle["gift.adState"] = "LOADING"
        val vm3 = makeVm(handle = handle, prefs = prefs)
        assertEquals(GiftAdUiState.OFFER, vm3.uiState.value.giftAdState, "LOADING → OFFER после поворота")
    }

    // ===== 13. Перезапуск: GiftPrefs, кулдаун НЕ сброшен (AC-GIFT-16) =====

    @Test
    fun `restart with same GiftPrefs keeps absolute cooldown not reset`() = runTest(dispatcher) {
        val prefs = InMemoryGiftPrefs(
            GiftPersistedState(nextActivationAt = 500_000L) // абсолютный timestamp «из прошлого»
        )
        val vm1 = makeVm(prefs = prefs)
        assertEquals(500_000L, vm1.uiState.value.giftOfferState.nextActivationAt)

        // «Перезапуск»: СВЕЖий handle, но тот же prefs и то же время — кулдаун НЕ сброшен
        val vm2 = makeVm(handle = SavedStateHandle(), prefs = prefs)
        val s2 = vm2.uiState.value
        assertEquals(500_000L, s2.giftOfferState.nextActivationAt, "Кулдаун не сброшен рестартом")
        assertEquals(GiftPhase.IDLE, s2.giftOfferState.phase)

        // ACTIVE-окно с призом тоже переживает перезапуск (timestamp абсолютный)
        val prefsActive = InMemoryGiftPrefs(
            GiftPersistedState(
                phase = GiftPhase.ACTIVE,
                offerExpiresAt = 200_000L,
                offeredGift = GiftType.HEAD_START
            )
        )
        val vm3 = makeVm(prefs = prefsActive)
        assertEquals(GiftPhase.ACTIVE, vm3.uiState.value.giftOfferState.phase)
        assertEquals(GiftType.HEAD_START, vm3.uiState.value.giftOfferState.offer?.type)
        assertEquals(200_000L, vm3.uiState.value.giftOfferState.offerExpiresAt)

        // Истёкшее окно при рестарте → IDLE + новый кулдаун (нормализация SPEC §6.3 шаг 1)
        val prefsExpired = InMemoryGiftPrefs(
            GiftPersistedState(
                phase = GiftPhase.ACTIVE,
                offerExpiresAt = 10_000L, // уже истекло (giftNow = 0 → не истекло!)
                offeredGift = GiftType.UNDO_CHARGE
            )
        )
        giftNow = 50_000L
        val vm4 = makeVm(prefs = prefsExpired)
        assertEquals(GiftPhase.IDLE, vm4.uiState.value.giftOfferState.phase)
        assertNull(vm4.uiState.value.giftOfferState.offer)
        assertNotNull(vm4.uiState.value.giftOfferState.nextActivationAt)
    }

    // ===== 14. Дабл-тап рекламы при LOADING игнорируется (SPEC §14.2) =====

    @Test
    fun `double tap WatchGiftAd during LOADING is ignored and reward granted once`() = runTest(dispatcher) {
        val ad = FakeRewardedAdPlayer(AdResult.REWARD_EARNED, durationMs = 1_000L)
        val vm = makeVm(prefs = activeOfferPrefs(GiftType.LIFE_PLUS_1), ad = ad)
        vm.onIntent(UiIntent.ShowGiftOffer)
        vm.onIntent(UiIntent.WatchGiftAd)
        assertEquals(GiftAdUiState.LOADING, vm.uiState.value.giftAdState)

        // Дабл-тап во время загрузки — ИГНОРИРУЕТСЯ (adState guard)
        vm.onIntent(UiIntent.WatchGiftAd)
        assertEquals(GiftAdUiState.LOADING, vm.uiState.value.giftAdState)

        advanceUntilIdle()
        assertEquals(1, ad.calls, "Реклама показана ровно ОДИН раз")
        assertEquals(4, vm.uiState.value.campaignState.lives, "Награда начислена ровно ОДИН раз (3+1)")
        assertEquals(GiftAdUiState.SUCCESS, vm.uiState.value.giftAdState)

        // Повторный WatchGiftAd после SUCCESS тоже игнорируется
        vm.onIntent(UiIntent.WatchGiftAd)
        advanceUntilIdle()
        assertEquals(1, ad.calls)
        assertEquals(4, vm.uiState.value.campaignState.lives)
    }

    @Test
    fun `NOT_REWARDED returns dialog to OFFER keeping window and prize`() = runTest(dispatcher) {
        val ad = FakeRewardedAdPlayer(AdResult.NOT_REWARDED)
        val vm = makeVm(prefs = activeOfferPrefs(GiftType.UNDO_CHARGE), ad = ad)
        vm.onIntent(UiIntent.ShowGiftOffer)
        vm.onIntent(UiIntent.WatchGiftAd)
        advanceUntilIdle()
        val s = vm.uiState.value
        assertEquals(GiftAdUiState.OFFER, s.giftAdState, "Диалог вернулся к OFFER (SPEC §5)")
        assertEquals(GiftPhase.ACTIVE, s.giftOfferState.phase, "Окно живо до истечения")
        assertEquals(GiftType.UNDO_CHARGE, s.giftOfferState.offer?.type, "Приз зафиксирован — не потерян")
        assertEquals(0, s.toolCharges.undoCharges, "Заряд НЕ начислен без награды")
        assertEquals(3, s.campaignState.lives)
    }

    // ===== 15. QA-аудит Кузьмича: фора — СТАНЕЙШИЙ фигура VANISHING-FIFO (AC-GIFT-09) =====
    //
    // РЕПРО-ТЕСТ БАГА (QA_ATTEMPT=1, REJECTED → Петровичу):
    // При срабатывании FIFO на ПРЕСЕТЕ форы (фигура НЕ входит в историю ходов)
    // CampaignViewModel.commitMove безусловно делает history.removeAt(0) —
    // история РАСХОДИТСЯ с доской: X@0 остаётся на доске, но из xMoves пропадает.
    // Последствия: Undo-replay восстанавливает НЕВЕРНУЮ доску (AC-GIFT-11 VANISHING-safe
    // сломан для партий с форой), BotEngine «doomed» и vanishingOldestFigureIndex
    // указывают не на ту фигуру. Ожидание ниже = контракт SPEC §10.4/AC-GIFT-09:
    // пресет удаляется ПЕРВЫМ, история ходов зеркалит фигуры на доске.
    @Test
    fun `head start preset is removed FIRST on VANISHING FIFO`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(headStart = true))),
            bot = mockBot(1, 2)
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(2)) // L2 — VANISHING_3X3, лимит 3
        val s0 = vm.uiState.value
        assertEquals(CellState.X, s0.board[4], "Фора — пресет X в центре (9−1)/2 = 4")
        assertTrue(s0.giftHeadStartApplied)

        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // X@0 (фигур 2), O@1
        vm.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle() // X@5 (фигур 3), O@2
        vm.onIntent(UiIntent.CellClicked(7)); advanceUntilIdle() // X@7 → 4 фигур > 3 → FIFO
        val s = vm.uiState.value
        assertEquals(
            CellState.EMPTY, s.board[4],
            "Пресет форы — СТАНЕЙШИЙ: удаляется FIFO ПЕРВЫМ (SPEC §10.4, AC-GIFT-09)"
        )
        assertEquals(CellState.X, s.board[0], "X@0 — РЕАЛЬНЫЙ ход, фигура на доске осталась")
        assertEquals(
            listOf(0, 5, 7), s.xMoves,
            "БАГ: commitMove removeAt(0) при исчезновении ПРЕСЕТА — история не зеркалит доску"
        )
        assertEquals(listOf(1, 2, 3), s.oMoves)
        assertEquals(3, s.board.count { it == CellState.X }, "Фора учтена в FIFO-лимите")
        assertTrue(s.status is GameStatus.Playing, "X@0,5,7 — линии нет; O@1,2,3 — линии нет")
    }

    // ===== 16. QA-аудит Кузьмича: сброс подсветки подсказки (AC-GIFT-12) =====

    @Test
    fun `hint highlight clears on player move undo and game end`() = runTest(dispatcher) {
        // (а) сброс ЛЮБЫМ ходом игрока
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(hintCharges = 1)),
            bot = mockBot(4)
        )
        vm.onIntent(UiIntent.CampaignPlayCurrent)
        vm.onIntent(UiIntent.UseGiftHint)
        assertEquals(4, vm.uiState.value.hintCellIndex, "Подсказка — скриптованный лучший ход")
        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle()
        assertNull(vm.uiState.value.hintCellIndex, "Ход игрока снимает золотое кольцо (SPEC §10.3)")

        // (б) сброс при отмене хода
        val vm2 = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(undoCharges = 1, hintCharges = 1)),
            bot = mockBot(4, 5)
        )
        vm2.onIntent(UiIntent.CampaignPlayCurrent)
        vm2.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // X@0 → O@4
        vm2.onIntent(UiIntent.UseGiftHint)
        assertEquals(5, vm2.uiState.value.hintCellIndex, "4 занят ботом — подсказка на 5")
        vm2.onIntent(UiIntent.UseGiftUndo)
        assertNull(vm2.uiState.value.hintCellIndex, "Undo снимает подсветку подсказки")

        // (в) сброс при конце партии
        val vm3 = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(hintCharges = 1)),
            bot = mockBot(0, 1, 2)
        )
        vm3.onIntent(UiIntent.CampaignPlayCurrent)
        vm3.onIntent(UiIntent.CellClicked(4)); advanceUntilIdle() // X@4 → O@0
        vm3.onIntent(UiIntent.CellClicked(6)); advanceUntilIdle() // X@6 → O@1
        vm3.onIntent(UiIntent.UseGiftHint)
        assertNotNull(vm3.uiState.value.hintCellIndex, "Подсказка доступна перед последним ходом")
        vm3.onIntent(UiIntent.CellClicked(7)); advanceUntilIdle() // X@7 → O@2 — победа бота
        val s3 = vm3.uiState.value
        assertTrue(s3.status is GameStatus.Win, "Контроль: бот завершил партию")
        assertNull(s3.hintCellIndex, "Конец партии снимает подсветку (SPEC §10.3)")
    }

    // ===== 17. QA-раунд 2 Кузьмича: сквозная проверка комбинации Фора × VANISHING-FIFO × Undo =====
    //
    // QA-14-01 (раунд 1) закрыт Петровичем: commitMove удаляет запись истории ТОЛЬКО если
    // исчезнувшая фигура — ровно history.first(). Тесты ниже — перекрёстная проверка этого
    // фикса от пользовательского сценария (VANISHING + фора + Undo), а не от методов разработчика.

    /**
     * верификация фикса QA-14-01 (AC-GIFT-11 × AC-GIFT-09): после FIFO-поглощения пресета форы
     * (вне истории) Undo обязан replay-нуть доску ровно в состояние ПЕРЕД отменённым раундом —
     * пресет восстанавливается replay-ем, истории зеркалят доску, ход снова у игрока.
     */
    @Test
    fun `undo after head start preset consumed by FIFO replays the pre-round board`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(headStart = true), undoCharges = 1)),
            bot = mockBot(1, 2, 3)
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(2)) // L2 — VANISHING_3X3, лимит 3
        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // X@0, O@1
        vm.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle() // X@5, O@2
        vm.onIntent(UiIntent.CellClicked(7)); advanceUntilIdle() // X@7 → FIFO съедает пресет@4; O@3
        val beforeUndo = vm.uiState.value
        assertEquals(CellState.EMPTY, beforeUndo.board[4], "Пресет съеден FIFO (фикс QA-14-01)")
        assertEquals(listOf(0, 5, 7), beforeUndo.xMoves, "История при поглощении пресета НЕ тронута")

        vm.onIntent(UiIntent.UseGiftUndo)
        val s = vm.uiState.value
        assertEquals(listOf(0, 5), s.xMoves, "Undo откачивает X на один раунд")
        assertEquals(listOf(1, 2), s.oMoves, "Undo откачивает O на один раунд")
        assertEquals(CellState.X, s.board[4], "Undo-replay восстанавливает пресет форы (AC-GIFT-11)")
        assertEquals(CellState.X, s.board[0])
        assertEquals(CellState.X, s.board[5])
        assertEquals(CellState.O, s.board[1])
        assertEquals(CellState.O, s.board[2])
        assertEquals(CellState.EMPTY, s.board[7], "Отменённый X@7 — клетка пуста")
        assertEquals(CellState.EMPTY, s.board[3], "Отменённый O@3 — клетка пуста")
        assertEquals(0, s.toolCharges.undoCharges, "Заряд списан")
        assertTrue(s.status is GameStatus.Playing)
        assertEquals(Player.X, (s.status as GameStatus.Playing).currentPlayer, "Ход снова у игрока")
    }

    /**
     * КРАСНЫЙ репро-тест — БАГ QA-14-02 (AC-GIFT-11): «VANISHING-safe: исчезнувшая фигура
     * восстановлена». Когда FIFO съедает РЕАЛЬНУЮ запись истории в отменённом раунде
     * (X@7 съедает X@0, O@8 съедает O@1), commitMove удаляет эти записи (корректное зеркало
     * доски), а Undo dropLast+replay их НЕЛЬЗЯ восстановить: доска теряет фигуры, которые
     * стояли ПЕРЕД отменённым раундом. Контракт AC-GIFT-11 и KDoc GiftRules.undoLastRound
     * («исчезнувшая при отменённом ходе фигура возвращается») нарушен — без форы, на чистом
     * VANISHING-уровне. Ожидание ниже = контракт SPEC; тест остаётся красным до фикса Петровича.
     */
    @Test
    fun `undo on VANISHING after FIFO eviction restores the vanished figure`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(undoCharges = 1)),
            bot = mockBot(1, 3, 6, 8)
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(2)) // L2 — VANISHING_3X3, лимит 3
        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // X@0, O@1
        vm.onIntent(UiIntent.CellClicked(2)); advanceUntilIdle() // X@2, O@3
        vm.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle() // X@5 (3 фигуры), O@6 (3 фигуры)
        vm.onIntent(UiIntent.CellClicked(7)); advanceUntilIdle() // X@7 → FIFO съедает X@0; O@8 → FIFO съедает O@1
        val before = vm.uiState.value
        assertEquals(listOf(2, 5, 7), before.xMoves, "Контроль: история зеркалит доску после исчезновений")
        assertEquals(listOf(3, 6, 8), before.oMoves)
        assertTrue(before.status is GameStatus.Playing, "Контроль: линий нет — X{2,5,7}, O{3,6,8}")

        vm.onIntent(UiIntent.UseGiftUndo)
        val s = vm.uiState.value
        assertEquals(
            listOf(0, 2, 5), s.xMoves,
            "QA-14-02: история должна откатиться к состоянию ПЕРЕД раундом — X@0 исчез по отменённому X@7"
        )
        assertEquals(
            listOf(1, 3, 6), s.oMoves,
            "QA-14-02: O@1 исчез по отменённому O@8 — должен быть восстановлен"
        )
        assertEquals(CellState.X, s.board[0], "AC-GIFT-11: исчезнувшая фигура X@0 восстановлена Undo")
        assertEquals(CellState.O, s.board[1], "AC-GIFT-11: исчезнувшая фигура O@1 восстановлена Undo")
        assertEquals(CellState.X, s.board[2])
        assertEquals(CellState.X, s.board[5])
        assertEquals(CellState.O, s.board[3])
        assertEquals(CellState.O, s.board[6])
        assertEquals(CellState.EMPTY, s.board[7])
        assertEquals(CellState.EMPTY, s.board[8])
        assertTrue(s.status is GameStatus.Playing)
    }

    /**
     * Консистентность подсветки старейшей фигуры (AC-04/AC-F4 × AC-GIFT-09): пока пресет форы
     * на доске — пульсация указывает на него (старейшая фигура); после FIFO-поглощения —
     * на истинно старейшую X@0 (history.first()), а не на опустевший центр.
     */
    @Test
    fun `vanishingOldestFigureIndex points at preset while on board then at true oldest after consumption`() =
        runTest(dispatcher) {
            val vm = makeVm(
                prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(headStart = true))),
                bot = mockBot(1, 2, 3)
            )
            vm.onIntent(UiIntent.CampaignLevelSelect(2))
            vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // X@0, O@1
            vm.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle() // X@5 → X={4,0,5} = 3 = лимит
            val s1 = vm.uiState.value
            assertEquals(
                4, s1.vanishingOldestFigureIndex,
                "Пресет на доске — старейшая фигура, пульсация указывает на него (AC-GIFT-09)"
            )
            vm.onIntent(UiIntent.CellClicked(7)); advanceUntilIdle() // X@7 → FIFO съедает пресет; O@3
            val s2 = vm.uiState.value
            assertEquals(CellState.EMPTY, s2.board[4], "Пресет съеден FIFO")
            assertEquals(
                0, s2.vanishingOldestFigureIndex,
                "После поглощения пресета пульсация указывает на истинно старейшую X@0 (history.first)"
            )
        }

    /**
     * КРАСНЫЙ репро-тест — БАГ QA-14-03 (тот же класс, что QA-14-01): после поглощения пресета
     * игрок заново занимает освобождённый центр (X@4). Движок отдаёт слоту пресета АБСОЛЮТНЫЙ
     * приоритет FIFO (CampaignEngine.presetOnBoard, условие `it != index`): следующий ход X@0
     * съедает X@4 (слот), а НЕ history.first()=5. Условие фикса `history.first() == removed`
     * НЕ срабатывает → запись исчезнувшего X@4 остаётся в истории: xMoves=[5,7,4,0] против
     * доски X={5,7,0} — инвариант «запись истории ↔ фигура на доске» сломан ВТОРИЧНО
     * (снова под угрозой Undo-replay, doomed-логика BotEngine, vanishingOldestFigureIndex).
     * Ожидание ниже = инвариант FEAT-08 + AC-GIFT-09; тест остаётся красным до фикса Петровича.
     */
    @Test
    fun `re-occupying the consumed preset slot keeps history mirrored with the board`() = runTest(dispatcher) {
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(headStart = true))),
            bot = mockBot(1, 2, 3, 6, 8)
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(2)) // L2 — VANISHING_3X3, лимит 3
        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // X@0, O@1
        vm.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle() // X@5, O@2
        vm.onIntent(UiIntent.CellClicked(7)); advanceUntilIdle() // X@7 → FIFO съедает пресет@4; O@3
        assertEquals(CellState.EMPTY, vm.uiState.value.board[4], "Пресет съеден FIFO")
        vm.onIntent(UiIntent.CellClicked(4)); advanceUntilIdle() // X@4 заново в центр → съедает X@0; O@6 → съедает O@1
        val s2 = vm.uiState.value
        assertEquals(CellState.X, s2.board[4], "Новый X@4 выжил — слот исключён движком условием 'it != index'")
        assertEquals(CellState.EMPTY, s2.board[0], "Истинно старейший X@0 съеден FIFO")
        assertEquals(listOf(5, 7, 4), s2.xMoves, "Контроль: после повторного занятия история зеркалит доску")
        vm.onIntent(UiIntent.CellClicked(0)); advanceUntilIdle() // X@0 → FIFO съедает слот X@4 (приоритет); O@1 → съедает O@2
        val s3 = vm.uiState.value
        assertEquals(CellState.EMPTY, s3.board[4], "QA-14-03: движок отдаёт приоритет FIFO слоту пресета")
        assertEquals(CellState.X, s3.board[0], "Новый X@0 выжил")
        assertEquals(
            listOf(5, 7, 0), s3.xMoves,
            "QA-14-03: запись исчезнувшего X@4 обязана быть удалена — xMoves зеркалит доску X={5,7,0}"
        )
        assertEquals(listOf(3, 6, 1), s3.oMoves, "Контроль: история O консистентна (removed==first)")
    }
}