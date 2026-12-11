package app.ururu.view.list

import android.view.View
import android.view.ViewGroup
import cbfg.rvadapter.RVHolder
import cbfg.rvadapter.RVHolderFactory
import app.ururu.R
import app.ururu.bean.InstalledAppBean
import app.ururu.databinding.ItemPackageBinding



class ListAdapter : RVHolderFactory() {

    override fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any> {
        return ListVH(inflate(R.layout.item_package,parent))
    }

    class ListVH(itemView:View) :RVHolder<InstalledAppBean>(itemView){

        val binding = ItemPackageBinding.bind(itemView)
        override fun setContent(item: InstalledAppBean, isSelected: Boolean, payload: Any?) {
            binding.icon.setImageDrawable(item.icon)
            binding.name.text = item.name
            binding.packageName.text = item.packageName
            binding.installedBadge.visibility = if (item.isInstall) {
                View.VISIBLE
            } else {
                View.GONE
            }
            itemView.alpha = if (item.isInstall) 0.72f else 1f
        }
    }
}