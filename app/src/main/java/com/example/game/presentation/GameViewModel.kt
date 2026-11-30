package com.example.game.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.domain.engine.BotEngine
import com.example.game.domain.engine.GameRules
import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.Player
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

class GameViewModel(
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val botEngine: BotEngine = BotEngine(Random(0)),
    private val botDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val botDelayMs: Long = BOT_DELAY_MS
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoreState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        resumePendingBotMoveIfNeeded()
    }

    fun onIntent(intent: UiIntent) {
        when (intent) {
            is UiIntent.SelectMode -> handleSelectMode(intent.mode)
            is UiIntent.SelectDifficulty -> handleSelectDifficulty(intent.difficulty)
            is UiIntent.CellClicked -> handleCellClick(intent.index)
            UiIntent.NewGame -> handleNewGame()
        }
        saveState()
    }

    private fun handleSelectMode(mode: GameMode) {
        val current = _uiState.value
        if (mode == GameMode.PVP) {
            _uiState.value = current.copy(
                gameMode = GameMode.PVP,
                difficulty = null,
                board = emptyBoard(),
                status = GameStatus.Playing(Player.X),
                isBoardLocked = false
            )
        } else {
            _uiState.value = current.copy(
                gameMode = GameMode.PVE,
                difficulty = null,
                board = emptyBoard(),
                status = GameStatus.Idle,
                isBoardLocked = false
            )
        }
    }

    private fun handleSelectDifficulty(difficulty: Difficulty) {
        val current = _uiState.value
        if (current.gameMode != GameMode.PVE) return
        _uiState.value = current.copy(
            difficulty = difficulty,
            board = emptyBoard(),
            status = GameStatus.Playing(Player.X),
            isBoardLocked = false
        )
    }

    private fun handleNewGame() {
        _uiState.value = GameUiState()
    }

    private fun handleCellClick(index: Int) {
        val current = _uiState.value
        if (current.isBoardLocked) return
        if (!current.isGameActive) return
        val playing = current.status as? GameStatus.Playing ?: return
        if (current.gameMode == GameMode.PVE && playing.currentPlayer != Player.X) return

        val nextBoard = GameRules.applyMove(current.board, index, playing.currentPlayer) ?: return
        val nextStatus = GameRules.evaluate(nextBoard)
        _uiState.value = current.copy(board = nextBoard, status = nextStatus)

        maybeScheduleBotMove()
    }

    private fun maybeScheduleBotMove() {
        val current = _uiState.value
        val playing = current.status as? GameStatus.Playing ?: return
        val difficulty = current.difficulty ?: return
        if (current.gameMode != GameMode.PVE) return
        if (playing.currentPlayer != Player.O) return

        _uiState.value = current.copy(isBoardLocked = true)
        viewModelScope.launch {
            delay(botDelayMs)
            val afterDelay = _uiState.value
            val stillPlaying = afterDelay.status as? GameStatus.Playing
            val activeDifficulty = afterDelay.difficulty
            if (afterDelay.gameMode != GameMode.PVE || stillPlaying?.currentPlayer != Player.O || activeDifficulty == null) {
                _uiState.value = _uiState.value.copy(isBoardLocked = false)
                saveState()
                return@launch
            }

            val move = withContext(botDispatcher) {
                botEngine.chooseMove(afterDelay.board, activeDifficulty)
            }
            val latest = _uiState.value
            val latestPlaying = latest.status as? GameStatus.Playing
            if (latest.gameMode != GameMode.PVE || latestPlaying?.currentPlayer != Player.O) {
                _uiState.value = latest.copy(isBoardLocked = false)
                saveState()
                return@launch
            }
            if (move == null) {
                _uiState.value = latest.copy(isBoardLocked = false)
                saveState()
                return@launch
            }
            val nextBoard = GameRules.applyMove(latest.board, move, Player.O)
            if (nextBoard == null) {
                _uiState.value = latest.copy(isBoardLocked = false)
                saveState()
                return@launch
            }
            val nextStatus = GameRules.evaluate(nextBoard)
            _uiState.value = latest.copy(
                board = nextBoard,
                status = nextStatus,
                isBoardLocked = false
            )
            saveState()
        }
    }

    private fun saveState() {
        val state = _uiState.value
        savedStateHandle[KEY_BOARD] = state.board.map { it.name }.toTypedArray()
        savedStateHandle[KEY_STATUS_TYPE] = statusType(state.status)
        savedStateHandle[KEY_CURRENT_PLAYER] = (state.status as? GameStatus.Playing)?.currentPlayer?.name
        savedStateHandle[KEY_WINNER] = (state.status as? GameStatus.Win)?.winner?.name
        savedStateHandle[KEY_WIN_LINE] = (state.status as? GameStatus.Win)?.winningLine?.toIntArray()
        savedStateHandle[KEY_MODE] = state.gameMode?.name
        savedStateHandle[KEY_DIFFICULTY] = state.difficulty?.name
        savedStateHandle[KEY_LOCKED] = state.isBoardLocked
    }

    private fun restoreState(): GameUiState {
        val boardNames = savedStateHandle.get<Array<String>>(KEY_BOARD) ?: return GameUiState()
        val board = boardNames.map { runCatching { CellState.valueOf(it) }.getOrDefault(CellState.EMPTY) }
            .let { if (it.size == 9) it else emptyBoard() }
        val status = restoreStatus(savedStateHandle, board)
        val mode = savedStateHandle.get<String>(KEY_MODE)?.let { runCatching { GameMode.valueOf(it) }.getOrNull() }
        val difficulty = savedStateHandle.get<String>(KEY_DIFFICULTY)?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() }
        val locked = savedStateHandle.get<Boolean>(KEY_LOCKED) ?: false
        return GameUiState(
            board = board,
            status = status,
            gameMode = mode,
            difficulty = difficulty,
            isBoardLocked = if (status is GameStatus.Playing) locked else false
        )
    }

    private fun resumePendingBotMoveIfNeeded() {
        val current = _uiState.value
        val playing = current.status as? GameStatus.Playing ?: return
        if (current.gameMode != GameMode.PVE) return
        if (playing.currentPlayer != Player.O) return
        if (current.difficulty == null) return
        if (!current.isBoardLocked) {
            _uiState.value = current.copy(isBoardLocked = true)
            saveState()
        }
        maybeScheduleBotMove()
    }

    private fun restoreStatus(handle: SavedStateHandle, board: List<CellState>): GameStatus {
        return when (handle.get<String>(KEY_STATUS_TYPE)) {
            STATUS_IDLE -> GameStatus.Idle
            STATUS_PLAYING -> {
                val player = handle.get<String>(KEY_CURRENT_PLAYER)
                    ?.let { runCatching { Player.valueOf(it) }.getOrNull() }
                    ?: Player.X
                GameStatus.Playing(player)
            }
            STATUS_WIN -> {
                val winner = handle.get<String>(KEY_WINNER)
                    ?.let { runCatching { Player.valueOf(it) }.getOrNull() }
                    ?: return GameRules.evaluate(board)
                val line = handle.get<IntArray>(KEY_WIN_LINE)?.toList() ?: emptyList()
                GameStatus.Win(winner, line)
            }
            STATUS_DRAW -> GameStatus.Draw
            else -> GameRules.evaluate(board)
        }
    }

    private fun statusType(status: GameStatus): String = when (status) {
        GameStatus.Idle -> STATUS_IDLE
        is GameStatus.Playing -> STATUS_PLAYING
        is GameStatus.Win -> STATUS_WIN
        GameStatus.Draw -> STATUS_DRAW
    }

    private fun emptyBoard(): List<CellState> = List(9) { CellState.EMPTY }

    companion object {
        const val BOT_DELAY_MS = 300L

        private const val KEY_BOARD = "game.board"
        private const val KEY_STATUS_TYPE = "game.statusType"
        private const val KEY_CURRENT_PLAYER = "game.currentPlayer"
        private const val KEY_WINNER = "game.winner"
        private const val KEY_WIN_LINE = "game.winLine"
        private const val KEY_MODE = "game.mode"
        private const val KEY_DIFFICULTY = "game.difficulty"
        private const val KEY_LOCKED = "game.locked"

        private const val STATUS_IDLE = "idle"
        private const val STATUS_PLAYING = "playing"
        private const val STATUS_WIN = "win"
        private const val STATUS_DRAW = "draw"
    }
}