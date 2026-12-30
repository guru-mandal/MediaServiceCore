package com.liskovsoft.youtubeapi.search

import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.youtubeapi.app.Incognito
import com.liskovsoft.youtubeapi.service.internal.MediaServicePrefs

internal object SearchTagStorage: MediaServicePrefs.ProfileChangeListener {
    private const val SEARCH_TAG_DATA = "search_tag_data"
    private val _tags: MutableList<String> = Helpers.createSafeLRUList(50)
    /** Searches the user removed: YouTube's own list keeps sending them back (OrviTube #763). */
    private val _removed: MutableList<String> = Helpers.createSafeLRUList(200)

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
    fun saveTag(tag: String?) {
        if (tag == null || Incognito.sOn)
            return

        _tags.add(tag)
        _removed.removeAll { it.equals(tag, ignoreCase = true) } // searched again: back in the list

        persistData()
    }

    @JvmStatic
    fun removeTag(tag: String?) {
        if (tag == null)
            return

        _tags.removeAll { it.equals(tag, ignoreCase = true) }
        _removed.add(tag)

        persistData()
    }

    @JvmStatic
    fun clear() {
        _tags.clear()

        persistData()
    }

    override fun onProfileChanged() {
        restoreData()
    }

    private fun restoreData() {
        _tags.clear()
        _removed.clear()

        val data = MediaServicePrefs.getProfileData(SEARCH_TAG_DATA)

        val split = Helpers.splitData(data)

        _tags.addAll(Helpers.parseStrList(split, 0))
        _removed.addAll(Helpers.parseStrList(split, 1))
    }

    private fun persistData() {
        MediaServicePrefs.setProfileData(SEARCH_TAG_DATA, Helpers.mergeData(_tags, _removed))
    }
}