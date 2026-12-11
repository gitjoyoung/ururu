package app.ururu.view.main

import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import app.ururu.view.apps.AppsFragment

class ViewPagerAdapter(activity: AppCompatActivity) : FragmentStateAdapter(activity) {
    private var spaceIds: List<Int> = emptyList()

    fun replaceSpaces(ids: List<Int>) {
        spaceIds = ids
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = spaceIds.size

    override fun getItemId(position: Int): Long = spaceIds[position].toLong()

    override fun containsItem(itemId: Long): Boolean = spaceIds.any { it.toLong() == itemId }

    override fun createFragment(position: Int): Fragment = AppsFragment.newInstance(spaceIds[position])
}
