package org.telegram.messenger;

import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;

import org.telegram.utils.settings.SharedSettings;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Comss DNS (DNS-over-HTTPS) for the in-app browser, mini apps and every other WebView of the app.
 * <p>
 * A tiny proxy listens on 127.0.0.1 and is set as the WebView proxy (androidx.webkit ProxyController).
 * It only resolves the host names through https://dns.comss.one/dns-query and tunnels the bytes:
 * HTTPS stays end-to-end encrypted between the page and the site. If the DoH server does not answer,
 * the system resolver is used, so pages keep working.
 */
public final class CookiegramDns {

    private static final String DOH_URL = "https://dns.comss.one/dns-query";

    private static ServerSocket server;
    private static ExecutorService pool;
    private static int port;

    private static final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    private static class Cached {
        final List<InetAddress> addresses;
        final long expires;

        Cached(List<InetAddress> addresses, long expires) {
            this.addresses = addresses;
            this.expires = expires;
        }
    }

    private CookiegramDns() {
    }

    public static void init() {
        Utilities.globalQueue.postRunnable(CookiegramDns::apply);
    }

    /** Re-reads the setting: starts the proxy and sets the WebView override, or removes it. */
    public static void applyAsync() {
        Utilities.globalQueue.postRunnable(CookiegramDns::apply);
    }

