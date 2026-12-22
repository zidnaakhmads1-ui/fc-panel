package com.flexpanel
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0A1018.toInt())
            setPadding(40, 60, 40, 40)
        }
        ll.addView(TextView(this).apply {
            text = "FC PANEL"; setTextColor(0xFFFFD166.toInt()); textSize = 22f
        })
        ll.addView(TextView(this).apply {
            text = "Aimbot · ESP · Fly Car · Kebal · Passive"
            setTextColor(0xFFB8D4FF.toInt()); textSize = 12f
        })
        ll.addView(Button(this).apply {
            text = "1. Grant OVERLAY"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this@MainActivity))
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        })
        ll.addView(Button(this).apply {
            text = "2. Start Panel"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this@MainActivity)) return@setOnClickListener
                val i = Intent(this@MainActivity, PanelService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            }
        })
        ll.addView(Button(this).apply {
            text = "3. Stop Panel"
            setOnClickListener { stopService(Intent(this@MainActivity, PanelService::class.java)) }
        })
        setContentView(ll)
    }
}
