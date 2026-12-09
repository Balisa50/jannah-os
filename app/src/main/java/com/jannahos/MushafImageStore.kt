package com.jannahos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

object MushafImageStore {
    private const val TOTAL_PAGES = 604

    fun loadBitmap(context: Context, page: Int): Bitmap? {
        val formatted = String.format("%03d", page)
        return try {
            // Pages come from the on-demand "mushaf_pack" Play asset pack.
            val dir = MushafPack.pagesDir(context) ?: return null
            BitmapFactory.decodeFile(File(dir, "quran/$formatted.webp").absolutePath)
        } catch (e: Exception) {
            // Fallback just in case
            val f = File(context.filesDir, "p_$page.png")
            if (f.exists() && f.length() > 1000) BitmapFactory.decodeFile(f.absolutePath) else null
        }
    }

    fun totalPages(): Int = TOTAL_PAGES
}
