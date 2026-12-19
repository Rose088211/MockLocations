package com.mockloc.ui.main.delegate

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.amap.api.maps.AMap
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.mockloc.R
import com.mockloc.databinding.FragmentMainBinding
import timber.log.Timber

class ThemeDelegate(
    private val fragment: Fragment,
    private val binding: FragmentMainBinding
) {

    private var isNightMode = false
    private var isManualLayerSelected = false
    private val styleHelper = ThemeStyleHelper(binding)

    fun init() {
        isNightMode = (fragment.resources.configuration.uiMode
            and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        Timber.d("ThemeDelegate initialized: isNightMode=$isNightMode")
    }

    fun getNightMode(): Boolean = isNightMode

    fun setManualLayerSelected(selected: Boolean) {
        isManualLayerSelected = selected
    }

    fun updateMapTypeForNightMode(aMap: AMap) {
        if (isManualLayerSelected) {
            Timber.d("User manually selected layer, skip auto-switch")
            return
        }

        val targetMapType = if (isNightMode) {
            AMap.MAP_TYPE_NIGHT
        } else {
            AMap.MAP_TYPE_NORMAL
        }

        if (aMap.mapType != targetMapType) {
            aMap.mapType = targetMapType
            Timber.d("Map type updated to: ${if (isNightMode) "NIGHT" else "NORMAL"}")
        }
        // 切换底图会重置地图语言与文字开关，统一重新应用
        com.mockloc.core.utils.MapLanguage.apply(aMap, fragment.requireContext())
    }

    fun updateNightModeStatus(newConfig: Configuration): Boolean {
        val currentNightMode = (newConfig.uiMode
            and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

        if (isNightMode != currentNightMode) {
            isNightMode = currentNightMode
            Timber.d("Night mode changed: $isNightMode")
            return true
        }
        return false
    }

    fun handleThemeUpdate(aMap: AMap?, themedContext: Context) {
        try {
            val nightModeChanged = updateNightModeStatus(fragment.resources.configuration)
            if (nightModeChanged && aMap != null) {
                updateMapTypeForNightMode(aMap)
            }
            updateViewBackgrounds(themedContext)
        } catch (e: Exception) {
            Timber.e(e, "Failed to update theme")
        }
    }

    fun updateViewBackgrounds(themedContext: Context) {
        styleHelper.updateViewBackgrounds(themedContext)
    }

    fun showMapLayerDialog(aMap: AMap) {
        val dialogView = fragment.layoutInflater.inflate(R.layout.dialog_map_layers, null)

        val normalLayer = dialogView.findViewById<LinearLayout>(R.id.layer_normal)
        val satelliteLayer = dialogView.findViewById<LinearLayout>(R.id.layer_satellite)
        val nightLayer = dialogView.findViewById<LinearLayout>(R.id.layer_night)

        val normalCheck = dialogView.findViewById<ImageView>(R.id.check_normal)
        val satelliteCheck = dialogView.findViewById<ImageView>(R.id.check_satellite)
        val nightCheck = dialogView.findViewById<ImageView>(R.id.check_night)

        val dialog = BottomSheetDialog(fragment.requireContext())
        dialog.setContentView(dialogView)

        fun updateSelection(selected: String) {
            normalCheck.visibility = if (selected == "normal") View.VISIBLE else View.GONE
            satelliteCheck.visibility = if (selected == "satellite") View.VISIBLE else View.GONE
            nightCheck.visibility = if (selected == "night") View.VISIBLE else View.GONE
        }

        updateSelection(when (aMap.mapType) {
            AMap.MAP_TYPE_NORMAL -> "normal"
            AMap.MAP_TYPE_SATELLITE -> "satellite"
            AMap.MAP_TYPE_NIGHT -> "night"
            else -> "normal"
        })

        normalLayer.setOnClickListener {
            aMap.mapType = AMap.MAP_TYPE_NORMAL
            com.mockloc.core.utils.MapLanguage.apply(aMap, fragment.requireContext())
            setManualLayerSelected(true)
            updateSelection("normal")
            dialog.dismiss()
        }

        satelliteLayer.setOnClickListener {
            aMap.mapType = AMap.MAP_TYPE_SATELLITE
            com.mockloc.core.utils.MapLanguage.apply(aMap, fragment.requireContext())
            setManualLayerSelected(true)
            updateSelection("satellite")
            dialog.dismiss()
        }

        nightLayer.setOnClickListener {
            aMap.mapType = AMap.MAP_TYPE_NIGHT
            com.mockloc.core.utils.MapLanguage.apply(aMap, fragment.requireContext())
            setManualLayerSelected(true)
            updateSelection("night")
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun Int.dpToPx(): Int {
        return (this * fragment.resources.displayMetrics.density).toInt()
    }
}
