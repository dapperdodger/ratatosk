package app.ratatosk.navigate

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import app.ratatosk.TestLibrary
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import java.io.File

/** Writes a PDF with one line of text on each page. An empty text gives a page with only a shape, like a scan. */
fun writePdf(file: File, pages: List<String>) {
    val pdf = PdfDocument()
    pages.forEachIndexed { i, text ->
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(300, 400, i + 1).create())
        if (text.isEmpty()) page.canvas.drawRect(20f, 20f, 200f, 200f, Paint())
        text.split("\n").forEachIndexed { line, it -> page.canvas.drawText(it, 20f, 40f + 20 * line, Paint()) }
        pdf.finishPage(page)
    }
    file.outputStream().use(pdf::writeTo)
    pdf.close()
}

/** Adds a contents list to a PDF. Each entry is a title, a level from 1, and a page from 0. */
fun addOutline(file: File, entries: List<Triple<String, Int, Int>>) {
    PDFBoxResourceLoader.init(TestLibrary.app)
    PDDocument.load(file).use { document ->
        val outline = PDDocumentOutline()
        document.documentCatalog.documentOutline = outline
        val last = HashMap<Int, PDOutlineItem>()
        for ((title, level, page) in entries) {
            val item = PDOutlineItem()
            item.title = title
            item.destination = PDPageFitDestination().apply { setPage(document.getPage(page)) }
            if (level == 1) outline.addLast(item) else last.getValue(level - 1).addLast(item)
            last[level] = item
        }
        val changed = File(file.path + "2")
        document.save(changed)
        changed.renameTo(file)
    }
}
