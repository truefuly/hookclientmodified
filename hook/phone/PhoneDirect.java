package hook.phone;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A direct line between the two PCs of a call (UDP, NAT hole punching). Once it stands, every sound and picture frame
 * goes straight from PC to PC - the server only rings, answers and hangs up. That keeps the server free and allows
 * FaceTime pictures in full resolution. Every packet is still sealed with the call key (only the two phones can read
 * or forge it). Without a direct line (strict firewalls) the call falls back to the server with a small picture.
 */
final class PhoneDirect {
    private static final byte MAGIC = 'H', WHOLE = 1, PART = 2;
    private static final int CHUNK = 1150;
    /** Public STUN servers: they only tell this PC which address the internet sees (no call data goes there). */
    private static final String[][] STUN = {{"stun.cloudflare.com", "3478"}, {"stun.l.google.com", "19302"}};

    private static volatile DatagramSocket socket;
    private static volatile PhoneCrypto.Frames frames;
    private static volatile InetSocketAddress peerAddr;
    private static volatile long lastHeard;
    private static final List<InetSocketAddress> mine = Collections.synchronizedList(new ArrayList<>());
    private static final List<InetSocketAddress> theirs = Collections.synchronizedList(new ArrayList<>());
    private static int msgId;

    private PhoneDirect() {
    }

    /** True while the direct line works (pictures are sent in full resolution then). */
    static boolean direct() {
        return peerAddr != null && System.currentTimeMillis() - lastHeard < 6000L;
    }

    /** The call went live: open the line, find this PC's addresses and tell the other phone (sealed). */
    static synchronized void start(PhoneCrypto.Frames fr) {
        stop();
        frames = fr;
        peerAddr = null;
        lastHeard = 0;
        mine.clear();
        theirs.clear();
        try {
            DatagramSocket s = new DatagramSocket(new InetSocketAddress(0));
            s.setReceiveBufferSize(4 << 20);
            s.setSendBufferSize(4 << 20);
            s.setSoTimeout(250);
            socket = s;
            Thread rx = new Thread(() -> receive(s), "Hook Phone direct");
            rx.setDaemon(true);
            rx.start();
            Thread setup = new Thread(() -> setup(s, fr), "Hook Phone direct setup");
            setup.setDaemon(true);
            setup.start();
        } catch (Exception e) {
            socket = null;
        }
    }

    static synchronized void stop() {
        DatagramSocket s = socket;
        socket = null;
        frames = null;
        peerAddr = null;
        if (s != null) s.close();
    }

