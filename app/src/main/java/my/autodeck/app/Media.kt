package my.autodeck.app

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Locale

class MediaListener : NotificationListenerService() {
    private var tts: TextToSpeech? = null
    private val chatApps = setOf(
        "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.google.android.apps.messaging"
    )

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.setLanguage(if (Store.lang == "ms") Locale("ms", "MY") else Locale.UK)
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!chatApps.contains(sbn.packageName)) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val e = n.extras
        val from = e.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return
        Handler(Looper.getMainLooper()).post {
            Store.messages.add(0, MsgItem(from, text, System.currentTimeMillis()))
            while (Store.messages.size > 20) Store.messages.removeAt(Store.messages.size - 1)
        }
        if (Store.readAloud && Store.speedKmh > 5.0) {
            val say = if (Store.lang == "ms") "Mesej daripada $from. $text" else "Message from $from. $text"
            tts?.speak(say, TextToSpeech.QUEUE_ADD, null, "msg")
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}

fun parseLrc(s: String): List<Pair<Long, String>> {
    val out = ArrayList<Pair<Long, String>>()
    val re = Regex("\\[(\\d+):(\\d+)(?:[.:](\\d+))?\\](.*)")
    for (line in s.split("\n")) {
        val m = re.find(line.trim()) ?: continue
        val mm = m.groupValues[1].toLong()
        val ss = m.groupValues[2].toLong()
        val fr = m.groupValues[3]
        val ms = if (fr.isEmpty()) 0L else fr.padEnd(3, '0').take(3).toLong()
        out.add(Pair(mm * 60000 + ss * 1000 + ms, m.groupValues[4].trim()))
    }
    return out
}

fun fetchLyrics(artist: String, title: String, done: (List<Pair<Long, String>>, String) -> Unit) {
    val main = Handler(Looper.getMainLooper())
    Thread {
        var synced = ""
        var plain = ""
        try {
            val j = JSONObject(
                httpGet(
                    "https://lrclib.net/api/get?artist_name=" + Uri.encode(artist) +
                        "&track_name=" + Uri.encode(title)
                )
            )
            if (!j.isNull("syncedLyrics")) synced = j.getString("syncedLyrics")
            if (!j.isNull("plainLyrics")) plain = j.getString("plainLyrics")
        } catch (e: Exception) {
            // no lyrics for this song or no internet
        }
        val lines = parseLrc(synced)
        main.post { done(lines, plain) }
    }.start()
}

@Composable
fun MediaScreen() {
    val ctx = LocalContext.current
    val p = LocalPal.current
    var ctrl by remember { mutableStateOf<MediaController?>(null) }
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var pos by remember { mutableLongStateOf(0L) }
    var lrc by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var plain by remember { mutableStateOf("") }
    var lyricsFor by remember { mutableStateOf("") }
    var warn by remember { mutableStateOf("") }
    val enabled = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    LaunchedEffect(enabled) {
        val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        while (true) {
            val c: MediaController? = try {
                msm.getActiveSessions(ComponentName(ctx, MediaListener::class.java)).firstOrNull()
            } catch (e: SecurityException) {
                null
            }
            ctrl = c
            val md = c?.metadata
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
            Store.nowTitle = title
            val st = c?.playbackState
            playing = st?.state == PlaybackState.STATE_PLAYING
            pos = if (st != null) {
                var x = st.position
                if (st.state == PlaybackState.STATE_PLAYING) {
                    x += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
                }
                x
            } else 0L
            val key = "$artist|$title"
            if (title.isNotEmpty() && key != lyricsFor) {
                lyricsFor = key
                lrc = emptyList()
                plain = ""
                fetchLyrics(artist, title) { l, pl ->
                    lrc = l
                    plain = pl
                }
            }
            delay(600)
        }
    }

    val idx = lrc.indexOfLast { it.first <= pos }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Heading(tr("media")) }
        if (!enabled) {
            item {
                Card {
                    Msg(tr("access_help"))
                    Pill(tr("enable_access"), true, Modifier.fillMaxWidth()) {
                        val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(i)
                    }
                }
            }
        }
        item {
            Card {
                if (title.isEmpty()) {
                    Text(tr("nothing"), color = p.sub, fontSize = 18.sp)
                } else {
                    Text(title, color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                    Text(artist, color = p.sub, fontSize = 16.sp, maxLines = 1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(tr("prev"), false, Modifier.weight(1f)) { ctrl?.transportControls?.skipToPrevious() }
                    Pill(if (playing) tr("pause") else tr("play"), true, Modifier.weight(1f)) {
                        if (playing) ctrl?.transportControls?.pause() else ctrl?.transportControls?.play()
                    }
                    Pill(tr("next"), false, Modifier.weight(1f)) { ctrl?.transportControls?.skipToNext() }
                }
            }
        }
        item {
            Column2(p) {
                Label(tr("lyrics"))
                if (lrc.isNotEmpty() && idx >= 0) {
                    if (idx > 0) {
                        Text(lrc[idx - 1].second, color = p.sub, fontSize = 15.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth())
                    }
                    Text(lrc[idx].second.ifEmpty { "..." }, color = Color(0xFF7FB59A), fontSize = 24.sp,
                        fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth())
                    if (idx + 1 < lrc.size) {
                        Text(lrc[idx + 1].second, color = p.sub, fontSize = 15.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth())
                    }
                } else if (lrc.isNotEmpty()) {
                    Text(lrc[0].second, color = p.sub, fontSize = 18.sp)
                } else if (plain.isNotEmpty()) {
                    Text(plain, color = p.text, fontSize = 15.sp)
                } else {
                    Msg(tr("no_lyrics"))
                }
            }
        }
        item {
            Card {
                Pill(tr("open_music"), false, Modifier.fillMaxWidth()) {
                    launchApp(ctx, listOf("com.spotify.music", "com.google.android.apps.youtube.music"), false)
                }
                Pill(tr("youtube"), false, Modifier.fillMaxWidth()) {
                    if (Store.speedKmh > 5.0) {
                        warn = tr("locked")
                    } else {
                        warn = ""
                        launchApp(ctx, listOf("com.google.android.youtube"), false)
                    }
                }
                if (warn.isNotEmpty()) Text(warn, color = Red, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun Column2(p: Pal, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(content)
}


@Composable
fun LyricsTicker() {
    val ctx = LocalContext.current
    val enabled = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        var lrc: List<Pair<Long, String>> = emptyList()
        var lyricsFor = ""
        while (true) {
            val c: MediaController? = try {
                msm.getActiveSessions(ComponentName(ctx, MediaListener::class.java)).firstOrNull()
            } catch (e: SecurityException) {
                null
            }
            val md = c?.metadata
            val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
            val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
            Store.nowTitle = title
            Store.nowArtist = artist
            Store.mediaCtrl = c
            Store.art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            val st = c?.playbackState
            Store.playing = st?.state == PlaybackState.STATE_PLAYING
            var pos = 0L
            if (st != null) {
                pos = st.position
                if (st.state == PlaybackState.STATE_PLAYING) {
                    pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
                }
            }
            val key = "$artist|$title"
            if (title.isNotEmpty() && key != lyricsFor) {
                lyricsFor = key
                lrc = emptyList()
                Store.lyric = ""
                fetchLyrics(artist, title) { l, _ -> lrc = l }
            }
            if (title.isEmpty()) {
                lyricsFor = ""
                Store.lyric = ""
            } else {
                val i = lrc.indexOfLast { it.first <= pos }
                Store.lyric = if (i >= 0) lrc[i].second else ""
            }
            delay(500)
        }
    }
}
