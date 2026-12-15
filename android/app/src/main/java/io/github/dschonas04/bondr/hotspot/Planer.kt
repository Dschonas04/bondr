package io.github.dschonas04.bondr.hotspot

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Entscheidet, ob der Hotspot gerade laufen soll, schaltet ihn entsprechend und
 * stellt den nächsten Wecker: zur nächsten Grenze des Zeitplans und, solange der
 * Hotspot laufen soll, im Takt des Wächters.
 */
object Planer {

    /** null heißt: Bondr greift nicht ein (Betrieb manuell). */
    fun soll(sp: Speicher, jetzt: LocalDateTime = LocalDateTime.now()): Boolean? = when (sp.betrieb) {
        Betrieb.MANUELL -> null
        Betrieb.IMMER -> true
        Betrieb.ZEITPLAN -> Regeln.drin(sp.fenster, jetzt)
    }

    private fun naechsteGrenze(sp: Speicher, jetzt: LocalDateTime): LocalDateTime? =
        if (sp.betrieb == Betrieb.ZEITPLAN) Regeln.naechsteGrenze(sp.fenster, jetzt) else null

    /** Zuhause aus gilt nur, wenn eine Wohnung gespeichert ist und Bondr ohnehin steuert. */
    fun zuhauseZaehlt(sp: Speicher) = sp.zuhauseAktiv && sp.zuhauseLat != null && sp.betrieb != Betrieb.MANUELL

    /** Hauptarbeit: im Wecker, beim Start und nach jeder Änderung in der App. Nie gleichzeitig. */
    @Synchronized
    fun pruefen(ctx: Context, grund: String) {
        val sp = Speicher(ctx)
        val grundSoll = soll(sp)
        try {
            schalten(ctx, sp, grund, grundSoll)
        } catch (e: Exception) {
            sp.notieren("Prüfung abgebrochen: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            // Der nächste Wecker steht, auch wenn das Schalten schiefging.
            planen(ctx, sp, grundSoll)
            HotspotKachel.auffrischen(ctx)
        }
    }

    private fun schalten(ctx: Context, sp: Speicher, grund: String, grundSoll: Boolean?) {
        var soll = grundSoll
        var warum = grund
        if (grundSoll == true && zuhauseZaehlt(sp)) {
            val vorher = sp.zuhauseZuletzt
            val z = Ort.zuhause(ctx, sp)
            if (z != null && z != vorher) sp.notieren(if (z) "zuhause angekommen" else "von zuhause weg")
            if (z ?: vorher) { soll = false; warum = "zuhause" }
        }
        if (soll != null) {
            val ist = Hotspot.istAn(ctx)
            if (soll != ist) {
                val fehler = Hotspot.setzen(ctx, soll)
                val was = if (soll) "eingeschaltet" else "ausgeschaltet"
                sp.notieren(if (fehler == null) "$was ($warum)" else "nicht $was: $fehler ($warum)")
            }
        }
        UsbDienst.abgleichen(ctx)
    }

    // grundSoll, nicht das Ergebnis: zuhause muss der Wächter weiter nachsehen,
    // sonst merkt er das Weggehen nicht.
    private fun planen(ctx: Context, sp: Speicher, grundSoll: Boolean?) {
        val jetzt = Instant.now()
        val zone = ZoneId.systemDefault()
        val ziel = Regeln.wecker(
            jetzt, zone, naechsteGrenze(sp, LocalDateTime.ofInstant(jetzt, zone)),
            if (grundSoll == true) sp.waechter.toLong() else null,
        )
        wecken(ctx, ziel, null)
    }

    /**
     * Prüfung in ein paar Sekunden über den Wecker, statt im Empfänger zu warten:
     * ein Empfänger hat nur begrenzt Zeit, danach beendet Android den Vorgang.
     */
    fun spaeter(ctx: Context, sekunden: Long, grund: String) =
        wecken(ctx, Instant.now().plusSeconds(sekunden), grund)

    /** Stellt den einen Wecker der App, null nimmt ihn heraus. */
    private fun wecken(ctx: Context, ziel: Instant?, grund: String?) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        // FLAG_UPDATE_CURRENT ersetzt auch die Extras: ohne Grund heißt es wieder „Zeitplan“.
        val i = Intent(ctx, Wecker::class.java).apply { if (grund != null) putExtra(Wecker.GRUND, grund) }
        val pi = PendingIntent.getBroadcast(ctx, 1, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (ziel == null) {
            am.cancel(pi)
            return
        }
        val ms = ziel.toEpochMilli()
        if (am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }
}

class Wecker : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val r = goAsync()
        Thread {
            try { Planer.pruefen(ctx, intent.getStringExtra(GRUND) ?: "Zeitplan") } finally { r.finish() }
        }.start()
    }

