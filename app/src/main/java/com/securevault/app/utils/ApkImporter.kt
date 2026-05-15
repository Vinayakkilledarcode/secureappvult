package com.securevault.app.utils

import android.content.Context
import android.os.Environment
import com.securevault.app.crypto.CryptoEngine
import com.securevault.app.model.VaultedApp
import java.io.File

class ApkImporter(private val context: Context) {

    interface ImportCallback {
        fun onProgress(message: String)
        fun onSuccess(app: VaultedApp)
        fun onError(message: String)
    }

    fun importFromPath(filePath: String, callback: ImportCallback) {
        Thread {
            try {
                val file = File(filePath)
                if (!file.exists()) { callback.onError("File not found:\n$filePath"); return@Thread }
                if (file.length() < 10_000) { callback.onError("File too small — not a valid APK"); return@Thread }

                callback.onProgress("Verifying APK...")
                val bytes = file.readBytes()

                if (bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) {
                    callback.onError("Not a valid APK — wrong file format (${file.name})")
                    return@Thread
                }

                callback.onProgress("Computing fingerprints...")
                val fingerprint = CryptoEngine.computeApkFingerprint(bytes)

                callback.onProgress("Encrypting with AES-256-GCM + HMAC-SHA512...")
                val repo    = VaultRepository(context)
                val encFile = File(repo.getEncryptedApkDir(), "${System.currentTimeMillis()}.vault")
                encFile.writeBytes(CryptoEngine.encrypt(bytes))

                val appName = file.nameWithoutExtension
                    .replace(Regex("[-_]"), " ")
                    .split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                    .trim().ifEmpty { "Unknown App" }

                val vaultedApp = VaultedApp(
                    name = appName, sourceUrl = "file://${file.absolutePath}",
                    filePath = encFile.absolutePath, sha256Hash = fingerprint.sha256,
                    sha512Hash = fingerprint.sha512, md5Hash = fingerprint.md5,
                    encryptionAlgo = "AES-256-GCM", keyDerivation = "PBKDF2-SHA512-600000",
                    integrityVerified = true, sizeBytes = file.length()
                )
                repo.save(vaultedApp)
                try { file.delete() } catch (_: Exception) {}
                callback.onSuccess(vaultedApp)
            } catch (e: Exception) {
                callback.onError("Import failed: ${e.message}\n\nFile: $filePath")
            }
        }.start()
    }

    fun scanDownloads(): List<File> {
        val apks = mutableListOf<File>()
        getPossibleDownloadDirs().forEach { dir ->
            if (dir.exists() && dir.canRead()) {
                dir.walkTopDown().maxDepth(2).forEach { file ->
                    if (file.isFile && file.name.endsWith(".apk", ignoreCase = true) && file.length() > 10_000)
                        apks.add(file)
                }
            }
        }
        return apks.distinctBy { it.absolutePath }
    }

    fun getPossibleDownloadDirs(): List<File> = listOf(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        File("/storage/emulated/0/Download"),
        File("/storage/emulated/0/Downloads"),
        File("/sdcard/Download"),
        File("/sdcard/Downloads"),
        File(Environment.getExternalStorageDirectory(), "Download"),
        File(Environment.getExternalStorageDirectory(), "Downloads")
    ).distinct()
}
