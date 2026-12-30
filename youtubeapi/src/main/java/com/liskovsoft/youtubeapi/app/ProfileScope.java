package com.liskovsoft.youtubeapi.app;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The app profile in use (OrviTube's "Who's watching?"). Set once by the app before anything else runs and
 * kept until the process ends: switching profiles restarts the app. The defaults are the main profile, for
 * which every storage key and every request is exactly what it was before profiles existed.
 */
public final class ProfileScope {
    /** Goes in front of the names personal data is stored under; empty for the main profile. */
    public static volatile String sKey = "";
    /** Kids: YouTube's Restricted Mode is asked for on every request. */
    public static volatile boolean sRestricted;
    /** A profile kept on this phone only: the web sign-in (the main profile's) must not speak for it. */
    public static volatile boolean sWebOff;
    /**
     * One more profile on an account that another profile already has. It stays signed in, with the account's
     * subscriptions, playlists, likes and comments, but Home, searches and what is watched go without the
     * account: they are this profile's own, and the account's history never hears of them.
     */
    public static volatile boolean sOwnFeed;

    private ProfileScope() {
    }

    /** Requests that would show or change the account's searches and history. */
    public static boolean goesUnsigned(String path) {
        return sOwnFeed && (path.startsWith("/youtubei/v1/search") || path.startsWith("/youtubei/v1/history/")
                || path.startsWith("/api/stats/") || path.startsWith("/complete/"));
    }

    public static boolean isMain() {
        return sKey.isEmpty();
    }

    /** "user" of a request context put together by hand; null, which JSONObject.put leaves out, when not restricted. */
    public static JSONObject restrictedUser() throws JSONException {
        return sRestricted ? new JSONObject().put("enableSafetyMode", true) : null;
    }
}
