package com.xfalloutbunker.irondepth.data

import android.content.Context
import com.xfalloutbunker.irondepth.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class SyncConfig(
    val serverUrl: String = "",
    val profileId: String = "default",
    val syncKey: String = "",
    val autoSyncOnPause: Boolean = true,
    val lastRevision: Int = 0,
    val lastSyncedAtMs: Long = 0L
)

sealed class SyncResult {
    data class Success(val message: String, val revision: Int? = null, val downloadedState: BunkerState? = null) : SyncResult()
    data class Error(val message: String, val isConflict: Boolean = false) : SyncResult()
}

class CloudSyncManager(context: Context) {
    private val prefs = context.getSharedPreferences("irondepth_sync_prefs", Context.MODE_PRIVATE)
    private val syncMutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val deviceId: String = prefs.getString("device_id", null) ?: run {
        val created = "android-${UUID.randomUUID().toString().take(8)}"
        prefs.edit().putString("device_id", created).apply()
        created
    }

    fun loadConfig(): SyncConfig {
        val storedUrl = prefs.getString("server_url", null)?.trim()
        val resolvedUrl = if (storedUrl.isNullOrEmpty()) BuildConfig.DEFAULT_SYNC_URL.trim() else storedUrl
        return SyncConfig(
            serverUrl = resolvedUrl,
            profileId = prefs.getString("profile_id", "default")?.trim().takeUnless { it.isNullOrEmpty() } ?: "default",
            syncKey = prefs.getString("sync_key", "")?.trim() ?: "",
            autoSyncOnPause = prefs.getBoolean("auto_sync_enabled", true),
            lastRevision = prefs.getInt("last_revision", 0),
            lastSyncedAtMs = prefs.getLong("last_synced_at_ms", 0L)
        )
    }

    fun saveConfig(cfg: SyncConfig) {
        val cleanUrl = cfg.serverUrl.trim().trimEnd('/')
        val cleanProfile = cfg.profileId.trim().ifEmpty { "default" }
        prefs.edit()
            .putString("server_url", cleanUrl)
            .putString("profile_id", cleanProfile)
            .putString("sync_key", cfg.syncKey.trim())
            .putBoolean("auto_sync_enabled", cfg.autoSyncOnPause)
            .apply()
    }

    private fun saveRevision(rev: Int) {
        prefs.edit()
            .putInt("last_revision", rev)
            .putLong("last_synced_at_ms", System.currentTimeMillis())
            .apply()
    }

    suspend fun autoSyncNow(state: BunkerState): SyncResult? {
        val cfg = loadConfig()
        if (!cfg.autoSyncOnPause || cfg.serverUrl.isBlank()) return null
        return syncMutex.withLock {
            uploadSave(state, loadConfig(), force = false)
        }
    }

    suspend fun autoSyncOnStartup(localState: BunkerState): SyncResult? {
        val cfg = loadConfig()
        if (!cfg.autoSyncOnPause || cfg.serverUrl.isBlank()) return null
        return syncMutex.withLock {
            val freshCfg = loadConfig()
            val downloaded = downloadSave(freshCfg)
            if (downloaded is SyncResult.Success && downloaded.downloadedState != null) {
                val remote = downloaded.downloadedState
                val remoteRev = downloaded.revision ?: 0
                val isFreshLocal = localState.totalPlaySeconds < 5f
                val remoteIsNewer = remoteRev > freshCfg.lastRevision &&
                    (isFreshLocal || remote.lastSavedEpochMs > localState.lastSavedEpochMs)
                if (remoteIsNewer) {
                    downloaded
                } else {
                    // Local is newer or equal -> push local state up
                    uploadSave(localState, loadConfig(), force = false)
                }
            } else {
                // No remote save yet -> seed cloud save with current local bunker
                uploadSave(localState, freshCfg, force = false)
            }
        }
    }

