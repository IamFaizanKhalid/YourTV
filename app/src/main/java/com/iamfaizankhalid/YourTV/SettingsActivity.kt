package com.iamfaizankhalid.YourTV

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.UnderlineSpan
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.iamfaizankhalid.YourTV.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding
    private var checkingUpdate = false
    private val roleRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        updateLauncherRow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        UpdateChecker.cleanupInstalled(this)

        binding.autoStartRow.setOnClickListener { toggleAutoStart() }
        binding.autoStartSwitch.isChecked = AppSettings.isAutoStartEnabled(this)

        binding.autoUpdateToggle.setOnClickListener { toggleAutoUpdate() }
        binding.autoUpdateSwitch.isChecked = AppSettings.isAutoUpdateEnabled(this)

        binding.checkUpdateButton.setOnClickListener { checkForUpdate() }

        binding.bandwidthLimitRow.setOnClickListener { changeBandwidthLimit(1) }
        updateBandwidthLimitLabel()

        binding.forceMaxResolutionRow.setOnClickListener { changeForceMaxResolution(1) }
        updateForceMaxResolutionLabel()

        binding.volumeBoostRow.setOnClickListener { changeVolumeBoost(1) }
        updateVolumeBoostLabel()

        binding.permissionButton.setOnClickListener { openOverlaySettings() }
        binding.launcherButton.setOnClickListener { requestDefaultLauncher() }
        updateLauncherRow()
        setupAboutSection()

        binding.autoStartRow.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        UpdateChecker.installPendingIfReady(this)
        binding.autoStartSwitch.isChecked = AppSettings.isAutoStartEnabled(this)
        binding.autoUpdateSwitch.isChecked = AppSettings.isAutoUpdateEnabled(this)
        updateBandwidthLimitLabel()
        updateForceMaxResolutionLabel()
        updateVolumeBoostLabel()
        updatePermissionRow()
        updateLauncherRow()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)

        if (hasFocus) {
            WindowInsetsControllerCompat(window, window.decorView)
                .hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_BACK -> {
                    finish()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    when (currentFocus) {
                        binding.bandwidthLimitRow -> {
                            changeBandwidthLimit(-1)
                            return true
                        }
                        binding.forceMaxResolutionRow -> {
                            changeForceMaxResolution(-1)
                            return true
                        }
                        binding.volumeBoostRow -> {
                            changeVolumeBoost(-1)
                            return true
                        }
                    }
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    when (currentFocus) {
                        binding.bandwidthLimitRow -> {
                            changeBandwidthLimit(1)
                            return true
                        }
                        binding.forceMaxResolutionRow -> {
                            changeForceMaxResolution(1)
                            return true
                        }
                        binding.volumeBoostRow -> {
                            changeVolumeBoost(1)
                            return true
                        }
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun changeBandwidthLimit(delta: Int) {
        val next = BandwidthLimit.next(this, BandwidthLimit.get(this), delta)
        BandwidthLimit.set(this, next)
        updateBandwidthLimitLabel()
        // Changing the bandwidth resets the forced resolution.
        ForceMaxResolution.set(this, ForceMaxResolution.DISABLED)
        updateForceMaxResolutionLabel()
    }

    private fun changeForceMaxResolution(delta: Int) {
        if (BandwidthLimit.get(this) == BandwidthLimit.NONE) return
        val next = ForceMaxResolution.next(this, ForceMaxResolution.get(this), delta)
        ForceMaxResolution.set(this, next)
        updateForceMaxResolutionLabel()
    }

    private fun updateForceMaxResolutionLabel() {
        binding.forceMaxResolutionValue.text =
            ForceMaxResolution.label(this, ForceMaxResolution.get(this))
        val enabled = BandwidthLimit.get(this) != BandwidthLimit.NONE
        binding.forceMaxResolutionRow.alpha = if (enabled) 1f else 0.5f
        binding.forceMaxResolutionRow.isClickable = enabled
    }

    private fun changeVolumeBoost(delta: Int) {
        val next = VolumeBoost.next(this, VolumeBoost.get(this), delta)
        VolumeBoost.set(this, next)
        updateVolumeBoostLabel()
    }

    private fun updateVolumeBoostLabel() {
        binding.volumeBoostValue.text =
            VolumeBoost.label(this, VolumeBoost.get(this))
    }

    private fun updateBandwidthLimitLabel() {
        binding.bandwidthLimitValue.text =
            BandwidthLimit.label(this, BandwidthLimit.get(this))
    }

    private fun setupAboutSection() {
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        } catch (error: Exception) {
            ""
        }
        binding.appVersion.text = getString(R.string.version_format, versionName)

        val name = getString(R.string.developer_name)
        val credit = getString(R.string.made_with_love, name)
        val spannable = SpannableString(credit)
        val start = credit.indexOf(name)
        if (start >= 0) {
            val end = start + name.length
            spannable.setSpan(
                ForegroundColorSpan(ContextCompat.getColor(this, R.color.accent)),
                start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            spannable.setSpan(
                UnderlineSpan(),
                start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        binding.madeBy.text = spannable
        binding.madeBy.setOnClickListener { openDeveloperProfile() }
    }

    private fun openDeveloperProfile() {
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/IamFaizanKhalid")
                )
            )
        } catch (_: ActivityNotFoundException) {
        }
    }

    private fun toggleAutoUpdate() {
        val enabled = !AppSettings.isAutoUpdateEnabled(this)
        AppSettings.setAutoUpdateEnabled(this, enabled)
        binding.autoUpdateSwitch.isChecked = enabled
    }

    private fun checkForUpdate() {
        if (checkingUpdate) return
        checkingUpdate = true
        Toast.makeText(this, R.string.checking_for_update, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val release = UpdateChecker.latestRelease()
            checkingUpdate = false
            if (release == null) {
                Toast.makeText(this@SettingsActivity, R.string.update_check_failed, Toast.LENGTH_SHORT).show()
            } else if (release.apkUrl == null) {
                Toast.makeText(this@SettingsActivity, R.string.update_no_apk, Toast.LENGTH_SHORT).show()
            } else {
                AppSettings.setLastUpdateCheck(this@SettingsActivity, System.currentTimeMillis())
                if (UpdateChecker.isUpdateAvailable(this@SettingsActivity, release.version)) {
                    UpdateChecker.showDialog(this@SettingsActivity, release)
                } else {
                    UpdateChecker.cleanupDownloads(this@SettingsActivity, null)
                    Toast.makeText(this@SettingsActivity, R.string.update_up_to_date, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun toggleAutoStart() {
        val enabled = !AppSettings.isAutoStartEnabled(this)
        AppSettings.setAutoStartEnabled(this, enabled)
        binding.autoStartSwitch.isChecked = enabled

        updatePermissionRow()
    }

    private fun updatePermissionRow() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            binding.permissionRow.visibility = View.GONE
            return
        }

        binding.permissionRow.visibility = View.VISIBLE
        val allowed = Settings.canDrawOverlays(this)
        binding.permissionStatus.text = getString(
            if (allowed) R.string.auto_start_permission_allowed
            else R.string.auto_start_permission_missing
        )
        binding.permissionButton.visibility = if (allowed) View.GONE else View.VISIBLE
    }

    private fun updateLauncherRow() {
        val isDefault = isDefaultLauncher()
        binding.launcherStatus.text = getString(
            if (isDefault) R.string.default_launcher_yes else R.string.default_launcher_no
        )
        binding.launcherButton.visibility = if (isDefault) View.GONE else View.VISIBLE
    }

    private fun isDefaultLauncher(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        val resolved = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == packageName
    }

    private fun requestDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (!roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                    try {
                        roleRequestLauncher.launch(
                            roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
                        )
                    } catch (_: Exception) {
                        openHomeSettings()
                    }
                }
                return
            }
        }
        openHomeSettings()
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    private fun openOverlaySettings() {
        val overlayIntent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )

        try {
            startActivity(overlayIntent)
        } catch (error: Exception) {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }
}
