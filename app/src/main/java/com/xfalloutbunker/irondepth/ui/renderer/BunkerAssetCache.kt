package com.xfalloutbunker.irondepth.ui.renderer

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xfalloutbunker.irondepth.R

class BunkerAssetCache(context: Context) {
    private val map: Map<String, ImageBitmap>

    init {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        fun load(resId: Int): ImageBitmap =
            BitmapFactory.decodeResource(context.resources, resId, opts).asImageBitmap()

        map = mapOf(
            "bg_wasteland" to load(R.drawable.bg_wasteland),
            "room_gate" to load(R.drawable.room_gate),
            "room_power" to load(R.drawable.room_power),
            "room_water" to load(R.drawable.room_water),
            "room_food" to load(R.drawable.room_food),
            "room_living" to load(R.drawable.room_living),
            "room_medbay" to load(R.drawable.room_medbay),
            "room_workshop" to load(R.drawable.room_workshop),
            "room_comms" to load(R.drawable.room_comms)
        )
    }

    fun get(key: String): ImageBitmap? = map[key]
}
