package com.xfalloutbunker.irondepth.ui.renderer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xfalloutbunker.irondepth.R

class BunkerAssetCache(context: Context) {
    private val map: Map<String, ImageBitmap>

    init {
        val opaqueOpts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val alphaOpts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        fun loadOpaque(resId: Int): ImageBitmap =
            BitmapFactory.decodeResource(context.resources, resId, opaqueOpts).asImageBitmap()
        fun loadAlpha(resId: Int): ImageBitmap =
            BitmapFactory.decodeResource(context.resources, resId, alphaOpts).asImageBitmap()

        map = mapOf(
            "bg_wasteland" to loadOpaque(R.drawable.bg_wasteland),
            "room_gate" to loadOpaque(R.drawable.room_gate),
            "room_power" to loadOpaque(R.drawable.room_power),
            "room_water" to loadOpaque(R.drawable.room_water),
            "room_food" to loadOpaque(R.drawable.room_food),
            "room_living" to loadOpaque(R.drawable.room_living),
            "room_medbay" to loadOpaque(R.drawable.room_medbay),
            "room_workshop" to loadOpaque(R.drawable.room_workshop),
            "room_comms" to loadOpaque(R.drawable.room_comms),
            // Transparent painted full-body character sprites
            "char_director" to loadAlpha(R.drawable.char_director),
            "char_engineer" to loadAlpha(R.drawable.char_engineer),
            "char_hydro" to loadAlpha(R.drawable.char_hydro),
            "char_agri" to loadAlpha(R.drawable.char_agri),
            "char_security" to loadAlpha(R.drawable.char_security),
            "char_medic" to loadAlpha(R.drawable.char_medic)
        )
    }

    fun get(key: String): ImageBitmap? = map[key]
}
