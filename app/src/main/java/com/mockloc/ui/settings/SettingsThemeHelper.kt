package com.mockloc.ui.settings

import android.content.res.Resources
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.card.MaterialCardView
import com.mockloc.R
import com.mockloc.util.ThemeUtils
import timber.log.Timber

object SettingsThemeHelper {

    fun updateViewBackgrounds(
        activity: android.app.Activity,
        binding: com.mockloc.databinding.ActivitySettingsBinding,
        newConfig: android.content.res.Configuration
    ) {
        try {
            val newConfigContext = activity.createConfigurationContext(newConfig)
            val (themedContext, _) = ThemeUtils.createThemedContext(newConfigContext)
            val resources = themedContext.resources
            val theme = themedContext.theme

            val backgroundColor = resources.getColor(R.color.background, theme)
            val surfaceColor = resources.getColor(R.color.surface, theme)
            val appBarBackgroundColor = resources.getColor(R.color.app_bar_background, theme)
            val primaryColor = resources.getColor(R.color.primary, theme)
            val textPrimaryColor = resources.getColor(R.color.text_primary, theme)
            val textHintColor = resources.getColor(R.color.text_hint, theme)
            val dividerLightColor = resources.getColor(R.color.divider_light, theme)
            val onPrimaryContainerColor = resources.getColor(R.color.on_primary_container, theme)

            binding.root.setBackgroundColor(backgroundColor)
            binding.appBar.setBackgroundColor(appBarBackgroundColor)

            val nestedScrollView = binding.root.getChildAt(1) as? androidx.core.widget.NestedScrollView
            val contentLayout = nestedScrollView?.getChildAt(0) as? LinearLayout
            contentLayout?.setBackgroundColor(backgroundColor)

            binding.toolbar.setTitleTextColor(textPrimaryColor)
            binding.toolbar.navigationIcon?.setTint(textPrimaryColor)

            contentLayout?.let { layout ->
                for (i in 0 until layout.childCount) {
                    val child = layout.getChildAt(i)
                    if (child is MaterialCardView) {
                        child.setCardBackgroundColor(surfaceColor)
                        child.strokeWidth = 0
                        child.post { child.invalidate() }
                    }
                }
            }

            updateSettingsTexts(binding, resources, theme, onPrimaryContainerColor)
            updateDividerColors(binding.root, dividerLightColor, activity.resources.displayMetrics.density)
            updateIconTints(binding.root, textHintColor)
            updateSeekBarColors(binding, resources, theme)
            updateSwitchColors(binding, resources, theme)

            binding.btnResetDefaults?.let { button ->
                button.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                button.strokeColor = android.content.res.ColorStateList.valueOf(primaryColor)
                button.setTextColor(primaryColor)
                button.iconTint = android.content.res.ColorStateList.valueOf(primaryColor)
            }

            Timber.d("SettingsActivity view backgrounds updated for theme change")
        } catch (e: Exception) {
            Timber.e(e, "Failed to update SettingsActivity view backgrounds")
        }
    }

    private fun updateSettingsTexts(
        binding: com.mockloc.databinding.ActivitySettingsBinding,
        resources: Resources,
        theme: Resources.Theme,
        onPrimaryContainerColor: Int
    ) {
        val textPrimaryColor = resources.getColor(R.color.text_primary, theme)
        val textSecondaryColor = resources.getColor(R.color.text_secondary, theme)
        val textHintColor = resources.getColor(R.color.text_hint, theme)

        binding.textSectionMovement?.setTextColor(onPrimaryContainerColor)
        binding.textSectionLocation?.setTextColor(onPrimaryContainerColor)
        binding.textSectionOther?.setTextColor(onPrimaryContainerColor)

        binding.textWalkingSpeed?.setTextColor(textSecondaryColor)
        binding.textRunningSpeed?.setTextColor(textSecondaryColor)
        binding.textCyclingSpeed?.setTextColor(textSecondaryColor)
        binding.textJoystickType?.setTextColor(textSecondaryColor)
        binding.textHistoryExpiry?.setTextColor(textSecondaryColor)
        binding.textLocationUpdateInterval?.setTextColor(textSecondaryColor)

        updateLabelAndDescriptionTexts(binding.root, textPrimaryColor, textHintColor, textSecondaryColor)
    }

