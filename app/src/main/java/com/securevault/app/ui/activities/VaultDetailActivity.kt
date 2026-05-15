package com.securevault.app.ui.activities

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.securevault.app.crypto.CryptoEngine
import com.securevault.app.databinding.ActivityVaultDetailBinding
import com.securevault.app.utils.ApkDownloadManager
import com.securevault.app.utils.VaultRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class VaultDetailActivity : AppCompatActivity() {
    private lateinit var binding: ActivityVaultDetailBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVaultDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val appId = intent.getStringExtra("app_id") ?: run { finish(); return }
        val repo  = VaultRepository(this)
        val app   = repo.getById(appId) ?: run { finish(); return }

        binding.tvName.text      = app.name.ifEmpty { "Unknown App" }
        binding.tvEncrypted.text = "${app.encryptionAlgo} ✅"
        binding.tvHash.text      = app.sha256Hash.ifEmpty { "N/A" }
        binding.tvSha512.text    = app.sha512Hash.ifEmpty { "N/A" }
        binding.tvMd5.text       = app.md5Hash.ifEmpty { "N/A" }
        binding.tvEncAlgo.text   = app.encryptionAlgo
        binding.tvKeyDerive.text = app.keyDerivation
        binding.tvSize.text      = "%.2f MB".format(app.sizeBytes / 1048576.0)
        binding.tvSource.text    = app.sourceUrl.ifEmpty { "Local" }
        binding.tvAdded.text     = SimpleDateFormat("MMM dd yyyy HH:mm", Locale.getDefault())
                                       .format(Date(app.addedAt))

        binding.btnInstall.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Install ${app.name}")
                .setMessage("Decrypt and verify integrity before installing?")
                .setPositiveButton("Install") { _, _ -> installApp(appId) }
                .setNegativeButton("Cancel", null).show()
        }

        binding.btnVerify.setOnClickListener { verifyIntegrity(appId) }

        binding.btnDelete.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Delete from Vault")
                .setMessage("Remove ${app.name}? This cannot be undone.")
                .setPositiveButton("Delete") { _, _ -> repo.delete(appId); finish() }
                .setNegativeButton("Cancel", null).show()
        }

        binding.btnBack.setOnClickListener { finish() }
    }

    private fun verifyIntegrity(appId: String) {
        val repo = VaultRepository(this)
        val app  = repo.getById(appId) ?: return
        val encFile = File(app.filePath)
        if (!encFile.exists()) {
            showError("File Missing", "Encrypted file not found. Delete and re-import.")
            return
        }
        try {
            val decrypted   = CryptoEngine.decrypt(encFile.readBytes())
            val fingerprint = CryptoEngine.computeApkFingerprint(decrypted)
            val sha256Match = fingerprint.sha256 == app.sha256Hash
            val sha512Match = fingerprint.sha512 == app.sha512Hash
            AlertDialog.Builder(this)
                .setTitle(if (sha256Match) "✅ Integrity Verified" else "🚨 Integrity FAILED")
                .setMessage(
                    if (sha256Match)
                        "SHA-256: ✅ Match\nSHA-512: ${if (sha512Match) "✅ Match" else "❌ Mismatch"}\n\nThis APK has NOT been tampered with."
                    else
                        "🚨 Hash mismatch!\nExpected: ${app.sha256Hash.take(32)}...\nActual: ${fingerprint.sha256.take(32)}...\n\nThis APK may have been tampered with!"
                )
                .setPositiveButton("OK", null).show()
        } catch (e: SecurityException) {
            showError("Verification Failed", "${e.message}\n\nDelete this entry and re-import.")
        } catch (e: Exception) {
            showError("Verification Failed", "Unexpected error: ${e.message}")
        }
    }

    private fun installApp(appId: String) {
        val repo      = VaultRepository(this)
        val app       = repo.getById(appId) ?: return
        val dlManager = ApkDownloadManager(this)
        val encFile   = File(app.filePath)
        if (!encFile.exists()) {
            showError("File Missing", "Encrypted vault file not found. Delete and re-import.")
            return
        }
        val tempFile = dlManager.installFromVault(this, app)
        if (tempFile == null) {
            AlertDialog.Builder(this)
                .setTitle("❌ Decryption Failed")
                .setMessage("Could not decrypt this APK.\n\nThis file was likely imported with an older buggy version.\n\nFix: tap DELETE below, then re-import from Downloads.")
                .setPositiveButton("Delete & Fix") { _, _ -> repo.delete(appId); finish() }
                .setNegativeButton("Cancel", null).show()
            return
        }
        val uri = FileProvider.getUriForFile(this, "${packageName}.provider", tempFile)
        startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    private fun showError(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle("🚨 $title")
            .setMessage(message)
            .setPositiveButton("OK", null).show()
    }
}
