package com.liskovsoft.youtubeapi.playlist

import com.liskovsoft.youtubeapi.web.WebSession
import com.liskovsoft.youtubeapi.web.WebSessionException
import org.json.JSONArray
import org.json.JSONObject

/**
 * ORVITUBE(#756): making and deleting a playlist are WEB calls, and YouTube refuses the TV sign-in's
 * token on them. The web sign-in is the account they work with.
 */
internal object WebPlaylists {
    /** False for a brand account: the web sign-in speaks for its owner, not for it. */
    @JvmStatic
    fun isAvailable(): Boolean = WebSession.isMainAccount()

    /** Returns the new playlist's id; throws when YouTube did not make it. */
    @JvmStatic
    fun create(name: String, videoId: String?): String =
        createdId(WebSession.post("playlist/create", createBody(name, videoId)))

    @JvmStatic
    fun delete(playlistId: String) {
        WebSession.post("playlist/delete", JSONObject().put("playlistId", playlistId))
    }

    internal fun createBody(name: String, videoId: String?): JSONObject {
        val body = JSONObject().put("title", name).put("privacyStatus", "PRIVATE")
        return if (videoId != null) body.put("videoIds", JSONArray().put(videoId)) else body
    }

    internal fun createdId(response: JSONObject): String =
        response.optString("playlistId").takeIf { it.isNotEmpty() }
            ?: throw WebSessionException(WebSessionException.Kind.FAILED, "YouTube did not create the playlist.")
}
