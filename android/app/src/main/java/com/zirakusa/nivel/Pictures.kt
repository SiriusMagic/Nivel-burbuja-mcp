package com.zirakusa.nivel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.core.graphics.createBitmap

/**
 * «Anotar foto o PDF»: the picked picture read into memory (made smaller when huge) or a PDF page drawn as a picture.
 * Nothing is copied or sent; the picture goes when the page is closed.
 */
object Pictures {
    const val MAX_SIDE = 2048

    fun decode(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }

    /** Page [index] on white, at most [MAX_SIDE] pixels on its long side. */
    fun page(renderer: PdfRenderer, index: Int): Bitmap = renderer.openPage(index).use { page ->
        val k = MAX_SIDE.toFloat() / maxOf(page.width, page.height)
        val bitmap = createBitmap((page.width * k).toInt().coerceAtLeast(1), (page.height * k).toInt().coerceAtLeast(1))
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        bitmap
    }
}
