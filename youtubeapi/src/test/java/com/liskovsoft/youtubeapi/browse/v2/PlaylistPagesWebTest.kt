package com.liskovsoft.youtubeapi.browse.v2

import com.google.gson.Gson
import com.liskovsoft.youtubeapi.browse.v2.gen.BrowseResult
import com.liskovsoft.youtubeapi.browse.v2.gen.ContinuationResult
import com.liskovsoft.youtubeapi.browse.v2.gen.getContinuationToken
import com.liskovsoft.youtubeapi.browse.v2.gen.getItems
import com.liskovsoft.youtubeapi.common.models.gen.TextItem
import com.liskovsoft.youtubeapi.common.models.gen.isPlaylistLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** MEETUBE(#695): a WEB playlist stopped at its first 100 videos. Shapes as YouTube sent them on 2026-12-22. */
class PlaylistPagesWebTest {
    private fun next(token: String) =
        """{"continuationItemViewModel":{"continuationCommand":{"innertubeCommand":{"continuationCommand":{"token":"$token"}}}}}"""
    private val video = """{"lockupViewModel":{"contentId":"abc","contentType":"LOCKUP_CONTENT_TYPE_VIDEO"}}"""

    private fun firstPage(items: String) = Gson().fromJson("""{"contents":{"twoColumnBrowseResultsRenderer":{"tabs":[
        {"tabRenderer":{"content":{"sectionListRenderer":{"contents":[
        {"itemSectionRenderer":{"contents":[$items]}},${next("beside")}]}}}}]}}}""", BrowseResult::class.java)

    private fun nextPage(items: String) = Gson().fromJson(
        """{"onResponseReceivedActions":[{"appendContinuationItemsAction":{"continuationItems":[$items]}}]}""",
        ContinuationResult::class.java)

    @Test
    fun theFirstPageLeadsToTheNext() {
        val page = firstPage("$video,$video,${next("two")}")
        assertEquals(2, page.getItems()?.size)
        assertEquals("two", page.getContinuationToken())
    }

    @Test
    fun aShortPlaylistEnds() {
        assertNull(firstPage(video).getContinuationToken())
    }

    @Test
    fun theNextPagesHaveVideosAndLeadOn() {
        val page = nextPage("$video,$video,$video,${next("three")}")
        assertEquals(3, page.getItems()?.size)
        assertEquals("three", page.getContinuationToken())
        assertNull(nextPage(video).getContinuationToken())
    }

    @Test
    fun aPlaylistCardsLinkIsNotItsOwner() {
        fun text(json: String) = Gson().fromJson(json, TextItem::class.java)
        fun link(id: String) = text("""{"content":"x","commandRuns":[{"onTap":{"innertubeCommand":{"browseEndpoint":{"browseId":"$id"}}}}]}""")
        assertTrue(link("VLPL1").isPlaylistLink())
        assertFalse(link("UC1").isPlaylistLink())
        assertFalse(text("""{"content":"Sun Bangla"}""").isPlaylistLink())
    }
}
