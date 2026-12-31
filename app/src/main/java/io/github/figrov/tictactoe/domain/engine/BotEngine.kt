package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelInfo
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import kotlin.math.abs
import kotlin.random.Random

class BotEngine(
    private val random: Random = Random.Default
) {
    /**
     * Выбор хода бота для поля любого размера.
     *
     * Для VANISHING уровней симуляция FIFO через [CampaignEngine.evaluateVanishingBoard].
     *
     * @param boardSize размер поля (9 для 3×3, 25 для 5×5, 81 для 9×9)
     * @param winCondition количество символов в ряд для победы
     * @param maxFigures лимит фигур игрока на поле (null для CLASSIC)
     * @param opponentHistory AC-B4: реальная история ходов оппонента (xMoves/oMoves)
     *   для точной FIFO-симуляции в minimax; при пустом списке — fallback из доски
     * @param maxFiguresOverride FEAT-15 (SPEC §3.1): эффективный лимит фигур бота с баффом «+1 фигура»
     * @param opponentMaxFiguresOverride FEAT-15 (SPEC §3.1): эффективный лимит фигур оппонента
     */
    fun chooseMove(
        board: List<CellState>,
        difficulty: Difficulty,
        botPlayer: Player = Player.O,
        levelType: LevelType? = null,
        moveHistory: List<Int> = emptyList(),
        opponentHistory: List<Int> = emptyList(),
        maxFiguresOverride: Int? = null,
        opponentMaxFiguresOverride: Int? = null
    ): Int? {
        val moves = availableMoves(board)
        if (moves.isEmpty()) return null
        // FEAT-15 (SPEC §3.1, AC-15-04): эффективные лимиты фигур сторон с учётом баффа
        // «Запасная фигура +1» — FIFO-симуляция и doomed-эвристика работают при ПРАВИЛЬНОМ лимите
        val botMax = maxFiguresOverride ?: maxFiguresFor(levelType)
        val oppMax = opponentMaxFiguresOverride ?: maxFiguresFor(levelType)
        
        // AC-03 / AC-05: Fallback на первый ход при отсутствии результата
        return when (difficulty) {
            Difficulty.EASY -> moves[random.nextInt(moves.size)]
            Difficulty.MEDIUM -> mediumMove(board, moves, botPlayer, levelType, moveHistory, opponentHistory, botMax, oppMax) ?: moves.first()
            Difficulty.UNBEATABLE -> {
                // FEAT-13 (SPEC §T2.1): тактический движок угроз (Threat Search) ТОЛЬКО для полей ≥ 5×5
                // на 3×3 (board.size < 25) сразу вызываем minimaxBestMove
                if (board.size >= TACTICAL_MIN_BOARD) {
                    val tactical = tacticalBestMove(board, botPlayer, levelType, moveHistory, opponentHistory, botMax, oppMax)
                    tactical ?: minimaxBestMove(board, botPlayer, levelType, moveHistory, opponentHistory, botMax, oppMax) ?: moves.first()
                } else {
                    minimaxBestMove(board, botPlayer, levelType, moveHistory, opponentHistory, botMax, oppMax) ?: moves.first()
                }
            }
        }
    }

    /**
     * FEAT-09 (SPEC §2.1): Threat Search — тактические приоритеты ходов для UNBEATABLE:
     * 1. Immediate Win — ход, завершающий линию;
     * 2. Immediate Block — блокировка победного хода игрока;
     * 3. Create Threat — открытая пред-победная линия (winCondition−1) или вилка (две угрозы);
     * 4. Block Threat — блокировка открытой линии / вилки игрока;
     * 5. Позиционная оценка — остаётся за minimax + Alpha-Beta (fallback ниже).
     *
     * VANISHING_*: все ветки симулируются через [simulateMove] → [CampaignEngine.evaluateVanishingBoard],
     * поэтому угрозы считаются на реальных FIFO-позициях: бот не строит стратегий на клетках,
     * которые вот-вот исчезнут (старейшая фигура уже снята с доски в результате хода).
     */
    private fun tacticalBestMove(
        board: List<CellState>,
        botPlayer: Player,
        levelType: LevelType?,
        moveHistory: List<Int>,
        opponentHistory: List<Int>,
        botMax: Int?,
        oppMax: Int?
    ): Int? {
        val opponent = botPlayer.opponent()
        val oppHistory = opponentHistory.ifEmpty { historyFromBoard(board, opponent) }
        val winCond = getWinCondition(levelType)

        // Приоритет 1: немедленный победный ход
        findWinningMove(board, botPlayer, levelType, moveHistory, botMax)?.let { return it }
        // Приоритет 2: немедленная блокировка победного хода игрока
        findBlockingMove(board, opponent, levelType, oppHistory)?.let { return it }

        val candidates = if (levelType == LevelType.GOMOKU) {
            gomokuCandidates(board, TACTICAL_GOMOKU_ROOT)
        } else {
            prioritizedMoves(board, candidateMoves(board)).take(TACTICAL_ROOT_LIMIT)
        }
        if (candidates.isEmpty()) return null

        // FEAT-10 (SPEC §4.2): FIFO-угрозы обеспечиваются simulateMove → evaluateVanishingBoard:
        // старейшая фигура side уже снята с доски в симулируемом состоянии, поэтому threatScore
        // автоматически не строит угроз из исчезнувших линий (отдельный excludeIndex не нужен).

        // Приоритет 3: создание вилки / открытой пред-победной линии
        var bestCreate: Int? = null
        var bestCreateScore = 0
        for (index in candidates) {
            val after = simulateMove(board, index, botPlayer, levelType, moveHistory, botMax)?.board ?: continue
            val score = threatScore(after, botPlayer, winCond)
            if (score > bestCreateScore) {
                bestCreateScore = score
                bestCreate = index
            }
        }
        if (bestCreateScore >= FORK_THREAT_THRESHOLD && bestCreate != null) return bestCreate

        // Приоритет 4: блокировка вилки / открытой линии игрока
        var bestBlock: Int? = null
        var bestBlockScore = 0
        for (index in candidates) {
            val after = simulateMove(board, index, opponent, levelType, oppHistory, oppMax)?.board ?: continue
            val score = threatScore(after, opponent, winCond)
            if (score > bestBlockScore) {
                bestBlockScore = score
                bestBlock = index
            }
        }
        if (bestBlockScore >= FORK_THREAT_THRESHOLD && bestBlock != null) return bestBlock

        // Приоритет 5: позиционка — уход в minimax + Alpha-Beta
        return null
    }

    /**
     * FEAT-09: оценка угрозы позиции для [player]:
     * - число немедленных победных клеток (вилка = ≥2, вес 1000 каждая);
     * - число линий с winCondition−1 своими и пустой клеткой (пред-победная, вес 100);
     * - число открытых пред-пред-победных линий winCondition−2 с двумя пустыми (вес 20).
     * Линии — из кэша WinLines; FIFO уже применён вызывающей стороной через simulateMove
     * (FEAT-10 SPEC §4.2): исчезающая фигура отсутствует на входной доске, и её линии
     * не попадают в оценку.
     */
    private fun threatScore(
        board: List<CellState>,
        player: Player,
        winCondition: Int
    ): Int {
        val own = CellState.fromPlayer(player)
        val opponentCell = CellState.fromPlayer(player.opponent())
        val lines = WinLines.cachedWinLines(board.size, winCondition)

        val winningCells = mutableSetOf<Int>()
        var preWinLines = 0
        var openTwoLines = 0
        for (line in lines) {
            if (line.any { it >= board.size }) continue
            val ownCount = line.count { board[it] == own }
            val oppCount = line.count { board[it] == opponentCell }
            if (oppCount > 0) continue
            val emptyCount = line.count { board[it] == CellState.EMPTY }
            if (ownCount == winCondition - 1 && emptyCount >= 1) {
                preWinLines++
                line.filter { board[it] == CellState.EMPTY }.forEach { winningCells.add(it) }
            }
            if (ownCount == winCondition - 2 && emptyCount >= 2) openTwoLines++
        }
        return winningCells.size * 1000 + preWinLines * 100 + openTwoLines * 20
    }

    /**
     * Эвристика среднего уровня: победа → блокировка → случайный ход.
     */
    private fun mediumMove(
        board: List<CellState>,
        moves: List<Int>,
        botPlayer: Player,
        levelType: LevelType?,
        moveHistory: List<Int>,
        opponentHistory: List<Int>,
        botMax: Int?,
        oppMax: Int?
    ): Int {
        val opponent = botPlayer.opponent()
        
        // 1. Выиграть сейчас
        findWinningMove(board, botPlayer, levelType, moveHistory, botMax)?.let { return it }
        
        // 2. Заблокировать угрозу противника (AC-B4: реальная история оппонента для FIFO)
        val oppHistory = opponentHistory.ifEmpty { historyFromBoard(board, opponent) }
        findBlockingMove(board, opponent, levelType, oppHistory)?.let { return it }
        
        // 3. Приоритет центру (если доступен)
        val center = board.size / 2
        if (center in moves) return center
        
        // 4. Случайный ход
        return moves[random.nextInt(moves.size)]
    }

    /**
     * Поиск победного хода.
     */
    internal fun findWinningMove(
        board: List<CellState>,
        player: Player,
        levelType: LevelType?,
        moveHistory: List<Int>,
        maxFigures: Int? = null
    ): Int? {
        for (index in availableMoves(board)) {
            val next = simulateMove(board, index, player, levelType, moveHistory, maxFigures)?.board ?: continue
            val status = GameRules.evaluate(next, getWinCondition(levelType), player.opponent())
            if (status is GameStatus.Win && status.winner == player) return index
        }
        return null
    }
    
    internal fun findBlockingMove(
        board: List<CellState>,
        opponent: Player,
        levelType: LevelType?,
        opponentHistory: List<Int>
    ): Int? {
        val winCondition = getWinCondition(levelType)
        val lines = WinLines.cachedWinLines(board.size, winCondition)
        
        // Ищем все почти-победные линии оппонента
        for (line in lines) {
            if (line.any { it >= board.size }) continue
            val opponentCount = line.count { board[it] == CellState.fromPlayer(opponent) }
            val emptyCount = line.count { board[it] == CellState.EMPTY }
            
            // Если у оппонента почти-победная линия (winCondition-1), блокируем ее
            if (opponentCount == winCondition - 1 && emptyCount == 1) {
                // Находим пустую клетку в этой линии
                val blockingCell = line.firstOrNull { board[it] == CellState.EMPTY }
                if (blockingCell != null) {
                    return blockingCell
                }
            }
        }
        return null
    }

    /**
     * Минимакс с Alpha-Beta отсечением. FEAT-13 (SPEC §T2.1): глубина 4 на 5×5 и 3 на 9×9+
     * с Top-K beam pruning в узлах ([nodeCandidates]); корневые кандидаты — радиус 2
     * (Чебышёв) от фигур, приоритет центра. Бюджет < 300 мс на ход.
     */
    private fun minimaxBestMove(
        board: List<CellState>,
        botPlayer: Player,
        levelType: LevelType?,
        moveHistory: List<Int>,
        opponentHistory: List<Int>,
        botMax: Int?,
        oppMax: Int?
    ): Int? {
        val opponent = botPlayer.opponent()
        val initialBotHistory = moveHistory
        // AC-B4: реальная история оппонента вместо historyFromBoard — точный FIFO в ветках симуляции
        val initialOppHistory = opponentHistory.ifEmpty { historyFromBoard(board, opponent) }
        val maxDepth = depthLimit(board.size)

        // AC-G4 (FEAT-07): Гомоку — открытая/закрытая четвёрка есть критический приоритет:
        // сразу выигрываем, иначе блокируем победный ход противника.
        if (levelType == LevelType.GOMOKU) {
            findWinningMove(board, botPlayer, levelType, initialBotHistory, botMax)?.let { return it }
            findBlockingMove(board, opponent, levelType, initialOppHistory)?.let { return it }
        }

        var bestScore = Int.MIN_VALUE
        var bestMove: Int? = null

        // AC-05: приоритет центра для более раннего отсева; AC-B4: сужение до кандидатов
        // AC-G4: на Гомоку дополнительно режем ветвление по активности соседних клеток
        // FEAT-13 (AC-AI4): корневой КАП 16 для 9×9+ — глубина 3×beam 8 на плотных досках
        // давала 851 мс (Feat06 VANISHING); те же beamCellWeights режут корень до топ-16.
        // Тактический корневой лимит 24 НЕ снижался — это отдельный слой. На 3×3/5×5 корень
        // без капа (≤ 25 клеток, depth 4×beam 10 укладывается в бюджет с запасом).
        val moves = if (levelType == LevelType.GOMOKU) {
            gomokuCandidates(board, GOMOKU_ROOT_BRANCHING)
        } else {
            val rootCandidates = prioritizedMoves(board, candidateMoves(board))
            if (board.size >= LARGE_BOARD_SIZE && rootCandidates.size > MINIMAX_ROOT_LARGE) {
                // FEAT-15: doomed-проверка корня при ЭФФЕКТИВНОМ лимите бота (бафф +1 учтён)
                val rootDoomed = if (botMax != null && initialBotHistory.size >= botMax) {
                    initialBotHistory.firstOrNull()
                } else {
                    null
                }
                val rootWeights = beamCellWeights(board, getWinCondition(levelType), botPlayer, rootDoomed)
                rootCandidates
                    .sortedWith(compareByDescending<Int> { rootWeights[it] })
                    .take(MINIMAX_ROOT_LARGE)
            } else {
                rootCandidates
            }
        }

        for (index in moves) {
            // FEAT-11 S4.1: в глубокую ветку пробрасывается обновлённая FIFO-история (updatedHistory),
            // а не наивное botHistory + index — индексы исчезнувших фигур не остаются в истории
            val sim = simulateMove(board, index, botPlayer, levelType, initialBotHistory, botMax) ?: continue
            val score = minimax(
                board = sim.board,
                isMaximizing = false,
                botPlayer = botPlayer,
                opponent = opponent,
                depth = 1,
                levelType = levelType,
                botHistory = sim.updatedHistory,
                oppHistory = initialOppHistory,
                alpha = Int.MIN_VALUE,
                beta = Int.MAX_VALUE,
                maxDepth = maxDepth,
                botMax = botMax,
                oppMax = oppMax
            )
            if (score > bestScore) {
                bestScore = score
                bestMove = index
            }
        }
        return bestMove
    }

    /**
     * Минимакс с Alpha-Beta pruning. Глубина ограничена [maxDepth] (FEAT-13: 4 для 5×5, 3 для 9×9+).
     */
    private fun minimax(
        board: List<CellState>,
        isMaximizing: Boolean,
        botPlayer: Player,
        opponent: Player,
        depth: Int,
        levelType: LevelType?,
        botHistory: List<Int>,
        oppHistory: List<Int>,
        alpha: Int,
        beta: Int,
        maxDepth: Int,
        botMax: Int?,
        oppMax: Int?
    ): Int {
        val status = GameRules.evaluate(board, getWinCondition(levelType))
        
        // Terminal states
        when (status) {
            is GameStatus.Win -> return if (status.winner == botPlayer) WIN_SCORE - depth else depth - WIN_SCORE
            GameStatus.Draw -> return 0
            else -> Unit
        }
        
        // AC-05: Ограничение глубины для производительности на больших полях
        if (depth >= maxDepth) {
            return evaluatePosition(
                board = board,
                player = botPlayer,
                winCondition = getWinCondition(levelType),
                levelType = levelType,
                // FEAT-13 (SPEC §T2.2): FIFO-штраф «обречённых» линий — истории сторон и лимит фигур
                botHistory = botHistory,
                oppHistory = oppHistory,
                // FEAT-15 (AC-15-04): эффективный лимит бота с баффом «+1 фигура»
                maxFigures = botMax
            )
        }

        // FEAT-13 (SPEC §T2.1): Top-K beam pruning — узкое горлышко по тактическому весу
        // стороны, ходящей в узле (топ-10 на 5×5, топ-8 на 9×9+).
        val sideToMove = if (isMaximizing) botPlayer else opponent
        val sideHistory = if (isMaximizing) botHistory else oppHistory
        val sideMax = if (isMaximizing) botMax else oppMax

        return if (isMaximizing) {
            var best = Int.MIN_VALUE
            var currentAlpha = alpha
            for (index in nodeCandidates(board, levelType, sideToMove, sideHistory, sideMax)) {
                // FEAT-11 S4.1: история обновляется симуляцией (FIFO-удаление + новый ход)
                val sim = simulateMove(board, index, botPlayer, levelType, botHistory, botMax) ?: continue
                best = maxOf(best, minimax(sim.board, false, botPlayer, opponent, depth + 1, levelType, sim.updatedHistory, oppHistory, currentAlpha, beta, maxDepth, botMax, oppMax))
                currentAlpha = maxOf(currentAlpha, best)
                if (beta <= currentAlpha) break // Alpha-beta pruning
            }
            best
        } else {
            var best = Int.MAX_VALUE
            var currentBeta = beta
            for (index in nodeCandidates(board, levelType, sideToMove, sideHistory, sideMax)) {
                val sim = simulateMove(board, index, opponent, levelType, oppHistory, oppMax) ?: continue
                best = minOf(best, minimax(sim.board, true, botPlayer, opponent, depth + 1, levelType, botHistory, sim.updatedHistory, alpha, currentBeta, maxDepth, botMax, oppMax))
                currentBeta = minOf(currentBeta, best)
                if (currentBeta <= alpha) break // Alpha-beta pruning
            }
            best
        }
    }

    /**
     * Эвристическая оценка позиции (используется при достижении максимальной глубины).
     * Score = (Свои_почти_готовые * 10) + (Свои_открытые * 5) - (Враги_почти_готовые * 15)
     * AC-B4: линии берутся из кэша WinLines, а не генерируются заново.
     * AC-G4: для Гомоку — отдельная эвристика (четвёрки/тройки с весами угроз).
     *
     * FEAT-11 S4.4 (SPEC §S4.4) для 5×5 (win=4) и 9×9 (win=5):
     * - БОНУС +40 / −60 за ОТКРЫТУЮ пред-победную линию с двумя свободными концами;
     * - НУЛЕВОЙ атакующий вес линиям, невозможным к достройке до winCondition.
     *
     * FEAT-13 (SPEC §T2.2/§T2.3):
     * - FIFO-штраф ×0.25: на VANISHING_* у стороны с набранными maxFigures линия,
     *  Containing «обречённую» клетку history.first() (сгорит на её следующем ходе),
     *   с playerCount >= winCondition − 1 теряет 75% веса — бот не строит и не блокирует
     *   линии, которым не сбыться;
     * - Детектор вилок: пустая клетка в ≥2 открытых линиях с winCondition − 2 фигурами
     *   стороны и 0 фигур соперника → +85 боту / −110 игроку;
     * - Позиционный центр: +3 центральная клетка, +1 центральное кольцо (симметрично врагу).
     */
    internal fun evaluatePosition(
        board: List<CellState>,
        player: Player,
        winCondition: Int,
        levelType: LevelType? = null,
        botHistory: List<Int> = emptyList(),
        oppHistory: List<Int> = emptyList(),
        maxFigures: Int? = null
    ): Int {
        if (levelType == LevelType.GOMOKU) return evaluateGomokuPosition(board, player)
        val opponent = player.opponent()
        val lines = WinLines.cachedWinLines(board.size, winCondition)

        // FEAT-13 T2.2: «обречённые» клетки — history.first() стороны с набранным лимитом фигур.
        // Работает и для VANISHING_3X3 (3/3): общий код без исключений (SPEC §10.6).
        val vanishing = levelType != null && levelType in VANISHING_TYPES && maxFigures != null
        val doomedForPlayer =
            if (vanishing && botHistory.size >= (maxFigures ?: Int.MAX_VALUE)) botHistory.firstOrNull() else null
        val doomedForOpponent =
            if (vanishing && oppHistory.size >= (maxFigures ?: Int.MAX_VALUE)) oppHistory.firstOrNull() else null

        var score = 0
        // FEAT-13 T2.3: голоса вилок по пустым клеткам (клетка с ≥2 голосами = вилка)
        val ownForkVotes = IntArray(board.size)
        val oppForkVotes = IntArray(board.size)

        for (line in lines) {
            if (line.any { it >= board.size }) continue

            val playerCount = line.count { board[it] == CellState.fromPlayer(player) }
            val opponentCount = line.count { board[it] == CellState.fromPlayer(opponent) }
            val emptyCount = line.count { board[it] == CellState.EMPTY }

            // T2.3: открытая линия с winCondition − 2 своими и без врага — голос за вилку.
            // FEAT-13-FIX: вилки осмысленны ТОЛЬКО при winCondition >= 4 — на 3×3 (win=3)
            // порог winCondition−2 = 1 и голоса ЗАТОПЛЯЮТ оценку (каждая пустая клетка
            // «вилка» в ≥2 линиях с одной фигурой), ломая почти-идеальную игру 3×3
            // (регресс BotEngineTest/GameViewModelTest «unbeatable never loses»).
            // На 3×3 вилки добивает точный minimax, эвристика им не нужна.
            if (winCondition >= 4) {
                if (opponentCount == 0 && playerCount == winCondition - 2) {
                    for (cell in line) if (board[cell] == CellState.EMPTY) ownForkVotes[cell]++
                }
                if (playerCount == 0 && opponentCount == winCondition - 2) {
                    for (cell in line) if (board[cell] == CellState.EMPTY) oppForkVotes[cell]++
                }
            }

            // S4.4: линия с фигурой противника НЕВОЗМОЖНА к достройке до победы —
            // атакующий вес строго нулевой. Оборонительный вес вражеских угроз сохраняется.
            if (opponentCount == 0) {
                // T2.2: если линия содержит обречённую клетку своей стороны → вес ×0.25
                val doomedFactor =
                    if (doomedForPlayer != null && doomedForPlayer in line) DOOMED_LINE_FACTOR else 1.0

                // Свои почти готовые линии (winCondition−1 из winCondition, с пустым концом)
                if (playerCount >= winCondition - 1 && emptyCount > 0) {
                    score += (10 * playerCount * doomedFactor).toInt()
                }

                // S4.4: открытая пред-победная линия с ДВУМЯ свободными концами — бонус +40
                if (playerCount == winCondition - 1 && emptyCount == 1) {
                    val step = line[1] - line[0]
                    val prevFree = (line.first() - step) in board.indices && board[line.first() - step] == CellState.EMPTY
                    val nextFree = (line.last() + step) in board.indices && board[line.last() + step] == CellState.EMPTY
                    if (prevFree && nextFree) score += (OPEN_PRE_WIN_BONUS * doomedFactor).toInt()
                }

                // Свои открытые линии (2 из 4)
                if (playerCount >= 2 && emptyCount >= 2) {
                    score += 5 * playerCount
                }
            }

        // Враги почти готовые — блокируем!
        // АБСОЛЮТНЫЙ ПРИОРИТЕТ: блокировка winCondition-1 имеет высший приоритет над всеми эвристиками
        if (playerCount == 0 && opponentCount >= winCondition - 1 && emptyCount > 0) {
            val doomedFactor =
                if (doomedForOpponent != null && doomedForOpponent in line) DOOMED_LINE_FACTOR else 1.0
            // Вес блокировки безопасный, без риска переполнения
            val tacticalWeight = if (opponentCount == winCondition - 1) 1000 else 15
            val penalty = (tacticalWeight * opponentCount * doomedFactor).toInt()
            score -= penalty
        }

            // S4.4: вражеская открытая пред-победная линия с двумя свободными концами — −60
            if (playerCount == 0 && opponentCount == winCondition - 1 && emptyCount == 1) {
                val step = line[1] - line[0]
                val prevFree = (line.first() - step) in board.indices && board[line.first() - step] == CellState.EMPTY
                val nextFree = (line.last() + step) in board.indices && board[line.last() + step] == CellState.EMPTY
                if (prevFree && nextFree) {
                    val doomedFactor =
                        if (doomedForOpponent != null && doomedForOpponent in line) DOOMED_LINE_FACTOR else 1.0
                    score -= (ENEMY_OPEN_PRE_WIN_PENALTY * doomedFactor).toInt()
                }
            }
        }

        // FEAT-15 (SPEC §3.2): вилки — пустые клетки с ≥2 голосами в открытых линиях winCondition−2
        // АБСОЛЮТНЫЙ ПРИОРИТЕТ: базовая тактика блокировки (winCondition−1) всегда побеждает вилки
        // Если есть тактическая угроза (линия winCondition−1 с пустым концом) — отключаем вилки
        val hasTacticalThreat = WinLines.cachedWinLines(board.size, winCondition).any { line ->
            if (line.any { it >= board.size }) return@any false
            val playerCount = line.count { board[it] == CellState.fromPlayer(player) }
            val emptyCount = line.count { board[it] == CellState.EMPTY }
            playerCount == winCondition - 1 && emptyCount >= 1
        }
        if (!hasTacticalThreat) {
            val ownForkCount = ownForkVotes.count { it >= 2 }
            val oppForkCount = oppForkVotes.count { it >= 2 }
            score += ownForkCount * FORK_BONUS_SELF
            score -= oppForkCount * FORK_BONUS_ENEMY
        }

        // FEAT-13 T2.3: позиционный центр — +3 центральная клетка, +1 кольцо вокруг центра
        val side = sqrt(board.size.toDouble()).toInt()
        if (side > 0) {
            val center = board.size / 2
            val centerRow = center / side
            val centerCol = center % side
            val mine = CellState.fromPlayer(player)
            val theirs = CellState.fromPlayer(opponent)
            for (idx in board.indices) {
                val cell = board[idx]
                if (cell == CellState.EMPTY) continue
                val ring = maxOf(abs(idx / side - centerRow), abs(idx % side - centerCol))
                val bonus = when (ring) {
                    0 -> CENTER_BONUS
                    1 -> CENTER_ZONE_BONUS
                    else -> 0
                }
                if (bonus > 0) {
                    score += if (cell == mine) bonus else -bonus
                }
            }
        }

        return score
    }

    /**
     * AC-G4 (FEAT-07) + FEAT-11 S4.3 (SPEC §S4.3): эвристика Гомоку по кэшированным линиям «5 в ряд».
     *
     * Четвёрка (4 своих + 1 пустая в окне) оценивается по КРАЁМ ОКНА вдоль линии:
     * - `_ X X X X _` (оба конца свободны) — открытая четвёрка → [OPEN_FOUR_SCORE] = 12000;
     * - `O X X X X _` (заперта с одного конца) — закрытая → [CLOSED_FOUR_SCORE] = 4000;
     * - оба конца заняты → 0. Недостижимая ветка `else CLOSED_FOUR_SCORE` (emptyCount == 0,
     *   «4 своих + 1 чужой» — не угроза четвёрки) УДАЛЕНА.
     * Вражеская сторона симметрично (−12000 / −4000) — инвариант FEAT-07 «блокировка вражеской
     * четвёрки приоритетнее своей закрытой» сохраняется тактическим слоем (немедленная победа/
     * блокировка остаётся первым приоритетом, веса вторичны).
     */
    private fun evaluateGomokuPosition(board: List<CellState>, player: Player): Int {
        val opponent = player.opponent()
        val mine = CellState.fromPlayer(player)
        val theirs = CellState.fromPlayer(opponent)
        val lines = WinLines.cachedWinLines(board.size, GOMOKU_WIN_CONDITION)

        var score = 0
        for (line in lines) {
            if (line.any { it >= board.size }) continue

            var mineCount = 0
            var theirsCount = 0
            var emptyCount = 0
            for (i in line) {
                val cell = board[i]
                if (cell == mine) {
                    mineCount++
                } else if (cell == theirs) {
                    theirsCount++
                } else {
                    emptyCount++
                }
            }

            // Свои четвёрки — критический приоритет; open/closed по свободным краям окна
            if (mineCount == 4 && theirsCount == 0 && emptyCount == 1) {
                score += fourThreatScore(board, line)
            }
            // Открытая тройка
            if (mineCount == 3 && theirsCount == 0 && emptyCount == 2) score += OPEN_THREE_SCORE
            if (mineCount == 2 && theirsCount == 0 && emptyCount == 3) score += 60
            if (mineCount == 1 && theirsCount == 0) score += 10

            // Вражеские четвёрки — симметрично (−12000 / −4000), блокируем обязательно
            if (theirsCount == 4 && mineCount == 0 && emptyCount == 1) {
                score -= fourThreatScore(board, line)
            }
            if (theirsCount == 3 && mineCount == 0 && emptyCount == 2) score -= OPEN_THREE_SCORE + 100
            if (theirsCount == 2 && mineCount == 0 && emptyCount == 3) score -= 50
        }

        return score
    }

    /**
     * FEAT-11 S4.3: вес угрозы «4 своих + 1 пустая» в 5-клеточном окне [line]:
     * пустая клетка окна — один из концов четвёрки; проверяем клетку ЗА ПРОТИВОПОЛОЖНЫМ
     * краем окна вдоль линии: свободна → открытая четвёрка (12000), занята → закрытая (4000).
     * Пустая клетка в середине (разрывная четвёрка `X X _ X X`) — немедленный победный ход,
     * вес закрытой четвёрки (тактический слой перехватит её раньше).
     */
    private fun fourThreatScore(board: List<CellState>, line: List<Int>): Int {
        val gapIdx = line.firstOrNull { board[it] == CellState.EMPTY } ?: return CLOSED_FOUR_SCORE
        val emptyPos = line.indexOf(gapIdx)
        if (emptyPos != 0 && emptyPos != line.size - 1) {
            // Разрывная четвёрка (gap в середине) — немедленная победа, вес закрытой
            return CLOSED_FOUR_SCORE
        }
        val step = line[1] - line[0]
        val farEnd = if (emptyPos == 0) line.last() + step else line.first() - step
        val farFree = farEnd in board.indices && board[farEnd] == CellState.EMPTY
        return if (farFree) OPEN_FOUR_SCORE else CLOSED_FOUR_SCORE
    }

    /**
     * FEAT-11 S4.1 (SPEC §S4.1): результат симуляции хода — доска И обновлённая FIFO-история.
     * На VANISHING-уровнях история обязана нести индексы РЕАЛЬНО стоящих фигур:
     * при повторном занятии клетки на глубине 2–3 FIFO удаляет старейшую фигуру, а не свежую.
     */
    private data class SimulatedMove(
        val board: List<CellState>,
        val updatedHistory: List<Int>
    )

    /**
     * Симуляция хода с учётом FIFO для VANISHING уровней.
     * Возвращает [SimulatedMove]: постанетию доски и историю ходов игрока после хода —
     * с удалением индекса исчезнувшей фигуры (FIFO) и добавлением нового хода.
     */
    private fun simulateMove(
        board: List<CellState>,
        index: Int,
        player: Player,
        levelType: LevelType?,
        moveHistory: List<Int>,
        maxFigures: Int? = null
    ): SimulatedMove? {
        return if (levelType != null && levelType in VANISHING_TYPES) {
            // FEAT-15 (AC-15-04): эффективный лимит стороны (бафф «+1 фигура» учтён)
            CampaignEngine.evaluateVanishingBoard(board, player, index, levelType, moveHistory, maxFigures)?.let { result ->
                val removed = result.removedFigureIndex
                var history = moveHistory + index
                if (removed != null) {
                    // FIFO: индексы удалённых фигур не остаются в истории — иначе на глубине 2–3
                    // повторное занятие клетки удаляло бы СВЕЖУЮ фигуру вместо старейшей (регресс S4.1)
                    val pos = history.indexOf(removed)
                    if (pos >= 0) history = history.toMutableList().also { it.removeAt(pos) }
                }
                SimulatedMove(result.board, history)
            }
        } else {
            GameRules.applyMove(board, index, player)?.let { SimulatedMove(it, moveHistory + index) }
        }
    }

    /**
     * История ходов из текущих позиций на доске (для оппонента).
     */
    private fun historyFromBoard(board: List<CellState>, player: Player): List<Int> {
        val cell = CellState.fromPlayer(player)
        return board.indices.filter { board[it] == cell }
    }

    /**
     * AC-B4: кандидаты хода для больших полей (сторона ≥ 5) — пустые клетки в радиусе
     * [CANDIDATE_RADIUS] ( Чебышёвское расстояние) от уже стоящих фигур.
     * На 9×9 это срезает перебор всех 81 клетки на каждом узле minimax.
     * Для 3×3 и пустой доски возвращаются все пустые клетки.
     */
    private fun candidateMoves(board: List<CellState>): List<Int> {
        val empty = availableMoves(board)
        if (empty.isEmpty()) return empty
        val side = sqrt(board.size.toDouble()).toInt()
        if (side < CANDIDATE_RADIUS_MIN_SIDE) return empty
        val occupied = board.withIndex().filter { it.value != CellState.EMPTY }.map { it.index }
        if (occupied.isEmpty()) return empty
        val candidates = empty.filter { idx ->
            val r = idx / side
            val c = idx % side
            occupied.any { o ->
                maxOf(abs(r - o / side), abs(c - o % side)) <= CANDIDATE_RADIUS
            }
        }
        // Safety-fallback: если радиус ничего не поймал — все пустые клетки
        return candidates.ifEmpty { empty }
    }

    /**
     * FEAT-13 (SPEC §T2.1): глубина minimax:
     * - boardCells <= 9 (3×3) -> полный перебор до конца партии (depth 9)
     * - boardCells < LARGE_BOARD_SIZE (5×5) -> MINIMAX_MAX_DEPTH (4)
     * - boardCells >= LARGE_BOARD_SIZE (9×9+) -> MINIMAX_MAX_DEPTH_LARGE (3)
     */
    private fun depthLimit(boardCells: Int): Int =
        when {
            boardCells <= 9 -> 9 // полный перебор до конца партии для 3×3
            boardCells < LARGE_BOARD_SIZE -> MINIMAX_MAX_DEPTH // 4 для 5×5
            else -> MINIMAX_MAX_DEPTH_LARGE // 3 для 9×9+
        }

    /**
     * FEAT-13 (SPEC §T2.1): кандидаты для узлов minimax:
     * - для board.size <= 9 (3×3) возвращаем prioritizedMoves без обрезки beam-шириной
     * - для больших полей используем Top-K beam pruning с тактическими весами
     */
    private fun nodeCandidates(
        board: List<CellState>,
        levelType: LevelType?,
        sideToMove: Player,
        sideHistory: List<Int>,
        sideMax: Int? = null
    ): List<Int> {
        if (board.size <= 9) {
            // Для 3×3 не используем beam-обрезку, полный перебор
            return prioritizedMoves(board, candidateMoves(board))
        }
        
        if (levelType == LevelType.GOMOKU) {
            return gomokuCandidates(board, BEAM_WIDTH_LARGE)
        }
        val candidates = candidateMoves(board)
        val beam = if (board.size >= LARGE_BOARD_SIZE) BEAM_WIDTH_LARGE else BEAM_WIDTH_SMALL
        if (candidates.size <= beam) return prioritizedMoves(board, candidates)
        
        // FEAT-15: эффективный лимит стороны (бафф «+1 фигура» учтён)
        val maxFigures = sideMax ?: maxFiguresFor(levelType)
        val doomed =
            if (maxFigures != null && sideHistory.size >= maxFigures) sideHistory.firstOrNull() else null
        val weights = beamCellWeights(board, getWinCondition(levelType), sideToMove, doomed)
        val center = board.size / 2
        return candidates
            .sortedWith(compareByDescending<Int> { weights[it] }.thenBy { abs(it - center) })
            .take(beam)
    }

    /**
     * FEAT-13 (SPEC §T2.1/§T2.2): быстрые тактические веса пустых клеток для beam-сортировки.
     * Одиночный проход по линиям (O(линии×длина) на узел, НОЛЬ аллокаций на кандидата —
     * в отличие от threatScore-на-каждого-кандидата, что давало 2-5 секунд на 9×9):
     * победная клетка +1000, открытая двойка (winCondition−2) +60, прочие свои фигуры ×10;
     * линии через «обречённую» клетку (history.first() при набранном лимите) — ×0.25.
     */
    private fun beamCellWeights(
        board: List<CellState>,
        winCondition: Int,
        sideToMove: Player,
        doomedCell: Int?
    ): IntArray {
        val weights = IntArray(board.size)
        val mine = CellState.fromPlayer(sideToMove)
        val theirs = CellState.fromPlayer(sideToMove.opponent())
        val lines = WinLines.cachedWinLines(board.size, winCondition)
        for (line in lines) {
            if (line.any { it >= board.size }) continue
            val ownCount = line.count { board[it] == mine }
            val oppCount = line.count { board[it] == theirs }
            if (oppCount > 0) continue // Линия с фигурой врага — не свой темп
            val emptyCells = line.filter { board[it] == CellState.EMPTY }
            if (emptyCells.isEmpty()) continue
            val factor = if (doomedCell != null && doomedCell in line) DOOMED_LINE_FACTOR else 1.0
            when {
                ownCount == winCondition - 1 ->
                    emptyCells.forEach { weights[it] += (1000 * factor).toInt() }
                ownCount == winCondition - 2 ->
                    emptyCells.forEach { weights[it] += (60 * factor).toInt() }
                ownCount > 0 ->
                    emptyCells.forEach { weights[it] += (ownCount * 10 * factor).toInt() }
            }
        }
        return weights
    }

    /**
     * AC-G4: отбор кандидатов Гомоку по «активности соседей» с привязкой к центру —
     * детерминированно, без Random.
     *
     * FEAT-11 S4.2 (SPEC §S4.2): слепые зоны закрыты — бонус пустым клеткам, которые стоят
     * НА ОДНОЙ ЛИНИИ с двумя фигурами в радиусе 2 (разорванные тройки `X _ X` / `X X _ X`
     * и вилки). Базовый радиус 1 по Чебышёву такие клетки недооценивал: у разрыва/activity
     * те же 2 соседних фигуры, но сортировка резала их первыми. Теперь line-bonus поднимает
     * их в топе; корневой лимит поднят 16 → 24.
     */
    private fun gomokuCandidates(board: List<CellState>, limit: Int): List<Int> {
        val candidates = candidateMoves(board)
        if (candidates.size <= limit) return candidates
        val side = sqrt(board.size.toDouble()).toInt()
        val center = board.size / 2
        return candidates
            .map { idx ->
                idx to (neighborActivity(board, idx, side) * 2 + brokenLineBonus(board, idx, side))
            }
            .sortedWith(
                compareByDescending<Pair<Int, Int>> { it.second }
                    .thenBy { abs(it.first - center) }
            )
            .take(limit)
            .map { it.first }
    }

    /**
     * FEAT-11 S4.2: бонус «клетка на одной линии с двумя фигурами в радиусе 2» —
     * разорванная тройка `X _ X`, `X X _ X` и вилки. Перебор 4 направлений линии,
     * занятые клетки на смещениях ±1..±2 от пустой клетки.
     */
    private fun brokenLineBonus(board: List<CellState>, index: Int, side: Int): Int {
        if (board[index] != CellState.EMPTY) return 0
        val r = index / side
        val c = index % side
        val directions = arrayOf(
            intArrayOf(0, 1), intArrayOf(1, 0), intArrayOf(1, 1), intArrayOf(1, -1)
        )
        var bonus = 0
        for (dir in directions) {
            var onLine = 0
            for (offset in -2..2) {
                if (offset == 0) continue
                val rr = r + dir[0] * offset
                val cc = c + dir[1] * offset
                if (rr !in 0 until side || cc !in 0 until side) continue
                if (board[rr * side + cc] != CellState.EMPTY) onLine++
            }
            if (onLine >= 2) bonus += 10
        }
        return bonus
    }

    private fun neighborActivity(board: List<CellState>, index: Int, side: Int): Int {
        val r = index / side
        val c = index % side
        var count = 0
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val rr = r + dr
                val cc = c + dc
                if (rr in 0 until side && cc in 0 until side &&
                    board[rr * side + cc] != CellState.EMPTY
                ) {
                    count++
                }
            }
        }
        return count
    }

    /**
     * Приоритезированные кандидаты: центр, углы, затем остальные.
     */
    private fun prioritizedMoves(board: List<CellState>, candidates: List<Int>): List<Int> {
        val center = board.size / 2
        val side = sqrt(board.size.toDouble()).toInt()
        val corners = setOf(0, side - 1, (side - 1) * side, side * side - 1)
        return candidates.sortedWith(compareBy({ it != center }, { it !in corners }))
    }

    private fun availableMoves(board: List<CellState>): List<Int> =
        board.indices.filter { board[it] == CellState.EMPTY }
    
    private fun getWinCondition(levelType: LevelType?): Int {
        if (levelType == null) return 3
        return LEVELS_BY_TYPE[levelType]?.winCondition ?: 3
    }

    /** FEAT-13 (SPEC §T2.2): лимит фигур стороны для FIFO-штрафа (null — не VANISHING). */
    private fun maxFiguresFor(levelType: LevelType?): Int? =
        levelType?.let { LEVELS_BY_TYPE[it]?.maxFigures }

    private fun sqrt(x: Double): Double = kotlin.math.sqrt(x)

    companion object {
        private val VANISHING_TYPES = setOf(
            LevelType.VANISHING_3X3,
            LevelType.VANISHING_5X5,
            LevelType.VANISHING_9X9
        )

        // FEAT-13 (SPEC §T2.1, AC-AI1): константы глубины и beam читаются из companion object.
        // Глубина 4 на 5×5 с топ-10 (10⁴ листьев — допустимо при alpha-beta);
        // глубина 3 на 9×9+ с топ-8. Корневые лимиты (TACTICAL_*) НЕ снижались.
        internal const val MINIMAX_MAX_DEPTH = 4
        internal const val MINIMAX_MAX_DEPTH_LARGE = 3
        internal const val BEAM_WIDTH_SMALL = 10
        internal const val BEAM_WIDTH_LARGE = 8
        // FEAT-13 (AC-AI4): корневой кап minimax для 9×9+ (тактический TACTICAL_ROOT_LIMIT=24 не тронут)
        private const val MINIMAX_ROOT_LARGE = 16

        // FEAT-13 (SPEC §T2.2/T2.3): веса FIFO-штрафа, вилок и позиционного центра
        internal const val DOOMED_LINE_FACTOR = 0.25 // обречённая линия теряет 75% веса
        internal const val FORK_BONUS_SELF = 85
        internal const val FORK_BONUS_ENEMY = 110
        internal const val CENTER_BONUS = 3
        internal const val CENTER_ZONE_BONUS = 1

        private const val LARGE_BOARD_SIZE = 81 // 9×9 (и больше: 11×11, 15×15)
        private const val CANDIDATE_RADIUS = 2 // AC-B4: радиус кандидатов в клетках
        private const val CANDIDATE_RADIUS_MIN_SIDE = 5 // сужение кандидатов только для полей ≥ 5×5
        private const val WIN_SCORE = 1000
        // AC-G4 (FEAT-07) + FEAT-11 S4.3: Гомоку — веса эвристики и резание ветвления для бюджета < 300 мс.
        // S4.3: открытая четвёрка 10000 → 12000, закрытая 8000 → 4000 (проверка краёв окна).
        private const val GOMOKU_WIN_CONDITION = 5
        private const val OPEN_FOUR_SCORE = 12000
        private const val CLOSED_FOUR_SCORE = 4000
        private const val OPEN_THREE_SCORE = 600
        // FEAT-11 S4.2: корневой лимит Гомоку 16 → 24 (разорванные тройки и вилки радиуса 2)
        private const val GOMOKU_ROOT_BRANCHING = 24
        // FEAT-13: GOMOKU_NODE_BRANCHING (12) УДАЛЁН — узкий beam теперь единый BEAM_WIDTH_LARGE (8)
        // FEAT-09 (SPEC §2.1): тактический слой Threat Search — бюджеты кандидатов
        private const val TACTICAL_MIN_BOARD = 25 // тактика для полей ≥ 5×5; 3×3 — точный minimax
        private const val TACTICAL_ROOT_LIMIT = 24 // корневой лимит кандидатов не-Гомоку
        private const val TACTICAL_GOMOKU_ROOT = 24 // FEAT-11 S4.2: корневой лимит кандидатов Гомоку 16 → 24
        private const val FORK_THREAT_THRESHOLD = 1000 // вилка/четвёрка — обязательный ход
        // FEAT-11 S4.4: веса открытых пред-победных линий (5×5/9×9) с двумя свободными концами
        private const val OPEN_PRE_WIN_BONUS = 40
        private const val ENEMY_OPEN_PRE_WIN_PENALTY = 60

        // FEAT-13 (SPEC §10.5): кэш уровней по типу — winCondition/maxFigures читаются из
        // LevelInfo (хардкода «3» в тактическом слое больше нет), без аллокации списка на каждый вызов
        private val LEVELS_BY_TYPE: Map<LevelType, LevelInfo> =
            LevelInfo.all().associateBy { it.type }
    }
}
