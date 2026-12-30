package app.ratatosk.importing

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import app.ratatosk.R
import app.ratatosk.data.FileStore
import app.ratatosk.data.Kind
import app.ratatosk.data.Library
import app.ratatosk.data.NewGuide
import app.ratatosk.data.NewPart
import app.ratatosk.data.WINDOWS_1252
import app.ratatosk.data.decodeText
import app.ratatosk.reader.html.CleanHtml
import app.ratatosk.reader.html.HtmlCleaner
import app.ratatosk.reader.pdf.PdfPages
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.charset.Charset
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

sealed interface ImportResult {
    /** Ready to be named and added. Pass it to [Importer.discard] if it isn't added after all. */
    class Ready(val guide: NewGuide) : ImportResult
    class AlreadyHere(val guideId: Long) : ImportResult
    class Failed(@StringRes val message: Int) : ImportResult
}

/** Copies a file the person picked into the app. [ready] waits until the app has finished clearing old staged files. */
class Importer(
    private val content: ContentResolver,
    private val files: FileStore,
    private val library: Library,
    private val ready: suspend () -> Unit = {},
) {
    suspend fun read(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        ready()
        var result: ImportResult? = null
        var folder: File? = null
        try {
            folder = files.stage()
            result = copy(uri, folder)
        } catch (_: Unreadable) {
            result = ImportResult.Failed(R.string.import_unreadable)
        } catch (_: IOException) {
            result = ImportResult.Failed(R.string.import_no_space)
        } finally {
            // Also runs if the person cancels.
            if (result !is ImportResult.Ready) folder?.deleteRecursively()
        }
        result
    }

    fun discard(guide: NewGuide) = guide.parts.forEach { it.staged.parentFile?.deleteRecursively() }

    private suspend fun copy(uri: Uri, folder: File): ImportResult = withContext(Dispatchers.IO) {
        val name = reading { nameOf(uri) }
        val input = reading { content.openInputStream(uri) } ?: throw Unreadable()
        input.use {
            val head = reading { it.readNBytes(HEAD) }
            if (head.isEmpty()) return@withContext ImportResult.Failed(R.string.import_empty)
            // Checked before copying the rest, so a video picked by mistake is refused at once.
            val kind = fileKind(name, head) ?: return@withContext ImportResult.Failed(R.string.import_unsupported)

            val archive = kind == Kind.HTML && WebArchive.matches(String(head, Charsets.ISO_8859_1))
            val hash = MessageDigest.getInstance("SHA-256")
            val staged = File(folder, "1.${kind.name.lowercase()}")
            staged.outputStream().use { out ->
                val buffer = ByteArray(HEAD)
                head.copyInto(buffer)
                var count = head.size
                var total = 0L
                while (count >= 0) {
                    ensureActive()
                    total += count
                    if (total > if (archive) LONGEST_ARCHIVE else longest(kind)) return@withContext ImportResult.Failed(R.string.import_too_big)
                    hash.update(buffer, 0, count)
                    out.write(buffer, 0, count)
                    count = reading { it.read(buffer) }
                }
            }
            val sha256 = hash.digest().joinToString("") { b -> "%02x".format(b) }
            library.findByHash(sha256)?.let { guide -> return@withContext ImportResult.AlreadyHere(guide.id) }
            if (kind == Kind.HTML) {
                val page = if (archive) {
                    val web = staged.inputStream().buffered().use { WebArchive.read(it, longest(kind)) }
                        ?: return@withContext ImportResult.Failed(R.string.import_no_text)
                    if (web.tooLong) return@withContext ImportResult.Failed(R.string.import_too_big)
                    clean(web.html, web.charset, web.address)
                } else {
                    clean(staged.readBytes())
                }
                if (page.text.isBlank()) return@withContext ImportResult.Failed(R.string.import_no_text)
                staged.writeText(page.body)
            }
            if (kind == Kind.PDF) try {
                PdfPages.open(staged).close()
            } catch (_: SecurityException) {
                return@withContext ImportResult.Failed(R.string.import_pdf_locked)
            } catch (_: IOException) {
                return@withContext ImportResult.Failed(R.string.import_pdf_damaged)
            }
            val (game, title) = guessNames(name)
            ImportResult.Ready(NewGuide(game, title, kind, listOf(NewPart(null, null, staged, sha256)), emptyList()))
        }
    }

    private fun clean(bytes: ByteArray, charset: String? = null, address: String? = null): CleanHtml {
        val named = charset ?: CHARSET.find(String(bytes, 0, minOf(bytes.size, 4_096), Charsets.ISO_8859_1))?.groupValues?.get(1)
        val otherwise = try { named?.let(Charset::forName) } catch (_: IllegalArgumentException) { null }
        // Web browsers read ISO-8859-1 as Windows-1252 too.
        return HtmlCleaner.clean(decodeText(bytes, otherwise?.takeIf { it != Charsets.ISO_8859_1 } ?: WINDOWS_1252), address = address)
    }

    private fun nameOf(uri: Uri): String =
        content.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')

    /** Tells a file that can't be read from a copy that can't be written. The other app can throw anything. */
    private inline fun <T> reading(block: () -> T): T = try { block() } catch (e: Exception) { throw Unreadable(e) }

    private class Unreadable(cause: Exception? = null) : Exception(cause)

    private companion object {
        const val HEAD = 64 * 1024

        /** Far more than any real guide. Text is read into memory whole, and cleaning HTML takes several times its size. */
        fun longest(kind: Kind) = when (kind) {
            Kind.TXT -> 20L * 1024 * 1024
            Kind.HTML -> 5L * 1024 * 1024
            Kind.PDF -> Long.MAX_VALUE
        }

        /** Includes the pictures, which are not kept. */
        const val LONGEST_ARCHIVE = 100L * 1024 * 1024

        val CHARSET = Regex("""charset\s*=\s*["']?([\w-]+)""", RegexOption.IGNORE_CASE)
    }
}
