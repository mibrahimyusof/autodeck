package my.autodeck.app

import android.Manifest
import android.content.Context
import android.graphics.Color as AColor
import android.location.Location
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class Step(
    val name: String,
    val lat: Double,
    val lon: Double,
    val dist: Double,
    val type: String,
    val mod: String
)

data class Route(
    val points: List<GeoPoint>,
    val steps: List<Step>,
    val meters: Double,
    val seconds: Double,
    val destLat: Double,
    val destLon: Double
)

data class Poi(val name: String, val lat: Double, val lon: Double)

object Nav {
    var route by mutableStateOf<Route?>(null)
    var destName by mutableStateOf("")
    var status by mutableStateOf("")
    var busy by mutableStateOf(false)
    var idx by mutableIntStateOf(1)
    var done by mutableStateOf(false)
    var mapOpen by mutableStateOf(false)
    var apps by mutableStateOf(false)
    var limit by mutableIntStateOf(0)
    var camM by mutableIntStateOf(-1)
    val pois = mutableStateListOf<Poi>()
    var off = 0
    var lastInfo = 0L
    var rerouting by mutableStateOf(false)
    var mute by mutableStateOf(false)
}

fun distM(a: Double, b: Double, c: Double, d: Double): Double {
    val r = FloatArray(1)
    Location.distanceBetween(a, b, c, d, r)
    return r[0].toDouble()
}

private fun pick(en: String, ms: String): String = if (Store.lang == "ms") ms else en

fun turnText(type: String, mod: String): String {
    if (type == "arrive") return pick("Arrive", "Tiba")
    if (type == "roundabout" || type == "rotary") return pick("Roundabout", "Bulatan")
    return when (mod) {
        "left" -> pick("Turn left", "Belok kiri")
        "right" -> pick("Turn right", "Belok kanan")
        "slight left" -> pick("Bear left", "Condong kiri")
        "slight right" -> pick("Bear right", "Condong kanan")
        "sharp left" -> pick("Sharp left", "Belok kiri tajam")
        "sharp right" -> pick("Sharp right", "Belok kanan tajam")
        "uturn" -> pick("U-turn", "Pusing U")
        else -> pick("Continue", "Teruskan")
    }
}

fun httpGet(url: String): String {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 10000
    c.readTimeout = 15000
    c.setRequestProperty("User-Agent", "Autodeck/0.1 (Android)")
    try {
        return c.inputStream.bufferedReader().use { it.readText() }
    } finally {
        c.disconnect()
    }
}

fun osrmUrl(fLat: Double, fLon: Double, dLat: Double, dLon: Double): String =
    "https://router.project-osrm.org/route/v1/driving/" + fLon + "," + fLat + ";" + dLon + "," + dLat +
        "?overview=full&geometries=geojson&steps=true"

fun parseRoute(j: JSONObject, dLat: Double, dLon: Double): Route? {
    val routes = j.optJSONArray("routes") ?: return null
    if (routes.length() == 0) return null
    val rt = routes.getJSONObject(0)
    val coords = rt.getJSONObject("geometry").getJSONArray("coordinates")
    val pts = ArrayList<GeoPoint>()
    for (i in 0 until coords.length()) {
        val c = coords.getJSONArray(i)
        pts.add(GeoPoint(c.getDouble(1), c.getDouble(0)))
    }
    val steps = ArrayList<Step>()
    val legs = rt.getJSONArray("legs")
    for (li in 0 until legs.length()) {
        val st = legs.getJSONObject(li).getJSONArray("steps")
        for (si in 0 until st.length()) {
            val s = st.getJSONObject(si)
            val mn = s.getJSONObject("maneuver")
            val l = mn.getJSONArray("location")
            steps.add(
                Step(
                    s.optString("name", ""),
                    l.getDouble(1), l.getDouble(0),
                    s.optDouble("distance", 0.0),
                    mn.optString("type", ""),
                    mn.optString("modifier", "")
                )
            )
        }
    }
    return Route(pts, steps, rt.optDouble("distance", 0.0), rt.optDouble("duration", 0.0), dLat, dLon)
}

