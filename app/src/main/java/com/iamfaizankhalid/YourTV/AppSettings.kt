package com.iamfaizankhalid.YourTV

import android.content.Context

/**
 * User preferences for the app. Auto-start is on by default so the TV opens
 * straight into the player when it boots or wakes from sleep.
 */
object AppSettings {
    private const val PREFS = "app_settings"
    private const val KEY_AUTO_START = "auto_start"
    private const val KEY_BANDWIDTH_LIMIT = "bandwidth_limit_kbps"
    private const val KEY_FORCE_MAX_RESOLUTION = "force_max_resolution"
    private const val KEY_VOLUME_BOOST = "volume_boost"
    private const val KEY_AUTO_UPDATE = "auto_update"
    private const val KEY_SKIPPED_UPDATE_VERSION = "skipped_update_version"
    private const val KEY_PENDING_UPDATE_APK = "pending_update_apk"
    private const val KEY_LAST_UPDATE_CHECK = "last_update_check"

    fun isAutoUpdateEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_UPDATE, true)

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_UPDATE, enabled)
            .apply()
    }

    fun skippedUpdateVersion(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SKIPPED_UPDATE_VERSION, "").orEmpty()

    fun setSkippedUpdateVersion(context: Context, version: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SKIPPED_UPDATE_VERSION, version)
            .apply()
    }

    fun lastUpdateCheck(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun setLastUpdateCheck(context: Context, time: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_UPDATE_CHECK, time)
            .apply()
    }

    fun pendingUpdateApk(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_UPDATE_APK, "").orEmpty()

    fun setPendingUpdateApk(context: Context, path: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_UPDATE_APK, path)
            .apply()
    }

    fun volumeBoost(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_VOLUME_BOOST, 0)

    fun setVolumeBoost(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_VOLUME_BOOST, value)
            .apply()
    }

    fun forceMaxResolution(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_FORCE_MAX_RESOLUTION, 0)

    fun setForceMaxResolution(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_FORCE_MAX_RESOLUTION, value)
            .apply()
    }

    /** Bandwidth limit in kbps, 0 for unlimited. */
    fun bandwidthLimitKbps(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_BANDWIDTH_LIMIT, 0)

    fun setBandwidthLimitKbps(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BANDWIDTH_LIMIT, value)
            .apply()
    }

    fun isAutoStartEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_START, true)

    fun setAutoStartEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_START, enabled)
            .apply()
    }
}
