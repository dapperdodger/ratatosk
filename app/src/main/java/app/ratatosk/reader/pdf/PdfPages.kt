package app.ratatosk.reader.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Size
import androidx.core.graphics.createBitmap
import java.io.File
import java.io.IOException
import kotlin.math.min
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
    suspend fun size(page: Int): Size = onPage(page) { Size(it.width, it.height) } ?: Size(595, 842)

    /** The page as a picture [widthPx] wide, or smaller if a side would be over the limit. A damaged page is blank. */
    suspend fun render(page: Int, widthPx: Int): Bitmap = onPage(page) {
        val scale = min(widthPx.toFloat() / it.width, LONGEST_SIDE.toFloat() / maxOf(it.width, it.height))
        createBitmap((it.width * scale).roundToInt().coerceAtLeast(1), (it.height * scale).roundToInt().coerceAtLeast(1))
            .apply {
                eraseColor(Color.WHITE)
                it.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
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
        private const val LONGEST_SIDE = 4_096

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
