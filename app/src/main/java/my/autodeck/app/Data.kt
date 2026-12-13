package my.autodeck.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Trip(
    val id: Long,
    val start: Long,
    val end: Long,
    val meters: Double,
    val purpose: String,
    val note: String
)

data class Visit(
    val id: Long,
    val place: String,
    val client: String,
    val inTime: Long,
    val outTime: Long,
    val lat: Double,
    val lon: Double,
    val note: String
)

data class Expense(
    val id: Long,
    val kind: String,
    val amount: Double,
    val time: Long,
    val note: String,
    val receipt: String = ""
)

data class Fuel(val id: Long, val time: Long, val odo: Double, val litres: Double, val rm: Double)

data class Care(val id: Long, val name: String, val everyKm: Double, val lastOdo: Double)

data class MsgItem(val from: String, val text: String, val time: Long)

data class Place(val id: Long, val name: String, val query: String)

object Store {
    var tab by mutableIntStateOf(0)
    var nowTitle by mutableStateOf("")
    var lyric by mutableStateOf("")
    var timings by mutableStateOf<Map<String, String>>(emptyMap())
    var wTemp by mutableDoubleStateOf(Double.NaN)
    var wCode by mutableIntStateOf(0)
    var wHi by mutableDoubleStateOf(0.0)
    var wLo by mutableDoubleStateOf(0.0)
    var nowArtist by mutableStateOf("")
    var playing by mutableStateOf(false)
    var art by mutableStateOf<android.graphics.Bitmap?>(null)
    var mediaCtrl: android.media.session.MediaController? = null
    val fuels = mutableStateListOf<Fuel>()
    val cares = mutableStateListOf<Care>()
    val messages = mutableStateListOf<MsgItem>()
    var odo by mutableDoubleStateOf(0.0)
    var tng by mutableDoubleStateOf(-1.0)
    var theme by mutableStateOf("auto")
    var accent by mutableStateOf("green")
    var wallpaper by mutableStateOf(true)
    var readAloud by mutableStateOf(false)
    val places = mutableStateListOf<Place>()
    val trips = mutableStateListOf<Trip>()
    val visits = mutableStateListOf<Visit>()
    val expenses = mutableStateListOf<Expense>()

    var rate by mutableDoubleStateOf(0.60)
    var lang by mutableStateOf("en")

    var running by mutableStateOf(false)
    var runStart by mutableStateOf(0L)
    var runPurpose by mutableStateOf("client")
    var liveMeters by mutableDoubleStateOf(0.0)
    var speedKmh by mutableDoubleStateOf(0.0)
    var bearing by mutableDoubleStateOf(0.0)
    var lat by mutableDoubleStateOf(0.0)
    var lon by mutableDoubleStateOf(0.0)
    var hasFix by mutableStateOf(false)

    private var file: File? = null

