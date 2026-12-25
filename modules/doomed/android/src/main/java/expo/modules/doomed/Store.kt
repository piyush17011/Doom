package expo.modules.doomed

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import org.json.JSONObject
import java.security.SecureRandom
import java.time.*
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

fun prefs(c: Context) = c.getSharedPreferences("doomed", Context.MODE_PRIVATE)

// Ignores clock changes made since the last boot
fun now(c: Context): Long {
  val p = prefs(c)
  val boot = Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, 0)
  val up = SystemClock.elapsedRealtime()
  if (p.getInt("boot", -1) != boot)
    p.edit().putInt("boot", boot).putLong("wall", maxOf(System.currentTimeMillis(), p.getLong("seen", 0))).putLong("up", up).apply()
  val t = p.getLong("wall", 0) + up - p.getLong("up", 0)
  p.edit().putLong("seen", t).apply()
  return t
}
fun day(c: Context): LocalDate = Instant.ofEpochMilli(now(c)).atZone(ZoneId.systemDefault()).toLocalDate()
fun nextMidnight(c: Context) = day(c).plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun write(c: Context, o: JSONObject) {
  val e = prefs(c).edit()
  e.putInt("limit", o.getInt("limit")).putInt("after", o.getInt("after")).putInt("lockMin", o.getInt("lockMin"))
    .putBoolean("hard", o.getBoolean("hard")).putBoolean("session", o.getBoolean("session"))
    .putStringSet("apps", o.getString("apps").split(",").filter { it.isNotEmpty() }.toSet())
    .remove("next").apply()
}
fun applyPending(c: Context) {
  val p = prefs(c)
  val next = p.getString("next", null) ?: return
  if (day(c).toString() > p.getString("nextFrom", "")!!) write(c, JSONObject(next))
}
fun later(c: Context, o: JSONObject) =
  prefs(c).edit().putString("next", o.toString()).putString("nextFrom", day(c).toString()).apply()

private fun hash(pin: String, salt: String) = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
  .generateSecret(PBEKeySpec(pin.toCharArray(), salt.toByteArray(), 60000, 256)).encoded.joinToString(",")
fun checkPin(c: Context, pin: String) =
  pin.isNotEmpty() && hash(pin, prefs(c).getString("salt", "")!!) == prefs(c).getString("pin", null)
fun setPin(c: Context, pin: String) {
  val salt = SecureRandom().nextLong().toString()
  prefs(c).edit().putString("salt", salt).putString("pin", hash(pin, salt)).apply()
}

class Usage(val perApp: Map<String, Long>, val opens: Map<String, Int>, val open: Set<String>)

fun readUsage(c: Context): Usage {
  val end = System.currentTimeMillis()
  val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
  val events = (c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager).queryEvents(midnight - 6 * 3600_000, end)
  val open = HashMap<String, HashSet<String>>()
  val since = HashMap<String, Long>()
  val closed = HashMap<String, Long>()
  val total = HashMap<String, Long>()
  val opens = HashMap<String, Int>()
  fun close(pkg: String, at: Long) {
    val start = since.remove(pkg) ?: return
    closed[pkg] = at
    total[pkg] = (total[pkg] ?: 0) + maxOf(0, at - maxOf(start, midnight))
  }
  val e = UsageEvents.Event()
  while (events.getNextEvent(e)) {
    val pkg = e.packageName
    when (e.eventType) {
      1 -> {
        open.getOrPut(pkg) { HashSet() }.add(e.className ?: "")
        if (pkg !in since) {
          since[pkg] = e.timeStamp
          if (e.timeStamp >= midnight && e.timeStamp - (closed[pkg] ?: 0) > 2000) opens[pkg] = (opens[pkg] ?: 0) + 1
        }
      }
      2, 23 -> {
        open[pkg]?.remove(e.className ?: "")
        if (open[pkg].isNullOrEmpty()) close(pkg, e.timeStamp)
      }
      16, 26 -> { since.keys.toList().forEach { close(it, e.timeStamp) }; open.clear() }
    }
  }
  val still = since.keys.toSet()
  still.forEach { close(it, end) }
  return Usage(total, opens, still)
}

fun record(c: Context, u: Usage) {
  val apps = prefs(c).getStringSet("apps", emptySet())!!
  prefs(c).edit().putInt("h_" + LocalDate.now(), (apps.sumOf { u.perApp[it] ?: 0L } / 60000).toInt()).apply()
}
