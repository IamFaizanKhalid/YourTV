package com.iamfaizankhalid.YourTV

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Checks the latest GitHub release against the installed app version. */
object UpdateChecker {
    private const val TAG = "YourTVUpdate"
    private const val REPO_URL = "https://github.com/IamFaizanKhalid/YourTV"
    private const val LATEST_RELEASE_URL = "$REPO_URL/releases/latest"

    data class Release(val tag: String, val version: String) {
        val pageUrl: String = "$REPO_URL/releases/tag/$tag"
    }

    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val tagRegex = Regex("""/releases/tag/([^"'?#/]+)""")

    fun currentVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (error: Exception) {
        ""
    }

    fun normalize(version: String): String =
        version.trim().removePrefix("v").removePrefix("V")

    fun isUpdateAvailable(context: Context, latestVersion: String): Boolean {
        val current = normalize(currentVersion(context))
        val latest = normalize(latestVersion)
        return current.isNotEmpty() && latest.isNotEmpty() && current != latest
    }

    suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_URL)
                .header("User-Agent", "YourTV")
                .header("Accept", "text/html")
                .build()
            client.newCall(request).execute().use { response ->
                val location = response.header("Location")
                val tagFromLocation = location?.let { tagRegex.find(it)?.groupValues?.get(1) }
                if (!tagFromLocation.isNullOrEmpty()) {
                    return@withContext release(tagFromLocation)
                }
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    val tagFromBody = tagRegex.find(body)?.groupValues?.get(1)
                    if (!tagFromBody.isNullOrEmpty()) {
                        return@withContext release(tagFromBody)
                    }
                }
            }
            null
        } catch (error: Exception) {
            Log.w(TAG, "Update check failed", error)
            null
        }
    }

    private fun release(tag: String): Release = Release(tag, normalize(tag))

    fun showDialog(activity: AppCompatActivity, release: Release) {
        if (activity.isFinishing || activity.isDestroyed) return
        val current = normalize(currentVersion(activity))
        AlertDialog.Builder(activity)
            .setTitle(R.string.update_available_title)
            .setMessage(
                activity.getString(
                    R.string.update_available_message,
                    release.version,
                    current
                )
            )
            .setPositiveButton(R.string.update_now) { _, _ -> openReleasePage(activity, release) }
            .setNegativeButton(R.string.update_later, null)
            .setNeutralButton(R.string.skip_this_version) { _, _ ->
                AppSettings.setSkippedUpdateVersion(activity, release.version)
            }
            .show()
    }

    private fun openReleasePage(activity: AppCompatActivity, release: Release) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.no_browser_available, Toast.LENGTH_SHORT).show()
        }
    }
}
