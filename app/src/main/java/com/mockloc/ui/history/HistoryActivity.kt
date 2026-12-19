package com.mockloc.ui.history

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.mockloc.data.db.HistoryLocation
import com.mockloc.data.db.SearchHistory
import com.mockloc.data.repository.LocationRepository
import com.mockloc.data.repository.SearchRepository
import com.mockloc.R
import com.mockloc.databinding.ActivityHistoryBinding
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.get
import timber.log.Timber

/**
 * 历史记录页面
 */
class HistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHistoryBinding
    private lateinit var locationAdapter: HistoryAdapter
    private lateinit var searchAdapter: SearchHistoryAdapter
    
    // ✅ Phase 1: Repository 替代直接 DAO 访问
    // ✅ Phase 2: 简化依赖获取，直接赋值（需要显式指定类型）
    private val locationRepository: LocationRepository = get(LocationRepository::class.java)
    private val searchRepository: SearchRepository = get(SearchRepository::class.java)
    
    // 当前选中的标签：0=位置记录, 1=搜索记录
    private var currentTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupToggleGroup()
        setupRecyclerViews()
        loadData()
    }

    override fun onResume() {
        super.onResume()
        loadData()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val isNight = (newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        Timber.d("HistoryActivity configuration changed: isNight=$isNight")
        
        // ✅ 关键修复1：重新创建 Adapter，确保 ViewHolder 使用新的 themedContext
        recreateAdapters()
        
        // ✅ 关键修复2：使用 newConfig 创建 Context，才能获取新主题的颜色
        val newConfigContext = createConfigurationContext(newConfig)
        val (themedContext, _) = com.mockloc.util.ThemeUtils.createThemedContext(newConfigContext)
        val resources = themedContext.resources
        val theme = themedContext.theme
        
        // 3. 更新背景色（参考 SettingsThemeHelper）
        val backgroundColor = resources.getColor(com.mockloc.R.color.background, theme)
        val appBarBackgroundColor = resources.getColor(com.mockloc.R.color.app_bar_background, theme)
        binding.root.setBackgroundResource(com.mockloc.R.drawable.bg_glass_backdrop)
        binding.appBar.setBackgroundColor(appBarBackgroundColor)
        
        // 更新 NestedScrollView 内的 LinearLayout 背景
        val contentLayout = (binding.root as? android.view.ViewGroup)?.let { root ->
            for (i in 0 until root.childCount) {
                val child = root.getChildAt(i)
                if (child is androidx.core.widget.NestedScrollView) {
                    val content = child.getChildAt(0)
                    if (content is android.widget.LinearLayout) return@let content
                }
            }
            null
        }
        contentLayout?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        
        // 4. 更新 Toolbar 标题和导航图标颜色
        val textPrimaryColor = resources.getColor(com.mockloc.R.color.text_primary, theme)
        binding.toolbar.setTitleTextColor(textPrimaryColor)
        binding.toolbar.navigationIcon?.setTint(textPrimaryColor)
        
        // 5. 更新 ToggleGroup 按钮样式（使用 ColorStateList 保留 Material3 圆角和涟漪效果）
        val outlineColor = resources.getColor(com.mockloc.R.color.outline, theme)
        val primaryContainerColor = resources.getColor(com.mockloc.R.color.primary_container, theme)
        val onPrimaryContainerColor = resources.getColor(com.mockloc.R.color.on_primary_container, theme)
        
        val checkedStateSet = intArrayOf(android.R.attr.state_checked)
        val uncheckedStateSet = intArrayOf()
        
        val toggleBgTint = android.content.res.ColorStateList(
            arrayOf(checkedStateSet, uncheckedStateSet),
            intArrayOf(primaryContainerColor, android.graphics.Color.TRANSPARENT)
        )
        val toggleTextColor = android.content.res.ColorStateList(
            arrayOf(checkedStateSet, uncheckedStateSet),
            intArrayOf(onPrimaryContainerColor, textPrimaryColor)
        )
        val toggleStrokeColor = android.content.res.ColorStateList(
            arrayOf(checkedStateSet, uncheckedStateSet),
            intArrayOf(android.graphics.Color.TRANSPARENT, outlineColor)
        )
        
        for (i in 0 until binding.toggleGroup.childCount) {
            val view = binding.toggleGroup.getChildAt(i)
            if (view is com.google.android.material.button.MaterialButton) {
                view.backgroundTintList = toggleBgTint
                view.setTextColor(toggleTextColor)
                view.strokeColor = toggleStrokeColor
            }
        }
        
        // 6. 更新空状态视图的颜色和图标 tint
        val textSecondaryColor = resources.getColor(com.mockloc.R.color.text_secondary, theme)
        val textHintColor = resources.getColor(com.mockloc.R.color.text_hint, theme)
        
        listOf(binding.emptyStateLocation, binding.emptyStateSearch).forEach { emptyState ->
            for (i in 0 until emptyState.childCount) {
                val child = emptyState.getChildAt(i)
                when (child) {
                    is android.widget.ImageView -> {
                        // ✅ 更新 ImageView 的 tint 颜色
                        child.setColorFilter(textHintColor)
                    }
                    is android.widget.TextView -> {
                        val textSizeSp = child.textSize / resources.displayMetrics.scaledDensity
                        if (textSizeSp >= 16f) {
                            child.setTextColor(textSecondaryColor)
                        } else {
                            child.setTextColor(textHintColor)
                        }
                    }
                }
            }
        }
        
        Timber.d("HistoryActivity: all elements updated for theme change")
    }
    
    /**
     * ✅ 重新创建 Adapter，确保新的 ViewHolder 使用最新的 themedContext
     * 这是解决 RecyclerView 主题切换问题的根本方案
     */
    private fun recreateAdapters() {
        val currentLocationItems = locationAdapter.currentList.toList()
        val currentSearchItems = searchAdapter.currentList.toList()
        val layoutManager = binding.historyList.layoutManager as? LinearLayoutManager
        val scrollPosition = layoutManager?.findFirstVisibleItemPosition() ?: 0
        
        locationAdapter = HistoryAdapter(
            onItemClick = { item ->
                Timber.d("Location history item clicked: ${item.name}")
                val resultIntent = android.content.Intent().apply {
                    putExtra("latitude", item.latitude)
                    putExtra("longitude", item.longitude)
                    putExtra("name", item.name)
                }
                setResult(RESULT_OK, resultIntent)
                finish()
            },
            onDeleteClick = { item ->
                showDeleteLocationDialog(item)
            }
        )
        
        searchAdapter = SearchHistoryAdapter(
            onItemClick = { item ->
                Timber.d("Search history item clicked: ${item.name}")
                val resultIntent = android.content.Intent().apply {
                    putExtra("latitude", item.latitude)
                    putExtra("longitude", item.longitude)
                    putExtra("name", item.name)
                }
                setResult(RESULT_OK, resultIntent)
                finish()
            },
            onDeleteClick = { item ->
                showDeleteSearchDialog(item)
            }
        )
        
        if (currentTab == 0) {
            binding.historyList.adapter = locationAdapter
            locationAdapter.submitList(currentLocationItems) {
                if (scrollPosition > 0) {
                    binding.historyList.scrollToPosition(scrollPosition)
                }
            }
        } else {
            binding.historyList.adapter = searchAdapter
            searchAdapter.submitList(currentSearchItems) {
                if (scrollPosition > 0) {
                    binding.historyList.scrollToPosition(scrollPosition)
                }
            }
        }
        
        Timber.d("Adapters recreated with new context, currentTab=$currentTab, scrollPos=$scrollPosition")
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupToggleGroup() {
        // 默认选中位置记录
        binding.toggleGroup.check(binding.tabLocation.id)
        
        // 监听标签切换
        binding.toggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                currentTab = when (checkedId) {
                    binding.tabLocation.id -> 0
                    binding.tabSearch.id -> 1
                    else -> 0
                }
                loadData()
            }
        }
    }

    private fun setupRecyclerViews() {
        // 位置记录适配器
        locationAdapter = HistoryAdapter(
            onItemClick = { item ->
                Timber.d("Location history item clicked: ${item.name}")
                val resultIntent = android.content.Intent().apply {
                    putExtra("latitude", item.latitude)
                    putExtra("longitude", item.longitude)
                    putExtra("name", item.name)
                }
                setResult(RESULT_OK, resultIntent)
                finish()
            },
            onDeleteClick = { item ->
                showDeleteLocationDialog(item)
            }
        )
        
        // 搜索历史适配器
        searchAdapter = SearchHistoryAdapter(
            onItemClick = { item ->
                Timber.d("Search history item clicked: ${item.name}")
                val resultIntent = android.content.Intent().apply {
                    putExtra("latitude", item.latitude)
                    putExtra("longitude", item.longitude)
                    putExtra("name", item.name)
                }
                setResult(RESULT_OK, resultIntent)
                finish()
            },
            onDeleteClick = { item ->
                showDeleteSearchDialog(item)
            }
        )
        
        // 配置 RecyclerView
        binding.historyList.apply {
            layoutManager = LinearLayoutManager(this@HistoryActivity)
            adapter = locationAdapter  // 默认显示位置记录
            
            // 添加淡入淡出动画
            itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator().apply {
                addDuration = com.mockloc.core.animation.AnimationManager.getFadeInDuration()
                removeDuration = com.mockloc.core.animation.AnimationManager.getFadeOutDuration()
            }
        }
    }

    private fun showDeleteLocationDialog(item: HistoryItem) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.history_delete_title))
            .setMessage(getString(R.string.history_delete_message, item.name))
            .setPositiveButton(getString(R.string.action_delete)) { _, _ ->
                deleteLocationItem(item)
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun showDeleteSearchDialog(item: SearchHistoryItem) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.search_history_delete_title))
            .setMessage(getString(R.string.search_history_delete_message, item.keyword))
            .setPositiveButton(getString(R.string.action_delete)) { _, _ ->
                deleteSearchItem(item)
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun deleteLocationItem(item: HistoryItem) {
        lifecycleScope.launch {
            try {
                locationRepository.deleteHistoryById(item.id)
                loadData()
                Timber.d("已删除位置记录: ${item.name}")
            } catch (e: Exception) {
                Timber.e(e, "删除位置记录失败")
            }
        }
    }

    private fun deleteSearchItem(item: SearchHistoryItem) {
        lifecycleScope.launch {
            try {
                searchRepository.deleteSearchHistoryById(item.id)
                loadData()
                Timber.d("已删除搜索记录: ${item.keyword}")
            } catch (e: Exception) {
                Timber.e(e, "删除搜索记录失败")
            }
        }
    }

    private fun loadData() {
        lifecycleScope.launch {
            try {
                // 显示加载指示器
                showLoading(true)
                
                Timber.d("Loading data, currentTab: $currentTab")
                
                if (currentTab == 0) {
                    // ✅ Phase 1: 通过 LocationRepository 加载位置记录
                    val items = locationRepository.getAllHistory()
                    Timber.d("Loaded ${items.size} location history items")
                    val historyItems = items.map {
                        HistoryItem(it.id, it.name, it.latitude, it.longitude)
                    }
                    
                    // 仅在适配器未设置时才切换（避免重置 RecyclerView 状态）
                    if (binding.historyList.adapter !is HistoryAdapter) {
                        binding.historyList.adapter = locationAdapter
                        binding.historyList.itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator().apply {
                            addDuration = com.mockloc.core.animation.AnimationManager.getFadeInDuration()
                            removeDuration = com.mockloc.core.animation.AnimationManager.getFadeOutDuration()
                        }
                    }
                    locationAdapter.submitList(historyItems)
                    updateEmptyState(historyItems.isEmpty(), isSearchTab = false)
                } else {
                    // ✅ Phase 1: 通过 SearchRepository 加载搜索历史
                    val items = searchRepository.getAllSearchHistory()
                    Timber.d("Loaded ${items.size} search history items")
                    val searchItems = items.map {
                        SearchHistoryItem(it.id, it.keyword, it.name, it.address, it.latitude, it.longitude)
                    }
                    
                    // 仅在适配器未设置时才切换（避免重置 RecyclerView 状态）
                    if (binding.historyList.adapter !is SearchHistoryAdapter) {
                        binding.historyList.adapter = searchAdapter
                        binding.historyList.itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator().apply {
                            addDuration = com.mockloc.core.animation.AnimationManager.getFadeInDuration()
                            removeDuration = com.mockloc.core.animation.AnimationManager.getFadeOutDuration()
                        }
                    }
                    searchAdapter.submitList(searchItems)
                    updateEmptyState(searchItems.isEmpty(), isSearchTab = true)
                }
            } catch (e: Exception) {
                Timber.e(e, "加载历史记录失败")
            } finally {
                // 隐藏加载指示器
                showLoading(false)
            }
        }
    }

    private fun showLoading(isLoading: Boolean) {
        binding.loadingProgress.visibility = if (isLoading) {
            android.view.View.VISIBLE
        } else {
            android.view.View.GONE
        }
        
        // 加载时隐藏列表和空状态
        if (isLoading) {
            binding.historyList.visibility = android.view.View.GONE
            binding.emptyStateLocation.visibility = android.view.View.GONE
            binding.emptyStateSearch.visibility = android.view.View.GONE
        }
    }

    private fun updateEmptyState(isEmpty: Boolean, isSearchTab: Boolean) {
        // 先隐藏所有状态
        binding.emptyStateLocation.visibility = android.view.View.GONE
        binding.emptyStateSearch.visibility = android.view.View.GONE
        
        if (isEmpty) {
            // 显示对应的空状态
            if (isSearchTab) {
                binding.emptyStateSearch.visibility = android.view.View.VISIBLE
            } else {
                binding.emptyStateLocation.visibility = android.view.View.VISIBLE
            }
            binding.historyList.visibility = android.view.View.GONE
        } else {
            // 显示列表
            binding.historyList.visibility = android.view.View.VISIBLE
        }
    }
}

data class HistoryItem(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double
)

data class SearchHistoryItem(
    val id: Long,
    val keyword: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double
)
