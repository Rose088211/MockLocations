package com.mockloc.ui.main.delegate

import android.content.Intent
import android.os.Build
import android.view.View
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.tabs.TabLayout
import com.mockloc.R
import com.mockloc.databinding.FragmentMainBinding
import com.mockloc.ui.favorite.FavoriteActivity
import com.mockloc.ui.history.HistoryActivity
import com.mockloc.ui.settings.SettingsActivity
import timber.log.Timber

class MainFragmentInitializer(
    private val binding: FragmentMainBinding,
    private val simulationDelegate: SimulationDelegate,
    private val routeViewModel: com.mockloc.ui.main.RouteViewModel,
    private val activityResultHandler: ActivityResultHandler
) {

    private var _currentTabMode: Int = 0
    val currentTabMode: Int get() = _currentTabMode

    fun initBottomSheet() {
        val bottomSheetBehavior = BottomSheetBehavior.from(binding.bottomSheet)
        bottomSheetBehavior.apply {
            peekHeight = binding.root.resources.getDimensionPixelSize(R.dimen.bottom_sheet_peek_height)
            isHideable = false
            state = BottomSheetBehavior.STATE_EXPANDED

            addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
                override fun onStateChanged(bottomSheet: View, newState: Int) {
                    Timber.d("BottomSheet state: $newState")
                }

                override fun onSlide(bottomSheet: View, slideOffset: Float) {
                    val normalizedOffset = if (slideOffset < 0) 0f else slideOffset
                    binding.locationInfoCard?.alpha = 0.7f + normalizedOffset * 0.3f

                    val fabTranslation = binding.root.resources.getDimension(R.dimen.fab_translation_y)
                    val fabTranslationY = -fabTranslation * (1f - slideOffset.coerceIn(0f, 1f))
                    binding.fab.translationY = fabTranslationY
                }
            })
        }
    }

    fun initPanelTabs() {
        binding.panelTabs.setScrollPosition(0, 0f, false)
        binding.panelTabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                tab?.view?.setBackgroundResource(android.R.color.transparent)
                when (tab?.position) {
                    0 -> { setPanelMode(false); routeViewModel.setRouteMode(false) }
                    1 -> { setPanelMode(true); routeViewModel.setRouteMode(true) }
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {
                tab?.view?.setBackgroundResource(android.R.color.transparent)
            }
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
        setPanelMode(false)
    }

    fun initBottomNavigation(context: android.content.Context, startActivity: (Intent) -> Unit, applyNavTransition: () -> Unit) {
        val res = context.resources
        val theme = context.theme

        try {
            binding.bottomNav.setItemActiveIndicatorColor(android.content.res.ColorStateList.valueOf(res.getColor(R.color.nav_item_selected_background, theme)))
        } catch (e: Exception) { Timber.e(e, "Failed to set active indicator color") }

        try {
            val primary = res.getColor(R.color.primary, theme)
            val secondary = res.getColor(R.color.text_secondary, theme)
            binding.bottomNav.itemIconTintList = android.content.res.ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf(-android.R.attr.state_checked)),
                intArrayOf(primary, secondary)
            )
            binding.bottomNav.itemTextColor = binding.bottomNav.itemIconTintList
        } catch (e: Exception) { Timber.e(e, "Failed to init nav colors") }

        binding.bottomNav.setOnItemSelectedListener { item ->
            val cls = when (item.itemId) {
                R.id.nav_history -> HistoryActivity::class.java
                R.id.nav_favorite -> FavoriteActivity::class.java
                R.id.nav_settings -> SettingsActivity::class.java
                else -> null
            }
            if (cls != null) {
                val intent = Intent(context, cls)
                if (item.itemId == R.id.nav_history || item.itemId == R.id.nav_favorite) {
                    (activityResultHandler.historyLauncher.takeIf { item.itemId == R.id.nav_history } ?: activityResultHandler.favoriteLauncher).launch(intent)
                } else {
                    startActivity(intent)
                }
                applyNavTransition()
            }
            item.itemId == R.id.nav_map || cls != null
        }
    }

    private fun setPanelMode(showRouteMode: Boolean) {
        _currentTabMode = if (showRouteMode) 1 else 0
        simulationDelegate.currentTabMode = currentTabMode
        binding.pointActionButtons.visibility = if (showRouteMode) View.GONE else View.VISIBLE
        binding.routeControlCard.visibility = if (showRouteMode) View.VISIBLE else View.GONE
        binding.routePanel.visibility = if (showRouteMode) View.VISIBLE else View.GONE
    }

    fun getTabMode(): Int = currentTabMode
}
