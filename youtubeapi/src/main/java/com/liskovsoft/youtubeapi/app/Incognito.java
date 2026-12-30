package com.liskovsoft.youtubeapi.app;

/** The app-wide incognito mode: while on, no search or play is remembered, here or on the account. */
public final class Incognito {
    /** Set by the app, which also keeps it across restarts. */
    public static volatile boolean sOn;

    private Incognito() {
    }
}
