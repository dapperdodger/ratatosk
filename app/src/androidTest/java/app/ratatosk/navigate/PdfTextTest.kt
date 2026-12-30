package app.ratatosk.navigate

import app.ratatosk.TestLibrary
import app.ratatosk.data.TextState
import app.ratatosk.reader.pdf.Extracted
import app.ratatosk.reader.pdf.PdfText
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class PdfTextTest {
    private val folder = File(TestLibrary.app.cacheDir, "pdf-text")
    private val pdf = File(folder, "1.pdf")
    private val out = File(folder, "text.txt")

    @Before fun setUp() { folder.mkdirs() }
    @After fun tearDown() { folder.deleteRecursively() }

    private fun extract(): Extracted = runBlocking { PdfText.extract(TestLibrary.app, pdf, out) }
    private fun text() = runBlocking { PdfText.read(out) }

    @Test fun readsTextPerPage() {
        writePdf(pdf, listOf("The made-up cave\nhas a lantern.", "", "Go past the old well."))
        assertEquals(TextState.READY, extract().state)
        assertEquals(listOf("The made-up cave has a lantern.", "", "Go past the old well."), text())
        assertEquals(setOf("1.pdf", "text.txt"), folder.list()!!.toSet())
    }

    @Test fun readsNestedOutline() {
        writePdf(pdf, List(6) { "Words on page $it of the guide." })
        addOutline(pdf, listOf(Triple("Start", 1, 0), Triple("Caves", 1, 2), Triple("Old Well", 2, 3), Triple("Items", 1, 5)))
        assertEquals(
            listOf(Triple("Start", 1, 0), Triple("Caves", 1, 2), Triple("Old Well", 2, 3), Triple("Items", 1, 5)),
            extract().outline.map { Triple(it.title, it.level, it.place.unit) },
        )
    }

    /** The third entry's next one is the second again. */
    @Test(timeout = 20_000) fun anEndlessOutlineEnds() {
        writePdf(pdf, List(3) { "Words on page $it of the guide." })
        addOutline(pdf, listOf(Triple("", 1, 0), Triple("", 1, 1), Triple("", 1, 2)))
        PDDocument.load(pdf).use { document ->
            val items = document.documentCatalog.documentOutline.children().toList()
            items[2].cosObject.setItem(COSName.NEXT, items[1])
            document.save(File(folder, "2.pdf"))
        }
        File(folder, "2.pdf").renameTo(pdf)
        assertEquals(TextState.READY, extract().state)
    }

    @Test fun scanIsNone() {
        writePdf(pdf, listOf("", "", "p. 3"))
        assertEquals(TextState.NONE, extract().state)
    }

    @Test fun aDamagedPdfIsNone() {
        pdf.writeText("%PDF-1.4 not really")
        assertEquals(TextState.NONE, extract().state)
        assertFalse(out.exists())
    }

    @Test fun aDeletedGuideIsNotMarked() {
        writePdf(pdf, listOf("Words"))
        assertThrows(IOException::class.java) { runBlocking { PdfText.extract(TestLibrary.app, pdf, File(folder, "gone/text.txt")) } }
    }

    @Test fun stoppingHalfwayLeavesNothing() {
        writePdf(pdf, List(300) { "Words on page $it of the guide." })
        runBlocking {
            val job = launch(Dispatchers.Default) { PdfText.extract(TestLibrary.app, pdf, out) }
            while (!File(out.path + ".tmp").exists() && job.isActive) Thread.sleep(1)
            job.cancelAndJoin()
            assertEquals(listOf("1.pdf"), folder.list()!!.toList())
        }
    }
}
