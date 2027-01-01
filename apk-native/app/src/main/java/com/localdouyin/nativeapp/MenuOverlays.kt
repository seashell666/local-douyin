package com.localdouyin.nativeapp

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 长按菜单 / 跳转仪式 / 分享面板 —— 1:1 对齐网页版 .lp-mask/.lp-panel/.lp-group/.lp-item
 * 与 .share-sheet 的 CSS 规格（见 对齐清单-20270102.md）
 */
class MenuController(private val act: MainActivity) {

    private var menuView: View? = null
    private var ritualView: View? = null
    private var shareView: View? = null

    fun isOpen(): Boolean = menuView != null || ritualView != null || shareView != null
    fun closeMenu() { menuView?.let { act.root.removeView(it) }; menuView = null }
    fun closeRitual() { ritualView?.let { act.root.removeView(it) }; ritualView = null }
    fun closeShare() { shareView?.let { act.root.removeView(it) }; shareView = null }
    fun closeAll() { closeMenu(); closeRitual(); closeShare() }

    private fun panelBase(ctx: Context): Pair<FrameLayout, LinearLayout> {
        val mask = FrameLayout(ctx)
        mask.setBackgroundColor(0x66000000)
        mask.isClickable = true
        val panel = LinearLayout(ctx)
        panel.orientation = LinearLayout.VERTICAL
        panel.background = Ui.topRounded(0xE6262626.toInt(), ctx.dpf(18))
        panel.setPadding(ctx.dp(14), ctx.dp(6), ctx.dp(14), ctx.dp(24) + Ui.safeBottomPx)
        val handle = View(ctx)
        handle.background = Ui.gradient(0x47FFFFFF, ctx.dpf(2))
        panel.addView(handle, LinearLayout.LayoutParams(ctx.dp(38), ctx.dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = ctx.dp(6); bottomMargin = ctx.dp(14)
        })
        val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.BOTTOM
        mask.addView(panel, lp)
        return Pair(mask, panel)
    }

    private fun mount(mask: FrameLayout, panel: LinearLayout) {
        act.root.addView(mask, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        panel.translationY = act.dpf(80)
        panel.animate().translationY(0f).setDuration(380).start()
    }

    private fun newGroup(ctx: Context): LinearLayout {
        val g = LinearLayout(ctx)
        g.orientation = LinearLayout.VERTICAL
        g.background = Ui.gradient(0x0FFFFFFF, ctx.dpf(14))
        g.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = ctx.dp(14)
        }
        return g
    }

