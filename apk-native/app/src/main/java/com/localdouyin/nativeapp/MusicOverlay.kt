package com.localdouyin.nativeapp

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions

class MusicOverlay(context: Context) : FrameLayout(context) {

    private val bg: ImageView = ImageView(context)
    private val disc: ImageView = ImageView(context)
    private val titleTv: TextView = TextView(context)
    private val subTv: TextView = TextView(context)
    private val collectBtn: TextView = TextView(context)
    private val gridAdapter = GridAdapter()
    private var discAnim: ObjectAnimator? = null
    private val emptyTv: TextView = TextView(context)
    private var item: FeedItem? = null
    var onHidden: (() -> Unit)? = null

    init {
        visibility = View.GONE
        setBackgroundColor(Color.WHITE)
        isClickable = true

        val scroll = ScrollView(context)
        scroll.setBackgroundColor(Color.WHITE)
        val content = LinearLayout(context)
        content.orientation = LinearLayout.VERTICAL
        scroll.addView(content, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val top = FrameLayout(context)
        bg.scaleType = ImageView.ScaleType.CENTER_CROP
        bg.alpha = 0.35f
        top.addView(bg, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val tint = View(context)
        tint.setBackgroundColor(0x33FFFFFF)
        top.addView(tint, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val topBar = LinearLayout(context)
        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.setPadding(context.dp(10), context.dp(12), context.dp(10), 0)
        val back = TextView(context)
        back.text = "‹"
        back.setTextColor(0xFF111111.toLong().toInt())
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
        back.gravity = Gravity.CENTER
        back.setOnClickListener { hide() }
        topBar.addView(back, LinearLayout.LayoutParams(context.dp(44), context.dp(44)))
        val sp = View(context)
        topBar.addView(sp, LinearLayout.LayoutParams(0, 1, 1f))
        val share = TextView(context)
        share.text = "↗"
        share.setTextColor(0xFF111111.toLong().toInt())
        share.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        share.gravity = Gravity.CENTER
        topBar.addView(share, LinearLayout.LayoutParams(context.dp(44), context.dp(44)))
        top.addView(topBar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.TOP })

        val hero = LinearLayout(context)
        hero.orientation = LinearLayout.VERTICAL
        hero.gravity = Gravity.CENTER_HORIZONTAL
        hero.setPadding(0, context.dp(60), 0, context.dp(24))
        val discWrap = FrameLayout(context)
        disc.scaleType = ImageView.ScaleType.CENTER_CROP
        disc.background = Ui.gradient(0xFF222222.toInt(), context.dpf(90))
        disc.clipToOutline = true
        discWrap.addView(disc, LayoutParams(context.dp(180), context.dp(180)))
        hero.addView(discWrap, LinearLayout.LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        titleTv.setTextColor(0xFF111111.toLong().toInt())
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        titleTv.typeface = android.graphics.Typeface.DEFAULT_BOLD
        titleTv.gravity = Gravity.CENTER
        titleTv.maxLines = 2
        val tLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        tLp.topMargin = context.dp(20); tLp.leftMargin = context.dp(24); tLp.rightMargin = context.dp(24)
        hero.addView(titleTv, tLp)
        subTv.setTextColor(0xFF666666.toLong().toInt())
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        subTv.gravity = Gravity.CENTER
        val sLp = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        sLp.topMargin = context.dp(6)
        hero.addView(subTv, sLp)
        collectBtn.text = "☆ 收藏"
        collectBtn.setTextColor(0xFFFA2C55.toLong().toInt())
        collectBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        collectBtn.gravity = Gravity.CENTER
        collectBtn.background = Ui.rounded(Color.WHITE, context.dpf(18), 0xFFFA2C55.toLong().toInt(), 1f)
        collectBtn.setPadding(context.dp(22), context.dp(8), context.dp(22), context.dp(8))
        collectBtn.setOnClickListener { toggleCollect() }
        val cLp = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        cLp.topMargin = context.dp(14)
        hero.addView(collectBtn, cLp)
        top.addView(hero, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL })
        content.addView(top, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(440)))

        val section = TextView(context)
        section.text = "使用该音乐的视频"
        section.setTextColor(0xFF111111.toLong().toInt())
        section.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        section.typeface = android.graphics.Typeface.DEFAULT_BOLD
        section.setPadding(context.dp(16), context.dp(10), context.dp(16), context.dp(8))
        content.addView(section)

        gridAdapter.onClick = { pos -> onClickRelated?.invoke(gridAdapter.items[pos]) }
        val grid = RecyclerView(context)
        grid.layoutManager = GridLayoutManager(context, 3)
        grid.adapter = gridAdapter
        grid.isNestedScrollingEnabled = false
        content.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        emptyTv.text = "暂无相关视频"
        emptyTv.setTextColor(0xFF999999.toLong().toInt())
        emptyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        emptyTv.gravity = Gravity.CENTER
        emptyTv.setPadding(0, context.dp(30), 0, context.dp(30))
        emptyTv.visibility = View.GONE
        content.addView(emptyTv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    var onClickRelated: ((FeedItem) -> Unit)? = null

    fun show(it: FeedItem, related: List<FeedItem>) {
        item = it
        titleTv.text = it.musicTitle.ifEmpty { it.title.ifEmpty { "(未知音乐)" } }
        subTv.text = "@" + (it.musicAuthor.ifEmpty { it.author.ifEmpty { "未知作者" } })
        val cover = firstNonEmpty(it.musicCover, it.coverUrl, it.avatarUrl)
        loadImg(cover)
        updateCollect()
        gridAdapter.items.clear()
        gridAdapter.items.addAll(related.take(12))
        gridAdapter.notifyDataSetChanged()
        emptyTv.visibility = if (related.isEmpty()) View.VISIBLE else View.GONE
        visibility = View.VISIBLE
        startDisc()
    }

    fun hide() {
        visibility = View.GONE
        discAnim?.pause()
        onHidden?.invoke()
    }

    fun handleBack(): Boolean {
        if (visibility == View.VISIBLE) { hide(); return true }
        return false
    }

    private fun updateCollect() {
        val v = item ?: return
        val on = v.id > 0 && Prefs.isCollected(v.id)
        collectBtn.text = if (on) "★ 已收藏" else "☆ 收藏"
    }

    private fun toggleCollect() {
        val v = item ?: return
        if (v.id <= 0) { Ui.toast(context, "无法收藏该内容"); return }
        val on = !Prefs.isCollected(v.id)
        Prefs.setCollected(v.id, on)
        if (on) Api.reportBehavior(v.id, "collect", 0.0) else Api.reportBehavior(v.id, "uncollect", 0.0)
        updateCollect()
        Ui.toast(context, if (on) "已收藏" else "已取消收藏")
    }

    private fun startDisc() {
        if (discAnim == null) {
            discAnim = ObjectAnimator.ofFloat(disc, "rotation", 0f, 360f).apply {
                duration = 12000; repeatCount = ObjectAnimator.INFINITE; interpolator = LinearInterpolator()
            }
        }
        if (discAnim?.isStarted != true) discAnim?.start() else discAnim?.resume()
    }

    private fun loadImg(path: String) {
        val url = Api.abs(path)
        if (url.isEmpty()) { disc.setImageDrawable(ColorDrawable(0xFF222222.toInt())); return }
        val opts = RequestOptions().circleCrop()
        Glide.with(disc).load(url).apply(opts).placeholder(ColorDrawable(0xFF222222.toInt()))
            .error(ColorDrawable(0xFF222222.toInt())).into(disc)
        Glide.with(bg).load(url).placeholder(ColorDrawable(0xFFDDDDDD.toInt()))
            .error(ColorDrawable(0xFFDDDDDD.toInt())).into(bg)
    }

    private fun firstNonEmpty(vararg ss: String): String {
        for (s in ss) if (s.isNotBlank()) return s
        return ""
    }

    inner class GridAdapter : RecyclerView.Adapter<GridAdapter.VH>() {
        val items = ArrayList<FeedItem>()
        var onClick: ((Int) -> Unit)? = null

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val cover: ImageView = v.findViewWithTag("c")!!
            val title: TextView = v.findViewWithTag("t")!!
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val w = ctx.resources.displayMetrics.widthPixels / 3
            val tile = FrameLayout(ctx)
            tile.layoutParams = RecyclerView.LayoutParams(w, (w * 1.35f).toInt())
            tile.setBackgroundColor(0xFFEFEFEF.toInt())
            val iv = ImageView(ctx)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.tag = "c"
            tile.addView(iv, FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            val t = TextView(ctx)
            t.tag = "t"
            t.setTextColor(Color.WHITE)
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            t.maxLines = 2
            t.setPadding(ctx.dp(6), ctx.dp(4), ctx.dp(6), ctx.dp(6))
            t.setBackgroundColor(0x66000000)
            t.visibility = View.GONE
            tile.addView(t, FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.BOTTOM })
            return VH(tile)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.itemView.setOnClickListener { val p = holder.bindingAdapterPosition; if (p != RecyclerView.NO_POSITION) onClick?.invoke(p) }
            val v = items[position]
            holder.title.visibility = View.GONE
            holder.cover.setImageDrawable(null)
            // 优先打包的真实封面（网页版外链已过期），失败再试 107 可用资源，最后渐变块+标题
            NativeCover.load(holder.cover, v.awemeId) {
                val url = Api.abs(firstNonEmpty(v.musicCover, v.coverUrl, v.avatarUrl))
                if (url.isEmpty()) {
                    holder.cover.setImageDrawable(ColorDrawable(0xFFD9D9DF.toInt()))
                    holder.title.text = v.title.ifEmpty { "作品" }
                    holder.title.visibility = View.VISIBLE
                } else {
                    Glide.with(holder.cover).load(url)
                        .placeholder(ColorDrawable(0xFFD9D9DF.toInt()))
                        .error(ColorDrawable(0xFFD9D9DF.toInt()))
                        .into(holder.cover)
                }
                holder.title.text = v.title.ifEmpty { "作品" }
                holder.title.visibility = View.VISIBLE
            }
        }

        override fun getItemCount(): Int = items.size
    }
}
