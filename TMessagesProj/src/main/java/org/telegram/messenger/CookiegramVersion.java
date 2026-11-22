package org.telegram.messenger;

/** Cookiegram's own version and the Telegram version it is based on. */
public final class CookiegramVersion {
    public static final String NAME = "1.5";
    public static final String TELEGRAM = "13.1.1";

    private CookiegramVersion() {
    }

    /** "1.5 (13.1.1)" */
    public static String full() {
        return NAME + " (" + TELEGRAM + ")";
    }
}