    companion object {
        const val GRUND = "grund"
    }
}

class Systemstart : BroadcastReceiver() {
    private val erwartet = setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
    )

    override fun onReceive(ctx: Context, intent: Intent) {
        // Exportiert: gezielt schicken kann hierher jede App, nur diese Meldungen nicht.
        if (intent.action !in erwartet) return
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Den USB-Dienst gleich starten: nach dem Hochfahren darf die App das
            // noch aus dem Hintergrund. Das Mobilfunknetz braucht aber einen Moment,
            // geschaltet wird deshalb erst in 20 s über den Wecker. Hier zu warten
            // hieße, mit Standortsuche und Schalten die Frist des Empfängers zu reißen.
            UsbDienst.abgleichen(ctx)
            Planer.spaeter(ctx, 20, "Gerätestart")
            return
        }
        val r = goAsync()
        Thread {
            try { Planer.pruefen(ctx, "System") } finally { r.finish() }
        }.start()
    }
}

class HotspotSteuerung : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val r = goAsync()
        Thread {
            try {
                val sp = Speicher(ctx)
                intent.getStringExtra("betrieb")?.let { b ->
                    runCatching { Betrieb.valueOf(b.uppercase()) }.getOrNull()?.let { sp.betrieb = it; sp.notieren("Betrieb: ${it.name.lowercase()} (adb)") }
                }
                if (intent.getBooleanExtra("zuhause_hier", false)) {
                    val l = Ort.aktuell(ctx)
                    if (l != null) {
                        sp.zuhauseLat = l.latitude; sp.zuhauseLon = l.longitude; sp.zuhauseAktiv = true
                        sp.notieren("Zuhause gespeichert (± ${l.accuracy.toInt()} m, adb)")
                    } else {
                        sp.notieren("Zuhause nicht gespeichert: kein Standort (adb)")
                    }
                }
                // Übernahme von einem anderen Gerät oder aus Spotr: Ort als "Breite,Länge", Fenster als JSON
                intent.getStringExtra("zuhause_ort")?.split(",")?.mapNotNull { it.trim().toDoubleOrNull() }?.takeIf { it.size == 2 }?.let {
                    sp.zuhauseLat = it[0]; sp.zuhauseLon = it[1]; sp.notieren("Zuhause übernommen (adb)")
                }
                if (intent.hasExtra("radius")) sp.zuhauseRadius = intent.getIntExtra("radius", sp.zuhauseRadius)
                if (intent.hasExtra("waechter")) sp.waechter = intent.getIntExtra("waechter", sp.waechter)
                intent.getStringExtra("fenster")?.let { sp.fensterJson = it }
                if (intent.hasExtra("usb_auto")) sp.usbAuto = intent.getBooleanExtra("usb_auto", true)
                if (intent.hasExtra("usb")) {
                    val u = intent.getBooleanExtra("usb", true)
                    val f = Hotspot.setzen(ctx, u, Hotspot.USB)
                    sp.notieren(if (f == null) (if (u) "USB-Tethering an (adb)" else "USB-Tethering aus (adb)") else "USB (adb): $f")
                    r.resultData = f ?: "ok"
                }
                if (intent.hasExtra("zuhause")) sp.zuhauseAktiv = intent.getBooleanExtra("zuhause", true)
                if (intent.hasExtra("an")) {
                    val an = intent.getBooleanExtra("an", true)
                    val fehler = Hotspot.setzen(ctx, an)
                    sp.notieren(if (fehler == null) (if (an) "eingeschaltet (adb)" else "ausgeschaltet (adb)") else "adb: $fehler")
                    r.resultData = fehler ?: "ok"
                }
                Planer.pruefen(ctx, "adb")
                val an = Hotspot.istAn(ctx)
                r.resultCode = if (an) 1 else 0
                if (!intent.hasExtra("an")) {
                    r.resultData = (if (an) "an" else "aus") + (if (Planer.zuhauseZaehlt(sp)) ", ${sp.zuhauseStand}" else "") +
                        ", USB: " + (if (Hotspot.usbAn(ctx)) "an" else if (Hotspot.usbRechner(ctx)) "Rechner verbunden" else "kein Rechner")
                }
            } finally { r.finish() }
        }.start()
    }
}
