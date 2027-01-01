package com.liskovsoft.youtubeapi.search

import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.youtubeapi.app.Incognito
import com.liskovsoft.youtubeapi.search.v2.SearchServiceGates
import com.liskovsoft.youtubeapi.service.internal.MediaServicePrefs

internal object SearchTagStorage: MediaServicePrefs.ProfileChangeListener {
    private const val SEARCH_TAG_DATA = "search_tag_data"
    private val _tags: MutableList<String> = Helpers.createSafeLRUList(50)
    /** Searches the user removed: YouTube's own list keeps sending them back (OrviTube #763). */
    private val _removed: MutableList<String> = Helpers.createSafeLRUList(200)
    /** Last empty-query history returned by YouTube's server so clear() hides them even if remote clear fails. */
    @Volatile
    private var lastServerTags: List<String> = emptyList()

    @JvmStatic
    val tags: List<String>
        get() = _tags.reversed()

    @JvmStatic
    val removedTags: List<String>
        get() = _removed

    init {
        MediaServicePrefs.addListener(this)
        restoreData()
    }

    @JvmStatic
    fun recordServerTags(server: List<String>?) {
        if (server != null) {
            lastServerTags = server.mapNotNull { it.trim().takeIf(String::isNotEmpty) }
        }
    }

    @JvmStatic
    fun saveTag(tag: String?) {
        val clean = tag?.trim()
        if (clean.isNullOrEmpty() || Incognito.sOn || SearchServiceGates.historyDisabled)
            return

        removeIgnoreCase(_tags, clean)
        _tags.add(clean)
        removeIgnoreCase(_removed, clean) // searched again: back in the list

        persistData()
    }

    @JvmStatic
    fun removeTag(tag: String?) {
        val clean = tag?.trim()
        if (clean.isNullOrEmpty())
            return

        removeIgnoreCase(_tags, clean)
        removeIgnoreCase(_removed, clean)
        _removed.add(clean)

        persistData()
    }

    @JvmStatic
    fun clear() {
        val toHide = (_tags + lastServerTags)
            .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
        for (item in toHide) {
            removeIgnoreCase(_removed, item)
            _removed.add(item)
        }
        _tags.clear()
        lastServerTags = emptyList()

        persistData()
    }

    override fun onProfileChanged() {
        restoreData()
    }

    private fun removeIgnoreCase(list: MutableList<String>, target: String) {
        val matches = list.filter { it.trim().equals(target, ignoreCase = true) }
        if (matches.isNotEmpty()) {
            list.removeAll(matches)
        }
    }

    private fun restoreData() {
        _tags.clear()
        _removed.clear()
        lastServerTags = emptyList()

        val data = MediaServicePrefs.getProfileData(SEARCH_TAG_DATA)

        val split = Helpers.splitData(data)

        _tags.addAll(Helpers.parseStrList(split, 0).mapNotNull { it.trim().takeIf(String::isNotEmpty) })
        _removed.addAll(Helpers.parseStrList(split, 1).mapNotNull { it.trim().takeIf(String::isNotEmpty) })
    }

    private fun persistData() {
        MediaServicePrefs.setProfileData(SEARCH_TAG_DATA, Helpers.mergeData(_tags, _removed))
    }
}
