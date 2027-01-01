package com.localdouyin.nativeapp

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.os.Environment
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.animation.TimeInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

class MainActivity : AppCompatActivity(), FeedHost {

    lateinit var root: FrameLayout
    private lateinit var tabBar: LinearLayout
    private var tabBarTopLine: View? = null
    private lateinit var homePager: ViewPager2
    private lateinit var myPager: ViewPager2
    private lateinit var myPlayerOverlay: FrameLayout
    private lateinit var myCountTv: TextView
    private lateinit var mePage: MePage
    private lateinit var friendsPage: FrameLayout
    private lateinit var messagesPage: FrameLayout
    private lateinit var profileOverlay: ProfileOverlay
    private lateinit var musicOverlay: MusicOverlay
    private lateinit var commentsOverlay: CommentsOverlay
    private lateinit var iconPicker: IconPickerOverlay
    private lateinit var menu: MenuController

    // 首页 2s 长按加朋友 / 我的播放器边缘横滑退出（P-58）
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var twoSecFired = false
    private var edgeTracking = false
    private val twoSecRunnable = Runnable { fireHomeTwoSecondLongPress() }

    private val homeAdapter = FeedAdapter(this)
    private val myAdapter = FeedAdapter(this)
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var tab = "home"
    private var homeCurrent = -1
    private var homeHasMore = true
    private var homeLoading = false
    private var homeLoaded = false
    private var pendingAdvance = false
    private var pendingScheme = "s3"

    private var myCurrent = -1
    private var myPlayerOpen = false

    // 顶部/底部 tab 控件
    private var tabHome: TextView? = null
    private var tabFriends: TextView? = null
    private var tabPlus: FrameLayout? = null
    private var tabCaret: TextView? = null
    private var tabMessages: TextView? = null
    private var tabMe: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        Api.init()
        NativeData.init(this)
        NativeData.fetchRemoteConfig(scope)
        Ui.safeBottomPx = navBarHeight()
        warmVibrator()

        // 全屏沉浸：内容延伸到挖孔/状态栏区域，消除顶部黑边
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        root = FrameLayout(this)
        root.setBackgroundColor(Color.BLACK)
        setContentView(root)

        // 1) 首页 feed
        homePager = ViewPager2(this).apply {
            orientation = ViewPager2.ORIENTATION_VERTICAL
            offscreenPageLimit = 1
            adapter = homeAdapter
            setBackgroundColor(Color.BLACK)
        }
        root.addView(homePager, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // 2) 我 / 朋友 / 消息页（页面级，位于 tabbar 之下）
        mePage = MePage(this)
        mePage.visibility = View.GONE
        mePage.onOpenWork = { idx -> openMyPlayer(idx) }
        root.addView(mePage, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        friendsPage = buildFriendsPage()
        friendsPage.visibility = View.GONE
        root.addView(friendsPage, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        messagesPage = buildMessagesPage()
        messagesPage.visibility = View.GONE
        root.addView(messagesPage, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // 3) 底部导航
        buildTabBar()
        root.addView(tabBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM).apply {
            height = dp(56) + navBarHeight()
        })
        tabBarTopLine = View(this).apply { setBackgroundColor(0x14FFFFFF) }
        root.addView(tabBarTopLine, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 1, Gravity.BOTTOM).apply {
            bottomMargin = dp(56) + navBarHeight()
        })

        // 4) 我的作品全屏播放器
        myPlayerOverlay = buildMyPlayerOverlay()
        myPlayerOverlay.visibility = View.GONE
        root.addView(myPlayerOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // 5) 顶部全屏浮层：博主主页 / 音乐页
        profileOverlay = ProfileOverlay(this)
        root.addView(profileOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        musicOverlay = MusicOverlay(this)
        musicOverlay.onClickRelated = { item ->
            val idx = homeAdapter.items.indexOfFirst { it.id == item.id }
            musicOverlay.hide()
            if (idx >= 0) {
                musicOverlay.visibility = View.GONE
                homePager.setCurrentItem(idx, false)
            }
        }
        root.addView(musicOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        commentsOverlay = CommentsOverlay(this)
        root.addView(commentsOverlay, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        iconPicker = IconPickerOverlay(this)
        iconPicker.visibility = View.GONE
        root.addView(iconPicker, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setMeTabIcon(Prefs.get("icon_slot", "0").let { s ->
            val i = s.toIntOrNull() ?: 0
            if (i == 0) null else Prefs.get("icon_path_$i", "").ifEmpty { null }
        })

        showSplash()
        menu = MenuController(this)

        // 首页分页回调
        homePager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val prev = homeCurrent
                homeCurrent = position
                if (prev >= 0 && prev != position) pageAt(homePager, prev)?.deactivate()
                activateHomeAt(position)
                maybeLoadMore(position)
            }
        })

        // 我的播放器分页回调
        myPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                if (!myPlayerOpen) return
                val prev = myCurrent
                myCurrent = position
                if (prev >= 0 && prev != position) pageAt(myPager, prev)?.deactivate()
                activateMyAt(position)
                myCountTv.text = "浏览 ${position + 1}"
            }
        })

        // 初始数据 + 服务器设置（switchTab 同 tab 会 return，这里显式初始化样式）
        updateTabStyle()
        applyRuntimeSettings()
        switchTab("home")
        loadMoreHome(true)
        scope.launch {
            val map = Api.fetchSettings()
            if (map.isNotEmpty()) {
                for (k in SETTING_KEYS) {
                    map[k]?.let { Prefs.set(k, it) }
                }
                applyRuntimeSettings()
            }
        }
    }

