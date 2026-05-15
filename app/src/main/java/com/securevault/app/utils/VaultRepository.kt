package com.securevault.app.utils

import android.content.Context
import com.securevault.app.crypto.CryptoEngine
import com.securevault.app.model.VaultedApp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class VaultRepository(private val context: Context) {
    private val indexFile = File(context.filesDir, "vault_v8.enc")

    fun getAll(): List<VaultedApp> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val dec = CryptoEngine.decrypt(indexFile.readBytes())
            val arr = JSONArray(dec.toString(Charsets.UTF_8))
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            try {
                val backup = File(context.filesDir, "vault_v8_corrupt_${System.currentTimeMillis()}.bak")
                indexFile.copyTo(backup, overwrite = true)
            } catch (_: Exception) {}
            indexFile.delete()
            emptyList()
        }
    }

    fun save(app: VaultedApp) {
        val list = getAll().toMutableList()
        val idx = list.indexOfFirst { it.id == app.id }
        if (idx >= 0) list[idx] = app else list.add(app)
        persist(list)
    }

    fun delete(id: String) {
        val app = getAll().find { it.id == id }
        app?.filePath?.let { File(it).delete() }
        persist(getAll().filter { it.id != id })
    }

    fun getById(id: String) = getAll().find { it.id == id }

    fun getEncryptedApkDir(): File = File(context.filesDir, "vault_apks").also { it.mkdirs() }

    fun nukeAll() {
        getAll().forEach { File(it.filePath).delete() }
        indexFile.delete()
    }

    private fun persist(list: List<VaultedApp>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        indexFile.writeBytes(CryptoEngine.encrypt(arr.toString().toByteArray(Charsets.UTF_8)))
    }

    private fun toJson(a: VaultedApp) = JSONObject().apply {
        put("id", a.id); put("name", a.name); put("packageName", a.packageName)
        put("version", a.version); put("sourceUrl", a.sourceUrl); put("filePath", a.filePath)
        put("sha256Hash", a.sha256Hash); put("sha512Hash", a.sha512Hash); put("md5Hash", a.md5Hash)
        put("hmacSignature", a.hmacSignature); put("encryptionAlgo", a.encryptionAlgo)
        put("keyDerivation", a.keyDerivation); put("integrityVerified", a.integrityVerified)
        put("tlsProtocol", a.tlsProtocol); put("certFingerprint", a.certFingerprint)
        put("sizeBytes", a.sizeBytes); put("addedAt", a.addedAt); put("isEncrypted", a.isEncrypted)
    }

    private fun fromJson(o: JSONObject) = VaultedApp(
        id = o.optString("id"), name = o.optString("name"),
        packageName = o.optString("packageName"), version = o.optString("version"),
        sourceUrl = o.optString("sourceUrl"), filePath = o.optString("filePath"),
        sha256Hash = o.optString("sha256Hash"), sha512Hash = o.optString("sha512Hash"),
        md5Hash = o.optString("md5Hash"), hmacSignature = o.optString("hmacSignature"),
        encryptionAlgo = o.optString("encryptionAlgo", "AES-256-GCM"),
        keyDerivation = o.optString("keyDerivation", "PBKDF2-SHA512-600000"),
        integrityVerified = o.optBoolean("integrityVerified", false),
        tlsProtocol = o.optString("tlsProtocol"), certFingerprint = o.optString("certFingerprint"),
        sizeBytes = o.optLong("sizeBytes"), addedAt = o.optLong("addedAt"),
        isEncrypted = o.optBoolean("isEncrypted", true)
    )
}
