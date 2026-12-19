package com.mockloc.ui.permission

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.mockloc.R
import com.mockloc.databinding.ActivityPermissionGuideBinding
import com.mockloc.util.PermissionHelper
import timber.log.Timber

/**
 * 权限引导页面
 */
class PermissionGuideActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionGuideBinding

    // 替代废弃的 onActivityResult：从系统设置页返回时刷新权限状态
    private val settingsResultLauncher: ActivityResultLauncher<Intent> = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        updatePermissionStatus()
    }

    // 替代废弃的 onRequestPermissionsResult：权限请求结果回调
    private val permissionLauncher: ActivityResultLauncher<Array<String>> = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        updatePermissionStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPermissionGuideBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupClickListeners()
        updatePermissionStatus()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupClickListeners() {
        // 定位权限
        binding.itemLocation.setOnClickListener {
            PermissionHelper.requestLocationPermissions(this)
        }

        // 后台定位权限
        binding.itemBackgroundLocation.setOnClickListener {
            openAppSettings()
        }

        // 悬浮窗权限
        binding.itemOverlay.setOnClickListener {
            PermissionHelper.requestOverlayPermission(this)
        }

        // 模拟定位权限
        binding.itemMockLocation.setOnClickListener {
            openDeveloperSettings()
        }

        // 完成按钮
        binding.btnComplete.setOnClickListener {
            if (checkAllPermissions()) {
                // ✅ 权限齐全，跳转到主界面
                val intent = Intent(this, com.mockloc.ui.main.MainActivity::class.java)
                startActivity(intent)
                finish()
            } else {
                showMissingPermissionsMessage()
            }
        }
    }

    private fun updatePermissionStatus() {
        try {
            // 定位权限状态
            val hasLocation = PermissionHelper.hasLocationPermissions(this)
            binding.statusLocation.text = getString(if (hasLocation) R.string.permission_status_granted else R.string.permission_status_denied)
            binding.statusLocation.setTextColor(
                getColor(if (hasLocation) com.mockloc.R.color.success else com.mockloc.R.color.error)
            )

            // 后台定位权限状态
            val hasBackground = PermissionHelper.hasBackgroundLocationPermission(this)
            binding.statusBackgroundLocation.text = getString(if (hasBackground) R.string.permission_status_granted else R.string.permission_status_denied)
            binding.statusBackgroundLocation.setTextColor(
                getColor(if (hasBackground) com.mockloc.R.color.success else com.mockloc.R.color.error)
            )

            // 悬浮窗权限状态
            val hasOverlay = PermissionHelper.hasOverlayPermission(this)
            binding.statusOverlay.text = getString(if (hasOverlay) R.string.permission_status_granted else R.string.permission_status_denied)
            binding.statusOverlay.setTextColor(
                getColor(if (hasOverlay) com.mockloc.R.color.success else com.mockloc.R.color.error)
            )

            // 模拟定位权限状态
            val hasMock = PermissionHelper.hasMockLocationPermission(this)
            binding.statusMockLocation.text = getString(if (hasMock) R.string.permission_status_granted else R.string.permission_status_denied)
            binding.statusMockLocation.setTextColor(
                getColor(if (hasMock) com.mockloc.R.color.success else com.mockloc.R.color.error)
            )

            // 更新完成按钮状态
            binding.btnComplete.isEnabled = checkAllPermissions()
        } catch (e: Exception) {
            Timber.e(e, "updatePermissionStatus failed")
        }
    }

    private fun checkAllPermissions(): Boolean {
        return PermissionHelper.hasLocationPermissions(this) &&
               PermissionHelper.hasBackgroundLocationPermission(this) &&
               PermissionHelper.hasOverlayPermission(this) &&
               PermissionHelper.hasMockLocationPermission(this)
    }

    private fun showMissingPermissionsMessage() {
        val missing = mutableListOf<String>()
        if (!PermissionHelper.hasLocationPermissions(this)) missing.add(getString(R.string.permission_location_short))
        if (!PermissionHelper.hasBackgroundLocationPermission(this)) missing.add(getString(R.string.permission_background_location))
        if (!PermissionHelper.hasOverlayPermission(this)) missing.add(getString(R.string.permission_overlay_short))
        if (!PermissionHelper.hasMockLocationPermission(this)) missing.add(getString(R.string.permission_mock_short))

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.permission_missing_title))
            .setMessage(getString(R.string.permission_missing_message, missing.joinToString("\n") { "• $it" }))
            .setPositiveButton(getString(R.string.action_ok), null)
            .create()
        
        // 应用圆角背景
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawableResource(R.drawable.bg_dialog_rounded)
        }
        
        dialog.show()
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        )
        settingsResultLauncher.launch(intent)
    }

    private fun openDeveloperSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        try {
            settingsResultLauncher.launch(intent)
        } catch (e: Exception) {
            Timber.e(e, "Failed to open developer settings")
            // 如果无法打开开发者设置，提示用户手动操作
            val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.permission_tip_title))
                .setMessage(getString(R.string.permission_mock_tip))
                .setPositiveButton(getString(R.string.action_ok), null)
                .create()
            
            // 应用圆角背景
            dialog.setOnShowListener {
                dialog.window?.setBackgroundDrawableResource(R.drawable.bg_dialog_rounded)
            }
            
            dialog.show()
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val isNight = (newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        Timber.d("PermissionGuideActivity configuration changed: isNight=$isNight")
        updateThemeColors()
    }

    private fun updateThemeColors() {
        try {
            val newConfigContext = createConfigurationContext(resources.configuration)
            val (themedContext, _) = com.mockloc.util.ThemeUtils.createThemedContext(newConfigContext)
            val res = themedContext.resources
            val theme = themedContext.theme

            binding.root.setBackgroundResource(com.mockloc.R.drawable.bg_glass_backdrop)

            val appBarLayout = binding.root.findViewById<com.google.android.material.appbar.AppBarLayout>(
                com.mockloc.R.id.app_bar
            )
            appBarLayout?.setBackgroundColor(res.getColor(com.mockloc.R.color.app_bar_background, theme))

            binding.toolbar.setTitleTextColor(res.getColor(com.mockloc.R.color.text_primary, theme))
            binding.toolbar.navigationIcon?.setTint(res.getColor(com.mockloc.R.color.text_primary, theme))

            val textPrimaryColor = res.getColor(com.mockloc.R.color.text_primary, theme)
            val textHintColor = res.getColor(com.mockloc.R.color.text_hint, theme)
            val dividerLightColor = res.getColor(com.mockloc.R.color.divider_light, theme)
            val surfaceVariantColor = res.getColor(com.mockloc.R.color.surface_variant, theme)

            val contentLayout = binding.root.getChildAt(1)
            if (contentLayout is android.view.ViewGroup) {
                for (i in 0 until contentLayout.childCount) {
                    val child = contentLayout.getChildAt(i)
                    when (child) {
                        is android.widget.TextView -> {
                            if (child.id != com.mockloc.R.id.status_location &&
                                child.id != com.mockloc.R.id.status_background_location &&
                                child.id != com.mockloc.R.id.status_overlay &&
                                child.id != com.mockloc.R.id.status_mock_location) {
                                val textSizeSp = child.textSize / resources.displayMetrics.scaledDensity
                                if (textSizeSp >= 16f) child.setTextColor(textPrimaryColor)
                                else child.setTextColor(textHintColor)
                            }
                        }
                        is com.google.android.material.card.MaterialCardView -> {
                            child.setCardBackgroundColor(surfaceVariantColor)
                            child.strokeWidth = 0
                            updatePermissionItemColors(child, textPrimaryColor, textHintColor, dividerLightColor)
                        }
                    }
                }
            }

            Timber.d("PermissionGuideActivity theme colors updated")
        } catch (e: Exception) {
            Timber.e(e, "Failed to update PermissionGuideActivity theme colors")
        }
    }

    private fun updatePermissionItemColors(
        cardView: com.google.android.material.card.MaterialCardView,
        textPrimaryColor: Int,
        textHintColor: Int,
        dividerLightColor: Int
    ) {
        val content = cardView.getChildAt(0)
        if (content !is android.view.ViewGroup) return
        for (i in 0 until content.childCount) {
            val child = content.getChildAt(i)
            when (child) {
                is android.view.ViewGroup -> {
                    for (j in 0 until child.childCount) {
                        val inner = child.getChildAt(j)
                        if (inner is android.view.ViewGroup) {
                            for (k in 0 until inner.childCount) {
                                val deepChild = inner.getChildAt(k)
                                when (deepChild) {
                                    is android.widget.TextView -> {
                                        if (deepChild.id != com.mockloc.R.id.status_location &&
                                            deepChild.id != com.mockloc.R.id.status_background_location &&
                                            deepChild.id != com.mockloc.R.id.status_overlay &&
                                            deepChild.id != com.mockloc.R.id.status_mock_location) {
                                            val textSizeSp = deepChild.textSize / resources.displayMetrics.scaledDensity
                                            if (textSizeSp >= 16f) deepChild.setTextColor(textPrimaryColor)
                                            else deepChild.setTextColor(textHintColor)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                is android.view.View -> {
                    val lp = child.layoutParams
                    if (lp != null && lp.height >= 0 && lp.height <= (2 * resources.displayMetrics.density).toInt()) {
                        child.setBackgroundColor(dividerLightColor)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }
}
