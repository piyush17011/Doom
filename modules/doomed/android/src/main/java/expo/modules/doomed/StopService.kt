package expo.modules.doomed

import android.app.*
import android.content.*
import android.graphics.Color
import android.os.*
import android.view.*
import android.widget.*

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(c: Context, i: Intent) {
    if (i.action == Intent.ACTION_BOOT_COMPLETED && prefs(c).getBoolean("on", false))
      c.startForegroundService(Intent(c, StopService::class.java))
  }
}

class StopService : Service() {
  private val handler = Handler(Looper.getMainLooper())
  private var lock: View? = null
  private var warned = false
  private val windows by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }

  private val tick = object : Runnable {
    override fun run() {
      if ((getSystemService(POWER_SERVICE) as PowerManager).isInteractive) check()
      handler.postDelayed(this, 1000)
    }
  }

  private var sat = 0L
  private var lastIn = 0L
  private var timer: TextView? = null

  private fun home() = startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

  private fun check() {
    applyPending(this)
    val p = prefs(this)
    val up = SystemClock.elapsedRealtime()
    p.edit().putLong("beat", up).apply()
    val apps = p.getStringSet("apps", emptySet())!!
    val usage = readUsage(this)
    record(this, usage)
    val inside = usage.open.any { it in apps }
    if (up - lastIn > 60000) sat = 0
    if (inside) { if (up - lastIn < 3000) sat += up - lastIn; lastIn = up }
    if (!p.getBoolean("hard", true)) return hide()
    val t = now(this)
    var until = p.getLong("until", 0)
    val free = p.getString("freeDay", "") == day(this).toString()
    if (t >= until && inside && !free) {
      val daily = p.getInt("limit", 45) * 60000L - apps.sumOf { usage.perApp[it] ?: 0L }
      val sitting = if (p.getBoolean("session", false)) p.getInt("after", 20) * 60000L - sat else Long.MAX_VALUE
      val left = minOf(daily, sitting)
      if (left in 1..60000 && !warned) { warned = true; Toast.makeText(this, "1 minute left", Toast.LENGTH_LONG).show() }
      if (left > 60000) warned = false
      if (left <= 0) {
        until = if (daily <= 0) nextMidnight(this) else t + p.getInt("lockMin", 60) * 60000L
        p.edit().putLong("until", until).apply()
        sat = 0
        home()
        return
      }
    }
    if (t < until && inside) {
      show()
      val s = (until - t) / 1000
      timer?.text = "Locked\n%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
    } else hide()
  }

  private fun show() {
    if (lock != null) return
    val view = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER
      setPadding(60, 60, 60, 60)
      setBackgroundColor(Color.BLACK)
    }
    timer = TextView(this).apply { textSize = 32f; gravity = Gravity.CENTER; setTextColor(Color.WHITE) }
    view.addView(timer)
    view.addView(Button(this).apply { text = "Go to home screen"; setOnClickListener { home() } })
    if (prefs(this).contains("pin")) {
      val pin = EditText(this).apply {
        hint = "Friend PIN"
        setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
      }
      view.addView(pin)
      view.addView(Button(this).apply {
        text = "Unlock"
        setOnClickListener {
          if (checkPin(context, pin.text.toString())) {
            prefs(context).edit().putLong("until", 0).putString("freeDay", day(context).toString()).apply()
            hide()
          } else pin.error = "Wrong PIN"
        }
      })
    }
    windows.addView(view, WindowManager.LayoutParams(-1, -1,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, 0, android.graphics.PixelFormat.OPAQUE))
    lock = view
  }

  private fun hide() {
    lock?.let { windows.removeView(it) }
    lock = null
  }

  override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
    getSystemService(NotificationManager::class.java)
      .createNotificationChannel(NotificationChannel("stop", "Hard Stop", NotificationManager.IMPORTANCE_LOW))
    startForeground(1, Notification.Builder(this, "stop")
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle("Hard Stop is on").build())
    handler.removeCallbacks(tick)
    handler.post(tick)
    return START_STICKY
  }

  override fun onDestroy() { handler.removeCallbacks(tick); hide() }
  override fun onBind(intent: Intent?): IBinder? = null
}
