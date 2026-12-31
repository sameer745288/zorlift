package io.github.sameer745288.zorlift

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator

/** Milliseconds on and off, in turn. */
internal fun Context.vibrate(vararg pattern: Long) {
    getSystemService(Vibrator::class.java)?.vibrate(effect(pattern))
}

/** Also while the phone is locked. Android ignores other vibrations of an app that is not on the screen. */
internal fun Context.vibrateForAlarm(vararg pattern: Long) {
    val vibrator = getSystemService(Vibrator::class.java) ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrator.vibrate(effect(pattern), VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
    } else {
        val alarm = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        @Suppress("DEPRECATION")
        vibrator.vibrate(effect(pattern), alarm)
    }
}

private fun effect(pattern: LongArray) = VibrationEffect.createWaveform(longArrayOf(0, *pattern), -1)
