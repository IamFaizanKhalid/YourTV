package com.iamfaizankhalid.YourTV

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** Checks the latest GitHub release and installs its APK when available. */
object UpdateChecker {
    private const val TAG = "YourTVUpdate"
    private const val REPO_URL = "https://github.com/IamFaizanKhalid/YourTV"
    private const val LATEST_RELEASE_URL = "$REPO_URL/releases/latest"
    const val AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    data class Release(
        val tag: String,
        val version: String,
        val apkUrl: String? = null
    ) {
        val pageUrl: String = "$REPO_URL/releases/tag/$tag"
    }

    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val htmlClient = OkHttpClient.Builder()
        .followRedirects(true)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val tagRegex = Regex("""/releases/tag/([^"'?#/]+)""")
    private val apkHrefRegex = Regex("""href="([^"]+/(app-release\.apk|app-debug\.apk))"""")

    @Volatile
    private var downloading = false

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
        if (current.isEmpty() || latest.isEmpty()) return false
        return compareVersions(latest, current) > 0
    }

    private fun compareVersions(left: String, right: String): Int {
        val leftParts = left.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val rightParts = right.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val size = maxOf(leftParts.size, rightParts.size)
        for (index in 0 until size) {
            val leftValue = leftParts.getOrElse(index) { 0 }
            val rightValue = rightParts.getOrElse(index) { 0 }
            if (leftValue != rightValue) return leftValue.compareTo(rightValue)
        }
        return 0
    }

    suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
        try {
            val tag = fetchLatestTag() ?: return@withContext null
            Release(tag, normalize(tag), fetchApkUrl(tag))
        } catch (error: Exception) {
            Log.w(TAG, "Update check failed", error)
            null
        }
    }

    private fun fetchLatestTag(): String? {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("User-Agent", "YourTV")
            .header("Accept", "text/html")
            .build()
        client.newCall(request).execute().use { response ->
            val location = response.header("Location")
            location?.let { tagRegex.find(it)?.groupValues?.get(1) }?.let {
                if (it.isNotEmpty()) return it
            }
            if (response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                tagRegex.find(body)?.groupValues?.get(1)?.let {
                    if (it.isNotEmpty()) return it
                }
            }
        }
        return null
    }

    private fun fetchApkUrl(tag: String): String? {
        try {
            val assetsRequest = Request.Builder()
                .url("$REPO_URL/releases/expanded_assets/$tag")
                .header("User-Agent", "YourTV")
                .header("Accept", "text/html")
                .build()
            htmlClient.newCall(assetsRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val html = response.body?.string().orEmpty()
                    val hrefs = apkHrefRegex.findAll(html).map { it.groupValues[1] }.toList()
                    val preferred = hrefs.firstOrNull { it.endsWith("/app-release.apk") }
                        ?: hrefs.firstOrNull { it.endsWith("/app-debug.apk") }
                    if (!preferred.isNullOrEmpty()) {
                        return if (preferred.startsWith("http")) preferred
                        else "https://github.com$preferred"
                    }
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Couldn't read release assets", error)
        }

        // Fallback to the conventional asset URLs if the assets page changes.
        val candidates = listOf(
            "$REPO_URL/releases/download/$tag/app-release.apk",
            "$REPO_URL/releases/download/$tag/app-debug.apk"
        )
        for (url in candidates) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .head()
                    .header("User-Agent", "YourTV")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.code in 200..399) return url
                }
            } catch (error: Exception) {
                Log.w(TAG, "Couldn't probe $url", error)
            }
        }
        return null
    }

    private fun updatesDir(context: Context): File = File(context.filesDir, "updates")

    fun downloadedApk(context: Context, version: String): File? {
        val file = File(updatesDir(context), "YourTV-${normalize(version)}.apk")
        return file.takeIf { it.isFile && it.length() > 0 }
    }

    /** Keeps only the downloaded APK for [keepVersion], or deletes all when null. */
    fun cleanupDownloads(context: Context, keepVersion: String?) {
        val keepName = keepVersion?.let { "YourTV-${normalize(it)}.apk" }
        updatesDir(context).listFiles()?.forEach { file ->
            if (file.name != keepName) file.delete()
        }
        File(context.cacheDir, "updates").listFiles()?.forEach { file ->
            file.delete()
        }
    }

    /** Removes the downloaded APK once that version is installed. */
    fun cleanupInstalled(context: Context) {
        val current = normalize(currentVersion(context))
        if (current.isEmpty()) return
        val name = "YourTV-$current.apk"
        updatesDir(context).listFiles()?.forEach { file ->
            if (file.name == name) file.delete()
        }
        File(context.cacheDir, "updates").listFiles()?.forEach { file ->
            if (file.name == name) file.delete()
        }
    }

    /** Downloads silently, reusing an existing APK for the same version. */
    suspend fun ensureDownloaded(context: Context, release: Release): File? {
        downloadedApk(context, release.version)?.let { return it }
        if (downloading) return null
        downloading = true
        return try {
            downloadToFile(context.applicationContext, release) {}
        } finally {
            downloading = false
        }
    }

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
            .setPositiveButton(R.string.update_now) { _, _ ->
                val downloaded = downloadedApk(activity, release.version)
                if (downloaded != null) {
                    installOrRequestPermission(activity, downloaded)
                } else {
                    startUpdate(activity, release)
                }
            }
            .setNegativeButton(R.string.update_later, null)
            .setNeutralButton(R.string.skip_this_version) { _, _ ->
                AppSettings.setSkippedUpdateVersion(activity, release.version)
                cleanupDownloads(activity, null)
            }
            .show()
    }

    private fun startUpdate(activity: AppCompatActivity, release: Release) {
        val apkUrl = release.apkUrl
        if (apkUrl == null) {
            openReleasePage(activity, release)
            return
        }
        downloadedApk(activity, release.version)?.let { file ->
            installOrRequestPermission(activity, file)
            return
        }
        if (downloading) {
            Toast.makeText(activity, R.string.update_download_in_progress, Toast.LENGTH_SHORT).show()
            return
        }
        downloading = true
        cleanupDownloads(activity, release.version)

        val content = LayoutInflater.from(activity).inflate(R.layout.dialog_update_progress, null)
        val progressText = content.findViewById<TextView>(R.id.updateProgressText)
        val progressBar = content.findViewById<ProgressBar>(R.id.updateProgressBar)
        progressText.text = activity.getString(R.string.update_downloading_message, release.version, 0)
        val progressDialog = AlertDialog.Builder(activity)
            .setTitle(R.string.update_downloading_title)
            .setView(content)
            .setCancelable(false)
            .create()
        progressDialog.show()

        activity.lifecycleScope.launch {
            try {
                val file = downloadToFile(activity.applicationContext, release) { percent ->
                    progressBar.progress = percent
                    progressText.text =
                        activity.getString(R.string.update_downloading_message, release.version, percent)
                }
                if (file == null) {
                    Toast.makeText(activity, R.string.update_download_failed, Toast.LENGTH_LONG).show()
                } else {
                    progressDialog.dismiss()
                    installOrRequestPermission(activity, file)
                }
            } finally {
                downloading = false
                if (progressDialog.isShowing) progressDialog.dismiss()
            }
        }
    }

    private suspend fun downloadToFile(
        context: Context,
        release: Release,
        onProgress: (Int) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val url = release.apkUrl ?: return@withContext null
        val dir = updatesDir(context).apply { mkdirs() }
        val target = File(dir, "YourTV-${release.version}.apk")
        val part = File(dir, "${target.name}.part")
        try {
            if (target.exists()) target.delete()
            if (part.exists()) part.delete()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "YourTV")
                .build()
            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val total = body.contentLength()
                var downloaded = 0L
                var lastPercent = -1
                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (!isActive) return@withContext null
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            downloaded += count
                            if (total > 0) {
                                val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    withContext(Dispatchers.Main) { onProgress(percent) }
                                }
                            }
                        }
                    }
                }
            }
            if (!part.renameTo(target)) return@withContext null
            withContext(Dispatchers.Main) { onProgress(100) }
            return@withContext target
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Update download failed", error)
            null
        } finally {
            part.delete()
        }
    }

    private fun installOrRequestPermission(context: Context, file: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            AppSettings.setPendingUpdateApk(context, file.absolutePath)
            Toast.makeText(context, R.string.update_allow_install_prompt, Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
            } catch (error: Exception) {
                Log.w(TAG, "Couldn't open install permission settings", error)
                try {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {
                    Toast.makeText(context, R.string.update_install_failed, Toast.LENGTH_LONG).show()
                }
            }
            return
        }
        launchInstaller(context, file)
    }

    /** Completes an update once the user returns from granting install permission. */
    fun installPendingIfReady(activity: AppCompatActivity) {
        val path = AppSettings.pendingUpdateApk(activity)
        if (path.isEmpty()) return
        AppSettings.setPendingUpdateApk(activity, "")
        val file = File(path)
        if (!file.exists()) return
        if (!activity.packageManager.canRequestPackageInstalls()) return
        launchInstaller(activity, file)
    }

    private fun launchInstaller(context: Context, file: File) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri("apk", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (error: Exception) {
            Log.w(TAG, "Failed to launch package installer", error)
            Toast.makeText(context, R.string.update_install_failed, Toast.LENGTH_LONG).show()
        }
    }

    private fun openReleasePage(activity: AppCompatActivity, release: Release) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.no_browser_available, Toast.LENGTH_SHORT).show()
        }
    }
}
