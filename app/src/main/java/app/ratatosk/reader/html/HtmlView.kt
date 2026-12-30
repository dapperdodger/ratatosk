package app.ratatosk.reader.html

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup.LayoutParams
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import app.ratatosk.R
import app.ratatosk.data.Place
import app.ratatosk.data.Prefs
import app.ratatosk.ui.Notice
import java.io.ByteArrayInputStream
import kotlin.math.roundToInt

/** What can be done with a page while it's shown. */
internal interface HtmlPage {
    fun goTo(anchor: String)
    fun goTo(share: Float)
    fun scroll(px: Int)

    /**
     * Marks all matches, and goes to the one that [start] picks when it's told how many there are.
     * Reports which one is shown, from 1, and how many there are.
     */
    fun find(text: String, start: (Int) -> Int, report: (Int, Int) -> Unit)
    fun findNext(forward: Boolean)
    fun stopFinding()
}

/** Where an HTML guide is scrolled to, as a share of its height. */
@Stable
class HtmlState(start: Place) {
    internal var share by mutableFloatStateOf(start.offset)

    /** Null until the page is ready. */
    internal var page by mutableStateOf<HtmlPage?>(null)

    /** A heading to go to once the page is ready. */
    internal var goal: String? = null

    /** Goes to a heading, or else to a share of the page's height. */
    internal fun open(anchor: String?, share: Float) {
        val page = page
        when {
            page == null -> { goal = anchor; if (anchor == null) this.share = share }
            anchor != null -> page.goTo(anchor)
            else -> page.goTo(share)
        }
    }

    /** False while the page is being laid out, and the place is being held. */
    var settled by mutableStateOf(false)
        internal set

    val place: Place get() = Place(offset = share)

    companion object {
        val Saver = Saver<HtmlState, Float>({ it.share }, { HtmlState(Place(offset = it)) })
    }
}

@Composable
fun HtmlView(body: String, state: HtmlState, fontSp: Int, wrap: Boolean) {
    // Android may stop the web view's process to free memory, for a game for example. Then the guide is loaded again.
    // If it stops twice within half a minute, the guide itself is probably too much.
    var stops by remember(body) { mutableIntStateOf(0) }
    var lastStop by remember(body) { mutableLongStateOf(0) }
    var failed by remember(body) { mutableStateOf(false) }
    if (failed) return Notice(R.string.guide_not_shown)

    val colors = MaterialTheme.colorScheme
    val css = css(colors.background, colors.onBackground, colors.primary, wrap)
    val zoom = (100f * fontSp / Prefs().fontSp * LocalDensity.current.fontScale).roundToInt()
    key(body, state, stops) {
        AndroidView(
            factory = { GuideWebView(it, body, state) {
                    val now = SystemClock.elapsedRealtime()
                    if (stops > 0 && now - lastStop < 30_000) failed = true
                    lastStop = now
                    stops++
                } },
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            onRelease = {
                if (state.page === it) state.page = null
                it.destroy()
            },
            update = {
                it.setBackgroundColor(colors.background.toArgb())
                it.show(css, zoom)
            },
        )
    }
}

private fun css(background: Color, text: Color, accent: Color, wrap: Boolean): String {
    fun hex(color: Color) = "#%06x".format(color.toArgb() and 0xFFFFFF)
    return """
        @font-face { font-family: Mono; src: url(/font.ttf); }
        body { margin: 0; padding: 8px; background: ${hex(background)}; color: ${hex(text)}; font: 16px/1.45 sans-serif; overflow-wrap: anywhere; }
        a { color: ${hex(accent)}; }
        h1 { font-size: 1.5em; } h2 { font-size: 1.3em; } h3 { font-size: 1.15em; }
        h1, h2, h3, h4 { line-height: 1.25; }
        img { max-width: 100%; height: auto; }
        pre, code, tt, kbd, samp { font-family: Mono, monospace; font-size: 13px; line-height: 1.05; }
        pre { white-space: ${if (wrap) "pre-wrap" else "pre"}; overflow-x: auto; overflow-wrap: ${if (wrap) "anywhere" else "normal"}; }
        table { display: block; overflow-x: auto; border-collapse: collapse; overflow-wrap: normal; }
        th, td { border: 1px solid ${hex(text)}55; padding: 4px 6px; vertical-align: top; text-align: start; }
    """
}

