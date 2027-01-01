package com.localdouyin.nativeapp

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ProfileOverlay(context: Context) : FrameLayout(context) {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val headerBg = ImageView(context)
    private val backBtn = TextView(context)
    private val refreshBtn = TextView(context)
    private val avatarIv = ImageView(context)
    private val nameTv = TextView(context)
    private val idTv = TextView(context)
    private val favNum = TextView(context)
    private val followingNum = TextView(context)
    private val followerNum = TextView(context)
    private val bioTv = TextView(context)
    private val ipTv = TextView(context)
    private val followBtn = TextView(context)
    private val worksTab = TextView(context)
    private val likesTab = TextView(context)
    private val collectTab = TextView(context)
    private val loadingTv = TextView(context)
    private val emptyTv = TextView(context)
    private val grid: RecyclerView = RecyclerView(context)
    private val gridAdapter = GridAdapter()

    private var secUid: String = ""
    private var isFollowing = false
    private var currentVideos: List<FeedItem> = emptyList()

    init {
        visibility = View.GONE
        setBackgroundColor(Color.WHITE)
        isClickable = true

        val scroll = ScrollView(context)
        scroll.isFillViewport = true
        scroll.setBackgroundColor(Color.WHITE)
        val content = LinearLayout(context)
        content.orientation = LinearLayout.VERTICAL
        scroll.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // ── 头部 ──
        val header = FrameLayout(context)
        headerBg.scaleType = ImageView.ScaleType.CENTER_CROP
        headerBg.setBackgroundColor(0xFF333333.toInt())
        header.addView(headerBg, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val scrim = View(context)
        scrim.setBackgroundColor(0x66000000)
        header.addView(scrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val topBar = LinearLayout(context)
        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.setPadding(context.dp(8), context.dp(10), context.dp(8), 0)
        backBtn.text = "‹"
        backBtn.setTextColor(Color.WHITE)
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
        backBtn.gravity = Gravity.CENTER
        backBtn.setOnClickListener { hide() }
        topBar.addView(backBtn, LinearLayout.LayoutParams(context.dp(44), context.dp(44)))
        val spacer = View(context)
        topBar.addView(spacer, LinearLayout.LayoutParams(0, context.dp(1), 1f))
        refreshBtn.text = "↻"
        refreshBtn.setTextColor(Color.WHITE)
        refreshBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        refreshBtn.gravity = Gravity.CENTER
        refreshBtn.setOnClickListener { if (secUid.isNotEmpty()) load(secUid) }
        topBar.addView(refreshBtn, LinearLayout.LayoutParams(context.dp(44), context.dp(44)))
        val moreBtn = TextView(context)
        moreBtn.text = "⋯"
        moreBtn.setTextColor(Color.WHITE)
        moreBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        moreBtn.gravity = Gravity.CENTER
        topBar.addView(moreBtn, LinearLayout.LayoutParams(context.dp(44), context.dp(44)))
        val topLp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        topLp.gravity = Gravity.TOP
        header.addView(topBar, topLp)

        val infoRow = LinearLayout(context)
        infoRow.orientation = LinearLayout.HORIZONTAL
        infoRow.gravity = Gravity.CENTER_VERTICAL
        infoRow.setPadding(context.dp(16), 0, context.dp(16), context.dp(14))
        avatarIv.scaleType = ImageView.ScaleType.CENTER_CROP
        avatarIv.background = Ui.gradient(0xFF666666.toInt(), context.dpf(32))
        avatarIv.clipToOutline = true
        infoRow.addView(avatarIv, LinearLayout.LayoutParams(context.dp(64), context.dp(64)))
        val nameCol = LinearLayout(context)
        nameCol.orientation = LinearLayout.VERTICAL
        nameTv.setTextColor(Color.WHITE)
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        nameTv.typeface = android.graphics.Typeface.DEFAULT_BOLD
        nameCol.addView(nameTv)
        idTv.setTextColor(0xFFDDDDDD.toLong().toInt())
        idTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        val idLp = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        idLp.topMargin = context.dp(4)
        nameCol.addView(idTv, idLp)
        val ncLp = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        ncLp.leftMargin = context.dp(12)
        infoRow.addView(nameCol, ncLp)
        val irLp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        irLp.gravity = Gravity.BOTTOM
        header.addView(infoRow, irLp)

        content.addView(header, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, context.dp(240)))

        // ── 白色内容区 ──
        val body = LinearLayout(context)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(context.dp(16), context.dp(14), context.dp(16), context.dp(24))

        val stats = LinearLayout(context)
        stats.orientation = LinearLayout.HORIZONTAL
        stats.gravity = Gravity.CENTER_HORIZONTAL
        stats.addView(statCol(favNum, "获赞"), LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        stats.addView(statCol(followingNum, "关注"), LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        stats.addView(statCol(followerNum, "粉丝"), LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        body.addView(stats)

        bioTv.setTextColor(0xFF333333.toLong().toInt())
        bioTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        bioTv.setLineSpacing(context.dpf(3), 1f)
        val bioLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        bioLp.topMargin = context.dp(12)
        body.addView(bioTv, bioLp)

        ipTv.setTextColor(0xFF999999.toLong().toInt())
        ipTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        val ipLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        ipLp.topMargin = context.dp(6)
        body.addView(ipTv, ipLp)

        followBtn.text = "+ 关注"
        followBtn.setTextColor(Color.WHITE)
        followBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        followBtn.gravity = Gravity.CENTER
        followBtn.background = Ui.gradient(Ui.PINK, context.dpf(8))
        followBtn.isClickable = true
        followBtn.setOnClickListener { toggleFollow() }
        val fbLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, context.dp(44))
        fbLp.topMargin = context.dp(14)
        body.addView(followBtn, fbLp)

        val tabs = LinearLayout(context)
        tabs.orientation = LinearLayout.HORIZONTAL
        tabs.gravity = Gravity.CENTER_VERTICAL
        worksTab.text = "作品 0"; worksTab.setTextColor(0xFF111111.toLong().toInt()); worksTab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        worksTab.typeface = android.graphics.Typeface.DEFAULT_BOLD
        worksTab.setOnClickListener { selectTab(0) }
        tabs.addView(worksTab, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        likesTab.text = "喜欢"; likesTab.setTextColor(0xFF888888.toLong().toInt()); likesTab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        likesTab.setOnClickListener { selectTab(1) }
        tabs.addView(likesTab, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        collectTab.text = "收藏"; collectTab.setTextColor(0xFF888888.toLong().toInt()); collectTab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        collectTab.setOnClickListener { selectTab(2) }
        tabs.addView(collectTab, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        tabs.setOnClickListener { /* 仅展示作品，喜欢/收藏暂无 */ }
        val tabLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        tabLp.topMargin = context.dp(18)
        body.addView(tabs, tabLp)

        loadingTv.text = "加载中…"
        loadingTv.setTextColor(0xFF999999.toLong().toInt())
        loadingTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        loadingTv.gravity = Gravity.CENTER
        val ldLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        ldLp.topMargin = context.dp(16)
        body.addView(loadingTv, ldLp)

        emptyTv.text = "暂无作品"
        emptyTv.setTextColor(0xFF999999.toLong().toInt())
        emptyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        emptyTv.gravity = Gravity.CENTER
        emptyTv.visibility = View.GONE
        val emLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        emLp.topMargin = context.dp(20)
        body.addView(emptyTv, emLp)

        grid.layoutManager = GridLayoutManager(context, 3)
        grid.adapter = gridAdapter
        grid.isNestedScrollingEnabled = false
        grid.setPadding(0, context.dp(10), 0, 0)
        grid.clipToPadding = false
        body.addView(grid, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        content.addView(body, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        backBtn.setOnClickListener { hide() }
    }

    private fun statCol(num: TextView, label: String): LinearLayout {
        val col = LinearLayout(context)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        num.setTextColor(0xFF111111.toLong().toInt())
        num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        num.typeface = android.graphics.Typeface.DEFAULT_BOLD
        num.text = "0"
        col.addView(num)
        val l = TextView(context)
        l.text = label
        l.setTextColor(0xFF888888.toLong().toInt())
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        col.addView(l)
        return col
    }

    private var activeTab = 0
    private fun selectTab(idx: Int) {
        activeTab = idx
        val tabs = listOf(worksTab, likesTab, collectTab)
        tabs.forEachIndexed { i, tv ->
            tv.setTextColor(if (i == idx) 0xFF161823.toLong().toInt() else 0xFF999999.toLong().toInt())
            tv.typeface = if (i == idx) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }
        val data = when (idx) {
            1 -> NativeData.likedOf(secUid)
            2 -> NativeData.collectedOf(secUid)
            else -> currentVideos.ifEmpty { NativeData.byAuthor(secUid) }
        }
        gridAdapter.items.clear()
        gridAdapter.items.addAll(data)
        gridAdapter.notifyDataSetChanged()
        emptyTv.visibility = if (data.isEmpty()) View.VISIBLE else View.GONE
        if (data.isEmpty()) emptyTv.text = when (idx) {
            1 -> "暂无喜欢的内容"; 2 -> "暂无收藏的内容"; else -> "暂无作品"
        }
    }

    fun show(secUid: String, fallbackName: String, fallbackAvatar: String) {
        this.secUid = secUid
        visibility = View.VISIBLE
        nameTv.text = fallbackName.ifEmpty { "博主" }
        idTv.text = ""
        bioTv.text = ""
        ipTv.text = ""
        favNum.text = "0"; followingNum.text = "0"; followerNum.text = "0"
        gridAdapter.items.clear(); gridAdapter.notifyDataSetChanged()
        loadingTv.text = "加载中…"; loadingTv.visibility = View.VISIBLE
        emptyTv.visibility = View.GONE
        loadImg(avatarIv, fallbackAvatar, true)
        loadImg(headerBg, fallbackAvatar, false)
        applyLocalStats()
        load(secUid)
    }

    /** 107 authors 表统计多为 0；用打包全库数据推导，避免主页显示「0 获赞 0 关注 0 粉丝」 */
    private fun applyLocalStats() {
        val local = NativeData.byAuthor(secUid)
        if (local.isEmpty()) return
        val likes = local.sumOf { it.likeCount }
        favNum.text = Ui.fmtNumWan(likes)
        worksTab.text = "作品 ${local.size}"
        val first = local.first()
        NativeCover.load(headerBg, first.awemeId) {
            if (first.musicCover.isNotEmpty()) loadImg(headerBg, first.musicCover, false)
        }
    }

    fun hide() {
        visibility = View.GONE
    }

    fun isVisibleNow(): Boolean = visibility == View.VISIBLE

    fun handleBack(): Boolean {
        if (visibility == View.VISIBLE) { hide(); return true }
        return false
    }

    fun onDestroy() { scope.cancel() }

    private fun load(secUid: String) {
        loadingTv.visibility = View.VISIBLE
        loadingTv.text = "加载中…"
        emptyTv.visibility = View.GONE
        scope.launch {
            try {
                val a = Api.fetchAuthor(secUid)
                nameTv.text = a.nickname.ifEmpty { nameTv.text.toString() }
                idTv.text = if (a.uniqueId.isNotEmpty()) "抖音号：${a.uniqueId}" else ""
                bioTv.text = a.signature
                ipTv.text = if (a.ipLocation.isNotEmpty()) "IP：${a.ipLocation}" else ""
                if (a.totalFavorited > 0) favNum.text = Ui.fmtNumWan(a.totalFavorited)
                if (a.followingCount > 0) followingNum.text = Ui.fmtNumWan(a.followingCount)
                if (a.followerCount > 0) followerNum.text = Ui.fmtNumWan(a.followerCount)
                if (a.avatarUrl.isNotEmpty()) loadImg(avatarIv, a.avatarUrl, true)
                if (a.coverUrl.isNotEmpty()) loadImg(headerBg, a.coverUrl, false)
                isFollowing = a.isFollowing || Prefs.isFollowing(secUid)
                Prefs.setFollowing(secUid, isFollowing)
                updateFollowBtn()
            } catch (e: Exception) {
                // 作者资料拉取失败时用本地兜底，不阻断作品加载
            }
            try {
                val vids = Api.fetchAuthorVideos(secUid).toMutableList()
                // 合并打包全库中该作者的作品，补齐服务端只返回部分作品的情况
                for (x in NativeData.byAuthor(secUid)) if (vids.none { it.id == x.id }) vids.add(x)
                currentVideos = vids
                worksTab.text = "作品 ${vids.size}"
                gridAdapter.items.clear(); gridAdapter.items.addAll(vids); gridAdapter.notifyDataSetChanged()
                loadingTv.visibility = View.GONE
                emptyTv.visibility = if (vids.isEmpty()) View.VISIBLE else View.GONE
            } catch (e: Exception) {
                loadingTv.text = "加载失败，点 ↻ 重试"
            }
        }
    }

    private fun toggleFollow() {
        if (secUid.isEmpty()) return
        val old = isFollowing
        isFollowing = !old
        Prefs.setFollowing(secUid, isFollowing)
        updateFollowBtn()
        scope.launch {
            val res = Api.toggleFollow(secUid)
            if (res != null) {
                isFollowing = res
                Prefs.setFollowing(secUid, res)
                updateFollowBtn()
            } else {
                isFollowing = old
                Prefs.setFollowing(secUid, old)
                updateFollowBtn()
                Ui.toast(context, "操作失败，请检查网络")
            }
        }
    }

    private fun updateFollowBtn() {
        if (isFollowing) {
            followBtn.text = "已关注"
            followBtn.background = Ui.gradient(0xFFEEEEEE.toLong().toInt(), context.dpf(8))
            followBtn.setTextColor(0xFF666666.toLong().toInt())
        } else {
            followBtn.text = "+ 关注"
            followBtn.background = Ui.gradient(Ui.PINK, context.dpf(8))
            followBtn.setTextColor(Color.WHITE)
        }
    }

    private fun loadImg(iv: ImageView, path: String?, circle: Boolean) {
        val url = Api.abs(path)
        if (url.isEmpty()) {
            iv.setImageDrawable(ColorDrawable(0xFF444444.toInt()))
            return
        }
        var rb = Glide.with(iv).load(url)
            .placeholder(ColorDrawable(0xFF444444.toInt()))
            .error(ColorDrawable(0xFF444444.toInt()))
        if (circle) rb = rb.apply(RequestOptions().circleCrop())
        rb.into(iv)
    }

    inner class GridAdapter : RecyclerView.Adapter<GridAdapter.VH>() {
        val items = ArrayList<FeedItem>()

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val cover: ImageView = v.findViewWithTag("cover")
            val title: TextView = v.findViewWithTag("title")
            val play: ImageView = v.findViewWithTag("play")
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val w = parent.width / 3
            val ctx = parent.context
            val tile = FrameLayout(ctx)
            tile.layoutParams = RecyclerView.LayoutParams(w, (w * 1.4f).toInt())
            tile.setBackgroundColor(0xFF1B1B1B.toInt())
            val cover = ImageView(ctx)
            cover.scaleType = ImageView.ScaleType.CENTER_CROP
            cover.tag = "cover"
            tile.addView(cover, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            val play = ImageView(ctx)
            play.setImageResource(R.drawable.ic_play)
            play.setColorFilter(0xCCFFFFFF.toInt())
            play.tag = "play"
            tile.addView(play, FrameLayout.LayoutParams(ctx.dp(28), ctx.dp(28)).apply { gravity = Gravity.CENTER })
            val title = TextView(ctx)
            title.tag = "title"
            title.setTextColor(0xCCFFFFFF.toInt())
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            title.maxLines = 2
            title.setPadding(ctx.dp(4), ctx.dp(4), ctx.dp(4), ctx.dp(4))
            tile.addView(title, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM
            })
            return VH(tile)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val it = items[position]
            holder.cover.visibility = View.VISIBLE
            holder.play.visibility = View.GONE
            holder.cover.setImageDrawable(null)
            NativeCover.load(holder.cover, it.awemeId) {
                // 打包封面缺失时退回 107 本地资源，再退回黑底+标题（与网页版九宫格一致）
                if (it.coverUrl.isNotEmpty()) {
                    Glide.with(holder.cover).load(Api.abs(it.coverUrl))
                        .placeholder(ColorDrawable(0xFF1B1B1B.toInt()))
                        .error(ColorDrawable(0xFF1B1B1B.toInt()))
                        .into(holder.cover)
                } else {
                    holder.cover.visibility = View.GONE
                    holder.play.visibility = View.VISIBLE
                }
                holder.title.visibility = View.VISIBLE
                holder.title.text = it.title.ifEmpty { "作品" }
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
