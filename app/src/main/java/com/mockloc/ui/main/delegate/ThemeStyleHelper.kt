package com.mockloc.ui.main.delegate

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import com.mockloc.R
import com.mockloc.databinding.FragmentMainBinding
import timber.log.Timber

class ThemeStyleHelper(
    private val binding: FragmentMainBinding
) {

    // ✅ 移除私有状态，每次从 themedContext 实时读取
    // 避免与 ThemeDelegate 的状态不同步

    fun updateViewBackgrounds(themedContext: Context) {
        try {
            val resources = themedContext.resources
            val theme = themedContext.theme

            // ✅ 实时读取当前主题状态，不依赖缓存
            val isNightMode = (resources.configuration.uiMode
                and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

            val surfaceColor = resources.getColor(R.color.glass_surface, theme)
            val glassBorderColor = resources.getColor(R.color.glass_border, theme)
            val backgroundColor = resources.getColor(R.color.background, theme)
            val primaryColor = resources.getColor(R.color.primary, theme)
            val surfaceVariantColor = resources.getColor(R.color.glass_surface_soft, theme)
            val dividerColor = resources.getColor(R.color.divider, theme)
            val textPrimaryColor = resources.getColor(R.color.text_primary, theme)
            val textSecondaryColor = resources.getColor(R.color.text_secondary, theme)

            binding.fragmentRoot.setBackgroundColor(backgroundColor)
            binding.searchCard.setCardBackgroundColor(surfaceColor)
            binding.searchCard.strokeWidth = resources.displayMetrics.density.toInt().coerceAtLeast(1)
            binding.searchCard.setStrokeColor(glassBorderColor)
            binding.bottomSheet.background = null
            binding.bottomSheet.setBackgroundResource(R.drawable.bg_bottom_sheet)
            binding.locationInfoCard.setCardBackgroundColor(android.graphics.Color.TRANSPARENT)
            binding.bottomNav.setBackgroundResource(R.drawable.bg_nav_floating)
            binding.routeControlCard.setCardBackgroundColor(surfaceColor)
            binding.routePanel.setCardBackgroundColor(surfaceColor)

            binding.searchResultList.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            binding.searchTopDivider.setBackgroundColor(dividerColor)
            binding.searchEdit.setTextColor(textPrimaryColor)
            binding.searchEdit.setHintTextColor(resources.getColor(R.color.text_hint, theme))

            updateButtonIconTint(binding.inputCoordsBtn, primaryColor, textSecondaryColor)
            updateButtonIconTint(binding.historyBtn, primaryColor, textSecondaryColor)
            updateButtonIconTint(binding.favoriteBtn, primaryColor, textSecondaryColor)
            updateButtonIconTint(binding.routeBtn, primaryColor, textSecondaryColor)

            binding.routePlayFabBtn.setColorFilter(primaryColor)
            binding.routeSpeedFabBtn.setColorFilter(primaryColor)
            binding.routeStopFabBtn.setColorFilter(resources.getColor(R.color.error, theme))

            updateButtonBackground(binding.zoomInBtn, surfaceVariantColor, glassBorderColor)
            updateButtonBackground(binding.zoomOutBtn, surfaceVariantColor, glassBorderColor)
            updateButtonBackground(binding.layerBtn, surfaceVariantColor, glassBorderColor)
            updateButtonBackground(binding.locationBtn, primaryColor, 0)

            binding.zoomInBtn.setColorFilter(textPrimaryColor)
            binding.zoomOutBtn.setColorFilter(textPrimaryColor)
            binding.layerBtn.setColorFilter(textPrimaryColor)
            binding.locationBtn.setColorFilter(resources.getColor(R.color.on_primary, theme))

            binding.fab.backgroundTintList = android.content.res.ColorStateList.valueOf(primaryColor)
            binding.fab.setColorFilter(resources.getColor(R.color.on_primary, theme))

            val navItemColorStateList = android.content.res.ColorStateList(
                arrayOf(
                    intArrayOf(android.R.attr.state_checked),
                    intArrayOf(-android.R.attr.state_checked)
                ),
                intArrayOf(primaryColor, textSecondaryColor)
            )
            binding.bottomNav.itemIconTintList = navItemColorStateList
            binding.bottomNav.itemTextColor = navItemColorStateList

            binding.panelTabs.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            binding.tabLayoutDivider.setBackgroundColor(dividerColor)
            binding.panelTabs.setTabTextColors(
                resources.getColor(R.color.text_secondary, theme),
                primaryColor
            )
            binding.panelTabs.setSelectedTabIndicatorColor(primaryColor)

            binding.latitudeText.setTextColor(android.graphics.Color.WHITE)
            binding.longitudeText.setTextColor(android.graphics.Color.WHITE)
            binding.addressText.setTextColor(android.graphics.Color.WHITE)

            binding.statusBadge.setBackgroundResource(R.drawable.bg_status_badge)
            val statusTextColor = if (isNightMode) {
                resources.getColor(R.color.text_primary, theme)
            } else {
                android.graphics.Color.WHITE
            }
            binding.statusText.setTextColor(statusTextColor)

            updateChipColors(themedContext)
            updateRouteProgressColors(themedContext)

            Timber.d("View backgrounds updated for theme change")
        } catch (e: Exception) {
            Timber.e(e, "Failed to update view backgrounds")
        }
    }

    private fun updateChipColors(themedContext: Context) {
        val resources = themedContext.resources
        val theme = themedContext.theme

        val primaryColor = resources.getColor(R.color.primary, theme)
        val chipTextUnselected = resources.getColor(R.color.chip_mode_choice_text, theme)
        val chipBgUnselected = resources.getColor(R.color.chip_mode_choice_bg, theme)
        val chipTextSelected = android.graphics.Color.WHITE

        val chipBgSelector = android.content.res.ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_checked)
            ),
            intArrayOf(primaryColor, chipBgUnselected)
        )

        val speedTextSelector = android.content.res.ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf(-android.R.attr.state_checked)
            ),
            intArrayOf(chipTextSelected, chipTextUnselected)
        )

        listOf(binding.speed05x, binding.speed1x, binding.speed2x, binding.speed4x).forEach { chip ->
            chip.chipBackgroundColor = chipBgSelector
            chip.setTextColor(speedTextSelector)
        }

        listOf(binding.speed05x, binding.speed1x, binding.speed2x, binding.speed4x).forEach { chip ->
            chip.invalidate()
        }

        Timber.d("Chip colors updated: primary=#${Integer.toHexString(primaryColor)}, bgUnselected=#${Integer.toHexString(chipBgUnselected)}, textUnselected=#${Integer.toHexString(chipTextUnselected)}")
    }

    private fun updateRouteProgressColors(themedContext: Context) {
        try {
            val resources = themedContext.resources
            val theme = themedContext.theme

            val primaryColor = resources.getColor(R.color.primary, theme)
            val dividerColor = resources.getColor(R.color.divider, theme)

            binding.routeProgress.progressTintList = android.content.res.ColorStateList.valueOf(primaryColor)
            binding.routeProgress.progressBackgroundTintList = android.content.res.ColorStateList.valueOf(dividerColor)

            Timber.d("Route progress bar colors updated for theme change")
        } catch (e: Exception) {
            Timber.e(e, "Failed to update route progress bar colors")
        }
    }

    private fun updateButtonBackground(button: android.widget.ImageButton, color: Int, strokeColor: Int) {
        button.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = 16.dpToPx().toFloat()
            setColor(color)
            if (strokeColor != 0) {
                setStroke(1.dpToPx().coerceAtLeast(1), strokeColor)
            }
        }
    }

    private fun updateButtonIconTint(buttonContainer: LinearLayout, iconColor: Int, textColor: Int) {
        try {
            val icon = buttonContainer.getChildAt(0) as? ImageView
            icon?.setColorFilter(iconColor)

            val text = buttonContainer.getChildAt(1) as? android.widget.TextView
            text?.setTextColor(textColor)
        } catch (e: Exception) {
            Timber.e(e, "Failed to update button icon tint")
        }
    }

    private fun Int.dpToPx(): Int {
        return (this * binding.root.resources.displayMetrics.density).toInt()
    }
}