    private fun updateLabelAndDescriptionTexts(view: View, labelColor: Int, descColor: Int, valueColor: Int) {
        when (view) {
            is TextView -> {
                if (view.id == R.id.text_section_movement ||
                    view.id == R.id.text_section_location ||
                    view.id == R.id.text_section_other
                ) return
                val parent = view.parent
                if (parent is ViewGroup) {
                    val role = determineTextRole(view, parent)
                    val color = when (role) {
                        "label" -> labelColor
                        "desc" -> descColor
                        "value" -> valueColor
                        else -> labelColor
                    }
                    view.setTextColor(color)
                }
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    updateLabelAndDescriptionTexts(view.getChildAt(i), labelColor, descColor, valueColor)
                }
            }
        }
    }

    private fun determineTextRole(textView: TextView, parent: ViewGroup): String {
        if (parent is LinearLayout && parent.orientation == LinearLayout.HORIZONTAL) {
            for (i in 0 until parent.childCount) {
                if (parent.getChildAt(i) is SeekBar) return "value"
            }
            if (parent.indexOfChild(textView) == 0) return "label"
        }
        if (parent is LinearLayout && parent.orientation == LinearLayout.VERTICAL) {
            val firstChild = parent.getChildAt(0)
            val secondChild = if (parent.childCount > 1) parent.getChildAt(1) else null
            if (firstChild == textView) return "label"
            if (secondChild == textView && secondChild is TextView) return "desc"
        }
        val grandParent = parent.parent
        if (grandParent is LinearLayout && grandParent.orientation == LinearLayout.VERTICAL) {
            val firstChild = grandParent.getChildAt(0)
            if (firstChild == parent || firstChild == textView) return "label"
        }
        return "label"
    }

    private fun updateDividerColors(view: View, color: Int, density: Float) {
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                updateDividerColors(view.getChildAt(i), color, density)
            }
        }
        val parent = view.parent
        if (view.background != null && parent is LinearLayout) {
            val lp = view.layoutParams
            val isThinDivider = lp != null && lp.height >= 0 && lp.height <= (2 * density).toInt()
            if (isThinDivider) view.setBackgroundColor(color)
        }
    }

    private fun updateIconTints(view: View, color: Int) {
        when (view) {
            is ImageView -> view.setColorFilter(color)
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    updateIconTints(view.getChildAt(i), color)
                }
            }
        }
    }

    private fun updateSeekBarColors(
        binding: com.mockloc.databinding.ActivitySettingsBinding,
        resources: Resources,
        theme: Resources.Theme
    ) {
        try {
            val primaryColor = resources.getColor(R.color.primary, theme)
            val textHintColor = resources.getColor(R.color.text_hint, theme)
            val progressTint = android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_enabled), intArrayOf(-android.R.attr.state_enabled)),
                intArrayOf(primaryColor, textHintColor)
            )
            listOf(binding.seekbarWalkingSpeed, binding.seekbarRunningSpeed, binding.seekbarCyclingSpeed).forEach {
                it.progressTintList = progressTint
                it.thumbTintList = progressTint
            }
            Timber.d("SeekBar colors updated")
        } catch (e: Exception) {
            Timber.e(e, "Failed to update SeekBar colors")
        }
    }

    private fun updateSwitchColors(
        binding: com.mockloc.databinding.ActivitySettingsBinding,
        resources: Resources,
        theme: Resources.Theme
    ) {
        try {
            val primaryColor = resources.getColor(R.color.primary, theme)
            val textHintColor = resources.getColor(R.color.text_hint, theme)
            val surfaceVariantColor = resources.getColor(R.color.surface_variant, theme)
            val onPrimaryColor = resources.getColor(R.color.on_primary, theme)

            val trackTint = android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(primaryColor, textHintColor)
            )
            val thumbTint = android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(onPrimaryColor, surfaceVariantColor)
            )
            listOf(binding.switchRandomOffset, binding.switchAutoStart, binding.switchLog, binding.switchJoystickHaptic).forEach {
                it.trackTintList = trackTint
                it.thumbTintList = thumbTint
            }
            Timber.d("Switch colors updated")
        } catch (e: Exception) {
            Timber.e(e, "Failed to update Switch colors")
        }
    }
}
