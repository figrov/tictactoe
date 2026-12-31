package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.ads.AdResult
import io.github.figrov.tictactoe.domain.ads.RewardedAdPlayer
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.GameRules
import io.github.figrov.tictactoe.domain.gift.PendingBuffs
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.storage.GiftPersistedState
import io.github.figrov.tictactoe.domain.storage.GiftPrefs
import io.github.figrov.tictactoe.domain.storage.InMemoryGiftPrefs
import io.github.figrov.tictactoe.domain.storage.InMemoryRatingStorage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-15 (SPEC §3.1, AC-15-04) — QA: BotEngine overrides лимитов фигур.
 *
 * Ключевая проверочная пара «бафф «Запасная фигура +1»» × VANISHING-симуляция:
 * 1) ViewModel обязан передавать `maxFiguresOverride`/`opponentMaxFiguresOverride`
 *    с учётом +1 (бафф) в `BotEngine.chooseMove` — иначе бот симулирует FIFO с базовым
 *    лимитом и «съедает» не те фигуры;
 * 2) сам движок при корректном лимите вытесняет строго старейшую фигуру: детерминированная
 *    позиция 9×9, где выигрышная пятёрка держится на старейшей фигуре очереди —
 *    с баффом (лимит 7) бот находит победу, без баффа (лимит 6) старейшая вытесняется
 *    раньше, чем пятёрка собрана, и победы не существует.
 *
 * Детерминизм: giftRandom = Random(seed), giftClock заморожен, botEngine = mockk с
 * захватом аргументов (arg(index) — устоявшийся паттерн проекта) / реальный BotEngine
 * (Random(0)) для domain-сценария.
 */
/** Сентинел «chooseMove не вызывался» (Int.MIN_VALUE не является лимитом фигур). */
private val NOT_CALLED = Int.MIN_VALUE

