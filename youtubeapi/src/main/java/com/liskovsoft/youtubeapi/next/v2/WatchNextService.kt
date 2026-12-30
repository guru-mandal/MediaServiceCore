package com.liskovsoft.youtubeapi.next.v2

import com.liskovsoft.mediaserviceinterfaces.data.DislikeData
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.google.gson.Gson
import com.liskovsoft.youtubeapi.app.AppService
import com.liskovsoft.youtubeapi.browse.v1.BrowseApiHelper
import com.liskovsoft.youtubeapi.channelgroups.ChannelGroupServiceImpl
import com.liskovsoft.youtubeapi.channelgroups.models.ItemImpl
import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper
import com.liskovsoft.googlecommon.common.helpers.YouTubeHelper
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.MediaGroupOptions
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.SuggestionsGroup
import com.liskovsoft.youtubeapi.next.v2.gen.DislikesResult
import com.liskovsoft.youtubeapi.next.v2.gen.UnlocalizedTitleResult
import com.liskovsoft.youtubeapi.next.v2.gen.WatchNextResult
import com.liskovsoft.youtubeapi.next.v2.gen.WatchNextResultContinuation
import com.liskovsoft.youtubeapi.next.v2.gen.WebNextResult
import com.liskovsoft.youtubeapi.next.v2.gen.getDislikeCount
import com.liskovsoft.youtubeapi.next.v2.gen.getLikeCount
import com.liskovsoft.youtubeapi.next.v2.gen.getVideos
import com.liskovsoft.youtubeapi.next.v2.gen.isEmpty
import com.liskovsoft.youtubeapi.next.v2.impl.MediaItemMetadataImpl
import com.liskovsoft.youtubeapi.service.YouTubeSignInService
import com.liskovsoft.youtubeapi.browse.v2.BrowseServiceGates
import com.liskovsoft.youtubeapi.common.helpers.AppClient
import com.liskovsoft.youtubeapi.common.models.gen.getAuthorAvatar
import com.liskovsoft.youtubeapi.common.models.gen.getChannelId
import com.liskovsoft.youtubeapi.web.WebSession
import org.json.JSONObject
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/** How long a watch page that has everything else waits for the website's related videos. */
private const val WEB_RELATED_WAIT_MS = 1_500L

internal open class WatchNextService {
    private var mWatchNextApi = RetrofitHelper.create(WatchNextApi::class.java)
    private val mAppService = AppService.instance()

    fun getMetadata(videoId: String): MediaItemMetadata? {
        return getMetadata(videoId, null, 0)
    }

    fun getMetadata(item: MediaItem): MediaItemMetadata? {
        return getMetadata(item.videoId, item.playlistId, item.playlistIndex)
    }

    open fun getMetadata(videoId: String?, playlistId: String?, playlistIndex: Int): MediaItemMetadata? {
        return getMetadata(videoId, playlistId, playlistIndex, null)
    }

    open fun getMetadata(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): MediaItemMetadata? {
        val watchNext = getWatchNext(videoId, playlistId, playlistIndex, playlistParams) ?: return null

        if (videoId == null && watchNext.isEmpty()) {
            return null
        }

        return MediaItemMetadataImpl(watchNext).apply {
            channelId?.let {
                ChannelGroupServiceImpl.cachedChannel = ItemImpl(it, author, authorImageUrl)
                if (!YouTubeSignInService.instance().isSigned) {
                    isSubscribedOverrideItem = ChannelGroupServiceImpl.isSubscribed(it)
                } else if (isSubscribed != ChannelGroupServiceImpl.isSubscribed(it)) {
                    ChannelGroupServiceImpl.subscribe(isSubscribed, it, author, authorImageUrl)
                }
            }
        }
    }

    /**
     * ORVITUBE(#797): [getMetadata] for the page of a video, with the website's related videos. The TV
     * client's are mostly popular videos of no relation (measured 2026-12-28: 3 to 12 of the website's
     * 20 are among them); they stay for a playlist or a mix, and when the website doesn't answer.
     */
    fun getWatchPage(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): MediaItemMetadata? {
        if (videoId == null || playlistId != null) {
            return getMetadata(videoId, playlistId, playlistIndex, playlistParams)
        }

        val related = FutureTask { getWebRelated("videoId", videoId) }
        Thread(related, "web-related").start()

        try {
            val metadata = getMetadata(videoId, playlistId, playlistIndex, playlistParams)

            if (metadata is MediaItemMetadataImpl && metadata.playlistInfo == null) {
                metadata.webRelated = runCatching { related.get(WEB_RELATED_WAIT_MS, TimeUnit.MILLISECONDS) }.getOrNull()
                android.util.Log.d("NetPath", "web-related items=${metadata.webRelated?.mediaItems?.size ?: 0}")
            }

            return metadata
        } finally {
            related.cancel(true)
        }
    }

