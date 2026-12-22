package com.liskovsoft.youtubeapi.community

import android.util.Base64
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class CommentReportTest {
    private val panel = JSONObject("""{"content":{"reportFormReasonSelectPageViewModel":{
        "bodyText":{"content":"A note"},"radioButtons":[
        {"radioButtonItemViewModel":{"key":"HATE","text":"Hateful","command":{"innertubeCommand":{"a":1}}}},
        {"radioButtonItemViewModel":{"key":"SPAM","text":"Spam","command":{"innertubeCommand":{"a":2}}}}]}},
        "mutations":[{"payload":{"flowStateEntity":{"key":"K","currentStepId":"s",
        "abuseReportFlowState":{"params":"P","navigationEnabled":false}}}}]}""")

    @Test fun findsTheReportOfACommentAndOfAReply() {
        fun toolbar(key: String, tag: String, params: String) = """{"payload":{"engagementToolbarSurfaceEntityPayload":{"key":"$key",
            "menu":[{"showEngagementPanelEndpoint":{"identifier":{"tag":"$tag"},"globalConfiguration":{"params":"$params"}}}]}}}"""
        PostCommentsParser.readReportParams(JSONObject("""{"items":[{"commentThreadRenderer":{
            "commentViewModel":{"commentViewModel":{"commentId":"Ug1","toolbarSurfaceKey":"t1"}},
            "replies":[{"commentViewModel":{"commentId":"Ug1.r","toolbarSurfaceKey":"t2"}},
                {"commentViewModel":{"commentId":"Ug1.mine","toolbarSurfaceKey":"t3"}}]}}],
            "mutations":[${toolbar("t1", "PAabuse_report", "p1")},${toolbar("t2", "PAabuse_report", "p2")},
            ${toolbar("t3", "PAother", "p3")}]}"""))
        assertEquals("p1", PostCommentsParser.reportParams["Ug1"])
        assertEquals("p2", PostCommentsParser.reportParams["Ug1.r"])
        assertNull(PostCommentsParser.reportParams["Ug1.mine"])
    }

    @Test fun sendsTheChosenReasonAndLeavesTheFormReusable() {
        val form = CommentReport.parseForm(panel)
        assertEquals("A note", form.note)
        assertEquals(listOf("Hateful", "Spam"), form.reasons.map { it.text })
        form.request(form.reasons[0])
        val request = form.request(form.reasons[1])
        assertEquals("K", request.getString("flowStateEntityKey"))
        val state = request.getJSONObject("flowState").getJSONObject("abuseReportFlowState")
        assertEquals("SPAM", state.getString("reasonKey"))
        assertEquals("P", state.getString("params"))
        assertTrue(state.getBoolean("navigationEnabled"))
        assertEquals(2, state.getJSONObject("navigationCommand").getJSONObject("innertubeCommand").getInt("a"))
    }

    @Test fun onlyTheConfirmationPageCountsAsReported() {
        assertEquals("Thanks", CommentReport.confirmation(JSONObject(
            """{"step":{"reportFormConfirmationPageViewModel":{"confirmationHeader":"Thanks","confirmationText":{"content":"x"}}}}""")))
        val toast = JSONObject("""{"popup":{"notificationActionRenderer":{"responseText":{"runs":[{"text":"Try later."}]}}}}""")
        assertEquals("Try later.", assertThrows(CommentReport.Refused::class.java) { CommentReport.confirmation(toast) }.message)
        assertThrows(CommentReport.Refused::class.java) { CommentReport.confirmation(JSONObject()) }
    }

    @Test fun namesTheCommentAsALinkToItDoes() {
        val bytes = Base64.decode(CommentReport.linkParams("Ugx.abc"), Base64.URL_SAFE)
        assertArrayEquals(byteArrayOf(0x7a, 7) + "Ugx.abc".toByteArray(), bytes)
    }
}
