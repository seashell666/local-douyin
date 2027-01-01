package com.localdouyin.nativeapp

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

// ───────────────────────── 模型 ─────────────────────────

data class FeedItem(
    val id: Long,
    val awemeId: String,
    val title: String,
    val author: String,
    val secUid: String,
    val avatarUrl: String,
    val coverUrl: String,
    val mediaType: String,
    val isNote: Boolean,
    val imageList: List<String>,
    val musicTitle: String,
    val musicAuthor: String,
    val musicCover: String,
    val musicFile: String,
    val durationMs: Double,
    val likeCount: Long,
    val commentCount: Long,
    val collectCount: Long,
    val shareCount: Long,
    val url: String,
    val isMy: Boolean = false
) {
    val isAudio: Boolean get() = mediaType == "audio"
    val isAlbum: Boolean get() = isNote || mediaType == "album"
    val isVideo: Boolean get() = !isAudio && !isAlbum
    val durationSec: Double get() = if (durationMs > 1000) durationMs / 1000.0 else durationMs
}

data class Author(
    val secUid: String,
    val nickname: String,
    val uniqueId: String,
    val avatarUrl: String,
    val signature: String,
    val followerCount: Long,
    val followingCount: Long,
    val totalFavorited: Long,
    val ipLocation: String,
    val coverUrl: String,
    val isFollowing: Boolean,
    val localVideoCount: Int
)

data class Peer(val peerId: Long, val nickname: String, val secUid: String, val avatar: String, val weight: Double)

data class FriendItem(val secUid: String, val nickname: String, val avatar: String, val uniqueId: String)

// ───────────────────────── 本地偏好 ─────────────────────────

object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        sp = ctx.getSharedPreferences("localdouyin_native", Context.MODE_PRIVATE)
    }

    private fun strSet(key: String): MutableSet<String> =
        HashSet(sp.getStringSet(key, emptySet()) ?: emptySet())

    private fun saveSet(key: String, set: Set<String>) {
        sp.edit().putStringSet(key, HashSet(set)).apply()
    }

    fun isLiked(id: Long) = strSet("liked_ids").contains(id.toString())
    fun setLiked(id: Long, on: Boolean) {
        val s = strSet("liked_ids"); if (on) s.add(id.toString()) else s.remove(id.toString()); saveSet("liked_ids", s)
    }

    fun isCollected(id: Long) = strSet("collected_ids").contains(id.toString())
    fun setCollected(id: Long, on: Boolean) {
        val s = strSet("collected_ids"); if (on) s.add(id.toString()) else s.remove(id.toString()); saveSet("collected_ids", s)
    }

    fun isFollowing(secUid: String): Boolean {
        if (secUid.isEmpty()) return false
        return try {
            JSONObject(sp.getString("following_json", "{}") ?: "{}").optBoolean(secUid, false)
        } catch (e: Exception) { false }
    }

    fun setFollowing(secUid: String, on: Boolean) {
        if (secUid.isEmpty()) return
        try {
            val o = JSONObject(sp.getString("following_json", "{}") ?: "{}")
            o.put(secUid, on)
            sp.edit().putString("following_json", o.toString()).apply()
        } catch (e: Exception) {}
    }

    // feedback: vid -> set of kinds
    private fun feedbackMap(): JSONObject = try {
        JSONObject(sp.getString("feedback_json", "{}") ?: "{}")
    } catch (e: Exception) { JSONObject() }

    fun hasFeedback(vid: Long, kind: String): Boolean {
        val o = feedbackMap().optJSONObject(vid.toString()) ?: return false
        return o.optBoolean(kind, false)
    }

    fun setFeedback(vid: Long, kind: String, on: Boolean) {
        val all = feedbackMap()
        val key = vid.toString()
        val o = all.optJSONObject(key) ?: JSONObject()
        if (on) o.put(kind, true) else o.remove(kind)
        if (o.length() == 0) all.remove(key) else all.put(key, o)
        sp.edit().putString("feedback_json", all.toString()).apply()
    }

    // 设置项（同时同步到 107 /api/settings）
    fun get(key: String, def: String = ""): String = sp.getString(key, def) ?: def
    fun set(key: String, value: String) = sp.edit().putString(key, value).apply()

    fun getBaseUrl(): String = get("base_url", "http://192.168.0.107:8000").trimEnd('/')
    fun setBaseUrl(v: String) = set("base_url", v.trimEnd('/'))

    fun clearAll() {
        sp.edit().clear().apply()
    }
}

