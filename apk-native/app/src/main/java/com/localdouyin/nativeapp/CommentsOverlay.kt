package com.localdouyin.nativeapp

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.widget.FrameLayout.LayoutParams
import org.json.JSONArray

/** 评论页（网页版留空，本次按抖音评论面板补齐；数据来自打包的 native_comments.json） */
class CommentsOverlay(context: Context) : FrameLayout(context) {

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main + kotlinx.coroutines.SupervisorJob())
    private val listBox = LinearLayout(context)
    private val countTv = TextView(context)
    private val input = EditText(context)
    private var current: FeedItem? = null
    var onHidden: (() -> Unit)? = null

    init {
        visibility = View.GONE
        setBackgroundColor(0x66000000)
        isClickable = true
        setOnClickListener { hide() }

        val panel = LinearLayout(context)
        panel.orientation = LinearLayout.VERTICAL
        panel.background = Ui.topRounded(Color.WHITE, context.dpf(16))
        panel.setPadding(0, context.dp(10), 0, Ui.safeBottomPx)
        panel.isClickable = true

        val bar = FrameLayout(context)
        countTv.text = "评论"
        countTv.setTextColor(Ui.DARK)
        countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        countTv.typeface = android.graphics.Typeface.DEFAULT_BOLD
        countTv.gravity = Gravity.CENTER
        bar.addView(countTv, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(44), Gravity.CENTER))
        val close = TextView(context)
        close.text = "✕"
        close.setTextColor(0xFF999999.toLong().toInt())
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        close.gravity = Gravity.CENTER
        close.setOnClickListener { hide() }
        bar.addView(close, LayoutParams(context.dp(44), context.dp(44), Gravity.END))
        panel.addView(bar)

        listBox.orientation = LinearLayout.VERTICAL
        val scroll = ScrollView(context)
        scroll.addView(listBox, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        panel.addView(scroll, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, context.dp(340)))

        val inputBar = LinearLayout(context)
        inputBar.orientation = LinearLayout.HORIZONTAL
        inputBar.gravity = Gravity.CENTER_VERTICAL
        inputBar.setPadding(context.dp(16), context.dp(8), context.dp(16), context.dp(8))
        input.hint = "留下你的精彩评论吧"
        input.setTextColor(Ui.DARK)
        input.setHintTextColor(0xFFAAAAAA.toLong().toInt())
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        input.background = Ui.gradient(0xFFF5F5F5.toLong().toInt(), context.dpf(20))
        input.setPadding(context.dp(16), context.dp(10), context.dp(16), context.dp(10))
        inputBar.addView(input, LinearLayout.LayoutParams(0, context.dp(40), 1f))
        val send = TextView(context)
        send.text = "发送"
        send.setTextColor(Ui.PINK)
        send.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        send.typeface = android.graphics.Typeface.DEFAULT_BOLD
        send.gravity = Gravity.CENTER
        send.setOnClickListener { submit() }
        inputBar.addView(send, LinearLayout.LayoutParams(context.dp(56), context.dp(40)))
        panel.addView(inputBar)

        addView(panel, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
    }

    fun show(item: FeedItem) {
        current = item
        val cs = NativeData.commentsFor(item.awemeId)
        val locals = localComments(item.id)
        val total = (item.commentCount + locals.size).coerceAtLeast(cs.size.toLong())
        countTv.text = "共 ${Ui.fmtNumWan(total)} 条评论"
        listBox.removeAllViews()
        if (cs.isEmpty() && locals.isEmpty()) {
            val empty = TextView(context)
            empty.text = "暂无评论，来抢沙发吧"
            empty.setTextColor(0xFF999999.toLong().toInt())
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            empty.gravity = Gravity.CENTER
            empty.setPadding(0, context.dp(60), 0, context.dp(60))
            listBox.addView(empty)
        } else {
            for (c in locals) addRow(c.nick, c.text, c.digg, c.time)
            for (c in cs) addRow(c.nick, c.text, c.digg, c.time * 1000)
        }
        visibility = View.VISIBLE
        translationY = context.dpf(200)
        animate().translationY(0f).setDuration(220).start()
    }

    private fun addRow(nick: String, text: String, digg: Long, timeMs: Long) {
        val row = LinearLayout(context)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(context.dp(16), context.dp(10), context.dp(16), context.dp(10))
        val av = ImageView(context)
        av.background = Ui.circle(0xFFEEEEEE.toLong().toInt())
        av.setImageResource(R.drawable.ic_secret)
        av.setColorFilter(0xFFBBBBBB.toLong().toInt())
        av.setPadding(context.dp(8), context.dp(8), context.dp(8), context.dp(8))
        row.addView(av, LinearLayout.LayoutParams(context.dp(36), context.dp(36)))
        val box = LinearLayout(context)
        box.orientation = LinearLayout.VERTICAL
        val n = TextView(context)
        n.text = nick.ifEmpty { "抖音用户" }
        n.setTextColor(0xFF999999.toLong().toInt())
        n.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        box.addView(n)
        val t = TextView(context)
        t.text = text
        t.setTextColor(Ui.DARK)
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        t.setLineSpacing(0f, 1.3f)
        box.addView(t, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = context.dp(4)
        })
        val time = TextView(context)
        time.text = if (timeMs > 0) android.text.format.DateFormat.format("MM-dd", timeMs).toString() else ""
        time.setTextColor(0xFFBBBBBB.toLong().toInt())
        time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        box.addView(time, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = context.dp(4)
        })
        row.addView(box, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = context.dp(12)
        })
        val like = TextView(context)
        like.text = "♡ ${Ui.fmtNum(digg)}"
        like.setTextColor(0xFF999999.toLong().toInt())
        like.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        like.gravity = Gravity.CENTER
        row.addView(like, LinearLayout.LayoutParams(context.dp(60), LayoutParams.WRAP_CONTENT))
        listBox.addView(row)
    }

    private fun submit() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) { Ui.toast(context, "请输入评论内容"); return }
        val v = current ?: return
        val arr = JSONArray(Prefs.get("local_comments", "[]"))
        arr.put(org.json.JSONObject().put("vid", v.id).put("text", text).put("time", System.currentTimeMillis()))
        Prefs.set("local_comments", arr.toString())
        input.setText("")
        show(v)
        Ui.toast(context, "评论已发表（本地）")
        Api.reportBehavior(v.id, "comment", 0.0)
    }

    private data class LC(val nick: String, val text: String, val digg: Long, val time: Long)
    private fun localComments(vid: Long): List<LC> {
        return try {
            val arr = JSONArray(Prefs.get("local_comments", "[]"))
            val l = ArrayList<LC>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optLong("vid") == vid) l.add(LC("我", o.optString("text"), 0, o.optLong("time")))
            }
            l
        } catch (e: Exception) { emptyList() }
    }

    fun hide() {
        visibility = View.GONE
        onHidden?.invoke()
    }

    fun handleBack(): Boolean {
        if (visibility == View.VISIBLE) { hide(); return true }
        return false
    }
}
