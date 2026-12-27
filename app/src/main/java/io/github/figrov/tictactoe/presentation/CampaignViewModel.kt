package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.figrov.tictactoe.domain.audio.SoundEvent
import io.github.figrov.tictactoe.domain.audio.SoundManager
import io.github.figrov.tictactoe.domain.audio.SoundPlayer
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.CampaignEngineResult
import io.github.figrov.tictactoe.domain.engine.CareerLadder
import io.github.figrov.tictactoe.domain.engine.GameRules
import io.github.figrov.tictactoe.domain.engine.LevelOutcome
import io.github.figrov.tictactoe.domain.engine.LevelTimer
import io.github.figrov.tictactoe.domain.engine.PhraseSelector
import io.github.figrov.tictactoe.domain.engine.RatingEngine
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelResult
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.domain.storage.InMemoryRatingStorage
import io.github.figrov.tictactoe.domain.storage.InMemorySoundPreferences
import io.github.figrov.tictactoe.domain.storage.RatingStorage
import io.github.figrov.tictactoe.domain.storage.SoundPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlin.random.Random

class CampaignViewModel(
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    private val botEngine: BotEngine = BotEngine(Random(0)),
    private val botDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val botDelayMs: Long = BOT_DELAY_MS,
    // FEAT-08: персистентность рейтинга (MainActivity подставляет SharedPreferences-провайдер),
    // Random фраз и часы секундомера — через конструктор, ради детерминированных тестов Кузьмича
    private val ratingStorage: RatingStorage = ratingStorageProvider?.invoke() ?: InMemoryRatingStorage(),
    private val quoteRandom: Random = Random.Default,
    private val levelClock: () -> Long = { System.currentTimeMillis() },
    // FEAT-09 (SPEC §7.3): тумблер звука — SharedPreferences-провайдер + плеер (в тестах null → no-op)
    private val soundPreferences: SoundPreferences = soundPreferencesProvider?.invoke() ?: InMemorySoundPreferences(),
    // FEAT-13 (SPEC §T4.3): Random выбора должности НИИ — инжектируется через конструктор
    // (в тестах seeded Random / фейковый Random; в проде — Random.Default), ради детерминизма Кузьмича
    private val careerRandom: Random = Random.Default
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoreState())
    val uiState: StateFlow<CampaignUiState> = _uiState.asStateFlow()

    // FEAT-09 (SPEC §7.1): SoundManager с null-плеером в unit/Paparazzi — гарантированный no-op
    private val soundManager = SoundManager(
        player = soundPlayerProvider?.invoke(),
        enabledProvider = { _uiState.value.soundEnabled }
    )
    
    // AC-B3 (FEAT-06): дублирующее поле selectedLevel УДАЛЕНО.
    // Единственный источник истины о размере доски — CampaignUiState.selectedLevel.
    private var botJob: Job? = null
    // AC-F5: одноразовая корутина автосброса вспышки исчезновения (300 мс)
    private var vanishFlashJob: Job? = null
    // FEAT-08: секундомер чистого времени уровня (старт с первого хода, пауза на модалках).
    // FEAT-10 (SPEC §4.1): восстановленное levelElapsedSec из SavedStateHandle передаётся
    // в конструктор LevelTimer — первый TimerTick после поворота не обнуляет время уровня.
    private val levelTimer = LevelTimer(
        clock = levelClock,
        initialElapsedSec = savedStateHandle.get<Int>(KEY_LEVEL_ELAPSED) ?: 0
    )
    private val phraseSelector = PhraseSelector(quoteRandom)

    init {
        // FEAT-10 (SPEC §4.1): если после поворота партия активна и ходы уже сделаны —
        // секундомер продолжает течь с восстановленной секунды
        val restored = _uiState.value
        if (restored.isGameActive && restored.movesMade > 0) {
            levelTimer.start()
        }
        resumePendingBotMoveIfNeeded()
    }

    fun onIntent(intent: UiIntent) {
        when (intent) {
            is UiIntent.SelectMode -> handleSelectMode(intent.mode)
            is UiIntent.SelectDifficulty -> handleSelectDifficulty(intent.difficulty)
            is UiIntent.SelectSide -> handleSelectSide(intent.side)
            is UiIntent.CellClicked -> handleCellClick(intent.index)
            UiIntent.NewGame -> handleNewGame()
            UiIntent.Rematch -> handleRematch()
            UiIntent.BackToMenu -> handleBackToMenu()
            UiIntent.BackToModeSelection -> handleBackToModeSelection()
            UiIntent.StartCampaign -> handleStartCampaign()
            UiIntent.PlayCurrentLevel -> handlePlayCurrentLevel()
            UiIntent.BackToCampaignMap -> handleBackToCampaignMap()
            UiIntent.ResetCampaign -> handleResetCampaign()
            is UiIntent.CampaignBackToMap -> handleCampaignBackToMap()
            is UiIntent.CampaignLevelSelect -> handleCampaignLevelSelect(intent.levelNumber)
            UiIntent.CampaignPlayCurrent -> handleCampaignPlayCurrent()
            is UiIntent.BoardPan -> handleBoardPan(intent.xDp, intent.yDp)
            // FEAT-08
            UiIntent.ShowRating -> handleShowRating()
            UiIntent.HideRating -> handleHideRating()
            UiIntent.TimerTick -> handleTimerTick()
            is UiIntent.BoardZoom -> handleBoardZoom(intent.deltaPercent)
            UiIntent.NewCampaign -> handleNewCampaign()
            // FEAT-09 (SPEC §7.3)
            UiIntent.ToggleSound -> handleToggleSound()
            // FEAT-10 (SPEC §3.1): имя игрока из диалога «Как тебя зовут?»
            is UiIntent.SavePlayerName -> handleSavePlayerName(intent.name)
            UiIntent.SkipPlayerName -> handleSavePlayerName(CampaignUiState.DEFAULT_PLAYER_NAME)
            // FEAT-11 S5 (SPEC §3.2): пасхалка «1 — пауза — 5 — пауза — 7» по сердечку
            UiIntent.UnlockAllLevelsEasterEgg -> handleUnlockAllLevelsEasterEgg()
            // FEAT-12 (AC-POLISH-02): закрыть диалог поражения и остаться смотреть поле
            UiIntent.DismissLossDialog -> handleDismissLossDialog()
        }
        // FEAT-08: тик секундомера не пишем в хранилище — состояние обновляется дёшево,
        // персистентность нужна только на значимых событиях
        if (intent != UiIntent.TimerTick) saveState()
    }

    private fun handleSelectMode(mode: GameMode) {
        val current = _uiState.value
        if (mode == GameMode.PVP) {
            _uiState.value = current.copy(
                gameMode = GameMode.PVP,
                difficulty = null,
                playerSide = Player.X,
                board = emptyBoard(),
                status = GameStatus.Playing(Player.X),
                isBoardLocked = false,
                currentScreen = GameScreen.ModeSelection
            )
        } else {
            _uiState.value = current.copy(
                gameMode = GameMode.PVE,
                difficulty = null,
                playerSide = Player.X,
                board = emptyBoard(),
                status = GameStatus.Idle,
                isBoardLocked = false,
                currentScreen = GameScreen.DifficultySelection
            )
        }
    }

    private fun handleSelectDifficulty(difficulty: Difficulty) {
        val current = _uiState.value
        if (current.gameMode != GameMode.PVE) return
        _uiState.value = current.copy(
            difficulty = difficulty,
            playerSide = Player.X,
            board = emptyBoard(),
            status = GameStatus.Idle,
            isBoardLocked = false,
            currentScreen = GameScreen.SideSelection
        )
    }

    private fun handleSelectSide(side: Player) {
        val current = _uiState.value
        if (current.gameMode != GameMode.PVE || current.difficulty == null) return
        _uiState.value = current.copy(
            playerSide = side,
            board = emptyBoard(),
            status = GameStatus.Playing(Player.X),
            isBoardLocked = false,
            currentScreen = GameScreen.GameBoard
        )
        maybeScheduleBotMove()
    }

    private fun handleNewGame() {
        _uiState.value = CampaignUiState()
    }

    private fun handleRematch() {
        val current = _uiState.value
        if (current.gameMode == null) return
        if (current.gameMode == GameMode.PVE && current.difficulty == null) return
        // AC-02: полный сброс ходов и блокировки при рематче
        botJob?.cancel()
        // FEAT-08: рематч = повторный запуск уровня → штраф REMATCH −100 + сброс секундомера
        levelTimer.reset()
        _uiState.value = current.copy(
            board = emptyBoard(),
            status = GameStatus.Playing(Player.X),
            isBoardLocked = false,
            xMoves = emptyList(),
            oMoves = emptyList(),
            vanishFlashCellIndex = null,
            boardPanX = 0,
            boardPanY = 0,
            levelElapsedSec = 0,
            lastMoveIndex = null,
            movesMade = 0,
            isRematchAttempt = true,
            lossQuote = null,
            // FEAT-12 (AC-POLISH-02): рематч = новый запуск уровня — «посмотреть поле» сбрасывается
            isLossDialogDismissed = false,
            currentScreen = GameScreen.GameBoard
        )
        maybeScheduleBotMove()
    }

    private fun handleBackToMenu() {
        _uiState.value = CampaignUiState()
    }

    private fun handleCampaignPlayCurrent() {
        val current = _uiState.value
        if (!current.campaignState.canPlayCurrent) return
        
        // Get level info for current level
        val levelInfo = CampaignEngine.getLevelInfo(current.campaignState.currentLevel.coerceIn(1, 7))
        
        // AC-B3: сначала фиксируем selectedLevel в UiState, чтобы emptyBoard() взял размер оттуда
        _uiState.value = current.copy(selectedLevel = levelInfo)
        // AC-G5 (FEAT-07): сложность бота — из таблицы SPEC (L6/L7 = UNBEATABLE), а не хардкод MEDIUM
        _uiState.value = _uiState.value.copy(
            currentScreen = GameScreen.GameBoard,
            board = emptyBoard(),
            status = GameStatus.Playing(Player.X),
            isBoardLocked = false,
            gameMode = GameMode.PVE,
            difficulty = levelInfo.difficulty,
            xMoves = emptyList(),
            oMoves = emptyList(),
            vanishFlashCellIndex = null,
            boardPanX = 0,
            boardPanY = 0,
            // FEAT-08: новый запуск уровня — секундомер и счётчики ходов с нуля;
            // повторный запуск уровня с записанным результатом = рематч (штраф −100)
            levelElapsedSec = 0,
            lastMoveIndex = null,
            movesMade = 0,
            isRematchAttempt = current.campaignState.levelScores.containsKey(levelInfo.number),
            showRatingScreen = false,
            lossQuote = null,
            finalQuote = null,
            // FEAT-12 (AC-POLISH-02): запуск уровня — флаг «посмотреть поле» сбрасывается
            isLossDialogDismissed = false
        )
        levelTimer.reset()
        maybeScheduleBotMove()
    }

    private fun handleBackToModeSelection() {
        _uiState.value = CampaignUiState()
    }

    private fun handleCampaignBackToMap() {
        val current = _uiState.value
        // AC-03: полный сброс состояния при выходе на карту, включая отмену бота
        botJob?.cancel()
        vanishFlashJob?.cancel()
        // FEAT-08: уход с экрана = пауза/сброс секундомера (время незачётного уровня не копится)
        levelTimer.reset()
        _uiState.value = current.copy(
            currentScreen = GameScreen.CampaignMap,
            board = emptyBoard(),
            status = GameStatus.Idle,
            isBoardLocked = false,
            xMoves = emptyList(),
            oMoves = emptyList(),
            vanishFlashCellIndex = null,
            boardPanX = 0,
            boardPanY = 0,
            levelElapsedSec = 0,
            lastMoveIndex = null,
            movesMade = 0,
            showRatingScreen = false,
            // FEAT-12 (AC-POLISH-02): выход на карту — флаг «посмотреть поле» сбрасывается
            isLossDialogDismissed = false
        )
    }
    
    private fun handleStartCampaign() {
        _uiState.value = _uiState.value.copy(
            currentScreen = GameScreen.CampaignMap
        )
    }
    
    private fun handlePlayCurrentLevel() {
        handleCampaignPlayCurrent()
    }
    
    private fun handleBackToCampaignMap() {
        handleCampaignBackToMap()
    }
    
    private fun handleResetCampaign() {
        // FEAT-10 (SPEC §3.3): сброс текущей серии — очки и таблица уровней обнуляются,
        // но playerName, bestCampaignScore и история завершённых серий сохраняются
        val freshRating = _uiState.value.rating.resetCurrentSeries()
        ratingStorage.save(freshRating)
        _uiState.value = _uiState.value.copy(
            campaignState = CampaignEngine.createInitialCampaignState(),
            rating = freshRating,
            xWins = 0,
            oWins = 0,
            draws = 0,
            // FEAT-12 (AC-POLISH-02): сброс кампании — флаг «посмотреть поле» гаснет
            isLossDialogDismissed = false
        )
    }

    private fun handleCampaignLevelSelect(levelNumber: Int) {
        val current = _uiState.value
        val levelInfo = CampaignEngine.getLevelInfo(levelNumber)

        botJob?.cancel()
        // AC-B3: selectedLevel сначала в UiState, затем emptyBoard() читает boardSize оттуда
        _uiState.value = current.copy(selectedLevel = levelInfo)
        // AC-G5 (FEAT-07): сложность из конфигурации уровня (L7 Гомоку = UNBEATABLE)
        _uiState.value = _uiState.value.copy(
            currentScreen = GameScreen.GameBoard,
            board = emptyBoard(),
            status = GameStatus.Playing(Player.X),
            isBoardLocked = false,
            gameMode = GameMode.PVE,
            difficulty = levelInfo.difficulty,
            xMoves = emptyList(),
            oMoves = emptyList(),
            vanishFlashCellIndex = null,
            boardPanX = 0,
            boardPanY = 0,
            // FEAT-08: секундомер с нуля; уровень с записанным результатом = повторный запуск (REMATCH)
            levelElapsedSec = 0,
            lastMoveIndex = null,
            movesMade = 0,
            isRematchAttempt = current.campaignState.levelScores.containsKey(levelNumber),
            showRatingScreen = false,
            lossQuote = null,
            finalQuote = null,
            // FEAT-12 (AC-POLISH-02): выбор уровня на карте — флаг «посмотреть поле» сбрасывается
            isLossDialogDismissed = false
        )
        levelTimer.reset()
        maybeScheduleBotMove()
    }

    // AC-G3 (FEAT-07): панорамирование поля 11×11+ — абсолютный offset в dp уже закламплен UI
    private fun handleBoardPan(xDp: Int, yDp: Int) {
        _uiState.value = _uiState.value.copy(boardPanX = xDp, boardPanY = yDp)
    }

    private fun handleCellClick(index: Int) {
        val current = _uiState.value
        if (current.isBoardLocked) return
        if (!current.isGameActive) return
        val playing = current.status as? GameStatus.Playing ?: return
        if (current.gameMode == GameMode.PVE && playing.currentPlayer != current.playerSide) return
        
        // Guard: проверка границ доски + занятая клетка
        if (index !in current.board.indices || current.board[index] != CellState.EMPTY) return
        
        val engineResult = when (current.selectedLevel?.type) {
            LevelType.VANISHING_3X3, LevelType.VANISHING_5X5, LevelType.VANISHING_9X9 -> {
                val moveHistory = if (playing.currentPlayer == Player.X) current.xMoves else current.oMoves
                CampaignEngine.evaluateVanishingBoard(
                    current.board, 
                    playing.currentPlayer, 
                    index, 
                    current.selectedLevel.type,
                    moveHistory
                )
            }
            else -> GameRules.applyMove(current.board, index, playing.currentPlayer)?.let { 
                CampaignEngineResult(it, null) 
            }
        } ?: return
        
        // FEAT-08 (SPEC §2.1): секундомер стартует с ПЕРВОГО хода игрока
        if (current.movesMade == 0 && playing.currentPlayer == current.playerSide) {
            levelTimer.start()
        }
        
        // AC-G2/AC-F5: единая точка коммита хода (история, расширение 11→15, вспышка исчезновения)
        val updated = commitMove(current, playing.currentPlayer, index, engineResult)
        _uiState.value = applyScore(updated, current.status)
        scheduleVanishFlashClear(updated.vanishFlashCellIndex)

        // FEAT-09 (SPEC §7.2): звук хода игрока + «свуш» исчезновения фигуры
        playMoveSound(playing.currentPlayer)
        if (updated.vanishFlashCellIndex != null) {
            soundManager.play(SoundEvent.VANISH_SWOOSH)
        }

        maybeScheduleBotMove()
    }

    /** FEAT-09: клик по клетке — разные чистые тоны для X (440 Гц) и O (523 Гц). */
    private fun playMoveSound(player: Player) {
        soundManager.play(
            if (player == Player.X) SoundEvent.CLICK_X else SoundEvent.CLICK_O
        )
    }

    /** FEAT-09 (SPEC §7.2): звук итога уровня — фанфары L7, мажор победы, минор поражения. */
    private fun playResultSound(result: LevelResult, levelNumber: Int, livesAfter: Int) {
        when (result) {
            LevelResult.WIN -> soundManager.play(
                if (levelNumber == CampaignUiState.FINAL_LEVEL_NUMBER) SoundEvent.L7_FINALE else SoundEvent.LEVEL_WIN
            )
            LevelResult.LOSS -> soundManager.play(
                if (livesAfter > 0) SoundEvent.LIFE_LOSS else SoundEvent.GAME_LOSS
            )
            LevelResult.DRAW -> Unit
        }
    }

    /** FEAT-09 (SPEC §7.3): тумблер звука — состояние в SharedPreferences + SavedStateHandle. */
    private fun handleToggleSound() {
        val current = _uiState.value
        val next = !current.soundEnabled
        runCatching { soundPreferences.setEnabled(next) }
        _uiState.value = current.copy(soundEnabled = next)
        if (next) {
            // Короткий отклик «звук включён»
            soundManager.play(SoundEvent.CLICK_X)
        }
    }

    /**
     * FEAT-12 (AC-POLISH-02): «✕» / «Посмотреть поле» в LossDialog — диалог скрывается,
     * игрок остаётся на доске с линией победы бота (клики заблокированы isBoardLocked).
     * Флаг сбрасывается при запуске уровня (CampaignPlayCurrent/CampaignLevelSelect),
     * рематче и выходе на карту; переживает поворот через SavedStateHandle.
     */
    private fun handleDismissLossDialog() {
        val current = _uiState.value
        if (!current.isLossScreen || current.isLossDialogDismissed) return
        _uiState.value = current.copy(isLossDialogDismissed = true)
    }

    /**
     * Единый коммит хода для игрока и бота:
     * 1) FIFO-обновление истории ходов (удаление старейшего при исчезновении фигуры);
     * 2) AC-G2: расширение Гомоку 11×11 → 15×15 с центрированием фигур и сдвигом истории;
     * 3) AC-F5: индекс клетки-вспышки исчезновения для fade-out 300 мс.
     */
    private fun commitMove(
        current: CampaignUiState,
        player: Player,
        move: Int,
        result: CampaignEngineResult
    ): CampaignUiState {
        var board = result.board
        var xMoves = current.xMoves
        var oMoves = current.oMoves

        // FIFO: при исчезновении фигуры убираем старейший ход и добавляем новый
        val history = if (player == Player.X) xMoves else oMoves
        val updatedHistory = if (result.removedFigureIndex != null) {
            history.toMutableList().apply {
                if (isNotEmpty()) removeAt(0)
                add(move)
            }
        } else {
            history + move
        }
        if (player == Player.X) xMoves = updatedHistory else oMoves = updatedHistory

        // AC-G2 (FEAT-07): расширение поля Гомоку у края видимой области (назад не сжимается)
        val level = current.selectedLevel
        if (level?.type == LevelType.GOMOKU) {
            val side = CampaignEngine.sideOf(board)
            if (CampaignEngine.needsBoardExpansion(move, side)) {
                val expanded = CampaignEngine.expandBoard(
                    board,
                    CampaignEngine.GOMOKU_EXPANDED_SIDE
                )
                if (expanded != null) {
                    val shift = CampaignEngine.expansionHistoryShift(side, CampaignEngine.GOMOKU_EXPANDED_SIDE)
                    board = expanded
                    xMoves = xMoves.map { it + shift }
                    oMoves = oMoves.map { it + shift }
                }
            }
        }

        val winCond = level?.winCondition ?: 3
        val nextStatus = GameRules.evaluate(board, winCond, player)

        // FEAT-08: индекс последнего хода (камера «Центр» у Гомоку) + счётчик ходов игрока
        val updatedMovesMade = current.movesMade + if (player == current.playerSide) 1 else 0

        return current.copy(
            board = board,
            status = nextStatus,
            isBoardLocked = false,
            xMoves = xMoves,
            oMoves = oMoves,
            vanishFlashCellIndex = result.removedFigureIndex,
            lastMoveIndex = move,
            movesMade = updatedMovesMade
        )
    }

    /**
     * AC-F5: автосброс вспышки исчезновения через 300 мс (после завершения fade-out).
     * Одноразовая корутина (не бесконечный коллектор) — корутинные тесты не ломает.
     */
    private fun scheduleVanishFlashClear(index: Int?) {
        if (index == null) return
        vanishFlashJob?.cancel()
        vanishFlashJob = viewModelScope.launch {
            delay(VANISH_FLASH_DURATION_MS)
            val state = _uiState.value
            if (state.vanishFlashCellIndex == index) {
                _uiState.value = state.copy(vanishFlashCellIndex = null)
                saveState()
            }
            vanishFlashJob = null
        }
    }

    private fun applyScore(next: CampaignUiState, previousStatus: GameStatus): CampaignUiState {
        if (previousStatus is GameStatus.Win || previousStatus is GameStatus.Draw) return next
        return when (val status = next.status) {
            is GameStatus.Win -> {
                // AC-01: универсальная проверка через playerSide, не хардкодим Player.X
                val levelResult = if (status.winner == next.playerSide) LevelResult.WIN else LevelResult.LOSS
                // Всегда используем номер выбранного уровня, чтобы избежать проблем с mismatch
                val levelNumber = next.selectedLevel?.number ?: next.campaignState.currentLevel
                val livesBeforeResult = next.campaignState.lives
                val newCampaignState = CampaignEngine.applyLevelResult(
                    next.campaignState, 
                    levelResult, 
                    levelNumber
                )
                val withCounters = next.copy(
                    campaignState = newCampaignState,
                    xWins = if (status.winner == Player.X) next.xWins + 1 else next.xWins,
                    oWins = if (status.winner == Player.O) next.oWins + 1 else next.oWins
                )
                recordLevelResult(withCounters, levelNumber, levelResult, livesBeforeResult)
            }
            GameStatus.Draw -> {
                val levelResult = LevelResult.DRAW
                val levelNumber = next.selectedLevel?.number ?: next.campaignState.currentLevel
                val livesBeforeResult = next.campaignState.lives
                val newCampaignState = CampaignEngine.applyLevelResult(
                    next.campaignState, 
                    levelResult, 
                    levelNumber
                )
                val withCounters = next.copy(
                    campaignState = newCampaignState,
                    draws = next.draws + 1
                )
                recordLevelResult(withCounters, levelNumber, levelResult, livesBeforeResult)
            }
            else -> next
        }
    }

    /**
     * FEAT-09 (SPEC §6.1): регистрация результата уровня.
     * 1) Пауза секундомера и фиксация чистого времени;
     * 2) WIN/DRAW → LevelScore фиксируется как ЛУЧШИЙ за уровень:
     *    `levelBestScores[level] = max(old, new)` — перепрохождение НЕ накручивает рейтинг;
     * 3) LOSS → уровень-очков нет (уровень не пройден), только `losses++`
     *    (штраф −150 живёт в сквозном рейтинге RatingStats.totalScore);
     * 4) Персистентность RatingStats; выбор фразы с анти-повтором (LOSS → Tier 1–2, финал L7 → Tier 6);
     * 5) Звуковой отклик (SPEC §7.2): LEVEL_WIN / L7_FINALE / LIFE_LOSS / GAME_LOSS.
     */
    private fun recordLevelResult(
        state: CampaignUiState,
        levelNumber: Int,
        result: LevelResult,
        livesBeforeResult: Int
    ): CampaignUiState {
        levelTimer.pause()
        val elapsedSec = levelTimer.elapsedSec

        var stats = state.rating.copy(
            xWins = state.xWins,
            oWins = state.oWins,
            draws = state.draws
        )

        when (result) {
            LevelResult.WIN, LevelResult.DRAW -> {
                val outcome = if (result == LevelResult.WIN) LevelOutcome.WIN else LevelOutcome.DRAW
                val score = RatingEngine.levelScore(
                    levelNumber = levelNumber,
                    difficulty = state.difficulty ?: Difficulty.MEDIUM,
                    actualTimeSec = elapsedSec,
                    lives = livesBeforeResult,
                    outcome = outcome,
                    actualMoves = state.movesMade,
                    isRematch = state.isRematchAttempt
                )
                val oldBest = stats.levelBestScores[levelNumber]
                val best = if (oldBest == null) score else maxOf(oldBest, score)
                stats = stats.copy(
                    levelBestScores = stats.levelBestScores + (levelNumber to best),
                    levelTimesSec = stats.levelTimesSec + (levelNumber to elapsedSec)
                )
            }
            LevelResult.LOSS -> {
                // FEAT-09: поражение не даёт очков уровня — только счётчик для штрафа −150
                stats = stats.copy(losses = stats.losses + 1)
            }
        }

        // FEAT-10 (SPEC §3.3): фиксация завершённой серии в историю —
        // полная победа 7/7 или поражение при lives == 0. bestCampaignScore — максимум
        // totalScore за всю историю и НЕ сбрасывается при NewCampaign/ResetCampaign.
        val campaignAfter = state.campaignState
        val seriesFinished = when {
            result == LevelResult.WIN &&
                levelNumber == CampaignUiState.FINAL_LEVEL_NUMBER &&
                campaignAfter.completedLevels.size >= CampaignUiState.FINAL_LEVEL_NUMBER -> true
            result == LevelResult.LOSS && campaignAfter.lives <= 0 -> true
            else -> false
        }
        if (seriesFinished) {
            val seriesScore = stats.totalScore
            stats = stats.copy(
                campaignHistory = stats.campaignHistory + seriesScore,
                bestCampaignScore = maxOf(stats.bestCampaignScore, seriesScore)
            )
        }

        var lossQuote: String? = state.lossQuote
        var finalQuote: String? = state.finalQuote
        when {
            result == LevelResult.LOSS -> {
                // SPEC §6.3: едкая фраза Tier 1–2 (даже если процентиль выше — коэрсим до T2)
                val tier = RatingEngine.tierForPercentile(
                    RatingEngine.percentile(stats.totalScore)
                ).coerceAtMost(2)
                val selection = phraseSelector.select(tier, stats.lastShownIndices)
                stats = stats.copy(lastShownIndices = selection.lastShownIndices)
                lossQuote = selection.text
            }
            result == LevelResult.WIN && levelNumber == CampaignUiState.FINAL_LEVEL_NUMBER -> {
                // SPEC §6.3: финал кампании — высшее признание Tier 6
                val selection = phraseSelector.select(6, stats.lastShownIndices)
                stats = stats.copy(lastShownIndices = selection.lastShownIndices)
                finalQuote = selection.text
            }
        }

        ratingStorage.save(stats)

        // FEAT-09 (SPEC §7.2): звук итога уровня
        playResultSound(result, levelNumber, state.campaignState.lives)

        return state.copy(
            rating = stats,
            levelElapsedSec = elapsedSec,
            lossQuote = lossQuote,
            finalQuote = finalQuote
        )
    }

    // ===== FEAT-08: рейтинг, секундомер, зум, новая кампания =====

    private fun handleShowRating() {
        val current = _uiState.value
        // FEAT-10 (SPEC §3.1): при первом входе в рейтинг без имени — диалог «Как тебя зовут?».
        // FEAT-10-FIX: после пропуска/сохранения имени (KEY_NAME_PROMPTED = true) диалог больше
        // НЕ открывается — повторный ShowRating сразу ведёт в рейтинг.
        if (current.rating.playerName.isBlank() && savedStateHandle.get<Boolean>(KEY_NAME_PROMPTED) != true) {
            savedStateHandle[KEY_NAME_PROMPTED] = true
            _uiState.value = current.copy(showNameDialog = true)
            return
        }
        openRatingScreen(current)
    }

    /** FEAT-10 (SPEC §3.1): сохранение имени из диалога → сразу открываем рейтинг. */
    private fun handleSavePlayerName(rawName: String) {
        val current = _uiState.value
        val name = rawName.trim().ifBlank { CampaignUiState.DEFAULT_PLAYER_NAME }
        val stats = current.rating.copy(playerName = name)
        ratingStorage.save(stats)
        val updated = current.copy(rating = stats, showNameDialog = false)
        _uiState.value = updated
        openRatingScreen(updated)
    }

    /** Выбор фразы тира и открытие модалки рейтинга (общий путь для ShowRating и после ввода имени). */
    private fun openRatingScreen(current: CampaignUiState) {
        // Тиры фраз по текущему процентилю (SPEC §3): 5%→T1 … 99.8%→T6
        val tier = RatingEngine.tierForPercentile(RatingEngine.percentile(current.rating.totalScore))
        val selection = phraseSelector.select(tier, current.rating.lastShownIndices)
        val stats = current.rating.copy(lastShownIndices = selection.lastShownIndices)
        ratingStorage.save(stats)
        // FEAT-13 (SPEC §T4.3): карьерная должность НИИ — переброс ТОЛЬКО при смене ступени
        // (score пересёк порог CareerLadder). rolledTier живёт в SavedStateHandle (ключ
        // "career.tier") и ОТЛИЧАЕТСЯ от производного state.careerTier: если бы saveState
        // писал производную ступень, ролл никогда бы не сработал после роста счёта.
        // При том же рейтинге и той же ступени повторный показ НЕ перебрасывает название
        // — текст не «прыгает» между открытиями (AC-CAR2/AC-CAR4).
        val careerScore = maxOf(stats.totalScore, stats.bestCampaignScore)
        val careerTier = CareerLadder.careerTierFor(careerScore)
        val rolledTier = savedStateHandle.get<Int>(KEY_CAREER_TIER) ?: 1
        val careerTitle = if (careerTier == rolledTier && current.careerTitleText.isNotBlank()) {
            current.careerTitleText
        } else {
            CareerLadder.titleFor(careerTier, careerRandom.nextInt(CareerLadder.TITLES_PER_TIER))
        }
        savedStateHandle[KEY_CAREER_TIER] = careerTier
        _uiState.value = current.copy(
            showRatingScreen = true,
            ratingQuote = selection.text,
            rating = stats,
            careerTitleText = careerTitle
        )
    }

    private fun handleHideRating() {
        _uiState.value = _uiState.value.copy(showRatingScreen = false)
    }

    /**
     * FEAT-11 S5 (SPEC §3.2): пасхалка «1 — пауза — 5 — пауза — 7» по сердечку в HUD карты.
     * Открывает все уровни (флаг [CampaignUiState.allLevelsUnlocked] + жизни ≥ 5),
     * играет финальную фанфару L7_FINALE. Идемпотентна: повторный интент при уже открытых
     * уровнях — no-op (без спама звуком). Рейтинг НЕ трогает — totalScore растёт только
     * от реальных результатов (честный рейтинг, anti-ui-slop).
     */
    private fun handleUnlockAllLevelsEasterEgg() {
        val current = _uiState.value
        if (current.allLevelsUnlocked) return
        _uiState.value = current.copy(
            allLevelsUnlocked = true,
            campaignState = current.campaignState.copy(
                lives = maxOf(current.campaignState.lives, 5)
            )
        )
        soundManager.play(SoundEvent.L7_FINALE)
    }

    private fun handleTimerTick() {
        _uiState.value = _uiState.value.copy(levelElapsedSec = levelTimer.elapsedSec)
    }

    // AC-05 (FEAT-08): зум Гомоку с жёстким клампом 75..150 процентов
    private fun handleBoardZoom(deltaPercent: Int) {
        _uiState.value = _uiState.value.copy(
            boardZoomPercent = (_uiState.value.boardZoomPercent + deltaPercent)
                .coerceIn(ZOOM_MIN_PERCENT, ZOOM_MAX_PERCENT)
        )
    }

    // SPEC §4.2: «Начать новую кампанию» — прогресс кампании сброшен,
    // FEAT-10 (SPEC §3.3): текущая серия рейтинга обнуляется, bestCampaignScore + история серий живут вечно
    private fun handleNewCampaign() {
        botJob?.cancel()
        vanishFlashJob?.cancel()
        levelTimer.reset()
        val freshRating = _uiState.value.rating.resetCurrentSeries()
        ratingStorage.save(freshRating)
        _uiState.value = _uiState.value.copy(
            campaignState = CampaignEngine.createInitialCampaignState(),
            board = List(9) { CellState.EMPTY },
            status = GameStatus.Idle,
            gameMode = null,
            difficulty = null,
            isBoardLocked = false,
            xMoves = emptyList(),
            oMoves = emptyList(),
            vanishFlashCellIndex = null,
            boardPanX = 0,
            boardPanY = 0,
            lastMoveIndex = null,
            movesMade = 0,
            isRematchAttempt = false,
            levelElapsedSec = 0,
            showRatingScreen = false,
            ratingQuote = null,
            lossQuote = null,
            finalQuote = null,
            xWins = 0,
            oWins = 0,
            draws = 0,
            rating = freshRating,
            // FEAT-12 (AC-POLISH-02): новая кампания — флаг «посмотреть поле» гаснет
            isLossDialogDismissed = false,
            currentScreen = GameScreen.CampaignMap
        )
    }

    private fun maybeScheduleBotMove() {
        val current = _uiState.value
        val playing = current.status as? GameStatus.Playing ?: return
        val difficulty = current.difficulty ?: return
        if (current.gameMode != GameMode.PVE) return
        if (playing.currentPlayer != current.botPlayer) return

        _uiState.value = current.copy(isBoardLocked = true)
        // Отменяем предыдущую корутину перед запуском новой
        botJob?.cancel()
        botJob = viewModelScope.launch {
            delay(botDelayMs)
            val afterDelay = _uiState.value
            val stillPlaying = afterDelay.status as? GameStatus.Playing
            val activeDifficulty = afterDelay.difficulty
            if (afterDelay.gameMode != GameMode.PVE || stillPlaying?.currentPlayer != afterDelay.botPlayer || activeDifficulty == null) {
                _uiState.value = _uiState.value.copy(isBoardLocked = false)
                saveState()
                return@launch
            }

            val botPlayer = afterDelay.botPlayer
            val move = withContext(botDispatcher) {
                botEngine.chooseMove(
                    afterDelay.board,
                    activeDifficulty,
                    botPlayer,
                    levelType = afterDelay.selectedLevel?.type,
                    moveHistory = if (botPlayer == Player.X) afterDelay.xMoves else afterDelay.oMoves,
                    // AC-B4 (FEAT-06): реальная история оппонента для точной FIFO-симуляции
                    opponentHistory = if (botPlayer == Player.X) afterDelay.oMoves else afterDelay.xMoves
                )
            }
            val latest = _uiState.value
            val latestPlaying = latest.status as? GameStatus.Playing
            if (latest.gameMode != GameMode.PVE || latestPlaying?.currentPlayer != latest.botPlayer) {
                _uiState.value = latest.copy(isBoardLocked = false)
                saveState()
                return@launch
            }
            if (move == null) {
                _uiState.value = latest.copy(isBoardLocked = false)
                saveState()
                return@launch
            }
            
            val engineResult = when (latest.selectedLevel?.type) {
                LevelType.VANISHING_3X3, LevelType.VANISHING_5X5, LevelType.VANISHING_9X9 -> {
                    val moveHistory = if (botPlayer == Player.X) latest.xMoves else latest.oMoves
                    CampaignEngine.evaluateVanishingBoard(
                        latest.board, 
                        botPlayer, 
                        move, 
                        latest.selectedLevel.type,
                        moveHistory
                    )
                }
                else -> GameRules.applyMove(latest.board, move, botPlayer)?.let { 
                    CampaignEngineResult(it, null) 
                }
            }
            
            if (engineResult == null) {
                // Бот выбрал невалидную клетку (занята) — снимаем блокировку и повторяем ход
                _uiState.value = latest.copy(isBoardLocked = false)
                saveState()
                maybeScheduleBotMove()
                return@launch
            }
            
            // AC-G2/AC-F5: единый коммит хода бота (история, расширение 11→15, вспышка исчезновения)
            val updated = commitMove(latest, botPlayer, move, engineResult)
            _uiState.value = applyScore(updated, latest.status)
            scheduleVanishFlashClear(updated.vanishFlashCellIndex)

            // FEAT-09 (SPEC §7.2): звук хода бота + «свуш» исчезновения
            playMoveSound(botPlayer)
            if (updated.vanishFlashCellIndex != null) {
                soundManager.play(SoundEvent.VANISH_SWOOSH)
            }
            saveState()
        }
    }

    private fun saveState() {
        val state = _uiState.value
        // Сохраняем поля CampaignState как примитивные типы
        savedStateHandle[KEY_LIVES] = state.campaignState.lives
        savedStateHandle[KEY_CURRENT_LEVEL] = state.campaignState.currentLevel
        savedStateHandle[KEY_COMPLETED_LEVELS] = state.campaignState.completedLevels.toIntArray()
        savedStateHandle[KEY_LEVEL_SCORES] = state.campaignState.levelScores.mapValues { it.value.name }.toMap()
        
        savedStateHandle[KEY_BOARD] = state.board.map { it.name }.toTypedArray()
        savedStateHandle[KEY_STATUS_TYPE] = statusType(state.status)
        savedStateHandle[KEY_CURRENT_PLAYER] = (state.status as? GameStatus.Playing)?.currentPlayer?.name
        savedStateHandle[KEY_WINNER] = (state.status as? GameStatus.Win)?.winner?.name
        savedStateHandle[KEY_WIN_LINE] = (state.status as? GameStatus.Win)?.winningLine?.toIntArray()
        savedStateHandle[KEY_MODE] = state.gameMode?.name
        savedStateHandle[KEY_DIFFICULTY] = state.difficulty?.name
        savedStateHandle[KEY_LOCKED] = state.isBoardLocked
        savedStateHandle[KEY_PLAYER_SIDE] = state.playerSide.name
        savedStateHandle[KEY_SCORE_X] = state.xWins
        savedStateHandle[KEY_SCORE_O] = state.oWins
        savedStateHandle[KEY_SCORE_DRAW] = state.draws
        savedStateHandle[KEY_CURRENT_SCREEN] = state.currentScreen.name
        savedStateHandle[KEY_SELECTED_LEVEL] = state.selectedLevel?.number
        savedStateHandle[KEY_X_MOVES] = state.xMoves.toIntArray()
        savedStateHandle[KEY_O_MOVES] = state.oMoves.toIntArray()
        // AC-F5/AC-G3: вспышка исчезновения и offset панорамы выживают поворот экрана
        savedStateHandle[KEY_VANISH_FLASH] = state.vanishFlashCellIndex ?: NO_FLASH
        savedStateHandle[KEY_BOARD_PAN_X] = state.boardPanX
        savedStateHandle[KEY_BOARD_PAN_Y] = state.boardPanY
        // FEAT-08/FEAT-09: рейтинг (best-per-level + losses), цитаты, секундомер, зум, звук —
        // дубль в SavedStateHandle (поворот экрана); totalScore не храним — вычисляемое свойство
        savedStateHandle[KEY_RATING_BEST] = state.rating.levelBestScores.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        savedStateHandle[KEY_RATING_LOSSES] = state.rating.losses
        savedStateHandle[KEY_SOUND_ENABLED] = state.soundEnabled
        savedStateHandle[KEY_RATING_TIMES] = state.rating.levelTimesSec.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}:${it.value}" }
        savedStateHandle[KEY_RATING_LAST_SHOWN] = state.rating.lastShownIndices.toIntArray()
        savedStateHandle[KEY_SHOW_RATING] = state.showRatingScreen
        savedStateHandle[KEY_RATING_QUOTE] = state.ratingQuote
        savedStateHandle[KEY_LOSS_QUOTE] = state.lossQuote
        savedStateHandle[KEY_FINAL_QUOTE] = state.finalQuote
        savedStateHandle[KEY_LEVEL_ELAPSED] = state.levelElapsedSec
        savedStateHandle[KEY_BOARD_ZOOM] = state.boardZoomPercent
        savedStateHandle[KEY_LAST_MOVE] = state.lastMoveIndex ?: NO_LAST_MOVE
        savedStateHandle[KEY_REMATCH_ATTEMPT] = state.isRematchAttempt
        savedStateHandle[KEY_MOVES_MADE] = state.movesMade
        // FEAT-10 (SPEC §3.1/§3.3): имя игрока, лучший рекорд и история завершённых серий —
        // переживают поворот экрана через SavedStateHandle (Bundle-safe примитивы)
        savedStateHandle[KEY_PLAYER_NAME] = state.rating.playerName
        savedStateHandle[KEY_BEST_CAMPAIGN] = state.rating.bestCampaignScore
        savedStateHandle[KEY_CAMPAIGN_HISTORY] = state.rating.campaignHistory.joinToString(",")
        savedStateHandle[KEY_SHOW_NAME_DIALOG] = state.showNameDialog
        // FEAT-11 S5 (SPEC §3.2): пасхалка «открыть все уровни» переживает поворот экрана
        savedStateHandle[KEY_ALL_LEVELS_UNLOCKED] = state.allLevelsUnlocked
        // FEAT-12 (AC-POLISH-02): «посмотреть поле» после поражения переживает поворот экрана
        savedStateHandle[KEY_LOSS_DIALOG_DISMISSED] = state.isLossDialogDismissed
        // FEAT-13 (SPEC §T4.4): должность НИИ переживает поворот; ступень ролла ("career.tier")
        // принадлежит openRatingScreen — здесь её НЕ пишем (иначе производная ступень затрёт
        // rolledTier и переброс при росте счёта никогда не сработает)
        savedStateHandle[KEY_CAREER_TITLE] = state.careerTitleText
    }

    private fun restoreState(): CampaignUiState {
        // Восстанавливаем CampaignState из примитивных типов
        val lives = savedStateHandle.get<Int>(KEY_LIVES) ?: 3
        val currentLevel = savedStateHandle.get<Int>(KEY_CURRENT_LEVEL) ?: 1
        val completedLevelsArray = savedStateHandle.get<IntArray>(KEY_COMPLETED_LEVELS) ?: intArrayOf()
        val completedLevels = completedLevelsArray.toSet()
        val levelScoresMap = savedStateHandle.get<Map<String, String>>(KEY_LEVEL_SCORES) ?: emptyMap()
        val levelScores = levelScoresMap.mapValues { 
            runCatching { LevelResult.valueOf(it.value) }.getOrNull() ?: LevelResult.DRAW 
        }.mapKeys { 
            runCatching { it.key.toInt() }.getOrNull() ?: 0 
        }
        
        val campaignState = CampaignState(
            lives = lives,
            currentLevel = currentLevel,
            completedLevels = completedLevels,
            levelScores = levelScores
        )
        
        // FEAT-09 (SPEC §6.1/§7.3): рейтинг — из SavedStateHandle (поворот) либо из хранилища
        // (переживает перезапуск приложения). Счётчики X/O/Draw подхватываются из рейтинга,
        // если handle пуст (хранилище в юнит-тестах всегда свежее — изоляция тестов гарантирована).
        val storedRating = ratingStorage.load()
        val rating = if (savedStateHandle.contains(KEY_RATING_BEST)) {
            // FEAT-10 (SPEC §3.1/§3.3): имя, рекорд и история серий реконструируются из handle —
            // переживают поворот; при пустом handle берём из хранилища (перезапуск приложения)
            val base = storedRating.let { stored ->
                RatingStats(
                    levelBestScores = parseLevelTimes(savedStateHandle.get<String>(KEY_RATING_BEST)),
                    losses = savedStateHandle.get<Int>(KEY_RATING_LOSSES) ?: 0,
                    levelTimesSec = parseLevelTimes(savedStateHandle.get<String>(KEY_RATING_TIMES)),
                    xWins = savedStateHandle.get<Int>(KEY_SCORE_X) ?: 0,
                    oWins = savedStateHandle.get<Int>(KEY_SCORE_O) ?: 0,
                    draws = savedStateHandle.get<Int>(KEY_SCORE_DRAW) ?: 0,
                    lastShownIndices = savedStateHandle.get<IntArray>(KEY_RATING_LAST_SHOWN)?.toList() ?: emptyList(),
                    playerName = savedStateHandle.get<String>(KEY_PLAYER_NAME)
                        ?: stored.playerName,
                    bestCampaignScore = savedStateHandle.get<Int>(KEY_BEST_CAMPAIGN)
                        ?: stored.bestCampaignScore,
                    campaignHistory = parseScoreList(savedStateHandle.get<String>(KEY_CAMPAIGN_HISTORY))
                        .ifEmpty { stored.campaignHistory }
                )
            }
            base
        } else {
            storedRating
        }
        
        val boardNames = savedStateHandle.get<Array<String>>(KEY_BOARD)
            ?: return CampaignUiState(
                campaignState = campaignState,
                rating = rating,
                xWins = rating.xWins,
                oWins = rating.oWins,
                draws = rating.draws,
                soundEnabled = runCatching { soundPreferences.isEnabled() }.getOrDefault(true),
                showNameDialog = savedStateHandle.get<Boolean>(KEY_SHOW_NAME_DIALOG) ?: false,
                allLevelsUnlocked = savedStateHandle.get<Boolean>(KEY_ALL_LEVELS_UNLOCKED) ?: false,
                // FEAT-13 (SPEC §T4.4): карьера переживает поворот и на пустом handle
                // (ступень карьеры — производная от restored rating, не требует ключа)
                careerTitleText = savedStateHandle.get<String>(KEY_CAREER_TITLE)
                    ?: CampaignUiState().careerTitleText
            )
        // AC-B3 (FEAT-06): восстанавливаем selectedLevel ДО расчёта размера доски —
        // иначе после поворота экрана 9×9 схлопывалась в 3×3 (рассинхрон restored board size).
        val selectedLevelNumber = savedStateHandle.get<Int>(KEY_SELECTED_LEVEL)
        val selectedLevel = selectedLevelNumber?.let { num ->
            runCatching { CampaignEngine.getLevelInfo(num) }.getOrNull()
        }
        val side = selectedLevel?.boardSize ?: 3
        val expectedSize = side * side
        val board = boardNames.map { runCatching { CellState.valueOf(it) }.getOrDefault(CellState.EMPTY) }
            .let { saved ->
                when {
                    saved.size == expectedSize -> saved
                    // AC-G2 (FEAT-07): расширенное поле Гомоку 15×15 переживает поворот экрана —
                    // принимаем любую квадратную доску больше базовой стороны уровня
                    saved.size > expectedSize && isPerfectSquare(saved.size) -> saved
                    else -> GameRules.emptyBoard(expectedSize)
                }
            }
        val status = restoreStatus(savedStateHandle, board)
        val mode = savedStateHandle.get<String>(KEY_MODE)?.let { runCatching { GameMode.valueOf(it) }.getOrNull() }
        val difficulty = savedStateHandle.get<String>(KEY_DIFFICULTY)?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() }
        val locked = savedStateHandle.get<Boolean>(KEY_LOCKED) ?: false
        val playerSide = savedStateHandle.get<String>(KEY_PLAYER_SIDE)
            ?.let { runCatching { Player.valueOf(it) }.getOrNull() }
            ?: Player.X
        val currentScreen = savedStateHandle.get<String>(KEY_CURRENT_SCREEN)
            ?.let { runCatching { GameScreen.valueOf(it) }.getOrNull() }
            ?: GameScreen.CampaignMap
        val xMoves = savedStateHandle.get<IntArray>(KEY_X_MOVES)?.toList() ?: emptyList()
        val oMoves = savedStateHandle.get<IntArray>(KEY_O_MOVES)?.toList() ?: emptyList()
        
        return CampaignUiState(
            campaignState = campaignState,
            board = board,
            status = status,
            gameMode = mode,
            difficulty = difficulty,
            isBoardLocked = if (status is GameStatus.Playing) locked else false,
            playerSide = playerSide,
            xWins = savedStateHandle.get<Int>(KEY_SCORE_X) ?: rating.xWins,
            oWins = savedStateHandle.get<Int>(KEY_SCORE_O) ?: rating.oWins,
            draws = savedStateHandle.get<Int>(KEY_SCORE_DRAW) ?: rating.draws,
            currentScreen = currentScreen,
            selectedLevel = selectedLevel,
            xMoves = xMoves,
            oMoves = oMoves,
            vanishFlashCellIndex = savedStateHandle.get<Int>(KEY_VANISH_FLASH)
                ?.takeIf { it != NO_FLASH },
            boardPanX = savedStateHandle.get<Int>(KEY_BOARD_PAN_X) ?: 0,
            boardPanY = savedStateHandle.get<Int>(KEY_BOARD_PAN_Y) ?: 0,
            rating = rating,
            showRatingScreen = savedStateHandle.get<Boolean>(KEY_SHOW_RATING) ?: false,
            ratingQuote = savedStateHandle.get<String>(KEY_RATING_QUOTE),
            lossQuote = savedStateHandle.get<String>(KEY_LOSS_QUOTE),
            finalQuote = savedStateHandle.get<String>(KEY_FINAL_QUOTE),
            levelElapsedSec = savedStateHandle.get<Int>(KEY_LEVEL_ELAPSED) ?: 0,
            boardZoomPercent = savedStateHandle.get<Int>(KEY_BOARD_ZOOM) ?: 100,
            lastMoveIndex = savedStateHandle.get<Int>(KEY_LAST_MOVE)?.takeIf { it != NO_LAST_MOVE },
            isRematchAttempt = savedStateHandle.get<Boolean>(KEY_REMATCH_ATTEMPT) ?: false,
            movesMade = savedStateHandle.get<Int>(KEY_MOVES_MADE) ?: 0,
            // FEAT-09 (SPEC §7.3): звук — SavedStateHandle (поворот), дефолт из SharedPreferences
            soundEnabled = savedStateHandle.get<Boolean>(KEY_SOUND_ENABLED)
                ?: runCatching { soundPreferences.isEnabled() }.getOrDefault(true),
            // FEAT-10 (SPEC §3.1): диалог имени переживает поворот (открытый на момент rotation)
            showNameDialog = savedStateHandle.get<Boolean>(KEY_SHOW_NAME_DIALOG) ?: false,
            // FEAT-11 S5 (SPEC §3.2): флаг пасхалки переживает поворот
            allLevelsUnlocked = savedStateHandle.get<Boolean>(KEY_ALL_LEVELS_UNLOCKED) ?: false,
            // FEAT-12 (AC-POLISH-02): закрытый LossDialog («посмотреть поле») переживает поворот —
            // доска с линией бота и кнопками «Заново»/«На карту» восстанавливаются как есть
            isLossDialogDismissed = savedStateHandle.get<Boolean>(KEY_LOSS_DIALOG_DISMISSED) ?: false,
            // FEAT-13 (SPEC §T4.4): должность НИИ переживает поворот (дефолт — ступень 1, вариант 0;
            // ступень карьеры — производная от rating, ключ "career.tier" принадлежит openRatingScreen)
            careerTitleText = savedStateHandle.get<String>(KEY_CAREER_TITLE)
                ?: CampaignUiState().careerTitleText
        )
    }

    // FEAT-10 (SPEC §3.3): парсинг истории серий «8200,9100,7300» → List<Int> (Bundle-safe)
    private fun parseScoreList(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
    }

    // FEAT-08: парсинг «1:95,3:120» → Map<Int, Int> (Bundle-safe представление времён уровней)
    private fun parseLevelTimes(raw: String?): Map<Int, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(",").mapNotNull { pair ->
            val parts = pair.split(":")
            if (parts.size == 2) {
                val level = parts[0].trim().toIntOrNull()?.takeIf { it > 0 }
                val seconds = parts[1].trim().toIntOrNull()?.takeIf { it >= 0 }
                if (level != null && seconds != null) level to seconds else null
            } else {
                null
            }
        }.toMap()
    }

    private fun isPerfectSquare(size: Int): Boolean {
        val side = kotlin.math.sqrt(size.toDouble()).toInt()
        return side > 0 && side * side == size
    }

    private fun resumePendingBotMoveIfNeeded() {
        val current = _uiState.value
        val playing = current.status as? GameStatus.Playing ?: return
        if (current.gameMode != GameMode.PVE) return
        if (playing.currentPlayer != current.botPlayer) return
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

    private fun emptyBoard(): List<CellState> {
        // AC-06 + AC-B3: размер доски СТРОГО из UiState.selectedLevel (3×3=9, 5×5=25, 9×9=81).
        // Никаких дублирующих приватных полей — после рестарта/поворота 9×9 остаётся 9×9.
        val side = _uiState.value.selectedLevel?.boardSize ?: 3
        return GameRules.emptyBoard(side * side)
    }

    companion object {
        const val BOT_DELAY_MS = 300L

        // AC-F5: единая константа длительности вспышки исчезновения (fade-out 300 мс)
        const val VANISH_FLASH_DURATION_MS = 300L

        // FEAT-08: провайдер персистентности рейтинга. MainActivity подставляет SharedPreferences-
        // хранилище до создания ViewModel; в юнит-тестах провайдер не тронут — каждый VM получает
        // свежий InMemoryRatingStorage (изоляция тестов, никаких статических синглтонов).
        @Volatile
        var ratingStorageProvider: (() -> RatingStorage)? = null

        // FEAT-09 (SPEC §7.1/§7.3): провайдеры звука. MainActivity подставляет AndroidSoundPlayer
        // и SharedPreferences-тумблер до создания ViewModel; в unit/Paparazzi-тестах провайдеры
        // не заданы → SoundManager(player = null) — гарантированный no-op без падений.
        @Volatile
        var soundPlayerProvider: (() -> SoundPlayer)? = null

        @Volatile
        var soundPreferencesProvider: (() -> SoundPreferences)? = null

        // AC-05 (FEAT-08): жёсткий кламп зума Гомоку 75..150 процентов
        const val ZOOM_MIN_PERCENT = 75
        const val ZOOM_MAX_PERCENT = 150

        private const val KEY_LIVES = "campaign.lives"
        private const val KEY_CURRENT_LEVEL = "campaign.currentLevel"
        private const val KEY_COMPLETED_LEVELS = "campaign.completedLevels"
        private const val KEY_LEVEL_SCORES = "campaign.levelScores"
        private const val KEY_BOARD = "game.board"
        private const val KEY_STATUS_TYPE = "game.statusType"
        private const val KEY_CURRENT_PLAYER = "game.currentPlayer"
        private const val KEY_WINNER = "game.winner"
        private const val KEY_WIN_LINE = "game.winLine"
        private const val KEY_MODE = "game.mode"
        private const val KEY_DIFFICULTY = "game.difficulty"
        private const val KEY_LOCKED = "game.locked"
        private const val KEY_PLAYER_SIDE = "game.playerSide"
        private const val KEY_SCORE_X = "game.scoreX"
        private const val KEY_SCORE_O = "game.scoreO"
        private const val KEY_SCORE_DRAW = "game.scoreDraw"
        private const val KEY_CURRENT_SCREEN = "game.currentScreen"
        private const val KEY_SELECTED_LEVEL = "game.selectedLevel"
        private const val KEY_X_MOVES = "game.xMoves"
        private const val KEY_O_MOVES = "game.oMoves"
        // FEAT-06-FIX / FEAT-07: вспышка исчезновения и offset панорамы живут в SavedStateHandle
        private const val KEY_VANISH_FLASH = "game.vanishFlashCell"
        private const val KEY_BOARD_PAN_X = "game.boardPanX"
        private const val KEY_BOARD_PAN_Y = "game.boardPanY"
        private const val NO_FLASH = -1

        // FEAT-08 (SPEC §2.1): рейтинг, цитаты, секундомер, зум и рематч — дубль в SavedStateHandle
        // FEAT-09 (SPEC §6.1): totalScore НЕ храним — best-per-level + losses (вычисляемое свойство)
        private const val KEY_RATING_BEST = "rating.bestScores"
        private const val KEY_RATING_LOSSES = "rating.losses"
        private const val KEY_SOUND_ENABLED = "game.soundEnabled"
        private const val KEY_RATING_TIMES = "rating.levelTimes"
        private const val KEY_RATING_LAST_SHOWN = "rating.lastShown"
        private const val KEY_SHOW_RATING = "game.showRating"
        private const val KEY_RATING_QUOTE = "game.ratingQuote"
        private const val KEY_LOSS_QUOTE = "game.lossQuote"
        private const val KEY_FINAL_QUOTE = "game.finalQuote"
        private const val KEY_LEVEL_ELAPSED = "game.levelElapsedSec"
        private const val KEY_BOARD_ZOOM = "game.boardZoomPercent"
        private const val KEY_LAST_MOVE = "game.lastMoveIndex"
        private const val KEY_REMATCH_ATTEMPT = "game.isRematchAttempt"
        private const val KEY_MOVES_MADE = "game.movesMade"
        private const val NO_LAST_MOVE = -1

        // FEAT-10 (SPEC §3.1/§3.3): имя игрока, лучший рекорд, история серий, диалог имени
        private const val KEY_PLAYER_NAME = "rating.playerName"
        private const val KEY_BEST_CAMPAIGN = "rating.bestCampaignScore"
        private const val KEY_CAMPAIGN_HISTORY = "rating.campaignHistory"
        private const val KEY_SHOW_NAME_DIALOG = "game.showNameDialog"
        // FEAT-10-FIX: диалог имени показывался/пропущен — повторный ShowRating сразу ведёт в рейтинг.
        private const val KEY_NAME_PROMPTED = "game.namePrompted"

        // FEAT-11 S5 (SPEC §3.2): пасхалка «открыть все уровни» — переживает поворот экрана
        private const val KEY_ALL_LEVELS_UNLOCKED = "campaign.allLevelsUnlocked"

        // FEAT-12 (AC-POLISH-02): диалог поражения закрыт — «посмотреть поле» переживает поворот
        private const val KEY_LOSS_DIALOG_DISMISSED = "game.isLossDialogDismissed"

        // FEAT-13 (SPEC §T4.4): должность НИИ и ступень карьеры — переживают поворот экрана
        private const val KEY_CAREER_TITLE = "career.title"
        private const val KEY_CAREER_TIER = "career.tier"

        private const val STATUS_IDLE = "idle"
        private const val STATUS_PLAYING = "playing"
        private const val STATUS_WIN = "win"
        private const val STATUS_DRAW = "draw"
    }
}