    private fun addGroupDivider(ctx: Context, g: LinearLayout) {
        val d = View(ctx)
        d.setBackgroundColor(0x14FFFFFF)
        d.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
            leftMargin = ctx.dp(56)
        }
        g.addView(d)
    }

    private fun groupItem(
        ctx: Context, g: LinearLayout, iconRes: Int, text: String,
        trailing: View? = null, sub: String? = null,
        iconTint: Int = Color.WHITE, isLast: Boolean = false, onClick: () -> Unit
    ) {
        val r = LinearLayout(ctx)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(ctx.dp(16), ctx.dp(15), ctx.dp(16), ctx.dp(15))
        r.isClickable = true
        r.setOnClickListener { onClick() }
        r.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        if (iconRes != 0) {
            val icon = ImageView(ctx)
            icon.setImageResource(iconRes)
            icon.setColorFilter(iconTint)
            r.addView(icon, LinearLayout.LayoutParams(ctx.dp(24), ctx.dp(24)).apply {
                rightMargin = ctx.dp(16)
            })
        } else {
            r.addView(View(ctx), LinearLayout.LayoutParams(ctx.dp(40), 1))
        }
        val tv = TextView(ctx)
        tv.text = text
        tv.setTextColor(Color.WHITE)
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        r.addView(tv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (sub != null) {
            val sv = TextView(ctx)
            sv.text = sub
            sv.setTextColor(0x59FFFFFF)
            sv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            sv.gravity = Gravity.END
            sv.layoutParams = LinearLayout.LayoutParams(ctx.dp(56), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = ctx.dp(8)
            }
            r.addView(sv)
        }
        if (trailing != null) r.addView(trailing)
        g.addView(r)
        if (!isLast) addGroupDivider(ctx, g)
    }

    private fun arrow(ctx: Context): ImageView = ImageView(ctx).apply {
        setImageResource(R.drawable.ic_chevron_right)
        setColorFilter(0x80FFFFFF.toInt())
        layoutParams = LinearLayout.LayoutParams(ctx.dp(15), ctx.dp(15))
    }

    private fun ritualCheck(ctx: Context, on: Boolean): FrameLayout {
        val f = FrameLayout(ctx)
        f.background = if (on) Ui.circle(Ui.PINK)
        else Ui.rounded(0x00FFFFFF, ctx.dpf(11), 0x80FFFFFF.toInt(), 2f)
        if (on) {
            val c = ImageView(ctx)
            c.setImageResource(R.drawable.ic_check)
            c.setColorFilter(Color.WHITE)
            f.addView(c, FrameLayout.LayoutParams(ctx.dp(13), ctx.dp(13), Gravity.CENTER))
        }
        f.layoutParams = LinearLayout.LayoutParams(ctx.dp(22), ctx.dp(22)).apply { leftMargin = ctx.dp(8) }
        return f
    }

    fun showLongPress(item: FeedItem, page: FeedPageView) {
        closeMenu()
        val ctx = act
        val (mask, panel) = panelBase(ctx)
        mask.setOnClickListener { closeMenu() }

        val g1 = newGroup(ctx)
        groupItem(ctx, g1, R.drawable.lp_download, "下载视频") {
            closeMenu(); act.menuDownload(item, page)
        }
        val superActive = item.id > 0 && Prefs.hasFeedback(item.id, "super_like")
        groupItem(ctx, g1, R.drawable.lp_heart, "超级喜欢",
            iconTint = if (superActive) Ui.PURPLE else Color.WHITE) {
            act.menuFeedback("super_like", item, page)
        }
        val puzzleActive = item.id > 0 && Prefs.hasFeedback(item.id, "puzzle")
        groupItem(ctx, g1, R.drawable.lp_puzzle, "迷惑视频", isLast = true,
            iconTint = if (puzzleActive) Ui.GREEN else Color.WHITE) {
            act.menuFeedback("puzzle", item, page)
        }
        panel.addView(g1)

        val g2 = newGroup(ctx)
        val muteSw = MiniSwitch(ctx, Prefs.get("dy_default_mute", "0") != "1")
        muteSw.setOnClickListener {
            val on = !muteSw.checked
            muteSw.setChecked(on)
            act.onSettingChanged("dy_default_mute", if (on) "0" else "1")
        }
        groupItem(ctx, g2, R.drawable.lp_mute, "开启时默认不静音", muteSw) { muteSw.performClick() }

        val autoSw = MiniSwitch(ctx, Prefs.get("dy_default_autoplay", "1") == "1")
        autoSw.setOnClickListener {
            val on = !autoSw.checked
            autoSw.setChecked(on)
            act.onSettingChanged("dy_default_autoplay", if (on) "1" else "0")
        }
        groupItem(ctx, g2, R.drawable.lp_bolt, "启动时默认自动连播", autoSw) { autoSw.performClick() }

        val placeholderSw = MiniSwitch(ctx, false)
        groupItem(ctx, g2, R.drawable.lp_info, "功能待开发", placeholderSw) { placeholderSw.performClick() }

        val ritualNow = Prefs.get("dy_jump_ritual", "s3")
        val ritualSw = MiniSwitch(ctx, ritualNow != "s1")
        ritualSw.setOnClickListener {
            val on = !ritualSw.checked
            ritualSw.setChecked(on)
            val last = Prefs.get("dy_jump_ritual_last", "s3").let { if (it == "s1") "s3" else it }
            act.onSettingChanged("dy_jump_ritual", if (on) last else "s1")
            act.onRitualChanged()
        }
        groupItem(ctx, g2, R.drawable.lp_ritual, "跳转仪式", ritualSw) { showRitual() }

        val cleanSw = MiniSwitch(ctx, Prefs.get("dy_default_clean", "0") == "1")
        cleanSw.setOnClickListener {
            val on = !cleanSw.checked
            cleanSw.setChecked(on)
            act.onSettingChanged("dy_default_clean", if (on) "1" else "0")
        }
        groupItem(ctx, g2, R.drawable.lp_screen, "开启时默认清屏播放", cleanSw) { cleanSw.performClick() }

        val niActive = item.id > 0 && Prefs.hasFeedback(item.id, "not_interested")
        groupItem(ctx, g2, R.drawable.lp_broken_heart, "不感兴趣", trailing = arrow(ctx), isLast = true,
            iconTint = if (niActive) Ui.PINK else Color.WHITE) {
            act.menuFeedback("not_interested", item, page)
        }
        panel.addView(g2)

        val g3 = newGroup(ctx)
        (g3.layoutParams as LinearLayout.LayoutParams).bottomMargin = 0
        val secretActive = item.id > 0 && Prefs.hasFeedback(item.id, "secret_like")
        groupItem(ctx, g3, R.drawable.lp_secret, "偷偷喜欢", trailing = arrow(ctx), isLast = true,
            iconTint = if (secretActive) Ui.YELLOW else Color.WHITE) {
            act.menuFeedback("secret_like", item, page)
        }
        panel.addView(g3)

        mount(mask, panel)
        menuView = mask
    }

    fun showRitual() {
        closeRitual()
        closeMenu()
        val ctx = act
        val current = Prefs.get("dy_jump_ritual", "s3")
        val customOn = Prefs.get("dy_jump_ritual_custom", "off") == "on"
        val (mask, panel) = panelBase(ctx)
        mask.setOnClickListener { closeRitual() }

        val g1 = newGroup(ctx)
        val schemes = listOf(
            Triple("s1", "方案一 · 无动画直切", "兴趣迷惑"),
            Triple("s2", "方案二 · 0.7s 直接了当", "偷偷喜欢"),
            Triple("s3", "方案三 · 0.7s 粘稠柔和", "超级喜欢")
        )
        val icons = listOf(R.drawable.lp_line, R.drawable.lp_wave, R.drawable.lp_wave2)
        schemes.forEachIndexed { i, (key, title, sub) ->
            groupItem(ctx, g1, icons[i], title, trailing = ritualCheck(ctx, current == key),
                sub = sub, isLast = i == schemes.size - 1) {
                closeRitual(); closeMenu(); act.onRitualSelected(key)
            }
        }
        panel.addView(g1)

        val g2 = newGroup(ctx)
        (g2.layoutParams as LinearLayout.LayoutParams).bottomMargin = 0
        val customSw = MiniSwitch(ctx, customOn)
        customSw.setOnClickListener {
            val on = !customSw.checked
            customSw.setChecked(on)
            act.onSettingChanged("dy_jump_ritual_custom", if (on) "on" else "off")
        }
        groupItem(ctx, g2, 0, "各自专用自定义", customSw, isLast = true) { customSw.performClick() }
        panel.addView(g2)

        mount(mask, panel)
        ritualView = mask
    }

    fun showShare(item: FeedItem) {
        closeShare()
        val ctx = act
        val mask = FrameLayout(ctx)
        mask.setBackgroundColor(0x80000000.toInt())
        mask.isClickable = true
        mask.setOnClickListener { closeShare() }

        val panel = LinearLayout(ctx)
        panel.orientation = LinearLayout.VERTICAL
        panel.background = Ui.topRounded(Color.WHITE, ctx.dpf(16))
        panel.setPadding(0, ctx.dp(12), 0, ctx.dp(12) + Ui.safeBottomPx)

        val title = TextView(ctx)
        title.text = "分享到"
        title.setTextColor(0xFF999999.toLong().toInt())
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        title.gravity = Gravity.CENTER
        panel.addView(title, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = ctx.dp(12)
        })

        panel.addView(shareRow(ctx, R.drawable.dy_copylink, "复制链接") {
            closeShare(); act.shareCopyLink(item)
        })
        panel.addView(shareRow(ctx, R.drawable.ic_secret, "跳转到散人同好") {
            closeShare(); act.shareGoPeer(item)
        })
        panel.addView(shareRow(ctx, R.drawable.dy_copypassword, "复制口令") {
            closeShare(); act.shareCopyPassword(item)
        })

        val sep = View(ctx)
        sep.setBackgroundColor(0xFFF5F5F5.toLong().toInt())
        panel.addView(sep, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(8)))

        val cancel = TextView(ctx)
        cancel.text = "取消"
        cancel.setTextColor(0xFF999999.toLong().toInt())
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        cancel.gravity = Gravity.CENTER
        cancel.isClickable = true
        cancel.setOnClickListener { closeShare() }
        panel.addView(cancel, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ctx.dp(48)))

        val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.BOTTOM
        mask.addView(panel, lp)
        act.root.addView(mask, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        shareView = mask
    }

    private fun shareRow(ctx: Context, iconRes: Int, label: String, onClick: () -> Unit): LinearLayout {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(ctx.dp(20), ctx.dp(14), ctx.dp(20), ctx.dp(14))
        row.isClickable = true
        row.setOnClickListener { onClick() }
        val icon = ImageView(ctx)
        icon.setImageResource(iconRes)
        icon.scaleType = ImageView.ScaleType.FIT_CENTER
        if (iconRes == R.drawable.ic_secret) icon.setColorFilter(0xFF333333.toLong().toInt())
        row.addView(icon, LinearLayout.LayoutParams(ctx.dp(30), ctx.dp(30)).apply {
            rightMargin = ctx.dp(14)
        })
        val tv = TextView(ctx)
        tv.text = label
        tv.setTextColor(0xFF161823.toLong().toInt())
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        row.addView(tv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        return row
    }

    class MiniSwitch(ctx: Context, checked: Boolean) : FrameLayout(ctx) {
        private val track = View(ctx)
        private val dot = View(ctx)
        var checked: Boolean = checked
            private set

        init {
            layoutParams = LayoutParams(ctx.dp(52), ctx.dp(30))
            addView(track, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            dot.background = Ui.circle(Color.WHITE)
            addView(dot, LayoutParams(ctx.dp(26), ctx.dp(26)).apply {
                gravity = Gravity.CENTER_VERTICAL; leftMargin = ctx.dp(2)
            })
            isClickable = true
            applyState(false)
        }

        fun setChecked(v: Boolean) { checked = v; applyState(true) }

        private fun applyState(animate: Boolean) {
            val ctx = context
            track.background = Ui.gradient(if (checked) Ui.PINK else 0x38FFFFFF, ctx.dpf(15))
            val target = if (checked) ctx.dpf(22) else 0f
            if (animate) dot.animate().translationX(target).setDuration(200).start() else dot.translationX = target
        }
    }
}
