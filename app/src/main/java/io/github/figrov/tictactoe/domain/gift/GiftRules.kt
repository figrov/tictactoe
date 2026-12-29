package io.github.figrov.tictactoe.domain.gift

import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.GameRules
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import kotlin.math.sqrt

/**
 * FEAT-14 (SPEC §10.4): чистые доменные контракты баффов, Undo и подсказки.
 *
 * Все функции детерминированны и не зависят от Android SDK. Направление зависимостей
 * domain.gift → domain.engine (BotEngine/CampaignEngine) — обратного нет, циклов нет.
 * Вызываются из presentation-слоя (CampaignViewModel) на старте партии / в обработчиках
 * интентов UseGiftUndo / UseGiftHint / recordLevelResult.
 */
object GiftRules {

    private val VANISHING_LEVELS = setOf(
        LevelType.VANISHING_3X3,
        LevelType.VANISHING_5X5,
        LevelType.VANISHING_9X9
    )

    fun isVanishingLevel(levelType: LevelType): Boolean = levelType in VANISHING_LEVELS

    // ===== Сонный бот (AC-GIFT-08) =====

    /** Бафф тратится только если сложность уровня НЕ EASY (на L1 бафф сохраняется). */
    fun sleepyBotApplies(difficulty: Difficulty): Boolean = difficulty != Difficulty.EASY

    /** UNBEATABLE/MEDIUM → EASY при активном баффе; иначе сложность без изменений. */
    fun resolveDifficulty(sleepyBotActive: Boolean, difficulty: Difficulty): Difficulty =
        if (sleepyBotActive && sleepyBotApplies(difficulty)) Difficulty.EASY else difficulty

    // ===== Фора на старте (AC-GIFT-09) =====

    /**
     * Центр доски: индекс `(side² − 1) / 2` (3×3 → 4, 5×5 → 12, 9×9 → 40, 11×11 → 60).
     * Мгновенной победы не даёт — всего 1 фигура.
     */
    fun headStartCenterIndex(boardSize: Int): Int {
        val side = sqrt(boardSize.toDouble()).toInt()
        require(side * side == boardSize) { "Доска не квадратная: $boardSize" }
        return (side * side - 1) / 2
    }

    // ===== Запасная фигура +1 (AC-GIFT-10) =====

    /**
     * +1 к maxFigures ТОЛЬКО на VANISHING-уровнях (инвариант «лимит == победа»
     * осознанно расширен на +1 — тактический подарок). На не-VANISHING уровне
     * baseMaxFigures без изменений — бафф хранится до ближайшего VANISHING-уровня.
     */
    fun resolveMaxFigures(
        extraFigureActive: Boolean,
        levelType: LevelType,
        baseMaxFigures: Int?
    ): Int? = if (extraFigureActive && isVanishingLevel(levelType) && baseMaxFigures != null) {
        baseMaxFigures + 1
    } else {
        baseMaxFigures
    }

    // ===== Щит от поражения (AC-GIFT-07) =====

    /** Результат применения поражения: новые жизни + сгорел ли щит. */
    data class LossOutcome(val lives: Int, val shieldConsumed: Boolean)

    /**
     * Щит сгорает ТОЛЬКО при поражении — жизнь НЕ снимается. Победа/ничья щит не тратят
     * (вызывающий НЕ применяет LossOutcome к победе/ничьей — бафф держится до первого поражения).
     */
    fun applyLoss(lives: Int, shieldActive: Boolean): LossOutcome =
        if (shieldActive) {
            LossOutcome(lives = lives, shieldConsumed = true)
        } else {
            LossOutcome(lives = lives - 1, shieldConsumed = false)
        }

    // ===== Отмена хода / Undo (AC-GIFT-11) =====

    /** canUseUndo (SPEC §10.2): есть полный раунд — ход игрока И ответный ход бота. */
    fun canUndo(xMoves: List<Int>, oMoves: List<Int>): Boolean =
        xMoves.isNotEmpty() && oMoves.isNotEmpty()

    /** Результат отката одного раунда: усечённые истории + восстановленная доска. */
    data class UndoRoundResult(
        val xMoves: List<Int>,
        val oMoves: List<Int>,
        val board: List<CellState>
    )

