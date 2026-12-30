package com.liskovsoft.youtubeapi.browse.v2

import com.google.gson.Gson
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.browse.v2.gen.BrowseResultTV
import com.liskovsoft.youtubeapi.common.models.gen.ItemWrapper
import com.liskovsoft.youtubeapi.common.models.gen.getType
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.BaseMediaGroup
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.BrowseMediaGroupTV
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.MediaGroupOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ORVITUBE: saved playlists past the first page never showed, and shows were taken for channels. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class MyPlaylistsTest {
    private class FakePlaylists(private val pages: Map<String, BaseMediaGroup>) : BrowseService2() {
        var asked = 0
        override fun continueGroupTV(group: MediaGroup?, continueIfNeeded: Boolean): MediaGroup? =
            group?.nextPageKey?.let { asked++; pages[it] ?: throw IllegalStateException("offline") }
    }

    @Before
    fun setUp() {
        System.setProperty("javax.net.ssl.trustStoreType", "JKS") // as BrowseService2Test
    }

    private fun card(id: String, type: String = "PLAYLIST") = """{"lockupViewModel":{"contentId":"$id",
        "contentType":"LOCKUP_CONTENT_TYPE_$type","metadata":{"lockupMetadataViewModel":{"title":{"content":"$id"}}},
        "rendererContext":{"commandContext":{"onTap":{"innertubeCommand":{"browseEndpoint":{"browseId":"VL$id"}}}}}}}"""

    private fun page(id: String, next: String?) = BrowseMediaGroupTV(Gson().fromJson("""{"contents":{"tvBrowseRenderer":
        {"content":{"tvSurfaceContentRenderer":{"content":{"gridRenderer":{"items":[${card(id)}]}}}}}}}""",
        BrowseResultTV::class.java), MediaGroupOptions.create(MediaGroup.TYPE_USER_PLAYLISTS)).apply { setNextPageKey(next) }

    @Test
    fun everyPageIsListed() {
        val all = FakePlaylists(mapOf("two" to page("PL2", "three"), "three" to page("PL3", null)))
            .withAllPages(page("PL1", "two"))
        assertEquals(listOf("PL1", "PL2", "PL3"), all.mediaItems?.map { it?.title })
        assertNull(all.nextPageKey)
    }

    @Test
    fun theSamePageAgainIsTheEnd() {
        val service = FakePlaylists(mapOf("two" to page("PL2", "again"), "again" to page("PL2", "again2"),
            "again2" to page("PL2", "again")))
        val all = service.withAllPages(page("PL1", "two"))
        assertEquals(listOf("PL1", "PL2"), all.mediaItems?.map { it?.title })
        assertNull(all.nextPageKey)
        assertEquals(2, service.asked)
    }

    @Test
    fun aFailedPageKeepsTheRest() {
        val all = FakePlaylists(mapOf("two" to page("PL2", "three"))).withAllPages(page("PL1", "two"))
        assertEquals(listOf("PL1", "PL2"), all.mediaItems?.map { it?.title })
        assertEquals("three", all.nextPageKey)
    }

    @Test
    fun aShowIsAPlaylistNotAChannel() {
        fun type(json: String) = Gson().fromJson(json, ItemWrapper::class.java).getType()
        assertEquals(MediaItem.TYPE_PLAYLIST, type(card("PL1", "SHOW")))
        assertEquals(MediaItem.TYPE_UNDEFINED, type(card("UC1", "CHANNEL").replace("VLUC1", "UC1")))
    }
}
