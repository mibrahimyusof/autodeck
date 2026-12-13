package my.autodeck.app

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

fun fetchDash() {
    val lat = if (Store.hasFix) Store.lat else 3.139
    val lon = if (Store.hasFix) Store.lon else 101.6869
    val main = Handler(Looper.getMainLooper())
    Thread {
        try {
            val j = JSONObject(httpGet("https://api.aladhan.com/v1/timings?latitude=$lat&longitude=$lon&method=17"))
            val t = j.getJSONObject("data").getJSONObject("timings")
            val m = HashMap<String, String>()
            for (k in listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")) m[k] = t.getString(k).take(5)
            main.post { Store.timings = m }
        } catch (e: Exception) {
            // keep the last values
        }
        try {
            val w = JSONObject(
                httpGet(
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min" +
                        "&timezone=auto&forecast_days=1"
                )
            )
            val cur = w.getJSONObject("current")
            val d = w.getJSONObject("daily")
            val temp = cur.getDouble("temperature_2m")
            val code = cur.getInt("weather_code")
            val hi = d.getJSONArray("temperature_2m_max").getDouble(0)
            val lo = d.getJSONArray("temperature_2m_min").getDouble(0)
            main.post {
                Store.wTemp = temp
                Store.wCode = code
                Store.wHi = hi
                Store.wLo = lo
            }
        } catch (e: Exception) {
            // keep the last values
        }
    }.start()
}

fun weatherText(code: Int): String = when {
    code == 0 -> pickL("Clear", "Cerah")
    code in 1..2 -> pickL("Partly cloudy", "Separa mendung")
    code == 3 -> pickL("Cloudy", "Mendung")
    code in 45..48 -> pickL("Fog", "Kabus")
    code in 51..67 || code in 80..82 -> pickL("Rain", "Hujan")
    code >= 95 -> pickL("Thunderstorm", "Ribut petir")
    else -> pickL("Cloudy", "Mendung")
}

fun weatherIcon(code: Int): String = when {
    code == 0 -> "☀️"
    code in 1..2 -> "⛅"
    code == 3 -> "☁️"
    code in 45..48 -> "🌫️"
    code in 51..67 || code in 80..82 -> "🌧️"
    code >= 95 -> "⛈️"
    else -> "☁️"
}

fun pickL(en: String, ms: String): String = if (Store.lang == "ms") ms else en

private fun prayerName(k: String): String = when (k) {
    "Fajr" -> pickL("Fajr", "Subuh")
    "Dhuhr" -> pickL("Dhuhr", "Zohor")
    "Asr" -> pickL("Asr", "Asar")
    "Maghrib" -> "Maghrib"
    else -> pickL("Isha", "Isyak")
}

// returns name, clock text, seconds left
private fun nextPrayer(now: Long): Triple<String, String, Long>? {
    val tm = Store.timings
    if (tm.isEmpty()) return null
    val c = Calendar.getInstance()
    c.timeInMillis = now
    val nowSec = c.get(Calendar.HOUR_OF_DAY) * 3600L + c.get(Calendar.MINUTE) * 60L + c.get(Calendar.SECOND)
    var firstKey = ""
    var firstSec = 0L
    for (k in listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")) {
        val s = tm[k] ?: continue
        val p = s.split(":")
        if (p.size < 2) continue
        val sec = (p[0].toIntOrNull() ?: 0) * 3600L + (p[1].toIntOrNull() ?: 0) * 60L
        if (firstKey.isEmpty()) {
            firstKey = k
            firstSec = sec
        }
        if (sec > nowSec) return Triple(prayerName(k), s, sec - nowSec)
    }
    if (firstKey.isEmpty()) return null
    return Triple(prayerName(firstKey), tm[firstKey] ?: "", 86400L - nowSec + firstSec)
}

@Composable
fun DashWidgets(modifier: Modifier, big: Boolean) {
    val white = Color(0xFFF2F2F7)
    val grey = Color(0xFF8E8E93)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    LaunchedEffect(Store.hasFix) {
        while (true) {
            fetchDash()
            delay(1800000L)
        }
    }
    val np = nextPrayer(now)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(if (big) 1f else 0.9f).padding(start = 6.dp)) {
                Text(fmtTime(now, "EEEE, d MMM"), color = grey, fontSize = 12.sp, maxLines = 1)
                Text(fmtTime(now, "HH:mm"), color = white, fontSize = if (big) 60.sp else 40.sp,
                    fontWeight = FontWeight.Light)
            }
            Column(Modifier.weight(1f).glass().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(pickL("Next prayer", "Solat seterusnya"), color = grey, fontSize = 10.sp, maxLines = 1)
                if (np != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                        Text(np.first, color = white, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(np.second, color = grey, fontSize = 11.sp)
                    }
                    val s = np.third
                    Text(
                        String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60),
                        color = white, fontSize = 20.sp, fontWeight = FontWeight.Bold
                    )
                } else {
                    Text("-", color = white, fontSize = 20.sp)
                }
            }
            Column(Modifier.weight(0.9f).glass().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (Store.wTemp.isNaN()) {
                    Text("-", color = white, fontSize = 20.sp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(weatherIcon(Store.wCode), fontSize = 22.sp)
                        Text(Math.round(Store.wTemp).toString() + "°", color = white, fontSize = 24.sp,
                            fontWeight = FontWeight.Bold)
                    }
                    Text(weatherText(Store.wCode), color = grey, fontSize = 11.sp, maxLines = 1)
                    Text("H " + Math.round(Store.wHi) + "°  L " + Math.round(Store.wLo) + "°", color = grey,
                        fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().glass().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val bmp = Store.art
            if (bmp != null) {
                Image(bmp.asImageBitmap(), null, Modifier.size(if (big) 84.dp else 60.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (Store.nowTitle.isEmpty()) pickL("Nothing playing", "Tiada lagu") else Store.nowTitle,
                    color = white, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                if (Store.nowArtist.isNotEmpty()) {
                    Text(Store.nowArtist, color = grey, fontSize = 12.sp, maxLines = 1)
                }
                if (Store.lyric.isNotEmpty()) {
                    Text(Store.lyric, color = Color(0xFF7FB59A), fontSize = 14.sp, maxLines = 2)
                }
            }
            Text("⏮", color = white, fontSize = 22.sp,
                modifier = Modifier.clickable { Store.mediaCtrl?.transportControls?.skipToPrevious() }.padding(4.dp))
            Text(if (Store.playing) "⏸" else "▶", color = white, fontSize = 26.sp,
                modifier = Modifier.clickable {
                    if (Store.playing) Store.mediaCtrl?.transportControls?.pause()
                    else Store.mediaCtrl?.transportControls?.play()
                }.padding(4.dp))
            Text("⏭", color = white, fontSize = 22.sp,
                modifier = Modifier.clickable { Store.mediaCtrl?.transportControls?.skipToNext() }.padding(4.dp))
        }
    }
}
