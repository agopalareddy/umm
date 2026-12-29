package io.github.agopalareddy.umm.core.cleanup

/** The user's names and terms, sent as hints with each dictation. Text form is one term per line. */
object Dictionary {
    /** The smallest per-model limit among OpenRouter's speech models that take key terms. */
    const val MAX_TERMS = 100

    /** OpenRouter's limit for one key term. */
    const val MAX_TERM_LENGTH = 100

    fun parse(text: String): List<String> = clean(text.lines())

    /** Adds to the end. A term already in the list, in any case, takes the new spelling. */
    fun add(terms: List<String>, added: List<String>): List<String> {
        val respelled = added.associateBy { it.lowercase() }
        return clean(terms.map { respelled[it.lowercase()] ?: it } + added)
    }

    private fun clean(terms: List<String>): List<String> = terms
        .map { it.trim().take(MAX_TERM_LENGTH).trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(MAX_TERMS)

    fun format(terms: List<String>): String = terms.joinToString("\n")
}
