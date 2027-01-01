package com.localdouyin.nativeapp

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Java/Kotlin 层震动波形（Linear P-55 / 巨坑 9、10）
 * 网页版受 navigator.vibrate 限制，原生可用 VibrationEffect.createWaveform 控制振幅。
 * 场景：弹菜单/头像/名称/分享 = 300ms，唱片 = 27ms；统一 [80] 风格单段，onCreate 预热服务。
 */
object NativeHaptics {
    private var vib: Vibrator? = null

    fun warm(ctx: Context) {
        try {
            vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (e: Exception) {}
    }

    /** ms: 时长；amplitude: 1..255，默认 180（"水滴咚"柔和单段） */
    fun play(ms: Long, amplitude: Int = 180) {
        val v = vib ?: return
        try {
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val a = amplitude.coerceIn(1, 255)
                v.vibrate(VibrationEffect.createWaveform(longArrayOf(ms), intArrayOf(a), -1))
            } else {
                @Suppress("DEPRECATION") v.vibrate(ms)
            }
        } catch (e: Exception) {}
    }
}
