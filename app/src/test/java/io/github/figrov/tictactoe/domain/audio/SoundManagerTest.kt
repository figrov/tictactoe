package io.github.figrov.tictactoe.domain.audio

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Test

/**
 * FEAT-09 (SPEC §7.1): SoundManager — контракт «без падений» вне Android.
 * В unit/Paparazzi-тестах плеер НЕ подставляется (null) или гасит всё runCatching:
 * ни одно событие не должно ронять игру.
 */
class SoundManagerTest {

    private val allEvents = SoundEvent.entries.toList()

    @Test
    fun `no-op плеер — все события безопасны (unit и Paparazzi)`() {
        val manager = SoundManager(player = null)
        assertDoesNotThrow {
            allEvents.forEach { manager.play(it) }
        }
    }

    @Test
    fun `выключенный звук — плеер не вызывается ни разу`() {
        val fake = RecordingSoundPlayer()
        val manager = SoundManager(player = fake, enabledProvider = { false })
        allEvents.forEach { manager.play(it) }
        assertEquals(0, fake.played.size, "Звук выключен — событий нет")
    }

    @Test
    fun `включённый звук — каждое событие уходит плееру один в один`() {
        val fake = RecordingSoundPlayer()
        val manager = SoundManager(player = fake, enabledProvider = { true })
        allEvents.forEach { manager.play(it) }
        assertEquals(allEvents, fake.played)
    }

    @Test
    fun `падающий плеер не пробрасывает исключение в игру`() {
        val crashing = object : SoundPlayer {
            override fun play(event: SoundEvent) {
                throw IllegalStateException("AudioTrack недоступен")
            }
        }
        val manager = SoundManager(player = crashing, enabledProvider = { true })
        assertDoesNotThrow {
            allEvents.forEach { manager.play(it) }
        }
    }

    @Test
    fun `падающий enabledProvider не роняет игру (звук по умолчанию выключен)`() {
        val fake = RecordingSoundPlayer()
        val manager = SoundManager(player = fake, enabledProvider = { throw SecurityException("нет доступа") })
        assertDoesNotThrow {
            allEvents.forEach { manager.play(it) }
        }
        assertEquals(0, fake.played.size, "При недоступном провайдере звук молчит")
    }

    @Test
    fun `состояние тумблера читается динамически`() {
        val fake = RecordingSoundPlayer()
        var enabled = true
        val manager = SoundManager(player = fake, enabledProvider = { enabled })
        manager.play(SoundEvent.CLICK_X)
        enabled = false
        manager.play(SoundEvent.CLICK_O)
        assertEquals(listOf(SoundEvent.CLICK_X), fake.played, "Тумблер переключается на лету")
    }

    private class RecordingSoundPlayer : SoundPlayer {
        val played = mutableListOf<SoundEvent>()
        override fun play(event: SoundEvent) {
            played += event
        }
    }
}