    private val SETTING_KEYS = listOf(
        "dy_default_mute", "dy_default_autoplay", "dy_default_clean",
        "dy_jump_ritual", "dy_jump_ritual_custom"
    )

    private fun navBarHeight(): Int {
        val resId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else 0
    }

    // ───────────────────────── Tab 栏 ─────────────────────────

    private fun buildTabBar() {
        tabBar = LinearLayout(this)
        tabBar.orientation = LinearLayout.HORIZONTAL
        tabBar.gravity = Gravity.CENTER_VERTICAL
        tabBar.setPadding(0, 0, 0, navBarHeight())

        fun slot(view: View): FrameLayout {
            val wrap = FrameLayout(this)
            wrap.addView(view, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER))
            tabBar.addView(wrap, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
            return wrap
        }

        val home = TextView(this)
        val homeWrap = LinearLayout(this)
        homeWrap.orientation = LinearLayout.HORIZONTAL
        homeWrap.gravity = Gravity.CENTER_VERTICAL
        home.text = "首页"
        home.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        home.gravity = Gravity.CENTER
        home.setOnClickListener { switchTab("home") }
        tabHome = home
        homeWrap.addView(home)
        val caret = TextView(this)
        caret.text = "⌄"
        caret.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        caret.setTextColor(Color.WHITE)
        homeWrap.addView(caret, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(3); topMargin = dp(-3)
        })
        tabCaret = caret
        slot(homeWrap)

        val friends = TextView(this)
        friends.text = "朋友"
        friends.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        friends.gravity = Gravity.CENTER
        friends.setOnClickListener { switchTab("friends") }
        tabFriends = friends
        slot(friends)

        val plus = FrameLayout(this)
        plus.background = Ui.gradient(Color.WHITE, dpf(8))
        val vBar = View(this); vBar.setBackgroundColor(0xFF000000.toInt())
        plus.addView(vBar, FrameLayout.LayoutParams(dp(4), dp(26), Gravity.CENTER))
        val hBar = View(this); hBar.setBackgroundColor(0xFF000000.toInt())
        plus.addView(hBar, FrameLayout.LayoutParams(dp(26), dp(4), Gravity.CENTER))
        plus.setOnClickListener { confirmClearData() }
        tabPlus = plus
        val pw = FrameLayout(this)
        pw.addView(plus, FrameLayout.LayoutParams(dp(48), dp(34), Gravity.CENTER))
        slot(pw)

