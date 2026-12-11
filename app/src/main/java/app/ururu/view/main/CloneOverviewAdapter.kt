package app.ururu.view.main

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import app.ururu.R
import app.ururu.bean.AppInfo
import app.ururu.databinding.ItemOverviewAppBinding
import app.ururu.databinding.ItemOverviewSpaceBinding

internal sealed interface OverviewRow {
    val userId: Int

    data class Space(
        override val userId: Int,
        val name: String,
        val count: Int
    ) : OverviewRow

    data class App(
        override val userId: Int,
        val app: AppInfo
    ) : OverviewRow
}

internal class CloneOverviewAdapter(
    private val openSpace: (Int) -> Unit,
    private val launchApp: (OverviewRow.App) -> Unit,
    private val manageApp: (View, OverviewRow.App) -> Unit
) : ListAdapter<OverviewRow, RecyclerView.ViewHolder>(RowDiff) {
    override fun getItemViewType(position: Int): Int = when (requireNotNull(getItem(position))) {
        is OverviewRow.Space -> R.layout.item_overview_space
        is OverviewRow.App -> R.layout.item_overview_app
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == R.layout.item_overview_space) {
            SpaceHolder(ItemOverviewSpaceBinding.inflate(inflater, parent, false))
        } else {
            AppHolder(ItemOverviewAppBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = requireNotNull(getItem(position))) {
            is OverviewRow.Space -> (holder as SpaceHolder).bind(item, position == 0)
            is OverviewRow.App -> (holder as AppHolder).bind(item)
        }
    }

    private inner class SpaceHolder(private val binding: ItemOverviewSpaceBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(space: OverviewRow.Space, isFirst: Boolean) = with(binding) {
            val params = root.layoutParams as? ViewGroup.MarginLayoutParams
            if (params != null) {
                val density = root.resources.displayMetrics.density
                val topPx = ((if (isFirst) 4 else 16) * density).toInt()
                if (params.topMargin != topPx) {
                    params.topMargin = topPx
                    root.layoutParams = params
                }
            }
            spaceTitle.text = space.name
            spaceCount.text = root.context.getString(R.string.clone_total, space.count)
            spaceLink.setOnClickListener { openSpace(space.userId) }
        }
    }

    private inner class AppHolder(private val binding: ItemOverviewAppBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(row: OverviewRow.App) = with(binding) {
            appName.text = row.app.name
            packageName.text = row.app.packageName
            if (row.app.icon != null) {
                appIcon.setImageDrawable(row.app.icon)
            } else {
                appIcon.setImageResource(R.mipmap.ic_launcher)
            }
            root.setOnClickListener { launchApp(row) }
            appOptions.setOnClickListener { anchor -> manageApp(anchor, row) }
            root.setOnLongClickListener {
                manageApp(appOptions, row)
                true
            }
        }
    }

    private object RowDiff : DiffUtil.ItemCallback<OverviewRow>() {
        override fun areItemsTheSame(old: OverviewRow, new: OverviewRow): Boolean = when {
            old is OverviewRow.Space && new is OverviewRow.Space -> old.userId == new.userId
            old is OverviewRow.App && new is OverviewRow.App ->
                old.userId == new.userId && old.app.packageName == new.app.packageName
            else -> false
        }

        override fun areContentsTheSame(old: OverviewRow, new: OverviewRow): Boolean = old == new
    }
}
