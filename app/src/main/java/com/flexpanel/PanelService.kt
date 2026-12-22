package com.flexpanel
import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket

object State {
    @Volatile var aimbotOn = false
    @Volatile var aimFov = 160
    @Volatile var aimSmooth = 0.15f
    @Volatile var aimJitter = 0.35f
    @Volatile var espPlayerOn = false
    @Volatile var espMax = 250
    @Volatile var espBox = true
    @Volatile var flyCarOn = false
    @Volatile var flyHeight = 30
    @Volatile var kebalOn = false
    @Volatile var passiveOn = false
    @Volatile var px = 0f; @Volatile var py = 0f; @Volatile var pz = 0f
    @Volatile var actors = 0
    @Volatile var fps = 0
    fun toJson(): String {
        val j = JSONObject()
        j.put("aimbotOn", aimbotOn); j.put("aimFov", aimFov)
        j.put("aimSmooth", aimSmooth.toDouble()); j.put("aimJitter", aimJitter.toDouble())
        j.put("espPlayerOn", espPlayerOn); j.put("espMax", espMax); j.put("espBox", espBox)
        j.put("flyCarOn", flyCarOn); j.put("flyHeight", flyHeight)
        j.put("kebalOn", kebalOn); j.put("passiveOn", passiveOn)
        j.put("px", px.toDouble()); j.put("py", py.toDouble()); j.put("pz", pz.toDouble())
        j.put("actors", actors); j.put("fps", fps)
        return j.toString()
    }
}

