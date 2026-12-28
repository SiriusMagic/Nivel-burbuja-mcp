package com.zirakusa.nivel.lab

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.zirakusa.nivel.MainActivity
import com.zirakusa.nivel.R
import com.zirakusa.seismic.SeismicNative
import com.zirakusa.seismic.SeismicRecorder
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/**
 * «Sismógrafo» with the screen off. Android gives no accelerometer to an app in the background, so it needs a service
 * with its notification in sight; the wake lock keeps the processor awake. Only the person starts it, and only the
 * person (here or in the notification) stops it. Events are kept in the app's own folder.
 */
class ShakeService : Service() {
    private var recorder: SeismicRecorder? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(com.zirakusa.familia.Languages.wrap(newBase))

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == STOP) { stopSelf(); return START_NOT_STICKY }
        // Before anything else: Android gives a few seconds to show the notification.
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, notice(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(ID, notice())
        if (recorder != null) return START_NOT_STICKY
        saved.value = 0
        val r = SeismicRecorder(this, intent.getIntExtra(PROFILE, SeismicNative.PROFILE_QUAKE), dir(this)) {
            // No sound nor buzz: the phone itself would set off another event.
            saved.value++
            getSystemService(NotificationManager::class.java).notify(ID, notice())
        }
        if (!r.start(thresholdPeak = intent.getDoubleExtra(THRESHOLD, 0.0))) { r.close(); failed.value = true; stopSelf(); return START_NOT_STICKY }
        recorder = r; failed.value = false; current.value = r
        @SuppressLint("WakelockTimeout") // on purpose: it watches until the person stops it, and onDestroy lets go
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "herramientas:vibraciones").also { it.acquire() }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        current.value = null
        recorder?.close(); recorder = null
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private fun notice(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.lab_quake_channel),
            NotificationManager.IMPORTANCE_LOW).apply { enableVibration(false); setSound(null, null) })
        val stop = PendingIntent.getService(this, 0, Intent(this, ShakeService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL).setContentIntent(open).setSmallIcon(R.drawable.ic_lab_wave).setOngoing(true)
            .setContentTitle(getString(R.string.lab_quake_watching)).setContentText(resources.getQuantityString(R.plurals.lab_quake_saved, saved.value, saved.value))
            .addAction(Notification.Action.Builder(null, getString(R.string.lab_stop), stop).build()).build()
    }

    companion object {
        private const val STOP = "com.zirakusa.nivel.lab.STOP"
        private const val PROFILE = "profile"
        /** Peak in m/s²; 0 leaves only the automatic trigger. */
        private const val THRESHOLD = "threshold"
        private const val CHANNEL = "vibraciones"
        private const val ID = 7

        /** The recorder at work, for the live chart; null when it is stopped. */
        val current = MutableStateFlow<SeismicRecorder?>(null)
        /** Events kept since it started; each new one tells the list to look again. */
        val saved = MutableStateFlow(0)
        /** The phone has no accelerometer or does not give it. */
        val failed = MutableStateFlow(false)

        fun dir(context: Context) = File(context.applicationContext.filesDir, "vibraciones")
        fun start(context: Context, profile: Int, threshold: Double) {
            context.startForegroundService(Intent(context, ShakeService::class.java).putExtra(PROFILE, profile).putExtra(THRESHOLD, threshold))
        }
        fun stop(context: Context) { context.stopService(Intent(context, ShakeService::class.java)) }
    }
}
