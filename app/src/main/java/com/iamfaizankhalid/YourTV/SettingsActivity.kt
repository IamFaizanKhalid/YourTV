package com.iamfaizankhalid.YourTV

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.iamfaizankhalid.YourTV.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding.autoStartRow.setOnClickListener { toggleAutoStart() }
        binding.autoStartSwitch.isChecked = AppSettings.isAutoStartEnabled(this)

        binding.bandwidthLimitRow.setOnClickListener { changeBandwidthLimit(1) }
        updateBandwidthLimitLabel()

        binding.forceMaxResolutionRow.setOnClickListener { changeForceMaxResolution(1) }
        updateForceMaxResolutionLabel()

        binding.volumeBoostRow.setOnClickListener { changeVolumeBoost(1) }
        updateVolumeBoostLabel()

        binding.permissionButton.setOnClickListener { openOverlaySettings() }

        binding.autoStartRow.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        binding.autoStartSwitch.isChecked = AppSettings.isAutoStartEnabled(this)
        updateBandwidthLimitLabel()
        updateForceMaxResolutionLabel()
        updateVolumeBoostLabel()
        updatePermissionRow()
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
