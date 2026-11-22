package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.LaunchActivity;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Update checker. Reads upd.json from the repository:
 * <pre>{ "version": "13.1.2", "link": "https://t.me/cookiegramofficial/123", "changelog": "optional text" }</pre>
 * If "version" is greater than the installed one and "link" is set, a banner is shown;
 * the APK is downloaded from the linked Telegram post through the normal Telegram file loader.
 */
public class CookiegramUpdater {

    public static final int STATE_IDLE = 0, STATE_RESOLVING = 1, STATE_DOWNLOADING = 2, STATE_READY = 3, STATE_ERROR = 4;

    public static class Update {
        public final String version;
        public final String link;
        public final String text;

        Update(String version, String link, String text) {
            this.version = version;
            this.link = link;
            this.text = text;
        }
    }

    private static final String SOURCE_URL = "https://raw.githubusercontent.com/IGBerko/cookiegram/master/upd.json";
    private static final String PREFS = "cookiegram_update";
    private static final int MAX_BYTES = 64 * 1024;

    private static final Pattern PRIVATE_POST = Pattern.compile("(?:https?://)?(?:t|telegram)\\.me/c/(\\d+)/(\\d+)");
    private static final Pattern PUBLIC_POST = Pattern.compile("(?:https?://)?(?:t|telegram)\\.me/([A-Za-z0-9_]{4,})/(\\d+)");

    private static volatile Update pending;
    private static volatile int state = STATE_IDLE;
    private static volatile float progress;
    private static volatile long lastCheck;

    private static File readyFile;
    private static TLRPC.Document document;
    private static String downloadFileName;
    private static int downloadAccount;

    public static Update getPending() {
        return pending;
    }

    public static int getState() {
        return state;
    }

    public static float getProgress() {
        return progress;
    }

    public static void init() {
        Utilities.globalQueue.postRunnable(() -> {
            SharedPreferences prefs = prefs();
            String cached = prefs.getString("json", null);
            if (cached != null) {
                evaluate(cached);
            }
            lastCheck = System.currentTimeMillis();
            refresh(prefs);
        });
    }

