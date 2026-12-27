package com.yiqiu.shirohaquiz.state

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal const val DEFAULT_NEXT_DELAY_MS = 320

internal fun Context.practiceFeedbackPrefs() =
    getSharedPreferences("practice_feedback", Context.MODE_PRIVATE)

internal fun Context.autoNextDelayMs() =
    practiceFeedbackPrefs().getInt("delayMs", DEFAULT_NEXT_DELAY_MS).coerceIn(0, 10_000)

internal fun parseDelayMs(input: String): Int? {
    val seconds = input.trim().replace(',', '.')
    if (!Regex("""[0-9]{1,2}(\.[0-9]{1,2})?""").matches(seconds)) return null
    return seconds.toBigDecimal().movePointRight(3).toInt().takeIf { it in 0..10_000 }
}

internal data class PracticeFeedback(
    val sound: Boolean = false,
    val vibrate: Boolean = false,
    val volume: Int = 40,
    val crisp: Boolean = false,
    val strength: Int = 0
) {
    fun save(context: Context) {
        context.practiceFeedbackPrefs().edit()
            .putBoolean("sound", sound).putBoolean("vibrate", vibrate)
            .putInt("volume", volume).putBoolean("crisp", crisp)
            .putInt("strength", strength).apply()
    }

    companion object {
        fun load(context: Context) = with(context.practiceFeedbackPrefs()) {
            PracticeFeedback(
                sound = getBoolean("sound", false),
                vibrate = getBoolean("vibrate", false) && context.answerVibrator()?.hasVibrator() == true,
                volume = getInt("volume", 40).coerceIn(1, 100),
                crisp = getBoolean("crisp", false),
                strength = getInt("strength", 0).coerceIn(0, 2)
            )
        }
    }
}

@Suppress("DEPRECATION")
internal fun Context.answerVibrator(): Vibrator? = getSystemService(Vibrator::class.java)

internal suspend fun PracticeFeedback.play(context: Context, correct: Boolean) {
    if (!sound && !vibrate) return
    val ringer = context.getSystemService(AudioManager::class.java)?.ringerMode ?: return
    if (ringer == AudioManager.RINGER_MODE_SILENT) return
    if (vibrate && Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0) {
        context.answerVibrator()?.let { device ->
            val amplitude = if (device.hasAmplitudeControl()) intArrayOf(60, 130, 220)[strength]
                else VibrationEffect.DEFAULT_AMPLITUDE
            val duration = 18L + 12L * strength
            device.vibrate(if (correct) VibrationEffect.createOneShot(duration, amplitude)
                else VibrationEffect.createWaveform(longArrayOf(0, duration, 55, duration),
                    intArrayOf(0, amplitude, 0, amplitude), -1))
        }
    }
    if (!sound || ringer != AudioManager.RINGER_MODE_NORMAL) return
    // Built-in UI tones. Allocate and always release off the rendering thread.
    withContext(Dispatchers.IO) {
        val generator = try {
            ToneGenerator(AudioManager.STREAM_MUSIC, volume)
        } catch (error: RuntimeException) {
            Log.w("PracticeFeedback", "Device cannot open a tone generator", error)
            return@withContext
        }
        try {
            val tone = when {
                crisp && correct -> ToneGenerator.TONE_PROP_ACK
                crisp -> ToneGenerator.TONE_PROP_NACK
                correct -> ToneGenerator.TONE_PROP_BEEP
                else -> ToneGenerator.TONE_PROP_BEEP2
            }
            if (generator.startTone(tone, 200)) delay(230)
        } finally {
            generator.release()
        }
    }
}
