package io.github.figrov.tictactoe.domain.engine

import java.util.concurrent.ConcurrentHashMap

/**
 * Генератор выигрышных линий для поля любого размера.
 * Поддерживает 3×3 (win=3), 5×5 (win=3 или win=4), 9×9 (win=5),
 * 11×11 и 15×15 (win=5, FEAT-07 Гомоку).
 *
 * AC-B4 (FEAT-06): кэширование сгенерированных линий по паре (boardSize, winCondition),
 * чтобы minimax не пересчитывал ~140 линий 9×9 (или 252/572 линий 11×11/15×15)
 * на каждом узле дерева.
 */
object WinLines {

    private val lineCache = ConcurrentHashMap<Pair<Int, Int>, List<List<Int>>>()

    /**
     * Кэшированная генерация линий: первый вызов считает, остальные берут из cache.
     * Потокобезопасно (ConcurrentHashMap.getOrPut).
     */
    fun cachedWinLines(boardSize: Int, winCondition: Int): List<List<Int>> =
        lineCache.getOrPut(boardSize to winCondition) { generateWinLines(boardSize, winCondition) }
    
    /**
     * Generate all winning lines for a board of given size with win condition N in a row.
     * @param boardSize total cells (9 for 3x3, 25 for 5x5, 81 for 9x9)
     * @param winCondition number of consecutive symbols to win
     */
    fun generateWinLines(boardSize: Int, winCondition: Int): List<List<Int>> {
        val side = sqrt(boardSize.toDouble()).toInt()
        if (side * side != boardSize) return emptyList() // Not a square board
        
        val lines = mutableListOf<List<Int>>()
        
        // Horizontal lines
        for (row in 0 until side) {
            for (col in 0 until side - winCondition + 1) {
                val line = (0 until winCondition).map { row * side + col + it }
                lines.add(line)
            }
        }
        
        // Vertical lines
        for (col in 0 until side) {
            for (row in 0 until side - winCondition + 1) {
                val line = (0 until winCondition).map { (row + it) * side + col }
                lines.add(line)
            }
        }
        
        // Diagonal lines (top-left to bottom-right)
        for (row in 0 until side - winCondition + 1) {
            for (col in 0 until side - winCondition + 1) {
                val line = (0 until winCondition).map { (row + it) * side + (col + it) }
                lines.add(line)
            }
        }
        
        // Anti-diagonal lines (top-right to bottom-left)
        for (row in 0 until side - winCondition + 1) {
            for (col in winCondition - 1 until side) {
                val line = (0 until winCondition).map { (row + it) * side + (col - it) }
                lines.add(line)
            }
        }
        
        return lines
    }
    
    /**
     * Legacy: pre-generated lines for 3x3 board with win=3 (backward compatibility)
     */
    val ALL: List<List<Int>> = generateWinLines(9, 3)
    
    private fun sqrt(x: Double): Double = kotlin.math.sqrt(x)
}