// ───────────────────────── 网络 API ─────────────────────────

object Api {
    var baseUrl: String = "http://192.168.0.107:8000"

    fun init() { baseUrl = Prefs.getBaseUrl() }

    fun abs(path: String?): String {
        if (path.isNullOrEmpty()) return ""
        return when {
            path.startsWith("http://") || path.startsWith("https://") -> path
            path.startsWith("/") -> baseUrl + path
            else -> "$baseUrl/$path"
        }
    }

    private fun readAll(c: HttpURLConnection): String {
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val txt = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        c.disconnect()
        if (code !in 200..299) throw IOException("HTTP $code: ${txt.take(200)}")
        return txt
    }

    fun getSync(path: String): String {
        val c = URL(abs(path)).openConnection() as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = 15000
        c.requestMethod = "GET"
        c.setRequestProperty("Accept", "application/json")
        return readAll(c)
    }

    fun postSync(path: String, body: JSONObject): String {
        val c = URL(abs(path)).openConnection() as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = 15000
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        return readAll(c)
    }

    suspend fun fetchFeed(offset: Int, limit: Int, mode: String = "customer1"): Pair<List<FeedItem>, Boolean> =
        withContext(Dispatchers.IO) {
            val modeParam = if (mode == "customer1") "&mode=customer1" else ""
            val txt = getSync("/api/videos?offset=$offset&limit=$limit$modeParam")
            val o = JSONObject(txt)
            val arr = o.optJSONArray("items") ?: JSONArray()
            val list = ArrayList<FeedItem>()
            for (i in 0 until arr.length()) list.add(parseFeedItem(arr.getJSONObject(i)))
            list to o.optBoolean("has_more", false)
        }

    suspend fun fetchMyPosts(): List<FeedItem> = withContext(Dispatchers.IO) {
        val txt = getSync("/my_posts.json?cv=" + System.currentTimeMillis())
        val arr = JSONArray(txt)
        val list = ArrayList<FeedItem>()
        for (i in 0 until arr.length()) list.add(parseMyPost(arr.getJSONObject(i)))
        list
    }

    suspend fun fetchSettings(): Map<String, String> = withContext(Dispatchers.IO) {
        val out = HashMap<String, String>()
        try {
            val o = JSONObject(getSync("/api/settings"))
            val it = o.keys()
            while (it.hasNext()) { val k = it.next(); out[k] = o.optString(k, "") }
        } catch (e: Exception) {}
        out
    }

    suspend fun saveSettings(map: Map<String, String>): Boolean = withContext(Dispatchers.IO) {
        try {
            val o = JSONObject()
            for ((k, v) in map) o.put(k, v)
            postSync("/api/settings", o)
            true
        } catch (e: Exception) { false }
    }

    suspend fun fetchAuthor(secUid: String): Author = withContext(Dispatchers.IO) {
        val o = JSONObject(getSync("/api/authors/" + URLEncoder.encode(secUid, "UTF-8")))
        parseAuthor(o)
    }

    suspend fun fetchAuthorVideos(secUid: String): List<FeedItem> = withContext(Dispatchers.IO) {
        val txt = getSync("/api/authors/" + URLEncoder.encode(secUid, "UTF-8") + "/videos?limit=50")
        val o = JSONObject(txt)
        val arr = o.optJSONArray("items") ?: JSONArray()
        val list = ArrayList<FeedItem>()
        for (i in 0 until arr.length()) {
            val it = arr.getJSONObject(i)
            val id = it.optLong("id", 0)
            list.add(
                FeedItem(
                    id = id, awemeId = it.optString("aweme_id", ""), title = it.optString("title", ""),
                    author = it.optString("author", ""), secUid = secUid, avatarUrl = "", coverUrl = "",
                    mediaType = "video", isNote = false, imageList = emptyList(),
                    musicTitle = "", musicAuthor = "", musicCover = "", musicFile = "",
                    durationMs = 0.0, likeCount = it.optLong("like_count", 0),
                    commentCount = it.optLong("comment_count", 0), collectCount = it.optLong("collect_count", 0),
                    shareCount = 0, url = "/api/videos/$id/stream"
                )
            )
        }
        list
    }