    /** By "videoId" or "continuation". As the account when the web session speaks for it, else as nobody. */
    private fun getWebRelated(key: String, value: String): SuggestionsGroup? {
        val signedIn = if (WebSession.isMainAccount() && WebSession.isSignedIn()) runCatching {
            Gson().fromJson(WebSession.post("next", JSONObject().put(key, value)).toString(), WebNextResult::class.java)
        }.getOrNull() else null

        val result = signedIn?.takeIf { it.getVideos().isNotEmpty() } ?: run {
            val query = if (key == "videoId") WatchNextApiHelper.getWatchNextQuery(AppClient.WEB, value)
                else com.liskovsoft.youtubeapi.browse.v2.BrowseApiHelper.getContinuationQuery(AppClient.WEB, value)
            RetrofitHelper.get(mWatchNextApi.getWebNextResult(query, mAppService.visitorData), false)
        }

        BrowseServiceGates.avatarSink?.let { sink ->
            result?.getVideos()?.forEach { item ->
                item.lockupViewModel?.getAuthorAvatar()?.let { sink.onAvatar(item.getChannelId(), it.first, it.second) }
            }
        }

        return SuggestionsGroup.from(result)
    }

    fun continueGroup(mediaGroup: MediaGroup?): MediaGroup? {
        val nextKey = YouTubeHelper.extractNextKey(mediaGroup) ?: return null

        if ((mediaGroup as? SuggestionsGroup)?.isWeb == true) {
            return getWebRelated("continuation", nextKey)?.apply { title = mediaGroup.title }
        }

        var continuation = continueWatchNext(BrowseApiHelper.getContinuationQuery(nextKey))

        if (continuation == null || continuation.isEmpty()) {
            continuation = continueWatchNext(BrowseApiHelper.getContinuationQuery(nextKey), false)
        }

        return SuggestionsGroup.from(continuation, mediaGroup)
    }

    fun getDislikeData(videoId: String?): DislikeData? {
        return getDislikesResult(videoId)?.let {
             object : DislikeData {
                 override fun getVideoId(): String? {
                     return it.id
                 }

                 override fun getLikeCount(): String? {
                     return it.getLikeCount()
                 }

                 override fun getDislikeCount(): String? {
                     return it.getDislikeCount()
                 }

                 override fun getViewCount(): Long {
                     return it.viewCount ?: 0
                 }
             }
        }
    }

    fun getUnlocalizedTitle(videoId: String?): String? {
        return getUnlocalizedTitleResult(videoId)?.title
    }

    private fun getWatchNext(videoId: String?, playlistId: String?, playlistIndex: Int, playlistParams: String?): WatchNextResult? {
        return getWatchNext(WatchNextApiHelper.getWatchNextQuery(
            MediaGroupOptions.create(MediaGroup.TYPE_SUGGESTIONS).clientTV, videoId, playlistId, playlistIndex, playlistParams))
    }

    private fun getWatchNext(query: String): WatchNextResult? {
        val wrapper = mWatchNextApi.getWatchNextResult(query, mAppService.visitorData)

        return RetrofitHelper.get(wrapper)
    }

    private fun continueWatchNext(query: String, auth: Boolean = true): WatchNextResultContinuation? {
        val wrapper = mWatchNextApi.continueWatchNextResult(query, mAppService.visitorData)

        return RetrofitHelper.get(wrapper, auth)
    }

    private fun getDislikesResult(videoId: String?): DislikesResult? {
        if (videoId == null) {
            return null
        }

        val wrapper = mWatchNextApi.getDislikes(videoId)

        return RetrofitHelper.get(wrapper)
    }

    private fun getUnlocalizedTitleResult(videoId: String?): UnlocalizedTitleResult? {
        if (videoId == null) {
            return null
        }

        val wrapper = mWatchNextApi.getUnlocalizedTitle(WatchNextApiHelper.getUnlocalizedTitleQuery(videoId))

        return RetrofitHelper.get(wrapper)
    }

    /**
     * For testing (mocking) purposes only
     */
    fun setWatchNextApi(watchNextApi: WatchNextApi) {
        mWatchNextApi = watchNextApi
    }
}