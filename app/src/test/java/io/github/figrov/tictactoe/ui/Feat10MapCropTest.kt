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
}