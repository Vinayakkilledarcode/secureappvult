package com.securevault.app.receiver

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.securevault.app.ui.activities.MainActivity
import java.io.File

class DownloadCompleteReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return

        val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
        if (downloadId == -1L) return

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor: Cursor = dm.query(DownloadManager.Query().setFilterById(downloadId)) ?: return

        if (!cursor.moveToFirst()) { cursor.close(); return }

        val status   = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
        val localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
        cursor.close()

        if (status != DownloadManager.STATUS_SUCCESSFUL || localUri == null) return

        // Properly decode the URI — handles spaces, special chars, percent-encoding
        val filePath = try {
            val uri = Uri.parse(localUri)
            // Try path first, then decode manually
            uri.path ?: Uri.decode(localUri.removePrefix("file://"))
        } catch (e: Exception) {
            localUri.removePrefix("file://").removePrefix("file:")
        }

        if (filePath.isNullOrEmpty()) return

        val file = File(filePath)
        if (!file.exists() || !filePath.endsWith(".apk", ignoreCase = true)) return

        showVaultNotification(context, filePath, file.nameWithoutExtension)
    }

    private fun showVaultNotification(context: Context, filePath: String, name: String) {
        createChannel(context)

        val importIntent = Intent(context, MainActivity::class.java).apply {
            action = "IMPORT_APK"
            putExtra("apk_path", filePath)
            putExtra("apk_name", name)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, filePath.hashCode(), importIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sizeMb = "%.1f MB".format(File(filePath).length() / 1048576f)

        val notification = NotificationCompat.Builder(context, "apk_import")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("🔒 APK Ready to Vault")
            .setContentText("$name ($sizeMb) — Tap to encrypt")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("$name\nSize: $sizeMb\n\nTap to encrypt with AES-256-GCM and store securely"))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .notify(filePath.hashCode(), notification)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel("apk_import") == null) {
                nm.createNotificationChannel(NotificationChannel(
                    "apk_import", "APK Import Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { enableVibration(true) })
            }
        }
    }
}
