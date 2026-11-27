package com.economize.pos.feature.sales

import android.content.Context
import android.media.AudioManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.economize.pos.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.withContext

internal fun saleToneEnabled(ringerMode: Int, notificationVolume: Int): Boolean =
    ringerMode == AudioManager.RINGER_MODE_NORMAL && notificationVolume > 0

internal suspend fun playSaleTone(context: Context) {
    withContext(Dispatchers.IO) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return@withContext
        val stream = AudioManager.STREAM_NOTIFICATION
        var player: MediaPlayer? = null
        try {
            if (saleToneEnabled(audio.ringerMode, audio.getStreamVolume(stream))) {
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val chime = MediaPlayer.create(context, R.raw.checkout_chime, attributes, 0)
                    ?: return@withContext
                player = chime
                withTimeoutOrNull(2000) {
                    suspendCancellableCoroutine<Unit> { completion ->
                        chime.setOnCompletionListener { if (completion.isActive) completion.resume(Unit) }
                        chime.setOnErrorListener { _, _, _ ->
                            if (completion.isActive) completion.resume(Unit)
                            true
                        }
                        chime.start()
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            // Audio is optional. The sale has already committed and still receives visual feedback.
        } finally {
            player?.release()
        }
    }
}