    /**
     * Undo откатывает РАУНД — ход игрока и ответный ход бота: `xMoves`/`oMoves` минус
     * по последней записи, доска восстанавливается ПОВТОРОМ (replay) усечённой истории
     * через [CampaignEngine] (VANISHING-safe: исчезнувшая при отменённом ходе фигура
     * возвращается). [presetFigures] — фора на старте (если применялась к этой партии):
     * сохраняется, в FIFO-историю ходов не входит и старейшей фигурой не считается.
     * [maxFiguresOverride] — FEAT-14 (AC-GIFT-10): бафф «Запасная фигура +1» для текущей
     * партии (replay должен использовать тот же лимит, что и живая игра).
     *
     * Возвращает null, если полного раунда для отката нет (пусто/только один ход).
     */
    fun undoLastRound(
        xMoves: List<Int>,
        oMoves: List<Int>,
        boardSize: Int,
        levelType: LevelType,
        firstPlayer: Player = Player.X,
        presetFigures: List<Int> = emptyList(),
        maxFiguresOverride: Int? = null
    ): UndoRoundResult? {
        if (!canUndo(xMoves, oMoves)) return null
        val truncatedX = xMoves.dropLast(1)
        val truncatedO = oMoves.dropLast(1)
        val board = replayBoard(
            truncatedX, truncatedO, boardSize, levelType, firstPlayer,
            presetFigures, maxFiguresOverride
        )
        return UndoRoundResult(truncatedX, truncatedO, board)
    }

    /** Replay усечённой истории на пустую доску (+ пресеты форы на старте). */
    private fun replayBoard(
        xMoves: List<Int>,
        oMoves: List<Int>,
        boardSize: Int,
        levelType: LevelType,
        firstPlayer: Player,
        presetFigures: List<Int>,
        maxFiguresOverride: Int?
    ): List<CellState> {
        var board = GameRules.emptyBoard(boardSize)
        presetFigures.forEach { idx ->
            if (idx in board.indices && board[idx] == CellState.EMPTY) {
                board = board.toMutableList().also { it[idx] = CellState.X }
            }
        }
        // Истории чередуются: раунд r — это ход №r/2 каждой стороны (X№k и O№k образуют
        // раунд k), поэтому totalRounds = 2 ходов на раунд, а индекс внутри истории — round/2.
        val totalRounds = 2 * maxOf(xMoves.size, oMoves.size)
        for (round in 0 until totalRounds) {
            val player = if ((round % 2 == 0) == (firstPlayer == Player.X)) Player.X else Player.O
            val moveNumber = round / 2
            val index = if (player == Player.X) xMoves.getOrNull(moveNumber) else oMoves.getOrNull(moveNumber)
            if (index == null) continue
            // QA-14-02: при replay используем ПОЛНУЮ историю, чтобы корректно восстановить
            // исчезнувшие фигуры при отмене. Это критично для AC-GIFT-11.
            val fullHistory = if (player == Player.X) xMoves else oMoves
            board = if (isVanishingLevel(levelType)) {
                CampaignEngine.evaluateVanishingBoard(
                    board = board,
                    player = player,
                    index = index,
                    levelType = levelType,
                    moveHistory = fullHistory,
                    maxFiguresOverride = maxFiguresOverride,
                    presetFigures = presetFigures
                )?.board ?: board
            } else {
                GameRules.applyMove(board, index, player) ?: board
            }
        }
        return board
    }

    // ===== Подсказка гроссмейстера (AC-GIFT-12) =====

    /**
     * Лучший ход для стороны [humanPlayer] через публичный [BotEngine.chooseMove]
     * (botPlayer = сторона игрока — движок считает лучший ход ДЛЯ этой стороны:
     * Threat Search / minimax + Alpha-Beta в ветке UNBEATABLE). Циклических зависимостей нет:
     * domain.gift → domain.engine, engine о подарках не знает.
     */
    fun computeHintCell(
        botEngine: BotEngine,
        board: List<CellState>,
        levelType: LevelType,
        humanMoves: List<Int>,
        botMoves: List<Int>,
        humanPlayer: Player
    ): Int? = botEngine.chooseMove(
        board = board,
        difficulty = Difficulty.UNBEATABLE,
        botPlayer = humanPlayer,
        levelType = levelType,
        moveHistory = humanMoves,
        opponentHistory = botMoves
    )
}