    suspend fun testConnection(cfg: SyncConfig = loadConfig()): SyncResult = withContext(Dispatchers.IO) {
        val baseUrl = cfg.serverUrl.trim().trimEnd('/')
        if (baseUrl.isBlank()) return@withContext SyncResult.Error("Enter your xServer sync URL first.")
        runCatching {
            val conn = openConn("$baseUrl/api/health", "GET", cfg.syncKey)
            val code = conn.responseCode
            val body = readBody(conn)
            conn.disconnect()
            if (code in 200..299) {
                SyncResult.Success("Connected to xServer sync!")
            } else {
                SyncResult.Error("Server returned HTTP $code: ${body.take(80)}")
            }
        }.getOrElse { e ->
            SyncResult.Error("Connection failed: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    suspend fun uploadSave(
        state: BunkerState,
        cfg: SyncConfig = loadConfig(),
        force: Boolean = false
    ): SyncResult = withContext(Dispatchers.IO) {
        val baseUrl = cfg.serverUrl.trim().trimEnd('/')
        val profile = cfg.profileId.trim().ifEmpty { "default" }
        if (baseUrl.isBlank()) return@withContext SyncResult.Error("Enter your xServer sync URL first.")
        runCatching {
            val encodedProfile = URLEncoder.encode(profile, "UTF-8")
            val conn = openConn("$baseUrl/api/save?profile=$encodedProfile", "PUT", cfg.syncKey)
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")

            val stateElement = json.parseToJsonElement(json.encodeToString(state))
            val envelope = buildJsonObject {
                put("savedAtMs", System.currentTimeMillis())
                put("deviceId", deviceId)
                put("baseRevision", cfg.lastRevision)
                put("force", force)
                put("state", stateElement)
            }
            val bytes = envelope.toString().toByteArray(Charsets.UTF_8)
            conn.outputStream.use { it.write(bytes) }

            val code = conn.responseCode
            val body = readBody(conn)
            conn.disconnect()

            when {
                code in 200..299 -> {
                    val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    val rev = obj?.get("revision")?.jsonPrimitive?.intOrNull ?: (cfg.lastRevision + 1)
                    saveRevision(rev)
                    SyncResult.Success("Uploaded to xServer (Rev #$rev)", revision = rev)
                }
                code == 409 -> {
                    SyncResult.Error("Server has a newer save. Download first or retry upload.", isConflict = true)
                }
                else -> {
                    SyncResult.Error("Upload failed (HTTP $code): ${body.take(80)}")
                }
            }
        }.getOrElse { e ->
            SyncResult.Error("Upload error: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    suspend fun downloadSave(cfg: SyncConfig = loadConfig()): SyncResult = withContext(Dispatchers.IO) {
        val baseUrl = cfg.serverUrl.trim().trimEnd('/')
        val profile = cfg.profileId.trim().ifEmpty { "default" }
        if (baseUrl.isBlank()) return@withContext SyncResult.Error("Enter your xServer sync URL first.")
        runCatching {
            val encodedProfile = URLEncoder.encode(profile, "UTF-8")
            val conn = openConn("$baseUrl/api/save?profile=$encodedProfile", "GET", cfg.syncKey)
            val code = conn.responseCode
            val body = readBody(conn)
            conn.disconnect()

            if (code !in 200..299) {
                return@withContext SyncResult.Error("Download failed (HTTP $code)")
            }
            val obj = json.parseToJsonElement(body).jsonObject
            val exists = obj["exists"]?.jsonPrimitive?.booleanOrNull ?: false
            if (!exists) {
                return@withContext SyncResult.Error("No cloud save found for profile '$profile'.")
            }
            val stateEl = obj["state"] ?: return@withContext SyncResult.Error("Cloud save is missing state data.")
            val decoded = json.decodeFromJsonElement<BunkerState>(stateEl)
            val rev = obj["revision"]?.jsonPrimitive?.intOrNull ?: 0
            saveRevision(rev)
            SyncResult.Success("Downloaded Rev #$rev from xServer!", revision = rev, downloadedState = decoded)
        }.getOrElse { e ->
            SyncResult.Error("Download error: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    private fun openConn(urlStr: String, method: String, syncKey: String): HttpURLConnection {
        return (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8000
            readTimeout = 10000
            setRequestProperty("Accept", "application/json")
            if (syncKey.isNotBlank()) {
                setRequestProperty("X-Sync-Key", syncKey)
            }
        }
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }
}
