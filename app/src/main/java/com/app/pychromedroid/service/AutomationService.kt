package com.app.pychromedroid.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.app.pychromedroid.bridge.CdpClientMonitor
import com.app.pychromedroid.bridge.LocalApiServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AutomationService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): AutomationService = this@AutomationService
    }

    private val binder = LocalBinder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var processManager: ProcessManager
        private set
    lateinit var cdpMonitor: CdpClientMonitor
        private set
    private lateinit var apiServer: LocalApiServer
    private var wakeLock: PowerManager.WakeLock? = null

    // Repositories initialized by MainActivity after binding
    var scriptRepository: com.app.pychromedroid.storage.ScriptRepository? = null
    var extensionRepository: com.app.pychromedroid.storage.ExtensionRepository? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(101, buildNotification("PyChromeDroid Engine Active"))

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PyChromeDroid::EngineLock")
        wakeLock?.acquire(6 * 60 * 60 * 1000L)

        processManager = ProcessManager(this)
        cdpMonitor = CdpClientMonitor(9222).also { it.startMonitoring(scope) }
        apiServer = LocalApiServer(8765) { event, payload ->
            when (event) {
                "log" -> {
                    val msg = payload.optString("message", "")
                    if (msg.isNotEmpty()) processManager.appendLog("[APP] $msg")
                }
                "pause" -> {
                    val reason = payload.optString("reason", "Paused")
                    processManager.appendLog("[PAUSED] $reason")
                }
            }
        }
        apiServer.start()

        scope.launch {
            processManager.ensureRootfsExtracted()
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        processManager.stopPython()
        processManager.stopBrowser()
        apiServer.stop()
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            "pychromedroid_engine",
            "Automation Engine",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        return Notification.Builder(this, "pychromedroid_engine")
            .setContentTitle("PyChromeDroid")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .build()
    }
}
