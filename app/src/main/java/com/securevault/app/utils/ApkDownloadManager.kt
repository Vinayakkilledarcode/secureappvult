package com.securevault.app.utils

import android.content.Context
import com.securevault.app.crypto.CryptoEngine
import com.securevault.app.crypto.TlsPinningEngine
import com.securevault.app.model.VaultedApp
import okhttp3.Request
import java.io.File

class ApkDownloadManager(private val context: Context) {

    private val client = TlsPinningEngine.buildSecureClient()

    interface DownloadCallback {
        fun onProgress(percent: Int, downloadedMb: Float, totalMb: Float)
        fun onSuccess(app: VaultedApp)
        fun onError(message: String)
    }

    fun download(url: String, callback: DownloadCallback) {
        download(url, "", "", callback)
    }

    fun download(url: String, cookies: String, referer: String, callback: DownloadCallback) {
        Thread {
            try {
                val effectiveReferer = referer.ifEmpty {
                    val uri = android.net.Uri.parse(url)
                    "${uri.scheme}://${uri.host}/"
                }
                val requestBuilder = Request.Builder().url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 12; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/112.0.0.0 Mobile Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Accept-Encoding", "gzip, deflate, br")
                    .header("Connection", "keep-alive")
                    .header("Upgrade-Insecure-Requests", "1")
                    .header("Sec-Fetch-Dest", "document")
                    .header("Sec-Fetch-Mode", "navigate")
                    .header("Sec-Fetch-Site", "same-origin")
                    .header("Referer", effectiveReferer)
                if (cookies.isNotEmpty()) requestBuilder.header("Cookie", cookies)

                val response = client.newCall(requestBuilder.build()).execute()
                if (!response.isSuccessful) {
                    callback.onError("Server error ${response.code} — try again.")
                    return@Thread
                }
                val contentType = response.header("Content-Type") ?: ""
                if (contentType.contains("text/html", ignoreCase = true)) {
                    callback.onError("Got a web page instead of a file. Tap the final download button.")
                    return@Thread
                }
                val body = response.body ?: run { callback.onError("Empty response body"); return@Thread }
                val totalBytes = body.contentLength()
                val repo = VaultRepository(context)
                val tempFile = File(repo.getEncryptedApkDir(), "temp_${System.currentTimeMillis()}.apk")

                var downloaded = 0L
                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var bytes = input.read(buffer)
                        while (bytes != -1) {
                            output.write(buffer, 0, bytes)
                            downloaded += bytes
                            if (totalBytes > 0) {
                                val pct = (downloaded * 100 / totalBytes).toInt()
                                callback.onProgress(pct, downloaded / 1048576f, totalBytes / 1048576f)
                            }
                            bytes = input.read(buffer)
                        }
                    }
                }

                if (tempFile.length() < 1_000_000) {
                    val sizeKb = tempFile.length() / 1024
                    tempFile.delete()
                    callback.onError("File too small (${sizeKb} KB) — not a valid APK.")
                    return@Thread
                }

                val magicBytes = ByteArray(4)
                tempFile.inputStream().use { it.read(magicBytes) }
                if (magicBytes[0] != 0x50.toByte() || magicBytes[1] != 0x4B.toByte()) {
                    tempFile.delete()
                    callback.onError("Not a valid APK file (bad signature).")
                    return@Thread
                }

                val rawBytes    = tempFile.readBytes()
                val fingerprint = CryptoEngine.computeApkFingerprint(rawBytes)
                val encFile     = File(repo.getEncryptedApkDir(), "${System.currentTimeMillis()}.vault")
                encFile.writeBytes(CryptoEngine.encrypt(rawBytes))
                tempFile.delete()

                val appName = url.substringAfterLast("/").substringBefore("?")
                    .replace(".apk", "").replace(Regex("[-_]"), " ")
                    .split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                    .trim().ifEmpty { "Unknown App" }

                val vaultedApp = VaultedApp(
                    name = appName, sourceUrl = url, filePath = encFile.absolutePath,
                    sha256Hash = fingerprint.sha256, sha512Hash = fingerprint.sha512,
                    md5Hash = fingerprint.md5, encryptionAlgo = "AES-256-GCM",
                    keyDerivation = "PBKDF2-SHA512-600000", integrityVerified = true,
                    tlsProtocol = "TLS 1.3", sizeBytes = downloaded, isEncrypted = true
                )
                repo.save(vaultedApp)
                callback.onSuccess(vaultedApp)
            } catch (e: Exception) {
                callback.onError(e.message ?: "Download failed")
            }
        }.start()
    }

    fun installFromVault(context: Context, app: VaultedApp): File? {
        return try {
            val encFile = File(app.filePath)
            if (!encFile.exists()) return null
            val decrypted = CryptoEngine.decrypt(encFile.readBytes())
            if (decrypted.size < 1_000_000 ||
                decrypted[0] != 0x50.toByte() || decrypted[1] != 0x4B.toByte()) return null
            val tempApk = File(context.cacheDir, "${app.id}.apk")
            tempApk.writeBytes(decrypted)
            tempApk
        } catch (e: Exception) { null }
    }
}
