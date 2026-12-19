package com.mockloc.ui.favorite

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.mockloc.data.db.FavoriteLocation
import com.mockloc.data.repository.FavoriteRepository
import com.mockloc.R
import com.mockloc.databinding.ActivityFavoriteBinding
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.get
import timber.log.Timber

/**
 * 收藏页面
 */
class FavoriteActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFavoriteBinding
    private lateinit var adapter: FavoriteAdapter

    // ✅ Phase 1: Repository 替代直接 DAO 访问
    private val favoriteRepository: FavoriteRepository = get(FavoriteRepository::class.java)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFavoriteBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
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
        Timber.d("FavoriteActivity configuration changed: isNight=$isNight")
        
        // ✅ 关键修复1：重新创建 Adapter，确保 ViewHolder 使用新的 themedContext
        recreateAdapter()
        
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
        
        // 5. 更新空状态视图的颜色和图标 tint
        val textSecondaryColor = resources.getColor(com.mockloc.R.color.text_secondary, theme)
        val textHintColor = resources.getColor(com.mockloc.R.color.text_hint, theme)
        
        for (i in 0 until binding.emptyState.childCount) {
            val child = binding.emptyState.getChildAt(i)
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
        
        Timber.d("FavoriteActivity: all elements updated for theme change")
    }
    
    /**
     * ✅ 重新创建 Adapter，确保新的 ViewHolder 使用最新的 themedContext
     */
    private fun recreateAdapter() {
        val currentItems = adapter.currentList.toList()
        val layoutManager = binding.favoriteList.layoutManager as? LinearLayoutManager
        val scrollPosition = layoutManager?.findFirstVisibleItemPosition() ?: 0
        
        adapter = FavoriteAdapter(
            onItemClick = { item ->
                Timber.d("Favorite item clicked: ${item.name}")
                val resultIntent = android.content.Intent().apply {
                    putExtra("latitude", item.latitude)
                    putExtra("longitude", item.longitude)
                    putExtra("name", item.name)
                }
                setResult(RESULT_OK, resultIntent)
                finish()
            },
            onDeleteClick = { item ->
                showDeleteDialog(item)
            }
        )
        
        binding.favoriteList.adapter = adapter
        adapter.submitList(currentItems) {
            if (scrollPosition > 0) {
                binding.favoriteList.scrollToPosition(scrollPosition)
            }
        }
        
        Timber.d("Adapter recreated with new context, scrollPos=$scrollPosition")
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupRecyclerView() {
        adapter = FavoriteAdapter(
            onItemClick = { item ->
                Timber.d("Favorite item clicked: ${item.name}")
                val resultIntent = android.content.Intent().apply {
                    putExtra("latitude", item.latitude)
                    putExtra("longitude", item.longitude)
                    putExtra("name", item.name)
                }
                setResult(RESULT_OK, resultIntent)
                finish()
            },
            onDeleteClick = { item ->
                showDeleteDialog(item)
            }
        )
        
        binding.favoriteList.apply {
            layoutManager = LinearLayoutManager(this@FavoriteActivity)
            adapter = this@FavoriteActivity.adapter
            
            // 添加淡入淡出动画
            itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator().apply {
                addDuration = com.mockloc.core.animation.AnimationManager.getFadeInDuration()
                removeDuration = com.mockloc.core.animation.AnimationManager.getFadeOutDuration()
            }
            
            // 添加分隔线（可选，因为已经有 CardView 间距）
            // val divider = androidx.recyclerview.widget.DividerItemDecoration(
            //     this@FavoriteActivity,
            //     androidx.recyclerview.widget.DividerItemDecoration.VERTICAL
            // )
            // addItemDecoration(divider)
        }
    }

    private fun showDeleteDialog(item: FavoriteItem) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.favorite_delete_title))
            .setMessage(getString(R.string.favorite_delete_message, item.name))
            .setPositiveButton(getString(R.string.action_delete)) { _, _ ->
                deleteItem(item)
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun deleteItem(item: FavoriteItem) {
        lifecycleScope.launch {
            try {
                favoriteRepository.deleteById(item.id)
                loadData()
                Timber.d("已删除: ${item.name}")
            } catch (e: Exception) {
                Timber.e(e, "删除失败")
            }
        }
    }

    private fun loadData() {
        lifecycleScope.launch {
            try {
                // ✅ 显示加载指示器
                showLoading(true)
                
                // ✅ Phase 1: 通过 FavoriteRepository 加载
                val items = favoriteRepository.getAllFavorites()
                
                val favoriteItems = items.map {
                    FavoriteItem(it.id, it.name, it.latitude, it.longitude)
                }
                
                adapter.submitList(favoriteItems)
                updateEmptyState(favoriteItems.isEmpty())
            } catch (e: Exception) {
                Timber.e(e, "加载收藏失败")
            } finally {
                // ✅ 隐藏加载指示器
                showLoading(false)
            }
        }
    }

    /**
     * ✅ 显示/隐藏加载状态
     */
    private fun showLoading(isLoading: Boolean) {
        binding.loadingProgress.visibility = if (isLoading) {
            android.view.View.VISIBLE
        } else {
            android.view.View.GONE
        }
    }

    private fun updateEmptyState(isEmpty: Boolean) {
        binding.emptyState.visibility = if (isEmpty) {
            android.view.View.VISIBLE
        } else {
            android.view.View.GONE
        }
    }
}

data class FavoriteItem(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double
)
