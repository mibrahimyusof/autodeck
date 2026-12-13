package my.autodeck.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private fun num(s: String): Double? = s.replace(',', '.').trim().toDoubleOrNull()

@Composable
fun CarScreen() {
    val p = LocalPal.current
    var odoText by remember { mutableStateOf(if (Store.odo > 0) String.format(Locale.US, "%.0f", Store.odo) else "") }
    var tngText by remember { mutableStateOf(if (Store.tng >= 0) fmtRm(Store.tng) else "") }
    var litres by remember { mutableStateOf("") }
    var rm by remember { mutableStateOf("") }
    var svc by remember { mutableStateOf("") }
    var every by remember { mutableStateOf("10000") }
    var warn by remember { mutableStateOf("") }

    val fuels = Store.fuels.sortedBy { it.odo }
    var kml = 0.0
    var costKm = 0.0
    if (fuels.size >= 2) {
        val last = fuels[fuels.size - 1]
        val prev = fuels[fuels.size - 2]
        val km = last.odo - prev.odo
        if (km > 0 && last.litres > 0) {
            kml = km / last.litres
            costKm = last.rm / km
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Heading(tr("car")) }
        item {
            Card {
                Field(odoText, { odoText = it }, tr("odo"), KeyboardType.Decimal)
                Field(tngText, { tngText = it }, tr("tng"), KeyboardType.Decimal)
                if (Store.tng in 0.0..10.0) Text(tr("tng_low"), color = Red, fontSize = 14.sp)
                Pill(tr("save"), true, Modifier.fillMaxWidth()) {
                    val o = num(odoText)
                    if (o != null && o >= 0) Store.odo = o
                    val t = num(tngText)
                    if (t != null && t >= 0) Store.tng = t
                    Store.save()
                }
            }
        }
        item {
            Card {
                Label(tr("fuel"))
                if (kml > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(String.format(Locale.US, "%.1f", kml) + " " + tr("kml"), color = p.text,
                            fontSize = 26.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        Text("RM " + String.format(Locale.US, "%.2f", costKm) + " / km", color = p.sub, fontSize = 14.sp)
                    }
                }
                Field(litres, { litres = it }, tr("litres"), KeyboardType.Decimal)
                Field(rm, { rm = it }, tr("rm"), KeyboardType.Decimal)
                Pill(tr("add_fuel"), true, Modifier.fillMaxWidth()) {
                    val l = num(litres)
                    val r = num(rm)
                    if (Store.odo <= 0) {
                        warn = tr("need_odo")
                    } else if (l == null || r == null || l <= 0 || r <= 0) {
                        warn = tr("fix_input")
                    } else {
                        warn = ""
                        Store.fuels.add(Fuel(System.currentTimeMillis(), System.currentTimeMillis(), Store.odo, l, r))
                        Store.save()
                        litres = ""
                        rm = ""
                    }
                }
                if (warn.isNotEmpty()) Text(warn, color = Red, fontSize = 14.sp)
            }
        }
        if (Store.fuels.isNotEmpty()) {
            item { Label(tr("last")) }
            items(Store.fuels.sortedByDescending { it.time }.take(5), key = { it.id }) { f ->
                Card {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtTime(f.time, "d MMM") + " | " + String.format(Locale.US, "%.0f", f.odo) + " km",
                            color = p.text, fontSize = 15.sp)
                        Text(String.format(Locale.US, "%.1f", f.litres) + " L | RM " + fmtRm(f.rm),
                            color = p.sub, fontSize = 14.sp)
                    }
                    Pill(tr("delete"), false) {
                        Store.fuels.remove(f)
                        Store.save()
                    }
                }
            }
        }
        item { Label(tr("service")) }
        item {
            Card {
                Field(svc, { svc = it }, tr("svc_name"))
                Field(every, { every = it }, tr("every_km"), KeyboardType.Number)
                Pill(tr("add_reminder"), true, Modifier.fillMaxWidth()) {
                    val e = num(every)
                    if (svc.isBlank() || e == null || e <= 0) {
                        warn = tr("fix_input")
                    } else {
                        warn = ""
                        Store.cares.add(Care(System.currentTimeMillis(), svc.trim(), e, Store.odo))
                        Store.save()
                        svc = ""
                    }
                }
            }
        }
        items(Store.cares.toList(), key = { it.id }) { c ->
            val left = c.everyKm - (Store.odo - c.lastOdo)
            Card {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(c.name, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    val soon = left < 500
                    Text(
                        if (left >= 0) tr("due_in") + " " + String.format(Locale.US, "%.0f", left) + " km"
                        else tr("overdue") + " " + String.format(Locale.US, "%.0f", -left) + " km",
                        color = if (soon) Red else p.sub, fontSize = 14.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(tr("done"), true) {
                        val i = Store.cares.indexOf(c)
                        if (i >= 0) {
                            Store.cares[i] = c.copy(lastOdo = Store.odo)
                            Store.save()
                        }
                    }
                    Pill(tr("delete"), false) {
                        Store.cares.remove(c)
                        Store.save()
                    }
                }
            }
        }
    }
}
