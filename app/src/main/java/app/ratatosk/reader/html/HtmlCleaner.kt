package app.ratatosk.reader.html

import java.net.URLDecoder
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import org.jsoup.safety.Cleaner
import org.jsoup.safety.Safelist

/** A page with nothing left in it but its text and structure. [body] is what goes inside the body tag. */
class CleanHtml(val body: String, val text: String, val headings: List<Heading>)

class Heading(val id: String, val title: String, val level: Int)

object HtmlCleaner {
    /** Removed with everything inside them. Other tags that aren't allowed only lose the tag, so their text stays. */
    private const val DROPPED = "script, style, noscript, template, iframe, frame, frameset, object, embed, applet, svg, math, " +
        "audio, video, canvas, button, input, select, textarea"

    private val allowed = Safelist()
        .addTags("h1", "h2", "h3", "h4", "h5", "h6", "p", "br", "hr", "pre", "blockquote", "center", "a", "img")
        .addTags("ul", "ol", "li", "dl", "dt", "dd")
        .addTags("table", "caption", "thead", "tbody", "tfoot", "tr", "th", "td")
        .addTags("b", "strong", "i", "em", "u", "s", "del", "ins", "sub", "sup", "small", "code", "tt", "kbd", "samp")
        .addTags("div", "section", "article", "main", "header", "footer", "nav", "aside", "address", "figure", "figcaption", "details", "summary")
        .addAttributes(":all", "id")
        .addAttributes("a", "href")
        .addAttributes("img", "src", "alt")
        .addAttributes("ol", "start")
        .addAttributes("td", "colspan", "rowspan")
        .addAttributes("th", "colspan", "rowspan")
        .addProtocols("a", "href", "#")

    /** [images] gives the local file name for each saved image's address. [address] is the page's own, so that links to parts of it work. */
    fun clean(html: String, images: Map<String, String> = emptyMap(), address: String? = null): CleanHtml {
        val page = Jsoup.parse(html)
        page.select(DROPPED).remove()
        for (image in page.select("img")) {
            val file = images[image.attr("abs:src")] ?: images[image.attr("src")]
            if (file != null) image.attr("src", file) else image.replaceWith(TextNode(image.attr("alt")))
        }
        val headings = number(page, address)

        val clean = Cleaner(allowed).clean(page)
        clean.outputSettings(Document.OutputSettings().prettyPrint(false))
        return CleanHtml(clean.body().html(), clean.body().text(), headings)
    }

    /** The headings of a page that was cleaned before. */
    fun headings(body: String): List<Heading> = Jsoup.parseBodyFragment(body).select("h1[id], h2[id], h3[id], h4[id]")
        .map { Heading(it.id(), it.text(), it.tagName().drop(1).toInt()) }

    /** The words of a page that was cleaned before. */
    fun text(body: String): String = Jsoup.parseBodyFragment(body).text()

    /** Gives headings and link targets new IDs, and makes every other link plain text. */
    private fun number(page: Document, address: String?): List<Heading> {
        val spots = HashMap<String, Element>()
        for (it in page.select("[id]")) spots.putIfAbsent(it.id(), it)
        for (it in page.select("a[name]")) spots.putIfAbsent(it.attr("name"), it)
        page.select("[id]").removeAttr("id")

        val headings = page.select("h1, h2, h3, h4").filter { it.hasText() }.mapIndexed { i, it ->
            it.id("r-${i + 1}")
            Heading(it.id(), it.text(), it.tagName().drop(1).toInt())
        }
        val targets = HashMap<Element, String>()
        var count = 0
        for (link in page.select("a")) {
            val target = link.attr("href").removePrefix(address.orEmpty()).takeIf { it.startsWith("#") }?.let { spots[it.drop(1)] ?: spots[decoded(it.drop(1))] }
            if (target == null) {
                link.removeAttr("href")
            } else {
                val id = targets.getOrPut(target) {
                    if (target.id().isNotEmpty()) return@getOrPut target.id()
                    // If the target's own tag won't stay, such as a span, the ID goes on an empty link inside it.
                    val spot = if (allowed.isSafeTag(target.tagName())) target else target.prependElement("a")
                    "t-${++count}".also(spot::id)
                }
                link.attr("href", "#$id")
            }
        }
        page.select("a:not([href]):not([id])").unwrap()
        return headings
    }

    private fun decoded(name: String) =
        try { URLDecoder.decode(name.replace("+", "%2B"), "UTF-8") } catch (_: IllegalArgumentException) { name }
}
