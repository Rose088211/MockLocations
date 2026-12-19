package com.mockloc.ui.settings

import android.os.Bundle
import android.widget.SeekBar
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.mockloc.R
import com.mockloc.databinding.ActivitySettingsBinding
import com.mockloc.ui.update.UpdateDialogFragment
import com.mockloc.util.LocaleHelper
import com.mockloc.util.UIFeedbackHelper
import com.mockloc.util.UpdateChecker
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel
import timber.log.Timber

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private val viewModel: SettingsViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupMovementSettings()
        setupLocationSettings()
        setupOtherSettings()
        setupResetButton()
        loadSettings()
        SettingsThemeHelper.updateViewBackgrounds(this, binding, resources.configuration)
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupMovementSettings() {
        binding.seekbarWalkingSpeed.setOnSeekBarChangeListener(
            createSpeedSeekListener(3) { viewModel.saveWalkSpeed(it) }
        )
        binding.seekbarRunningSpeed.setOnSeekBarChangeListener(
            createSpeedSeekListener(5) { viewModel.saveRunSpeed(it) }
        )
        binding.seekbarCyclingSpeed.setOnSeekBarChangeListener(
            createSpeedSeekListener(10) { viewModel.saveBikeSpeed(it) }
        )
    }

    private fun createSpeedSeekListener(
        offset: Int,
        onSave: (Int) -> Unit
    ) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            val speed = progress + offset
            val textView = seekBar?.let { findSpeedLabelForSeekBar(it) }
            textView?.text = getString(R.string.settings_speed_summary, speed)
        }

        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {
            val speed = (seekBar?.progress ?: 0) + offset
            onSave(speed)
        }
    }

    private fun findSpeedLabelForSeekBar(seekBar: SeekBar): android.widget.TextView? {
        return when (seekBar) {
            binding.seekbarWalkingSpeed -> binding.textWalkingSpeed
            binding.seekbarRunningSpeed -> binding.textRunningSpeed
            binding.seekbarCyclingSpeed -> binding.textCyclingSpeed
            else -> null
        }
    }

    private fun setupLocationSettings() {
        binding.itemAltitude.setOnClickListener { showAltitudeDialog() }
        binding.itemLocationUpdateInterval.setOnClickListener { showLocationUpdateIntervalDialog() }
        binding.switchRandomOffset.setOnCheckedChangeListener { _, isChecked ->
            viewModel.saveRandomOffset(isChecked)
        }
        binding.itemJoystickType.setOnClickListener { showJoystickTypeDialog() }
        binding.switchJoystickHaptic.setOnCheckedChangeListener { _, isChecked ->
            viewModel.saveJoystickHaptic(isChecked)
        }
    }

    private fun setupOtherSettings() {
        binding.itemLanguage.setOnClickListener { showLanguageDialog() }
        binding.switchAutoStart.setOnCheckedChangeListener { _, isChecked ->
            viewModel.saveAutoStart(isChecked)
        }
        binding.itemHistoryExpiry.setOnClickListener { showHistoryExpiryDialog() }
        binding.switchLog.setOnCheckedChangeListener { _, isChecked ->
            viewModel.saveLogging(isChecked)
        }
        binding.itemAbout.setOnClickListener { showAboutDialog() }
    }

    private fun showLanguageDialog() {
        val tags = arrayOf(
            LocaleHelper.TAG_SYSTEM,
            LocaleHelper.TAG_CHINESE,
            LocaleHelper.TAG_ENGLISH
        )
        val labels = arrayOf(
            getString(R.string.settings_language_system),
            getString(R.string.settings_language_chinese),
            getString(R.string.settings_language_english)
        )
        val currentIndex = tags.indexOf(LocaleHelper.currentLanguageTag()).takeIf { it >= 0 } ?: 0

        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle(R.string.settings_language)
            .setSingleChoiceItems(labels, currentIndex) { dialog, which ->
                dialog.dismiss()
                if (which != currentIndex) {
                    LocaleHelper.applyLanguage(tags[which])
                }
            }
            .show()
    }

    private fun showAltitudeDialog() {
        val currentAltitude = viewModel.getAltitude()
        val input = android.widget.EditText(this).apply {
            setText(currentAltitude.toString())
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle(R.string.settings_altitude_dialog_title)
            .setMessage(R.string.settings_altitude_dialog_message)
            .setView(input)
            .setPositiveButton(R.string.action_ok) { _, _ ->
                val altitude = input.text.toString().toFloatOrNull() ?: 0f
                viewModel.saveAltitude(altitude)
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showLocationUpdateIntervalDialog() {
        val options = arrayOf(
            getString(R.string.interval_turbo),
            getString(R.string.interval_fast),
            getString(R.string.interval_standard),
            getString(R.string.interval_power_saving)
        )
        val intervals = longArrayOf(50L, 100L, 200L, 500L)
        val currentIndex = viewModel.findIntervalIndex(viewModel.getLocationUpdateInterval())

        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle(R.string.settings_interval_title)
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                viewModel.saveLocationUpdateInterval(intervals[which])
                binding.textLocationUpdateInterval.text = options[which]
                dialog.dismiss()
            }
            .show()
    }

    private fun showJoystickTypeDialog() {
        val types = arrayOf(
            getString(R.string.joystick_mode_joystick),
            getString(R.string.joystick_mode_button)
        )
        val currentType = viewModel.getJoystickType()

        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle(R.string.settings_joystick_type_title)
            .setSingleChoiceItems(types, currentType) { dialog, which ->
                viewModel.saveJoystickType(which)
                binding.textJoystickType.text = types[which]
                dialog.dismiss()
            }
            .show()
    }

    private fun showHistoryExpiryDialog() {
        val options = arrayOf(
            getString(R.string.history_expiry_option_7),
            getString(R.string.history_expiry_option_14),
            getString(R.string.history_expiry_option_30),
            getString(R.string.history_expiry_option_forever)
        )
        val expiryDays = intArrayOf(7, 14, 30, -1)
        val currentIndex = viewModel.findHistoryExpiryIndex(viewModel.getHistoryExpiry())

        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle(R.string.settings_history_expiry_title)
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                viewModel.saveHistoryExpiry(expiryDays[which])
                binding.textHistoryExpiry.text = options[which]
                dialog.dismiss()
            }
            .show()
    }

    private fun showAboutDialog() {
        val updateChecker = UpdateChecker(this)
        val (versionCode, versionName) = updateChecker.getCurrentVersionInfo()

        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle(R.string.settings_about_title)
            .setMessage(
                getString(R.string.about_message) + "\n\n" +
                    getString(R.string.settings_current_version, versionName, versionCode)
            )
            .setPositiveButton(R.string.action_ok, null)
            .setNeutralButton(R.string.settings_check_update) { _, _ -> checkForUpdate() }
            .show()
    }

    private fun checkForUpdate() {
        val updateChecker = UpdateChecker(this)
        lifecycleScope.launch {
            val loadingDialog = createLoadingDialog()
            loadingDialog.show()
            updateChecker.checkForUpdate(forceCheck = true)
                .onSuccess { updateInfo ->
                    loadingDialog.dismiss()
                    if (updateInfo != null) {
                        UpdateDialogFragment.newInstance(updateInfo)
                            .show(supportFragmentManager, "update_dialog")
                    } else {
                        UIFeedbackHelper.showToast(this@SettingsActivity, getString(R.string.toast_already_latest_version))
                    }
                }
                .onFailure { error ->
                    loadingDialog.dismiss()
                    UIFeedbackHelper.showToast(
                        this@SettingsActivity,
                        getString(R.string.toast_check_update_failed, error.message ?: "")
                    )
                    Timber.e(error, "Update check failed")
                }
        }
    }

    private fun createLoadingDialog(): AlertDialog {
        return AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setView(
                android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    setPadding(48, 48, 48, 48)
                    gravity = android.view.Gravity.CENTER
                    addView(CircularProgressIndicator(this@SettingsActivity).apply { isIndeterminate = true })
                    addView(android.widget.TextView(this@SettingsActivity).apply {
                        text = getString(R.string.settings_checking_update)
                        setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
                        setPadding(24, 0, 0, 0)
                        setTextColor(getColor(R.color.text_primary))
                    })
                }
            )
            .setCancelable(false)
            .create()
    }

    private fun setupResetButton() {
        binding.btnResetDefaults.setOnClickListener {
            AlertDialog.Builder(this, R.style.ResetDefaultsDialogTheme)
                .setTitle(R.string.settings_reset_title)
                .setMessage(R.string.settings_reset_message)
                .setPositiveButton(R.string.action_ok) { _, _ ->
                    viewModel.clearAllSettings()
                    LocaleHelper.applyLanguage(LocaleHelper.TAG_SYSTEM)
                    loadSettings()
                    android.widget.Toast.makeText(
                        this,
                        getString(R.string.settings_reset_done),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
        }
    }

    private fun loadSettings() {
        val walkSpeed = viewModel.getWalkSpeed()
        val runSpeed = viewModel.getRunSpeed()
        val bikeSpeed = viewModel.getBikeSpeed()

        binding.seekbarWalkingSpeed.progress = walkSpeed - 3
        binding.seekbarRunningSpeed.progress = runSpeed - 5
        binding.seekbarCyclingSpeed.progress = bikeSpeed - 10

        binding.textWalkingSpeed.text = getString(R.string.settings_speed_summary, walkSpeed)
        binding.textRunningSpeed.text = getString(R.string.settings_speed_summary, runSpeed)
        binding.textCyclingSpeed.text = getString(R.string.settings_speed_summary, bikeSpeed)

        binding.switchRandomOffset.isChecked = viewModel.getRandomOffset()
        binding.switchAutoStart.isChecked = viewModel.getAutoStart()
        binding.switchLog.isChecked = viewModel.getLogging()
        binding.switchJoystickHaptic.isChecked = viewModel.getJoystickHaptic()

        binding.textJoystickType.text =
            viewModel.getJoystickTypeDisplayText(this, viewModel.getJoystickType())
        binding.textHistoryExpiry.text =
            viewModel.getHistoryExpiryDisplayText(this, viewModel.getHistoryExpiry())
        binding.textLocationUpdateInterval.text =
            viewModel.getIntervalDisplayText(this, viewModel.getLocationUpdateInterval())
        binding.textLanguage.text = getString(
            when (LocaleHelper.currentLanguageTag()) {
                LocaleHelper.TAG_CHINESE -> R.string.settings_language_chinese
                LocaleHelper.TAG_ENGLISH -> R.string.settings_language_english
                else -> R.string.settings_language_system
            }
        )

        Timber.d("Settings loaded: walk=$walkSpeed, run=$runSpeed, bike=$bikeSpeed")
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val isNight = (newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        Timber.d("SettingsActivity configuration changed: isNight=$isNight")
        SettingsThemeHelper.updateViewBackgrounds(this, binding, newConfig)
    }
}