        val msgWrap = LinearLayout(this)
        msgWrap.orientation = LinearLayout.HORIZONTAL
        msgWrap.gravity = Gravity.CENTER_VERTICAL
        val messages = TextView(this)
        messages.text = "消息"
        messages.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        messages.gravity = Gravity.CENTER
        messages.setOnClickListener { switchTab("messages") }
        tabMessages = messages
        msgWrap.addView(messages)
        val badge = TextView(this)
        badge.text = "99+"
        badge.setTextColor(Color.WHITE)
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        badge.gravity = Gravity.CENTER
        badge.setPadding(dp(3), 0, dp(3), dp(1))
        badge.background = Ui.gradient(Ui.PINK, dpf(7))
        msgWrap.addView(badge, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = dp(1); topMargin = dp(2)
        })
        slot(msgWrap)

        val me = TextView(this)
        me.text = "我"
        me.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        me.gravity = Gravity.CENTER
        me.setOnClickListener { switchTab("me") }
        // 长按「我」tab 450ms → 自定义图标弹窗（网页版 iconPickerModal）
        me.setOnLongClickListener {
            NativeHaptics.play(300)
            iconPicker.show()
            true
        }
        tabMe = me
        slot(me)
    }

    private fun updateTabStyle() {
        val dark = tab == "home"
        tabBar.setBackgroundColor(if (dark) 0xF0000000.toInt() else Color.WHITE)
        tabBarTopLine?.setBackgroundColor(if (dark) 0x14FFFFFF else 0x14000000)
        fun paint(tv: TextView?, key: String) {
            val selected = tab == key
            val color = if (dark) {
                if (selected) Color.WHITE else 0x8CFFFFFF.toInt()   // rgba(255,255,255,.55)
            } else {
                if (selected) 0xFF000000.toInt() else 0x80000000.toInt() // rgba(0,0,0,.5)
            }
            tv?.setTextColor(color)
            tv?.typeface = if (selected) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        }
        paint(tabHome, "home")
        paint(tabFriends, "friends")
        paint(tabMessages, "messages")
        paint(tabMe, "me")
        tabCaret?.setTextColor(if (dark) Color.WHITE else 0xFF000000.toInt())
        // 加号：任何页面都是白底黑十字（网页版 .tab.plus 全局覆盖）
        tabPlus?.background = Ui.gradient(Color.WHITE, dpf(8))
    }

    private fun switchTab(t: String) {
        if (tab == t) return
        val prev = tab
        if (prev == "home") {
            pageAt(homePager, homeCurrent)?.deactivate()
        }
        tab = t
        homePager.visibility = if (t == "home") View.VISIBLE else View.GONE
        mePage.visibility = if (t == "me") View.VISIBLE else View.GONE
        friendsPage.visibility = if (t == "friends") View.VISIBLE else View.GONE
        messagesPage.visibility = if (t == "messages") View.VISIBLE else View.GONE
        if (t == "me") mePage.loadIfNeeded()
        if (t == "friends") loadFriends()
        updateTabStyle()
        applyRuntimeSettings()
        if (t == "home") {
            homePager.post {
                pageAt(homePager, homeCurrent)?.activate()
            }
        }
    }

    // ───────────────────────── 首页数据流 ─────────────────────────

    private fun loadMoreHome(initial: Boolean) {
        if (homeLoading) return
        if (!initial && !homeHasMore) return
        homeLoading = true
        val offset = if (initial) 0 else homeAdapter.items.size
        scope.launch {
            try {
                val (list, more) = Api.fetchFeed(offset, 20, "customer1")
                if (initial) {
                    homeAdapter.items.clear()
                    homeHasMore = true
                }
                val start = homeAdapter.items.size
                homeAdapter.items.addAll(list)
                homeAdapter.notifyItemRangeInserted(start, list.size)
                homeHasMore = more && list.isNotEmpty()
                homeLoaded = true
                if (initial && list.isNotEmpty()) {
                    homePager.setCurrentItem(0, false)
                    homePager.post { activateHomeAt(0) }
                }
                if (pendingAdvance) {
                    pendingAdvance = false
                    val scheme = pendingScheme
                    homePager.post { advanceHomeNow(scheme) }
                }
            } catch (e: Exception) {
                toast("加载失败：${e.message}")
            } finally {
                homeLoading = false
            }
        }
    }

    private fun maybeLoadMore(position: Int) {
        if (position >= homeAdapter.items.size - 4 && homeHasMore && !homeLoading) {
            loadMoreHome(false)
        }
    }

    private fun advanceHome(scheme: String) {
        val target = homeCurrent + 1
        if (target >= homeAdapter.items.size) {
            if (homeHasMore) {
                pendingAdvance = true
                pendingScheme = scheme
                loadMoreHome(false)
            } else {
                toast("没有更多了")
            }
            return
        }
        if (scheme == "s1" || homePager.height == 0) {
            homePager.setCurrentItem(target, false)
        } else {
            animateAdvance(homePager, scheme)
        }
    }

    private fun advanceHomeNow(scheme: String) {
        val target = homeCurrent + 1
        if (target >= homeAdapter.items.size) return
        if (scheme == "s1" || homePager.height == 0) {
            homePager.setCurrentItem(target, false)
        } else {
            animateAdvance(homePager, scheme)
        }
    }

    /** 跳转仪式：s1 无动画直切；s2 0.7s 激进 ease-out；s3 0.7s 粘稠柔和（cubic-bezier 0.5,0.06,0.13,1） */
    private fun animateAdvance(pager: ViewPager2, scheme: String) {
        val interp: TimeInterpolator = if (scheme == "s2") {
            PathInterpolator(0.2f, 0.9f, 0.4f, 1f)
        } else {
            PathInterpolator(0.5f, 0.06f, 0.13f, 1f)
        }
        val h = pager.height.toFloat()
        if (h <= 0f || !pager.beginFakeDrag()) {
            pager.setCurrentItem(pager.currentItem + 1, false)
            return
        }
        var last = 0f
        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = 700
        anim.interpolator = interp
        anim.addUpdateListener {
            val f = it.animatedValue as Float
            val delta = (f - last) * h
            last = f
            try { pager.fakeDragBy(-delta) } catch (e: Exception) {}
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                try { pager.endFakeDrag() } catch (e: Exception) {}
            }
            override fun onAnimationCancel(animation: Animator) {
                try { pager.endFakeDrag() } catch (e: Exception) {}
            }
        })
        anim.start()
    }

    private fun activateHomeAt(pos: Int, attempt: Int = 0) {
        val page = pageAt(homePager, pos)
        if (page == null) {
            if (attempt < 12) homePager.postDelayed({ activateHomeAt(pos, attempt + 1) }, 50)
            return
        }
        page.activate()
        pageAt(homePager, pos + 1)?.prefetch()
    }

    private fun activateMyAt(pos: Int, attempt: Int = 0) {
        if (!myPlayerOpen) return
        val page = pageAt(myPager, pos)
        if (page == null) {
            if (attempt < 12) myPager.postDelayed({ activateMyAt(pos, attempt + 1) }, 50)
            return
        }
        page.activate()
        pageAt(myPager, pos + 1)?.prefetch()
    }

    private fun pageAt(pager: ViewPager2, pos: Int): FeedPageView? {
        if (pos < 0) return null
        val rv = pager.getChildAt(0) as? RecyclerView ?: return null
        val vh = rv.findViewHolderForAdapterPosition(pos) ?: return null
        return vh.itemView as? FeedPageView
    }

    // ───────────────────────── FeedHost 回调 ─────────────────────────

    override fun isSoundOn(): Boolean = Prefs.get("dy_default_mute", "0") != "1"
    override fun isCleanMode(): Boolean = Prefs.get("dy_default_clean", "0") == "1"
    override fun isAutoPlayNext(): Boolean = Prefs.get("dy_default_autoplay", "1") == "1"

    override fun openProfile(item: FeedItem) {
        if (item.secUid.isEmpty()) { toast("暂无博主信息"); return }
        profileOverlay.show(item.secUid, item.author, item.avatarUrl)
    }

    override fun openMusic(item: FeedItem) {
        // 打包全库数据按 music_title 检索；无精确命中时智能补齐，避免"暂无相关视频"
        musicOverlay.show(item, NativeData.byMusicSmart(item))
    }

    override fun openComments(item: FeedItem) {
        commentsOverlay.show(item)
    }

    override fun openShare(item: FeedItem) {
        menu.showShare(item)
    }

    override fun onLongPress(item: FeedItem, page: FeedPageView, pos: Int) {
        menu.showLongPress(item, page)
    }

    override fun onItemEnded(page: FeedPageView) {
        if (myPlayerOpen) {
            val next = myCurrent + 1
            if (next < myAdapter.items.size) myPager.setCurrentItem(next, true)
            return
        }
        if (isAutoPlayNext()) {
            advanceHome(Prefs.get("dy_jump_ritual", "s3").let { if (it == "s1") "s3" else it })
        }
    }

    override fun onFollowChanged(item: FeedItem, following: Boolean) {
        if (item.secUid.isEmpty()) return
        scope.launch {
            val res = Api.toggleFollow(item.secUid)
            if (res == null) {
                Prefs.setFollowing(item.secUid, !following)
                toast("关注失败，请检查网络")
                refreshBoundPages()
            } else {
                Prefs.setFollowing(item.secUid, res)
            }
        }
    }

    override fun onLikeToggled(item: FeedItem, liked: Boolean) {}
    override fun onCollectToggled(item: FeedItem, collected: Boolean) {}

    // ───────────────────────── 设置 / 菜单动作 ─────────────────────────

    fun onSettingChanged(key: String, value: String) {
        Prefs.set(key, value)
        if (key == "dy_jump_ritual" && value != "s1") Prefs.set("dy_jump_ritual_last", value)
        scope.launch { Api.saveSettings(mapOf(key to value)) }
        applyRuntimeSettings()
    }

    fun onRitualSelected(scheme: String) {
        Prefs.set("dy_jump_ritual", scheme)
        if (scheme != "s1") Prefs.set("dy_jump_ritual_last", scheme)
        scope.launch { Api.saveSettings(mapOf("dy_jump_ritual" to scheme)) }
        applyRuntimeSettings()
    }

    fun onRitualChanged() {
        applyRuntimeSettings()
    }

    fun applyRuntimeSettings() {
        val clean = isCleanMode()
        val cleanApplied = clean && tab == "home" && !myPlayerOpen
        tabBar.visibility = if (cleanApplied) View.GONE else View.VISIBLE
        for (i in 0 until homeAdapter.items.size) {
            val p = pageAt(homePager, i) ?: continue
            p.applyChrome(clean)
            p.refreshSound()
        }
        if (myPlayerOpen) {
            for (i in 0 until myAdapter.items.size) pageAt(myPager, i)?.refreshSound()
        }
    }

    private fun refreshBoundPages() {
        for (i in 0 until homeAdapter.items.size) pageAt(homePager, i)?.refreshFollowUi()
    }

    fun menuFeedback(kind: String, item: FeedItem, page: FeedPageView) {
        if (item.id <= 0) {
            menu.closeMenu()
            toast("该内容不支持反馈")
            return
        }
        val had = Prefs.hasFeedback(item.id, kind)
        if (had) {
            Prefs.setFeedback(item.id, kind, false)
            Api.reportBehavior(item.id, kind + "_cancel", 0.0, 0.0, "{\"reason\":\"cancel\"}")
            menu.closeMenu()
            val msg = when (kind) {
                "not_interested" -> "已取消不感兴趣"
                "super_like" -> "已取消超级喜欢"
                "secret_like" -> "已取消偷偷喜欢"
                else -> "已取消迷惑标记"
            }
            toast(msg)
            return
        }
        Prefs.setFeedback(item.id, kind, true)
        Api.reportBehavior(item.id, kind, 0.0, 0.0, "{\"reason\":\"$kind\"}")
        menu.closeMenu()
        val msg = when (kind) {
            "not_interested" -> "✅反馈成功，可选择具体理由"
            "super_like" -> "💜超级喜欢，可选择具体理由"
            "secret_like" -> "❤️偷偷喜欢，可选择具体理由"
            else -> "✅已标记为迷惑视频"
        }
        toast(msg)

        // 跳转仪式方案：自定义开启时按反馈类型分派；否则用全局方案
        val customOn = Prefs.get("dy_jump_ritual_custom", "off") == "on"
        val scheme = if (customOn) {
            when (kind) {
                "not_interested", "puzzle" -> "s1"
                "secret_like" -> "s2"
                "super_like" -> "s3"
                else -> Prefs.get("dy_jump_ritual", "s3")
            }
        } else {
            Prefs.get("dy_jump_ritual", "s3")
        }
        // 等菜单关闭的同一帧再滑动
        root.post { advanceHome(scheme) }
    }

    fun menuDownload(item: FeedItem, page: FeedPageView) {
        if (!item.isVideo) {
            toast("该类型暂不支持下载")
            return
        }
        try {
            val url = Api.abs(item.url)
            val base = sanitizeName("${item.author}-${item.title}").ifEmpty { "video" }
            val name = "${base}_${item.id}.mp4"
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(name)
                .setDescription("local枭枭下载")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(req)
            toast("开始下载：$name")
        } catch (e: Exception) {
            toast("下载失败：${e.message}")
        }
    }

    private fun sanitizeName(s: String): String = s
        .replace(Regex("[\\\\/:*?\"<>|#\\r\\n\\t]"), "_")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(36)

    // ───────────────────────── 分享 ─────────────────────────

    private fun contentLink(item: FeedItem): String {
        val id = item.awemeId.ifEmpty { item.id.toString() }
        return when {
            item.isAlbum -> "https://www.douyin.com/note/$id"
            item.isAudio -> "https://www.douyin.com/music/$id"
            else -> "https://www.douyin.com/video/$id"
        }
    }

    private fun buildShareText(item: FeedItem): String {
        val author = item.author
        val title = item.title.replace(Regex("[\\r\\n#]+"), " ").take(80)
        val head = String.format(Locale.US, "%.2f", Math.random() * 9 + 0.1)
        return "$head 复制打开抖音，看看【${author}的作品】$title ${contentLink(item)} 复制此链接，打开Dou音搜索，直接观看视频！"
    }

    private fun copyToClipboard(text: String) {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("localdouyin", text))
        } catch (e: Exception) {}
    }

    fun shareCopyLink(item: FeedItem) {
        copyToClipboard(contentLink(item))
        toast("已复制链接")
    }

    fun shareCopyPassword(item: FeedItem) {
        copyToClipboard(buildShareText(item))
        toast("已复制口令")
    }

    fun shareGoPeer(item: FeedItem) {
        if (item.isMy || item.id <= 0) {
            toast("暂无来源同好")
            return
        }
        scope.launch {
            val peers = Api.fetchVideoPeers(item.id)
            if (peers.isEmpty()) {
                toast("暂无来源同好")
            } else {
                openDouyin("snssdk1128://user/profile/${peers[0].secUid}?refer=web")
            }
        }
    }

    private fun openDouyin(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            toast("未安装抖音")
        }
    }

    // ───────────────────────── 我的作品播放器 ─────────────────────────

    private fun buildMyPlayerOverlay(): FrameLayout {
        val overlay = FrameLayout(this)
        overlay.setBackgroundColor(Color.BLACK)

        myPager = ViewPager2(this).apply {
            orientation = ViewPager2.ORIENTATION_VERTICAL
            offscreenPageLimit = 1
            adapter = myAdapter
        }
        overlay.addView(myPager, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val bottomBar = LinearLayout(this)
        bottomBar.orientation = LinearLayout.HORIZONTAL
        bottomBar.gravity = Gravity.CENTER_VERTICAL
        bottomBar.setBackgroundColor(Color.BLACK)
        bottomBar.setPadding(dp(12), 0, dp(12), 0)
        val back = TextView(this)
        back.text = "‹"
        back.setTextColor(Color.WHITE)
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
        back.gravity = Gravity.CENTER
        back.setOnClickListener { closeMyPlayer() }
        bottomBar.addView(back, LinearLayout.LayoutParams(dp(44), dp(44)))
        myCountTv = TextView(this)
        myCountTv.text = "浏览 1"
        myCountTv.setTextColor(0xFFE5E5E5.toLong().toInt())
        myCountTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        bottomBar.addView(myCountTv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val pub = TextView(this)
        pub.text = "公开"
        pub.setTextColor(Color.WHITE)
        pub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        pub.gravity = Gravity.CENTER
        pub.setPadding(dp(16), dp(5), dp(16), dp(5))
        pub.background = Ui.rounded(0x1FFFFFFF, dpf(16), 0x4DFFFFFF, 1f)
        pub.setOnClickListener { toast("公开功能开发中") }
        bottomBar.addView(pub)
        overlay.addView(bottomBar, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(56), Gravity.BOTTOM))

        return overlay
    }

    private fun openMyPlayer(index: Int) {
        val list = mePage.posts
        if (list.isEmpty()) { toast("作品还未加载完成"); return }
        pageAt(homePager, homeCurrent)?.deactivate()
        myAdapter.items.clear()
        myAdapter.items.addAll(list)
        myAdapter.notifyDataSetChanged()
        myCurrent = -1
        myPlayerOpen = true
        myPlayerOverlay.visibility = View.VISIBLE
        tabBar.visibility = View.GONE
        myPager.setCurrentItem(index, false)
        myCurrent = index
        myCountTv.text = "浏览 ${index + 1}"
        myPager.post { activateMyAt(index) }
    }

    private fun closeMyPlayer() {
        if (!myPlayerOpen) return
        pageAt(myPager, myCurrent)?.deactivate()
        myPlayerOpen = false
        myPlayerOverlay.visibility = View.GONE
        for (i in 0 until myAdapter.items.size) pageAt(myPager, i)?.release()
        myAdapter.items.clear()
        myAdapter.notifyDataSetChanged()
        applyRuntimeSettings()
        if (tab == "home") {
            homePager.post { pageAt(homePager, homeCurrent)?.activate() }
        }
    }

    // ───────────────────────── 朋友 / 消息页 ─────────────────────────

    private lateinit var friendsBody: LinearLayout
    private var friendsLoaded = false

    private fun buildFriendsPage(): FrameLayout {
        val page = FrameLayout(this)
        page.setBackgroundColor(Color.WHITE)
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(10), dp(14), dp(10), dp(8))
        val menuIv = ImageView(this)
        menuIv.setImageResource(R.drawable.ic_menu)
        menuIv.setColorFilter(0xFF111111.toLong().toInt())
        top.addView(menuIv, LinearLayout.LayoutParams(dp(26), dp(26)).apply { leftMargin = dp(6) })
        val title = TextView(this)
        title.text = "朋友"
        title.setTextColor(0xFF111111.toLong().toInt())
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        title.typeface = android.graphics.Typeface.DEFAULT_BOLD
        title.gravity = Gravity.CENTER
        top.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val plus = TextView(this)
        plus.text = "＋"
        plus.setTextColor(0xFF111111.toLong().toInt())
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        plus.gravity = Gravity.CENTER
        top.addView(plus, LinearLayout.LayoutParams(dp(38), dp(38)))
        val search = ImageView(this)
        search.setImageResource(R.drawable.ic_search)
        search.setColorFilter(0xFF111111.toLong().toInt())
        top.addView(search, LinearLayout.LayoutParams(dp(26), dp(26)).apply {
            leftMargin = dp(4); rightMargin = dp(8)
        })
        page.addView(top, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP))

        val scroll = android.widget.ScrollView(this)
        friendsBody = LinearLayout(this)
        friendsBody.orientation = LinearLayout.VERTICAL
        friendsBody.setPadding(dp(16), dp(60), dp(16), dp(80))
        scroll.addView(friendsBody, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        page.addView(scroll, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        return page
    }

    private fun loadFriends() {
        if (friendsLoaded) return
        friendsLoaded = true
        scope.launch {
            val list = Api.fetchFriends().toMutableList()
            // 本地兜底添加的朋友（服务端只认 authors 表时）
            try {
                val a = org.json.JSONArray(Prefs.get("local_friends", "[]"))
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    list.add(FriendItem(o.optString("unique_id"), o.optString("nickname"),
                        "", o.optString("unique_id")))
                }
            } catch (e: Exception) {}
            friendsBody.removeAllViews()
            if (list.isEmpty()) {
                val icon = TextView(this@MainActivity)
                icon.text = "👥"
                icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 46f)
                icon.gravity = Gravity.CENTER
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                lp.topMargin = dp(120)
                friendsBody.addView(icon, lp)
                val empty = TextView(this@MainActivity)
                empty.text = "还没有朋友"
                empty.setTextColor(0xFF333333.toLong().toInt())
                empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                empty.gravity = Gravity.CENTER
                val lp2 = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                lp2.topMargin = dp(16)
                friendsBody.addView(empty, lp2)
                val hint = TextView(this@MainActivity)
                hint.text = "长按首页2秒，输入抖音号添加朋友"
                hint.setTextColor(0xFF999999.toLong().toInt())
                hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                hint.gravity = Gravity.CENTER
                val lp3 = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                lp3.topMargin = dp(8)
                friendsBody.addView(hint, lp3)
            } else {
                for (f in list) {
                    val row = LinearLayout(this@MainActivity)
                    row.orientation = LinearLayout.HORIZONTAL
                    row.gravity = Gravity.CENTER_VERTICAL
                    row.setPadding(0, dp(10), 0, dp(10))
                    val name = TextView(this@MainActivity)
                    name.text = f.nickname.ifEmpty { f.uniqueId }
                    name.setTextColor(0xFF111111.toLong().toInt())
                    name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    row.addView(name, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    friendsBody.addView(row, LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                }
            }
        }
    }

    private fun buildMessagesPage(): FrameLayout {
        val page = FrameLayout(this)
        page.setBackgroundColor(Color.WHITE)
        val top = TextView(this)
        top.text = "消息"
        top.setTextColor(0xFF111111.toLong().toInt())
        top.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        top.typeface = android.graphics.Typeface.DEFAULT_BOLD
        top.gravity = Gravity.CENTER
        top.setPadding(0, dp(16), 0, dp(12))
        page.addView(top, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP))
        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.gravity = Gravity.CENTER_HORIZONTAL
        val icon = TextView(this)
        icon.text = "💬"
        icon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
        icon.gravity = Gravity.CENTER
        content.addView(icon)
        val tv = TextView(this)
        tv.text = "消息功能开发中"
        tv.setTextColor(0xFF999999.toLong().toInt())
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        tv.gravity = Gravity.CENTER
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(12)
        content.addView(tv, lp)
        page.addView(content, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER))
        return page
    }

    // ───────────────────────── 加号：清除数据并重启 ─────────────────────────

    private fun confirmClearData() {
        AlertDialog.Builder(this)
            .setTitle("提示")
            .setMessage("是否确定清除本地数据并重启？")
            .setNegativeButton("取消", null)
            .setPositiveButton("确定") { _, _ ->
                try {
                    Prefs.clearAll()
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.clearPrimaryClip()
                } catch (e: Exception) {}
                val intent = Intent(this, MainActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                finishAffinity()
                Runtime.getRuntime().exit(0)
            }
            .show()
    }

    // ───────────────────────── 生命周期 / 返回键 ─────────────────────────

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (iconPicker.handleBack()) return
        if (commentsOverlay.handleBack()) return
        if (menu.isOpen()) { menu.closeAll(); return }
        if (myPlayerOpen) { closeMyPlayer(); return }
        if (profileOverlay.handleBack()) return
        if (musicOverlay.handleBack()) return
        if (tab != "home") { switchTab("home"); return }
        super.onBackPressed()
    }

    override fun onPause() {
        super.onPause()
        pageAt(homePager, homeCurrent)?.deactivate()
    }

    override fun onResume() {
        super.onResume()
        if (tab == "home" && !myPlayerOpen) {
            homePager.post { pageAt(homePager, homeCurrent)?.activate() }
        }
    }

    private fun warmVibrator() { NativeHaptics.warm(this) }

    // ───────────────── 网页版 .toast：top 18% 黑底 14px radius18 上浮入场 ─────────────────
    private var toastView: TextView? = null
    private fun toast(msg: String) {
        val t = toastView ?: TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(18), dp(8), dp(18), dp(8))
            background = Ui.gradient(0xB3000000.toInt(), dpf(18))
            gravity = Gravity.CENTER
            alpha = 0f
            root.addView(this, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply {
                topMargin = (resources.displayMetrics.heightPixels * 0.18f).toInt()
            })
            toastView = this
        }
        t.text = msg
        t.animate().cancel()
        t.alpha = 0f
        t.translationY = dpf(-10)
        t.animate().alpha(1f).translationY(0f).setDuration(180).withEndAction {
            t.postDelayed({ t.animate().alpha(0f).setDuration(250).start() }, 1700)
        }.start()
    }

    /** 长按「我」tab 选图后，把「我」文字换成圆形自定义图标 */
    fun setMeTabIcon(path: String?) {
        val tv = tabMe ?: return
        if (path.isNullOrEmpty() || !java.io.File(path).exists()) {
            tv.text = "我"
            tv.setCompoundDrawables(null, null, null, null)
            return
        }
        val bmp = android.graphics.BitmapFactory.decodeFile(path) ?: return
        val d = androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(resources, bmp)
        d.isCircular = true
        d.setBounds(0, 0, dp(26), dp(26))
        tv.text = ""
        tv.setCompoundDrawables(d, null, null, null)
    }

    /** 首页 2s 长按 → 输入抖音号添加朋友（与 500ms 长按菜单区分） */
    private fun showAddFriendDialog() {
        val et = android.widget.EditText(this).apply {
            hint = "输入抖音号 / 博主昵称"
            setTextColor(0xFF161823.toInt())
            setHintTextColor(0xFF999999.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(20), dp(10), dp(20), dp(10))
        }
        val box = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), dp(8))
            addView(et, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        AlertDialog.Builder(this)
            .setTitle("添加朋友")
            .setMessage("长按首页 2 秒 · 输入抖音号添加朋友")
            .setView(box)
            .setNegativeButton("取消", null)
            .setPositiveButton("添加") { _, _ -> addFriend(et.text.toString().trim()) }
            .show()
    }

    private fun addFriend(id: String) {
        if (id.isEmpty()) { toast("请输入抖音号"); return }
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                try { JSONObject(Api.postSync("/api/friends", JSONObject().put("douyin_id", id))) }
                catch (e: Exception) { JSONObject() }
            }
            if (r.optBoolean("ok")) {
                toast("已添加朋友：${r.optString("nickname", id)}")
                friendsLoaded = false
                loadFriends()
            } else {
                // 服务端只认 authors 表，这里用打包全库数据兜底，保证"输入抖音号加朋友"可用
                val hit = NativeData.items().firstOrNull {
                    it.author.contains(id, true) || it.secUid == id
                }
                if (hit != null) {
                    val arr = org.json.JSONArray(Prefs.get("local_friends", "[]"))
                    arr.put(JSONObject().put("nickname", hit.author).put("unique_id", id))
                    Prefs.set("local_friends", arr.toString())
                    toast("已添加朋友：${hit.author}")
                    friendsLoaded = false
                    loadFriends()
                } else toast(r.optString("error", "未找到该用户"))
            }
        }
    }

    private fun fireHomeTwoSecondLongPress() {
        if (tab != "home" || myPlayerOpen) return
        twoSecFired = true
        NativeHaptics.play(80, 160)
        menu.closeAll()
        showAddFriendDialog()
    }

    /** 边缘横滑退出我的播放器（P-58）/ 首页 2s 长按：Activity 层统一判定 */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                downX = ev.x; downY = ev.y; downTime = System.currentTimeMillis()
                twoSecFired = false
                root.removeCallbacks(twoSecRunnable)
                if (tab == "home" && !myPlayerOpen && iconPicker.visibility != View.VISIBLE
                    && ev.y < root.height - dp(70) - navBarHeight()) {
                    root.postDelayed(twoSecRunnable, 2000)
                }
                edgeTracking = myPlayerOpen && (ev.x < dpf(60) || ev.x > root.width - dpf(60))
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                if (Math.abs(ev.x - downX) > dpf(12) || Math.abs(ev.y - downY) > dpf(12))
                    root.removeCallbacks(twoSecRunnable)
                if (edgeTracking && myPlayerOpen) {
                    val dx = ev.x - downX
                    val dy = Math.abs(ev.y - downY)
                    if (Math.abs(dx) > dpf(90) && Math.abs(dx) > dy * 1.2f) {
                        edgeTracking = false
                        closeMyPlayer()
                        return true
                    }
                }
            }
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                root.removeCallbacks(twoSecRunnable)
                edgeTracking = false
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7717 && resultCode == android.app.Activity.RESULT_OK)
            iconPicker.onImageResult(data?.data)
    }

    /** 开屏 splash：与网页版 #splash 一致，用同一张开屏 PNG 盖住加载过程，淡出 .4s */
    private fun showSplash() {
        val iv = ImageView(this)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.setImageResource(R.drawable.splash_bg_png)
        iv.setBackgroundColor(0xFF000000.toInt())
        root.addView(iv, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val ms = NativeData.cfgInt("splash_ms", 1200).toLong().coerceIn(300, 4000)
        iv.postDelayed({
            iv.animate().alpha(0f).setDuration(400).withEndAction { root.removeView(iv) }.start()
        }, ms)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            for (i in 0 until homeAdapter.items.size) pageAt(homePager, i)?.release()
            for (i in 0 until myAdapter.items.size) pageAt(myPager, i)?.release()
        } catch (e: Exception) {}
        profileOverlay.onDestroy()
        scope.cancel()
    }
}
