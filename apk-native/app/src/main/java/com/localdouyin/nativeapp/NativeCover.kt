package com.localdouyin.nativeapp

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.widget.ImageView
import java.util.Collections

/**
 * 打包封面：网页版 cover_url 是抖音带签名外链，2026-10 已过期；
 * 107 本地 /api/music-cover/{aweme_id}.jpg 有 114 张真实封面，已打包进 assets/covers/。
 * 这里用 ImageDecoder 解 HEIC（API 28+），异步 + 内存缓存，失败时交回调用方画占位。
 */
object NativeCover {
    private val mem = Collections.synchronizedMap(
        object : LinkedHashMap<String, Bitmap?>(96, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap?>?): Boolean = size > 96
        })

    /** 同步判断是否已有打包封面（用于决定是否显示标题占位） */
    fun has(awemeId: String): Boolean = mem[awemeId] != null

    fun decode(ctx: android.content.Context, awemeId: String): Bitmap? {
        if (awemeId.isEmpty()) return null
        if (mem.containsKey(awemeId)) return mem[awemeId]
        val b = try {
            val path = "covers/$awemeId.jpg"
            ctx.assets.open(path).close() // 先确认存在，避免 ImageDecoder 抛错刷日志
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(ctx.assets, path)
                ImageDecoder.decodeBitmap(src) { d, _, _ -> d.setTargetSampleSize(2) }
            } else {
                android.graphics.BitmapFactory.decodeStream(ctx.assets.open(path))
            }
        } catch (e: Exception) { null }
        mem[awemeId] = b
        return b
    }

    /** 异步加载打包封面；失败或不存在时回调 fallback 画占位 */
    fun load(iv: ImageView, awemeId: String, fallback: () -> Unit) {
        iv.setTag(R.id.cover_token, awemeId)
        if (awemeId.isEmpty()) { fallback(); return }
        val cached = mem[awemeId]
        if (cached != null) { iv.setImageBitmap(cached); return }
        if (mem.containsKey(awemeId)) { fallback(); return }
        Thread {
            val b = decode(iv.context, awemeId)
            Ui.runOnUi {
                if (iv.getTag(R.id.cover_token) == awemeId) {
                    if (b != null) iv.setImageBitmap(b) else fallback()
                }
            }
        }.start()
    }
}
