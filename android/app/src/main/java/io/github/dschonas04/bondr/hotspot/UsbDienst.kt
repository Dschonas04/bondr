package io.github.dschonas04.bondr.hotspot

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import io.github.dschonas04.bondr.MainActivity
import io.github.dschonas04.bondr.R

/**
 * Wartet auf einen Rechner am USB-Kabel und schaltet dann USB-Tethering ein.
 * Die USB-Meldung des Systems kommt nur bei laufenden Empfängern an, deshalb
 * ein Vordergrunddienst mit stiller Benachrichtigung. Läuft nur, solange
 * „USB automatisch“ an ist.
 */
class UsbDienst : Service() {
    private var zuletztVerbunden = false

    private val empfaenger = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, i: Intent) {
            val rechner = i.getBooleanExtra("connected", false) && i.getBooleanExtra("configured", false)
            val an = i.getBooleanExtra("rndis", false) || i.getBooleanExtra("ncm", false)
            if (rechner && !zuletztVerbunden && !an) {
                val p = goAsync()
                Thread {
                    try { einschalten(ctx) } finally { p.finish() }
                }.start()
            }
            zuletztVerbunden = rechner
        }
    }

    private fun einschalten(ctx: Context) {
        val sp = Speicher(ctx)
        if (!sp.usbAuto) return
        if (sp.zuhauseAktiv && sp.zuhauseLat != null && (Ort.zuhause(ctx, sp) ?: sp.zuhauseZuletzt)) {
            sp.notieren("USB-Rechner erkannt, zuhause: kein Tethering")
            return
        }
        // Das System braucht nach dem Einstecken einen Moment, bis USB eingerichtet ist.
        Thread.sleep(1500)
        val f = Hotspot.setzen(ctx, true, Hotspot.USB)
        sp.notieren(if (f == null) "USB-Tethering an (Kabel)" else "USB-Tethering nicht an: $f")
    }

    /** false, wenn Android den Vordergrund verweigert (etwa beim Neustart aus dem Hintergrund). */
    private fun vordergrund(): Boolean {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(KANAL, "USB-Tethering", NotificationManager.IMPORTANCE_MIN))
        val oeffnen = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java).putExtra(io.github.dschonas04.bondr.SEITE, 1), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_hotspot)
            .setContentTitle("Bondr")
            .setContentText("USB-Tethering, sobald ein Rechner angeschlossen wird")
            .setContentIntent(oeffnen)
            .setOngoing(true)
            .build()
        return try {
            startForeground(2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            true
        } catch (e: Exception) {
            // Ohne diesen Fang stürzt die App ab, statt nur ohne USB-Automatik weiterzulaufen.
            melden(this, e)
            false
        }
    }

    override fun onCreate() {
        super.onCreate()
        laeuft = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Nach einem Neustart durch START_STICKY kann die Einstellung inzwischen aus sein.
        if (!Speicher(this).usbAuto || !vordergrund()) {
            stopSelf()
            return START_NOT_STICKY
        }
        gemeldet = false
        if (!horcht) {
            // Haftende Meldung: der aktuelle Zustand kommt sofort, ein schon
            // steckender Rechner wird also auch erkannt.
            registerReceiver(empfaenger, IntentFilter(Hotspot.USB_STATE), RECEIVER_NOT_EXPORTED)
            horcht = true
        }
        return START_STICKY
    }

    private var horcht = false

    override fun onDestroy() {
        laeuft = false
        if (horcht) runCatching { unregisterReceiver(empfaenger) }
        horcht = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val KANAL = "hotspot-usb"

        /** Läuft der Dienst in diesem Prozess? Dann muss der Wächter ihn nicht erneut anstoßen. */
        @Volatile private var laeuft = false

        /** Ein Fehlschlag steht einmal im Protokoll, nicht bei jeder Prüfung des Wächters. */
        @Volatile private var gemeldet = false

        private fun melden(ctx: Context, e: Throwable) {
            if (gemeldet) return
            gemeldet = true
            Speicher(ctx).notieren("USB-Dienst startet nicht: ${e.message ?: e.javaClass.simpleName}")
        }

        /** Dienst starten oder beenden, je nach Einstellung. */
        fun abgleichen(ctx: Context) {
            val i = Intent(ctx, UsbDienst::class.java)
            if (Speicher(ctx).usbAuto) {
                if (laeuft) return
                runCatching { ctx.startForegroundService(i) }.onFailure { melden(ctx, it) }
            } else {
                gemeldet = false
                ctx.stopService(i)
            }
        }
    }
}
