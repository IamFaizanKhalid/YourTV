package com.iamfaizankhalid.YourTV

import android.content.Context

/** Options for the "Volume boost" setting. */
object VolumeBoost {
    const val OFF = 0
    const val LOW = 1
    const val MEDIUM = 2
    const val HIGH = 3

    private val OPTIONS = intArrayOf(OFF, LOW, MEDIUM, HIGH)

    fun get(context: Context): Int =
        AppSettings.volumeBoost(context).takeIf { it in OPTIONS } ?: OFF

    fun set(context: Context, value: Int) {
        AppSettings.setVolumeBoost(context, value)
    }

    fun label(context: Context, value: Int): String = when (value) {
        LOW -> context.getString(R.string.volume_boost_low)
        MEDIUM -> context.getString(R.string.volume_boost_medium)
        HIGH -> context.getString(R.string.volume_boost_high)
        else -> context.getString(R.string.volume_boost_off)
    }

    fun next(context: Context, current: Int, delta: Int): Int {
        val index = OPTIONS.indexOf(current).let { if (it < 0) 0 else it }
        return OPTIONS[(index + delta).mod(OPTIONS.size)]
    }

    /** Target gain in millibels (1000 mB = 10 dB). */
    fun gainMb(value: Int): Int = when (value) {
        LOW -> 300
        MEDIUM -> 600
        HIGH -> 1000
        else -> 0
    }
}
