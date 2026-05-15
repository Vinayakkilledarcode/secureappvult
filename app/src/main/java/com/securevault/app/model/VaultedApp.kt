package com.securevault.app.model

data class VaultedApp(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "",
    val packageName: String = "",
    val version: String = "",
    val sourceUrl: String = "",
    val filePath: String = "",
    // Crypto fields
    val sha256Hash: String = "",
    val sha512Hash: String = "",
    val md5Hash: String = "",
    val hmacSignature: String = "",
    val encryptionAlgo: String = "AES-256-GCM",
    val keyDerivation: String = "PBKDF2-SHA256-310000",
    val integrityVerified: Boolean = false,
    val tlsProtocol: String = "",
    val certFingerprint: String = "",
    // Meta
    val sizeBytes: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val isEncrypted: Boolean = true
)
