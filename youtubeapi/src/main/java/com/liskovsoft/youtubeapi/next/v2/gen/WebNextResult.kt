package com.liskovsoft.youtubeapi.next.v2.gen

import com.liskovsoft.youtubeapi.browse.v2.gen.ContinuationItemRenderer
import com.liskovsoft.youtubeapi.common.models.gen.ItemWrapper
import com.liskovsoft.youtubeapi.common.models.gen.LockupItem
import com.liskovsoft.youtubeapi.common.models.gen.VideoItem
import com.liskovsoft.youtubeapi.common.models.gen.getContinuationToken
import com.liskovsoft.youtubeapi.common.models.gen.getVideoId
import com.liskovsoft.youtubeapi.common.models.gen.isShorts

/** ORVITUBE(#797): the related videos of the website's /next, first page or continuation, and nothing else of it. */
internal data class WebNextResult(
    val contents: Contents?,
    val onResponseReceivedEndpoints: List<Endpoint?>?
) {
    data class Contents(val twoColumnWatchNextResults: TwoColumnWatchNextResults?)
    data class TwoColumnWatchNextResults(val secondaryResults: SecondaryResults?)
    data class SecondaryResults(val secondaryResults: Results?)
    data class Results(val results: List<Result?>?)
    /** An item, or (signed in, under the topic chips) a section of them. */
    data class Result(
        val lockupViewModel: LockupItem?,
        val compactVideoRenderer: VideoItem?,
        val continuationItemRenderer: ContinuationItemRenderer?,
        val itemSectionRenderer: Section?
    )
    data class Section(val contents: List<ItemWrapper?>?)
    data class Endpoint(val appendContinuationItemsAction: AppendAction?)
    data class AppendAction(val continuationItems: List<ItemWrapper?>?)
}

private fun WebNextResult.getItems(): List<ItemWrapper> =
    contents?.twoColumnWatchNextResults?.secondaryResults?.secondaryResults?.results?.flatMap {
        it?.itemSectionRenderer?.contents ?: listOf(ItemWrapper(compactVideoRenderer = it?.compactVideoRenderer,
            lockupViewModel = it?.lockupViewModel, continuationItemRenderer = it?.continuationItemRenderer))
    }.orEmpty().ifEmpty {
        onResponseReceivedEndpoints?.flatMap { it?.appendContinuationItemsAction?.continuationItems.orEmpty() }.orEmpty()
    }.filterNotNull()

/**
 * Plain videos only: Shorts have their own player, and a mix or playlist card's own id is the list's.
 * A music video's card is a video, but its tap carries a mix too (see SuggestionsGroup).
 */
internal fun WebNextResult.getVideos(): List<ItemWrapper> = getItems().filter {
    val videoId = it.getVideoId()
    videoId != null && !it.isShorts() && videoId == (it.lockupViewModel?.contentId ?: it.compactVideoRenderer?.getVideoId())
}

internal fun WebNextResult.getContinuationToken(): String? = getItems().firstNotNullOfOrNull { it.getContinuationToken() }
