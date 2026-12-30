package app.ratatosk.importing

private const val WORD = "(?:strategy guide|walkthrough|guide|faqs?|maps?)"
private val GUIDE_WORDS = Regex("""^(.*?)\s*\b($WORD(?:[\s/&-]+$WORD)*(?:\s+v?\d+(?:\.\d+)*)?)$""", RegexOption.IGNORE_CASE)
private val EXTENSION = Regex("""\.(?:txt|text|faq|html?|xhtml|mht|mhtml|pdf)$""", RegexOption.IGNORE_CASE)

/** Suggests a game and a guide title. The game is empty if the name doesn't give one. */
fun guessNames(fileName: String): Pair<String, String> {
    val name = fileName.replace(EXTENSION, "").replace('_', ' ')
    val dash = name.indexOf(" - ")
    if (dash >= 0) return name.take(dash).trim() to name.drop(dash + 3).trim()
    val trimmed = name.trim()
    val (game, title) = GUIDE_WORDS.find(trimmed)?.destructured ?: return trimmed to trimmed
    return game to title
}
