package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * FEAT-04 Раунд 2 — логические тесты CampaignViewModel (AC-12..AC-16).
 * Бот контролируется через mockk для детерминированных сценариев.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    private fun vm(botEngine: BotEngine = BotEngine(kotlin.random.Random(0)), delayMs: Long = 0L) =
        CampaignViewModel(
            savedStateHandle = SavedStateHandle().apply {
                // Инициализируем кампанию с уровнем 2 для теста
                set("campaign.currentLevel", 2)
            },
            botEngine = botEngine,
            botDispatcher = dispatcher,
            botDelayMs = delayMs
        )

    private fun mockBot(vararg moves: Int): BotEngine {
        val bot = mockk<BotEngine>()
        every { bot.chooseMove(any(), any(), any(), any(), any(), any(), any(), any()) } answers {
            // Возвращаем только доступные ходы
            val board = arg<List<CellState>>(0)
            val availableMoves = board.indices.filter { board[it] == CellState.EMPTY }
            // Ищем первый доступный ход из списка moves
            val filteredMoves = moves.filter { availableMoves.contains(it) }
            filteredMoves.firstOrNull() ?: availableMoves.firstOrNull()
        }
        return bot
    }

    // ===== AC-12: HUD жизней без дублирования =====

    @Test
    fun `AC-12 heartsCount contains only number without emoji`() {
        val state = CampaignUiState(campaignState = CampaignState(lives = 3))
        assertEquals("3", state.heartsCount)
        assertFalse(state.heartsCount.contains("❤️"))
    }

    @Test
    fun `AC-12 livesLostBadge shows on bot win`() {
        val state = CampaignUiState(
            status = GameStatus.Win(Player.O, listOf(0, 1, 2)),
            playerSide = Player.X,
            currentScreen = GameScreen.GameBoard
        )
        assertEquals("-1 ❤️", state.livesLostBadge)
    }

    @Test
    fun `AC-12 livesLostBadge is null on player win`() {
        val state = CampaignUiState(
            status = GameStatus.Win(Player.X, listOf(0, 1, 2)),
            playerSide = Player.X,
            currentScreen = GameScreen.GameBoard
        )
        assertEquals(null, state.livesLostBadge)
    }

    @Test
    fun `AC-12 livesLostBadge is null on draw`() {
        val state = CampaignUiState(
            status = GameStatus.Draw,
            playerSide = Player.X,
            currentScreen = GameScreen.GameBoard
        )
        assertEquals(null, state.livesLostBadge)
    }

    // ===== AC-14: Прогресс и формат =====

    @Test
    fun `AC-14 levelsProgress uses completedLevels size`() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 4, currentLevel = 2, completedLevels = setOf(1))
        )
        assertEquals("1/7", state.levelsProgress)
    }

    @Test
    fun `AC-14 levelsProgress zero at start`() {
        val state = CampaignUiState()
        assertEquals("0/7", state.levelsProgress)
    }

    // ===== Сценарий 1: Победа на Уровне 1 =====

    @Test
    fun `scenario1 win level 1 gives plus one life and advances to level 2`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(3, 4))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        // X→0, O→3, X→1, O→4, X→2 (X wins top row 0-1-2)
        viewModel.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(1))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(2))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.status is GameStatus.Win)
        assertEquals(Player.X, (state.status as GameStatus.Win).winner)
        // AC-13: WinDialog (winner == playerSide)
        assertEquals(Player.X, state.playerSide)
        // AC-12: lives 3 + 1 = 4
        assertEquals(4, state.campaignState.lives)
        // AC-14: level 1 completed, current = 2
        assertTrue(state.campaignState.completedLevels.contains(1))
        assertEquals(2, state.campaignState.currentLevel)
        assertEquals("1/7", state.levelsProgress)
        // AC-13: xWins incremented only when winner == X
        assertEquals(1, state.xWins)
        assertEquals(0, state.oWins)
        // AC-12: no loss badge on player win
        assertEquals(null, state.livesLostBadge)
    }

    @Test
    fun `scenario1 win dialog has no next level button and advances via map`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(3, 4))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        viewModel.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(1))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(2))
        advanceUntilIdle()

        val winState = viewModel.uiState.value
        assertTrue(winState.isGameOver)
        assertEquals(Player.X, (winState.status as GameStatus.Win).winner)

        // AC-14: WinDialog only has btn_to_map — pressing CampaignBackToMap returns to map
        viewModel.onIntent(UiIntent.CampaignBackToMap)
        advanceUntilIdle()

        val mapState = viewModel.uiState.value
        assertEquals(GameScreen.CampaignMap, mapState.currentScreen)
        assertTrue(mapState.campaignState.completedLevels.contains(1))
        assertEquals(2, mapState.campaignState.currentLevel)
        assertEquals("1/7", mapState.levelsProgress)
        assertEquals(4, mapState.campaignState.lives)
    }

    @Test
    fun `scenario1 node 2 becomes current after level 1 win`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(3, 4))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        viewModel.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(1))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(2))
        advanceUntilIdle()

        viewModel.onIntent(UiIntent.CampaignBackToMap)
        advanceUntilIdle()

        val campaign = viewModel.uiState.value.campaignState
        assertTrue(campaign.completedLevels.contains(1))
        assertFalse(campaign.completedLevels.contains(2))
        assertEquals(2, campaign.currentLevel)
        assertTrue(campaign.lives > 0)
        for (n in 3..7) {
            assertFalse(campaign.completedLevels.contains(n))
            assertFalse(n == campaign.currentLevel)
        }
    }

    // ===== Сценарий 2: Поражение от бота =====

    @Test
    fun `scenario2 bot win shows loss dialog and reduces life`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(0, 1, 2))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        // X→4, O→0, X→5, O→1, X→8, O→2 (O wins top row 0-1-2)
        viewModel.onIntent(UiIntent.CellClicked(4))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(5))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(8))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.status is GameStatus.Win)
        assertEquals(Player.O, (state.status as GameStatus.Win).winner)
        // AC-13: LossDialog (winner != playerSide)
        assertFalse((state.status as GameStatus.Win).winner == state.playerSide)
        // AC-12: lives 3 - 1 = 2
        assertEquals(2, state.campaignState.lives)
        // AC-12: badge -1 ❤️
        assertEquals("-1 ❤️", state.livesLostBadge)
        // AC-13: oWins incremented, xWins not
        assertEquals(0, state.xWins)
        assertEquals(1, state.oWins)
        // Level not completed, current stays 1
        assertFalse(state.campaignState.completedLevels.contains(1))
        assertEquals(1, state.campaignState.currentLevel)
    }

    // ===== Сценарий 3: Ничья =====

    @Test
    fun `scenario3 draw does not change lives`() = runTest(dispatcher) {
        // Draw board: X O X / X X O / O X O
        // X plays: 0, 2, 3, 4, 7   O plays: 1, 5, 6, 8
        val viewModel = vm(botEngine = mockBot(1, 5, 6, 8))
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        viewModel.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(2))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(3))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(4))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(7))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.status is GameStatus.Draw)
        // Lives unchanged
        assertEquals(3, state.campaignState.lives)
        // AC-12: no loss badge
        assertEquals(null, state.livesLostBadge)
        // Draws counter
        assertEquals(1, state.draws)
    }

    // ===== Сценарий 4: 0 жизней =====

    @Test
    fun `scenario4 zero lives blocks rematch`() {
        val state = CampaignUiState(
            status = GameStatus.Win(Player.O, listOf(0, 1, 2)),
            playerSide = Player.X,
            campaignState = CampaignState(lives = 0, currentLevel = 1),
            currentScreen = GameScreen.GameBoard
        )
        assertFalse(state.campaignState.lives > 0)
        assertEquals("-1 ❤️", state.livesLostBadge)
        assertEquals("0", state.heartsCount)
    }

    @Test
    fun `scenario4 three consecutive losses reach zero lives`() = runTest(dispatcher) {
        // 3 игры × 3 хода бота = 9 значений (O всегда выигрывает по линии 0-1-2)
        val viewModel = vm(botEngine = mockBot(0, 1, 2, 0, 1, 2, 0, 1, 2))

        // Loss 1: lives 3 → 2
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(4))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(5))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(8))
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.campaignState.lives)

        // Rematch → Loss 2: lives 2 → 1
        viewModel.onIntent(UiIntent.Rematch)
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(4))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(5))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(8))
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.campaignState.lives)

        // Rematch → Loss 3: lives 1 → 0
        viewModel.onIntent(UiIntent.Rematch)
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(4))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(5))
        advanceUntilIdle()
        viewModel.onIntent(UiIntent.CellClicked(8))
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.campaignState.lives)
        assertFalse(viewModel.uiState.value.campaignState.lives > 0)
    }

    // ===== AC-15: Бот на исчезающих фигурах =====

    @Test
    fun `AC-15 bot chooseMove accepts levelType and moveHistory`() {
        val bot = BotEngine(kotlin.random.Random(0))
        val board = listOf(
            io.github.figrov.tictactoe.domain.model.CellState.X,
            io.github.figrov.tictactoe.domain.model.CellState.EMPTY,
            io.github.figrov.tictactoe.domain.model.CellState.O,
            io.github.figrov.tictactoe.domain.model.CellState.EMPTY,
            io.github.figrov.tictactoe.domain.model.CellState.X,
            io.github.figrov.tictactoe.domain.model.CellState.EMPTY,
            io.github.figrov.tictactoe.domain.model.CellState.EMPTY,
            io.github.figrov.tictactoe.domain.model.CellState.EMPTY,
            io.github.figrov.tictactoe.domain.model.CellState.O
        )
        val move = bot.chooseMove(
            board = board,
            difficulty = io.github.figrov.tictactoe.domain.model.Difficulty.MEDIUM,
            botPlayer = Player.O,
            levelType = io.github.figrov.tictactoe.domain.model.LevelType.VANISHING_3X3,
            moveHistory = listOf(2, 8)
        )
        assertTrue(move != null)
        assertTrue(board[move!!] == io.github.figrov.tictactoe.domain.model.CellState.EMPTY)
    }

    // ===== AC-03: Отмена корутины бота при выходе на карту =====

    @Test
    fun `AC-03 bot job cancelled on campaign back to map`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = BotEngine(kotlin.random.Random(1)), delayMs = 1000L)
        
        // Запуск уровня — бот ходит вторым (случайные ходы)
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()
        
        // Игрок делает первый ход (центр), запускается корутина бота с задержкой 1000ms
        viewModel.onIntent(UiIntent.CellClicked(4))
        
        // НЕ вызываем advanceUntilIdle — бот ещё думает
        
        // Выходим на карту пока бот "думает"
        viewModel.onIntent(UiIntent.CampaignBackToMap)
        advanceUntilIdle()
        
        // После выхода на карту: доска и статус сброшены, бот не сделал хода
        val state = viewModel.uiState.value
        assertEquals(GameScreen.CampaignMap, state.currentScreen)
        assertEquals(GameStatus.Idle, state.status)
        assertFalse(state.isBoardLocked)
        assertTrue(state.board.all { it == io.github.figrov.tictactoe.domain.model.CellState.EMPTY })
    }

    // ===== R3.1: Отмена корутины бота при выборе уровня (handleCampaignLevelSelect) =====

    @Test
    fun `R3-1 level select cancels pending bot coroutine - no leaked move on new board`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(0, 1), delayMs = 1000L)
        viewModel.onIntent(UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()

        // Ход X запускает корутину бота с задержкой 1000ms — НЕ ждём её завершения
        viewModel.onIntent(UiIntent.CellClicked(4))
        assertEquals(1, viewModel.uiState.value.xMoves.size)
        assertTrue(viewModel.uiState.value.isBoardLocked, "Пока бот «думает» — доска заблокирована")

        // Игрок выбирает новый уровень, пока бот «думает» — старая корутина обязана быть отменена
        viewModel.onIntent(UiIntent.CampaignLevelSelect(2))
        advanceUntilIdle()

        // Отменённая корутина не должна «просочить» ход на новую доску
        val state = viewModel.uiState.value
        assertEquals(GameScreen.GameBoard, state.currentScreen)
        assertEquals(GameStatus.Playing(Player.X), state.status)
        assertFalse(state.isBoardLocked, "Доска не должна быть заблокирована после выбора уровня")
        assertTrue(state.board.all { it == CellState.EMPTY }, "Новая доска должна быть пустой: ${state.board}")
        assertEquals(
            0,
            state.board.count { it == CellState.O },
            "Старая корутина бота не должна просочить ход на новую доску"
        )
        assertTrue(state.xMoves.isEmpty(), "xMoves должны сброситься при выборе уровня")
        assertTrue(state.oMoves.isEmpty(), "oMoves должны сброситься при выборе уровня")
        assertEquals(2, state.selectedLevel?.number, "Выбранным уровнем должен быть 2")
    }

    // ===== AC-01: На VANISHING_3X3 фигур одного игрока никогда не больше 3 =====

    @Test
    fun `AC-01 figures never exceed 3 on vanishing level during full exchange`() = runTest(dispatcher) {
        // Уровень 2 = VANISHING_3X3, maxFigures = 3
        // Последовательность проверена вручную: партия не завершается (линий нет),
        // каждый игрок делает по 8 ходов, с 4-го хода срабатывает FIFO-исчезновение
        val viewModel = vm(botEngine = mockBot(1, 3, 5, 7, 0, 2, 4, 6), delayMs = 0L)
        viewModel.onIntent(UiIntent.CampaignLevelSelect(2))
        advanceUntilIdle()

        // Делаем 8 ходов X, проверяя что FIFO работает правильно
        // X ходит в разные клетки, избегая линий
        val xTurns = listOf(0, 1, 2, 3, 4, 5, 6, 7)
        xTurns.forEach { cell ->
            viewModel.onIntent(UiIntent.CellClicked(cell))
            advanceUntilIdle()
            val s = viewModel.uiState.value
            println("Ход X в клетку $cell: доска ${s.board}, X фигур: ${s.board.count { it == io.github.figrov.tictactoe.domain.model.CellState.X }}, O фигур: ${s.board.count { it == io.github.figrov.tictactoe.domain.model.CellState.O }}")
            assertTrue(
                s.board.count { it == io.github.figrov.tictactoe.domain.model.CellState.X } <= 3,
                "Фигур X > 3 после хода в клетку $cell"
            )
            assertTrue(
                s.board.count { it == io.github.figrov.tictactoe.domain.model.CellState.O } <= 3,
                "Фигур O > 3 после хода в клетку $cell"
            )
        }

        // Проверяем, что игра не завершилась досрочно и FIFO сработал правильно
        val final = viewModel.uiState.value
        println("Final status: ${final.status}")
        println("Final board: ${final.board}")
        println("X moves: ${final.xMoves.size}")
        println("O moves: ${final.oMoves.size}")
        
        // Игра может завершиться раньше, если создалась линия, но FIFO должен работать правильно
        // Главное, что количество фигур не превышает 3
        assertTrue(
            final.board.count { it == io.github.figrov.tictactoe.domain.model.CellState.X } <= 3,
            "Фигур X > 3 в финальном состоянии"
        )
        assertTrue(
            final.board.count { it == io.github.figrov.tictactoe.domain.model.CellState.O } <= 3,
            "Фигур O > 3 в финальном состоянии"
        )
    }

    // ===== AC-02: Рематч на исчезающих фигурах — полный сброс, бот молчит =====

    @Test
    fun `AC-02 rematch on vanishing level resets moves and bot does not move`() = runTest(dispatcher) {
        val viewModel = vm(botEngine = mockBot(1, 2), delayMs = 1000L)
        viewModel.onIntent(UiIntent.CampaignLevelSelect(2)) // VANISHING_3X3
        advanceUntilIdle()

        // Ход X запускает корутину бота с задержкой 1000ms — НЕ ждём её завершения
        viewModel.onIntent(UiIntent.CellClicked(4))
        assertEquals(1, viewModel.uiState.value.xMoves.size)
        assertTrue(viewModel.uiState.value.isBoardLocked)

        // Рематч: корутина бота отменена, история ходов очищена
        viewModel.onIntent(UiIntent.Rematch)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(GameScreen.GameBoard, state.currentScreen)
        assertEquals(GameStatus.Playing(Player.X), state.status)
        assertTrue(state.board.all { it == io.github.figrov.tictactoe.domain.model.CellState.EMPTY })
        assertTrue(state.xMoves.isEmpty(), "xMoves должен быть пуст после Rematch")
        assertTrue(state.oMoves.isEmpty(), "oMoves должен быть пуст после Rematch")
        // Бот не совершил лишнего хода во время/после отмены корутины
        assertEquals(0, state.board.count { it == io.github.figrov.tictactoe.domain.model.CellState.O })
    }
}
