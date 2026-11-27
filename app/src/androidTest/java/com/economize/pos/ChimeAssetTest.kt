package com.economize.pos

import android.content.Context
import android.media.MediaPlayer
import androidx.test.core.app.ApplicationProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

class ChimeAssetTest {
    @Test fun packagedChimeHasLowPeakNoBassAndPlaysToCompletion() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val bytes = context.resources.openRawResource(R.raw.checkout_chime).use { it.readBytes() }
        val pcm = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val rate = pcm.getInt(24)
        val count = pcm.getInt(40) / 2
        val samples = DoubleArray(count) { pcm.getShort(44 + it * 2).toDouble() / 32768 }
        assertEquals(120, count * 1000 / rate)
        assertTrue(samples.maxOf { abs(it) } in 0.03..0.04)
        fun energy(bin: Int): Double {
            var real = 0.0
            var imaginary = 0.0
            samples.forEachIndexed { i, sample ->
                val angle = 2 * PI * bin * i / count
                real += sample * cos(angle)
                imaginary += sample * sin(angle)
            }
            return real * real + imaginary * imaginary
        }
        val bass = (0..(250 * count / rate)).sumOf(::energy)
        assertTrue(bass < energy(1200 * count / rate) * 0.000001)
        val player = requireNotNull(MediaPlayer.create(context, R.raw.checkout_chime))
        try {
            val finished = CountDownLatch(1)
            player.setOnCompletionListener { finished.countDown() }
            player.setVolume(0f, 0f)
            player.start()
            assertTrue(finished.await(5, TimeUnit.SECONDS))
        } finally {
            player.release()
        }
    }
}
