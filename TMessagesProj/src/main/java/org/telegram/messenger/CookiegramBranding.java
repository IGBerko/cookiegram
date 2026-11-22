package org.telegram.messenger;

/**
 * Shows "Cookiegram" instead of "Telegram" in all UI strings (built-in and server language packs).
 * The names of Telegram's own paid services and of the official apps are kept, so nothing is promised
 * that Cookiegram does not sell, and links / handles are never touched.
 */
public final class CookiegramBranding {

    private static final String FROM = "Telegram";
    private static final String TO = "Cookiegram";

    // phrases that must stay as they are
    private static final String[] KEEP = {
            "Telegram Premium", "Telegram Business", "Telegram Stars", "Telegram Gifts", "Telegram Ads",
            "Telegram Passport", "Telegram Web", "Telegram Desktop", "Telegram X", "Telegram Android",
            "@Telegram", "/Telegram", "telegram.org", "Telegram.org", "t.me/Telegram"
    };

    private CookiegramBranding() {
    }

    public static String apply(String value) {
        if (value == null || value.indexOf(FROM) < 0) {
            return value;
        }
        String result = value;
        boolean protectedAny = false;
        for (int i = 0; i < KEEP.length; i++) {
            if (result.contains(KEEP[i])) {
                result = result.replace(KEEP[i], "\u0001" + i + "\u0002");
                protectedAny = true;
            }
        }
        result = result.replace(FROM, TO);
        if (protectedAny) {
            for (int i = 0; i < KEEP.length; i++) {
                result = result.replace("\u0001" + i + "\u0002", KEEP[i]);
            }
        }
        return result;
    }
}
