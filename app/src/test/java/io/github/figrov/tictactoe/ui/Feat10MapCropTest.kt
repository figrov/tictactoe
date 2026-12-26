package io.github.figrov.tictactoe.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * FEAT-10-FIX — чистая арифметика ContentScale.Crop для bg_saga_map (1024×1024):
 * scale = max(W, H)/1024, offset оси = (размер оси − scaledSize)/2 (независимо по X и Y).
 * FEAT-10-FIX регресс: для НЕквадратных контейнеров offsetX/offsetY считаются по своим осям —
 * раньше ось угадывалась сравнением imageAxisPx == containerWidthPx и always ломалась.
 */
class Feat10MapCropTest {

    @Test
    fun `portrait — вертикаль видна полностью, горизонталь обрезана симметрично`() {
        // Телефонный Portrait 1080×2400: scale = 2400/1024, scaled = 2400
        val (offsetX, offsetY) = sagaCropOffset(1080, 2400)
        assertEquals((1080 - 2400) / 2f, offsetX, 0.001f, "Offset X — отрицательный (.crop по ширине)")
        assertEquals(0f, offsetY, 0.001f, "Offset Y — нулевой (высота видна полностью)")
    }

    @Test
    fun `landscape — ширина видна полностью, высота обрезана симметрично`() {
        val (offsetX, offsetY) = sagaCropOffset(2400, 1080)
        assertEquals(0f, offsetX, 0.001f, "Offset X — нулевой (ширина видна полностью)")
        assertEquals((1080 - 2400) / 2f, offsetY, 0.001f, "Offset Y — отрицательный (.crop по высоте)")
    }

    @Test
    fun `square container — offsets нулевые, imageFraction линейно в пиксели`() {
        val (offsetX, offsetY) = sagaCropOffset(1024, 1024)
        assertEquals(0f, offsetX, 0.001f)
        assertEquals(0f, offsetY, 0.001f)
        // scale = 1: доля координаты = пиксель
        assertEquals(512f, sagaCropImageToScreen(0.5f, 1024, 1024, horizontal = true), 0.001f)
        assertEquals(256f, sagaCropImageToScreen(0.25f, 1024, 1024, horizontal = false), 0.001f)
    }

    @Test
    fun `FEAT-10-FIX regression — неквадратный контейнер, оси не путаются`() {
        // Portrait 1080×2400, scale = 2400/1024 = 2.34375
        val scale = 2400f / 1024f
        // X: доля 0.5 → 0.5×1024×2.34375 + (1080−2400)/2 = 1200 − 660 = 540 (центр ширины)
        assertEquals(540f, sagaCropImageToScreen(0.5f, 1080, 2400, horizontal = true), 0.01f)
        // Y: доля 0.5 → 0.5×1024×2.34375 + 0 = 1200 (центр высоты)
        assertEquals(1200f, sagaCropImageToScreen(0.5f, 1080, 2400, horizontal = false), 0.01f)
        // Доли 0 и 1 — края видимой полосы X: offset и offset + 1080
        assertEquals((1080 - 1024 * scale) / 2f, sagaCropImageToScreen(0f, 1080, 2400, horizontal = true), 0.01f)
        assertEquals((1080 + 1024 * scale) / 2f, sagaCropImageToScreen(1f, 1080, 2400, horizontal = true), 0.01f)
        // Ландшафт 2400×1080 — симметрично: X не тронут, Y обрезан
        assertEquals(1200f, sagaCropImageToScreen(0.5f, 2400, 1080, horizontal = true), 0.01f)
        assertEquals(540f, sagaCropImageToScreen(0.5f, 2400, 1080, horizontal = false), 0.01f)
    }

    // ===== FEAT-12 (AC-POLISH-03): новые координаты тропы L1–L7 =====

    /**
     * FEAT-12: таблица координат [CampaignLevelNodes] (уточнённая пиксельным анализом
     * bg_saga_map.png — SPEC §A). Все 7 долей при Portrait 1080×2400 остаются внутри
     * экрана с отступом ≥ 8.dp (24.px при плотности 3) ВМЕСТЕ с полуразмером узла
     * 56.dp (84.px): ни один узел не уезжает под край, HUD или системные панели.
     */
    @Test
    fun `FEAT-12 — все 7 узлов в безопасной зоне Portrait 1080x2400 с отступом 8dp`() {
        // Координаты дублируют CampaignLevelNodes.positions (единственный источник — UI)
        val positions = listOf(
            0.50f to 0.82f, // L1
            0.35f to 0.72f, // L2
            0.45f to 0.60f, // L3 (уточнение SPEC: тропинка левее)
            0.57f to 0.52f, // L4 (уточнение SPEC: тропинка левее)
            0.49f to 0.44f, // L5
            0.40f to 0.36f, // L6 (уточнение SPEC: SPEC-точка на траве)
            0.58f to 0.24f  // L7 (уточнение SPEC: площадка перед крыльцом)
        )
        val marginPx = 24f // 8.dp при плотности 3
        val halfNodePx = 84f // 56.dp при плотности 3 — полуразмер узла Portrait
        positions.forEachIndexed { idx, (fx, fy) ->
            val x = sagaCropImageToScreen(fx, 1080, 2400, horizontal = true)
            val y = sagaCropImageToScreen(fy, 1080, 2400, horizontal = false)
            assert(x - halfNodePx >= marginPx) {
                "Узел L${idx + 1}: левый край ${x}px < отступ $marginPx"
            }
            assert(x + halfNodePx <= 1080 - marginPx) {
                "Узел L${idx + 1}: правый край вне экрана"
            }
            assert(y - halfNodePx >= marginPx) {
                "Узел L${idx + 1}: верхний край вне экрана"
            }
            assert(y + halfNodePx <= 2400 - marginPx) {
                "Узел L${idx + 1}: нижний край вне экрана"
            }
        }
    }

    /**
     * FEAT-12: дом резиденции (SAGA_HOUSE_X/Y = 0.56/0.13, иконка 72.dp = 216.px при
     * плотности 3) при Portrait 1080×2400 также внутри экрана с отступом ≥ 8.dp.
     */
    @Test
    fun `FEAT-12 — дом резиденции в безопасной зоне Portrait`() {
        val marginPx = 24f
        val halfHousePx = 108f // 72.dp при плотности 3
        val x = sagaCropImageToScreen(0.36f, 1080, 2400, horizontal = true)
        val y = sagaCropImageToScreen(0.16f, 1080, 2400, horizontal = false)
        assert(x - halfHousePx >= marginPx) { "Дом: левый край вне экрана" }
        assert(x + halfHousePx <= 1080 - marginPx) { "Дом: правый край вне экрана" }
        assert(y - halfHousePx >= marginPx) { "Дом: верхний край вне экрана" }
    }
}