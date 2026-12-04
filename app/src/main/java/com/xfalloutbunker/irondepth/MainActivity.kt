package com.xfalloutbunker.irondepth

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.xfalloutbunker.irondepth.data.GameCatalog
import com.xfalloutbunker.irondepth.data.SaveManager
import com.xfalloutbunker.irondepth.engine.BunkerEngine
import com.xfalloutbunker.irondepth.engine.SoundEngine
import com.xfalloutbunker.irondepth.ui.renderer.BunkerAssetCache
import com.xfalloutbunker.irondepth.ui.theme.IronDepthTheme

class MainActivity : ComponentActivity() {

    private lateinit var engine: BunkerEngine
    private lateinit var assets: BunkerAssetCache

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val saveManager = SaveManager(applicationContext)
        val loaded = saveManager.load()
        val initialState = loaded?.state ?: GameCatalog.createNewBunker()
        engine = BunkerEngine(initialState, loaded?.offlineReport, saveManager, SoundEngine())
        assets = BunkerAssetCache(applicationContext)

        setContent {
            IronDepthTheme {
                GameScreen(engine = engine, assets = assets)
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
        }
    }

    override fun onStop() {
        super.onStop()
        if (::engine.isInitialized) {
            engine.saveNow()
        }
    }
}