fun planRoute(ctx: Context, query: String, preLat: Double? = null, preLon: Double? = null) {
    val loc = bestLastLocation(ctx)
    if (loc != null && !Store.hasFix) {
        Store.lat = loc.latitude
        Store.lon = loc.longitude
        Store.hasFix = true
    }
    Nav.busy = true
    Nav.status = if (Store.hasFix) tr("nav_search") else pick("Getting GPS... (up to 25 s)", "Mencari GPS... (sehingga 25 s)")
    val main = Handler(Looper.getMainLooper())
    Thread {
        var err = ""
        var result: Route? = null
        var waited = 0
        while (!Store.hasFix && waited < 25) {
            Thread.sleep(1000)
            waited++
        }
        val fromLat = Store.lat
        val fromLon = Store.lon
        if (!Store.hasFix) {
            main.post {
                Nav.busy = false
                Nav.status = tr("nav_nogps")
            }
            return@Thread
        }
        main.post { Nav.status = tr("nav_search") }
        try {
            var dLat = preLat ?: 0.0
            var dLon = preLon ?: 0.0
            var ok = preLat != null && preLon != null
            if (!ok) {
                val g = JSONArray(
                    httpGet(
                        "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=my&q=" +
                            Uri.encode(query)
                    )
                )
                if (g.length() == 0) {
                    err = tr("nav_notfound")
                } else {
                    val o = g.getJSONObject(0)
                    dLat = o.getString("lat").toDouble()
                    dLon = o.getString("lon").toDouble()
                    ok = true
                }
            }
            if (ok) {
                result = parseRoute(JSONObject(httpGet(osrmUrl(fromLat, fromLon, dLat, dLon))), dLat, dLon)
                if (result == null) err = tr("nav_neterr")
            }
        } catch (e: Exception) {
            err = tr("nav_neterr")
        }
        val res = result
        main.post {
            Nav.busy = false
            if (res != null) {
                Nav.route = res
                Nav.destName = query
                Nav.idx = if (res.steps.size > 1) 1 else 0
                Nav.done = false
                Nav.status = ""
                Nav.pois.clear()
            } else {
                Nav.status = err
            }
        }
    }.start()
}

fun reroute() {
    val r = Nav.route ?: return
    if (Nav.rerouting || !Store.hasFix) return
    Nav.rerouting = true
    val fLat = Store.lat
    val fLon = Store.lon
    val main = Handler(Looper.getMainLooper())
    Thread {
        var res: Route? = null
        try {
            res = parseRoute(JSONObject(httpGet(osrmUrl(fLat, fLon, r.destLat, r.destLon))), r.destLat, r.destLon)
        } catch (e: Exception) {
            // keep the old route and try again later
        }
        val rr = res
        main.post {
            Nav.rerouting = false
            if (rr != null && Nav.route != null) {
                Nav.route = rr
                Nav.idx = if (rr.steps.size > 1) 1 else 0
                Nav.done = false
            }
        }
    }.start()
}

fun offRouteM(r: Route, lat: Double, lon: Double): Double {
    var best = Double.MAX_VALUE
    val kx = Math.cos(Math.toRadians(lat)) * 111320.0
    for (pt in r.points) {
        val dx = (lon - pt.longitude) * kx
        val dy = (lat - pt.latitude) * 110540.0
        val d = Math.sqrt(dx * dx + dy * dy)
        if (d < best) best = d
    }
    return best
}

fun fetchRoadInfo(lat: Double, lon: Double) {
    val main = Handler(Looper.getMainLooper())
    Thread {
        var limit = 0
        var cam = -1
        try {
            val q = "[out:json][timeout:10];(way(around:20,$lat,$lon)[highway][maxspeed];" +
                "node(around:600,$lat,$lon)[highway=speed_camera];);out center;"
            val j = JSONObject(httpGet("https://overpass-api.de/api/interpreter?data=" + Uri.encode(q)))
            val els = j.optJSONArray("elements") ?: JSONArray()
            var best = Double.MAX_VALUE
            for (i in 0 until els.length()) {
                val e = els.getJSONObject(i)
                if (e.optString("type") == "way") {
                    val ms = e.optJSONObject("tags")?.optString("maxspeed", "") ?: ""
                    val v = Regex("\\d+").find(ms)?.value?.toIntOrNull()
                    if (v != null && limit == 0) limit = v
                } else if (e.optString("type") == "node") {
                    val d = distM(lat, lon, e.optDouble("lat"), e.optDouble("lon"))
                    if (d < best) best = d
                }
            }
            if (best < 600.0) cam = best.toInt()
        } catch (e: Exception) {
            // no data this time
        }
        main.post {
            Nav.limit = limit
            Nav.camM = cam
        }
    }.start()
}

fun fetchPois(kind: String) {
    if (!Store.hasFix) {
        Nav.status = tr("nav_nogps")
        return
    }
    val lat = Store.lat
    val lon = Store.lon
    val filter = when (kind) {
        "fuel" -> "[amenity=fuel]"
        "food" -> "[amenity~\"restaurant|fast_food|cafe\"]"
        else -> "[amenity=parking]"
    }
    val main = Handler(Looper.getMainLooper())
    Nav.status = tr("nav_search")
    Thread {
        val out = ArrayList<Poi>()
        try {
            val q = "[out:json][timeout:15];node(around:3000,$lat,$lon)$filter;out 20;"
            val j = JSONObject(httpGet("https://overpass-api.de/api/interpreter?data=" + Uri.encode(q)))
            val els = j.optJSONArray("elements") ?: JSONArray()
            for (i in 0 until els.length()) {
                val e = els.getJSONObject(i)
                val name = e.optJSONObject("tags")?.optString("name", "") ?: ""
                out.add(Poi(name.ifEmpty { kind }, e.optDouble("lat"), e.optDouble("lon")))
            }
        } catch (e: Exception) {
            // ignore
        }
        main.post {
            Nav.pois.clear()
            Nav.pois.addAll(out)
            Nav.status = if (out.isEmpty()) tr("poi_none") else ""
        }
    }.start()
}

