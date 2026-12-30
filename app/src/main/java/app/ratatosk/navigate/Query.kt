package app.ratatosk.navigate

/** Edits of the search text. */
class Query {
    private var spaceAdded = false

    /**
     * The text after a change from [old] to [new]. Keyboards add a space after a word that was picked from their
     * suggestions. Backspace would only delete that, and seem to do nothing.
     */
    fun change(old: String, new: String): String {
        if (spaceAdded && new == old.dropLast(1)) {
            spaceAdded = false
            return new.dropLast(1)
        }
        spaceAdded = new.endsWith(' ') && new != "$old " && !old.startsWith(new)
        return new
    }
}
