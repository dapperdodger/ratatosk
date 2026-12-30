package app.ratatosk.reader.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Size
import androidx.core.graphics.createBitmap
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** An open PDF. Android can only have one page open at a time, so everything takes turns, away from the main thread. */
class PdfPages private constructor(private val pdf: PdfRenderer) {
    val count = pdf.pageCount
    private val turn = Mutex()
    private var closed = false

    /** The page's size in points. A damaged page counts as an ordinary sheet. */
    suspend fun size(page: Int): Size = onPage(page) { Size(it.width.coerceAtLeast(1), it.height.coerceAtLeast(1)) } ?: Size(595, 842)

    /**
     * Part of the page as a picture, when the page is drawn [widthPx] wide, or 4096 if that's less. Strip 0 is the top
     * [STRIP] pixels, and so on. Whole pages can be too tall for one picture. A damaged page is blank.
     */
    suspend fun render(page: Int, widthPx: Int, strip: Int = 0): Bitmap = onPage(page) {
        val width = widthPx.coerceIn(1, WIDEST)
        val scale = width.toFloat() / it.width.coerceAtLeast(1)
        val top = strip * STRIP
        createBitmap(width, ((it.height * scale).roundToInt() - top).coerceIn(1, STRIP)).apply {
            eraseColor(Color.WHITE)
            it.render(this, null, Matrix().apply { setScale(scale, scale); postTranslate(0f, -top.toFloat()) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        }
    } ?: createBitmap(1, 1).apply { eraseColor(Color.WHITE) }

    suspend fun close() = turn.withLock {
        if (!closed) pdf.close()
        closed = true
    }

    private suspend fun <T> onPage(page: Int, block: (PdfRenderer.Page) -> T): T? = withContext(Dispatchers.IO) {
        turn.withLock {
            if (closed) throw CancellationException("The PDF was closed")
            try {
                pdf.openPage(page).use(block)
            } catch (_: IllegalStateException) {
                null
            }
        }
    }

    companion object {
        const val WIDEST = 4_096
        const val STRIP = 2_048

        /** Throws SecurityException if the PDF needs a password, and IOException if it's missing, damaged or empty. */
        suspend fun open(file: File): PdfPages = withContext(Dispatchers.IO) {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            var pdf: PdfRenderer? = null
            try {
                pdf = PdfRenderer(descriptor)
                if (pdf.pageCount == 0) throw IOException("No pages")
                PdfPages(pdf)
            } catch (e: Exception) {
                if (pdf != null) pdf.close() else descriptor.close()
                throw e
            }
        }
    }
}
