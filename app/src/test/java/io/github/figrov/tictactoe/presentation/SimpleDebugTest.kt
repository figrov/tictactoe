package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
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

@OptIn(ExperimentalCoroutinesApi::class)
class SimpleDebugTest {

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
    fun `simple test - just check basic functionality`() = runTest(dispatcher) {
        println("=== SIMPLE TEST ===")
        
        // Создаем ViewModel с ботом, который ходит в клетки 1,2,3
        val viewModel = vm(mockBot(1, 2, 3), delayMs = 0L)
        
        // Выбираем уровень VANISHING_3X3 (уровень 2)
        viewModel.onIntent(UiIntent.CampaignLevelSelect(2))
        advanceUntilIdle()
        
        println("После выбора уровня:")
        println("Доска: ${viewModel.uiState.value.board}")
        println("X ходы: ${viewModel.uiState.value.xMoves}")
        println("O ходы: ${viewModel.uiState.value.oMoves}")
        println("Статус: ${viewModel.uiState.value.status}")
        
        // Делаем первый ход
        viewModel.onIntent(UiIntent.CellClicked(0))
        advanceUntilIdle()
        
        println("\nПосле первого хода:")
        println("Доска: ${viewModel.uiState.value.board}")
        println("X ходы: ${viewModel.uiState.value.xMoves}")
        println("O ходы: ${viewModel.uiState.value.oMoves}")
        println("Статус: ${viewModel.uiState.value.status}")
        
        // Проверяем, что X сделал ход
        assertEquals(1, viewModel.uiState.value.xMoves.size)
        assertEquals(0, viewModel.uiState.value.xMoves[0])
        
        // Проверяем, что на доске есть 1 фигура X
        assertEquals(1, viewModel.uiState.value.board.count { it == CellState.X })
    }
}