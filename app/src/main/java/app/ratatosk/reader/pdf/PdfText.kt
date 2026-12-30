package app.ratatosk.reader.pdf

import android.annotation.SuppressLint
import android.content.Context
import app.ratatosk.data.Chapter
import app.ratatosk.data.Place
import app.ratatosk.data.TextState
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

class Extracted(val state: TextState, val outline: List<Chapter>)

/** Gets the text and contents list out of a PDF, which Android itself can't do. */
object PdfText {
    private const val PAGE_END = '\u000C'
    private const val FEWEST_LETTERS = 20
    private const val MOST_CHAPTERS = 2_000
    /** One at a time and last in line, because a game may be running. */
    private val quietly = Executors.newSingleThreadExecutor { Thread(it, "pdf-text").apply { priority = Thread.MIN_PRIORITY } }.asCoroutineDispatcher()
    private const val LOW_SPACE = 20L * 1024 * 1024

    /**
     * Writes the text to [out], which only exists once it's complete. Throws IOException if it can't be written.
     * A PDF that this can't read counts as one without text.
     */
    @SuppressLint("UsableSpace") // Only tells a full disk from a damaged file.
    suspend fun extract(context: Context, pdf: File, out: File): Extracted = withContext(quietly) {
        PDFBoxResourceLoader.init(context)
        val unfinished = File(out.path + ".tmp")
        try {
            // Temporary files instead of memory, which a game may need.
            PDDocument.load(pdf, MemoryUsageSetting.setupTempFileOnly().setTempDir(context.cacheDir)).use { document ->
                var letters = 0
                unfinished.bufferedWriter().use { writer ->
                    val stripper = PDFTextStripper()
                    for (page in 1..document.numberOfPages) {
                        ensureActive()
                        stripper.startPage = page
                        stripper.endPage = page
                        val text = try { stripper.getText(document) } catch (e: RuntimeException) { "" }
                        letters += text.count(Char::isLetterOrDigit)
                        // Lines are joined, so that a search finds words on both sides of a line's end.
                        writer.append(text.replace(Regex("""\s+"""), " ").trim()).append(PAGE_END)
                    }
                }
                if (!unfinished.renameTo(out)) throw IOException("Couldn't keep the text")
                Extracted(if (letters < FEWEST_LETTERS) TextState.NONE else TextState.READY, outline(document))
            }
        } catch (e: IOException) {
            if (out.parentFile?.exists() != true || pdf.usableSpace < LOW_SPACE) throw e
            Extracted(TextState.NONE, emptyList())
        } catch (_: RuntimeException) {
            ensureActive()
            Extracted(TextState.NONE, emptyList())
        } catch (_: OutOfMemoryError) {
            Extracted(TextState.NONE, emptyList())
        } catch (_: StackOverflowError) {
            Extracted(TextState.NONE, emptyList())
        } finally {
            unfinished.delete()
        }
    }

    suspend fun read(text: File): List<String> = withContext(Dispatchers.IO) { text.readText().removeSuffix("$PAGE_END").split(PAGE_END) }

    private fun outline(document: PDDocument): List<Chapter> {
        val chapters = mutableListOf<Chapter>()
        var visited = 0 // A damaged list can go round in circles.
        fun add(node: PDOutlineNode, level: Int) {
            for (item in node.children()) {
                if (++visited > MOST_CHAPTERS) return
                val page = try { item.findDestinationPage(document)?.let(document.pages::indexOf) ?: -1 } catch (_: IOException) { -1 } catch (_: RuntimeException) { -1 }
                val title = item.title?.replace(Regex("""\s+"""), " ")?.trim().orEmpty()
                if (page >= 0 && title.isNotEmpty()) chapters += Chapter(title = title, level = level, anchor = null, place = Place(unit = page))
                if (level < 6) add(item, level + 1)
            }
        }
        try { document.documentCatalog.documentOutline?.let { add(it, 1) } } catch (_: RuntimeException) { }
        return chapters
    }
}
