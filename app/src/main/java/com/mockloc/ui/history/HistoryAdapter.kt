package com.mockloc.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.mockloc.R
import com.mockloc.databinding.ItemHistoryBinding

/**
 * 历史记录适配器
 */
class HistoryAdapter(
    private val onItemClick: (HistoryItem) -> Unit,
    private val onDeleteClick: (HistoryItem) -> Unit
) : ListAdapter<HistoryItem, HistoryAdapter.ViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), onItemClick, onDeleteClick)
    }

    class ViewHolder(
        private val binding: ItemHistoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: HistoryItem, onClick: (HistoryItem) -> Unit, onDelete: (HistoryItem) -> Unit) {
            // ✅ 关键修复：每次绑定时都从最新的 resources 和 theme 获取颜色
            // 确保主题切换后颜色正确更新
            val resources = binding.root.context.resources
            val theme = binding.root.context.theme
            
            // ✅ 更新 MaterialCardView 背景色（不会自动跟随主题）
            val surfaceVariantColor = resources.getColor(R.color.glass_surface, theme)
            binding.root.setCardBackgroundColor(surfaceVariantColor)
            binding.root.strokeWidth = 1
            binding.root.setStrokeColor(resources.getColor(R.color.glass_border, theme))
            
            // ✅ 更新图标背景色
            val primaryColor = resources.getColor(R.color.primary, theme)
            (binding.root.getChildAt(0) as? com.google.android.material.card.MaterialCardView)?.setCardBackgroundColor(primaryColor)
            
            binding.nameText.text = item.name
            binding.nameText.setTextColor(resources.getColor(R.color.text_primary, theme))
            
            // ✅ 优化：根据经纬度正负自动添加方向标识
            val latDir = if (item.latitude >= 0) "N" else "S"
            val lngDir = if (item.longitude >= 0) "E" else "W"
            binding.coordsText.text = String.format(
                "%.4f°%s, %.4f°%s",
                Math.abs(item.latitude),
                latDir,
                Math.abs(item.longitude),
                lngDir
            )
            binding.coordsText.setTextColor(resources.getColor(R.color.text_hint, theme))
            
            // ✅ 更新删除按钮 tint 颜色
            val errorColor = resources.getColor(R.color.error, theme)
            binding.deleteBtn.setColorFilter(errorColor)
            
            binding.root.setOnClickListener {
                onClick(item)
            }
            
            binding.deleteBtn.setOnClickListener {
                onDelete(item)
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<HistoryItem>() {
        override fun areItemsTheSame(oldItem: HistoryItem, newItem: HistoryItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: HistoryItem, newItem: HistoryItem): Boolean {
            return oldItem == newItem
        }
    }
}
