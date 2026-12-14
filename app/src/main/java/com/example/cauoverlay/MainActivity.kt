package com.example.cauoverlay

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        layout.addView(TextView(this).apply {
            text = "Bong bóng ghi cầu\nBấm Tài/Xỉu sau mỗi phiên để ghi lại. Chỉ thống kê quá khứ, không dự đoán."
            textSize = 16f
        })
        layout.addView(Button(this).apply {
            text = "Cấp quyền hiển thị trên ứng dụng khác"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            }
        })
        layout.addView(Button(this).apply {
            text = "Bật bong bóng"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Hãy cấp quyền trước", Toast.LENGTH_SHORT).show()
                } else startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
            }
        })
        layout.addView(Button(this).apply {
            text = "Tắt bong bóng"
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        })
        setContentView(layout)
    }
}
