package com.liskovsoft.youtubeapi.search.v2

import com.liskovsoft.youtubeapi.search.SearchTagStorage

/**
 * Phone-only static gates for search suggestions, set from the app's Application class (same
 * pattern as BrowseServiceGates - the TV flavors never set them, so upstream behavior is unchanged
 * by default). Lives outside the internal SearchService2Wrapper so the app module can reach it.
 */
object SearchServiceGates {
    /**
     * NEWTUBE(search-history): when the suggest endpoint has nothing for a TYPED query, upstream
     * falls back to the user's WHOLE search history - on a phone that list is drawn under the
     * query as if it were suggestions for it ("xqzv" listed every past search). With this on, the
     * whole history is only the answer to an EMPTY field; a typed query gets the past searches that
     * match it on top of the server's suggestions (all of them, when the server has nothing or
     * cannot be reached - offline, history is the only help there is).
     */
    @JvmStatic
    @Volatile
    var historyMatchesQuery: Boolean = false

    /** Set by the app when the user turns on "Don't keep search history". */
    @JvmStatic
    @Volatile
    var historyDisabled: Boolean = false

    /** Whether [tag] is one of the user's past searches (the phone draws those with a clock). */
    @JvmStatic
    fun isHistoryTag(tag: String?): Boolean {
        val clean = tag?.trim() ?: return false
        return SearchTagStorage.tags.any { it.trim().equals(clean, ignoreCase = true) }
    }

    /** How many matching past searches lead the server's suggestions (YouTube shows a few). */
    private const val HISTORY_ABOVE_SUGGESTIONS = 3

    /**
     * Matching past searches first (capped when the server also answered), then the server's
     * suggestions that aren't already listed.
     */
    @JvmStatic
    fun mergeWithHistory(server: List<String>?, history: List<String>, query: String): List<String> =
        mergeWithHistory(server, history, query, emptyList())

    /**
     * Same as [mergeWithHistory], while also hiding searches the user removed even when YouTube's
     * suggest endpoint returns them again while typing.
     */
    @JvmStatic
    fun mergeWithHistory(
        server: List<String>?,
        history: List<String>,
        query: String,
        removed: List<String>
    ): List<String> {
        val hidden = removed.mapTo(HashSet()) { it.trim().lowercase() }
        val visibleHistory = history.filter { it.trim().lowercase() !in hidden }
        val matches = matchHistory(visibleHistory, query)
        val result = ArrayList(if (server.isNullOrEmpty()) matches else matches.take(HISTORY_ABOVE_SUGGESTIONS))
        server?.forEach { suggestion ->
            val trimmed = suggestion.trim()
            if (trimmed.isNotEmpty()
                && trimmed.lowercase() !in hidden
                && result.none { it.trim().equals(trimmed, ignoreCase = true) }
            ) {
                result.add(trimmed)
            }
        }
        return result
    }

    /**
     * The empty field's list: the server's history first, then the searches kept on this phone that
     * it left out. The server knows nothing of a removed search and keeps sending it (OrviTube #763).
     */
    @JvmStatic
    fun fullHistory(server: List<String>?, history: List<String>, removed: List<String>): List<String> {
        val hidden = removed.mapTo(HashSet()) { it.trim().lowercase() }
        return (server.orEmpty() + history)
            .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
            .distinctBy { it.lowercase() }
            .filter { it.lowercase() !in hidden }
    }

    /**
     * The past searches that match [query]: the query starts the entry or one of its words,
     * case-insensitively. Keeps [history]'s order (most recent first).
     */
    @JvmStatic
    fun matchHistory(history: List<String>, query: String): List<String> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) {
            return history
        }
        return history.filter {
            val entry = it.trim().lowercase()
            entry.startsWith(needle) || entry.contains(" $needle")
        }
    }
}