@OptIn(ExperimentalCoroutinesApi::class)
class Feat15BotOverrideTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeAdPlayer : RewardedAdPlayer {
        override suspend fun showRewardedAd(): AdResult = AdResult.REWARD_EARNED
    }

    /** Перехват аргументов chooseMove, переданных ViewModel'ом (паттерн arg(index)). */
    private class BotCallCapture {
        var calls = 0
        var maxFiguresOverride: Int = NOT_CALLED
        var opponentMaxFiguresOverride: Int = NOT_CALLED
    }

    private fun makeVm(
        prefs: GiftPrefs,
        bot: BotEngine,
        seed: Int = 0
    ) = CampaignViewModel(
        savedStateHandle = SavedStateHandle(),
        botEngine = bot,
        botDispatcher = dispatcher,
        botDelayMs = 0L,
        ratingStorage = InMemoryRatingStorage(),
        giftRandom = Random(seed),
        giftClock = { 0L },
        giftPrefs = prefs,
        adPlayer = FakeAdPlayer()
    )

    /** BotEngine-mock, перехватывающий overrides лимитов, переданные ViewModel'ом. */
    private fun capturingBot(cap: BotCallCapture): BotEngine {
        val bot = mockk<BotEngine>()
        every {
            bot.chooseMove(
                any(), any(), any(), any(), any(), any(), any(), any()
            )
        } answers {
            cap.calls += 1
            cap.maxFiguresOverride = arg<Int?>(6) ?: NOT_CALLED
            cap.opponentMaxFiguresOverride = arg<Int?>(7) ?: NOT_CALLED
            val board = arg<List<CellState>>(0)
            board.indices.first { board[it] == CellState.EMPTY }
        }
        return bot
    }

    // ===== 1. ViewModel: бафф «+1 фигура» расширяет ОБА override'а, уходящих в chooseMove =====

    @Test
    fun `AC-15-04 extra figure buff raises both overrides passed into chooseMove`() = runTest(dispatcher) {
        val cap = BotCallCapture()
        val vm = makeVm(
            prefs = InMemoryGiftPrefs(GiftPersistedState(buffs = PendingBuffs(extraFigure = true))),
            bot = capturingBot(cap)
        )
        vm.onIntent(UiIntent.CampaignLevelSelect(2)) // L2 — VANISHING_3X3, базовый лимит 3
        vm.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()

        assertEquals(1, cap.calls, "chooseMove вызван ровно один раз (ответ бота)")
        assertEquals(4, cap.maxFiguresOverride, "maxFiguresOverride = 3 + 1 (бафф) = 4, а не базовые 3")
        assertEquals(
            4, cap.opponentMaxFiguresOverride,
            "opponentMaxFiguresOverride = 4 — FIFO-симуляция ИИ считается с правильным лимитом"
        )
        // INV-15-1 держится и после полного раунда с расширенным лимитом
        val s = vm.uiState.value
        assertEquals(4, s.figuresLimit)
        val boardX = s.board.indices.filter { s.board[it] == CellState.X }.toSet()
        assertEquals(boardX, s.xMoves.toSet(), "очередь X ⇔ фигуры X на доске")
    }

    @Test
    fun `AC-15-04 without buff base figure limits are passed into chooseMove`() = runTest(dispatcher) {
        val cap = BotCallCapture()
        val vm = makeVm(prefs = InMemoryGiftPrefs(), bot = capturingBot(cap))
        vm.onIntent(UiIntent.CampaignLevelSelect(2)) // L2 — VANISHING_3X3, баффа нет
        vm.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()

        assertEquals(1, cap.calls, "chooseMove вызван ровно один раз (ответ бота)")
        assertEquals(3, cap.maxFiguresOverride, "Без баффа уходит базовый лимит 3")
        assertEquals(3, cap.opponentMaxFiguresOverride, "Оппоненту — тот же базовый лимит 3")
    }

    @Test
    fun `AC-15-04 classic level passes null overrides without FIFO`() = runTest(dispatcher) {
        val cap = BotCallCapture()
        val vm = makeVm(prefs = InMemoryGiftPrefs(), bot = capturingBot(cap))
        vm.onIntent(UiIntent.CampaignLevelSelect(1)) // L1 — CLASSIC_3X3
        vm.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()

        assertEquals(1, cap.calls, "chooseMove вызван ровно один раз (ответ бота)")
        // calls == 1 ⇒ NOT_CALLED-сентинел означает ровно «override = null»
        assertTrue(
            cap.maxFiguresOverride == NOT_CALLED,
            "На классике FIFO нет — maxFiguresOverride должен быть null"
        )
        assertTrue(
            cap.opponentMaxFiguresOverride == NOT_CALLED,
            "На классике FIFO нет — opponentMaxFiguresOverride должен быть null"
        )
    }

    // ===== 2. Domain: override реально меняет FIFO-симуляцию бота (детерминированная 9×9) =====
    //
    // L6 VANISHING_9X9: win 5, базовый лимит 6 (FEAT-13). У бота — ЧЕТВЁРКА 36-37-38-39,
    // причём старейшая фигура очереди (36) — её ГЛАВА. Клетка 40 доводит пятёрку, но только
    // если 6-я фигура не вытеснит 36. Бафф «+1» (лимит 7) вытеснения не даёт.

    /** Позиция: O-четвёрка 36-39 + O@60/75, X-колонка 5/14/23 (без угроз при win 5). */
    private fun vanishing9x9Setup(): Triple<List<CellState>, List<Int>, List<Int>> {
        val board = MutableList(81) { CellState.EMPTY }.also {
            it[36] = CellState.O
            it[37] = CellState.O
            it[38] = CellState.O
            it[39] = CellState.O
            it[60] = CellState.O
            it[75] = CellState.O
            it[5] = CellState.X
            it[14] = CellState.X
            it[23] = CellState.X
        }
        val oHistory = listOf(36, 37, 38, 39, 60, 75) // head = 36 — в четвёрке
        val xHistory = listOf(5, 14, 23)
        return Triple(board, oHistory, xHistory)
    }

    @Test
    fun `AC-15-04 with +1 buff override bot finds the win the base FIFO limit would eat`() {
        val (board, oHistory, xHistory) = vanishing9x9Setup()

        // Движковый уровень: лимит напрямую меняет исход вытеснения
        val base = CampaignEngine.evaluateVanishingBoard(
            board, Player.O, 40, LevelType.VANISHING_9X9, oHistory
        )
        assertEquals(
            36, (base?.removedFigureIndex ?: -1),
            "Базовый лимит 6: 6-я фигура вытесняет СТАРЕЙШУЮ O@36 — главу четвёрки"
        )
        val buffed = CampaignEngine.evaluateVanishingBoard(
            board, Player.O, 40, LevelType.VANISHING_9X9, oHistory, 7
        )
        assertNull(buffed?.removedFigureIndex, "Лимит 7 (+1 бафф): вытеснения нет, все 6 фигур живы")
        assertEquals(CellState.O, buffed?.board?.get(36), "O@36 дожила до сборки пятёрки")

        // Бот-уровень: с правильным лимитом ИИ видит немедленную победу и играет её
        val move = BotEngine(Random(0)).chooseMove(
            board,
            Difficulty.UNBEATABLE,
            Player.O,
            LevelType.VANISHING_9X9,
            moveHistory = oHistory,
            opponentHistory = xHistory,
            maxFiguresOverride = 7,
            opponentMaxFiguresOverride = 7
        )
        assertEquals(40, move, "Бот с лимитом 7 находит победу 36-37-38-39-40 (приоритет 1)")
    }

    @Test
    fun `AC-15-04 without buff the base limit evicts the oldest before the five is built`() {
        val (board, oHistory, xHistory) = vanishing9x9Setup()

        val move = BotEngine(Random(0)).chooseMove(
            board,
            Difficulty.UNBEATABLE,
            Player.O,
            LevelType.VANISHING_9X9,
            moveHistory = oHistory,
            opponentHistory = xHistory
        )
        assertNotNull(move, "Ход есть — партия жива")
        // При базовом лимите 6 ЛЮБОЙ 6-й ход O вытесняет O@36 — пятёрки не собрать
        val after = CampaignEngine.evaluateVanishingBoard(
            board, Player.O, move!!, LevelType.VANISHING_9X9, oHistory
        )
        assertNotNull(after, "Ход бота валиден для движка")
        val status = GameRules.evaluate(after!!.board, 5)
        assertTrue(
            status !is GameStatus.Win,
            "Без баффа победа через 40 невозможна: старейшая фигура съедается FIFO ($status)"
        )
    }
}