class PanelService : Service() {
    private var wm: WindowManager? = null
    private var root: View? = null
    private var server: ServerSocket? = null
    private var serverThread: Thread? = null
    private lateinit var tvStatus: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            tvStatus.text = "FPS ${State.fps} · actors ${State.actors} · pos ${"%.0f".format(State.px)},${"%.0f".format(State.py)}"
            handler.postDelayed(this, 500)
        }
    }
    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(1, buildNotif())
        startHttp()
        buildPanel()
        handler.post(ticker)
    }
    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        try { server?.close() } catch (_: Exception) {}
        serverThread?.interrupt()
        root?.let { v -> try { wm?.removeView(v) } catch (_: Exception) {} }
        super.onDestroy()
    }
    private fun buildNotif(): Notification {
        val chId = "fcpanel"
        if (Build.VERSION.SDK_INT >= 26) {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(NotificationChannel(chId, "FC Panel", NotificationManager.IMPORTANCE_LOW))
        }
        return Notification.Builder(this, chId)
            .setContentTitle("FC Panel aktif").setContentText("Port 8848")
            .setSmallIcon(android.R.drawable.ic_menu_compass).setOngoing(true).build()
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun makeToggle(text: String, get: () -> Boolean, set: (Boolean) -> Unit): TextView {
        val tv = TextView(this).apply {
            this.text = text; textSize = 11f; gravity = Gravity.CENTER
            setPadding(dp(8), dp(10), dp(8), dp(10)); setTextColor(Color.WHITE)
        }
        fun paint() {
            val a = get()
            tv.background = GradientDrawable().apply {
                cornerRadius = dp(4).toFloat()
                setColor(if (a) Color.parseColor("#FF8A3D") else Color.parseColor("#1E2A44"))
                setStroke(dp(1), if (a) Color.parseColor("#FFD166") else Color.parseColor("#2E4A78"))
            }
        }
        paint()
        tv.setOnClickListener { set(!get()); paint() }
        return tv
    }
    private fun buildPanel() {
        val scroll = ScrollView(this)
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#EE0D1420"))
                setStroke(dp(1), Color.parseColor("#2E4A78"))
            }
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        head.addView(TextView(this).apply {
            text = "FC PANEL"; textSize = 12f; setTextColor(Color.parseColor("#FFD166"))
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        head.addView(TextView(this).apply {
            text = "×"; textSize = 18f; setTextColor(Color.parseColor("#FF4D6A"))
            setPadding(dp(8), 0, dp(8), 0); setOnClickListener { stopSelf() }
        })
        c.addView(head)
        tvStatus = TextView(this).apply {
            text = "status: init"; textSize = 10f
            setTextColor(Color.parseColor("#9AB8FF"))
            setPadding(0, dp(4), 0, dp(6))
        }
        c.addView(tvStatus)
        fun row(vararg v: View) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            v.forEachIndexed { i, x ->
                val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                lp.marginStart = if (i == 0) 0 else dp(4)
                r.addView(x, lp)
            }
            c.addView(r)
        }
        row(
            makeToggle("AIMBOT", { State.aimbotOn }, { State.aimbotOn = it }),
            makeToggle("ESP PLAYER", { State.espPlayerOn }, { State.espPlayerOn = it })
        )
        row(
            makeToggle("FLY CAR", { State.flyCarOn }, { State.flyCarOn = it }),
            makeToggle("KEBAL", { State.kebalOn }, { State.kebalOn = it })
        )
        row(
            makeToggle("PASSIVE ON", { State.passiveOn }, { State.passiveOn = it }),
            makeToggle("ESP BOX", { State.espBox }, { State.espBox = it })
        )
        val lFov = TextView(this).apply {
            text = "FOV ${State.aimFov}"; textSize = 10f
            setTextColor(Color.parseColor("#9AB8FF")); setPadding(0, dp(8), 0, 0)
        }
        val sbFov = SeekBar(this).apply {
            max = 360; progress = State.aimFov
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    State.aimFov = p; lFov.text = "FOV $p"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        c.addView(lFov); c.addView(sbFov)
        val lFly = TextView(this).apply {
            text = "FLY HEIGHT ${State.flyHeight}"; textSize = 10f
            setTextColor(Color.parseColor("#9AB8FF")); setPadding(0, dp(8), 0, 0)
        }
        val sbFly = SeekBar(this).apply {
            max = 200; progress = State.flyHeight
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) {
                    State.flyHeight = p; lFly.text = "FLY HEIGHT $p"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        c.addView(lFly); c.addView(sbFly)
        scroll.addView(c)
        root = scroll
        wm?.addView(scroll, WindowManager.LayoutParams(
            dp(280), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 20; y = 120 })
    }
    private fun startHttp() {
        serverThread = Thread {
            try {
                server = ServerSocket(8848)
                while (!Thread.currentThread().isInterrupted) {
                    val s = server?.accept() ?: break
                    handleClient(s)
                }
            } catch (_: Exception) {}
        }.also { it.start() }
    }
    private fun handleClient(s: Socket) {
        try {
            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
            val req = reader.readLine() ?: run { s.close(); return }
            val uri = req.split(" ").getOrNull(1) ?: "/"
            var len = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.lowercase().startsWith("content-length:"))
                    len = line.substring(15).trim().toIntOrNull() ?: 0
            }
            val body = if (len > 0) {
                val buf = CharArray(len); var r = 0
                while (r < len) {
                    val n = reader.read(buf, r, len - r); if (n < 0) break; r += n
                }
                String(buf, 0, r)
            } else ""
            val json = when (uri) {
                "/ctl" -> State.toJson()
                "/status" -> try {
                    val j = JSONObject(body.ifEmpty { "{}" })
                    State.px = j.optDouble("px", 0.0).toFloat()
                    State.py = j.optDouble("py", 0.0).toFloat()
                    State.pz = j.optDouble("pz", 0.0).toFloat()
                    State.actors = j.optInt("actors", 0)
                    State.fps = j.optInt("fps", 0)
                    "{\"ok\":true}"
                } catch (_: Exception) { "{\"ok\":false}" }
                else -> "{\"error\":\"404\"}"
            }
            val resp = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                "Content-Length: ${json.toByteArray().size}\r\nConnection: close\r\n\r\n$json"
            s.getOutputStream().write(resp.toByteArray())
            s.getOutputStream().flush()
            s.close()
        } catch (_: Exception) {
            try { s.close() } catch (_: Exception) {}
        }
    }
}
