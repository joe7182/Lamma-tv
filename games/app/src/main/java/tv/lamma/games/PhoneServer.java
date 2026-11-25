package tv.lamma.games;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import tv.lamma.core.GameRoom;

/**
 * The tiny web server a phone talks to while its owner plays: it serves one page and a handful of JSON
 * calls about one {@link GameRoom}. It runs only while the games screen is open, listens on the home
 * network, and refuses anyone who does not carry the four-digit code from the TV or a token it issued.
 *
 * <pre>
 * GET  /                      the phone page
 * POST /join   code, name     -> {"token": "..."}
 * GET  /state  t, v           waits up to 25 s for a change after version v, then the player's view
 * POST /play   t, id, side    side 0 left, 1 right
 * POST /draw   t
 * POST /act    t, a, i        Mheibes: a = hide, open or take, i = the hand; the wheel: a = spin
 * </pre>
 */
final class PhoneServer {

    static final int PORT = 8765;
    private static final int MAX_BODY = 2048;
    private static final long POLL_MILLIS = 25_000L;

    private final GameRoom room;
    private final byte[] page;
    private final ExecutorService workers = Executors.newCachedThreadPool();
    private ServerSocket socket;
    private volatile boolean running;

    PhoneServer(GameRoom room, byte[] page) {
        this.room = room;
        this.page = page;
    }

    void start() throws IOException {
        socket = new ServerSocket(PORT);
        running = true;
        workers.execute(() -> {
            while (running) {
                try {
                    Socket client = socket.accept();
                    workers.execute(() -> serve(client));
                } catch (IOException e) {
                    if (running) continue;
                }
            }
        });
    }

    void stop() {
        running = false;
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {
        }
        workers.shutdownNow();
    }

    /** This TV's address on the home network, or null when it has none (no Wi-Fi or cable). */
    static String localAddress() {
        try {
            String fallback = null;
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || a.isLoopbackAddress()) continue;
                    if (a.isSiteLocalAddress()) return a.getHostAddress();
                    if (fallback == null) fallback = a.getHostAddress();
                }
            }
            return fallback;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private void serve(Socket client) {
        try (Socket s = client) {
            s.setSoTimeout(40_000);
            InputStream in = s.getInputStream();
            String head = readHead(in);
            if (head == null) return;
            String[] lines = head.split("\r\n");
            String[] request = lines[0].split(" ");
            if (request.length < 2) return;
            String method = request[0], target = request[1];
            int length = 0;
            for (String line : lines) {
                if (line.regionMatches(true, 0, "content-length:", 0, 15)) {
                    try {
                        length = Integer.parseInt(line.substring(15).trim());
                    } catch (NumberFormatException e) {
                        length = -1;
                    }
                }
            }
            if (length < 0 || length > MAX_BODY) {
                reply(s, 413, "text/plain", "too large".getBytes(StandardCharsets.UTF_8));
                return;
            }
            byte[] body = new byte[length];
            int read = 0;
            while (read < length) {
                int n = in.read(body, read, length - read);
                if (n < 0) return;
                read += n;
            }
            int q = target.indexOf('?');
            String path = q < 0 ? target : target.substring(0, q);
            Map<String, String> params = new HashMap<>();
            if (q >= 0) parse(target.substring(q + 1), params);
            if ("POST".equals(method)) parse(new String(body, StandardCharsets.UTF_8), params);
            route(s, method, path, params);
        } catch (IOException | RuntimeException ignored) {
            // A phone that went to sleep mid-request; it asks again when it wakes.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void route(Socket s, String method, String path, Map<String, String> p)
            throws IOException, InterruptedException {
        boolean post = "POST".equals(method);
        if (!post && ("/".equals(path) || "/index.html".equals(path))) {
            reply(s, 200, "text/html; charset=utf-8", page);
        } else if (post && "/join".equals(path)) {
            GameRoom.Player player = room.join(p.get("code"), p.get("name"));
            json(s, player == null ? "{\"ok\":false}" : "{\"ok\":true,\"token\":\"" + player.token + "\"}");
        } else if (!post && "/state".equals(path)) {
            long known = number(p.get("v"), 0);
            if (room.find(p.get("t")) != null) room.awaitChange(known, POLL_MILLIS);
            json(s, room.phoneJson(p.get("t")));
        } else if (post && "/play".equals(path)) {
            boolean ok = room.play(p.get("t"), (int) number(p.get("id"), -1), (int) number(p.get("side"), 0));
            json(s, "{\"ok\":" + ok + "}");
        } else if (post && "/draw".equals(path)) {
            json(s, "{\"ok\":" + room.draw(p.get("t")) + "}");
        } else if (post && "/act".equals(path)) {
            json(s, "{\"ok\":" + room.act(p.get("t"), p.get("a"), (int) number(p.get("i"), -1)) + "}");
        } else {
            reply(s, 404, "text/plain", "not found".getBytes(StandardCharsets.UTF_8));
        }
    }

    private static long number(String text, long fallback) {
        try {
            return text == null ? fallback : Long.parseLong(text);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void parse(String query, Map<String, String> into) throws IOException {
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            into.put(URLDecoder.decode(pair.substring(0, eq), "UTF-8"),
                    URLDecoder.decode(pair.substring(eq + 1), "UTF-8"));
        }
    }

    /** The request line and headers, up to the blank line; null when the phone hung up or sent too much. */
    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int state = 0;
        while (out.size() < 8192) {
            int b = in.read();
            if (b < 0) return null;
            out.write(b);
            if (b == '\r' && (state == 0 || state == 2)) state++;
            else if (b == '\n' && (state == 1 || state == 3)) state++;
            else state = 0;
            if (state == 4) return new String(out.toByteArray(), StandardCharsets.ISO_8859_1);
        }
        return null;
    }

    private static void json(Socket s, String body) throws IOException {
        reply(s, 200, "application/json; charset=utf-8", body.getBytes(StandardCharsets.UTF_8));
    }

    private static void reply(Socket s, int status, String type, byte[] body) throws IOException {
        OutputStream out = s.getOutputStream();
        out.write(("HTTP/1.1 " + status + " OK\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length
                + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        out.flush();
    }
}
