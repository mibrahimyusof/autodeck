package my.autodeck.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val en = mapOf(
    "trips" to "Trips", "sites" to "Sites", "expenses" to "Expenses", "settings" to "Settings",
    "this_month" to "This month", "claim" to "Claim", "start_trip" to "Start trip",
    "stop_trip" to "Stop trip", "tracking" to "Tracking", "purpose" to "Purpose",
    "client" to "Client", "site" to "Site", "personal" to "Personal", "no_trips" to "No trips yet.",
    "delete" to "Delete", "place" to "Place", "client_name" to "Client", "note" to "Note",
    "check_in" to "Check in here", "check_out" to "Check out", "no_visits" to "No visits yet.",
    "in_progress" to "In progress", "toll" to "Toll", "parking" to "Parking", "fuel" to "Fuel",
    "other" to "Other", "amount" to "Amount (RM)", "add" to "Add expense",
    "no_expenses" to "No expenses yet.", "rate" to "Rate per km (RM)", "language" to "Language",
    "export" to "Export this month (CSV)", "share" to "Share summary", "visits" to "Visits",
    "spent" to "Spent", "gps_wait" to "No GPS fix yet. Location saved as unknown.",
    "rate_help" to "Use the rate your employer or client pays you.",
    "data_help" to "All data stays on this phone.", "enter_place" to "Enter a place name first.",
    "enter_amount" to "Enter an amount first.", "receipt" to "Add receipt photo", "receipt_ok" to "Receipt attached", "view" to "View receipt", "close" to "Close",
    "navigate" to "Navigate", "where_to" to "Where to? (place or address)", "gmaps" to "Google Maps", "waze" to "Waze",
    "save_place" to "Save place", "saved" to "Saved places", "track_too" to "Track this trip for mileage", "no_places" to "No saved places yet.", "go" to "Go",
    "enter_dest" to "Enter a destination first.",
    "nav_start" to "Start", "nav_end" to "End", "nav_next" to "Next turn", "nav_arrive" to "Arrive", "nav_arrived" to "You have arrived",
    "nav_nogps" to "No GPS yet. Step outside and try again.", "nav_search" to "Finding route...", "nav_notfound" to "Place not found.",
    "nav_neterr" to "Could not get a route. Check your internet.", "nav_note" to "Route by OpenStreetMap, no live traffic. Use Google Maps or Waze for traffic.",
    "split" to "Open beside Autodeck (split screen)", "split_help" to "First put Autodeck in split screen: open Recent apps, tap the Autodeck icon, choose Open in split screen. Then Google Maps or Waze opens in the other half.",
    "trip" to "Trip", "ready" to "Ready", "live" to "Live", "in_app" to "In-app map",
    "music" to "Music", "chat" to "WhatsApp", "phone" to "Phone", "map_open" to "In-app map", "no_app" to "That app is not installed.", "back" to "Back",
    "perm" to "Location permission is needed to track a trip."
)

