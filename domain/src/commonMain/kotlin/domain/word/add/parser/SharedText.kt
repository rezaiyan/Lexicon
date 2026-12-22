package domain.word.add.parser

import domain.word.add.model.WordDraft

private val Links = Regex("""https?://\S+""")
private val Spaces = Regex("""\s+""")
private const val QUOTES = "\"'“”„‟‘’‚«»‹›「」『』"

/**
 * The word or phrase in a text shared from another app. Browsers and readers wrap a selection in quotes
 * and add the page's address; punctuation at the edges is what the finger caught along with the word.
 * Empty when nothing is left, e.g. for a shared link.
 */
fun termFromSharedText(text: String): String {
    val plain = text.replace(Links, " ").replace(Spaces, " ").trim()
    val unquoted = plain.trim { it.isWhitespace() || it in QUOTES }
    val isPhrase = ' ' in unquoted
    val term = if (isPhrase) unquoted else unquoted.trim { it in ".,;:!?…()[]" || it in QUOTES }
    return term.take(WordDraft.MAX_TERM_LENGTH)
}
