package my.autodeck.app

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import android.graphics.BitmapFactory
import java.io.File
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class Pal(
    val bg: Color,
    val card: Color,
    val text: Color,
    val sub: Color,
    val line: Color,
    val field: Color,
    val ink: Color,
    val inkText: Color,
    val light: Boolean
)

val LightPal = Pal(
    Color(0xFFE9EBEF), Color(0xFFF4F5F8), Color(0xFF1C1C1E), Color(0xFF6C6C70),
    Color(0xFFD5D8DE), Color(0xFFF7F8FA), Color(0xFF111111), Color(0xFFF2F2F7), true
)
val DarkPal = Pal(
    Color(0xFF000000), Color(0xFF1C1C1E), Color(0xFFF2F2F7), Color(0xFF8E8E93),
    Color(0xFF2C2C2E), Color(0xFF111113), Color(0xFF0B0B0C), Color(0xFFF2F2F7), false
)
val LocalPal = staticCompositionLocalOf { LightPal }

val Green = Color(0xFF2F5A47)
val GreenText = Color(0xFFDDEBE3)
val Red = Color(0xFFFF453A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.load(applicationContext)
        setContent { App() }
    }
}

@Composable
fun App() {
    val pal = if (isSystemInDarkTheme()) DarkPal else LightPal
    CompositionLocalProvider(LocalPal provides pal) {
        var tab by remember { mutableStateOf(0) }
        Column(Modifier.fillMaxSize().background(pal.bg)) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> TripsScreen()
                    1 -> NavScreen()
                    2 -> SitesScreen()
                    3 -> ExpensesScreen()
                    else -> SettingsScreen()
                }
            }
            NavBar(tab) { tab = it }
        }
    }
}

@Composable
fun NavBar(tab: Int, onTab: (Int) -> Unit) {
    val p = LocalPal.current
    val names = listOf(tr("trips"), tr("navigate"), tr("sites"), tr("expenses"), tr("settings"))
    Row(
        Modifier.fillMaxWidth().background(p.card).padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        names.forEachIndexed { i, n ->
            val on = i == tab
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (on) Green else Color.Transparent)
                    .clickable { onTab(i) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    n,
                    color = if (on) GreenText else p.sub,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun Label(s: String) {
    Text(
        s.uppercase(),
        color = LocalPal.current.sub,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        fontFamily = FontFamily.Monospace
    )
}

@Composable
fun Heading(s: String) {
    Text(s, color = LocalPal.current.text, fontSize = 28.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun Card(content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(p.card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
fun Pill(text: String, dark: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    val bg = if (dark) (if (p.light) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)) else p.field
    val fg = if (dark) (if (p.light) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)) else p.text
    var m = modifier.clip(RoundedCornerShape(50)).background(bg)
    if (!dark) m = m.border(1.dp, p.line, RoundedCornerShape(50))
    Box(
        m.clickable { onClick() }.padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    var m = Modifier.clip(RoundedCornerShape(50)).background(if (selected) Green else p.field)
    if (!selected) m = m.border(1.dp, p.line, RoundedCornerShape(50))
    Box(m.clickable { onClick() }.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(text, color = if (selected) GreenText else p.text, fontSize = 14.sp)
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, kb: KeyboardType = KeyboardType.Text) {
    val p = LocalPal.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(20.dp),
        keyboardOptions = KeyboardOptions(keyboardType = kb),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = p.text,
            unfocusedTextColor = p.text,
            focusedBorderColor = p.text,
            unfocusedBorderColor = p.line,
            focusedLabelColor = p.sub,
            unfocusedLabelColor = p.sub,
            cursorColor = p.text
        )
    )
}

@Composable
fun Msg(s: String) {
    Text(s, color = LocalPal.current.sub, fontSize = 14.sp)
}

@Composable
fun TripsScreen() {
    val ctx = LocalContext.current
    val p = LocalPal.current
    var purpose by remember { mutableStateOf("client") }
    var warn by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        val ok = res[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            res[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) {
            warn = ""
            startTrip(ctx, purpose)
        } else {
            warn = tr("perm")
        }
    }
    val monthTrips = Store.trips.filter { inThisMonth(it.start) }
    val km = monthTrips.sumOf { it.meters } / 1000.0
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Heading(tr("trips")) }
        item {
            Card {
                Label(tr("this_month"))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        String.format(java.util.Locale.US, "%.1f", km),
                        color = p.text, fontSize = 44.sp, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    )
                    Text("km", color = p.sub, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
                Msg(tr("claim") + ": RM " + fmtRm(km * Store.rate))
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(p.ink).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (Store.running) {
                    Text(tr("tracking").uppercase(), color = Color(0xFF8E8E93), fontSize = 11.sp,
                        letterSpacing = 1.5.sp, fontFamily = FontFamily.Monospace)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            fmtKm(Store.liveMeters),
                            color = p.inkText, fontSize = 64.sp, fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                        Text("km", color = Color(0xFF8E8E93), fontSize = 16.sp,
                            modifier = Modifier.padding(bottom = 12.dp))
                    }
                    Pill(tr("stop_trip"), false, Modifier.fillMaxWidth()) { stopTrip(ctx) }
                } else {
                    Text(tr("purpose").uppercase(), color = Color(0xFF8E8E93), fontSize = 11.sp,
                        letterSpacing = 1.5.sp, fontFamily = FontFamily.Monospace)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(tr("client"), purpose == "client") { purpose = "client" }
                        Chip(tr("site"), purpose == "site") { purpose = "site" }
                        Chip(tr("personal"), purpose == "personal") { purpose = "personal" }
                    }
                    Pill(tr("start_trip"), false, Modifier.fillMaxWidth()) {
                        if (hasLocationPermission(ctx)) {
                            warn = ""
                            startTrip(ctx, purpose)
                        } else {
                            val perms = if (Build.VERSION.SDK_INT >= 33) {
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            } else {
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            }
                            launcher.launch(perms)
                        }
                    }
                    if (warn.isNotEmpty()) Text(warn, color = Red, fontSize = 13.sp)
                }
            }
        }
        if (Store.trips.isEmpty()) {
            item { Msg(tr("no_trips")) }
        }
        items(Store.trips.sortedByDescending { it.start }, key = { it.id }) { t ->
            Card {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmtTime(t.start, "d MMM, HH:mm") + " - " + fmtTime(t.end, "HH:mm"),
                        color = p.text, fontSize = 15.sp)
                    Text(fmtKm(t.meters) + " km", color = p.text, fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Msg(tr(t.purpose) + " | RM " + fmtRm(t.meters / 1000.0 * Store.rate))
                    Pill(tr("delete"), false) {
                        Store.trips.remove(t)
                        Store.save()
                    }
                }
            }
        }
    }
}

