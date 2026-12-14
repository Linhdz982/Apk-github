package com.example.cauoverlay

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.*
import android.widget.*

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences
    private lateinit var root: LinearLayout
    private lateinit var bubble: TextView
    private lateinit var panel: LinearLayout
    private lateinit var info: TextView
    private lateinit var guess: TextView
    private lateinit var params: WindowManager.LayoutParams
    private val history = ArrayList<Char>() // 'T' = Tài, 'X' = Xỉu

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("cau", Context.MODE_PRIVATE)
        prefs.getString("h", "")!!.forEach { history.add(it) }
        val ch = "cau_overlay"
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel(ch, "Bong bóng", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, ch)
            .setContentTitle("Bong bóng ghi cầu đang chạy")
            .setSmallIcon(android.R.drawable.ic_menu_edit).build())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        buildUi()
        refresh()
    }

    private fun circle(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

    private fun buildUi() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bubble = TextView(this).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 14f
            background = circle(0xCC1976D2.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
        }
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(0xE6212121.toInt()) }
        }
        info = TextView(this).apply { setTextColor(Color.WHITE); textSize = 13f }
        panel.addView(info)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun btn(t: String, f: () -> Unit) = Button(this).apply {
            text = t; textSize = 12f; setOnClickListener { f(); refresh() }
        }
        row.addView(btn("Tài") { add('T') })
        row.addView(btn("Xỉu") { add('X') })
        row.addView(btn("Hoàn tác") { if (history.isNotEmpty()) history.removeAt(history.size - 1); save() })
        row.addView(btn("Xóa") { history.clear(); save() })
        panel.addView(row)
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        guess = TextView(this).apply { setTextColor(0xFFFFEB3B.toInt()); textSize = 13f; setPadding(dp(8), 0, 0, 0) }
        row2.addView(Button(this).apply {
            text = "Đoán vui"; textSize = 12f
            setOnClickListener {
                val n = history.size
                val g: String
                val how: String
                if (n >= 3 && history[n - 1] == history[n - 2] && history[n - 2] == history[n - 3]) {
                    g = if (history[n - 1] == 'T') "TÀI" else "XỈU"; how = "theo bệt"
                } else if (n >= 1) {
                    g = if (history[n - 1] == 'T') "XỈU" else "TÀI"; how = "theo 1-1"
                } else {
                    g = if (kotlin.random.Random.nextBoolean()) "TÀI" else "XỈU"; how = "ngẫu nhiên"
                }
                guess.text = "Gợi ý ($how): $g\n(Chỉ để vui, vẫn 50/50)"
            }
        })
        row2.addView(guess)
        panel.addView(row2)
        root.addView(bubble)
        root.addView(panel)

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 300 }

        var sx = 0; var sy = 0; var tx = 0f; var ty = 0f; var moved = false
        bubble.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = params.x; sy = params.y; tx = e.rawX; ty = e.rawY; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - tx).toInt(); val dy = (e.rawY - ty).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true
                    params.x = sx + dx; params.y = sy + dy
                    wm.updateViewLayout(root, params)
                }
                MotionEvent.ACTION_UP -> if (!moved) {
                    history.clear()
                    prefs.getString("h", "")!!.forEach { history.add(it) }
                    refresh()
                    panel.visibility = if (panel.visibility == View.GONE) View.VISIBLE else View.GONE
                }
            }
            true
        }
        wm.addView(root, params)
    }

    private fun add(c: Char) { history.add(c); if (history.size > 500) history.removeAt(0); save() }
    private fun save() { prefs.edit().putString("h", history.joinToString("")).apply() }

    private fun refresh() {
        val t = history.count { it == 'T' }; val x = history.count { it == 'X' }
        var streak = 0
        if (history.isNotEmpty()) {
            val last = history.last()
            for (i in history.indices.reversed()) { if (history[i] == last) streak++ else break }
        }
        val lastName = if (history.isEmpty()) "-" else if (history.last() == 'T') "Tài" else "Xỉu"
        bubble.text = if (history.isEmpty()) "Cầu" else "$lastName\n×$streak"
        val recent = history.takeLast(20).joinToString(" ")
        val total = (t + x).coerceAtLeast(1)
        var maxT = 0; var maxX = 0; var run = 0; var flips = 0
        for (i in history.indices) {
            run = if (i > 0 && history[i] == history[i - 1]) run + 1 else 1
            if (history[i] == 'T') maxT = maxOf(maxT, run) else maxX = maxOf(maxX, run)
            if (i > 0 && history[i] != history[i - 1]) flips++
        }
        val flipPct = if (history.size > 1) flips * 100 / (history.size - 1) else 0
        val last10 = history.takeLast(10)
        val t10 = last10.count { it == 'T' }
        val n = history.size
        val dev = if (n >= 10) Math.abs(t - n / 2.0) / (Math.sqrt(n.toDouble()) / 2.0) else 0.0
        val verdict = when {
            n < 10 -> "Chưa đủ dữ liệu (cần >= 10 phiên)"
            dev < 2.0 -> "Lệch Tài/Xỉu nằm trong mức dao động ngẫu nhiên bình thường"
            else -> "Lệch hơi nhiều, nhưng với ít phiên vẫn thường chỉ là may rủi"
        }
        info.text = "20 phiên gần nhất:\n${if (recent.isEmpty()) "(trống)" else recent}\n\n" +
            "Chuỗi hiện tại: $lastName ×$streak\n" +
            "Tài $t (${t * 100 / total}%) | Xỉu $x (${x * 100 / total}%)\n\n" +
            "PHÂN TÍCH\n" +
            "Bệt dài nhất: Tài $maxT | Xỉu $maxX\n" +
            "Tỉ lệ đổi chiều (1-1): $flipPct%\n" +
            "10 phiên gần nhất: Tài $t10 - Xỉu ${last10.size - t10}\n" +
            "$verdict\n\n" +
            "Xác suất phiên tới: Tài 50% - Xỉu 50%\n" +
            "(mỗi phiên độc lập, quá khứ không đổi được con số này)"
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::root.isInitialized) wm.removeView(root)
    }
}
