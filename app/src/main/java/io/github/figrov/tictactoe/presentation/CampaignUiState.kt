package io.github.figrov.tictactoe.presentation

import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.LevelInfo
import io.github.figrov.tictactoe.domain.model.LevelResult
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.CareerLadder
import io.github.figrov.tictactoe.domain.engine.RatingEngine
import io.github.figrov.tictactoe.domain.gift.GiftOfferState
import io.github.figrov.tictactoe.domain.gift.GiftPhase
import io.github.figrov.tictactoe.domain.gift.GiftToolCharges
import io.github.figrov.tictactoe.domain.gift.PendingBuffs

sealed class UiIntent {
    data class SelectMode(val mode: GameMode) : UiIntent()
    data class SelectDifficulty(val difficulty: Difficulty) : UiIntent()
    data class SelectSide(val side: Player) : UiIntent()
    data class CellClicked(val index: Int) : UiIntent()
    object NewGame : UiIntent()
    object Rematch : UiIntent()
    object BackToMenu : UiIntent()
    object BackToModeSelection : UiIntent()
    object StartCampaign : UiIntent()
    object PlayCurrentLevel : UiIntent()
    object BackToCampaignMap : UiIntent()
    object ResetCampaign : UiIntent()
    
    // Campaign-specific intents
    object CampaignPlayCurrent : UiIntent()
    object CampaignBackToMap : UiIntent()
    data class CampaignLevelSelect(val levelNumber: Int) : UiIntent()

    // AC-G3 (FEAT-07): абсолютный offset панорамы поля 11×11+ в dp (панорамирование drag-жестом)
    data class BoardPan(val xDp: Int, val yDp: Int) : UiIntent()

    // FEAT-08 (SPEC §4.1): модальное окно рейтинга кампании
    object ShowRating : UiIntent()
    object HideRating : UiIntent()

    // FEAT-08 (SPEC §2.1): тик секундомера уровня (пульсирует из UI раз в секунду)
    object TimerTick : UiIntent()

    // FEAT-08 (SPEC §5.2, AC-05): зум Гомоку ±deltaPercent с клампом 75..150
    data class BoardZoom(val deltaPercent: Int) : UiIntent()

    // FEAT-08 (SPEC §4.2): «Начать новую кампанию» — прогресс сброшен, рейтинг сохранён
    object NewCampaign : UiIntent()

    // FEAT-09 (SPEC §7.3): тумблер звука (HUD карты и игрового экрана)
    object ToggleSound : UiIntent()

    // FEAT-10 (SPEC §3.1): имя игрока — сохранение из диалога «Как тебя зовут?»
    // (пустой/пробельный ввод → дефолт «Игрок») и пропуск диалога
    data class SavePlayerName(val name: String) : UiIntent()
    object SkipPlayerName : UiIntent()

    // FEAT-11 S5 (SPEC §3.2): пасхалка «1 — пауза — 5 — пауза — 7» по сердечку в HUD карты —
    // открывает все уровни кампании БЕЗ накрутки очков рейтинга
    object UnlockAllLevelsEasterEgg : UiIntent()

    // FEAT-12 (AC-POLISH-02): закрыть диалог поражения и остаться смотреть поле —
    // доска с линией победы бота, клики заблокированы, под доской «Заново»/«На карту».
    // Флаг сбрасывается при запуске уровня, рематче и выходе на карту.
    object DismissLossDialog : UiIntent()

    // ===== FEAT-14 (SPEC §7.1): «Rewarded Gift Box» — случайный подарок за рекламу =====
    /** Тап по кнопке подарка на карте — открыть диалог предложения (только при ACTIVE). */
    object ShowGiftOffer : UiIntent()

    /** Тап «Смотреть рекламу» — запуск RewardedAdPlayer (дабл-тап при LOADING игнорируется). */
    object WatchGiftAd : UiIntent()

    /** «Позже» / «✕» — закрыть диалог; если окно не истекло, кнопка на карте остаётся активной. */
    object DeclineGiftOffer : UiIntent()

