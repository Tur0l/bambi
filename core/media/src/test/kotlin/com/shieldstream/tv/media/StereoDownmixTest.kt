package com.shieldstream.tv.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Fork táctil: en el móvil la salida lleva el realce de voces de upstream Y la mezcla a estéreo, en ese orden. Al traer
 * la 1.0.9 la fusión dejó dos setAudioProcessors seguidos (gana el último) y el realce no hacía nada.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StereoDownmixTest {

    private val surround = AudioProcessor.AudioFormat(48_000, 6, C.ENCODING_PCM_16BIT)

    /** Pasa un bloque de 5.1 por la cadena y devuelve el primer fotograma que sale. */
    private fun run(processors: Array<AudioProcessor>, frame: ShortArray): ShortArray {
        var format = surround
        var buffer = ByteBuffer.allocateDirect(frame.size * 2 * FRAMES).order(ByteOrder.nativeOrder())
        repeat(FRAMES) { frame.forEach(buffer::putShort) }
        buffer.flip()
        for (p in processors) {
            val out = p.configure(format)
            p.flush()
            if (!p.isActive) continue
            format = out
            p.queueInput(buffer)
            buffer = p.output
        }
        return ShortArray(format.channelCount) { buffer.order(ByteOrder.nativeOrder()).short }
    }

    private fun phone(gain: Float) = StereoDownmix.chain(television = false, VoiceBoostAudioProcessor(gain))

    // FL FR FC LFE BL BR
    private val dialogue = shortArrayOf(0, 0, 4_000, 0, 0, 0)
    private val music = shortArrayOf(4_000, 4_000, 0, 0, 0, 0)

    @Test
    fun `en el movil los dialogos del canal central salen por los dos lados`() {
        val out = run(phone(gain = 1f), dialogue)
        assertEquals(2, out.size)
        assertTrue("izquierda ${out[0]}", out[0] > 1_000)
        assertEquals(out[0], out[1])
    }

    @Test
    fun `el realce de voces se nota tambien despues de mezclar a estereo`() {
        assertTrue(run(phone(2.4f), dialogue)[0] > 2 * run(phone(1f), dialogue)[0])
        assertTrue(run(phone(2.4f), music)[0] < run(phone(1f), music)[0])
    }

    @Test
    fun `en la tele el multicanal sale como entra`() {
        val tv = StereoDownmix.chain(television = true, VoiceBoostAudioProcessor(1f))
        assertEquals(1, tv.size)
        assertTrue(dialogue.contentEquals(run(tv, dialogue)))
    }

    private companion object {
        const val FRAMES = 64
    }
}