    private static synchronized void apply() {
        try {
            if (SharedSettings.comssDns.get()) {
                ensureServer();
                setOverride();
            } else {
                clearOverride();
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private static void setOverride() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            return;
        }
        ProxyConfig config = new ProxyConfig.Builder()
                .addProxyRule("127.0.0.1:" + port)
                .addBypassRule("localhost")
                .addBypassRule("127.0.0.1")
                .build();
        ProxyController.getInstance().setProxyOverride(config, Runnable::run, () -> {
        });
    }

    private static void clearOverride() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            return;
        }
        ProxyController.getInstance().clearProxyOverride(Runnable::run, () -> {
        });
    }

    // ------------------------------------------------------------------ local proxy

    private static void ensureServer() throws IOException {
        if (server != null && !server.isClosed()) {
            return;
        }
        server = new ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"));
        port = server.getLocalPort();
        pool = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "cookiegram-dns");
            t.setDaemon(true);
            return t;
        });
        final ServerSocket socket = server;
        Thread acceptor = new Thread(() -> {
            while (!socket.isClosed()) {
                try {
                    final Socket client = socket.accept();
                    pool.execute(() -> handle(client));
                } catch (IOException e) {
                    break;
                }
            }
        }, "cookiegram-dns-accept");
        acceptor.setDaemon(true);
        acceptor.start();
    }

    private static void handle(Socket client) {
        Socket upstream = null;
        try {
            client.setTcpNoDelay(true);
            InputStream in = client.getInputStream();
            OutputStream out = client.getOutputStream();
            String head = readHead(in);
            if (head == null) {
                return;
            }
            String[] lines = head.split("\r\n");
            String[] first = lines[0].split(" ");
            if (first.length < 3) {
                return;
            }
            if (first[0].equalsIgnoreCase("CONNECT")) {
                String target = first[1];
                int colon = target.lastIndexOf(':');
                String host = colon > 0 ? target.substring(0, colon) : target;
                int targetPort = colon > 0 ? Integer.parseInt(target.substring(colon + 1)) : 443;
                if (host.startsWith("[") && host.endsWith("]")) {
                    host = host.substring(1, host.length() - 1);
                }
                upstream = connect(host, targetPort);
                out.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1));
                out.flush();
            } else {
                URL url = new URL(first[1]);
                int targetPort = url.getPort() > 0 ? url.getPort() : 80;
                upstream = connect(url.getHost(), targetPort);
                String path = url.getFile();
                if (path == null || path.isEmpty()) {
                    path = "/";
                }
                StringBuilder request = new StringBuilder();
                request.append(first[0]).append(' ').append(path).append(' ').append(first[2]).append("\r\n");
                for (int i = 1; i < lines.length; i++) {
                    String line = lines[i];
                    String lower = line.toLowerCase();
                    if (line.isEmpty() || lower.startsWith("proxy-connection:") || lower.startsWith("connection:")) {
                        continue;
                    }
                    request.append(line).append("\r\n");
                }
                request.append("Connection: close\r\n\r\n");
                upstream.getOutputStream().write(request.toString().getBytes(StandardCharsets.ISO_8859_1));
                upstream.getOutputStream().flush();
            }
            pipe(client, upstream);
        } catch (Throwable ignore) {
            // the page will simply retry / show its own error
        } finally {
            closeQuietly(upstream);
            closeQuietly(client);
        }
    }

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int state = 0;
        while (buffer.size() < 16 * 1024) {
            int b = in.read();
            if (b < 0) {
                return null;
            }
            buffer.write(b);
            if (b == '\r' && (state == 0 || state == 2)) {
                state++;
            } else if (b == '\n' && (state == 1 || state == 3)) {
                state++;
                if (state == 4) {
                    return new String(buffer.toByteArray(), StandardCharsets.ISO_8859_1);
                }
            } else {
                state = 0;
            }
        }
        return null;
    }

    private static void pipe(final Socket a, final Socket b) throws IOException {
        Thread back = new Thread(() -> {
            copy(b, a);
            closeQuietly(a);
            closeQuietly(b);
        }, "cookiegram-dns-pipe");
        back.setDaemon(true);
        back.start();
        copy(a, b);
        closeQuietly(a);
        closeQuietly(b);
    }

    private static void copy(Socket from, Socket to) {
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] buffer = new byte[16 * 1024];
            int n;
            while ((n = in.read(buffer)) >= 0) {
                out.write(buffer, 0, n);
                out.flush();
            }
        } catch (IOException ignore) {
        }
    }

    private static void closeQuietly(Socket socket) {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignore) {
            }
        }
    }

    private static Socket connect(String host, int targetPort) throws IOException {
        IOException last = null;
        for (InetAddress address : resolve(host)) {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(address, targetPort), 8000);
                socket.setTcpNoDelay(true);
                return socket;
            } catch (IOException e) {
                last = e;
                closeQuietly(socket);
            }
        }
        throw last != null ? last : new UnknownHostException(host);
    }

    // ------------------------------------------------------------------ DNS-over-HTTPS

    private static List<InetAddress> resolve(String host) throws IOException {
        if (host.indexOf(':') >= 0 || host.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
            List<InetAddress> literal = new ArrayList<>();
            literal.add(InetAddress.getByName(host));
            return literal;
        }
        final String key = host.toLowerCase();
        Cached cached = cache.get(key);
        if (cached != null && cached.expires > System.currentTimeMillis()) {
            return cached.addresses;
        }
        try {
            final long[] minTtl = {Long.MAX_VALUE};
            List<InetAddress> addresses = dohResolve(host, minTtl);
            if (!addresses.isEmpty()) {
                if (cache.size() > 1000) {
                    cache.clear();
                }
                long ttl = Math.max(30, Math.min(600, minTtl[0] == Long.MAX_VALUE ? 60 : minTtl[0]));
                cache.put(key, new Cached(addresses, System.currentTimeMillis() + ttl * 1000L));
                return addresses;
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        // fallback: the system resolver
        List<InetAddress> system = new ArrayList<>();
        for (InetAddress address : InetAddress.getAllByName(host)) {
            system.add(address);
        }
        return system;
    }

    private static List<InetAddress> dohResolve(final String host, final long[] minTtl) throws Exception {
        Future<List<InetAddress>> v4 = pool.submit(new Callable<List<InetAddress>>() {
            @Override
            public List<InetAddress> call() throws Exception {
                return query(host, 1, minTtl);
            }
        });
        Future<List<InetAddress>> v6 = pool.submit(new Callable<List<InetAddress>>() {
            @Override
            public List<InetAddress> call() throws Exception {
                return query(host, 28, minTtl);
            }
        });
        List<InetAddress> result = new ArrayList<>();
        try {
            result.addAll(v4.get(6, TimeUnit.SECONDS));
        } catch (Exception ignore) {
        }
        try {
            result.addAll(v6.get(6, TimeUnit.SECONDS));
        } catch (Exception ignore) {
        }
        return result;
    }

    private static List<InetAddress> query(String host, int type, long[] minTtl) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(bytes);
        d.writeShort(0);        // id
        d.writeShort(0x0100);   // recursion desired
        d.writeShort(1);        // questions
        d.writeShort(0);
        d.writeShort(0);
        d.writeShort(0);
        for (String label : host.split("\\.")) {
            byte[] raw = label.getBytes(StandardCharsets.US_ASCII);
            d.writeByte(raw.length);
            d.write(raw);
        }
        d.writeByte(0);
        d.writeShort(type);
        d.writeShort(1);        // class IN

        HttpURLConnection connection = (HttpURLConnection) new URL(DOH_URL).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/dns-message");
            connection.setRequestProperty("Accept", "application/dns-message");
            connection.getOutputStream().write(bytes.toByteArray());
            if (connection.getResponseCode() != 200) {
                throw new IOException("DoH status " + connection.getResponseCode());
            }
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[2048];
                int n;
                while ((n = in.read(buffer)) >= 0) {
                    body.write(buffer, 0, n);
                    if (body.size() > 64 * 1024) {
                        throw new IOException("DoH answer is too big");
                    }
                }
            }
            return parse(body.toByteArray(), minTtl);
        } finally {
            connection.disconnect();
        }
    }

    private static List<InetAddress> parse(byte[] r, long[] minTtl) throws IOException {
        List<InetAddress> result = new ArrayList<>();
        if (r.length < 12 || (r[3] & 0x0f) != 0) {
            return result;
        }
        final int questions = u16(r, 4);
        final int answers = u16(r, 6);
        int pos = 12;
        for (int i = 0; i < questions; i++) {
            pos = skipName(r, pos) + 4;
        }
        for (int i = 0; i < answers && pos + 10 <= r.length; i++) {
            pos = skipName(r, pos);
            final int type = u16(r, pos);
            final long ttl = ((long) u16(r, pos + 4) << 16) | u16(r, pos + 6);
            final int length = u16(r, pos + 8);
            pos += 10;
            if (pos + length > r.length) {
                break;
            }
            if ((type == 1 && length == 4) || (type == 28 && length == 16)) {
                byte[] raw = new byte[length];
                System.arraycopy(r, pos, raw, 0, length);
                result.add(InetAddress.getByAddress(raw));
                synchronized (minTtl) {
                    minTtl[0] = Math.min(minTtl[0], ttl);
                }
            }
            pos += length;
        }
        return result;
    }

    private static int u16(byte[] r, int pos) {
        return ((r[pos] & 0xff) << 8) | (r[pos + 1] & 0xff);
    }

    private static int skipName(byte[] r, int pos) {
        while (pos < r.length) {
            final int length = r[pos] & 0xff;
            if (length == 0) {
                return pos + 1;
            }
            if ((length & 0xc0) == 0xc0) {
                return pos + 2;
            }
            pos += length + 1;
        }
        return pos;
    }
}
