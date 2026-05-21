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
        setupDisplaySettings()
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
            textView?.text = "约 $speed km/h"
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

    private fun setupDisplaySettings() {
        // 显示设置目前无独立开关，预留扩展
    }

    private fun setupOtherSettings() {
        binding.switchAutoStart.setOnCheckedChangeListener { _, isChecked ->
            viewModel.saveAutoStart(isChecked)
        }
        binding.itemHistoryExpiry.setOnClickListener { showHistoryExpiryDialog() }
        binding.switchLog.setOnCheckedChangeListener { _, isChecked ->
            viewModel.saveLogging(isChecked)
        }
        binding.itemAbout.setOnClickListener { showAboutDialog() }
    }

    private fun showAltitudeDialog() {
        val currentAltitude = viewModel.getAltitude()
        val input = android.widget.EditText(this).apply {
            setText(currentAltitude.toString())
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle("设置海拔")
            .setMessage("请输入海拔高度（米）")
            .setView(input)
            .setPositiveButton("确定") { _, _ ->
                val altitude = input.text.toString().toFloatOrNull() ?: 0f
                viewModel.saveAltitude(altitude)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showLocationUpdateIntervalDialog() {
        val options = arrayOf("极速模式", "快速模式", "标准模式", "省电模式")
        val intervals = longArrayOf(50L, 100L, 200L, 500L)
        val currentIndex = viewModel.findIntervalIndex(viewModel.getLocationUpdateInterval())

        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle("更新频率")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                viewModel.saveLocationUpdateInterval(intervals[which])
                binding.textLocationUpdateInterval.text = options[which]
                dialog.dismiss()
            }
            .show()
    }

    private fun showJoystickTypeDialog() {
        val types = arrayOf("摇杆模式", "按钮模式")
        val currentType = viewModel.getJoystickType()

        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle("摇杆类型")
            .setSingleChoiceItems(types, currentType) { dialog, which ->
                viewModel.saveJoystickType(which)
                binding.textJoystickType.text = types[which]
                dialog.dismiss()
            }
            .show()
    }

    private fun showHistoryExpiryDialog() {
        val options = arrayOf("7天有效", "14天有效", "30天有效", "永久保存")
        val expiryDays = intArrayOf(7, 14, 30, -1)
        val currentIndex = viewModel.findHistoryExpiryIndex(viewModel.getHistoryExpiry())

        AlertDialog.Builder(this, R.style.RoundedDialogTheme)
            .setTitle("有效记录")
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
            .setTitle("关于")
            .setMessage("${getString(R.string.about_message)}\n\n当前版本：$versionName ($versionCode)")
            .setPositiveButton("确定", null)
            .setNeutralButton("检查更新") { _, _ -> checkForUpdate() }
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
                    UIFeedbackHelper.showToast(this@SettingsActivity, getString(R.string.toast_check_update_failed, error.message ?: ""))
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
                        text = "检查更新中..."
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
                .setTitle("恢复默认设置")
                .setMessage("此操作将清除所有自定义设置并恢复为默认值，是否继续？")
                .setPositiveButton("确定") { _, _ ->
                    viewModel.clearAllSettings()
                    loadSettings()
                    android.widget.Toast.makeText(this, "已恢复默认设置", android.widget.Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("取消", null)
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

        binding.textWalkingSpeed.text = "约 $walkSpeed km/h"
        binding.textRunningSpeed.text = "约 $runSpeed km/h"
        binding.textCyclingSpeed.text = "约 $bikeSpeed km/h"

        binding.switchRandomOffset.isChecked = viewModel.getRandomOffset()
        binding.switchAutoStart.isChecked = viewModel.getAutoStart()
        binding.switchLog.isChecked = viewModel.getLogging()
        binding.switchJoystickHaptic.isChecked = viewModel.getJoystickHaptic()

        binding.textJoystickType.text = viewModel.getJoystickTypeDisplayText(viewModel.getJoystickType())
        binding.textHistoryExpiry.text = viewModel.getHistoryExpiryDisplayText(viewModel.getHistoryExpiry())
        binding.textLocationUpdateInterval.text = viewModel.getIntervalDisplayText(viewModel.getLocationUpdateInterval())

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
