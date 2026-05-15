package com.securevault.app.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.securevault.app.databinding.ItemAppCardBinding
import com.securevault.app.model.VaultedApp

class VaultAdapter(
    private val onClick: (VaultedApp) -> Unit,
    private val onLongClick: (VaultedApp) -> Unit
) : ListAdapter<VaultedApp, VaultAdapter.VH>(DiffCB()) {

    inner class VH(val binding: ItemAppCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemAppCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val app = getItem(position)
        with(holder.binding) {
            tvAppName.text = app.name.ifEmpty { "Unknown App" }
            tvAppSize.text = "%.1f MB".format(app.sizeBytes / 1048576.0)
            tvSource.text = try {
                android.net.Uri.parse(app.sourceUrl).host ?: "local"
            } catch (e: Exception) { "local" }

            root.setOnClickListener { onClick(app) }
            root.setOnLongClickListener { onLongClick(app); true }

            // Subtle press animation
            root.isClickable = true
            root.isFocusable = true
        }
    }

    class DiffCB : DiffUtil.ItemCallback<VaultedApp>() {
        override fun areItemsTheSame(a: VaultedApp, b: VaultedApp) = a.id == b.id
        override fun areContentsTheSame(a: VaultedApp, b: VaultedApp) = a == b
    }
}