    private static void setup(DatagramSocket s, PhoneCrypto.Frames fr) {
        try {
            int port = s.getLocalPort();
            // addresses in the home network (two PCs at the same router reach each other here)
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLinkLocalAddress()) mine.add(new InetSocketAddress(a, port));
                }
            }
            // the address the internet sees
            for (String[] st : STUN) {
                try {
                    InetAddress host = InetAddress.getByName(st[0]);
                    byte[] req = new byte[20];
                    ByteBuffer.wrap(req).putShort((short) 1).putShort((short) 0).putInt(0x2112A442);
                    for (int i = 8; i < 20; i++) req[i] = (byte) PhoneCrypto.RNG.nextInt(256);
                    s.send(new DatagramPacket(req, req.length, host, Integer.parseInt(st[1])));
                } catch (Exception ignored) {
                }
            }
            Thread.sleep(800L);
            announce(fr);
            // punch: knock on every address of the other side until one answers
            for (int i = 0; i < 120 && socket == s; i++) {
                if (direct()) {
                    if (i % 20 == 0) ping(s, peerAddr, (byte) 4);
                } else {
                    synchronized (theirs) {
                        for (InetSocketAddress a : theirs) ping(s, a, (byte) 4);
                    }
                    if (i == 30 || i == 70) announce(fr); // the other side may have missed it
                }
                Thread.sleep(direct() ? 1000L : 100L);
            }
            // keep the line open (routers forget quiet UDP after ~30 s)
            while (socket == s) {
                if (peerAddr != null) ping(s, peerAddr, (byte) 4);
                Thread.sleep(2000L);
            }
        } catch (Exception ignored) {
        }
    }

    private static void announce(PhoneCrypto.Frames fr) {
        try {
            JsonObject o = new JsonObject();
            JsonArray c = new JsonArray();
            synchronized (mine) {
                for (InetSocketAddress a : mine) c.add(a.getAddress().getHostAddress() + ":" + a.getPort());
            }
            o.add("c", c);
            byte[] sealed = fr.seal((byte) 3, o.toString().getBytes(StandardCharsets.UTF_8));
            PhoneCall.sendDirectInfo(Base64.getEncoder().encodeToString(sealed));
        } catch (Exception ignored) {
        }
    }

    /** The other phone's addresses arrived (over the server, sealed). */
    static void info(String b64) {
        PhoneCrypto.Frames fr = frames;
        if (fr == null) return;
        try {
            byte[] plain = fr.open(Base64.getDecoder().decode(b64));
            if (plain == null || plain[0] != 3) return;
            JsonObject o = JsonParser.parseString(new String(plain, 1, plain.length - 1, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : o.getAsJsonArray("c")) {
                String v = e.getAsString();
                int colon = v.lastIndexOf(':');
                InetSocketAddress a = new InetSocketAddress(InetAddress.getByName(v.substring(0, colon)), Integer.parseInt(v.substring(colon + 1)));
                if (!theirs.contains(a) && theirs.size() < 16) theirs.add(a);
            }
        } catch (Exception ignored) {
        }
    }

    private static void ping(DatagramSocket s, InetSocketAddress to, byte type) {
        PhoneCrypto.Frames fr = frames;
        if (fr == null || to == null) return;
        try {
            byte[] sealed = fr.seal(type, new byte[]{1});
            sendRaw(s, to, sealed);
        } catch (Exception ignored) {
        }
    }

    /** Sends one sealed call frame: straight to the other PC when the line stands, else over the server. */
    static void send(byte[] sealed) {
        DatagramSocket s = socket;
        InetSocketAddress to = peerAddr;
        if (s != null && to != null && direct()) {
            try {
                sendRaw(s, to, sealed);
                return;
            } catch (Exception ignored) {
            }
        }
        PhoneNet.sendFrame(sealed);
    }

    private static void sendRaw(DatagramSocket s, InetSocketAddress to, byte[] data) throws Exception {
        if (data.length <= CHUNK) {
            byte[] p = new byte[2 + data.length];
            p[0] = MAGIC;
            p[1] = WHOLE;
            System.arraycopy(data, 0, p, 2, data.length);
            s.send(new DatagramPacket(p, p.length, to));
            return;
        }
        int id;
        synchronized (PhoneDirect.class) {
            id = ++msgId;
        }
        int count = (data.length + CHUNK - 1) / CHUNK;
        for (int i = 0; i < count; i++) {
            int off = i * CHUNK, len = Math.min(CHUNK, data.length - off);
            ByteBuffer b = ByteBuffer.allocate(10 + len);
            b.put(MAGIC).put(PART).putInt(id).putShort((short) i).putShort((short) count).put(data, off, len);
            s.send(new DatagramPacket(b.array(), b.position(), to));
        }
    }

    // ------------------------------------------------------------------ receiving

    private static final class Parts {
        final byte[][] parts;
        int got;
        final long at = System.currentTimeMillis();

        Parts(int n) {
            this.parts = new byte[n][];
        }
    }

    private static void receive(DatagramSocket s) {
        byte[] buf = new byte[2048];
        Map<Long, Parts> open = new LinkedHashMap<>();
        while (socket == s) {
            DatagramPacket p = new DatagramPacket(buf, buf.length);
            try {
                s.receive(p);
            } catch (SocketTimeoutException t) {
                continue;
            } catch (Exception e) {
                return;
            }
            int n = p.getLength();
            InetSocketAddress from = (InetSocketAddress) p.getSocketAddress();
            if (n >= 20 && buf[0] == 1 && buf[1] == 1 && ByteBuffer.wrap(buf, 4, 4).getInt() == 0x2112A442) {
                stun(buf, n, s.getLocalPort());
                continue;
            }
            if (n < 3 || buf[0] != MAGIC) continue;
            byte[] whole = null;
            if (buf[1] == WHOLE) {
                whole = java.util.Arrays.copyOfRange(buf, 2, n);
            } else if (buf[1] == PART && n > 10) {
                ByteBuffer b = ByteBuffer.wrap(buf, 2, n - 2);
                int id = b.getInt();
                int idx = b.getShort() & 0xFFFF, count = b.getShort() & 0xFFFF;
                if (count == 0 || count > 4000 || idx >= count) continue;
                long key = ((long) from.hashCode() << 32) ^ (id & 0xFFFFFFFFL);
                Parts ps = open.get(key);
                if (ps == null) {
                    // a picture that never completes is dropped (real time: a newer one follows)
                    long now = System.currentTimeMillis();
                    open.values().removeIf(x -> now - x.at > 1500L);
                    if (open.size() > 24) open.remove(open.keySet().iterator().next());
                    ps = new Parts(count);
                    open.put(key, ps);
                }
                if (ps.parts.length != count || ps.parts[idx] != null) continue;
                ps.parts[idx] = java.util.Arrays.copyOfRange(buf, 10, n);
                if (++ps.got < count) continue;
                open.remove(key);
                int total = 0;
                for (byte[] x : ps.parts) total += x.length;
                whole = new byte[total];
                int off = 0;
                for (byte[] x : ps.parts) {
                    System.arraycopy(x, 0, whole, off, x.length);
                    off += x.length;
                }
            }
            if (whole == null || whole.length < 9) continue;
            byte type = whole[0];
            if (type == 4 || type == 5) {
                PhoneCrypto.Frames fr = frames;
                byte[] plain = fr == null ? null : fr.open(whole);
                if (plain == null) continue; // not from the other phone
                peerAddr = from;
                lastHeard = System.currentTimeMillis();
                if (type == 4) ping(s, from, (byte) 5);
                continue;
            }
            if (from.equals(peerAddr)) lastHeard = System.currentTimeMillis();
            PhoneCall.frame(whole);
        }
    }

    /** A STUN answer: the address the internet sees for this PC. */
    private static void stun(byte[] buf, int n, int localPort) {
        int i = 20;
        while (i + 4 <= n) {
            int type = ((buf[i] & 0xFF) << 8) | (buf[i + 1] & 0xFF), len = ((buf[i + 2] & 0xFF) << 8) | (buf[i + 3] & 0xFF);
            if ((type == 0x0020 || type == 0x0001) && len >= 8 && buf[i + 5] == 1) {
                int port = ((buf[i + 6] & 0xFF) << 8) | (buf[i + 7] & 0xFF);
                byte[] ip = java.util.Arrays.copyOfRange(buf, i + 8, i + 12);
                if (type == 0x0020) {
                    port ^= 0x2112;
                    byte[] cookie = {0x21, 0x12, (byte) 0xA4, 0x42};
                    for (int k = 0; k < 4; k++) ip[k] ^= cookie[k];
                }
                try {
                    InetSocketAddress a = new InetSocketAddress(InetAddress.getByAddress(ip), port);
                    if (!mine.contains(a)) mine.add(a);
                } catch (Exception ignored) {
                }
                return;
            }
            i += 4 + ((len + 3) & ~3);
        }
    }

    /** Test only: what the line looks like. */
    static String describe() {
        return "direct=" + direct() + " peer=" + peerAddr + " mine=" + mine.size() + " theirs=" + theirs.size();
    }
}