private val ms = mapOf(
    "trips" to "Perjalanan", "sites" to "Lawatan", "expenses" to "Perbelanjaan", "settings" to "Tetapan",
    "this_month" to "Bulan ini", "claim" to "Tuntutan", "start_trip" to "Mula perjalanan",
    "stop_trip" to "Tamat perjalanan", "tracking" to "Menjejak", "purpose" to "Tujuan",
    "client" to "Pelanggan", "site" to "Tapak", "personal" to "Peribadi", "no_trips" to "Belum ada perjalanan.",
    "delete" to "Padam", "place" to "Tempat", "client_name" to "Pelanggan", "note" to "Nota",
    "check_in" to "Daftar masuk di sini", "check_out" to "Daftar keluar", "no_visits" to "Belum ada lawatan.",
    "in_progress" to "Sedang berjalan", "toll" to "Tol", "parking" to "Parkir", "fuel" to "Minyak",
    "other" to "Lain-lain", "amount" to "Jumlah (RM)", "add" to "Tambah perbelanjaan",
    "no_expenses" to "Belum ada perbelanjaan.", "rate" to "Kadar per km (RM)", "language" to "Bahasa",
    "export" to "Eksport bulan ini (CSV)", "share" to "Kongsi ringkasan", "visits" to "Lawatan",
    "spent" to "Belanja", "gps_wait" to "Belum ada isyarat GPS. Lokasi disimpan sebagai tidak diketahui.",
    "rate_help" to "Guna kadar yang dibayar majikan atau pelanggan anda.",
    "data_help" to "Semua data kekal pada telefon ini.", "enter_place" to "Masukkan nama tempat dahulu.",
    "enter_amount" to "Masukkan jumlah dahulu.", "receipt" to "Tambah gambar resit", "receipt_ok" to "Resit dilampirkan", "view" to "Lihat resit", "close" to "Tutup",
    "navigate" to "Navigasi", "where_to" to "Ke mana? (tempat atau alamat)", "gmaps" to "Google Maps", "waze" to "Waze",
    "save_place" to "Simpan tempat", "saved" to "Tempat disimpan", "track_too" to "Jejak perjalanan ini untuk tuntutan", "no_places" to "Belum ada tempat disimpan.", "go" to "Pergi",
    "enter_dest" to "Masukkan destinasi dahulu.",
    "nav_start" to "Mula", "nav_end" to "Tamat", "nav_next" to "Belokan seterusnya", "nav_arrive" to "Tiba", "nav_arrived" to "Anda telah tiba",
    "nav_nogps" to "Belum ada GPS. Keluar ke kawasan terbuka dan cuba lagi.", "nav_search" to "Mencari laluan...", "nav_notfound" to "Tempat tidak dijumpai.",
    "nav_neterr" to "Tidak dapat laluan. Semak internet anda.", "nav_note" to "Laluan oleh OpenStreetMap, tiada trafik langsung. Guna Google Maps atau Waze untuk trafik.",
    "split" to "Buka di sebelah Autodeck (skrin dibahagi)", "split_help" to "Letak Autodeck dalam skrin dibahagi dahulu: buka Apl terkini, ketik ikon Autodeck, pilih Buka dalam skrin dibahagi. Kemudian Google Maps atau Waze dibuka di separuh lagi.",
    "trip" to "Perjalanan", "ready" to "Sedia", "live" to "Langsung", "in_app" to "Peta dalam apl",
    "music" to "Muzik", "chat" to "WhatsApp", "phone" to "Telefon", "map_open" to "Peta dalam apl", "no_app" to "Apl itu tidak dipasang.", "back" to "Kembali",
    "perm" to "Kebenaran lokasi diperlukan untuk menjejak perjalanan."
)

fun tr(key: String): String {
    val m = if (Store.lang == "ms") ms else en
    return m[key] ?: (if (Store.lang == "ms") extraMs else extraEn)[key] ?: key
}

fun fmtTime(t: Long, pattern: String): String =
    SimpleDateFormat(pattern, Locale.getDefault()).format(Date(t))

fun fmtKm(meters: Double): String = String.format(Locale.US, "%.1f", meters / 1000.0)

fun fmtRm(v: Double): String = String.format(Locale.US, "%.2f", v)

fun inThisMonth(t: Long): Boolean {
    val now = Calendar.getInstance()
    val c = Calendar.getInstance()
    c.timeInMillis = t
    return c.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        c.get(Calendar.MONTH) == now.get(Calendar.MONTH)
}

fun hasLocationPermission(ctx: Context): Boolean =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

fun bestLastLocation(ctx: Context): Location? {
    if (!hasLocationPermission(ctx)) return null
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    var best: Location? = null
    for (provider in listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )) {
        try {
            val l = lm.getLastKnownLocation(provider)
            if (l != null && (best == null || l.time > best.time)) best = l
        } catch (e: SecurityException) {
            // permission revoked while running
        } catch (e: IllegalArgumentException) {
            // provider missing on this phone
        }
    }
    return best
}

fun startTrip(ctx: Context, purpose: String) {
    Store.liveMeters = 0.0
    Store.runStart = System.currentTimeMillis()
    Store.runPurpose = purpose
    Store.running = true
    ContextCompat.startForegroundService(ctx, Intent(ctx, TrackingService::class.java))
}

fun stopTrip(ctx: Context) {
    ctx.stopService(Intent(ctx, TrackingService::class.java))
    if (Store.running) {
        val now = System.currentTimeMillis()
        Store.trips.add(
            Trip(now, Store.runStart, now, Store.liveMeters, Store.runPurpose, "")
        )
        Store.running = false
        Store.save()
    }
}

