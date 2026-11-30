package com.iamfaizankhalid.YourTV

import android.content.Context

/** "Force max resolution" options, derived from the bandwidth limit. */
object ForceMaxResolution {
    const val DISABLED = 0

    private val HEIGHTS = intArrayOf(2160, 1440, 1080, 720, 480, 360, 240, 144)

    /** Typical bandwidth each height needs, in kbps. */
    private val REQUIRED_KBPS = mapOf(
        2160 to 8_000,
        1440 to 3_500,
        1080 to 1_500,
        720 to 1_000,
        480 to 600,
        360 to 350,
        240 to 200,
        144 to 100
    )

    fun get(context: Context): Int =
        AppSettings.forceMaxResolution(context).takeIf { it in options(context) } ?: DISABLED

    fun set(context: Context, value: Int) {
        AppSettings.setForceMaxResolution(context, value)
    }

    /**
     * The resolution the current bandwidth generally supports, plus two lower
     * options so the user can adjust around it.
     */
    fun options(context: Context): List<Int> {
        val bandwidth = BandwidthLimit.get(context)
        // Without a bandwidth limit there is nothing to fall back from.
        if (bandwidth == BandwidthLimit.NONE) return listOf(DISABLED)

        val workingIndex = HEIGHTS.indexOfFirst {
            (REQUIRED_KBPS[it] ?: 0) <= bandwidth
        }.takeIf { it >= 0 } ?: HEIGHTS.lastIndex

        val from = workingIndex
        val to = minOf(HEIGHTS.size, workingIndex + 3)
        return listOf(DISABLED) + HEIGHTS.slice(from until to)
    }

    fun label(context: Context, value: Int): String =
        if (value == DISABLED) {
            context.getString(R.string.force_max_resolution_disabled)
        } else {
            "${value}p"
        }

    fun next(context: Context, current: Int, delta: Int): Int {
        val values = options(context)
        val index = values.indexOf(current).let { if (it < 0) 0 else it }
        return values[(index + delta).mod(values.size)]
    }

    /** Bandwidth the chosen height should be allowed, in kbps. */
    fun requiredKbps(height: Int): Int = REQUIRED_KBPS[height] ?: 0
}
