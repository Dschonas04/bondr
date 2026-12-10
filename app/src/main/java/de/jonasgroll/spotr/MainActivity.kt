package de.jonasgroll.spotr

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.filled.WifiTetheringOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SpotrThema { Oberflaeche() } }
    }
}

/** Ruhige Fläche wie Nexora: warmes Grau bzw. Dunkel, Orange als einziger Akzent, Ecken 4 dp. */
@Composable
private fun SpotrThema(inhalt: @Composable () -> Unit) {
    val dunkel = androidx.compose.foundation.isSystemInDarkTheme()
    val farben = if (dunkel) darkColorScheme(
        primary = Color(0xFFFF9F43), onPrimary = Color(0xFF1F1F1E),
        background = Color(0xFF1F1F1E), surface = Color(0xFF1F1F1E), surfaceContainerHigh = Color(0xFF2A2A28),
        surfaceContainerHighest = Color(0xFF333330), surfaceVariant = Color(0xFF333330),
        onBackground = Color(0xFFE6E5E2), onSurface = Color(0xFFE6E5E2), onSurfaceVariant = Color(0xFF9A9892),
        outline = Color(0xFF4A4A46), outlineVariant = Color(0xFF3A3A37), error = Color(0xFFF28B82),
    ) else lightColorScheme(
        primary = Color(0xFFD9740A), onPrimary = Color.White,
        background = Color(0xFFF7F7F6), surface = Color(0xFFF7F7F6), surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color(0xFFEFEFED), surfaceVariant = Color(0xFFEFEFED),
        onBackground = Color(0xFF37352F), onSurface = Color(0xFF37352F), onSurfaceVariant = Color(0xFF86847F),
        outline = Color(0xFFD3D3CF), outlineVariant = Color(0xFFE2E2DF), error = Color(0xFFC0392B),
    )
    val ecke = RoundedCornerShape(4.dp)
    MaterialTheme(
        colorScheme = farben,
        shapes = Shapes(extraSmall = ecke, small = ecke, medium = ecke, large = ecke, extraLarge = RoundedCornerShape(6.dp)),
        content = inhalt,
    )
}

private fun mb(bytes: Long): String =
    if (bytes >= 1L shl 30) "%.2f GB".format(bytes / 1073741824.0) else "%.0f MB".format(bytes / 1048576.0)

private fun verbrauch(ctx: Context, ab: LocalDate): Long? = try {
    val nsm = ctx.getSystemService(NetworkStatsManager::class.java)
    val start = ab.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val b = nsm.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, start, System.currentTimeMillis())
    b.rxBytes + b.txBytes
} catch (e: Exception) {
    null
}

private fun darfNutzung(ctx: Context): Boolean {
    val ao = ctx.getSystemService(AppOpsManager::class.java)
    return ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
}

private val WAECHTER = listOf(1, 5, 10, 15, 30)

/** Eine Zeile: Titel, Unterzeile, rechts ein Schalter oder Text. */
@Composable
private fun Zeile(titel: String, unter: String? = null, klick: (() -> Unit)? = null, farbe: Color = Color.Unspecified, rechts: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).then(if (klick != null) Modifier.clickable(onClick = klick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.bodyLarge, color = farbe)
            if (unter != null) Text(unter, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        rechts()
    }
}

/** Kleine Abschnittsüberschrift statt eines Kastens. */
@Composable
private fun Abschnitt(titel: String, rechts: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 22.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(titel, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.6.sp)
        rechts()
    }
}

