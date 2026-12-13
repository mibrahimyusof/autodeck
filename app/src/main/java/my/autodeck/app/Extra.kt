package my.autodeck.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val extraEn = mapOf(
    "drive" to "Drive", "media" to "Media", "car" to "Car", "business" to "Business",
    "prev" to "Prev", "play" to "Play", "pause" to "Pause", "next" to "Next",
    "nothing" to "Nothing playing", "lyrics" to "Lyrics", "no_lyrics" to "No lyrics found.",
    "youtube" to "YouTube (parked only)", "locked" to "Locked while the car is moving.",
    "open_music" to "Open music app", "theme" to "Theme", "auto" to "Auto", "day" to "Day",
    "night" to "Night", "accent" to "Accent colour", "wallpaper" to "Live wallpaper",
    "read_aloud" to "Read messages aloud while driving",
    "enable_access" to "Allow music and message access",
    "access_help" to "Opens Android settings. Turn on Autodeck there so it can see the playing song and read new messages.",
    "messages" to "Messages", "odo" to "Odometer (km)", "tng" to "Touch 'n Go balance (RM)",
    "tng_low" to "Low balance. Top up before tolls.", "fuel" to "Fuel", "litres" to "Litres",
    "rm" to "Amount (RM)", "add_fuel" to "Add fill-up", "avg" to "Average",
    "service" to "Service reminders", "svc_name" to "Reminder (for example Engine oil)",
    "every_km" to "Every (km)", "add_reminder" to "Add reminder", "done" to "Done",
    "due_in" to "due in", "overdue" to "overdue by", "save" to "Save",
    "need_odo" to "Set the odometer first.", "kml" to "km/L", "cost_km" to "RM per km",
    "last" to "Recent fill-ups", "apps" to "Apps", "recenter" to "Recenter", "rerouting" to "Rerouting...", "poi_fuel" to "Petrol", "poi_food" to "Food", "poi_park" to "Parking", "poi_none" to "Nothing found nearby.", "camera" to "Speed camera", "playing" to "Playing", "fix_input" to "Check the numbers and try again."
)

val extraMs = mapOf(
    "drive" to "Pandu", "media" to "Media", "car" to "Kereta", "business" to "Perniagaan",
    "prev" to "Sebelum", "play" to "Main", "pause" to "Jeda", "next" to "Seterusnya",
    "nothing" to "Tiada yang dimainkan", "lyrics" to "Lirik", "no_lyrics" to "Lirik tidak dijumpai.",
    "youtube" to "YouTube (semasa berhenti sahaja)", "locked" to "Dikunci semasa kereta bergerak.",
    "open_music" to "Buka apl muzik", "theme" to "Tema", "auto" to "Auto", "day" to "Siang",
    "night" to "Malam", "accent" to "Warna aksen", "wallpaper" to "Kertas dinding langsung",
    "read_aloud" to "Baca mesej dengan kuat semasa memandu",
    "enable_access" to "Benarkan akses muzik dan mesej",
    "access_help" to "Membuka tetapan Android. Hidupkan Autodeck di sana supaya ia boleh nampak lagu dan membaca mesej baharu.",
    "messages" to "Mesej", "odo" to "Odometer (km)", "tng" to "Baki Touch 'n Go (RM)",
    "tng_low" to "Baki rendah. Tambah nilai sebelum tol.", "fuel" to "Minyak", "litres" to "Liter",
    "rm" to "Jumlah (RM)", "add_fuel" to "Tambah isi minyak", "avg" to "Purata",
    "service" to "Peringatan servis", "svc_name" to "Peringatan (contoh Minyak enjin)",
    "every_km" to "Setiap (km)", "add_reminder" to "Tambah peringatan", "done" to "Siap",
    "due_in" to "lagi", "overdue" to "lewat", "save" to "Simpan",
    "need_odo" to "Tetapkan odometer dahulu.", "kml" to "km/L", "cost_km" to "RM per km",
    "last" to "Isi minyak terkini", "apps" to "Apl", "recenter" to "Pusat semula", "rerouting" to "Mencari laluan baharu...", "poi_fuel" to "Minyak", "poi_food" to "Makan", "poi_park" to "Parkir", "poi_none" to "Tiada di sekitar.", "camera" to "Kamera laju", "playing" to "Dimainkan", "fix_input" to "Semak nombor dan cuba lagi."
)

@Composable
fun Wallpaper() {
    val t = rememberInfiniteTransition(label = "wall")
    val a by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(19000, easing = LinearEasing), RepeatMode.Reverse),
        label = "a"
    )
    val b by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(27000, easing = LinearEasing), RepeatMode.Reverse),
        label = "b"
    )
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val c1 = Offset(w * (0.15f + 0.6f * a), h * (0.2f + 0.25f * b))
        val c2 = Offset(w * (0.85f - 0.6f * b), h * (0.7f - 0.3f * a))
        val c3 = Offset(w * (0.5f + 0.3f * (a - b)), h * (0.45f + 0.2f * a))
        drawCircle(
            Brush.radialGradient(listOf(Green.copy(alpha = 0.55f), Color.Transparent), center = c1, radius = w * 0.9f),
            radius = w * 0.9f, center = c1
        )
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF3A5BA0).copy(alpha = 0.30f), Color.Transparent), center = c2, radius = w * 0.8f),
            radius = w * 0.8f, center = c2
        )
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF8E5BA8).copy(alpha = 0.22f), Color.Transparent), center = c3, radius = w * 0.7f),
            radius = w * 0.7f, center = c3
        )
    }
}
