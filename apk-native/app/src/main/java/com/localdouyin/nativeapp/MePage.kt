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
import kotlinx.coroutines.launch

class MePage(context: Context) : FrameLayout(context) {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val gridAdapter = GridAdapter()
    private var loading = false
    private var loaded = false

    val posts = ArrayList<FeedItem>()

    var onOpenWork: ((Int) -> Unit)? = null

    init {
        setBackgroundColor(Color.WHITE)
        val scroll = ScrollView(context)
        scroll.setBackgroundColor(Color.WHITE)
        val content = LinearLayout(context)
        content.orientation = LinearLayout.VERTICAL
        scroll.addView(content, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // ── 顶部背景区 ──
        val header = LinearLayout(context)
        header.orientation = LinearLayout.VERTICAL
        header.setBackgroundColor(0xFF7A3B34.toInt())
        header.setPadding(context.dp(16), context.dp(12), context.dp(16), context.dp(18))

        val topRow = LinearLayout(context)
        topRow.orientation = LinearLayout.HORIZONTAL
        topRow.gravity = Gravity.CENTER_VERTICAL
        val addFriend = TextView(context)
        addFriend.text = "＋ 添加好友"
        addFriend.setTextColor(Color.WHITE)
        addFriend.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        topRow.addView(addFriend)
        val sp = View(context); topRow.addView(sp, LinearLayout.LayoutParams(0, 1, 1f))
        for (s in listOf("⌕", "＋", "🎁", "☰")) {
            val tv = TextView(context)
            tv.text = s
            tv.setTextColor(Color.WHITE)
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            tv.gravity = Gravity.CENTER
            topRow.addView(tv, LinearLayout.LayoutParams(context.dp(34), context.dp(34)))
        }
        header.addView(topRow)

        val profileRow = LinearLayout(context)
        profileRow.orientation = LinearLayout.HORIZONTAL
        profileRow.gravity = Gravity.CENTER_VERTICAL
        profileRow.setPadding(0, context.dp(18), 0, 0)
        val avatarWrap = FrameLayout(context)
        val avatar = ImageView(context)
        avatar.scaleType = ImageView.ScaleType.CENTER_CROP
        avatar.background = Ui.gradient(0xFF555555.toInt(), context.dpf(38))
        avatar.tag = "meAvatar"
        avatar.clipToOutline = true
        avatarWrap.addView(avatar, LayoutParams(context.dp(76), context.dp(76)))
        val plus = TextView(context)
        plus.text = "+"
        plus.setTextColor(Color.WHITE)
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        plus.gravity = Gravity.CENTER
        plus.background = Ui.gradient(0xFF333333.toInt(), context.dpf(10))
        avatarWrap.addView(plus, LayoutParams(context.dp(20), context.dp(20)).apply {
            gravity = Gravity.BOTTOM or Gravity.END
        })
        profileRow.addView(avatarWrap)
        val nameCol = LinearLayout(context)
        nameCol.orientation = LinearLayout.VERTICAL
        val nameTv = TextView(context)
        nameTv.text = "主角只看精彩瞬间"
        nameTv.setTextColor(Color.WHITE)
        nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        nameTv.typeface = android.graphics.Typeface.DEFAULT_BOLD
        nameCol.addView(nameTv)
        val dyId = TextView(context)
        dyId.text = "抖音号：shellhappyhappyhappy  ⧉"
        dyId.setTextColor(0xFFE8E0DE.toLong().toInt())
        dyId.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        val dLp = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        dLp.topMargin = context.dp(5)
        nameCol.addView(dyId, dLp)
        val aiTv = TextView(context)
        aiTv.text = "创建 AI 形象  ›"
        aiTv.setTextColor(0xFFF0E2E0.toLong().toInt())
        aiTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        val aiLp = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        aiLp.topMargin = context.dp(5)
        nameCol.addView(aiTv, aiLp)
        val ncLp = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        ncLp.leftMargin = context.dp(14)
        profileRow.addView(nameCol, ncLp)
        header.addView(profileRow)
        content.addView(header, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // ── 白色内容区 ──
        val body = LinearLayout(context)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(context.dp(16), context.dp(14), context.dp(16), context.dp(86))

        val stats = LinearLayout(context)
        stats.orientation = LinearLayout.HORIZONTAL
        stats.gravity = Gravity.CENTER_VERTICAL
        stats.addView(stat("1.4万", "获赞"))
        stats.addView(stat("25", "互关"))
        stats.addView(stat("133", "关注"))
        stats.addView(stat("877", "粉丝"))
        val edit = TextView(context)
        edit.text = "编辑主页"
        edit.setTextColor(0xFF333333.toLong().toInt())
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        edit.gravity = Gravity.CENTER
        edit.background = Ui.gradient(0xFFF2F2F2.toLong().toInt(), context.dpf(6))
        stats.addView(edit, LinearLayout.LayoutParams(context.dp(76), context.dp(34)))
        body.addView(stats)

        val bio = TextView(context)
        bio.text = "day12\n没有天赋，只有重复\n他的目光如磐石般坚硬，他的心中只剩下坚持\n日更主角高光时刻 | 只看最美好的精彩瞬间"
        bio.setTextColor(0xFF333333.toLong().toInt())
        bio.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        bio.setLineSpacing(context.dpf(3), 1f)
        val bioLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        bioLp.topMargin = context.dp(14)
        body.addView(bio, bioLp)

        val tags = TextView(context)
        tags.text = "17岁    ＋ 添加性别等标签"
        tags.setTextColor(0xFF777777.toLong().toInt())
        tags.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        val tagLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        tagLp.topMargin = context.dp(8)
        body.addView(tags, tagLp)

        val features = TextView(context)
        features.text = "我的音乐    观看历史    常访问的人    稍后再看    全部功能"
        features.setTextColor(0xFF161823.toLong().toInt())
        features.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        features.gravity = Gravity.CENTER
        features.setPadding(0, context.dp(12), 0, context.dp(12))
        body.addView(features)

        val tabs = LinearLayout(context)
        tabs.orientation = LinearLayout.HORIZONTAL
        for ((i, t) in listOf("作品 ▾", "日常", "推荐", "收藏", "喜欢").withIndex()) {
            val tv = TextView(context)
            tv.text = t
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            tv.gravity = Gravity.CENTER
            tv.setTextColor(if (i == 0) 0xFF111111.toLong().toInt() else 0xFF888888.toLong().toInt())
            if (i == 0) tv.typeface = android.graphics.Typeface.DEFAULT_BOLD
            tabs.addView(tv, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        }
        body.addView(tabs, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, context.dp(40)))

        val privateBar = LinearLayout(context)
        privateBar.orientation = LinearLayout.HORIZONTAL
        privateBar.gravity = Gravity.CENTER_VERTICAL
        privateBar.background = Ui.gradient(0xFFF7F7F7.toLong().toInt(), context.dpf(6))
        privateBar.setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10))
        val pt = TextView(context)
        pt.text = "🔒 私密作品"
        pt.setTextColor(0xFF333333.toLong().toInt())
        pt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        privateBar.addView(pt, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val pc = TextView(context)
        pc.text = "87 ›"
        pc.setTextColor(0xFF888888.toLong().toInt())
        pc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        privateBar.addView(pc)
        body.addView(privateBar, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        gridAdapter.onClick = { pos -> onOpenWork?.invoke(pos) }
        val grid = RecyclerView(context)
        grid.layoutManager = GridLayoutManager(context, 3)
        grid.adapter = gridAdapter
        grid.isNestedScrollingEnabled = false
        val gLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        gLp.topMargin = context.dp(2)
        body.addView(grid, gLp)

        content.addView(body, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun stat(num: String, label: String): LinearLayout {
        val col = LinearLayout(context)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        val n = TextView(context)
        n.text = num
        n.setTextColor(0xFF111111.toLong().toInt())
        n.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        n.typeface = android.graphics.Typeface.DEFAULT_BOLD
        col.addView(n)
        val l = TextView(context)
        l.text = label
        l.setTextColor(0xFF888888.toLong().toInt())
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        col.addView(l)
        val lp = LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        col.layoutParams = lp
        return col
    }

    fun loadIfNeeded() {
        if (loaded || loading) return
        loading = true
        scope.launch {
            try {
                val list = Api.fetchMyPosts()
                posts.clear(); posts.addAll(list)
                gridAdapter.notifyDataSetChanged()
                loaded = true
                val av = findViewWithTag<ImageView>("meAvatar")
                if (av != null && list.isNotEmpty() && list[0].avatarUrl.isNotEmpty()) {
                    Glide.with(av).load(Api.abs(list[0].avatarUrl)).apply(RequestOptions().circleCrop()).into(av)
                }
            } catch (e: Exception) {
                Ui.toast(context, "我的作品加载失败")
            } finally {
                loading = false
            }
        }
    }

    inner class GridAdapter : RecyclerView.Adapter<GridAdapter.VH>() {
        var onClick: ((Int) -> Unit)? = null

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val cover: ImageView = v.findViewWithTag("cover")!!
            val like: TextView = v.findViewWithTag("like")!!
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val w = ctx.resources.displayMetrics.widthPixels / 3
            val h = (w * 1.35f).toInt()
            val tile = FrameLayout(ctx)
            tile.layoutParams = RecyclerView.LayoutParams(w, h)
            tile.setBackgroundColor(0xFFF0F0F0.toInt())
            val cover = ImageView(ctx)
            cover.scaleType = ImageView.ScaleType.CENTER_CROP
            cover.tag = "cover"
            tile.addView(cover, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            val like = TextView(ctx)
            like.tag = "like"
            like.setTextColor(Color.WHITE)
            like.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            like.setShadowLayer(context.dpf(2), 0f, 0f, 0xCC000000.toInt())
            like.setPadding(ctx.dp(4), ctx.dp(2), ctx.dp(4), ctx.dp(3))
            tile.addView(like, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.START
            })
            return VH(tile)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.itemView.setOnClickListener { val p = holder.bindingAdapterPosition; if (p != RecyclerView.NO_POSITION) onClick?.invoke(p) }
            val it = posts[position]
            val url = Api.abs(it.coverUrl)
            if (url.isNotEmpty()) {
                Glide.with(holder.cover).load(url)
                    .placeholder(ColorDrawable(0xFFE8E8E8.toInt()))
                    .error(ColorDrawable(0xFFE8E8E8.toInt()))
                    .into(holder.cover)
            } else {
                holder.cover.setImageDrawable(ColorDrawable(0xFFE0E0E0.toInt()))
            }
            holder.like.text = if (it.likeCount > 0) "♥ " + Ui.fmtNum(it.likeCount) else ""
        }

        override fun getItemCount(): Int = posts.size
    }
}