    suspend fun toggleFollow(secUid: String): Boolean? = withContext(Dispatchers.IO) {
        try {
            val o = JSONObject(postSync("/api/authors/" + URLEncoder.encode(secUid, "UTF-8") + "/follow", JSONObject()))
            o.optBoolean("is_following", false)
        } catch (e: Exception) { null }
    }

    suspend fun fetchVideoPeers(vid: Long): List<Peer> = withContext(Dispatchers.IO) {
        try {
            val o = JSONObject(getSync("/api/videos/$vid/peers"))
            val arr = o.optJSONArray("items") ?: JSONArray()
            val list = ArrayList<Peer>()
            for (i in 0 until arr.length()) {
                val it = arr.getJSONObject(i)
                list.add(
                    Peer(
                        it.optLong("peer_id", 0), it.optString("nickname", ""),
                        it.optString("sec_uid", ""), it.optString("avatar", ""), it.optDouble("weight", 0.0)
                    )
                )
            }
            list
        } catch (e: Exception) { emptyList() }
    }

    suspend fun fetchFriends(): List<FriendItem> = withContext(Dispatchers.IO) {
        try {
            val o = JSONObject(getSync("/api/friends"))
            val arr = o.optJSONArray("items") ?: JSONArray()
            val list = ArrayList<FriendItem>()
            for (i in 0 until arr.length()) {
                val it = arr.getJSONObject(i)
                list.add(
                    FriendItem(
                        it.optString("sec_uid", ""), it.optString("nickname", ""),
                        it.optString("avatar", ""), it.optString("unique_id", "")
                    )
                )
            }
            list
        } catch (e: Exception) { emptyList() }
    }

    /** 行为上报（幂等失败无妨，后台线程发送） */
    fun reportBehavior(videoId: Long, eventType: String, position: Double = 0.0, duration: Double = 0.0, metadata: String? = null) {
        if (videoId <= 0) return
        Thread {
            try {
                val body = JSONObject()
                body.put("user_id", "local_user")
                body.put("video_id", videoId)
                body.put("event_type", eventType)
                body.put("position", position)
                body.put("duration", duration)
                body.put("session_id", "sess_" + System.currentTimeMillis())
                body.put("algorithm_ver", "v001")
                if (metadata != null) body.put("metadata", metadata)
                postSync("/api/behavior", body)
            } catch (e: Exception) {}
        }.start()
    }

    fun parseFeedItem(o: JSONObject): FeedItem {
        val url = o.optString("url", "").ifEmpty { "/api/videos/${o.optLong("id")}/stream" }
        val imgs = ArrayList<String>()
        val rawImgs = o.optString("image_list", "[]")
        try {
            val arr = JSONArray(rawImgs)
            for (i in 0 until arr.length()) imgs.add(arr.optString(i))
        } catch (e: Exception) {}
        val isNote = o.optBoolean("is_note", false)
        val mt = o.optString("media_type", if (isNote) "album" else "video")
        return FeedItem(
            id = o.optLong("id", 0),
            awemeId = o.optString("aweme_id", ""),
            title = o.optString("title", ""),
            author = o.optString("author", ""),
            secUid = o.optString("sec_uid", ""),
            avatarUrl = o.optString("avatar_url", ""),
            coverUrl = o.optString("cover_url", ""),
            mediaType = mt,
            isNote = isNote,
            imageList = imgs,
            musicTitle = o.optString("music_title", ""),
            musicAuthor = o.optString("music_author", ""),
            musicCover = o.optString("music_cover", ""),
            musicFile = o.optString("music_file", ""),
            durationMs = o.optDouble("duration", 0.0),
            likeCount = o.optLong("like_count", 0),
            commentCount = o.optLong("comment_count", 0),
            collectCount = o.optLong("collect_count", 0),
            shareCount = if (o.has("share_count")) o.optLong("share_count", 0) else -1,
            url = url
        )
    }

