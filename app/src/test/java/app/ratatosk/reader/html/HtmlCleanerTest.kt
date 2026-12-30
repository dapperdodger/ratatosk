package app.ratatosk.reader.html

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HtmlCleanerTest {
    private fun clean(html: String, images: Map<String, String> = emptyMap()) = HtmlCleaner.clean(html, images).body

    @Test fun removesScriptsFormsAndFrames() = assertEquals(
        "<p>One</p><p>Two</p>",
        clean("""<head><title>T</title><style>p{}</style><meta http-equiv="refresh" content="0;url=http://bad.example"></head>
            <script>bad()</script><noscript>Turn on scripts</noscript><p>One</p><iframe src="http://bad.example">x</iframe>
            <object data="x"><embed src="x"></object><svg><script>bad()</script></svg><form action="http://bad.example"><p>Two</p>
            <input value="x"><button>Send</button><textarea>x</textarea><select><option>x</select></form>""").replace(Regex(">\\s+<"), "><").trim(),
    )

    @Test fun removesEventAttributesAndStyles() =
        assertEquals("<p>Hi</p>", clean("""<p onclick="bad()" style="background:url(http://bad.example)" class="x" data-y="1">Hi</p>"""))

    @Test fun removesRemoteAddresses() {
        val html = clean("""<p><a href="https://bad.example/a">Shop</a> <a href="javascript:bad()">Run</a>
            <img src="https://bad.example/a.png" srcset="https://bad.example/b.png 2x" alt="A map"><img src="//bad.example/c.png"></p>
            <video poster="https://bad.example/p.png"></video><link rel="dns-prefetch" href="//bad.example"><base href="https://bad.example">""")
        assertFalse(html, "bad" in html || "<a" in html || "<img" in html)
        assertEquals("Shop Run A map", HtmlCleaner.clean(html).text)
    }

    @Test fun keepsSavedImages() = assertEquals(
        """<img src="1.png" alt="Map">""",
        clean("""<img src="https://site.example/map.png" alt="Map" onerror="bad()">""", mapOf("https://site.example/map.png" to "1.png")),
    )

    @Test fun keepsTablesAndPre() {
        val table = """<table><tbody><tr><th colspan="2">Item</th></tr><tr><td>Rope</td><td>15</td></tr></tbody></table>"""
        val pre = "<pre>+--+\n|  |\n+--+</pre>"
        assertEquals(table + pre, clean(table + pre))
    }

    @Test fun numbersHeadings() {
        val it = HtmlCleaner.clean("""<h1 id="top">One</h1><h2>Two <b>bold</b></h2><h5>No</h5><h2> </h2><h4>Three</h4>""")
        assertEquals(listOf("r-1 One 1", "r-2 Two bold 2", "r-3 Three 4"), it.headings.map { h -> "${h.id} ${h.title} ${h.level}" })
        assertEquals("""<h1 id="r-1">One</h1><h2 id="r-2">Two <b>bold</b></h2><h5>No</h5><h2> </h2><h4 id="r-3">Three</h4>""", it.body)
    }

    @Test fun linksWithinThePageStillWork() = assertEquals(
        """<a href="#r-1">To heading</a><a href="#t-1">To spot</a>Nowhere<h2 id="r-1">Cave</h2><a id="t-1"></a><p>Spot</p>""",
        clean("""<a href="#cave">To heading</a><a href="#spot">To spot</a><a href="#none">Nowhere</a><h2 id="cave">Cave</h2><a name="spot"></a><p id="other">Spot</p>"""),
    )

    /** The usual markup of wiki pages. */
    @Test fun linksToRemovedTagsStillWork() = assertEquals(
        """<a href="#t-1">Boss</a><h2 id="r-1"><a id="t-1"></a>Boss</h2>""",
        clean("""<a href="#Boss">Boss</a><h2><span class="mw-headline" id="Boss">Boss</span></h2>"""),
    )

    @Test fun cleaningTwiceChangesNothing() {
        val once = clean("""<a href="#cave">Go</a><a href="#s">Go</a><h2 id="cave">Cave</h2><p id="s">Spot</p>""")
        assertEquals(once, clean(once))
    }
}
