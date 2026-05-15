package com.securevault.app.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.*
import android.util.Log
import androidx.core.app.NotificationCompat
import com.securevault.app.ui.activities.MainActivity
import com.securevault.app.utils.ApkImporter
import java.io.File

class ApkWatcherService : Service() {

    private var watcherThread: Thread? = null
    private var running = false
    private val knownFiles = mutableSetOf<String>()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannels()
        startWatching()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startWatching() {
        if (running) return
        running = true

        // Seed known files on start
        ApkImporter(this).getPossibleDownloadDirs().forEach { dir ->
            try {
                dir.walkTopDown().maxDepth(2).forEach { file ->
                    if (file.isFile) knownFiles.add(file.absolutePath)
                }
            } catch (e: Exception) { }
        }

        watcherThread = Thread {
            while (running) {
                try {
                    checkForNewApks()
                    Thread.sleep(3000)
                } catch (e: InterruptedException) { break }
                catch (e: Exception) { Log.e("ApkWatcher", e.message ?: "") }
            }
        }
        watcherThread?.start()
    }

    private fun checkForNewApks() {
        ApkImporter(this).getPossibleDownloadDirs().forEach { dir ->
            try {
                if (!dir.exists() || !dir.canRead()) return@forEach
                dir.walkTopDown().maxDepth(2).forEach { file ->
                    if (file.isFile &&
                        file.name.endsWith(".apk", ignoreCase = true) &&
                        file.absolutePath !in knownFiles &&
                        file.length() > 10_000) {
                        knownFiles.add(file.absolutePath)
                        showImportNotification(file)
                    }
                }
            } catch (e: Exception) { }
        }
    }

    private fun showImportNotification(apkFile: File) {
        try {
            val importIntent = Intent(this, MainActivity::class.java).apply {
                action = "IMPORT_APK"
                putExtra("apk_path", apkFile.absolutePath)
                putExtra("apk_name", apkFile.nameWithoutExtension)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                this, apkFile.hashCode(), importIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(this, "apk_import")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("🔒 APK Ready to Vault")
                .setContentText("${apkFile.name} — Tap to encrypt & import")
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(apkFile.hashCode(), notification)
        } catch (e: Exception) { }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(
                "apk_import", "APK Import Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ))
        }
    }

    override fun onDestroy() {
        running = false
        watcherThread?.interrupt()
        super.onDestroy()
    }
}
