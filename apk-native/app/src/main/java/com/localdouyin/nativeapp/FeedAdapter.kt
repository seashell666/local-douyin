package com.localdouyin.nativeapp

import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

class FeedAdapter(private val host: FeedHost) : RecyclerView.Adapter<FeedAdapter.VH>() {

    val items = ArrayList<FeedItem>()

    class VH(val page: FeedPageView) : RecyclerView.ViewHolder(page)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val page = FeedPageView(parent.context, host)
        page.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        return VH(page)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.page.bind(items[position], position)
    }

    override fun getItemCount(): Int = items.size

    override fun onViewRecycled(holder: VH) {
        super.onViewRecycled(holder)
        holder.page.release()
    }
}
