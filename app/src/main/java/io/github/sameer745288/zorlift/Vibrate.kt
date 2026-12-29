package io.github.sameer745288.zorlift

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator

/** Milliseconds on and off, in turn. */
internal fun Context.vibrate(vararg pattern: Long) {
    getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, *pattern), -1))
}
