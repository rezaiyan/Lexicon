package domain.sharing.model

import domain.word.add.model.LanguagePair

/** A public link to a word list, showing [wordCount] words. */
data class ShareLink(val url: String, val wordCount: Int)

/** A word list someone shared, as anyone with its link sees it. */
data class SharedList(val name: String, val words: List<SharedWord>)

/** [languages] is null when the list uses a language this app version doesn't know. */
data class SharedWord(val term: String, val translation: String, val languages: LanguagePair?)

/** The learner's invite link. [credits] is what each of the two gets after the friend's first review. */
data class InviteOverview(
    val url: String,
    val credits: Int,
    val joined: Int,
    val rewarded: Int,
    /** Friends that still earn credits. */
    val remaining: Int,
)