@Composable
fun SitesScreen() {
    val ctx = LocalContext.current
    val p = LocalPal.current
    var place by remember { mutableStateOf("") }
    var client by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var warn by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    fun checkIn() {
        if (place.isBlank()) {
            warn = tr("enter_place")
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
        val loc = bestLastLocation(ctx)
        warn = if (loc == null) tr("gps_wait") else ""
        val now = System.currentTimeMillis()
        Store.visits.add(
            Visit(
                now, place.trim(), client.trim(), now, 0L,
                loc?.latitude ?: 0.0, loc?.longitude ?: 0.0, note.trim()
            )
        )
        Store.save()
        place = ""
        client = ""
        note = ""
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Heading(tr("sites")) }
        item {
            Card {
                Field(place, { place = it }, tr("place"))
                Field(client, { client = it }, tr("client_name"))
                Field(note, { note = it }, tr("note"))
                Pill(tr("check_in"), true, Modifier.fillMaxWidth()) { checkIn() }
                if (warn.isNotEmpty()) Msg(warn)
            }
        }
        if (Store.visits.isEmpty()) {
            item { Msg(tr("no_visits")) }
        }
        items(Store.visits.sortedByDescending { it.inTime }, key = { it.id }) { v ->
            Card {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(v.place, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(fmtTime(v.inTime, "d MMM"), color = p.sub, fontSize = 14.sp)
                }
                if (v.client.isNotEmpty()) Msg(v.client)
                val out = if (v.outTime > 0) fmtTime(v.outTime, "HH:mm") else tr("in_progress")
                Msg(fmtTime(v.inTime, "HH:mm") + " - " + out)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (v.outTime == 0L) {
                        Pill(tr("check_out"), true) {
                            val i = Store.visits.indexOf(v)
                            if (i >= 0) {
                                Store.visits[i] = v.copy(outTime = System.currentTimeMillis())
                                Store.save()
                            }
                        }
                    }
                    Pill(tr("delete"), false) {
                        Store.visits.remove(v)
                        Store.save()
                    }
                }
            }
        }
    }
}

