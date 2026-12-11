package app.ururu.view.gms

import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import cbfg.rvadapter.RVHolder
import cbfg.rvadapter.RVHolderFactory
import app.ururu.R
import app.ururu.bean.GmsBean
import app.ururu.databinding.ItemGmsBinding


class GmsAdapter(
    private val onWipeClicked: (GmsBean) -> Unit,
) : RVHolderFactory() {

    override fun createViewHolder(parent: ViewGroup?, viewType: Int, item: Any): RVHolder<out Any> {
        return GmsVH(inflate(R.layout.item_gms, parent), onWipeClicked)
    }


    class GmsVH(
        itemView: View,
        private val onWipeClicked: (GmsBean) -> Unit,
    ) : RVHolder<GmsBean>(itemView) {

        private val binding = ItemGmsBinding.bind(itemView)
        override fun setContent(item: GmsBean, isSelected: Boolean, payload: Any?) {
            binding.tvTitle.text = item.userName
            val statusRes = when {
                item.isInstalledGms -> R.string.gms_status_installed
                item.hasGmsTraces -> R.string.gms_status_traces
                else -> R.string.gms_status_not_installed
            }
            binding.tvStatus.setText(statusRes)
            binding.checkbox.setOnCheckedChangeListener(null)
            binding.checkbox.isChecked = item.isInstalledGms
            binding.btnWipe.isVisible = item.hasGmsTraces
            binding.btnWipe.setOnClickListener {
                onWipeClicked(item)
            }
            binding.checkbox.setOnClickListener {
                binding.root.performClick()
            }
        }
    }
}