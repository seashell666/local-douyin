package com.localdouyin.nativeapp

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import kotlin.math.abs

interface FeedHost {
    fun isSoundOn(): Boolean
    fun isCleanMode(): Boolean
    fun isAutoPlayNext(): Boolean
    fun openProfile(item: FeedItem)
    fun openMusic(item: FeedItem)
    fun openShare(item: FeedItem)
    fun openComments(item: FeedItem)
    fun onLongPress(item: FeedItem, page: FeedPageView, pos: Int)
    fun onItemEnded(page: FeedPageView)
    fun onFollowChanged(item: FeedItem, following: Boolean)
    fun onLikeToggled(item: FeedItem, liked: Boolean)
    fun onCollectToggled(item: FeedItem, collected: Boolean)
}

@androidx.annotation.OptIn(UnstableApi::class)
class FeedPageView(context: Context, private val host: FeedHost) : FrameLayout(context) {

    var item: FeedItem? = null
        private set
    var position: Int = 0
        private set

    private val handler = Handler(Looper.getMainLooper())

    // ── 媒体 ──
    private val playerView: PlayerView = PlayerView(context)
    private val coverView: ImageView = ImageView(context)
    private var player: ExoPlayer? = null
    private var boundKey: String = ""

    // ── 图集 ──
    private val noteBox: FrameLayout = FrameLayout(context)
    private val noteImage: ImageView = ImageView(context)
    private val noteProgress: LinearLayout = LinearLayout(context)
    private var noteIndex = 0
    private var noteManual = false

    // ── 音频页 ──
    private val audioBox: FrameLayout = FrameLayout(context)
    private val audioBg: ImageView = ImageView(context)
    private val audioDisc: ImageView = ImageView(context)
    private val audioTitle: TextView = TextView(context)
    private val audioAuthor: TextView = TextView(context)
    private val audioCur: TextView = TextView(context)
    private val audioDur: TextView = TextView(context)
    private val audioBarFill: View = View(context)
    private var audioDiscAnim: ObjectAnimator? = null

    // ── 右侧操作栏 ──
    private val rightRail: LinearLayout = LinearLayout(context)
    private val avatarIv: ImageView = ImageView(context)
    private val followBadge: TextView = TextView(context)
    private val likeIcon: ImageView = ImageView(context)
    private val likeNum: TextView = TextView(context)
    private val commentIcon: ImageView = ImageView(context)
    private val commentNum: TextView = TextView(context)
    private val collectIcon: ImageView = ImageView(context)
    private val collectNum: TextView = TextView(context)
    private val shareIcon: ImageView = ImageView(context)
    private val shareNum: TextView = TextView(context)
    private val musicDisc: ImageView = ImageView(context)
    private var discAnim: ObjectAnimator? = null
    private var shareWrap: LinearLayout? = null

    // ── 底部信息 ──
    private val bottomInfo: LinearLayout = LinearLayout(context)
    private val authorTv: TextView = TextView(context)
    private val titleTv: TextView = TextView(context)
    private val musicTv: TextView = TextView(context)

    // ── 进度 / 暂停 / 手势层 ──
    private val progressTrack: FrameLayout = FrameLayout(context)
    private val progressFill: View = View(context)
    private val pauseIcon: FrameLayout = FrameLayout(context)
    private val tapLayer: View = View(context)

    private var active = false
    private var manualPaused = false
    private var activeSince = 0L
    private var longWatchReported = false
    private var longWatchRunnable: Runnable? = null
    private var noteAutoRunnable: Runnable? = null
    private var progressRunnable: Runnable? = null
    private var endedHandled = false