    fun load(ctx: Context) {
        val f = File(ctx.filesDir, "autodeck.json")
        file = f
        if (!f.exists()) return
        try {
            val o = JSONObject(f.readText())
            rate = o.optDouble("rate", 0.60)
            lang = o.optString("lang", "en")
            odo = o.optDouble("odo", 0.0)
            tng = o.optDouble("tng", -1.0)
            theme = o.optString("theme", "auto")
            accent = o.optString("accent", "green")
            wallpaper = o.optBoolean("wall", true)
            readAloud = o.optBoolean("read", false)
            fuels.clear()
            val fa = o.optJSONArray("fuels") ?: JSONArray()
            for (i in 0 until fa.length()) {
                val j = fa.getJSONObject(i)
                fuels.add(Fuel(j.optLong("id"), j.optLong("t"), j.optDouble("o"), j.optDouble("l"), j.optDouble("r")))
            }
            cares.clear()
            val ca = o.optJSONArray("cares") ?: JSONArray()
            for (i in 0 until ca.length()) {
                val j = ca.getJSONObject(i)
                cares.add(Care(j.optLong("id"), j.optString("n", ""), j.optDouble("e"), j.optDouble("l")))
            }
            trips.clear()
            val ta = o.optJSONArray("trips") ?: JSONArray()
            for (i in 0 until ta.length()) {
                val j = ta.getJSONObject(i)
                trips.add(
                    Trip(
                        j.optLong("id"), j.optLong("s"), j.optLong("e"),
                        j.optDouble("m"), j.optString("p", "client"), j.optString("n", "")
                    )
                )
            }
            places.clear()
            val pa = o.optJSONArray("places") ?: JSONArray()
            for (i in 0 until pa.length()) {
                val j = pa.getJSONObject(i)
                places.add(Place(j.optLong("id"), j.optString("n", ""), j.optString("q", "")))
            }
            visits.clear()
            val va = o.optJSONArray("visits") ?: JSONArray()
            for (i in 0 until va.length()) {
                val j = va.getJSONObject(i)
                visits.add(
                    Visit(
                        j.optLong("id"), j.optString("pl", ""), j.optString("c", ""),
                        j.optLong("i"), j.optLong("o"), j.optDouble("la"), j.optDouble("lo"),
                        j.optString("n", "")
                    )
                )
            }
            expenses.clear()
            val ea = o.optJSONArray("expenses") ?: JSONArray()
            for (i in 0 until ea.length()) {
                val j = ea.getJSONObject(i)
                expenses.add(
                    Expense(
                        j.optLong("id"), j.optString("k", "other"), j.optDouble("a"),
                        j.optLong("t"), j.optString("n", ""), j.optString("r", "")
                    )
                )
            }
        } catch (e: Exception) {
            // keep whatever loaded; a bad file must not crash the app
        }
    }

    fun save() {
        val f = file ?: return
        try {
            val o = JSONObject()
            o.put("rate", rate)
            o.put("lang", lang)
            o.put("odo", odo)
            o.put("tng", tng)
            o.put("theme", theme)
            o.put("accent", accent)
            o.put("wall", wallpaper)
            o.put("read", readAloud)
            val fa = JSONArray()
            for (f in fuels) {
                val j = JSONObject()
                j.put("id", f.id)
                j.put("t", f.time)
                j.put("o", f.odo)
                j.put("l", f.litres)
                j.put("r", f.rm)
                fa.put(j)
            }
            o.put("fuels", fa)
            val ca = JSONArray()
            for (c in cares) {
                val j = JSONObject()
                j.put("id", c.id)
                j.put("n", c.name)
                j.put("e", c.everyKm)
                j.put("l", c.lastOdo)
                ca.put(j)
            }
            o.put("cares", ca)
            val ta = JSONArray()
            for (t in trips) {
                val j = JSONObject()
                j.put("id", t.id)
                j.put("s", t.start)
                j.put("e", t.end)
                j.put("m", t.meters)
                j.put("p", t.purpose)
                j.put("n", t.note)
                ta.put(j)
            }
            o.put("trips", ta)
            val pa = JSONArray()
            for (pl in places) {
                val j = JSONObject()
                j.put("id", pl.id)
                j.put("n", pl.name)
                j.put("q", pl.query)
                pa.put(j)
            }
            o.put("places", pa)
            val va = JSONArray()
            for (v in visits) {
                val j = JSONObject()
                j.put("id", v.id)
                j.put("pl", v.place)
                j.put("c", v.client)
                j.put("i", v.inTime)
                j.put("o", v.outTime)
                j.put("la", v.lat)
                j.put("lo", v.lon)
                j.put("n", v.note)
                va.put(j)
            }
            o.put("visits", va)
            val ea = JSONArray()
            for (x in expenses) {
                val j = JSONObject()
                j.put("id", x.id)
                j.put("k", x.kind)
                j.put("a", x.amount)
                j.put("t", x.time)
                j.put("n", x.note)
                j.put("r", x.receipt)
                ea.put(j)
            }
            o.put("expenses", ea)
            f.writeText(o.toString())
        } catch (e: Exception) {
            // ignore write errors for now
        }
    }
}
