package com.securevault.app.ui.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.securevault.app.R
import com.securevault.app.databinding.ActivityMainBinding
import com.securevault.app.service.ApkWatcherService
import com.securevault.app.ui.adapters.VaultAdapter
import com.securevault.app.ui.viewmodels.VaultViewModel
import com.securevault.app.utils.ApkImporter

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: VaultViewModel
    private lateinit var adapter: VaultAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[VaultViewModel::class.java]

        adapter = VaultAdapter(
            onClick = { app ->
                startActivity(Intent(this, VaultDetailActivity::class.java)
                    .putExtra("app_id", app.id))
            },
            onLongClick = { app ->
                AlertDialog.Builder(this)
                    .setTitle("Remove from Vault")
                    .setMessage("Delete ${app.name}?")
                    .setPositiveButton("Delete") { _, _ -> viewModel.delete(app.id) }
                    .setNegativeButton("Cancel", null).show()
            }
        )

        binding.recyclerView.layoutManager = GridLayoutManager(this, 2)
        binding.recyclerView.adapter = adapter

        viewModel.apps.observe(this) { apps ->
            adapter.submitList(apps)
            binding.tvAppCount.text = "${apps.size} app${if (apps.size != 1) "s" else ""} secured"
            binding.emptyState.visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
            binding.recyclerView.visibility = if (apps.isEmpty()) View.GONE else View.VISIBLE
        }

        // Swipe to refresh
        binding.swipeRefresh.setColorSchemeColors(
            ContextCompat.getColor(this, R.color.accent_cyan)
        )
        binding.swipeRefresh.setProgressBackgroundColorSchemeColor(
            ContextCompat.getColor(this, R.color.bg_card)
        )
        binding.swipeRefresh.setOnRefreshListener {
            viewModel.refresh()
            binding.swipeRefresh.isRefreshing = false
        }

        // Bottom navigation
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_library -> true // already here
                R.id.nav_browser -> {
                    startActivity(Intent(this, BrowserActivity::class.java))
                    true
                }
                R.id.nav_settings -> {
                    showSettingsSheet()
                    true
                }
                else -> false
            }
        }

        binding.btnImportDownloads.setOnClickListener { checkStorageAndImport() }
        binding.btnEmptyBrowser.setOnClickListener {
            startActivity(Intent(this, BrowserActivity::class.java))
        }

        requestAllPermissions()
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.let { handleIncomingIntent(it) }
    }

    private fun handleIncomingIntent(intent: Intent) {
        if (intent.action == "IMPORT_APK") {
            val path = intent.getStringExtra("apk_path") ?: return
            val name = intent.getStringExtra("apk_name") ?: "Unknown"
            AlertDialog.Builder(this)
                .setTitle("🔒 Import to Vault")
                .setMessage("Encrypt '$name' into SecureVault?\nOriginal will be deleted from Downloads.")
                .setPositiveButton("Import") { _, _ -> doImport(path) }
                .setNegativeButton("Cancel", null).show()
        }
    }

    private fun checkStorageAndImport() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            AlertDialog.Builder(this)
                .setTitle("Storage Permission Required")
                .setMessage("SecureVault needs 'All Files Access' to scan your Downloads folder.\n\nTap OK to open Settings.")
                .setPositiveButton("Open Settings") { _, _ ->
                    startActivityForResult(
                        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                            .apply { data = Uri.parse("package:$packageName") }, 200)
                }
                .setNegativeButton("Cancel", null).show()
            return
        }
        importFromDownloads()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 200) importFromDownloads()
    }

    private fun importFromDownloads() {
        val importer = ApkImporter(this)
        val apks = importer.scanDownloads()
        if (apks.isEmpty()) {
            val dirs = importer.getPossibleDownloadDirs()
                .filter { it.exists() }
                .joinToString("\n") { "• ${it.absolutePath}" }
            AlertDialog.Builder(this)
                .setTitle("No APKs Found")
                .setMessage("Searched in:\n$dirs\n\nMake sure the APK is in one of these folders.")
                .setPositiveButton("OK", null).show()
            return
        }
        val names = apks.map { "${it.name}\n${"%.1f".format(it.length()/1048576f)} MB" }.toTypedArray()
        val selected = BooleanArray(apks.size) { true }
        AlertDialog.Builder(this)
            .setTitle("📦 Found ${apks.size} APK${if (apks.size != 1) "s" else ""}")
            .setMultiChoiceItems(names, selected) { _, i, c -> selected[i] = c }
            .setPositiveButton("Import Selected") { _, _ ->
                apks.filterIndexed { i, _ -> selected[i] }.forEach { doImport(it.absolutePath) }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun doImport(path: String) {
        binding.importProgressLayout.visibility = View.VISIBLE
        binding.tvImportStatus.text = "Reading APK..."
        ApkImporter(this).importFromPath(path, object : ApkImporter.ImportCallback {
            override fun onProgress(message: String) {
                runOnUiThread { binding.tvImportStatus.text = message }
            }
            override fun onSuccess(app: com.securevault.app.model.VaultedApp) {
                runOnUiThread {
                    binding.importProgressLayout.visibility = View.GONE
                    Toast.makeText(this@MainActivity, "✅ ${app.name} secured!", Toast.LENGTH_LONG).show()
                    viewModel.refresh()
                }
            }
            override fun onError(message: String) {
                runOnUiThread {
                    binding.importProgressLayout.visibility = View.GONE
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Import Failed")
                        .setMessage(message)
                        .setPositiveButton("OK", null).show()
                }
            }
        })
    }

    private fun showSettingsSheet() {
        val options = arrayOf("🗑 Clear all vault entries", "ℹ️ About SecureVault")
        AlertDialog.Builder(this)
            .setTitle("Settings")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> confirmNukeAll()
                    1 -> showAbout()
                }
            }.show()
        // Reset bottom nav selection back to library
        binding.bottomNav.selectedItemId = R.id.nav_library
    }

    private fun confirmNukeAll() {
        AlertDialog.Builder(this)
            .setTitle("⚠️ Clear Vault")
            .setMessage("This will permanently delete ALL encrypted apps from your vault. This cannot be undone.")
            .setPositiveButton("Clear All") { _, _ ->
                com.securevault.app.utils.VaultRepository(this).nukeAll()
                viewModel.refresh()
                Toast.makeText(this, "Vault cleared", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showAbout() {
        AlertDialog.Builder(this)
            .setTitle("SecureVault v8.0")
            .setMessage(
                "🔒 AES-256-GCM encryption\n" +
                "🛡️ HMAC-SHA512 integrity\n" +
                "🔑 Android Hardware Keystore\n" +
                "🌐 TLS 1.3 + MITM detection\n" +
                "📋 SHA-256 / SHA-512 / MD5 fingerprinting\n\n" +
                "Your APKs are encrypted with military-grade cryptography and stored securely on-device."
            )
            .setPositiveButton("OK", null).show()
    }

    private fun requestAllPermissions() {
        val perms = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED) perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        if (perms.isNotEmpty()) ActivityCompat.requestPermissions(this, perms.toTypedArray(), 100)
        else tryStartWatcher()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        tryStartWatcher()
    }

    private fun tryStartWatcher() {
        try { startService(Intent(this, ApkWatcherService::class.java)) } catch (_: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        binding.bottomNav.selectedItemId = R.id.nav_library
    }
}
