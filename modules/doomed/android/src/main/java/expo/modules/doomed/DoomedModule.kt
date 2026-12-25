package expo.modules.doomed

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.provider.Settings
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import android.os.SystemClock
import org.json.JSONObject

class DoomedModule : Module() {
  private val c: Context get() = appContext.reactContext!!

  private fun hasUsage() = (c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager)
    .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED

  private fun open(action: String, data: Uri? = null) =
    c.startActivity(Intent(action, data).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

  override fun definition() = ModuleDefinition {
    Name("Doomed")
    Function("status") {
      applyPending(c)
      val p = prefs(c)
      val apps = p.getStringSet("apps", setOf("com.instagram.android", "com.google.android.youtube"))!!.toList()
      val usage = hasUsage()
      val u = if (usage) readUsage(c) else null
      if (u != null && p.contains("limit")) record(c, u)
      val per = u?.perApp?.filterKeys { it in apps } ?: emptyMap()
      mapOf(
        "setUp" to p.contains("age"), "age" to p.getInt("age", 22), "goal" to p.getInt("goal", 0),
        "hours" to p.getFloat("hours", 3f).toDouble(), "limit" to p.getInt("limit", 45),
        "hard" to p.getBoolean("hard", true), "session" to p.getBoolean("session", false),
        "after" to p.getInt("after", 20), "lockMin" to p.getInt("lockMin", 60),
        "apps" to apps, "dark" to p.getBoolean("dark", false), "hasPin" to p.contains("pin"),
        "pending" to p.contains("next"),
        "usage" to usage, "overlay" to Settings.canDrawOverlays(c),
        "running" to (SystemClock.elapsedRealtime() - p.getLong("beat", -10000) in 0..5000),
        "used" to (per.values.sum() / 60000).toInt(),
        "per" to per.mapValues { (it.value / 60000).toInt() },
        "opens" to (u?.opens ?: emptyMap()),
        "history" to p.all.filterKeys { it.startsWith("h_") }.mapKeys { it.key.drop(2) }
      )
    }
    Function("save") { json: String ->
      val o = JSONObject(json)
      val p = prefs(c)
      val apps = o.getString("apps").split(",")
      val looser = p.contains("limit") && (
        o.getInt("limit") > p.getInt("limit", 45) ||
        !apps.containsAll(p.getStringSet("apps", emptySet())!!) ||
        (p.getBoolean("hard", true) && !o.getBoolean("hard")) ||
        (p.getBoolean("session", false) && (!o.getBoolean("session") ||
          o.getInt("after") > p.getInt("after", 20) || o.getInt("lockMin") < p.getInt("lockMin", 60))))
      p.edit().putInt("age", o.getInt("age")).putInt("goal", o.getInt("goal"))
        .putFloat("hours", o.getDouble("hours").toFloat()).putBoolean("dark", o.getBoolean("dark")).apply()
      if (looser) later(c, o) else write(c, o)
    }
    Function("pin") { old: String, new: String ->
      val ok = (!prefs(c).contains("pin") || checkPin(c, old)) && new.length >= 4
      if (ok) setPin(c, new)
      ok
    }
    // Rules stay in force until tomorrow so deleting cannot be used to escape them
    Function("wipe") {
      val p = prefs(c)
      val e = p.edit()
      p.all.keys.filter { it.startsWith("h_") || it in listOf("age", "goal", "hours") }.forEach { e.remove(it) }
      e.apply()
      if (p.contains("limit")) later(c, JSONObject()
        .put("limit", p.getInt("limit", 45)).put("after", 20).put("lockMin", 60)
        .put("hard", false).put("session", false).put("apps", ""))
      Unit
    }
    Function("battery") { open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }
    Function("theme") { dark: Boolean -> prefs(c).edit().putBoolean("dark", dark).apply() }
    Function("openUsage") { open(Settings.ACTION_USAGE_ACCESS_SETTINGS) }
    Function("openOverlay") { open(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + c.packageName)) }
    Function("start") {
      prefs(c).edit().putBoolean("on", true).apply()
      c.startForegroundService(Intent(c, StopService::class.java))
    }
  }
}