@Composable
fun ExpensesScreen() {
    val p = LocalPal.current
    var kind by remember { mutableStateOf("toll") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var warn by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    var receipt by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf("") }
    var viewing by remember { mutableStateOf("") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) receipt = pending
    }
    if (viewing.isNotEmpty()) {
        val bmp = remember(viewing) {
            try {
                val o = BitmapFactory.Options()
                o.inSampleSize = 2
                BitmapFactory.decodeFile(File(File(ctx.filesDir, "receipts"), viewing).path, o)
            } catch (e: Exception) {
                null
            }
        }
        Column(
            Modifier.fillMaxSize().background(p.bg).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
            Pill(tr("close"), true, Modifier.fillMaxWidth()) { viewing = "" }
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Heading(tr("expenses")) }
        item {
            Card {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(tr("toll"), kind == "toll") { kind = "toll" }
                    Chip(tr("parking"), kind == "parking") { kind = "parking" }
                    Chip(tr("fuel"), kind == "fuel") { kind = "fuel" }
                    Chip(tr("other"), kind == "other") { kind = "other" }
                }
                Field(amount, { amount = it }, tr("amount"), KeyboardType.Decimal)
                Field(note, { note = it }, tr("note"))
                Pill(
                    if (receipt.isEmpty()) tr("receipt") else tr("receipt_ok"),
                    false, Modifier.fillMaxWidth()
                ) {
                    val dir = File(ctx.filesDir, "receipts")
                    dir.mkdirs()
                    val name = "r" + System.currentTimeMillis() + ".jpg"
                    pending = name
                    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", File(dir, name))
                    camera.launch(uri)
                }
                Pill(tr("add"), true, Modifier.fillMaxWidth()) {
                    val a = amount.replace(',', '.').toDoubleOrNull()
                    if (a == null || a <= 0.0) {
                        warn = tr("enter_amount")
                    } else {
                        warn = ""
                        Store.expenses.add(
                            Expense(System.currentTimeMillis(), kind, a, System.currentTimeMillis(), note.trim(), receipt)
                        )
                        Store.save()
                        amount = ""
                        note = ""
                        receipt = ""
                    }
                }
                if (warn.isNotEmpty()) Msg(warn)
            }
        }
        if (Store.expenses.isEmpty()) {
            item { Msg(tr("no_expenses")) }
        }
        items(Store.expenses.sortedByDescending { it.time }, key = { it.id }) { x ->
            Card {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr(x.kind), color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("RM " + fmtRm(x.amount), color = p.text, fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Msg(fmtTime(x.time, "d MMM, HH:mm") + if (x.note.isNotEmpty()) " | " + x.note else "")
                    if (x.receipt.isNotEmpty()) {
                        Pill(tr("view"), false) { viewing = x.receipt }
                    }
                    Pill(tr("delete"), false) {
                        Store.expenses.remove(x)
                        Store.save()
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen() {
    val ctx: Context = LocalContext.current
    var rate by remember { mutableStateOf(fmtRm(Store.rate)) }
    val visits = Store.visits.count { inThisMonth(it.inTime) }
    val spent = Store.expenses.filter { inThisMonth(it.time) }.sumOf { it.amount }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Heading(tr("settings")) }
        item {
            Card {
                Field(rate, {
                    rate = it
                    val v = it.replace(',', '.').toDoubleOrNull()
                    if (v != null && v >= 0.0) {
                        Store.rate = v
                        Store.save()
                    }
                }, tr("rate"), KeyboardType.Decimal)
                Msg(tr("rate_help"))
            }
        }
        item {
            Card {
                Label(tr("language"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("English", Store.lang == "en") { Store.lang = "en"; Store.save() }
                    Chip("Bahasa Malaysia", Store.lang == "ms") { Store.lang = "ms"; Store.save() }
                }
            }
        }
        item {
            Card {
                Label(tr("this_month"))
                Msg(tr("visits") + ": " + visits + " | " + tr("spent") + ": RM " + fmtRm(spent))
                Pill(tr("export"), true, Modifier.fillMaxWidth()) { shareCsv(ctx) }
                Pill(tr("share"), false, Modifier.fillMaxWidth()) { shareText(ctx, summaryText()) }
                Msg(tr("data_help"))
            }
        }
    }
}


@Composable
fun NavScreen() {
    val ctx = LocalContext.current
    val p = LocalPal.current
    var dest by remember { mutableStateOf("") }
    var track by remember { mutableStateOf(true) }
    var warn by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    fun go(app: String, q: String) {
        if (q.isBlank()) {
            warn = tr("enter_dest")
            return
        }
        warn = ""
        if (track && !Store.running) {
            if (hasLocationPermission(ctx)) {
                startTrip(ctx, "client")
            } else {
                launcher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
                return
            }
        }
        openNav(ctx, app, q.trim())
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Heading(tr("navigate")) }
        item {
            Card {
                Field(dest, { dest = it }, tr("where_to"))
                Chip(tr("track_too"), track) { track = !track }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(tr("gmaps"), true, Modifier.weight(1f)) { go("gmaps", dest) }
                    Pill(tr("waze"), true, Modifier.weight(1f)) { go("waze", dest) }
                }
                Pill(tr("save_place"), false, Modifier.fillMaxWidth()) {
                    if (dest.isBlank()) {
                        warn = tr("enter_dest")
                    } else {
                        warn = ""
                        Store.places.add(Place(System.currentTimeMillis(), dest.trim(), dest.trim()))
                        Store.save()
                        dest = ""
                    }
                }
                if (warn.isNotEmpty()) Text(warn, color = Red, fontSize = 13.sp)
            }
        }
        item { Label(tr("saved")) }
        if (Store.places.isEmpty()) {
            item { Msg(tr("no_places")) }
        }
        items(Store.places.toList(), key = { it.id }) { pl ->
            Card {
                Text(pl.name, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(tr("gmaps"), true) { go("gmaps", pl.query) }
                    Pill(tr("waze"), true) { go("waze", pl.query) }
                    Pill(tr("delete"), false) {
                        Store.places.remove(pl)
                        Store.save()
                    }
                }
            }
        }
    }
}
