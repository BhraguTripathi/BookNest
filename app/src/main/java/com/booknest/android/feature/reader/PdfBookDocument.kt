package com.booknest.android.feature.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import kotlin.math.roundToInt

/**
 * Thread-safe wrapper around Android's built-in [PdfRenderer] with a bounded page bitmap cache
 * so textbooks and PDFs open smoothly and natively inside BookNest.
 */
class PdfBookDocument(file: File) : Closeable {

    private val descriptor: ParcelFileDescriptor =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer: PdfRenderer = PdfRenderer(descriptor)
    private val mutex = Mutex()

    @Volatile
    private var closed = false

    val pageCount: Int = renderer.pageCount

    private val pageCache = object : LruCache<Int, Bitmap>(5) {
        override fun sizeOf(key: Int, value: Bitmap): Int = 1
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int = 1080): Bitmap? =
        withContext(Dispatchers.IO) {
            if (closed || pageIndex !in 0 until pageCount) return@withContext null

            synchronized(pageCache) {
                pageCache.get(pageIndex)?.takeIf { !it.isRecycled }?.let { return@withContext it }
            }

            mutex.withLock {
                if (closed) return@withLock null
                synchronized(pageCache) {
                    pageCache.get(pageIndex)?.takeIf { !it.isRecycled }?.let { return@withLock it }
                }

                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val width = targetWidthPx.coerceIn(600, 1440)
                        val scale = width.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val height = (page.height * scale).roundToInt().coerceIn(400, 2800)

                        val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        synchronized(pageCache) {
                            pageCache.put(pageIndex, bitmap)
                        }
                        bitmap
                    }
                }.getOrNull()
            }
        }

    override fun close() {
        if (closed) return
        closed = true
        synchronized(pageCache) {
            pageCache.evictAll()
        }
        runCatching { renderer.close() }
        runCatching { descriptor.close() }
    }
}
