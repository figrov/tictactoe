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

    /** canUseUndo (SPEC §10.2): есть снимок для восстановления. */
    fun canUndo(snapshot: UndoSnapshot?): Boolean = snapshot != null

    /** Результат отката одного раунда через прямое восстановление из snapshot. */
    data class UndoRoundResult(
        val board: List<CellState>,
        val xMoves: List<Int>,
        val oMoves: List<Int>,
        val movesMade: Int
    )

    /**
     * FEAT-15 (SPEC §2.2): Undo откатывает РАУНД — ход игрока и ответный ход бота
     * через ПРЯМОЕ ВОССТАНОВЛЕНИЕ из [UndoSnapshot] (доска, очереди, movesMade).
     * 
     * Больше НЕ используем replay-симуляцию (ломалась на длинных VANISHING-партиях —
     * вытесненные записи, чередование ходов, пресеты форы).
     * 
     * Возвращает null, если snapshot отсутствует (Undo недоступен).
     */
    fun undoLastRound(snapshot: UndoSnapshot?): UndoRoundResult? {
        if (!canUndo(snapshot)) return null
        val snap = snapshot ?: return null
        return UndoRoundResult(
            board = snap.board,
            xMoves = snap.xMoves,
            oMoves = snap.oMoves,
            movesMade = snap.movesMade
        )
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