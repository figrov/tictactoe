package com.example.game.ui

import androidx.compose.ui.platform.testTag

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.game.domain.GameBoard
import com.example.game.domain.GameState
import com.example.game.ui.ActionButton
import com.example.game.ui.ActionButtons
import com.example.game.domain.CellState
import com.example.game.domain.Player
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.presentation.UiIntent
import com.example.game.presentation.UiState

/**
 * Основной экран игры
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicTacToeScreen(
    viewModel: TicTacToeViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val gameState = uiState.gameState

    // Локальное состояние для отслеживания кликов по клеткам
    var clickedIndices by remember { mutableStateOf(emptySet<Int>()) }

    LaunchedEffect(clickedIndices) {
        // Сбрасываем кликнутые индексы через 300мс
        kotlinx.coroutines.delay(300)
        clickedIndices = emptySet()
    }

    // Определяем, какие клетки выигрываем
    val winningCells = uiState.board.isWinningCells ?: emptyList()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("tictactoe_main_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Экран приветствия (IDLE)
        AnimatedVisibility(
            visible = gameState is GameState.Idle,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier
                .fillMaxSize()
                .testTag("testTag_screen_idle")
        ) {
            IdleScreen(
                onStartGame = { viewModel.onIntent(UiIntent.StartGame) }
            )
        }

        // Игровой экран (PLAYING)
        AnimatedVisibility(
            visible = gameState is GameState.Playing,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier
                .fillMaxSize()
                .testTag("testTag_screen_playing")
        ) {
            PlayingScreen(
                uiState = uiState,
                onCellClick = { index ->
                    viewModel.onIntent(UiIntent.CellClicked(index))
                },
                onNewRound = { viewModel.onIntent(UiIntent.NewRound) },
                onNewGame = { viewModel.onIntent(UiIntent.NewGame) }
            )
        }

        // Экран завершения (GAME_OVER)
        AnimatedVisibility(
            visible = gameState is GameState.GameOver,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier
                .fillMaxSize()
                .testTag("testTag_screen_game_over")
        ) {
            GameOverScreen(
                uiState = uiState,
                onContinue = { viewModel.onIntent(UiIntent.ContinueGame) },
                onNewGame = { viewModel.onIntent(UiIntent.NewGame) }
            )
        }
    }

    // Основной контейнер экрана
    // (testTag уже добавлен к Box выше)
}

/**
 * Экран приветствия
 */
@Composable
fun IdleScreen(
    onStartGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Крестики-нолики",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .testTag("game_title")
        )

        Text(
            text = "Классическая игра для двоих",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 48.dp)
        )

        Box(modifier = Modifier.testTag("testTag_btn_start")) {
            ActionButton(
                text = "Начать игру",
                onClick = onStartGame,
                enabled = true,
                testTag = "testTag_btn_start"
            )
        }
    }
}

/**
 * Игровой экран (PLAYING)
 */
@Composable
fun PlayingScreen(
    uiState: UiState,
    onCellClick: (Int) -> Unit,
    onNewRound: () -> Unit,
    onNewGame: () -> Unit,
    modifier: Modifier = Modifier
) {
Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("playing_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        // Заголовок
        StatusMessage(
            message = uiState.message,
            modifier = Modifier
                .padding(vertical = 8.dp)
                .testTag("testTag_indicator_turn")
        )

        // Счет
        ScoreDisplay(
            scoreX = uiState.scoreX,
            scoreO = uiState.scoreO,
            drawCount = uiState.drawCount,
            modifier = Modifier
                .testTag("score_display")
                .testTag("testTag_scores")
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Игровое поле
        GameBoard(
            cells = uiState.board.cells,
            winningCells = uiState.board.isWinningCells ?: emptyList(),
            onCellClick = onCellClick,
            isBoardLocked = uiState.isBoardLocked,
            isGameOverAnimating = uiState.isGameOverAnimating,
            modifier = Modifier
                .padding(16.dp)
                .testTag("game_board")
                .testTag("testTag_grid")
        )

        Spacer(modifier = Modifier.weight(1f))

        // Кнопки действий
        ActionButtons(
            gameState = uiState.gameState,
            onNewRound = onNewRound,
            onNewGame = onNewGame,
            modifier = Modifier.testTag("action_buttons")
        )
    }
}

/**
  * Экран завершения (GAME_OVER)
  */
@Composable
fun GameOverScreen(
    uiState: UiState,
    onContinue: () -> Unit,
    onNewGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Сообщение о результате
        val resultText = when (uiState.board.winner) {
            Player.X -> "Победил X!"
            Player.O -> "Победил O!"
            null -> "Ничья!"
        }

        val resultTag = if (uiState.board.winner != null) "testTag_text_winner" else "testTag_text_draw"
        Text(
            text = resultText,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .padding(bottom = 32.dp)
                .testTag(resultTag)
        )

        // Игровое поле с линией победы (показываем поле, чтобы игрок видел победу)
        GameBoard(
            cells = uiState.board.cells,
            winningCells = uiState.board.isWinningCells ?: emptyList(),
            onCellClick = { /* Игнорируем клики в GameOver */ },
            isBoardLocked = true, // Поле заблокировано
            isGameOverAnimating = true, // Показываем линию победы
            modifier = Modifier
                .size(300.dp)
                .padding(16.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Счет в конце игры
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "X: ${uiState.scoreX}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "O: ${uiState.scoreO}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Ничьи: ${uiState.drawCount}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface // Темный и контрастный цвет
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        // Кнопки
        ActionButton(
            text = "Продолжить",
            onClick = onContinue,
            enabled = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        ActionButton(
            text = "Новая игра",
            onClick = onNewGame,
            enabled = true
        )
    }
}

/**
 * Игровое поле с сеткой и клетками
 */
@Composable
fun GameBoard(
    cells: List<CellState>,
    winningCells: List<Int>,
    onCellClick: (Int) -> Unit,
    isBoardLocked: Boolean,
    isGameOverAnimating: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(300.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                shape = RoundedCornerShape(16.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        // Явная сетка 3×3 с видимыми границами
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            for (row in 0..2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (col in 0..2) {
                        val index = row * 3 + col
                        
                        Cell(
                            index = index,
                            cellState = cells[index],
                            isWinningCell = winningCells.contains(index),
                            isBoardLocked = isBoardLocked,
                            onCellClick = { onCellClick(index) },
                            modifier = Modifier
                                .size(96.dp)
                                .testTag("cell_$index")
                                .testTag("testTag_cell_$index")
                        )
                    }
                }
            }
        }

        // Линия победы (отдельно от клеток для правильного z-index)
        if (winningCells.isNotEmpty()) {
            WinLine(
                board = com.example.game.domain.GameBoard(cells = cells, isWinningCells = winningCells),
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f) // Линия поверх клеток, клики не перехватывает
                    .testTag("win_line")
                    .testTag("testTag_win_line")
            )
        }
    }
}
