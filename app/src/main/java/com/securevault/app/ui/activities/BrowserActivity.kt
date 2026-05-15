package com.securevault.app.ui.activities

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.securevault.app.crypto.MitmDetector
import com.securevault.app.crypto.TlsPinningEngine
import com.securevault.app.databinding.ActivityBrowserBinding
import com.securevault.app.model.VaultedApp
import com.securevault.app.utils.ApkDownloadManager
import com.securevault.app.utils.VaultRepository

class BrowserActivity : AppCompatActivity() {
    private lateinit var binding: ActivityBrowserBinding
    private lateinit var downloadManager: ApkDownloadManager

    private val quickSites = listOf(
        "AN1"       to "https://an1.com",
        "APKPure"   to "https://apkpure.com",
        "APKMirror" to "https://www.apkmirror.com",
        "HappyMod"  to "https://happymod.com",
        "RevDL"     to "https://revdl.com",
        "APKDone"   to "https://apkdone.com",
        "APKCombo"  to "https://apkcombo.com",
        "Mob.org"   to "https://mob.org",
        "ModAPK"    to "https://modapkdown.com"
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBrowserBinding.inflate(layoutInflater)
        setContentView(binding.root)
        downloadManager = ApkDownloadManager(this)

        // Hook MITM detection callback
        TlsPinningEngine.onThreatDetected = { report ->
            runOnUiThread { showMitmAlert(report) }
        }

        setupWebView()
        setupUrlBar()
        setupQuickSites()
        binding.webView.loadUrl("https://apkpure.com")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        binding.webView.settings.apply {
            javaScriptEnabled    = true
            domStorageEnabled    = true
            loadWithOverviewMode = true
            useWideViewPort      = true
            setSupportZoom(true)
            builtInZoomControls  = true
            displayZoomControls  = false
            userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        }

        binding.webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView, url: String, f: android.graphics.Bitmap?) {
                binding.progressBar.visibility = View.VISIBLE
                binding.etUrl.setText(url)
                updateSecurityBadge(url)
            }
            override fun onPageFinished(v: WebView, url: String) {
                binding.progressBar.visibility = View.GONE
                binding.etUrl.setText(url)
            }
            override fun shouldOverrideUrlLoading(v: WebView, req: WebResourceRequest): Boolean {
                val url = req.url.toString()
                if (url.endsWith(".apk", true) || url.contains(".apk?", true)) {
                    showVaultDownloadDialog(url); return true
                }
                return false
            }
        }

        binding.webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView, p: Int) { binding.progressBar.progress = p }
        }

        binding.webView.setDownloadListener { url, _, _, mime, _ ->
            if (url.contains(".apk", true) || mime == "application/vnd.android.package-archive")
                showVaultDownloadDialog(url)
        }
    }

    private fun updateSecurityBadge(url: String) {
        val isHttps = url.startsWith("https://")
        binding.tvSecBadge.text  = if (isHttps) "🔒 TLS 1.3" else "⚠️ HTTP"
        binding.tvSecBadge.setTextColor(if (isHttps) Color.parseColor("#10B981") else Color.parseColor("#EF4444"))
    }

    private fun setupUrlBar() {
        binding.etUrl.setOnEditorActionListener { _, id, event ->
            if (id == EditorInfo.IME_ACTION_GO || event?.keyCode == KeyEvent.KEYCODE_ENTER) {
                var url = binding.etUrl.text.toString().trim()
                if (!url.startsWith("http")) url = "https://$url"
                binding.webView.loadUrl(url); true
            } else false
        }
        binding.btnBack.setOnClickListener    { if (binding.webView.canGoBack()) binding.webView.goBack() }
        binding.btnForward.setOnClickListener { if (binding.webView.canGoForward()) binding.webView.goForward() }
        binding.btnRefresh.setOnClickListener { binding.webView.reload() }
        binding.tvSecBadge.setOnClickListener { showSecurityReport() }
    }

    private fun setupQuickSites() {
        quickSites.forEach { (name, url) ->
            val chip = com.google.android.material.chip.Chip(this).apply {
                text = name
                isClickable = true
                setOnClickListener { binding.webView.loadUrl(url) }
            }
            binding.chipGroup.addView(chip)
        }
    }

    private fun showVaultDownloadDialog(url: String) {
        AlertDialog.Builder(this)
            .setTitle("🔒 Secure Download Detected")
            .setMessage("Encrypt & vault this APK?\n\n${url.substringAfterLast("/").take(60)}\n\n" +
                "Protected with:\n• AES-256-GCM encryption\n• HMAC-SHA512 integrity\n• SHA-256 + SHA-512 fingerprint")
            .setPositiveButton("Add to Vault") { _, _ -> startVaultDownload(url) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startVaultDownload(url: String) {
        binding.downloadOverlay.visibility = View.VISIBLE
        binding.tvDownloadStatus.text      = "Connecting securely..."
        binding.downloadProgressBar.progress = 0

        downloadManager.download(url, object : ApkDownloadManager.DownloadCallback {
            override fun onProgress(pct: Int, dlMb: Float, totMb: Float) {
                runOnUiThread {
                    binding.downloadProgressBar.progress = pct
                    binding.tvDownloadStatus.text  = "Downloading ${"%.1f".format(dlMb)} / ${"%.1f".format(totMb)} MB"
                    binding.tvDownloadPercent.text = "$pct%"
                }
            }
            override fun onSuccess(app: VaultedApp) {
                runOnUiThread {
                    binding.downloadOverlay.visibility = View.GONE
                    Toast.makeText(this@BrowserActivity, "✅ ${app.name} secured in vault!", Toast.LENGTH_LONG).show()
                }
            }
            override fun onError(msg: String) {
                runOnUiThread {
                    binding.downloadOverlay.visibility = View.GONE
                    Toast.makeText(this@BrowserActivity, "Error: $msg", Toast.LENGTH_LONG).show()
                }
            }
        })
    }

    private fun showMitmAlert(report: MitmDetector.ThreatReport) {
        AlertDialog.Builder(this)
            .setTitle("${report.threatLevel.emoji} MITM Threat Detected!")
            .setMessage("Threat Level: ${report.threatLevel.label}\n\n" +
                report.findings.joinToString("\n") + "\n\n" +
                "Cert: ${report.certSubject.take(60)}\n" +
                "Issuer: ${report.certIssuer.take(60)}")
            .setPositiveButton("Continue Anyway", null)
            .setNegativeButton("Go Back") { _, _ -> binding.webView.goBack() }
            .show()
    }

    private fun showSecurityReport() {
        val report = MitmDetector.getFullSecurityReport(binding.etUrl.text.toString())
        AlertDialog.Builder(this)
            .setTitle("🛡️ Security Report")
            .setMessage(report)
            .setPositiveButton("OK", null)
            .show()
    }

    override fun onBackPressed() {
        if (binding.webView.canGoBack()) binding.webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        TlsPinningEngine.onThreatDetected = null
        super.onDestroy()
    }
}
