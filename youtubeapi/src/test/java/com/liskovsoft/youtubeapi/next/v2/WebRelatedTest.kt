package com.liskovsoft.youtubeapi.next.v2

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.SuggestionsGroup
import com.liskovsoft.youtubeapi.next.v2.gen.WatchNextResult
import com.liskovsoft.youtubeapi.next.v2.gen.WebNextResult
import com.liskovsoft.youtubeapi.next.v2.impl.MediaItemMetadataImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** ORVITUBE(#797): the website's /next (first 3 of 20 related videos, 2026-12-28) as the page's Up next. */
@RunWith(RobolectricTestRunner::class)
class WebRelatedTest {
    @Test
    fun theWebsitesVideosReplaceTheTvShelves() {
        val metadata = MediaItemMetadataImpl(Gson().fromJson(read("next/v2/next_tv_pivot_2026.09.30.json"), WatchNextResult::class.java))
        assertEquals(10, metadata.suggestions!!.size)

        metadata.webRelated = group(web())

        val row = metadata.suggestions!!.single()!!
        assertEquals(videoIds(), row.mediaItems!!.map { it!!.videoId })
        assertEquals("Blue - One Love", row.mediaItems!![0]!!.title)
        assertEquals("3:31", row.mediaItems!![0]!!.badgeText)
        assertTrue(row.mediaItems!!.all { !it!!.cardImageUrl.isNullOrEmpty() && !it.secondTitle.isNullOrEmpty() })
        assertEquals("NEXT_PAGE", YouTubeHelper.extractNextKey(row))
    }

    @Test
    fun signedInSectionsAndContinuationsReadTheSame() {
        val section = JsonObject().apply { add("itemSectionRenderer", JsonObject().apply { add("contents", results(web())) }) }
        val signedIn = web().also { results(it).run { while (size() > 0) remove(0); add(section) } }
        assertEquals(videoIds(), group(signedIn)!!.mediaItems!!.map { it!!.videoId })

        val more = JsonParser.parseString("""{"onResponseReceivedEndpoints":[{"appendContinuationItemsAction":{}}]}""").asJsonObject
        more.getAsJsonArray("onResponseReceivedEndpoints")[0].asJsonObject
            .getAsJsonObject("appendContinuationItemsAction").add("continuationItems", results(web()))
        val next = group(more)!!
        assertEquals(videoIds(), next.mediaItems!!.map { it!!.videoId })
        assertEquals("NEXT_PAGE", next.nextPageKey)
    }

    @Test
    fun aMusicVideoOpensAloneAndAMixCardIsLeftOut() {
        val answer = web()
        val music = results(answer)[0].asJsonObject
        assertTrue("the first card's tap carries a mix", music.toString().contains("\"playlistId\":\"RD"))
        assertNull(group(answer)!!.mediaItems!![0]!!.playlistId)

        music.getAsJsonObject("lockupViewModel").addProperty("contentId", "RDGFGPSx6cPN0")
        assertEquals(videoIds().drop(1), group(answer)!!.mediaItems!!.map { it!!.videoId })
    }

    @Test
    fun anEmptyAnswerKeepsTheTvShelves() {
        assertNull(group(JsonObject()))
    }

    private fun web(): JsonObject = JsonParser.parseString(read("next/v2/next_web_related_2026.12.28.json")).asJsonObject

    private fun results(json: JsonObject): JsonArray = json.getAsJsonObject("contents").getAsJsonObject("twoColumnWatchNextResults")
        .getAsJsonObject("secondaryResults").getAsJsonObject("secondaryResults").getAsJsonArray("results")

    private fun videoIds() = results(web()).mapNotNull { it.asJsonObject.getAsJsonObject("lockupViewModel")?.get("contentId")?.asString }

    private fun group(json: JsonObject) = SuggestionsGroup.from(Gson().fromJson(json, WebNextResult::class.java))

    private fun read(path: String): String =
        javaClass.classLoader!!.getResourceAsStream(path)!!.bufferedReader().use { it.readText() }
}