fun endNav() {
    Nav.route = null
    Nav.done = false
    Nav.status = ""
}

@Composable
fun NavScreen() {
    val ctx = LocalContext.current
    val p = LocalPal.current
    var dest by remember { mutableStateOf("") }
    var split by remember { mutableStateOf(true) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }
    val mapRef = remember { arrayOfNulls<MapView>(1) }
    val ttsRef = remember { arrayOfNulls<TextToSpeech>(1) }

    DisposableEffect(Unit) {
        var t: TextToSpeech? = null
        t = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                t?.setLanguage(if (Store.lang == "ms") Locale("ms", "MY") else Locale.UK)
            }
        }
        ttsRef[0] = t
        onDispose {
            t?.shutdown()
            mapRef[0]?.onDetach()
        }
    }

    fun begin(q: String) {
        if (q.isBlank()) {
            Nav.status = tr("enter_dest")
            return
        }
        if (!hasLocationPermission(ctx)) {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        if (!Store.running) startTrip(ctx, "client")
        planRoute(ctx, q.trim())
    }

    fun goApp(app: String, q: String) {
        if (q.isBlank()) {
            Nav.status = tr("enter_dest")
            return
        }
        Nav.status = ""
        if (hasLocationPermission(ctx)) {
            if (!Store.running) startTrip(ctx, "client")
        } else {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        openNav(ctx, app, q.trim(), split)
    }

    fun beginTo(name: String, lat: Double, lon: Double) {
        if (!hasLocationPermission(ctx)) {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        if (!Store.running) startTrip(ctx, "client")
        planRoute(ctx, name, lat, lon)
    }

    LyricsTicker()
    var follow by remember { mutableStateOf(true) }
    val r = Nav.route
    // advance through steps as the car reaches each turn
    LaunchedEffect(Store.lat, Store.lon, Nav.route) {
        val rt = Nav.route
        if (rt != null && !Nav.done && Store.hasFix && Nav.idx < rt.steps.size) {
            val s = rt.steps[Nav.idx]
            if (distM(Store.lat, Store.lon, s.lat, s.lon) < 30.0) {
                if (s.type == "arrive") {
                    Nav.done = true
                    if (Store.running) stopTrip(ctx)
                } else {
                    Nav.idx = Nav.idx + 1
                }
            }
        }
    }

    LaunchedEffect(Store.lat, Store.lon, Nav.route) {
        val rt = Nav.route
        if (rt != null && !Nav.done && Store.hasFix) {
            if (offRouteM(rt, Store.lat, Store.lon) > 60.0) {
                Nav.off = Nav.off + 1
                if (Nav.off >= 3) {
                    Nav.off = 0
                    reroute()
                }
            } else {
                Nav.off = 0
            }
        }
    }
    LaunchedEffect(Store.lat, Store.lon) {
        val t = System.currentTimeMillis()
        if (Store.hasFix && Store.speedKmh > 3.0 && t - Nav.lastInfo > 20000L) {
            Nav.lastInfo = t
            fetchRoadInfo(Store.lat, Store.lon)
        }
    }
    val camBucket = if (Nav.camM in 0..400) 1 else 0
    LaunchedEffect(camBucket) {
        if (camBucket == 1) {
            if (!Nav.mute) ttsRef[0]?.speak(pick("Speed camera ahead", "Kamera laju di hadapan"), TextToSpeech.QUEUE_ADD, null, "cam")
        }
    }

    var dNext = 0.0
    var remain = 0.0
    var turn = ""
    var street = ""
    if (r != null && r.steps.isNotEmpty()) {
        val i = Nav.idx.coerceAtMost(r.steps.size - 1)
        val s = r.steps[i]
        dNext = if (Store.hasFix) distM(Store.lat, Store.lon, s.lat, s.lon) else s.dist
        remain = dNext
        for (k in i until r.steps.size) remain += r.steps[k].dist
        turn = turnText(s.type, s.mod)
        street = s.name
    }
    val bucket = if (dNext < 120.0) 2 else if (dNext < 350.0) 1 else 0
    LaunchedEffect(Nav.idx, bucket, r) {
        if (r != null && bucket > 0 && !Nav.done) {
            val m = (Math.round(dNext / 50.0) * 50).toInt()
            val say = pick(
                "In $m metres, $turn" + if (street.isNotEmpty()) " onto $street" else "",
                "Dalam $m meter, $turn" + if (street.isNotEmpty()) " ke $street" else ""
            )
            if (!Nav.mute) ttsRef[0]?.speak(say, TextToSpeech.QUEUE_FLUSH, null, "nav")
        }
    }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15000)
        }
    }
    fun toggleTrip() {
        if (Store.running) {
            stopTrip(ctx)
        } else if (hasLocationPermission(ctx)) {
            startTrip(ctx, "client")
        } else {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }
    fun appOrNav(app: String, pkgs: List<String>) {
        if (dest.isBlank()) {
            Nav.status = ""
            if (!launchApp(ctx, pkgs, split)) Nav.status = tr("no_app")
        } else {
            goApp(app, dest)
        }
    }
    val winPx = LocalView.current.width
    val compact = winPx > 0 && winPx / LocalDensity.current.density < 560f
    if (compact && r == null && !Nav.apps) {
        Column(
            Modifier.fillMaxSize().background(p.bg).verticalScroll(rememberScrollState()).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(fmtTime(now, "HH:mm"), color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DotText(String.format(Locale.US, "%.0f", Store.speedKmh), 4.dp, p.text)
                    Text("km/h", color = p.sub, fontSize = 11.sp)
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.card).padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Label(tr("trip"))
                    DotText(fmtKm(Store.liveMeters), 4.dp, p.text)
                    Text("RM " + fmtRm(Store.liveMeters / 1000.0 * Store.rate), color = p.sub, fontSize = 12.sp)
                }
                Pill(if (Store.running) tr("stop_trip") else tr("start_trip"), !Store.running) { toggleTrip() }
            }
            Widget(tr("playing"), Modifier.fillMaxWidth(), { Store.tab = 1 }) {
                Text(Store.nowTitle.ifEmpty { "-" }, color = Color(0xFFF2F2F7), fontSize = 12.sp, maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp))
            }
            Field(dest, { dest = it; Nav.status = "" }, tr("where_to"), onGo = { begin(dest) })
            if (Nav.status.isNotEmpty()) Text(Nav.status, color = Red, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cap("Maps", "", Modifier.weight(1f)) { appOrNav("gmaps", listOf("com.google.android.apps.maps")) }
                Cap("Waze", "", Modifier.weight(1f)) { appOrNav("waze", listOf("com.waze")) }
            }
            if (Store.places.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (pl in Store.places.toList()) {
                        Chip(pl.name, false) { dest = pl.query }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RailIcon(1, false) { Store.tab = 1 }
                RailIcon(2, false) { openDialer(ctx, split) }
                RailIcon(3, false) { Nav.apps = true }
            }
        }
        return
    }
    if (Nav.apps) {
        Box(Modifier.fillMaxSize().background(p.bg)) {
        if (Store.wallpaper) Wallpaper()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(fmtTime(now, "HH:mm"), color = p.text, fontSize = 40.sp, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(String.format(Locale.US, "%.0f", Store.speedKmh), color = p.text, fontSize = 30.sp,
                        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text("km/h", color = p.sub, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(p.card).padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Label(tr("trip"))
                    Text(fmtKm(Store.liveMeters) + " km", color = p.text, fontSize = 24.sp,
                        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text("RM " + fmtRm(Store.liveMeters / 1000.0 * Store.rate), color = p.sub, fontSize = 13.sp)
                }
                Pill(if (Store.running) tr("stop_trip") else tr("start_trip"), !Store.running) { toggleTrip() }
            }
            if (Store.messages.isNotEmpty()) {
                Card {
                    Label(tr("messages"))
                    for (mi in Store.messages.take(3)) {
                        Text(mi.from + ": " + mi.text, color = p.text, fontSize = 14.sp, maxLines = 2)
                    }
                }
            }
            Field(dest, { dest = it; Nav.status = "" }, tr("where_to"), onGo = { begin(dest) })
            if (Nav.status.isNotEmpty()) Text(Nav.status, color = Red, fontSize = 14.sp)
            if (Store.places.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (pl in Store.places.toList()) {
                        Chip(pl.name, false) { dest = pl.query }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(tr("gmaps"), "M", Color(0xFF34A853), Modifier.weight(1f)) {
                    appOrNav("gmaps", listOf("com.google.android.apps.maps"))
                }
                Tile(tr("waze"), "W", Color(0xFF33CCFF), Modifier.weight(1f)) {
                    appOrNav("waze", listOf("com.waze"))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(tr("music"), "S", Color(0xFFFF9F0A), Modifier.weight(1f)) {
                    Nav.status = ""
                    if (!launchApp(ctx, listOf("com.spotify.music", "com.google.android.apps.youtube.music"), split)) {
                        Nav.status = tr("no_app")
                    }
                }
                Tile(tr("chat"), "C", Color(0xFF25D366), Modifier.weight(1f)) {
                    Nav.status = ""
                    if (!launchApp(ctx, listOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger"), split)) {
                        Nav.status = tr("no_app")
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(tr("phone"), "P", Color(0xFF0A84FF), Modifier.weight(1f)) { openDialer(ctx, split) }
                Tile(tr("map_open"), "+", Color(0xFF7FB59A), Modifier.weight(1f)) { Nav.apps = false }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Chip(tr("split"), split) { split = !split }
                Chip(tr("save_place"), false) {
                    if (dest.isNotBlank()) {
                        Store.places.add(Place(System.currentTimeMillis(), dest.trim(), dest.trim()))
                        Store.save()
                    }
                }
            }
            if (split) Msg(tr("split_help"))
        }
        }
        return
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                val m = MapView(c)
                m.setTileSource(TileSourceFactory.MAPNIK)
                val cm = android.graphics.ColorMatrix()
                cm.setSaturation(0f)
                cm.postConcat(
                    android.graphics.ColorMatrix(
                        floatArrayOf(
                            -0.8f, 0f, 0f, 0f, 204f,
                            0f, -0.8f, 0f, 0f, 204f,
                            0f, 0f, -0.8f, 0f, 204f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
                m.overlayManager.tilesOverlay.setColorFilter(android.graphics.ColorMatrixColorFilter(cm))
                m.setMultiTouchControls(true)
                m.zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
                m.controller.setZoom(16.0)
                m.controller.setCenter(GeoPoint(3.139, 101.6869))
                m.setOnTouchListener { _, ev ->
                    if (ev.action == android.view.MotionEvent.ACTION_MOVE) follow = false
                    false
                }
                mapRef[0] = m
                m
            },
            update = { m ->
                m.overlays.clear()
                val rt = Nav.route
                if (rt != null) {
                    val pl = Polyline()
                    pl.setPoints(rt.points)
                    pl.outlinePaint.color = AColor.parseColor("#7FB59A")
                    pl.outlinePaint.strokeWidth = 16f
                    m.overlays.add(pl)
                }
                for (poi in Nav.pois.toList()) {
                    val pm = Marker(m)
                    pm.position = GeoPoint(poi.lat, poi.lon)
                    pm.title = poi.name
                    pm.setOnMarkerClickListener { _, _ ->
                        beginTo(poi.name, poi.lat, poi.lon)
                        true
                    }
                    m.overlays.add(pm)
                }
                if (Store.hasFix) {
                    val me = GeoPoint(Store.lat, Store.lon)
                    val mk = Marker(m)
                    mk.position = me
                    mk.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    val dot = android.graphics.drawable.ShapeDrawable(android.graphics.drawable.shapes.OvalShape())
                    dot.setIntrinsicWidth(44)
                    dot.setIntrinsicHeight(44)
                    dot.paint.color = AColor.parseColor("#0A84FF")
                    mk.icon = dot
                    m.overlays.add(mk)
                    if (follow) {
                        m.controller.setCenter(me)
                        if (rt != null) {
                            m.setMapOrientation((-Store.bearing).toFloat())
                            val z = if (Store.speedKmh > 70.0) 15.5 else if (Store.speedKmh > 40.0) 16.5 else 17.5
                            m.controller.setZoom(z)
                        } else {
                            m.setMapOrientation(0f)
                        }
                    }
                }
                m.invalidate()
            }
        )

        if (r == null) Column(
            Modifier.fillMaxSize().padding(start = 76.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (r != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(28.dp))
                            .background(Color(0xE60B0B0C)).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (Nav.done) {
                            Text(tr("nav_arrived"), color = Color(0xFFF2F2F7), fontSize = 22.sp,
                                fontWeight = FontWeight.Medium)
                        } else {
                            Text(tr("nav_next").uppercase(), color = Color(0xFF8E8E93), fontSize = 11.sp,
                                letterSpacing = 1.5.sp, fontFamily = FontFamily.Monospace)
                            Row(verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val big = if (dNext >= 1000.0) String.format(Locale.US, "%.1f", dNext / 1000.0)
                                else Math.round(dNext).toString()
                                DotText(big, 6.dp, Color(0xFFF2F2F7))
                                Text(if (dNext >= 1000.0) "KM" else "M", color = Color(0xFF8E8E93),
                                    fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            }
                            Text(turn + if (street.isNotEmpty()) " | $street" else "",
                                color = Color(0xFFF2F2F7), fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Column(
                        Modifier.clip(RoundedCornerShape(28.dp)).background(Color(0xE60B0B0C)).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(tr("nav_arrive").uppercase(), color = Color(0xFF8E8E93), fontSize = 11.sp,
                            letterSpacing = 1.5.sp, fontFamily = FontFamily.Monospace)
                        val secs = remain / r.meters.coerceAtLeast(1.0) * r.seconds
                        DotText(
                            fmtTime(System.currentTimeMillis() + (secs * 1000.0).toLong(), "HH:mm"),
                            4.dp, Color(0xFFF2F2F7)
                        )
                        Text(
                            Math.round(secs / 60.0).toString() + " min | " +
                                String.format(Locale.US, "%.1f", remain / 1000.0) + " km",
                            color = Color(0xFF8E8E93), fontSize = 13.sp
                        )
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xE60B0B0C))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(tr("where_to").uppercase(), color = Color(0xFF8E8E93), fontSize = 11.sp,
                        letterSpacing = 1.5.sp, fontFamily = FontFamily.Monospace)
                    Field(dest, { dest = it; Nav.status = "" }, tr("where_to"), onGo = { begin(dest) })
                    if (Store.places.isNotEmpty()) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (pl in Store.places.toList()) {
                                Chip(pl.name, false) { dest = pl.query }
                            }
                        }
                    }
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Chip(tr("poi_fuel"), false) { fetchPois("fuel") }
                        Chip(tr("poi_food"), false) { fetchPois("food") }
                        Chip(tr("poi_park"), false) { fetchPois("parking") }
                    }
                    if (Nav.status.isNotEmpty()) Text(Nav.status, color = Red, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(tr("nav_start"), false, Modifier.weight(1f)) { begin(dest) }
                        Pill(tr("apps"), false, Modifier.weight(1f)) { Nav.apps = true }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (r != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Cap(tr("gmaps"), tr("live"), Modifier.weight(1f)) { openNav(ctx, "gmaps", Nav.destName, split) }
                        Cap(tr("waze"), tr("live"), Modifier.weight(1f)) { openNav(ctx, "waze", Nav.destName, split) }
                        Cap(tr("nav_end"), "", Modifier.weight(1f)) { endNav() }
                    }
                }
                if (Store.lyric.isNotEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xE60B0B0C))
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(Store.lyric, color = Color(0xFFF2F2F7), fontSize = 18.sp, fontWeight = FontWeight.Medium,
                            maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Widget(tr("playing"), Modifier.weight(1.3f), { Store.tab = 1 }) {
                        Text(Store.nowTitle.ifEmpty { "-" }, color = Color(0xFFF2F2F7), fontSize = 12.sp,
                            maxLines = 1, modifier = Modifier.padding(start = 6.dp))
                    }
                    Widget(tr("trip"), Modifier.weight(1f), { Store.tab = 3 }) {
                        DotText(fmtKm(Store.liveMeters), 3.dp, Color(0xFFF2F2F7))
                    }
                    Widget("km/h", Modifier.weight(1f), {}) {
                        DotText(
                            String.format(Locale.US, "%.0f", Store.speedKmh), 3.dp,
                            if (Nav.limit > 0 && Store.speedKmh > Nav.limit + 5) Color(0xFFFF453A) else Color(0xFFF2F2F7)
                        )
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (Nav.limit > 0 && r == null) {
                Box(
                    Modifier.size(58.dp).clip(CircleShape).background(Color.White).border(5.dp, Red, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(Nav.limit.toString(), color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (Nav.camM in 0..600) {
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFE8B45A))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(tr("camera") + " " + Nav.camM + " m", color = Color(0xFF3A2E12), fontSize = 13.sp,
                        fontWeight = FontWeight.Medium)
                }
            }
            if (Nav.rerouting) {
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(Color(0xE60B0B0C))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(tr("rerouting"), color = Color(0xFFF2F2F7), fontSize = 13.sp)
                }
            }
            if (!follow && r != null) {
                Pill(tr("recenter"), true) { follow = true }
            }
        }

        if (r != null) {
            val total = r.meters.coerceAtLeast(1.0)
            val secs = remain / total * r.seconds
            val frac = (1.0 - remain / total).coerceIn(0.0, 1.0)
            val white = Color(0xFFF2F2F7)
            val grey = Color(0xFF8E8E93)
            Column(
                Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.weight(1f).glass().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (Nav.done) {
                            Text(tr("nav_arrived"), color = white, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                        } else {
                            TurnArrow(turn)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val big = if (dNext >= 1000.0) String.format(Locale.US, "%.1f", dNext / 1000.0)
                                    else Math.round(dNext).toString()
                                    DotText(big, 4.dp, white)
                                    Text(if (dNext >= 1000.0) "km" else "m", color = white, fontSize = 20.sp,
                                        fontWeight = FontWeight.Medium)
                                }
                                Text(turn + if (street.isNotEmpty()) " | $street" else "", color = white,
                                    fontSize = 15.sp, maxLines = 2)
                            }
                        }
                    }
                    Column(Modifier.glass().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(fmtTime(System.currentTimeMillis() + (secs * 1000.0).toLong(), "hh:mm a"), color = white,
                            fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(tr("nav_arrive").uppercase(), color = grey, fontSize = 10.sp, letterSpacing = 1.5.sp)
                        Text(Math.round(secs / 60.0).toString() + " min | " +
                            String.format(Locale.US, "%.1f", remain / 1000.0) + " km", color = grey, fontSize = 11.sp)
                        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                            val cnt = 20
                            val step = size.width / cnt
                            for (k in 0 until cnt) {
                                drawCircle(
                                    if (k < (frac * cnt).toInt()) Color(0xFFF2F2F7) else Color(0x55F2F2F7),
                                    radius = step * 0.22f,
                                    center = Offset(step * k + step / 2f, size.height / 2f)
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            RoundBtn("+") { mapRef[0]?.controller?.zoomIn(); follow = false }
                            RoundBtn("\u2212") { mapRef[0]?.controller?.zoomOut(); follow = false }
                            RoundBtn(if (Nav.mute) "\uD83D\uDD07" else "\uD83D\uDD0A") { Nav.mute = !Nav.mute }
                            RoundBtn("\u25CE") { follow = true }
                        }
                        Row(
                            Modifier.glass(20.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                DotText(
                                    String.format(Locale.US, "%.0f", Store.speedKmh), 3.dp,
                                    if (Nav.limit > 0 && Store.speedKmh > Nav.limit + 5) Color(0xFFFF453A) else white
                                )
                                Text("KM/H", color = grey, fontSize = 10.sp)
                            }
                            if (Nav.limit > 0) {
                                Box(
                                    Modifier.size(44.dp).clip(CircleShape).background(Color.White).border(4.dp, Red, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(Nav.limit.toString(), color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().height(190.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().glass().padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            val bmp = Store.art
                            if (bmp != null) {
                                Image(bmp.asImageBitmap(), null, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop)
                            }
                            Column {
                                Text(Store.nowTitle.ifEmpty { "-" }.uppercase(), color = white, fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 2)
                                Text(Store.nowArtist.uppercase(), color = grey, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("\u23EE", color = white, fontSize = 26.sp,
                                modifier = Modifier.clickable { Store.mediaCtrl?.transportControls?.skipToPrevious() }.padding(6.dp))
                            Text(if (Store.playing) "\u23F8" else "\u25B6", color = white, fontSize = 30.sp,
                                modifier = Modifier.clickable {
                                    if (Store.playing) Store.mediaCtrl?.transportControls?.pause()
                                    else Store.mediaCtrl?.transportControls?.play()
                                }.padding(6.dp))
                            Text("\u23ED", color = white, fontSize = 26.sp,
                                modifier = Modifier.clickable { Store.mediaCtrl?.transportControls?.skipToNext() }.padding(6.dp))
                        }
                        Text(Store.lyric.uppercase(), color = grey, fontSize = 11.sp, maxLines = 2, minLines = 2)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().glass().padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(tr("trip").uppercase(), color = grey, fontSize = 10.sp, letterSpacing = 1.5.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(fmtKm(Store.liveMeters), color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text("KM", color = grey, fontSize = 9.sp)
                                }
                                Column {
                                    Text(String.format(Locale.US, "%.1f", remain / 1000.0), color = white, fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold)
                                    Text("KM LEFT", color = grey, fontSize = 9.sp)
                                }
                                Column {
                                    Text((secs / 3600.0).toInt().toString() + "h " + (((secs % 3600.0) / 60.0).toInt()).toString() + "m",
                                        color = white, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    Text("REMAINING", color = grey, fontSize = 9.sp)
                                }
                            }
                        }
                        Row(
                            Modifier.weight(1f).fillMaxWidth().glass().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("ACTIVE ROUTE", color = grey, fontSize = 10.sp, letterSpacing = 1.5.sp)
                                Text(Nav.destName, color = white, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                            Box(
                                Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFE5342D))
                                    .clickable { endNav() }.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text("END", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().glass(30.dp).padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RailIcon(3, false) { Nav.apps = true }
                    RailIcon(0, true) { Nav.apps = false }
                    RailIcon(1, false) { Store.tab = 1 }
                    RailIcon(2, false) { openDialer(ctx, split) }
                    Pill("Maps", false) { openNav(ctx, "gmaps", Nav.destName, split) }
                    Pill("Waze", false) { openNav(ctx, "waze", Nav.destName, split) }
                }
            }
        }

        if (r == null) Column(
            Modifier.align(Alignment.CenterStart).padding(start = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RailIcon(0, true) { Nav.apps = false }
            RailIcon(1, false) { Store.tab = 1 }
            RailIcon(2, false) { openDialer(ctx, split) }
            RailIcon(3, false) { Nav.apps = true }
        }
    }
}

@Composable
fun Cap(title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    Column(
        modifier.height(64.dp).clip(RoundedCornerShape(32.dp)).background(p.card)
            .clickable { onClick() }.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Text(sub, color = p.sub, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
fun Tile(label: String, glyph: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    Row(
        modifier.height(84.dp).clip(RoundedCornerShape(28.dp)).background(p.card)
            .clickable { onClick() }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(tint).padding(horizontal = 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(glyph, color = Color(0xFF0B0B0C), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Text(label, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private val GL = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    ':' to listOf("0", "0", "1", "0", "1", "0", "0"),
    '.' to listOf("0", "0", "0", "0", "0", "0", "1")
)

@Composable
fun DotText(text: String, dot: Dp, color: Color) {
    val density = LocalDensity.current
    val d = with(density) { dot.toPx() }
    var wPx = 0f
    for (ch in text) {
        val g = GL[ch] ?: continue
        wPx += (g[0].length + 1) * d
    }
    wPx -= d
    if (wPx < 1f) wPx = 1f
    Canvas(Modifier.size(with(density) { wPx.toDp() }, dot * 7)) {
        var x = 0f
        for (ch in text) {
            val g = GL[ch] ?: continue
            for (r in 0 until 7) {
                for (q in 0 until g[0].length) {
                    if (g[r][q] == '1') {
                        drawCircle(color, d * 0.4f, Offset(x + q * d + d / 2, r * d + d / 2))
                    }
                }
            }
            x += (g[0].length + 1) * d
        }
    }
}

@Composable
fun Widget(label: String, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        modifier.height(64.dp).clip(RoundedCornerShape(32.dp)).background(Color(0xE60B0B0C))
            .clickable { onClick() }.padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label.uppercase(), color = Color(0xFF8E8E93), fontSize = 9.sp, letterSpacing = 1.sp,
            fontFamily = FontFamily.Monospace, maxLines = 1)
        content()
    }
}

@Composable
fun RailIcon(kind: Int, selected: Boolean, onClick: () -> Unit) {
    val stroke = if (selected) Color(0xFF7FB59A) else Color(0xFF8E8E93)
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(26.dp))
            .background(if (selected) Color(0xFF1C1C1E) else Color(0x990B0B0C))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(26.dp)) {
            val w = size.width
            val sw = Stroke(width = w * 0.09f)
            when (kind) {
                0 -> {
                    drawCircle(stroke, w * 0.26f, Offset(w * 0.5f, w * 0.4f), style = sw)
                    drawCircle(stroke, w * 0.07f, Offset(w * 0.5f, w * 0.4f))
                    drawLine(stroke, Offset(w * 0.5f, w * 0.66f), Offset(w * 0.5f, w * 0.92f), w * 0.09f)
                }
                1 -> {
                    drawCircle(stroke, w * 0.14f, Offset(w * 0.28f, w * 0.78f), style = sw)
                    drawCircle(stroke, w * 0.14f, Offset(w * 0.72f, w * 0.68f), style = sw)
                    drawLine(stroke, Offset(w * 0.42f, w * 0.78f), Offset(w * 0.42f, w * 0.2f), w * 0.09f)
                    drawLine(stroke, Offset(w * 0.86f, w * 0.68f), Offset(w * 0.86f, w * 0.1f), w * 0.09f)
                    drawLine(stroke, Offset(w * 0.42f, w * 0.2f), Offset(w * 0.86f, w * 0.1f), w * 0.09f)
                }
                2 -> {
                    drawRoundRect(stroke, Offset(w * 0.25f, w * 0.05f), Size(w * 0.5f, w * 0.9f),
                        CornerRadius(w * 0.1f), style = sw)
                    drawLine(stroke, Offset(w * 0.45f, w * 0.8f), Offset(w * 0.55f, w * 0.8f), w * 0.07f)
                }
                else -> {
                    val s = w * 0.36f
                    for (i in 0..1) {
                        for (j in 0..1) {
                            drawRoundRect(stroke, Offset(w * 0.1f + i * w * 0.46f, w * 0.1f + j * w * 0.46f),
                                Size(s, s), CornerRadius(w * 0.07f), style = sw)
                        }
                    }
                }
            }
        }
    }
}


fun Modifier.glass(radius: Dp = 22.dp): Modifier =
    this.clip(RoundedCornerShape(radius)).background(Color(0xCC17171A))
        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(radius))

@Composable
fun RoundBtn(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp).glass(23.dp).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color(0xFFF2F2F7), fontSize = 20.sp)
    }
}

@Composable
fun TurnArrow(turn: String) {
    val t = turn.lowercase()
    val left = t.contains("left") || t.contains("kiri")
    val right = t.contains("right") || t.contains("kanan")
    val uturn = t.contains("u-turn") || t.contains("pusing")
    Canvas(Modifier.size(46.dp)) {
        val w = size.width
        val h = size.height
        val c = Color(0xFF4CE08A)
        val sw = w * 0.11f
        fun ln(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(c, Offset(x1 * w, y1 * h), Offset(x2 * w, y2 * h), sw, StrokeCap.Round)
        }
        if (uturn) {
            ln(0.5f, 0.1f, 0.5f, 0.9f)
            ln(0.5f, 0.9f, 0.28f, 0.65f)
            ln(0.5f, 0.9f, 0.72f, 0.65f)
        } else if (left || right) {
            fun x(v: Float) = if (right) v else 1f - v
            ln(x(0.3f), 0.92f, x(0.3f), 0.45f)
            ln(x(0.3f), 0.45f, x(0.82f), 0.45f)
            ln(x(0.82f), 0.45f, x(0.6f), 0.22f)
            ln(x(0.82f), 0.45f, x(0.6f), 0.68f)
        } else {
            ln(0.5f, 0.95f, 0.5f, 0.1f)
            ln(0.5f, 0.1f, 0.28f, 0.35f)
            ln(0.5f, 0.1f, 0.72f, 0.35f)
        }
    }
}