    public static void refreshIfStale(long minIntervalMs) {
        long now = System.currentTimeMillis();
        if (now - lastCheck < minIntervalMs) {
            return;
        }
        lastCheck = now;
        Utilities.globalQueue.postRunnable(() -> refresh(prefs()));
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static void refresh(SharedPreferences prefs) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(SOURCE_URL).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            String etag = prefs.getString("etag", null);
            if (etag != null) {
                c.setRequestProperty("If-None-Match", etag);
            }
            int code = c.getResponseCode();
            if (code != 200) {
                return; // 304: nothing changed, the cached json is already evaluated
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_BYTES) {
                        return;
                    }
                }
            }
            String json = out.toString("UTF-8");
            prefs.edit().putString("json", json).putString("etag", c.getHeaderField("ETag")).apply();
            evaluate(json);
        } catch (Throwable e) {
            FileLog.e(e);
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }

    private static void evaluate(String json) {
        Update next = null;
        try {
            JSONObject o = new JSONObject(json);
            String version = o.optString("version", "").trim();
            String link = o.optString("link", "").trim();
            String text = o.optString("changelog", "").trim();
            String dismissed = prefs().getString("dismissed", "");
            if (!version.isEmpty() && !link.isEmpty() && isNewer(version, CookiegramVersion.NAME) && !version.equals(dismissed)) {
                next = new Update(version, link, text);
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        final Update previous = pending;
        pending = next;
        final boolean changed = (previous == null) != (next == null) || (previous != null && !previous.version.equals(next.version));
        if (changed) {
            AndroidUtilities.runOnUIThread(() -> {
                if (pending == null || (pending != previous && state != STATE_IDLE)) {
                    resetDownload();
                }
                notifyChanged();
            });
        }
    }

    /** true if {@code remote} is a higher dotted version than {@code local}: 13.1.2 > 13.1.1, 1.3 > 1.2 */
    public static boolean isNewer(String remote, String local) {
        int[] r = parseVersion(remote);
        int[] l = parseVersion(local);
        for (int i = 0; i < Math.max(r.length, l.length); i++) {
            int a = i < r.length ? r[i] : 0;
            int b = i < l.length ? l[i] : 0;
            if (a != b) {
                return a > b;
            }
        }
        return false;
    }

    private static int[] parseVersion(String version) {
        String[] parts = version == null ? new String[0] : version.trim().split("[^0-9]+");
        int count = 0;
        int[] result = new int[parts.length];
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            try {
                result[count++] = Integer.parseInt(part);
            } catch (NumberFormatException e) {
                result[count++] = 0;
            }
        }
        int[] trimmed = new int[count];
        System.arraycopy(result, 0, trimmed, 0, count);
        return trimmed;
    }

    public static void dismiss() {
        Update update = pending;
        if (update == null) {
            return;
        }
        prefs().edit().putString("dismissed", update.version).apply();
        pending = null;
        resetDownload();
        notifyChanged();
    }

    // ---------------------------------------------------------------- download

    /** Starts the download (or installs, if already downloaded). Call on the UI thread. */
    public static void startDownload() {
        final Update update = pending;
        if (update == null || state == STATE_RESOLVING || state == STATE_DOWNLOADING) {
            return;
        }
        if (state == STATE_READY && readyFile != null && readyFile.exists()) {
            install();
            return;
        }
        final int account = UserConfig.selectedAccount;
        if (!UserConfig.getInstance(account).isClientActivated()) {
            setState(STATE_ERROR, 0f);
            return;
        }
        Matcher m = PRIVATE_POST.matcher(update.link);
        if (m.find()) {
            fetchPost(account, Long.parseLong(m.group(1)), Integer.parseInt(m.group(2)));
            return;
        }
        m = PUBLIC_POST.matcher(update.link);
        if (!m.find()) {
            setState(STATE_ERROR, 0f);
            return;
        }
        final String username = m.group(1);
        final int messageId = Integer.parseInt(m.group(2));
        setState(STATE_RESOLVING, 0f);
        MessagesController.getInstance(account).getUserNameResolver().resolve(username, peerId -> AndroidUtilities.runOnUIThread(() -> {
            if (peerId == null || peerId == Long.MAX_VALUE || peerId >= 0) {
                setState(STATE_ERROR, 0f);
                return;
            }
            fetchPost(account, -peerId, messageId);
        }));
    }

    private static void fetchPost(final int account, long channelId, final int messageId) {
        setState(STATE_RESOLVING, 0f);
        TLRPC.InputChannel inputChannel = MessagesController.getInstance(account).getInputChannel(channelId);
        if (inputChannel == null) {
            setState(STATE_ERROR, 0f);
            return;
        }
        TLRPC.TL_channels_getMessages req = new TLRPC.TL_channels_getMessages();
        req.channel = inputChannel;
        req.id.add(messageId);
        ConnectionsManager.getInstance(account).sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.messages_Messages) {
                TLRPC.messages_Messages res = (TLRPC.messages_Messages) response;
                MessagesController.getInstance(account).putUsers(res.users, false);
                MessagesController.getInstance(account).putChats(res.chats, false);
                for (int i = 0; i < res.messages.size(); i++) {
                    TLRPC.Message message = res.messages.get(i);
                    if (message.id != messageId) {
                        continue;
                    }
                    MessageObject messageObject = new MessageObject(account, message, false, true);
                    TLRPC.Document doc = messageObject.getDocument();
                    if (doc != null) {
                        download(account, messageObject, doc);
                        return;
                    }
                }
            }
            setState(STATE_ERROR, 0f);
        }));
    }

    private static void download(int account, MessageObject messageObject, TLRPC.Document doc) {
        downloadAccount = account;
        document = doc;
        downloadFileName = FileLoader.getAttachFileName(doc);
        FileLoader fileLoader = FileLoader.getInstance(account);
        File file = fileLoader.getPathToAttach(doc, true);
        if (file != null && file.exists() && file.length() > 0 && file.length() >= doc.size) {
            readyFile = file;
            setState(STATE_READY, 1f);
            install();
            return;
        }
        NotificationCenter nc = NotificationCenter.getInstance(account);
        nc.addObserver(downloadDelegate, NotificationCenter.fileLoadProgressChanged);
        nc.addObserver(downloadDelegate, NotificationCenter.fileLoaded);
        nc.addObserver(downloadDelegate, NotificationCenter.fileLoadFailed);
        setState(STATE_DOWNLOADING, 0f);
        fileLoader.loadFile(doc, messageObject, FileLoader.PRIORITY_NORMAL, 0);
    }

    private static final NotificationCenter.NotificationCenterDelegate downloadDelegate = (id, account, args) -> {
        if (document == null || downloadFileName == null || args.length == 0 || !downloadFileName.equals(args[0])) {
            return;
        }
        if (id == NotificationCenter.fileLoadProgressChanged) {
            Long loaded = (Long) args[1];
            Long total = (Long) args[2];
            if (loaded != null && total != null && total > 0) {
                setState(STATE_DOWNLOADING, Math.min(1f, loaded / (float) total));
            }
        } else if (id == NotificationCenter.fileLoaded) {
            removeObservers();
            readyFile = FileLoader.getInstance(downloadAccount).getPathToAttach(document, true);
            setState(STATE_READY, 1f);
            install();
        } else if (id == NotificationCenter.fileLoadFailed) {
            removeObservers();
            setState(STATE_ERROR, 0f);
        }
    };

    private static void removeObservers() {
        NotificationCenter nc = NotificationCenter.getInstance(downloadAccount);
        nc.removeObserver(downloadDelegate, NotificationCenter.fileLoadProgressChanged);
        nc.removeObserver(downloadDelegate, NotificationCenter.fileLoaded);
        nc.removeObserver(downloadDelegate, NotificationCenter.fileLoadFailed);
    }

    public static void install() {
        Activity activity = LaunchActivity.instance;
        if (activity == null || readyFile == null || !readyFile.exists()) {
            return;
        }
        String mime = document != null && document.mime_type != null ? document.mime_type : "application/vnd.android.package-archive";
        AndroidUtilities.openForView(readyFile, downloadFileName, mime, activity, null, false);
    }

    private static void resetDownload() {
        removeObservers();
        state = STATE_IDLE;
        progress = 0f;
        readyFile = null;
        document = null;
        downloadFileName = null;
    }

    private static void setState(int newState, float newProgress) {
        state = newState;
        progress = newProgress;
        notifyChanged();
    }

    private static void notifyChanged() {
        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.cookiegramUpdateChanged));
    }
}
