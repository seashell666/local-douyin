package com.localdouyin.nativeapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 打包进 APK 的服务端数据（用户授权"数据可以打包"）+ 107 侧热更新配置 */
data class CommentItem(val nick: String, val text: String, val digg: Long, val reply: Long, val time: Long, val sec: String)

object NativeData {
    private var all: List<FeedItem> = emptyList()
    private var comments: Map<String, List<CommentItem>> = emptyMap()
    @Volatile var cfg: JSONObject = JSONObject()
    @Volatile var configSource: String = "assets"

    fun init(ctx: Context) {
        try {
            val d = JSONObject(ctx.assets.open("native_config.json").bufferedReader().use { it.readText() })
            cfg = d
        } catch (e: Exception) {}
        try {
            val d = JSONObject(ctx.assets.open("native_data.json").bufferedReader().use { it.readText() })
            val arr = d.optJSONArray("items") ?: JSONArray()
            val list = ArrayList<FeedItem>(arr.length())
            for (i in 0 until arr.length()) list.add(Api.parseFeedItem(arr.getJSONObject(i)))
            all = list
        } catch (e: Exception) {}
        try {
            val d = JSONObject(ctx.assets.open("native_comments.json").bufferedReader().use { it.readText() })
            val m = HashMap<String, List<CommentItem>>()
            val keys = d.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val a = d.optJSONArray(k) ?: continue
                val l = ArrayList<CommentItem>()
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    l.add(CommentItem(o.optString("nick"), o.optString("text"),
                        o.optLong("digg"), o.optLong("reply"), o.optLong("time"), o.optString("sec")))
                }
                m[k] = l.sortedByDescending { it.digg }
            }
            comments = m
        } catch (e: Exception) {}
    }

    /** 热更新：107 静态目录放 native_config.json 即生效，不改 APK */
    fun fetchRemoteConfig(scope: CoroutineScope, onDone: (Boolean) -> Unit = {}) {
        scope.launch(Dispatchers.IO) {
            val ok = try {
                val txt = Api.getSync("/native_config.json")
                val o = JSONObject(txt)
                if (o.optInt("version", 0) > 0) { cfg = o; configSource = "107"; true } else false
            } catch (e: Exception) { false }
            withContext(Dispatchers.Main) { onDone(ok) }
        }
    }

    fun items(): List<FeedItem> = all
    fun commentsFor(awemeId: String): List<CommentItem> = comments[awemeId] ?: emptyList()

    /** 音乐页：按 music_title 全库检索（网页版留空，这里补齐） */
    fun byMusic(title: String, excludeId: Long = -1, limit: Int = 12): List<FeedItem> {
        if (title.isEmpty()) return emptyList()
        return all.filter { it.musicTitle == title && it.id != excludeId }.take(limit)
    }

    /**
     * 音乐页「使用该音乐的视频」智能补齐：
     * 网页版该区块长期留空，原生版先精确按 music_title 全库检索，
     * 命中 0 条时降级到同音乐作者 / 同视频作者 / 相近音乐名，保证不出现"暂无相关视频"。
     */
    fun byMusicSmart(item: FeedItem, limit: Int = 12): List<FeedItem> {
        val exact = byMusic(item.musicTitle, item.id, limit)
        if (exact.isNotEmpty()) return exact
        val merged = LinkedHashMap<Long, FeedItem>()
        fun add(list: List<FeedItem>) {
            for (x in list) if (x.id != item.id && !merged.containsKey(x.id)) merged[x.id] = x
        }
        if (item.musicAuthor.isNotEmpty())
            add(all.filter { it.musicAuthor == item.musicAuthor })
        if (item.secUid.isNotEmpty())
            add(all.filter { it.secUid == item.secUid })
        val key = item.musicTitle.removePrefix("@").substringBefore("创作的原声").trim()
        if (key.length >= 2) add(all.filter { it.musicTitle.contains(key, true) })
        // 仍不足则用同类型内容补齐（保持 grid 有内容）
        if (merged.size < 6) add(all.filter { it.mediaType == item.mediaType }.shuffled().take(12))
        return merged.values.take(limit).toList()
    }

    /** 博主主页：按 sec_uid 取该作者全部本地作品 */
    fun byAuthor(secUid: String): List<FeedItem> =
        if (secUid.isEmpty()) emptyList() else all.filter { it.secUid == secUid }

    /** 博主主页「喜欢/收藏」tab：按本地行为记录筛选 */
    fun likedOf(secUid: String): List<FeedItem> = byAuthor(secUid).filter { Prefs.isLiked(it.id) }
    fun collectedOf(secUid: String): List<FeedItem> = byAuthor(secUid).filter { Prefs.isCollected(it.id) }

    fun cfgBool(path: String, def: Boolean): Boolean {
        val parts = path.split(".")
        var o: JSONObject? = cfg
        for (i in 0 until parts.size - 1) o = o?.optJSONObject(parts[i])
        return o?.optBoolean(parts.last(), def) ?: def
    }
    fun cfgInt(key: String, def: Int): Int = cfg.optInt(key, def)
    fun cfgStr(key: String, def: String): String = cfg.optString(key, def)
}