/** So that a search for a very common word stays quick. */
private const val MOST_STEPS = 500

private const val HOME = "https://guide.invalid/"

/** The guide page, its style and its font are all there is. Null for any other address. */
internal fun ownFile(address: Uri): String? =
    address.path?.takeIf { address.scheme == "https" && address.authority == "guide.invalid" && it in setOf("/", "/style.css", "/font.ttf") }

/**
 * Shows one guide and can't reach anything else: no scripts, files or network. Guides are cleaned on import,
 * but this doesn't rely on that.
 */
@SuppressLint("ViewConstructor")
private class GuideWebView(context: Context, private val body: String, private val state: HtmlState, onGone: () -> Unit) :
    WebView(context), HtmlPage {
    private var css = ""
    private var loaded = false
    private var byShare = true

    /** The height before a change, and when the hold and the current height began. */
    private var oldRange = 0
    private var range = 0
    private var heldSince = 0L
    private var sameSince = 0L

    init {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        with(settings) {
            javaScriptEnabled = false
            blockNetworkLoads = true
            allowFileAccess = false
            allowContentAccess = false
            safeBrowsingEnabled = false
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) = respond(request.url)
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

            override fun onPageFinished(view: WebView, url: String) {
                // Also called after going to a heading. Then there's nothing to wait for.
                if (loaded) return
                postVisualStateCallback(0, object : VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        loaded = true
                        state.page = this@GuideWebView
                        hold()
                        state.goal?.let(::goTo)
                        state.goal = null
                    }
                })
            }

            /** Without this, a guide that is too much for the web view would close the app, at every launch. */
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                loaded = false
                state.page = null
                state.settled = false
                onGone()
                return true
            }
        }
    }

    fun show(css: String, zoom: Int) {
        val zoomed = settings.textZoom != zoom
        if (zoomed) settings.textZoom = zoom
        if (css != this.css) {
            this.css = css
            loaded = false
            range = 0
            state.page = null
            state.settled = false
            alpha = 0f
            loadUrl(HOME)
        } else if (zoomed && loaded) {
            hold(byShare = false)
        }
    }

    override fun goTo(anchor: String) {
        settle()
        loadUrl("$HOME#$anchor")
    }

    override fun goTo(share: Float) {
        state.share = share
        hold()
    }

    override fun scroll(px: Int) {
        if (!state.settled) settle()
        scrollTo(scrollX, (scrollY + px).coerceIn(0, (computeVerticalScrollRange() - height).coerceAtLeast(0)))
    }

    /** While this goes from match to match towards the wanted one, the place isn't noted. */
    private var walking = false
    private val arrive = Runnable { if (walking) { walking = false; settle(); noteShare() } }
    private var lastStep = Runnable {}

    /**
     * Steps once the page has been still for a moment. The web view glides to each match, and steps in quick
     * succession leave it at one of the matches in between.
     */
    private fun stepWhenStill(forward: Boolean) {
        val y = scrollY
        var stillSince = SystemClock.uptimeMillis()
        lastStep = object : Runnable {
            override fun run() {
                val now = SystemClock.uptimeMillis()
                if (scrollY != y) { scrollTo(scrollX, y); stillSince = now }
                if (now - stillSince > 150) super@GuideWebView.findNext(forward) else postOnAnimation(this)
            }
        }
        lastStep.run()
    }

    override fun find(text: String, start: (Int) -> Int, report: (Int, Int) -> Unit) {
        removeCallbacks(step)
        removeCallbacks(lastStep)
        walking = true
        state.settled = false
        // In case the web view never gets there.
        removeCallbacks(arrive)
        postDelayed(arrive, 3_000)
        var goal = 0
        var before = 0
        setFindListener { active, count, done ->
            if (!done) return@setFindListener
            if (goal == 0 && count > 0) {
                val ahead = start(count) - 1
                val forward = ahead <= count - ahead
                val steps = minOf(ahead, count - ahead, MOST_STEPS)
                fun after(steps: Int) = (if (forward) steps else count - steps) % count + 1
                goal = after(steps)
                before = if (steps > 0) after(steps - 1) else 0
                repeat(steps - 1) { super.findNext(forward) }
                if (before == active + 1) stepWhenStill(forward)
            } else if (walking && active + 1 == before) {
                stepWhenStill(goal == before % count + 1)
            }
            if (!walking || count == 0 || active + 1 == goal) {
                removeCallbacks(arrive)
                arrive.run()
                report(active + 1, count)
            }
        }
        findAllAsync(text)
    }

    override fun findNext(forward: Boolean) { if (!walking) super.findNext(forward) }

    override fun stopFinding() {
        removeCallbacks(lastStep)
        removeCallbacks(arrive)
        arrive.run()
        setFindListener(null)
        clearMatches()
    }

    /** Runs on a background thread. Everything gets an answer here, so nothing ever goes to the network. */
    @SuppressLint("ResourceType") // A font file can be read like any other.
    private fun respond(address: Uri): WebResourceResponse = when (ownFile(address)) {
        "/" -> ok("text/html", "<!doctype html><meta name=viewport content=\"width=device-width\"><link rel=stylesheet href=/style.css><body>$body")
        "/style.css" -> ok("text/css", css)
        "/font.ttf" -> WebResourceResponse("font/ttf", null, resources.openRawResource(R.font.inconsolata))
        else -> WebResourceResponse("text/plain", "utf-8", 403, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
    }

    private fun ok(type: String, text: String) = WebResourceResponse(type, "utf-8", 200, "OK",
        mapOf("Content-Security-Policy" to "default-src 'none'; img-src 'self'; style-src 'self'; font-src 'self'"), text.byteInputStream())

    /**
     * Waits until the guide's height has stopped changing. Meanwhile the same share of it is kept at the top, or, after
     * a text size change, the web view itself keeps the same text there, which is more exact.
     */
    private fun hold(byShare: Boolean = true) {
        this.byShare = byShare
        state.settled = false
        oldRange = range
        heldSince = SystemClock.uptimeMillis()
        sameSince = heldSince
        removeCallbacks(step)
        step.run()
    }

    private val step: Runnable = object : Runnable {
        override fun run() {
            if (!loaded || state.settled) return
            val now = SystemClock.uptimeMillis()
            val current = computeVerticalScrollRange()
            if (current != range) {
                range = current
                sameSince = now
            }
            if (byShare) scrollTo(0, (state.share * range).roundToInt().coerceIn(0, (range - height).coerceAtLeast(0)))
            alpha = 1f
            if (range != oldRange && now - sameSince > 300 || now - heldSince > 2_000) settle()
            else postOnAnimation(this)
        }
    }

    private fun settle() {
        state.settled = true
        if (!byShare) noteShare()
    }

    private fun noteShare() { state.share = (scrollY.toFloat() / computeVerticalScrollRange().coerceAtLeast(1)).coerceIn(0f, 1f) }

    override fun onScrollChanged(left: Int, top: Int, oldLeft: Int, oldTop: Int) {
        super.onScrollChanged(left, top, oldLeft, oldTop)
        if (state.settled) noteShare()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (loaded) hold()
    }

    @SuppressLint("ClickableViewAccessibility") // Only watches; clicks are handled as usual.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (loaded && event.actionMasked == MotionEvent.ACTION_DOWN && !state.settled) settle()
        return super.onTouchEvent(event)
    }
}
