package org.telegram.messenger;

import org.telegram.utils.settings.SharedSettings;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Order / visibility of the side menu (drawer) items.
 * <p>
 * Stored as a comma separated string in {@link SharedSettings#drawerItems}:
 * item id = visible, "-id" = hidden, "d" = divider. Example: "16,d,2,-3,6,d,13".
 * The ids are the same ids that LaunchActivity handles on drawer click.
 */
public final class CookiegramDrawerConfig {

    public static final int DIVIDER = 0;

    // 16 profile, 21 archived chats, 2 new group, 3 secret chat, 4 new channel, 6 contacts, 10 calls, 11 saved, 8 settings, 13 features
    private static final int[] KNOWN_IDS = {16, 21, 2, 3, 4, 6, 10, 11, 8, 13};
    private static final String DEFAULT_CONFIG = "16,21,d,2,-3,-4,6,10,11,8,d,13";

    private CookiegramDrawerConfig() {
    }

    public static final class Entry {
        public final int id;
        public boolean hidden;

        public Entry(int id, boolean hidden) {
            this.id = id;
            this.hidden = hidden;
        }

        public boolean isDivider() {
            return id == DIVIDER;
        }
    }

    public static ArrayList<Entry> load() {
        String saved = SharedSettings.drawerItems.get();
        ArrayList<Entry> result = parse(saved != null ? saved : DEFAULT_CONFIG);
        // items that were added in a later version of the app and are not in the saved config yet
        HashSet<Integer> present = new HashSet<>();
        for (Entry entry : result) {
            present.add(entry.id);
        }
        for (int id : KNOWN_IDS) {
            if (!present.contains(id)) {
                result.add(new Entry(id, false));
            }
        }
        return result;
    }

    public static void save(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (i > 0) {
                sb.append(',');
            }
            if (entry.isDivider()) {
                sb.append('d');
            } else {
                if (entry.hidden) {
                    sb.append('-');
                }
                sb.append(entry.id);
            }
        }
        SharedSettings.drawerItems.set(sb.toString());
    }

    public static void reset() {
        SharedSettings.drawerItems.set(null);
    }

    private static ArrayList<Entry> parse(String config) {
        ArrayList<Entry> result = new ArrayList<>();
        HashSet<Integer> seen = new HashSet<>();
        for (String token : config.split(",")) {
            token = token.trim();
            if (token.isEmpty()) {
                continue;
            }
            if (token.equals("d")) {
                result.add(new Entry(DIVIDER, false));
                continue;
            }
            boolean hidden = token.startsWith("-");
            int id;
            try {
                id = Integer.parseInt(hidden ? token.substring(1) : token);
            } catch (NumberFormatException e) {
                continue;
            }
            if (!isKnown(id) || !seen.add(id)) {
                continue;
            }
            result.add(new Entry(id, hidden));
        }
        return result;
    }

    private static boolean isKnown(int id) {
        for (int known : KNOWN_IDS) {
            if (known == id) {
                return true;
            }
        }
        return false;
    }

    public static int titleRes(int id) {
        switch (id) {
            case 16: return R.string.MyProfile;
            case 21: return R.string.ArchivedChats;
            case 2: return R.string.NewGroup;
            case 3: return R.string.NewSecretChat;
            case 4: return R.string.NewChannel;
            case 6: return R.string.Contacts;
            case 10: return R.string.Calls;
            case 11: return R.string.SavedMessages;
            case 8: return R.string.Settings;
            case 13: return R.string.TelegramFeatures;
            default: return R.string.CgMenuDivider;
        }
    }

    public static int iconRes(int id) {
        switch (id) {
            case 16: return R.drawable.left_status_profile;
            case 21: return R.drawable.msg_archive;
            case 2: return R.drawable.msg_groups;
            case 3: return R.drawable.msg_secret;
            case 4: return R.drawable.msg_channel;
            case 6: return R.drawable.msg_contacts;
            case 10: return R.drawable.msg_calls;
            case 11: return R.drawable.msg_saved;
            case 8: return R.drawable.msg_settings_old;
            case 13: return R.drawable.msg_help;
            default: return R.drawable.msg_cancel;
        }
    }
}