private fun csv(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""

fun monthReport(): String {
    val sb = StringBuilder()
    sb.append("Autodeck report ").append(fmtTime(System.currentTimeMillis(), "yyyy-MM")).append("\n\n")
    sb.append("TRIPS\nDate,Start,End,Km,Purpose,Claim RM\n")
    for (t in Store.trips.filter { inThisMonth(it.start) }.sortedBy { it.start }) {
        sb.append(fmtTime(t.start, "yyyy-MM-dd")).append(',')
            .append(fmtTime(t.start, "HH:mm")).append(',')
            .append(fmtTime(t.end, "HH:mm")).append(',')
            .append(fmtKm(t.meters)).append(',')
            .append(csv(t.purpose)).append(',')
            .append(fmtRm(t.meters / 1000.0 * Store.rate)).append('\n')
    }
    sb.append("\nVISITS\nDate,In,Out,Place,Client,Lat,Lon,Note\n")
    for (v in Store.visits.filter { inThisMonth(it.inTime) }.sortedBy { it.inTime }) {
        sb.append(fmtTime(v.inTime, "yyyy-MM-dd")).append(',')
            .append(fmtTime(v.inTime, "HH:mm")).append(',')
            .append(if (v.outTime > 0) fmtTime(v.outTime, "HH:mm") else "").append(',')
            .append(csv(v.place)).append(',')
            .append(csv(v.client)).append(',')
            .append(String.format(Locale.US, "%.5f", v.lat)).append(',')
            .append(String.format(Locale.US, "%.5f", v.lon)).append(',')
            .append(csv(v.note)).append('\n')
    }
    sb.append("\nEXPENSES\nDate,Type,Amount RM,Note\n")
    for (x in Store.expenses.filter { inThisMonth(it.time) }.sortedBy { it.time }) {
        sb.append(fmtTime(x.time, "yyyy-MM-dd")).append(',')
            .append(csv(x.kind)).append(',')
            .append(fmtRm(x.amount)).append(',')
            .append(csv(x.note)).append('\n')
    }
    return sb.toString()
}

fun summaryText(): String {
    val trips = Store.trips.filter { inThisMonth(it.start) }
    val km = trips.sumOf { it.meters } / 1000.0
    val visits = Store.visits.count { inThisMonth(it.inTime) }
    val spent = Store.expenses.filter { inThisMonth(it.time) }.sumOf { it.amount }
    return "Autodeck " + fmtTime(System.currentTimeMillis(), "MMMM yyyy") + "\n" +
        "Distance: " + String.format(Locale.US, "%.1f", km) + " km\n" +
        "Mileage claim: RM " + fmtRm(km * Store.rate) + "\n" +
        "Site visits: " + visits + "\n" +
        "Expenses: RM " + fmtRm(spent)
}

fun shareText(ctx: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND)
    i.type = "text/plain"
    i.putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(i, "Autodeck"))
}

fun shareCsv(ctx: Context) {
    val dir = File(ctx.cacheDir, "reports")
    dir.mkdirs()
    val f = File(dir, "autodeck-" + fmtTime(System.currentTimeMillis(), "yyyy-MM") + ".csv")
    f.writeText(monthReport())
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    val i = Intent(Intent.ACTION_SEND)
    i.type = "text/csv"
    i.putExtra(Intent.EXTRA_STREAM, uri)
    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, "Autodeck CSV"))
}

fun openNav(ctx: Context, app: String, query: String, split: Boolean = false) {
    val q = Uri.encode(query)
    val web = if (app == "waze") "https://waze.com/ul?q=$q&navigate=yes"
    else "https://www.google.com/maps/dir/?api=1&destination=$q&travelmode=driving"
    val i = if (app == "waze") {
        Intent(Intent.ACTION_VIEW, Uri.parse(web))
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$q")).setPackage("com.google.android.apps.maps")
    }
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (split) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
    try {
        ctx.startActivity(i)
    } catch (e: ActivityNotFoundException) {
        val w = Intent(Intent.ACTION_VIEW, Uri.parse(web))
        w.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(w)
        } catch (e2: ActivityNotFoundException) {
            // no browser or maps app installed
        }
    }
}

fun launchApp(ctx: Context, pkgs: List<String>, split: Boolean): Boolean {
    for (pkg in pkgs) {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: continue
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (split) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        try {
            ctx.startActivity(i)
            return true
        } catch (e: ActivityNotFoundException) {
            // try the next package
        }
    }
    return false
}

fun openDialer(ctx: Context, split: Boolean) {
    val i = Intent(Intent.ACTION_DIAL)
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (split) i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
    try {
        ctx.startActivity(i)
    } catch (e: ActivityNotFoundException) {
        // no dialer
    }
}
