package com.mockloc.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.mockloc.databinding.ItemSearchHistoryBinding

/**
 * 搜索历史适配器
 */
class SearchHistoryAdapter(
    private val onItemClick: (SearchHistoryItem) -> Unit,
    private val onDeleteClick: (SearchHistoryItem) -> Unit
) : ListAdapter<SearchHistoryItem, SearchHistoryAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSearchHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), onItemClick, onDeleteClick)
    }

    class ViewHolder(private val binding: ItemSearchHistoryBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(
            item: SearchHistoryItem,
            onItemClick: (SearchHistoryItem) -> Unit,
            onDeleteClick: (SearchHistoryItem) -> Unit
        ) {
            val resources = binding.root.context.resources
            val theme = binding.root.context.theme

            // ✅ 更新 MaterialCardView 背景色（不会自动跟随主题）
            val surfaceVariantColor = resources.getColor(com.mockloc.R.color.glass_surface, theme)
            binding.root.setCardBackgroundColor(surfaceVariantColor)
            binding.root.strokeWidth = 1
            binding.root.setStrokeColor(resources.getColor(com.mockloc.R.color.glass_border, theme))
            
            // ✅ 更新图标背景色
            val primaryColor = resources.getColor(com.mockloc.R.color.primary, theme)
            (binding.root.getChildAt(0) as? com.google.android.material.card.MaterialCardView)?.setCardBackgroundColor(primaryColor)

            binding.keywordText.text = item.keyword
            binding.keywordText.setTextColor(resources.getColor(com.mockloc.R.color.text_primary, theme))
            binding.nameText.text = item.name
            binding.nameText.setTextColor(resources.getColor(com.mockloc.R.color.text_hint, theme))
            
            // ✅ 更新删除按钮 tint 颜色
            val errorColor = resources.getColor(com.mockloc.R.color.error, theme)
            binding.deleteBtn.setColorFilter(errorColor)

            binding.root.setOnClickListener {
                onItemClick(item)
            }

            binding.deleteBtn.setOnClickListener {
                onDeleteClick(item)
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<SearchHistoryItem>() {
        override fun areItemsTheSame(oldItem: SearchHistoryItem, newItem: SearchHistoryItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: SearchHistoryItem, newItem: SearchHistoryItem): Boolean {
            return oldItem == newItem
        }
    }
}
