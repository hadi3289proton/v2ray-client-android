package com.v2rayconnect.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.v2rayconnect.app.R
import com.v2rayconnect.app.data.Profile
import com.v2rayconnect.app.databinding.ItemServerBinding

class ServerAdapter(
    private val onSelect: (Profile) -> Unit,
    private val onPing: (Int, Profile) -> Unit,
    private val onEdit: (Profile) -> Unit,
    private val onDelete: (Profile) -> Unit,
    private val onShare: (Profile) -> Unit
) : RecyclerView.Adapter<ServerAdapter.VH>() {

    val items = mutableListOf<Profile>()
    var selectedId: String = ""

    fun submit(list: List<Profile>, selected: String) {
        items.clear()
        items.addAll(list)
        selectedId = selected
        notifyDataSetChanged()
    }

    fun updateItem(position: Int, profile: Profile) {
        items[position] = profile
        notifyItemChanged(position)
    }

    fun updateSelection(selected: String) {
        selectedId = selected
        notifyDataSetChanged()
    }

    class VH(val binding: ItemServerBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemServerBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = items[position]
        val b = holder.binding

        b.tvName.text = p.name.ifBlank { p.address.ifBlank { "..." } }
        b.tvSubtitle.text = p.subtitle()

        val ctx = b.root.context
        when {
            p.testResultMs < 0 -> b.tvPing.text = ""
            p.testResultMs == 0 -> {
                b.tvPing.text = ctx.getString(R.string.ping_failed)
                b.tvPing.setTextColor(ctx.getColor(R.color.ping_fail))
            }
            else -> {
                b.tvPing.text = ctx.getString(R.string.ping_ms, p.testResultMs)
                b.tvPing.setTextColor(
                    if (p.testResultMs < 300) ctx.getColor(R.color.ping_good)
                    else ctx.getColor(R.color.ping_warn)
                )
            }
        }

        b.ivSelected.visibility =
            if (p.id == selectedId) android.view.View.VISIBLE else android.view.View.GONE

        b.root.strokeColor =
            if (p.id == selectedId) ctx.getColor(R.color.primary) else ctx.getColor(R.color.card_stroke)
        b.root.strokeWidth =
            if (p.id == selectedId) ctx.resources.displayMetrics.density.toInt() * 2 else 1

        b.root.setOnClickListener { onSelect(p) }
        b.ibPing.setOnClickListener { onPing(holder.bindingAdapterPosition, p) }
        b.ibEdit.setOnClickListener { onEdit(p) }
        b.ibDelete.setOnClickListener { onDelete(p) }
        b.ibShare.setOnClickListener { onShare(p) }
    }
}
