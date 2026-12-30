package com.liskovsoft.youtubeapi.playlist

import com.liskovsoft.youtubeapi.web.WebSessionException
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class WebPlaylistsTest {
    @Test fun asksForAPrivatePlaylistWithTheVideo() {
        val body = JSONObject(WebPlaylists.createBody("My \"best\" 100%", "abc").toString())
        assertEquals("My \"best\" 100%", body.getString("title"))
        assertEquals("PRIVATE", body.getString("privacyStatus"))
        assertEquals("abc", body.getJSONArray("videoIds").getString(0))
        assertFalse(WebPlaylists.createBody("Empty", null).has("videoIds"))
    }

    @Test fun anAnswerWithoutAPlaylistIsAFailure() {
        assertEquals("PL1", WebPlaylists.createdId(JSONObject("""{"playlistId":"PL1"}""")))
        assertThrows(WebSessionException::class.java) {
            WebPlaylists.createdId(JSONObject("""{"responseContext":{}}"""))
        }
    }
}