@Composable
private fun Linie() = HorizontalDivider(Modifier.padding(start = 20.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Oberflaeche() {
    val ctx = LocalContext.current
    val sp = remember { Speicher(ctx) }
    val scope = rememberCoroutineScope()
    var an by remember { mutableStateOf(Hotspot.istAn(ctx)) }
    var usbAn by remember { mutableStateOf(Hotspot.usbAn(ctx)) }
    var usbRechner by remember { mutableStateOf(Hotspot.usbRechner(ctx)) }
    var betrieb by remember { mutableStateOf(sp.betrieb) }
    var fenster by remember { mutableStateOf(sp.fenster) }
    var protokoll by remember { mutableStateOf(sp.protokoll) }
    var zuhause by remember { mutableStateOf(sp.zuhauseAktiv) }
    var usbAuto by remember { mutableStateOf(sp.usbAuto) }
    var waechter by remember { mutableIntStateOf(sp.waechter) }
    var radius by remember { mutableIntStateOf(sp.zuhauseRadius) }
    var meldung by remember { mutableStateOf<String?>(null) }
    var arbeitet by remember { mutableStateOf(false) }
    var ortSucht by remember { mutableStateOf(false) }
    var neuesFenster by remember { mutableStateOf(false) }
    var zuhauseOffen by remember { mutableStateOf(false) }
    var alleEintraege by remember { mutableStateOf(false) }
    var rechte by remember { mutableIntStateOf(0) }
    var heute by remember { mutableStateOf<Long?>(null) }
    var monat by remember { mutableStateOf<Long?>(null) }
    val fragen = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { rechte++ }
    val ortRechte = arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)

    fun auffrischen() {
        an = Hotspot.istAn(ctx)
        usbAn = Hotspot.usbAn(ctx)
        usbRechner = Hotspot.usbRechner(ctx)
        protokoll = sp.protokoll
        heute = verbrauch(ctx, LocalDate.now())
        monat = verbrauch(ctx, LocalDate.now().withDayOfMonth(1))
        rechte++
    }

    fun anwenden() = scope.launch(Dispatchers.IO) {
        Planer.pruefen(ctx, "App")
        withContext(Dispatchers.Main) { auffrischen() }
    }

    fun schalten(ziel: Boolean, typ: Int) {
        arbeitet = true
        scope.launch(Dispatchers.IO) {
            val f = Hotspot.setzen(ctx, ziel, typ)
            val name = if (typ == Hotspot.USB) "USB-Tethering" else "Hotspot"
            sp.notieren(if (f == null) "$name ${if (ziel) "an" else "aus"} (App)" else "$name: $f")
            delay(1500)
            withContext(Dispatchers.Main) {
                meldung = f ?: if (typ == Hotspot.WLAN && betrieb != Betrieb.MANUELL && Planer.soll(sp) != ziel) {
                    "Der Betrieb stellt das beim nächsten Prüfen zurück"
                } else null
                arbeitet = false
                auffrischen()
            }
        }
    }

    val lebenszyklus = LocalLifecycleOwner.current
    DisposableEffect(lebenszyklus) {
        val b = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) { auffrischen(); anwenden() } }
        lebenszyklus.lifecycle.addObserver(b)
        onDispose { lebenszyklus.lifecycle.removeObserver(b) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            an = Hotspot.istAn(ctx); usbAn = Hotspot.usbAn(ctx); usbRechner = Hotspot.usbRechner(ctx); protokoll = sp.protokoll
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innen ->
        LazyColumn(Modifier.padding(innen).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            // ---------- Kopf: Zustand ----------
            item {
                val soll = Planer.soll(sp)
                val grund = when {
                    betrieb == Betrieb.MANUELL -> "Manuell geschaltet"
                    soll == true && Planer.zuhauseZaehlt(sp) && sp.zuhauseZuletzt -> "Du bist zuhause"
                    betrieb == Betrieb.IMMER -> "Immer an"
                    soll == true -> "Laut Zeitplan an"
                    else -> "Laut Zeitplan aus"
                }
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
                    Text("Spotr", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (an) Icons.Filled.WifiTethering else Icons.Filled.WifiTetheringOff, null,
                            Modifier.size(28.dp),
                            tint = if (an) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (an) "Hotspot an" else "Hotspot aus", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp)
                            Text(grund, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = an, enabled = !arbeitet, onCheckedChange = { schalten(it, Hotspot.WLAN) })
                    }
                    meldung?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // ---------- Fehlende Rechte ----------
            item {
                key(rechte) {
                    val am = ctx.getSystemService(AlarmManager::class.java)
                    val pm = ctx.getSystemService(PowerManager::class.java)
                    val paket = Uri.parse("package:${ctx.packageName}")
                    val fehlt = listOfNotNull(
                        if (!Hotspot.darfSchalten(ctx)) "Systemeinstellungen ändern" to Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, paket) else null,
                        if (!am.canScheduleExactAlarms()) "Wecker und Erinnerungen" to Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, paket) else null,
                        if (!pm.isIgnoringBatteryOptimizations(ctx.packageName)) "Akku nicht optimieren" to Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, paket) else null,
                        if (!darfNutzung(ctx)) "Nutzungsdaten (für den Verbrauch)" to Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS) else null,
                        if (zuhause && !Ort.eingeschaltet(ctx)) "Standort einschalten" to Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS) else null,
                        if (zuhause && Ort.darf(ctx) && !Ort.darfImHintergrund(ctx)) "Standort: „Immer zulassen“" to Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, paket) else null,
                    )
                    if (fehlt.isNotEmpty()) {
                        Column {
                            Abschnitt("BRAUCHT NOCH")
                            fehlt.forEachIndexed { i, (name, intent) ->
                                if (i > 0) Linie()
                                Zeile(name, "Antippen zum Erlauben", klick = { ctx.startActivity(intent) }, farbe = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // ---------- Verbindungen ----------
            item {
                Abschnitt("VERBINDUNGEN")
                Zeile(
                    "USB-Tethering",
                    when {
                        usbAn -> "An"
                        usbRechner -> "Rechner verbunden"
                        else -> "Kein Rechner am Kabel"
                    },
                ) {
                    Switch(checked = usbAn, enabled = (usbRechner || usbAn) && !arbeitet, onCheckedChange = { schalten(it, Hotspot.USB) })
                }
                if (heute != null) {
                    Linie()
                    Zeile("Mobile Daten", "Heute ${mb(heute!!)} · Monat ${mb(monat ?: 0)}")
                }
            }

            // ---------- Betrieb ----------
            item {
                Abschnitt("BETRIEB")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    val namen = listOf(Betrieb.MANUELL to "Manuell", Betrieb.IMMER to "Immer an", Betrieb.ZEITPLAN to "Zeitplan")
                    namen.forEachIndexed { i, (b, n) ->
                        SegmentedButton(
                            selected = betrieb == b,
                            onClick = { betrieb = b; sp.betrieb = b; sp.notieren("Betrieb: $n"); anwenden() },
                            shape = SegmentedButtonDefaults.itemShape(i, namen.size, RoundedCornerShape(4.dp)),
                            icon = {},
                        ) { Text(n) }
                    }
                }
            }

            // ---------- Zeitplan ----------
            if (betrieb == Betrieb.ZEITPLAN) {
                item {
                    Abschnitt("ZEITFENSTER") {
                        TextButton(onClick = { neuesFenster = true }) {
                            Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Neu")
                        }
                    }
                    if (fenster.isEmpty()) Zeile("Noch kein Zeitfenster", "Außerhalb aller Fenster bleibt der Hotspot aus")
                    fenster.forEachIndexed { i, f ->
                        if (i > 0) Linie()
                        Zeile(f.text()) {
                            IconButton(onClick = {
                                fenster = fenster - f; sp.fenster = fenster; sp.notieren("Zeitfenster gelöscht: ${f.text()}"); anwenden()
                            }) { Icon(Icons.Filled.Close, "Löschen", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }

            // ---------- Einstellungen ----------
            item {
                Abschnitt("EINSTELLUNGEN")
                if (betrieb != Betrieb.MANUELL) {
                    Zeile(
                        "Zuhause aus",
                        if (!zuhause) "Daheim bleibt der Hotspot aus" else if (sp.zuhauseLat == null) "Noch kein Ort gespeichert" else sp.zuhauseStand,
                        klick = { if (zuhause) zuhauseOffen = !zuhauseOffen },
                    ) {
                        Switch(checked = zuhause, onCheckedChange = {
                            zuhause = it; sp.zuhauseAktiv = it; zuhauseOffen = it
                            sp.notieren("Zuhause aus: ${if (it) "an" else "aus"}")
                            if (it && !Ort.darf(ctx)) fragen.launch(ortRechte)
                            anwenden()
                        })
                    }
                    if (zuhause && zuhauseOffen) {
                        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
                            OutlinedButton(enabled = !ortSucht, onClick = {
                                if (!Ort.darf(ctx)) { fragen.launch(ortRechte); return@OutlinedButton }
                                ortSucht = true
                                scope.launch(Dispatchers.IO) {
                                    val l = Ort.aktuell(ctx)
                                    if (l != null) {
                                        sp.zuhauseLat = l.latitude; sp.zuhauseLon = l.longitude; sp.zuhauseZuletzt = true
                                        sp.notieren("Zuhause gespeichert (± ${l.accuracy.toInt()} m)")
                                    }
                                    withContext(Dispatchers.Main) {
                                        ortSucht = false
                                        meldung = if (l == null) "Kein Standort. Ist der Standort eingeschaltet?" else null
                                        anwenden()
                                    }
                                }
                            }) { Text(if (ortSucht) "Suche Standort …" else "Ich bin jetzt zuhause") }
                            Spacer(Modifier.height(10.dp))
                            Text("Umkreis", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(100, 200, 500, 1000).forEach { r ->
                                    FilterChip(selected = radius == r, onClick = { radius = r; sp.zuhauseRadius = r; anwenden() }, label = { Text("$r m") })
                                }
                            }
                        }
                    }
                    Linie()
                }
                Zeile("USB automatisch", "Tethering, sobald ein Rechner am Kabel hängt") {
                    Switch(checked = usbAuto, onCheckedChange = {
                        usbAuto = it; sp.usbAuto = it
                        sp.notieren("USB automatisch: ${if (it) "an" else "aus"}")
                        if (it && android.os.Build.VERSION.SDK_INT >= 33) fragen.launch(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS))
                        UsbDienst.abgleichen(ctx)
                    })
                }
                if (betrieb != Betrieb.MANUELL) {
                    Linie()
                    Zeile("Prüfen alle $waechter Minuten", "Antippen zum Ändern", klick = {
                        waechter = WAECHTER[(WAECHTER.indexOf(waechter) + 1) % WAECHTER.size]
                        sp.waechter = waechter; anwenden()
                    })
                }
            }

            // ---------- Protokoll ----------
            item {
                Abschnitt("PROTOKOLL") {
                    if (protokoll.size > 5) TextButton(onClick = { alleEintraege = !alleEintraege }) { Text(if (alleEintraege) "Weniger" else "Alle") }
                }
            }
            items(if (alleEintraege) protokoll else protokoll.take(5)) { z ->
                Text(
                    z, Modifier.padding(horizontal = 20.dp, vertical = 3.dp),
                    fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (neuesFenster) {
        FensterDialog(
            schliessen = { neuesFenster = false },
            speichern = { f ->
                fenster = fenster + f; sp.fenster = fenster; sp.notieren("Zeitfenster neu: ${f.text()}")
                neuesFenster = false; anwenden()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FensterDialog(schliessen: () -> Unit, speichern: (Fenster) -> Unit) {
    var tage by remember { mutableStateOf((1..7).toSet()) }
    val von = rememberTimePickerState(7, 0, is24Hour = true)
    val bis = rememberTimePickerState(22, 0, is24Hour = true)
    var seite by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = schliessen,
        title = { Text("Zeitfenster") },
        text = {
            Column {
                val namen = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    namen.forEachIndexed { i, n ->
                        FilterChip(
                            selected = (i + 1) in tage,
                            onClick = { tage = if ((i + 1) in tage) tage - (i + 1) else tage + (i + 1) },
                            label = { Text(n) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(seite == 0, { seite = 0 }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Von ${uhr(von.hour * 60 + von.minute)}") }
                    SegmentedButton(seite == 1, { seite = 1 }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Bis ${uhr(bis.hour * 60 + bis.minute)}") }
                }
                Spacer(Modifier.height(8.dp))
                TimeInput(if (seite == 0) von else bis)
            }
        },
        confirmButton = {
            TextButton(enabled = tage.isNotEmpty(), onClick = {
                speichern(Fenster(tage, von.hour * 60 + von.minute, bis.hour * 60 + bis.minute))
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = schliessen) { Text("Abbrechen") } },
    )
}
