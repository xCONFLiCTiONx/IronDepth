package com.xfalloutbunker.irondepth

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.xfalloutbunker.irondepth.data.CloudSyncManager
import com.xfalloutbunker.irondepth.data.GameCatalog
import com.xfalloutbunker.irondepth.data.SaveManager
import com.xfalloutbunker.irondepth.data.SyncResult
import com.xfalloutbunker.irondepth.engine.BunkerEngine
import com.xfalloutbunker.irondepth.engine.SoundEngine
import com.xfalloutbunker.irondepth.ui.renderer.BunkerAssetCache
import com.xfalloutbunker.irondepth.ui.theme.IronDepthTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private lateinit var engine: BunkerEngine
    private lateinit var assets: BunkerAssetCache
    private lateinit var syncManager: CloudSyncManager
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val saveManager = SaveManager(applicationContext)
        syncManager = CloudSyncManager(applicationContext)
        val loaded = saveManager.load()
        val initialState = loaded?.state ?: GameCatalog.createNewBunker()
        engine = BunkerEngine(initialState, loaded?.offlineReport, saveManager, SoundEngine())
        assets = BunkerAssetCache(applicationContext)

        setContent {
            IronDepthTheme {
                GameScreen(engine = engine, assets = assets, syncManager = syncManager)
            }
        }

        // Auto-sync on startup: pull newer cloud save if present, otherwise upload local state
        syncScope.launch {
            val res = syncManager.autoSyncOnStartup(engine.liveState)
            if (res is SyncResult.Success && res.downloadedState != null) {
                withContext(Dispatchers.Main) {
                    engine.applyCloudState(res.downloadedState)
                }
            }
        }
    }

    private var wasPaused = false

    override fun onResume() {
        super.onResume()
        if (wasPaused && ::engine.isInitialized) {
            wasPaused = false
            engine.onResumeFromBackground()
        }
    }

    override fun onPause() {
        super.onPause()
        wasPaused = true
        if (::engine.isInitialized) {
            engine.saveNow()
            if (::syncManager.isInitialized) {
                val snapshot = engine.liveState
                syncScope.launch {
                    syncManager.autoSyncNow(snapshot)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (::engine.isInitialized) {
            engine.saveNow()
            if (::syncManager.isInitialized) {
                val snapshot = engine.liveState
                syncScope.launch {
                    syncManager.autoSyncNow(snapshot)
                }
            }
        }
    }
}