    /** «Отлично!» в состоянии SUCCESS — явное закрытие плашки успеха (anti-ui-slop). */
    object CloseGiftSuccess : UiIntent()

    /** тактический инструмент «Отмена» — откат раунда (ход игрока + ответ бота) через GiftRules. */
    object UseGiftUndo : UiIntent()

    /** тактический инструмент «Подсказка» — лучшая клетка через BotEngine (GiftRules.computeHintCell). */
    object UseGiftHint : UiIntent()

    /** FEAT-08-паттерн: UI-тикер цикла подарков раз в секунду (не персистится, не пишет хранилище). */
    object GiftTimerTick : UiIntent()
}

/**
 * FEAT-14 (SPEC §7.2): состояние rewarded-рекламы в диалоге предложения.
 * LOADING — защита от дабл-тапа «Смотреть рекламу»; после поворота LOADING
 * сбрасывается в OFFER (приз зафиксирован — не теряется, SPEC §6.3 шаг 4).
 */
enum class GiftAdUiState {
    OFFER,
    LOADING,
    SUCCESS
}

enum class GameScreen {
    CampaignMap,
    ModeSelection,
    DifficultySelection,
    SideSelection,
    GameBoard
}

data class CampaignUiState(
    val campaignState: CampaignState = CampaignEngine.createInitialCampaignState(),
    val board: List<CellState> = List(9) { CellState.EMPTY },
    val status: GameStatus = GameStatus.Idle,
    val gameMode: GameMode? = null,
    val difficulty: Difficulty? = null,
    val isBoardLocked: Boolean = false,
    val playerSide: Player = Player.X,
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0,
    val currentScreen: GameScreen = GameScreen.CampaignMap,
    val selectedLevel: LevelInfo? = null,
    val xMoves: List<Int> = emptyList(),
    val oMoves: List<Int> = emptyList(),
    // QA-14-02: полная история ходов без фильтрации (для корректного Undo)
    val xMovesFull: List<Int> = emptyList(),
    val oMovesFull: List<Int> = emptyList(),
    // AC-F5 (FEAT-06-FIX): индекс клетки, с которой только что исчезла фигура (fade-out 300 мс)
    val vanishFlashCellIndex: Int? = null,
    // AC-G3 (FEAT-07): offset панорамы поля 11×11+ в dp (реставрируется после поворота)
    val boardPanX: Int = 0,
    val boardPanY: Int = 0,
    // ===== FEAT-08 (SPEC §2, §4) =====
    // Сквозной рейтинг кампании: totalScore, времена уровней, счётчики, окно анти-повтора фраз
    val rating: RatingStats = RatingStats(),
    // Модальное окно «Рейтинг кампании» (кнопка в HUD карты-саги и финального экрана)
    val showRatingScreen: Boolean = false,
    // Саркастичные цитаты: рейтинг (тир по процентилю), поражение (Tier 1–2), финал L7 (Tier 6)
    val ratingQuote: String? = null,
    val lossQuote: String? = null,
    val finalQuote: String? = null,
    // Секундомер чистого времени текущего уровня, сек (пауза на модалках и карте)
    val levelElapsedSec: Int = 0,
    // Зум Гомоку в процентах (75..150, AC-05)
    val boardZoomPercent: Int = 100,
    // Индекс последнего хода (для кнопки «Центр» камеры Гомоку)
    val lastMoveIndex: Int? = null,
    // Флаг повторного запуска уровня (штраф REMATCH −100 в формуле рейтинга)
    val isRematchAttempt: Boolean = false,
    // Сколько ходов сделал игрок на текущем уровне (для InefficiencyPenalty)
    val movesMade: Int = 0,
    // FEAT-09 (SPEC §7.3): тумблер звука — переживает поворот (SavedStateHandle) и перезапуск (SharedPreferences)
    val soundEnabled: Boolean = true,
    // FEAT-10 (SPEC §3.1): диалог «Как тебя зовут?» — показывается при первом входе в рейтинг
    val showNameDialog: Boolean = false,
    // FEAT-11 S5 (SPEC §3.2): пасхалка открыла все уровни — переживает поворот (SavedStateHandle).
    // БЕЗ накрутки очков: rating.totalScore растёт только от реальных результатов.
    val allLevelsUnlocked: Boolean = false,
    // FEAT-12 (AC-POLISH-02): диалог поражения закрыт («✕» / «Посмотреть поле») — игрок
    // остаётся на доске с линией бота. Сбрасывается при запуске уровня, рематче и выходе
    // на карту; переживает поворот экрана через SavedStateHandle.
    val isLossDialogDismissed: Boolean = false,
    // FEAT-13 (SPEC §T4.4): должность в НИИ — рандомизируется careerRandom при открытии
    // рейтинга или СМЕНЕ карьерной ступени; при повороте экрана текст НЕ прыгает
    // (SavedStateHandle["career.title"]). Дефолт — ступень 1, вариант 0 (детерминированный).
    val careerTitleText: String = CareerLadder.CAREER_TITLES.first().first(),

    // ===== FEAT-14 (SPEC §7.2): «Rewarded Gift Box» =====
    // Конечный автомат предложения: фаза, кулдаун, окно и ЗАФИКСИРОВАНЫЙ приз
    // (в рамках одного окна НЕ перебрасывается — AC-GIFT-03). Переживает поворот
    // (SavedStateHandle) и перезапуск (GiftPrefs, кулдаун НЕ сбрасывается).
    val giftOfferState: GiftOfferState = GiftOfferState(),
    // Диалог предложения открыт (тап кнопки на карте); adState LOADING не персистится —
    // после поворота сбрасывается в OFFER (приз зафиксирован, SPEC §6.3 шаг 4)
    val giftDialogOpen: Boolean = false,
    val giftAdState: GiftAdUiState = GiftAdUiState.OFFER,
    // Название приза для плашки SUCCESS «Подарок получен!» (одноразовое состояние,
    // закрывается кнопкой «Отлично!» — BTN_GIFT_OK)
    val giftSuccessTitle: String? = null,
    // Пассивные баффы на следующую партию (чипы ACTIVE_BUFF_BADGE в HUD уровня)
    val pendingBuffs: PendingBuffs = PendingBuffs(),
    // Заряды тактических инструментов Undo/подсказка (кап 2 на тип, НЕ сгорают с концом партии)
    val toolCharges: GiftToolCharges = GiftToolCharges(),
    // Индекс клетки-подсказки гроссмейстера (золотое кольцо; сброс: ход игрока, отмена, конец партии)
    val hintCellIndex: Int? = null,
    // Фора на старте была применена к ТЕКУЩЕЙ партии — сохраняется при Undo-replay (SPEC §10.4)
    val giftHeadStartApplied: Boolean = false,
    // Бафф «Запасная фигура +1» применён к ТЕКУЩЕЙ VANISHING-партии (лимит фигур +1, AC-GIFT-10)
    val giftExtraFigureApplied: Boolean = false,
    // FEAT-14 (SPEC §7.3/AC-GIFT-07): щит сберёг жизнь в этой партии — для нейтральной
    // плашки LossDialog «Щит сберёг жизнь — жизнь не снята!» (без testTag)
    val shieldSavedLife: Boolean = false,
    // QA-14-02/03: индексы последних исчезнувших фигур X и O для восстановления состояния
    val lastEvictedX: Int? = null,
    val lastEvictedO: Int? = null
) {
    val isGameActive: Boolean get() = status is GameStatus.Playing
    val isGameOver: Boolean get() = status is GameStatus.Win || status is GameStatus.Draw
    val isBotThinking: Boolean get() = isGameActive && gameMode == GameMode.PVE && isBoardLocked
    val botPlayer: Player get() = if (playerSide == Player.X) Player.O else Player.X

    /**
     * Сторона текущего квадратного поля (3/5/9/11/15). После расширения Гомоку
     * 11×11 → 15×15 автоматически становится 15.
     */
    val boardSide: Int get() {
        val side = kotlin.math.sqrt(board.size.toDouble()).toInt()
        return if (side * side == board.size && side > 0) side else 3
    }

    /**
     * AC-04 / AC-F4: индекс старейшей фигуры игрока для пульсации (VANISHING уровни).
     * Возвращается ВСЕГДА, пока у текущего игрока набрано ровно [LevelInfo.maxFigures]
     * фигур на доске и его ход — не «в долю секунды до клика».
     * Индекс гарантированно указывает на фигуру, реально стоящую на доске
     * (устойчивость к рассинхрону истории после FIFO).
     */
    val vanishingOldestFigureIndex: Int? get() {
        val levelType = selectedLevel?.type ?: return null
        if (levelType !in listOf(LevelType.VANISHING_3X3, LevelType.VANISHING_5X5, LevelType.VANISHING_9X9)) return null
        val maxFigures = figuresLimit ?: return null
        val currentPlayer = (status as? GameStatus.Playing)?.currentPlayer ?: return null

        val cell = CellState.fromPlayer(currentPlayer)
        val figuresOnBoard = board.count { it == cell }
        if (figuresOnBoard != maxFigures) return null

        // FEAT-14 (SPEC §10.4/AC-GIFT-09): пресет форы на старте — СТАНЕЙШИЙ фигура,
        // в истории ходов не значится; пока стоит на доске — пульсация указывает на него
        if (giftHeadStartApplied) {
            val side = boardSide
            val center = (side * side - 1) / 2
            if (center in board.indices && board[center] == cell) return center
        }

        val history = if (currentPlayer == Player.X) xMoves else oMoves
        return history.firstOrNull { it in board.indices && board[it] == cell }
    }
    
    val statusText: String get() = when {
        // FEAT-10 (SPEC §4.3): явный статус паузы ИИ — anti-ui-slop «Бот думает…»
        isBotThinking -> "Бот думает…"
        // FEAT-12 (AC-POLISH-02): диалог поражения закрыт — статус объясняет итог на доске
        isLossScreen && isLossDialogDismissed -> "Поражение. Бот собрал линию."
        else -> when (status) {
            GameStatus.Idle -> "Выберите режим игры"
            is GameStatus.Playing -> "Ход: ${status.currentPlayer.name}"
            is GameStatus.Win -> "Победил ${status.winner.name}!"
            GameStatus.Draw -> "Ничья!"
        }
    }
    val difficultyText: String? get() = difficulty?.let { "Сложность: ${it.displayName}" }
    
    val showModeSelection: Boolean get() = currentScreen == GameScreen.ModeSelection
    val showDifficultySelection: Boolean get() = currentScreen == GameScreen.DifficultySelection
    val showSideSelection: Boolean get() = currentScreen == GameScreen.SideSelection
    val showCampaignMap: Boolean get() = currentScreen == GameScreen.CampaignMap
    
    val heartsCount: String get() = campaignState.lives.toString()
    val levelsProgress: String get() = "${campaignState.completedLevels.size}/7"
    // AC-05: bейдж «-1 ❤️» ТОЛЬКО на GameBoard и при проигрыше игрока
    val livesLostBadge: String? get() =
        if (currentScreen == GameScreen.GameBoard && status is GameStatus.Win && status.winner != playerSide) "-1 ❤️" else null
    val levelInfoText: String get() = selectedLevel?.let { "Ур. ${it.number} • ${it.name}" } ?: "Ур. 1 • Классика 3×3"

    /**
     * FEAT-10 (SPEC §5.1): сокращённый формат HUD «Ур. N • Краткое название» (первое слово) —
     * для Landscape и тесных строк, чтобы levelInfoText не выталкивал жизни/звук.
     */
    val levelInfoShortText: String get() = selectedLevel?.let {
        val shortName = it.name.substringBefore(' ').ifBlank { it.name }
        "Ур. ${it.number} • $shortName"
    } ?: "Ур. 1 • Классика"

    // ===== FEAT-08 производные состояния =====

    /**
     * FEAT-08 §5.1: лимит фигур на VANISHING-уровнях (null — не VANISHING).
     * FEAT-14 (SPEC §10.4/AC-GIFT-10): бафф «Запасная фигура +1» ВРЕМЕННО расширяет
     * лимит на +1 для текущей партии (инвариант «лимит == победа» осознанно расширен —
     * тактический подарок); на не-VANISHING уровнях бафф НЕ применяется и хранится.
     */
    val figuresLimit: Int?
        get() = selectedLevel?.maxFigures?.let { base ->
            if (giftExtraFigureApplied) base + 1 else base
        }

    /** FEAT-08 §5.1: фигур игрока на поле сейчас. */
    val playerFiguresOnBoard: Int get() = board.count { it == CellState.fromPlayer(playerSide) }

    /** HUD-индикатор «Фигур на поле: X / max» — на всех VANISHING-уровнях во время игры. */
    val showFiguresCounter: Boolean get() =
        currentScreen == GameScreen.GameBoard && figuresLimit != null

    /**
     * FEAT-08 AC-04: подпись «Старейшая фигура исчезнет на следующем ходу» —
     * когда лимит достигнут и сейчас ход игрока.
     */
    val showVanishingWarning: Boolean get() {
        val max = figuresLimit ?: return false
        if (currentScreen != GameScreen.GameBoard) return false
        if (playerFiguresOnBoard < max) return false
        val playing = status as? GameStatus.Playing ?: return false
        return playing.currentPlayer == playerSide
    }

    /**
     * FEAT-08 §4.2: финальный торжественный экран — победа игрока на L7 (7/7).
     */
    val isFinalVictory: Boolean get() =
        currentScreen == GameScreen.GameBoard &&
            status is GameStatus.Win &&
            (status as GameStatus.Win).winner == playerSide &&
            selectedLevel?.number == FINAL_LEVEL_NUMBER

    /** Секундомер уровня в формате «м:сс». */
    val timerText: String get() = formatStopwatch(levelElapsedSec)

    /** Крупный итоговый счёт для модалки рейтинга. */
    val ratingScoreText: String get() = rating.totalScore.toString()

    /**
     * FEAT-10 (SPEC §3.2): «честный процентиль» — «0%» при totalScore ≤ 0 или
     * (clearedLevels == 0 && losses == 0), иначе «Вы лучше XX% игроков».
     */
    val ratingPercentileText: String get() = RatingEngine.honestPercentileText(
        rating.totalScore, rating.clearedLevels, rating.losses
    )

    /** FEAT-10 (SPEC §3.2): текст «Сыграй первую партию...» при «честном нуле», иначе null. */
    val ratingHonestHint: String? get() =
        if (RatingEngine.isHonestZero(rating.totalScore, rating.clearedLevels, rating.losses)) {
            RatingEngine.HONEST_ZERO_HINT
        } else {
            null
        }

    /** FEAT-10 (SPEC §3.1): персональный заголовок модалки — «Рейтинг: [Имя]». */
    val ratingTitleText: String get() = "Рейтинг: ${rating.playerName.ifBlank { DEFAULT_PLAYER_NAME }}"

    /** FEAT-10 (SPEC §3.3): итог текущей серии vs лучший рекорд за всю историю. */
    val bestCampaignScoreText: String get() = rating.bestCampaignScore.toString()

    // ===== FEAT-13 производные состояния (карьерная лестница НИИ) =====

    /**
     * FEAT-13 (SPEC §T4.2): источник очков карьеры — тот же инвариант, что у houseScore (FEAT-12):
     * max(текущий сквозной рейтинг, лучший рекорд за всю историю). Карьера не «демонтируется»
     * после NewCampaign/ResetCampaign (bestCampaignScore вечен, SPEC §10.4).
     */
    val careerScore: Int get() = maxOf(rating.totalScore, rating.bestCampaignScore)

    /**
     * FEAT-13 (SPEC §T4.2): ступень карьеры 1..6 — ПРОИЗВОДНАЯ от текущего [careerScore]
     * (чистый [CareerLadder.careerTierFor]): карта и модалка читают один источник,
     * рассинхрон структурно невозможен (тот же инвариант, что у houseTier в FEAT-12).
     */
    val careerTier: Int get() = CareerLadder.careerTierFor(careerScore)

    /**
     * FEAT-13 (SPEC §T4.5): подсказка под должностью в модалке рейтинга.
     * Ступени 1–5: «До повышения: N очков»; ступень 6 (вершина): «Высшая должность достигнута».
     */
    val careerHintText: String get() = CareerLadder.nextTierHint(careerScore)

    // ===== FEAT-14 производные состояния (SPEC §7.2, §10.2) =====

    /** Кнопка подарка на карте видна ТОЛЬКО при ACTIVE с зафиксированным призом (в IDLE карта чистая). */
    val giftOfferActive: Boolean
        get() = giftOfferState.phase == GiftPhase.ACTIVE && giftOfferState.offer != null

    /** Название зафиксированного приза на русском (из SPEC §3.1) — null в IDLE. */
    val giftOfferTitle: String? get() = giftOfferState.offer?.type?.displayName

    /** Описание зафиксированного приза на русском (из SPEC §3.1) — null в IDLE. */
    val giftOfferDescription: String? get() = giftOfferState.offer?.type?.description

    /** Чипы активных баффов для HUD (пустой список → контейнер ACTIVE_BUFF_BADGE не рисуется). */
    val activeBuffChips: List<String>
        get() = buildList {
            if (pendingBuffs.sleepyBot) add("Сонный бот")
            if (pendingBuffs.defenseShield) add("Щит от поражения")
            if (pendingBuffs.headStart) add("Фора на старте")
            if (pendingBuffs.extraFigure) add("Запасная фигура +1")
        }

    val undoCharges: Int get() = toolCharges.undoCharges
    val hintCharges: Int get() = toolCharges.hintCharges

    /**
     * «Отмена» кликабельна (SPEC §10.2): партия активна, ход игрока, бот НЕ думает,
     * есть полный раунд (xMoves и oMoves непусты), заряд > 0, игра не завершена.
     * Иначе кнопка НЕ рисуется — никаких серых «молчаливых» блокировок (anti-ui-slop).
     */
    val canUseUndo: Boolean
        get() = isGameActive &&
            !isBoardLocked &&
            (status as? GameStatus.Playing)?.currentPlayer == playerSide &&
            xMoves.isNotEmpty() && oMoves.isNotEmpty() &&
            toolCharges.undoCharges > 0

    /** «Подсказка» кликабельна (SPEC §10.2): ход игрока, бот НЕ думает, заряд > 0. */
    val canUseHint: Boolean
        get() = isGameActive &&
            !isBoardLocked &&
            (status as? GameStatus.Playing)?.currentPlayer == playerSide &&
            toolCharges.hintCharges > 0

    /** Приоритет единой кнопки тактического инструмента (BTN_USE_GIFT_ACTION): Undo → Подсказка. */
    val giftActionLabel: String?
        get() = when {
            canUseUndo -> "Отмена"
            canUseHint -> "Подсказка"
            else -> null
        }

    // ===== FEAT-12 производные состояния =====

    /**
     * FEAT-12 (AC-POLISH-02): партия завершена поражением игрока (победил бот).
     * Для ничьей и победы — false; Used в GameBoardSection для решения «модалка или доска».
     */
    val isLossScreen: Boolean get() =
        isGameOver && status is GameStatus.Win && (status as GameStatus.Win).winner != playerSide

    companion object {
        const val FINAL_LEVEL_NUMBER = 7

        /** FEAT-10 (SPEC §3.1): дефолтное имя игрока при пропуске/пустом вводе. */
        const val DEFAULT_PLAYER_NAME = "Игрок"

        fun formatStopwatch(totalSec: Int): String {
            val safe = totalSec.coerceAtLeast(0)
            return "%d:%02d".format(safe / 60, safe % 60)
        }
    }
}
