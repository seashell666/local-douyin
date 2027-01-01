package com.localdouyin.nativeapp

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory

/**
 * 长按「我」tab → 自定义图标弹窗。
 * 网页版只做到弹窗，桌面图标未落地；原生层这里用 activity-alias 真正切换桌面图标（P-60/#44/#49/#50）。
 * 6 槽 UI：大正方形当前图标 + 两行三列小方块，第 1 个默认 2px 高亮，后 5 个空带加号，
 * 点加号从相册选图，选中高亮转移，只留【取消】【确认使用】。
 */
class IconPickerOverlay(private val act: MainActivity) : FrameLayout(act) {

    private val panel = LinearLayout(context)
    private val bigIv = ImageView(context)
    private val slots = ArrayList<FrameLayout>()
    private val slotIvs = ArrayList<ImageView>()
    private var selected = 0
    /** 每个槽对应的本地图片路径（槽 0 为默认图标，无文件） */
    private val paths = arrayOfNulls<String>(6)
    private val reqCode = 7717
    private var pickingSlot = 1

    init {
        visibility = View.GONE
        setBackgroundColor(0x66000000)
        setOnClickListener { hide() }

        panel.orientation = LinearLayout.VERTICAL
        panel.gravity = Gravity.CENTER_HORIZONTAL
        panel.background = Ui.rounded(0xFF262626.toInt(), context.dpf(18))
        panel.setPadding(context.dp(20), context.dp(22), context.dp(20), context.dp(18))
        panel.setOnClickListener { /* 吃掉点击，避免点面板关闭 */ }

        val title = TextView(context)
        title.text = "自定义图标"
        title.setTextColor(Color.WHITE)
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 17f)
        title.typeface = android.graphics.Typeface.DEFAULT_BOLD
        panel.addView(title, LinearLayout.LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = context.dp(4) })

        val sub = TextView(context)
        sub.text = "选择一张图片作为「我」与桌面图标"
        sub.setTextColor(0xFFAAAAAA.toInt())
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
        panel.addView(sub, LinearLayout.LayoutParams(
            LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = context.dp(18) })

        bigIv.scaleType = ImageView.ScaleType.CENTER_CROP
        bigIv.background = Ui.rounded(0xFF3A3A3A.toInt(), context.dpf(14))
        bigIv.clipToOutline = true
        bigIv.setImageResource(R.mipmap.ic_launcher)
        panel.addView(bigIv, LinearLayout.LayoutParams(context.dp(130), context.dp(130)).apply {
            bottomMargin = context.dp(20)
        })

        // 两行三列 6 槽
        val grid = LinearLayout(context)
        grid.orientation = LinearLayout.VERTICAL
        for (r in 0 until 2) {
            val row = LinearLayout(context)
            row.orientation = LinearLayout.HORIZONTAL
            for (c in 0 until 3) {
                val idx = r * 3 + c
                val box = FrameLayout(context)
                box.background = Ui.rounded(0x22FFFFFF, context.dpf(10), 0x00FFFFFF, 2f)
                val iv = ImageView(context)
                iv.scaleType = ImageView.ScaleType.CENTER_CROP
                iv.clipToOutline = true
                box.addView(iv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                val plus = TextView(context)
                plus.text = "+"
                plus.setTextColor(0xFFBBBBBB.toInt())
                plus.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 26f)
                plus.gravity = Gravity.CENTER
                box.addView(plus, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER))
                box.setOnClickListener {
                    if (idx == 0 || !paths[idx].isNullOrEmpty()) select(idx)
                    else { pickingSlot = idx; openGallery() }
                }
                slots.add(box); slotIvs.add(iv)
                row.addView(box, LinearLayout.LayoutParams(context.dp(62), context.dp(62)).apply {
                    if (c < 2) rightMargin = context.dp(14)
                })
            }
            grid.addView(row, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(14)
            })
        }
        panel.addView(grid)

        // 只留【取消】【确认使用】
        val btns = LinearLayout(context)
        btns.orientation = LinearLayout.HORIZONTAL
        btns.gravity = Gravity.CENTER_VERTICAL
        fun btn(text: String, accent: Boolean, onClick: () -> Unit): TextView {
            val t = TextView(context)
            t.text = text
            t.gravity = Gravity.CENTER
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            t.setTextColor(if (accent) Color.WHITE else 0xFFCCCCCC.toInt())
            t.background = if (accent) Ui.gradient(Ui.PINK, context.dpf(10))
            else Ui.rounded(0x22FFFFFF, context.dpf(10))
            t.setOnClickListener { onClick() }
            btns.addView(t, LinearLayout.LayoutParams(0, context.dp(42), 1f).apply {
                if (text == "取消") rightMargin = context.dp(10)
            })
            return t
        }
        btn("取消", false) { hide() }
        btn("确认使用", true) { confirm() }
        panel.addView(btns, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = context.dp(6)
        })

        addView(panel, LayoutParams(
            LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            leftMargin = context.dp(24); rightMargin = context.dp(24)
        })
        restore()
    }

    private fun restore() {
        selected = Prefs.get("icon_slot", "0").toIntOrNull()?.coerceIn(0, 5) ?: 0
        for (i in 1 until 6) {
            val p = Prefs.get("icon_path_$i", "")
            if (p.isNotEmpty() && java.io.File(p).exists()) paths[i] = p
        }
        refresh()
    }

    private fun select(idx: Int) {
        selected = idx
        NativeHaptics.play(30, 90)
        refresh()
    }

    private fun refresh() {
        for (i in 0 until 6) {
            val box = slots[i]
            val iv = slotIvs[i]
            val p = paths[i]
            if (i == 0) {
                iv.setImageResource(R.mipmap.ic_launcher)
                (box.getChildAt(1) as? TextView)?.visibility = View.GONE
            } else if (!p.isNullOrEmpty()) {
                val bmp = BitmapFactory.decodeFile(p)
                if (bmp != null) iv.setImageBitmap(bmp)
                (box.getChildAt(1) as? TextView)?.visibility = View.GONE
            } else {
                iv.setImageDrawable(null)
                (box.getChildAt(1) as? TextView)?.visibility = View.VISIBLE
            }
            box.background = if (i == selected)
                Ui.rounded(0x22FFFFFF, context.dpf(10), Ui.PINK, 2f)
            else Ui.rounded(0x22FFFFFF, context.dpf(10), 0x00FFFFFF, 2f)
        }
        val p = paths[selected]
        if (selected == 0) bigIv.setImageResource(R.mipmap.ic_launcher)
        else if (!p.isNullOrEmpty()) {
            BitmapFactory.decodeFile(p)?.let { bigIv.setImageBitmap(it) }
        } else bigIv.setImageResource(R.mipmap.ic_launcher)
    }

    private fun openGallery() {
        try {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            act.startActivityForResult(i, reqCode)
        } catch (e: Exception) { Ui.toast(act, "无法打开相册") }
    }

    fun onImageResult(uri: Uri?) {
        uri ?: return
        try {
            act.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {}
        val out = java.io.File(act.filesDir, "tab_icon_$pickingSlot.png")
        try {
            act.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            }
            paths[pickingSlot] = out.absolutePath
            Prefs.set("icon_path_$pickingSlot", out.absolutePath)
            select(pickingSlot)
        } catch (e: Exception) { Ui.toast(act, "读取图片失败") }
    }

    private fun confirm() {
        val p = paths[selected]
        Prefs.set("icon_slot", selected.toString())
        act.setMeTabIcon(if (selected == 0) null else p)
        switchLauncherIcon(selected)
        Ui.toast(act, if (selected == 0) "已恢复默认图标" else "图标已更换")
        hide()
    }

    /** 真正切换桌面图标：启用目标 alias，禁用其余 alias */
    private fun switchLauncherIcon(slot: Int) {
        val pm = act.packageManager
        for (i in 0 until 6) {
            val cn = ComponentName(act, "com.localdouyin.nativeapp.Icon$i")
            try {
                pm.setComponentEnabledSetting(cn,
                    if (i == slot) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP)
            } catch (e: Exception) {}
        }
    }

    fun show() {
        restore()
        visibility = View.VISIBLE
        alpha = 0f
        animate().alpha(1f).setDuration(180).start()
    }

    fun hide() {
        if (visibility != View.VISIBLE) return
        animate().alpha(0f).setDuration(150).withEndAction { visibility = View.GONE }.start()
    }

    fun handleBack(): Boolean {
        if (visibility != View.VISIBLE) return false
        hide(); return true
    }
}
