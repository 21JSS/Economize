package com.economize.pos

import android.media.AudioManager
import com.economize.pos.feature.sales.saleToneEnabled
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaleSoundTest {
    @Test fun checkoutToneRespectsSilentVibrateAndZeroVolume() {
        assertFalse(saleToneEnabled(AudioManager.RINGER_MODE_SILENT, 5))
        assertFalse(saleToneEnabled(AudioManager.RINGER_MODE_VIBRATE, 5))
        assertFalse(saleToneEnabled(AudioManager.RINGER_MODE_NORMAL, 0))
        assertTrue(saleToneEnabled(AudioManager.RINGER_MODE_NORMAL, 5))
    }
}
