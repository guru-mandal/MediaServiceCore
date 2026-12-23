package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.CommunityPostPage;
import io.reactivex.rxjava3.core.Observable;

import java.util.List;

/** Public, read-only channel posts. Neither method requires a signed-in account. */
public interface CommunityService {
    Observable<CommunityPostPage> getChannelPostsObserve(String channelId);
    Observable<CommunityPostPage> continueChannelPostsObserve(String continuation);
    /** The last month's posts of many channels, newest first, a few per channel. */
    Observable<CommunityPostPage> getLatestPostsObserve(List<String> channelIds);
    /** Like or unlike a post with one of its action tokens. Needs the web sign-in. */
    Observable<Void> postActionObserve(String action);
}