    private fun parseMyPost(o: JSONObject): FeedItem {
        val awemeId = o.optString("aweme_id", "")
        val author = o.optJSONObject("author") ?: JSONObject()
        val stats = o.optJSONObject("stats") ?: JSONObject()
        return FeedItem(
            id = 0,
            awemeId = awemeId,
            title = o.optString("desc", ""),
            author = author.optString("nickname", "我"),
            secUid = author.optString("sec_uid", ""),
            avatarUrl = author.optString("avatar", ""),
            coverUrl = o.optString("cover", ""),
            mediaType = "video", isNote = false, imageList = emptyList(),
            musicTitle = "", musicAuthor = "", musicCover = "", musicFile = "",
            durationMs = o.optDouble("duration", 0.0),
            likeCount = stats.optLong("digg", 0),
            commentCount = stats.optLong("comment", 0),
            collectCount = stats.optLong("collect", 0),
            shareCount = stats.optLong("share", 0),
            url = "/api/my/works/$awemeId/stream",
            isMy = true
        )
    }

    private fun parseAuthor(o: JSONObject): Author = Author(
        secUid = o.optString("sec_uid", ""),
        nickname = o.optString("nickname", ""),
        uniqueId = o.optString("unique_id", ""),
        avatarUrl = o.optString("avatar_url", ""),
        signature = o.optString("signature", ""),
        followerCount = o.optLong("follower_count", 0),
        followingCount = o.optLong("following_count", 0),
        totalFavorited = o.optLong("total_favorited", 0),
        ipLocation = o.optString("ip_location", ""),
        coverUrl = o.optString("cover_url", ""),
        isFollowing = o.optBoolean("is_following", false),
        localVideoCount = o.optInt("local_video_count", 0)
    )
}

// ───────────────────────── UI 工具 ─────────────────────────

object Ui {
    const val PINK = 0xFFFE2C55.toLong().toInt()
    const val DARK = 0xFF161823.toLong().toInt()
    var safeBottomPx: Int = 0
    const val YELLOW = 0xFFFFC107.toLong().toInt()
    const val PURPLE = 0xFF8B008B.toLong().toInt()
    const val GREEN = 0xFF34C759.toLong().toInt()
    const val WHITE = Color.WHITE
    const val TXT_DIM = 0xFFAAAAAA.toLong().toInt()
    const val TXT_GRAY = 0xFF888888.toLong().toInt()

    private val main = Handler(Looper.getMainLooper())

    fun runOnUi(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    // 与网页版 fmtNum 一致：>=10000 用 "w"，1 位小数去 .0
    fun fmtNum(n: Long): String {
        val v = n.toDouble()
        return if (v >= 10000) String.format(Locale.US, "%.1f", v / 10000.0).trimEnd('0').trimEnd('.') + "w"
        else n.toString()
    }

    // 博主主页统计用：>=10000 用 "万"
    fun fmtNumWan(n: Long): String {
        val v = n.toDouble()
        return if (v >= 10000) String.format(Locale.US, "%.1f", v / 10000.0).trimEnd('0').trimEnd('.') + "万"
        else n.toString()
    }

    fun fmtTime(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val m = total / 60
        val s = total % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun circle(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    fun gradient(color: Int, radiusDp: Float): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.setColor(color)
        d.cornerRadius = radiusDp
        return d
    }

    fun rounded(color: Int, radiusDp: Float, strokeColor: Int? = null, strokeWidthDp: Float = 1f): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.setColor(color)
        d.cornerRadius = radiusDp
        if (strokeColor != null) d.setStroke(strokeWidthDp.toInt().coerceAtLeast(1), strokeColor)
        return d
    }

    fun topRounded(color: Int, radiusDp: Float): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.setColor(color)
        d.cornerRadii = floatArrayOf(radiusDp, radiusDp, radiusDp, radiusDp, 0f, 0f, 0f, 0f)
        return d
    }

    fun toast(ctx: Context, msg: String) {
        main.post { Toast.makeText(ctx.applicationContext, msg, Toast.LENGTH_SHORT).show() }
    }
}

fun Context.dp(v: Number): Int = (v.toFloat() * resources.displayMetrics.density + 0.5f).toInt()
fun Context.dpf(v: Number): Float = v.toFloat() * resources.displayMetrics.density