    init {
        clipChildren = true
        setBackgroundColor(Color.BLACK)

        // 1) 视频层
        playerView.useController = false
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        addView(playerView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 封面占位（视频首帧就绪前显示）
        coverView.scaleType = ImageView.ScaleType.CENTER_CROP
        coverView.setBackgroundColor(0xFF101010.toInt())
        addView(coverView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 2) 图集层
        noteBox.visibility = View.GONE
        noteImage.scaleType = ImageView.ScaleType.FIT_CENTER
        noteImage.setBackgroundColor(Color.BLACK)
        noteBox.addView(noteImage, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        noteProgress.orientation = LinearLayout.HORIZONTAL
        noteProgress.gravity = Gravity.CENTER_VERTICAL
        noteProgress.setPadding(context.dp(10), 0, context.dp(10), 0)
        noteProgress.visibility = View.GONE
        addView(noteProgress, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(3)).apply {
            gravity = Gravity.BOTTOM; bottomMargin = context.dp(56) + Ui.safeBottomPx
        })
        addView(noteBox, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 3) 音频层
        audioBox.visibility = View.GONE
        audioBg.scaleType = ImageView.ScaleType.CENTER_CROP
        audioBg.alpha = 0.42f
        audioBox.addView(audioBg, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val audioContent = LinearLayout(context)
        audioContent.orientation = LinearLayout.VERTICAL
        audioContent.gravity = Gravity.CENTER_HORIZONTAL
        val discWrap = FrameLayout(context)
        val discSize = context.dp(190)
        val discLp = LayoutParams(discSize, discSize).apply { gravity = Gravity.CENTER_HORIZONTAL }
        audioDisc.scaleType = ImageView.ScaleType.CENTER_CROP
        audioDisc.background = Ui.circle(0xFF222222.toInt())
        discWrap.addView(audioDisc, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        audioContent.addView(discWrap, discLp)
        audioTitle.setTextColor(Color.WHITE)
        audioTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        audioTitle.typeface = android.graphics.Typeface.DEFAULT_BOLD
        audioTitle.gravity = Gravity.CENTER
        audioTitle.maxLines = 2
        val tLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        tLp.topMargin = context.dp(28)
        tLp.leftMargin = context.dp(32)
        tLp.rightMargin = context.dp(32)
        audioContent.addView(audioTitle, tLp)
        audioAuthor.setTextColor(0xFFCCCCCC.toLong().toInt())
        audioAuthor.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        audioAuthor.gravity = Gravity.CENTER
        val aLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        aLp.topMargin = context.dp(8)
        audioContent.addView(audioAuthor, aLp)
        val barRow = LinearLayout(context)
        barRow.orientation = LinearLayout.HORIZONTAL
        barRow.gravity = Gravity.CENTER_VERTICAL
        audioCur.setTextColor(0xFFCCCCCC.toLong().toInt())
        audioCur.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        audioCur.text = "00:00"
        barRow.addView(audioCur)
        val barTrack = FrameLayout(context)
        barTrack.setBackgroundColor(0x55FFFFFF)
        audioBarFill.setBackgroundColor(Color.WHITE)
        barTrack.addView(audioBarFill, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val btLp = LinearLayout.LayoutParams(context.dp(190), context.dp(3)).apply {
            leftMargin = context.dp(8); rightMargin = context.dp(8)
        }
        barRow.addView(barTrack, btLp)
        audioDur.setTextColor(0xFFCCCCCC.toLong().toInt())
        audioDur.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        audioDur.text = "00:00"
        barRow.addView(audioDur)
        val barLp = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        barLp.topMargin = context.dp(18)
        audioContent.addView(barRow, barLp)
        val acLp = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        acLp.gravity = Gravity.CENTER
        audioBox.addView(audioContent, acLp)
        addView(audioBox, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 4) 手势层
        tapLayer.setBackgroundColor(Color.TRANSPARENT)
        addView(tapLayer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // 5) 暂停图标
        pauseIcon.visibility = View.GONE
        val playIv = ImageView(context)
        playIv.setImageResource(R.drawable.ic_play)
        playIv.setColorFilter(Color.WHITE)
        playIv.alpha = 0.3f
        pauseIcon.addView(playIv, LayoutParams(context.dp(112), context.dp(112)).apply { gravity = Gravity.CENTER })
        pauseIcon.isClickable = false
        addView(pauseIcon, LayoutParams(context.dp(112), context.dp(112)).apply {
            gravity = Gravity.CENTER; isClickable = false
        })

        // 6) 右侧操作栏
        buildRightRail()
        addView(rightRail, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.END or Gravity.BOTTOM
            rightMargin = context.dp(12)
            bottomMargin = context.dp(145) + Ui.safeBottomPx
        })

        // 7) 底部信息
        buildBottomInfo()
        addView(bottomInfo, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.START
            leftMargin = context.dp(7); rightMargin = context.dp(137); bottomMargin = context.dp(72) + Ui.safeBottomPx
        })

        // 8) 底部进度条
        progressTrack.setBackgroundColor(0x26FFFFFF)   // rgba(255,255,255,.15)
        progressFill.setBackgroundColor(0x99FFFFFF.toInt()) // rgba(255,255,255,.6)
        progressFill.pivotX = 0f
        progressFill.scaleX = 0f
        progressTrack.addView(progressFill, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        progressTrack.visibility = View.GONE          // 网页版 .progress 平时 opacity:0
        addView(progressTrack, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(2)).apply {
            gravity = Gravity.BOTTOM; bottomMargin = context.dp(56) + Ui.safeBottomPx
        })

        setupGestures()
    }

    private fun buildRightRail() {
        rightRail.orientation = LinearLayout.VERTICAL
        rightRail.gravity = Gravity.CENTER_HORIZONTAL

        // 头像 + 关注角标
        val avatarWrap = FrameLayout(context)
        avatarWrap.clipChildren = false
        val avatarRing = FrameLayout(context)
        avatarRing.background = Ui.circle(Color.WHITE)   // 2px 白边
        avatarIv.scaleType = ImageView.ScaleType.CENTER_CROP
        avatarIv.background = Ui.circle(0xFF333333.toInt())
        avatarIv.clipToOutline = true
        avatarIv.setOnClickListener { item?.let { host.openProfile(it) } }
        avatarRing.addView(avatarIv, LayoutParams(context.dp(44), context.dp(44)).apply { gravity = Gravity.CENTER })
        avatarWrap.addView(avatarRing, LayoutParams(context.dp(48), context.dp(48)).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; topMargin = context.dp(2)
        })
        followBadge.text = "+"
        followBadge.setTextColor(Color.WHITE)
        followBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        followBadge.typeface = android.graphics.Typeface.DEFAULT_BOLD
        followBadge.gravity = Gravity.CENTER
        followBadge.background = Ui.circle(Ui.PINK)
        followBadge.setOnClickListener { toggleFollow() }
        avatarWrap.addView(followBadge, LayoutParams(context.dp(20), context.dp(20)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; bottomMargin = context.dp(-8)
        })
        val avLp = LinearLayout.LayoutParams(context.dp(48), context.dp(56))
        avLp.bottomMargin = context.dp(28)
        rightRail.addView(avatarWrap, avLp)

        likeIcon.setImageResource(R.drawable.dy_heart_svg)
        likeIcon.setColorFilter(Color.WHITE)
        val likeWrap = makeAct(likeIcon, likeNum, "")
        likeWrap.setOnClickListener { toggleLike() }
        rightRail.addView(likeWrap)

        commentIcon.setImageResource(R.drawable.dy_comment_svg)
        commentIcon.setColorFilter(Color.WHITE)
        val commentWrap = makeAct(commentIcon, commentNum, "")
        commentWrap.setOnClickListener { item?.let { host.openComments(it) } }
        rightRail.addView(commentWrap)

        collectIcon.setImageResource(R.drawable.dy_star_svg)
        collectIcon.setColorFilter(Color.WHITE)
        val collectWrap = makeAct(collectIcon, collectNum, "")
        collectWrap.setOnClickListener { toggleCollect() }
        rightRail.addView(collectWrap)

        shareIcon.setImageResource(R.drawable.dy_share)
        shareIcon.setColorFilter(Color.WHITE)
        shareIcon.scaleX = 1.2f; shareIcon.scaleY = 1.2f
        val shareWrap = makeAct(shareIcon, shareNum, "")
        shareNum.visibility = View.GONE
        shareWrap.setOnClickListener { item?.let { host.openShare(it) } }
        shareWrap.layoutParams = (shareWrap.layoutParams as LinearLayout.LayoutParams).apply { bottomMargin = 0 }
        rightRail.addView(shareWrap)
        this.shareWrap = shareWrap

        // 右下角音乐唱片：网页版 .music 独立绝对定位
        musicDisc.scaleType = ImageView.ScaleType.CENTER_CROP
        musicDisc.background = Ui.circle(0x4D000000)
        musicDisc.clipToOutline = true
        musicDisc.setOnClickListener { item?.let { host.openMusic(it) } }
        addView(musicDisc, LayoutParams(context.dp(48), context.dp(48)).apply {
            gravity = Gravity.END or Gravity.BOTTOM
            rightMargin = context.dp(12); bottomMargin = context.dp(72) + Ui.safeBottomPx
        })
    }

    private fun makeAct(icon: ImageView, num: TextView, initial: String): LinearLayout {
        val wrap = LinearLayout(context)
        wrap.orientation = LinearLayout.VERTICAL
        wrap.gravity = Gravity.CENTER_HORIZONTAL
        wrap.isClickable = true
        wrap.setPadding(0, 0, 0, 0)
        wrap.minimumWidth = context.dp(50)
        wrap.addView(icon, LayoutParams(context.dp(36), context.dp(36)))
        num.text = initial
        num.setTextColor(Color.WHITE)
        num.alpha = 0.95f
        num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        num.gravity = Gravity.CENTER
        num.setShadowLayer(context.dpf(2), 0f, 0f, 0x99000000.toInt())
        val nLp = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        nLp.topMargin = context.dp(4)
        wrap.addView(num, nLp)
        val lp = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = context.dp(28)
        wrap.layoutParams = lp
        return wrap
    }

    private fun buildBottomInfo() {
        bottomInfo.orientation = LinearLayout.VERTICAL
        authorTv.setTextColor(Color.WHITE)
        authorTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        authorTv.typeface = android.graphics.Typeface.DEFAULT_BOLD
        authorTv.setShadowLayer(context.dpf(3), 0f, 0f, 0xAA000000.toInt())
        bottomInfo.addView(authorTv)
        titleTv.setTextColor(Color.WHITE)
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        titleTv.setLineSpacing(0f, 1.5f)
        titleTv.maxLines = 2
        titleTv.ellipsize = android.text.TextUtils.TruncateAt.END
        titleTv.setShadowLayer(context.dpf(3), 0f, 0f, 0xAA000000.toInt())
        val tLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        tLp.topMargin = context.dp(6)
        bottomInfo.addView(titleTv, tLp)
        musicTv.setTextColor(0xFFDDDDDD.toLong().toInt())
        musicTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        musicTv.maxLines = 1
        musicTv.ellipsize = android.text.TextUtils.TruncateAt.END
        val mLp = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        mLp.topMargin = context.dp(5)
        bottomInfo.addView(musicTv, mLp)
    }

    private fun setupGestures() {
        val gd = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean { togglePause(); return true }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val v = item ?: return true
                if (v.isAlbum && v.imageList.isNotEmpty()) {
                    // 图集双击不点赞，避免误触
                } else if (v.isVideo || v.isAudio) {
                    if (!Prefs.isLiked(v.id)) toggleLike()
                }
                return true
            }
            override fun onLongPress(e: MotionEvent) {
                val v = item ?: return
                NativeHaptics.play(300)
                host.onLongPress(v, this@FeedPageView, position)
            }
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val v = item ?: return false
                if (v.isAlbum && v.imageList.size > 1 && abs(velocityX) > abs(velocityY) && abs(velocityX) > 350f) {
                    if (velocityX < 0) nextNote(true) else prevNote(true)
                    return true
                }
                return false
            }
        })
        tapLayer.setOnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                tapLayer.performClick()
            }
            gd.onTouchEvent(ev)
            true
        }
    }

    // ───────────────────────── 绑定 ─────────────────────────

    fun bind(v: FeedItem, pos: Int) {
        item = v
        position = pos
        endedHandled = false

        authorTv.text = "@" + v.author.ifEmpty { "未知作者" }
        titleTv.text = v.title.ifEmpty { "(无标题)" }
        val mt = v.musicTitle.ifEmpty { "" }
        musicTv.text = when {
            mt.isNotEmpty() && v.musicAuthor.isNotEmpty() -> "♪ $mt - ${v.musicAuthor}"
            mt.isNotEmpty() -> "♪ $mt"
            else -> ""
        }
        musicTv.visibility = if (musicTv.text.isEmpty()) View.GONE else View.VISIBLE

        // 头像
        loadImg(avatarIv, v.avatarUrl, circle = true)
        updateFollowUi()

        // 音源/封面
        when {
            v.isAudio -> {
                videoViewVisible(false); coverView.visibility = View.GONE
                noteBox.visibility = View.GONE
                audioBox.visibility = View.VISIBLE
                val discPath = firstNonEmpty(v.musicCover, v.coverUrl, v.avatarUrl)
                loadImg(audioDisc, discPath, circle = true)
                loadImg(audioBg, firstNonEmpty(v.coverUrl, v.musicCover, v.avatarUrl))
                audioTitle.text = v.musicTitle.ifEmpty { v.title.ifEmpty { "(未知音乐)" } }
                audioAuthor.text = "@" + (if (v.musicAuthor.isNotEmpty()) v.musicAuthor else v.author.ifEmpty { "未知作者" })
                audioCur.text = "00:00"; audioDur.text = "00:00"; audioBarFill.scaleX = 0f
                pauseIcon.visibility = View.GONE
            }
            v.isAlbum -> {
                videoViewVisible(false)
                coverView.visibility = View.GONE
                audioBox.visibility = View.GONE
                noteBox.visibility = View.VISIBLE
                noteIndex = 0; noteManual = false
                buildNoteProgress(v.imageList.size)
                loadNoteImage()
                pauseIcon.visibility = View.GONE
            }
            else -> {
                noteBox.visibility = View.GONE
                audioBox.visibility = View.GONE
                videoViewVisible(true)
                coverView.visibility = View.VISIBLE
                loadImg(coverView, v.coverUrl)
            }
        }

        // 右侧栏图片/计数
        val coverDisc = firstNonEmpty(v.musicCover, v.coverUrl, v.avatarUrl)
        loadImg(musicDisc, coverDisc, circle = true)
        updateLikeUi()
        updateCollectUi()
        commentNum.text = Ui.fmtNum(v.commentCount)
        shareNum.visibility = View.GONE   // 网页版 .act.share 无 .num

        // 清屏模式
        applyChrome(host.isCleanMode())

        prepareMedia()
    }

    private fun updateLikeUi() {
        val v = item ?: return
        val on = v.id > 0 && Prefs.isLiked(v.id)
        likeIcon.setColorFilter(if (on) Ui.PINK else Color.WHITE)
        likeNum.text = Ui.fmtNum(v.likeCount + if (on) 1 else 0)
    }

    private fun updateCollectUi() {
        val v = item ?: return
        val on = v.id > 0 && Prefs.isCollected(v.id)
        collectIcon.setColorFilter(if (on) Ui.YELLOW else Color.WHITE)
        collectNum.text = Ui.fmtNum(v.collectCount + if (on) 1 else 0)
    }

    private fun updateFollowUi() {
        val v = item ?: return
        val following = v.secUid.isNotEmpty() && Prefs.isFollowing(v.secUid)
        followBadge.text = if (following) "✓" else "+"
        followBadge.background = Ui.gradient(if (following) 0xCC666666.toInt() else Ui.PINK, context.dpf(11))
    }

    private fun videoViewVisible(visible: Boolean) {
        playerView.visibility = if (visible) View.VISIBLE else View.GONE
    }

    // ───────────────────────── 媒体准备与播放 ─────────────────────────

    private fun ensurePlayer(): ExoPlayer {
        var p = player
        if (p == null) {
            p = ExoPlayer.Builder(context).build()
            p.addListener(playerListener)
            player = p
        }
        return p
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            val v = item ?: return
            when (state) {
                Player.STATE_READY -> {
                    if (v.isVideo) coverView.visibility = View.GONE
                    if (v.isAudio) {
                        // 时长/进度由 progress 轮询更新
                    }
                }
                Player.STATE_ENDED -> {
                    if (active && !endedHandled) {
                        endedHandled = true
                        if (v.isAudio) {
                            Api.reportBehavior(v.id, "audio_end", v.durationSec, v.durationSec)
                        } else if (v.isVideo) {
                            Api.reportBehavior(v.id, "play_end", v.durationSec, v.durationSec)
                        }
                        host.onItemEnded(this@FeedPageView)
                    }
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateDiscAnimation()
        }
    }

    private fun prepareMedia() {
        val v = item ?: return
        val key = "${v.id}|${v.url}|${v.mediaType}"
        if (key != boundKey) {
            boundKey = key
            val p = ensurePlayer()
            p.stop()
            p.clearMediaItems()
            if (v.isVideo) {
                p.setMediaItem(MediaItem.fromUri(Api.abs(v.url)))
                playerView.player = p
                coverView.visibility = View.VISIBLE
            } else if (v.isAudio) {
                playerView.player = null
                val audioUri = if (v.musicFile.isNotEmpty()) Api.abs("/api/music-file/${encodePath(v.musicFile)}") else Api.abs(v.url)
                p.setMediaItem(MediaItem.fromUri(audioUri))
                p.repeatMode = Player.REPEAT_MODE_OFF
            } else {
                // 图集：背景音乐（可无）
                playerView.player = null
                if (v.musicFile.isNotEmpty()) {
                    p.setMediaItem(MediaItem.fromUri(Api.abs("/api/music-file/${encodePath(v.musicFile)}")))
                    p.repeatMode = Player.REPEAT_MODE_ONE
                } else {
                    p.repeatMode = Player.REPEAT_MODE_OFF
                }
            }
            p.prepare()
        }
    }

    private fun encodePath(s: String): String =
        s.split("/").joinToString("/") { android.net.Uri.encode(it) }

    /** 预加载：不播放，只 prepare */
    fun prefetch() {
        val v = item ?: return
        if (v.isVideo || v.isAudio) {
            try { ensurePlayer(); prepareMedia() } catch (e: Exception) {}
        }
    }

    // ───────────────────────── 激活 / 失活 ─────────────────────────

    fun activate() {
        val v = item ?: return
        active = true
        manualPaused = false
        activeSince = System.currentTimeMillis()
        longWatchReported = false
        endedHandled = false
        prepareMedia()
        val p = ensurePlayer()
        p.volume = if (host.isSoundOn()) 1f else 0f
        if (v.isAlbum && v.musicFile.isEmpty()) {
            // 静音图集：无音源
        } else {
            p.playWhenReady = true
            p.play()
        }
        pauseIcon.visibility = View.GONE

        // 上报开始事件
        when {
            v.isVideo -> {
                Api.reportBehavior(v.id, "play_start", 0.0, v.durationSec)
                scheduleLongWatch(5000L, "long_watch")
            }
            v.isAudio -> {
                Api.reportBehavior(v.id, "audio_play", 0.0, v.durationSec)
                val threshold = minOf(30000L, (v.durationSec * 500).toLong().coerceAtLeast(1000L))
                scheduleLongWatch(threshold, "long_listen")
            }
            v.isAlbum -> {
                Api.reportBehavior(v.id, "note_view", 0.0)
                if (v.musicFile.isEmpty()) {
                    // 无音乐也保持画面轮播
                }
                startNoteAuto()
            }
        }
        startProgressLoop()
        updateDiscAnimation()
        applyChrome(host.isCleanMode())
    }

    fun deactivate() {
        if (!active) return
        active = false
        stopProgressLoop()
        stopNoteAuto()
        longWatchRunnable?.let { handler.removeCallbacks(it) }
        longWatchRunnable = null
        val v = item
        val p = player
        if (v != null && (v.isVideo || v.isAudio)) {
            val watched = System.currentTimeMillis() - activeSince
            val pos = (p?.currentPosition ?: 0L).toDouble() / 1000.0
            if (watched in 1..2999) {
                Api.reportBehavior(v.id, "skip", pos, v.durationSec)
            }
        }
        try { p?.pause() } catch (e: Exception) {}
        pauseIcon.visibility = View.GONE
        updateDiscAnimation()
    }

    fun release() {
        active = false
        stopProgressLoop()
        stopNoteAuto()
        longWatchRunnable?.let { handler.removeCallbacks(it) }
        longWatchRunnable = null
        try { player?.release() } catch (e: Exception) {}
        player = null
        playerView.player = null
        boundKey = ""
    }

    private fun scheduleLongWatch(delay: Long, event: String) {
        longWatchRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable {
            val v = item ?: return@Runnable
            if (!active || longWatchReported) return@Runnable
            longWatchReported = true
            val pos = (player?.currentPosition ?: 0L).toDouble() / 1000.0
            Api.reportBehavior(v.id, event, pos, v.durationSec)
        }
        longWatchRunnable = r
        handler.postDelayed(r, delay)
    }

    private fun startProgressLoop() {
        stopProgressLoop()
        val r = object : Runnable {
            override fun run() {
                if (!active) return
                updateProgress()
                handler.postDelayed(this, 200)
            }
        }
        progressRunnable = r
        handler.post(r)
    }

    private fun stopProgressLoop() {
        progressRunnable?.let { handler.removeCallbacks(it) }
        progressRunnable = null
    }

    private fun updateProgress() {
        val v = item ?: return
        val p = player ?: return
        val dur = p.duration
        val pos = p.currentPosition.coerceAtLeast(0)
        if (v.isVideo) {
            val d = if (dur > 0) dur else (v.durationSec * 1000).toLong()
            val f = if (d > 0) (pos.toFloat() / d).coerceIn(0f, 1f) else 0f
            progressFill.scaleX = f
        } else if (v.isAudio) {
            val d = if (dur > 0) dur else (v.durationSec * 1000).toLong()
            val f = if (d > 0) (pos.toFloat() / d).coerceIn(0f, 1f) else 0f
            audioBarFill.scaleX = f
            audioCur.text = Ui.fmtTime(pos)
            audioDur.text = Ui.fmtTime(d)
        }
    }

    private fun updateDiscAnimation() {
        val v = item
        val playing = active && !manualPaused && (player?.isPlaying == true || (v?.isAlbum == true && v.musicFile.isEmpty()))
        // 音频页大唱片
        if (v != null && v.isAudio && playing) {
            if (audioDiscAnim == null) {
                audioDiscAnim = ObjectAnimator.ofFloat(audioDisc, "rotation", 0f, 360f).apply {
                    duration = 12000; repeatCount = ObjectAnimator.INFINITE; interpolator = LinearInterpolator()
                }
            }
            if (audioDiscAnim?.isStarted != true) audioDiscAnim?.start()
            else if (audioDiscAnim?.isPaused == true) audioDiscAnim?.resume()
        } else {
            audioDiscAnim?.pause()
        }
        // 右下角唱片
        if (playing) {
            if (discAnim == null) {
                discAnim = ObjectAnimator.ofFloat(musicDisc, "rotation", 0f, 360f).apply {
                    duration = 10000; repeatCount = ObjectAnimator.INFINITE; interpolator = LinearInterpolator()
                }
            }
            if (discAnim?.isStarted != true) discAnim?.start()
            else if (discAnim?.isPaused == true) discAnim?.resume()
        } else {
            discAnim?.pause()
        }
    }

    // ───────────────────────── 手势动作 ─────────────────────────

    private fun togglePause() {
        val v = item ?: return
        manualPaused = !manualPaused
        val p = player
        if (manualPaused) {
            try { p?.pause() } catch (e: Exception) {}
            pauseIcon.visibility = View.VISIBLE
            if (v.isVideo) progressTrack.visibility = View.VISIBLE  // .progress-wrap.paused
        } else {
            if (!(v.isAlbum && v.musicFile.isEmpty())) {
                try { p?.play() } catch (e: Exception) {}
            }
            pauseIcon.visibility = View.GONE
            progressTrack.visibility = View.GONE
        }
        updateDiscAnimation()
    }

    private fun toggleLike() {
        val v = item ?: return
        if (v.id <= 0) { Ui.toast(context, "无法点赞该内容"); return }
        val on = !Prefs.isLiked(v.id)
        Prefs.setLiked(v.id, on)
        if (on) Api.reportBehavior(v.id, "like", 0.0)
        updateLikeUi()
        host.onLikeToggled(v, on)
    }

    private fun toggleCollect() {
        val v = item ?: return
        if (v.id <= 0) { Ui.toast(context, "无法收藏该内容"); return }
        val on = !Prefs.isCollected(v.id)
        Prefs.setCollected(v.id, on)
        if (on) Api.reportBehavior(v.id, "collect", 0.0)
        updateCollectUi()
        host.onCollectToggled(v, on)
    }

    private fun toggleFollow() {
        val v = item ?: return
        if (v.secUid.isEmpty()) return
        val on = !Prefs.isFollowing(v.secUid)
        Prefs.setFollowing(v.secUid, on)
        updateFollowUi()
        host.onFollowChanged(v, on)
    }

    // ───────────────────────── 图集 ─────────────────────────

    private fun buildNoteProgress(count: Int) {
        noteProgress.removeAllViews()
        if (count <= 1) { noteProgress.visibility = View.GONE; return }
        noteProgress.visibility = View.VISIBLE
        for (i in 0 until count) {
            val bar = View(context)
            bar.setBackgroundColor(if (i == 0) Color.WHITE else 0x66FFFFFF)
            bar.background = Ui.rounded(if (i == 0) Color.WHITE else 0x66FFFFFF, context.dpf(2))
            val lp = LinearLayout.LayoutParams(0, context.dp(3), 1f)
            lp.leftMargin = context.dp(2); lp.rightMargin = context.dp(2)
            noteProgress.addView(bar, lp)
        }
    }

    private fun updateNoteProgress() {
        for (i in 0 until noteProgress.childCount) {
            noteProgress.getChildAt(i).background = Ui.rounded(
                if (i == noteIndex) Color.WHITE else 0x66FFFFFF, context.dpf(2))
        }
    }

    private fun loadNoteImage() {
        val v = item ?: return
        val path = v.imageList.getOrNull(noteIndex) ?: return
        Glide.with(noteImage).load(Api.abs("/api/note-image/" + path))
            .placeholder(ColorDrawable(0xFF111111.toInt()))
            .error(ColorDrawable(0xFF111111.toInt()))
            .into(noteImage)
        updateNoteProgress()
    }

    private fun nextNote(byUser: Boolean) {
        val v = item ?: return
        if (v.imageList.size <= 1) return
        if (byUser) noteManual = true
        if (noteIndex >= v.imageList.size - 1) {
            noteIndex = 0
            if (active) Api.reportBehavior(v.id, "note_complete", 0.0)
        } else {
            noteIndex++
        }
        loadNoteImage()
        if (active && v.id > 0) Api.reportBehavior(v.id, "note_swipe", noteIndex.toDouble())
    }

    private fun prevNote(byUser: Boolean) {
        val v = item ?: return
        if (v.imageList.size <= 1) return
        if (byUser) noteManual = true
        noteIndex = if (noteIndex <= 0) v.imageList.size - 1 else noteIndex - 1
        loadNoteImage()
        if (active && v.id > 0) Api.reportBehavior(v.id, "note_swipe", noteIndex.toDouble())
    }

    private fun startNoteAuto() {
        stopNoteAuto()
        val v = item ?: return
        if (!v.isAlbum || v.imageList.size <= 1) return
        val r = object : Runnable {
            override fun run() {
                if (!active) return
                if (!manualPaused && !noteManual) nextNote(false)
                handler.postDelayed(this, 2000)
            }
        }
        noteAutoRunnable = r
        handler.postDelayed(r, 2000)
    }

    private fun stopNoteAuto() {
        noteAutoRunnable?.let { handler.removeCallbacks(it) }
        noteAutoRunnable = null
    }

    // ───────────────────────── 共用 ─────────────────────────

    fun applyChrome(clean: Boolean) {
        rightRail.visibility = if (clean) View.GONE else View.VISIBLE
        bottomInfo.visibility = if (clean) View.GONE else View.VISIBLE
        progressTrack.visibility = if (clean) View.GONE else if (manualPaused && item?.isVideo == true) View.VISIBLE else View.GONE
        musicDisc.visibility = if (clean) View.GONE else View.VISIBLE
        noteProgress.visibility = if (clean) View.GONE else if (item?.isAlbum == true && (item?.imageList?.size ?: 0) > 1) View.VISIBLE else View.GONE
    }

    fun refreshSound() {
        try { player?.volume = if (host.isSoundOn()) 1f else 0f } catch (e: Exception) {}
    }

    fun refreshFollowUi() {
        updateFollowUi()
    }

    fun isManuallyPaused(): Boolean = manualPaused

    private fun loadImg(iv: ImageView, path: String?, circle: Boolean = false) {
        val url = Api.abs(path)
        if (url.isEmpty()) {
            iv.setImageDrawable(ColorDrawable(0xFF242424.toInt()))
            return
        }
        var rb = Glide.with(iv).load(url)
            .placeholder(ColorDrawable(0xFF242424.toInt()))
            .error(ColorDrawable(0xFF242424.toInt()))
        if (circle) rb = rb.apply(RequestOptions().circleCrop())
        rb.into(iv)
    }

    private fun firstNonEmpty(vararg ss: String): String {
        for (s in ss) if (s.isNotBlank()) return s
        return ""
    }
}
