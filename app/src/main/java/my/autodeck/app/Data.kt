package my.autodeck.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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

data class Place(val id: Long, val name: String, val query: String)

object Store {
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
