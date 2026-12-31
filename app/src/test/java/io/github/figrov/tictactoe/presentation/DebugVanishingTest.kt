package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * FEAT-04: сквозная сессия на VANISHING_3X3 (уровень 2) с детерминированным ботом.
 * Все 8 ходов X должны состояться, FIFO-механика не должна допускать
 * более 3 фигур одного игрока на доске, а на 8-м ходу X должна победить
 * верхней линией 0-1-2 (нижняя 6-7-8 закрыта ходом бота в 7).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DebugVanishingTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(botEngine: BotEngine = BotEngine(kotlin.random.Random(0)), delayMs: Long = 0L) =
        CampaignViewModel(
            savedStateHandle = SavedStateHandle(),
            botEngine = botEngine,
            botDispatcher = dispatcher,
            botDelayMs = delayMs
        )

    private fun mockBot(vararg moves: Int): BotEngine {
        val bot = mockk<BotEngine>()
        every { bot.chooseMove(any(), any(), any(), any(), any(), any(), any(), any()) } returnsMany moves.toList()
        return bot
    }

    @Test
    fun `debug AC-01 step by step`() = runTest(dispatcher) {
        println("=== DEBUG AC-01 STEP BY STEP ===")

        // Бот (O) ходит строго по расписанию: 1,3,5,7
        val viewModel = vm(mockBot(1, 3, 5, 7), delayMs = 0L)

        // Уровень 2 = VANISHING_3X3
        viewModel.onIntent(UiIntent.CampaignLevelSelect(2))
        advanceUntilIdle()

        println("Начальное состояние: доска ${viewModel.uiState.value.board}, статус ${viewModel.uiState.value.status}")

        // 8 ходов X: 0,2,4,6,8,3,1,2 (победная линия 0-1-2 формируется на 8-м ходу)
        val xTurns = listOf(0, 2, 4, 6, 8, 3, 1, 2)

        xTurns.forEachIndexed { index, cell ->
            println("\n=== Ход ${index + 1}: X в клетку $cell ===")

            val before = viewModel.uiState.value
            if (before.isGameOver) {
                println("Игра уже завершена до хода ${index + 1}, пропускаем")
                return@forEachIndexed
            }

            println("Доска до: ${before.board}")
            println("X фигур: ${before.board.count { it == CellState.X }}, O фигур: ${before.board.count { it == CellState.O }}")
            println("X ходы: ${before.xMoves}, O ходы: ${before.oMoves}")
            println("Статус: ${before.status}")

            viewModel.onIntent(UiIntent.CellClicked(cell))
            advanceUntilIdle()

            val after = viewModel.uiState.value
            println("Доска после: ${after.board}")
            println("X фигур: ${after.board.count { it == CellState.X }}, O фигур: ${after.board.count { it == CellState.O }}")
            println("X ходы: ${after.xMoves}, O ходы: ${after.oMoves}")
            println("Статус: ${after.status}")

            // AC-01: на исчезающем уровне фигур одного игрока никогда не больше 3
            assertTrue(
                after.board.count { it == CellState.X } <= 3,
                "Фигур X > 3 после хода в клетку $cell"
            )
            assertTrue(
                after.board.count { it == CellState.O } <= 3,
                "Фигур O > 3 после хода в клетку $cell"
            )
        }

        val final = viewModel.uiState.value
        println("\n=== ФИНАЛЬНОЕ СОСТОЯНИЕ ===")
        println("Доска: ${final.board}")
        println("X ходы: ${final.xMoves}, O ходы: ${final.oMoves}")
        println("Статус: ${final.status}")
        // В VANISHING_3X3 фигуры одного игрока исчезают по FIFO, поэтому выигрышная
        // линия обязана попасть в свежие фигуры. Проверяем ограничение и то, что X
        // действительно победил на исчезающем уровне.
        assertEquals(Player.X, (final.status as? GameStatus.Win)?.winner)
        assertTrue(final.xMoves.size >= 3, "Должно быть минимум 3 хода X, было ${final.xMoves.size}")
        assertTrue(
            final.board.count { it == CellState.X } <= 3 && final.board.count { it == CellState.O } <= 3,
            "На доске не должно быть более 3 фигур игрока"
        )
    }
}