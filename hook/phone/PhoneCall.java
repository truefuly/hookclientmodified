package hook.phone;

import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import javax.imageio.ImageIO;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import net.minecraft.class_310;

/**
 * Voice and FaceTime calls between friends. Signalling goes over the relay's live socket, every audio / video frame is
 * sealed with a per-call AES-256-GCM key that only the two phones can derive. Audio: 16 kHz mono, mu-law, 40 ms
 * frames. Video ("World cam"): a small JPEG of your game view a few times per second; otherwise the other side sees
 * your skin's face, lip-synced to your voice.
 */
public final class PhoneCall {
    public enum State { IDLE, OUTGOING, INCOMING, LIVE, ENDED }

    static volatile State state = State.IDLE;
    static volatile String peer, callId, endReason = "";
    static volatile boolean video, caller, muted, remoteMuted, worldCam, remoteWorldCam, speaker = true;
    static volatile long startedAt, stateAt, liveAt;
    static volatile float myLevel, peerLevel;
    static volatile BufferedImage remoteFrame;
    static volatile long remoteFrameAt;
    private static volatile byte[] salt;
    private static volatile PhoneCrypto.Frames frames;
    private static Thread micThread;
    private static volatile SourceDataLine out;
    private static long nextCapture;
    static volatile String micProblem;

    private static final AudioFormat FORMAT = new AudioFormat(16000f, 16, 1, true, false);

    private PhoneCall() {
    }

    public static boolean busy() {
        State s = state;
        return s == State.OUTGOING || s == State.INCOMING || s == State.LIVE;
    }

    static int seconds() {
        return state == State.LIVE ? (int) ((System.currentTimeMillis() - liveAt) / 1000L) : 0;
    }

    private static void set(State s) {
        state = s;
        stateAt = System.currentTimeMillis();
    }

    // ------------------------------------------------------------------ user actions

    /** Starts a call. Returns a problem text or null. */
    public static String call(String uuid, boolean withVideo) {
        if (busy()) return "You are already in a call";
        if (!PhoneNet.socketReady()) return "Not connected";
        PhoneNet.Friend f = PhoneNet.friend(uuid);
        if (f == null) return "Not your friend";
        byte[] id = new byte[16];
        PhoneCrypto.RNG.nextBytes(id);
        StringBuilder hex = new StringBuilder();
        for (byte b : id) hex.append(String.format("%02x", b));
        byte[] s = new byte[16];
        PhoneCrypto.RNG.nextBytes(s);
        peer = uuid;
        callId = hex.toString();
        salt = s;
        video = withVideo;
        caller = true;
        muted = false;
        worldCam = false;
        remoteWorldCam = false;
        remoteFrame = null;
        startedAt = System.currentTimeMillis();
        set(State.OUTGOING);
        JsonObject m = new JsonObject();
        m.addProperty("t", "ring");
        m.addProperty("to", uuid);
        m.addProperty("callId", callId);
        m.addProperty("video", withVideo);
        m.addProperty("salt", Base64.getEncoder().encodeToString(s));
        PhoneNet.sendJson(m);
        PhoneSounds.ringback();
        return null;
    }

    public static void accept() {
        if (state != State.INCOMING) return;
        JsonObject m = new JsonObject();
        m.addProperty("t", "answer");
        m.addProperty("callId", callId);
        PhoneNet.sendJson(m);
        goLive();
    }

    public static void decline() {
        if (state == State.INCOMING) {
            JsonObject m = new JsonObject();
            m.addProperty("t", "decline");
            m.addProperty("callId", callId);
            PhoneNet.sendJson(m);
            finish("Declined", true, false);
        }
    }

    public static void hangUp() {
        if (!busy()) return;
        if (state == State.INCOMING) {
            decline();
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("t", "end");
        m.addProperty("callId", callId);
        PhoneNet.sendJson(m);
        boolean unanswered = state == State.OUTGOING;
        finish(unanswered ? "Cancelled" : "Call ended", false, unanswered);
    }

    public static void toggleMute() {
        muted = !muted;
        sendState();
    }

    public static void toggleWorldCam() {
        worldCam = !worldCam;
        sendState();
    }

    /** This phone's sealed network addresses for the direct line, passed on by the server. */
    static void sendDirectInfo(String sealed) {
        if (state != State.LIVE) return;
        JsonObject m = new JsonObject();
        m.addProperty("t", "p2p");
        m.addProperty("callId", callId);
        m.addProperty("d", sealed);
        PhoneNet.sendJson(m);
    }

    private static void sendState() {
        if (state != State.LIVE) return;
        JsonObject m = new JsonObject();
        m.addProperty("t", "state");
        m.addProperty("callId", callId);
        m.addProperty("mic", !muted);
        m.addProperty("video", worldCam);
        PhoneNet.sendJson(m);
    }

    // ------------------------------------------------------------------ signalling from the relay

    static void signal(String t, JsonObject m) {
        String id = m.has("callId") ? m.get("callId").getAsString() : "";
        switch (t) {
            case "ring" -> {
                String from = m.get("from").getAsString();
                if (busy() || PhoneNet.friend(from) == null || PhoneData.get().settings.dnd) {
                    JsonObject no = new JsonObject();
                    no.addProperty("t", "decline");
                    no.addProperty("callId", id);
                    PhoneNet.sendJson(no);
                    if (PhoneData.get().settings.dnd && !busy()) logMissed(from, m.get("video").getAsBoolean());
                    return;
                }
                try {
                    salt = Base64.getDecoder().decode(m.get("salt").getAsString());
                } catch (Exception e) {
                    return;
                }
                peer = from;
                callId = id;
                video = m.get("video").getAsBoolean();
                caller = false;
                muted = false;
                worldCam = false;
                remoteWorldCam = false;
                remoteFrame = null;
                startedAt = System.currentTimeMillis();
                set(State.INCOMING);
                PhoneSounds.ring();
            }
            case "answer" -> {
                if (state == State.OUTGOING && id.equals(callId)) goLive();
            }
            case "end" -> {
                if (!id.equals(callId) || !busy()) return;
                String why = m.has("why") ? m.get("why").getAsString() : "ended";
                boolean wasIncoming = state == State.INCOMING, wasOutgoing = state == State.OUTGOING;
                String text = switch (why) {
                    case "declined" -> "Busy";
                    case "no answer" -> "No answer";
                    case "unavailable" -> "Not available";
                    case "missed" -> "Missed call";
                    default -> "Call ended";
                };
                if (wasOutgoing && (why.equals("no answer") || why.equals("unavailable"))) PhoneNet.sendMissed(peer);
                finish(text, wasIncoming, wasOutgoing);
            }
            case "p2p" -> {
                if (id.equals(callId) && state == State.LIVE && m.has("d")) PhoneDirect.info(m.get("d").getAsString());
            }
            case "state" -> {
                if (!id.equals(callId)) return;
                remoteMuted = m.has("mic") && !m.get("mic").getAsBoolean();
                remoteWorldCam = m.has("video") && m.get("video").getAsBoolean();
                if (!remoteWorldCam) remoteFrame = null;
            }
            default -> {
            }
        }
    }

    static void socketLost() {
        if (busy()) finish("Connection lost", state == State.INCOMING, state == State.OUTGOING);
    }

    private static void goLive() {
        try {
            PhoneNet.Friend f = PhoneNet.friend(peer);
            if (f == null) throw new IllegalStateException();
            byte[] key = PhoneCrypto.callKey(PhoneNet.identity().getPrivate(), f.pub(), PhoneNet.meUuid, peer, callId, salt);
            frames = new PhoneCrypto.Frames(key, caller);
        } catch (Exception e) {
            hangUp();
            return;
        }
        PhoneSounds.stopRing();
        liveAt = System.currentTimeMillis();
        set(State.LIVE);
        PhoneDirect.start(frames); // sound and picture go straight PC to PC once the line stands
        startAudio();
        sendState();
    }

    private static void finish(String reason, boolean incoming, boolean outgoingUnanswered) {
        State was = state;
        String who = peer;
        endReason = reason;
        int secs = seconds();
        set(State.ENDED);
        PhoneSounds.stopRing();
        stopAudio();
        PhoneDirect.stop();
        frames = null;
        remoteFrame = null;
        if (who != null) {
            PhoneData.Call c = new PhoneData.Call();
            c.uuid = who;
            c.name = PhoneData.get().name(who);
            c.at = startedAt;
            c.outgoing = caller;
            c.video = video;
            c.secs = secs;
            c.missed = was == State.INCOMING && !reason.equals("Declined");
            PhoneData.get().logCall(c);
            if (c.missed) {
                PhoneNet.banners.add(new PhoneNet.Banner(who, c.name, video ? "Missed FaceTime" : "Missed call", "missed", System.currentTimeMillis()));
            }
        }
        if (was != State.IDLE) PhoneSounds.hangup();
    }

    private static void logMissed(String from, boolean v) {
        PhoneData.Call c = new PhoneData.Call();
        c.uuid = from;
        c.name = PhoneData.get().name(from);
        c.at = System.currentTimeMillis();
        c.video = v;
        c.missed = true;
        PhoneData.get().logCall(c);
    }

    /** Called every frame: clears the "ended" card, captures World cam frames. */
    static void renderTick() {
        if (state == State.ENDED && System.currentTimeMillis() - stateAt > 2200L) set(State.IDLE);
        if (state == State.LIVE && worldCam && frames != null) {
            long now = System.currentTimeMillis();
            if (now >= nextCapture && !encoding) {
                boolean hd = PhoneDirect.direct();
                nextCapture = now + (hd ? 66L : 220L); // ~15 pictures a second direct, ~4 over the server
                capture(hd);
            }
        }
    }

    private static volatile boolean encoding;

    /**
     * One picture of your game view, cut to the phone's upright shape. Over the direct line it keeps the screen's full
     * resolution (1080 pixels high on a 1080p screen, up to 1080 x 1920); over the server it is a small preview.
     */
    private static void capture(boolean hd) {
        try {
            class_310 mc = class_310.method_1551();
            encoding = true;
            net.minecraft.class_318.method_1663(mc.method_1522(), img -> {
                try {
                    int w = img.method_4307(), h = img.method_4323();
                    // portrait crop from the middle of the screen, like holding the phone up
                    int ch = h, cw = Math.min(w, ch * 9 / 16);
                    int x0 = (w - cw) / 2;
                    int ow, oh;
                    if (hd) {
                        float sc = Math.min(1f, Math.min(1080f / cw, 1920f / ch));
                        ow = Math.max(2, Math.round(cw * sc));
                        oh = Math.max(2, Math.round(ch * sc));
                    } else {
                        ow = 108;
                        oh = 192;
                    }
                    int[] px = new int[ow * oh];
                    for (int y = 0; y < oh; y++) {
                        int sy = y * ch / oh;
                        for (int x = 0; x < ow; x++) px[y * ow + x] = img.method_61940(x0 + x * cw / ow, sy) & 0xFFFFFF;
                    }
                    img.close();
                    BufferedImage bi = new BufferedImage(ow, oh, BufferedImage.TYPE_INT_RGB);
                    bi.setRGB(0, 0, ow, oh, px, 0, ow);
                    Thread enc = new Thread(() -> {
                        try {
                            byte[] jpg = PhoneMedia.jpeg(bi, hd ? 0.82f : 0.55f);
                            PhoneCrypto.Frames fr = frames;
                            if (fr != null && (hd ? jpg.length < 1_500_000 : jpg.length < 60000)) PhoneDirect.send(fr.seal((byte) 2, jpg));
                        } catch (Exception ignored) {
                        } finally {
                            encoding = false;
                        }
                    }, "Hook Phone camera");
                    enc.setDaemon(true);
                    enc.start();
                } catch (Throwable t) {
                    encoding = false;
                    try {
                        img.close();
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
            encoding = false;
        }
    }

    /** A sealed frame from the other phone. */
    static void frame(byte[] data) {
        PhoneCrypto.Frames fr = frames;
        if (fr == null || state != State.LIVE) return;
        byte[] plain = fr.open(data);
        if (plain == null) return;
        if (plain[0] == 1) {
            play(plain);
        } else if (plain[0] == 2 && remoteWorldCam) {
            try {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(plain, 1, plain.length - 1));
                if (img != null && img.getWidth() <= 2160 && img.getHeight() <= 3840) {
                    remoteFrame = img;
                    remoteFrameAt = System.currentTimeMillis();
                }
            } catch (Exception ignored) {
            }
        }
    }

    // ------------------------------------------------------------------ audio

    /** Devices that can record (microphones), by name. */
    static java.util.List<String> mics() {
        return devices(javax.sound.sampled.TargetDataLine.class);
    }

    /** Devices that can play (speakers, headphones), by name. */
    static java.util.List<String> speakers() {
        return devices(javax.sound.sampled.SourceDataLine.class);
    }

    private static java.util.List<String> devices(Class<?> kind) {
        java.util.List<String> out = new java.util.ArrayList<>();
        javax.sound.sampled.DataLine.Info want = new javax.sound.sampled.DataLine.Info(kind, FORMAT);
        try {
            for (javax.sound.sampled.Mixer.Info mi : AudioSystem.getMixerInfo()) {
                String n = mi.getName();
                // the "Primary ..." entries are just Windows' default again; ports cannot carry sound
                if (n == null || n.startsWith("Port ") || n.startsWith("Primary ") || n.startsWith("Primär")) continue;
                try {
                    if (AudioSystem.getMixer(mi).isLineSupported(want) && !out.contains(n)) out.add(n);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static javax.sound.sampled.Mixer.Info find(String name) {
        if (name == null || name.isEmpty()) return null;
        for (javax.sound.sampled.Mixer.Info mi : AudioSystem.getMixerInfo()) if (name.equals(mi.getName())) return mi;
        return null;
    }

    /** The chosen microphone (Settings > Audio), or Windows' default when none is chosen or it is gone. */
    private static TargetDataLine micLine() throws Exception {
        javax.sound.sampled.Mixer.Info mi = find(PhoneData.get().settings.micDevice);
        if (mi != null) {
            try {
                return AudioSystem.getTargetDataLine(FORMAT, mi);
            } catch (Throwable ignored) {
            }
        }
        return AudioSystem.getTargetDataLine(FORMAT);
    }

    /** The chosen headphones / speakers, or Windows' default. */
    private static SourceDataLine speakerLine() throws Exception {
        javax.sound.sampled.Mixer.Info mi = find(PhoneData.get().settings.speakerDevice);
        if (mi != null) {
            try {
                return AudioSystem.getSourceDataLine(FORMAT, mi);
            } catch (Throwable ignored) {
            }
        }
        return AudioSystem.getSourceDataLine(FORMAT);
    }

    /** A device was picked while a call runs: switch to it right away. */
    static void devicesChanged() {
        if (state != State.LIVE) return;
        stopAudio();
        startAudio();
    }

    private static void startAudio() {
        micProblem = null;
        try {
            SourceDataLine line = speakerLine();
            line.open(FORMAT, 16000 * 2 / 2); // 500 ms buffer
            line.start();
            out = line;
        } catch (Throwable t) {
            out = null;
        }
        Thread th = new Thread(PhoneCall::micLoop, "Hook Phone mic");
        th.setDaemon(true);
        micThread = th;
        th.start();
    }

    private static void stopAudio() {
        Thread th = micThread;
        micThread = null;
        if (th != null) th.interrupt();
        SourceDataLine o = out;
        out = null;
        if (o != null) {
            try {
                o.stop();
                o.close();
            } catch (Throwable ignored) {
            }
        }
        myLevel = 0f;
        peerLevel = 0f;
    }

    private static void micLoop() {
        TargetDataLine mic = null;
        try {
            mic = micLine();
            mic.open(FORMAT, 16000 * 2 / 5);
            mic.start();
        } catch (Throwable t) {
            micProblem = "No microphone (check Windows privacy settings)";
            mic = null;
        }
        byte[] pcm = new byte[1280]; // 40 ms
        try {
            while (micThread == Thread.currentThread() && state == State.LIVE) {
                if (mic == null) {
                    Thread.sleep(200L);
                    continue;
                }
                int n = mic.read(pcm, 0, pcm.length);
                if (n <= 0) continue;
                float lvl = level(pcm, n);
                myLevel = myLevel * 0.6f + lvl * 0.4f;
                if (muted) continue;
                byte[] law = new byte[n / 2];
                for (int i = 0; i < law.length; i++) {
                    short s = (short) ((pcm[i * 2] & 0xFF) | (pcm[i * 2 + 1] << 8));
                    law[i] = MuLaw.encode(s);
                }
                PhoneCrypto.Frames fr = frames;
                if (fr != null) PhoneDirect.send(fr.seal((byte) 1, law));
            }
        } catch (InterruptedException ignored) {
        } catch (Throwable ignored) {
        } finally {
            if (mic != null) {
                try {
                    mic.stop();
                    mic.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static void play(byte[] plain) {
        int n = plain.length - 1;
        byte[] pcm = new byte[n * 2];
        float vol = (speaker ? 1.0f : 0.45f) * Math.min(1f, PhoneData.get().settings.volume * 1.25f);
        long sum = 0;
        for (int i = 0; i < n; i++) {
            int s = (int) (MuLaw.decode(plain[i + 1]) * vol);
            pcm[i * 2] = (byte) s;
            pcm[i * 2 + 1] = (byte) (s >> 8);
            sum += (long) s * s;
        }
        float lvl = (float) Math.min(1.0, Math.sqrt(sum / (double) Math.max(1, n)) / 6000.0);
        peerLevel = peerLevel * 0.5f + lvl * 0.5f;
        SourceDataLine o = out;
        if (o == null) return;
        // keep the delay short: drop audio when more than ~300 ms are queued
        int queued = o.getBufferSize() - o.available();
        if (queued > 16000 * 2 * 3 / 10) return;
        o.write(pcm, 0, pcm.length);
    }

    private static float level(byte[] pcm, int n) {
        long sum = 0;
        for (int i = 0; i + 1 < n; i += 2) {
            int s = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            sum += (long) s * s;
        }
        return (float) Math.min(1.0, Math.sqrt(sum / (double) Math.max(1, n / 2)) / 6000.0);
    }

    /** G.711 mu-law. */
    static final class MuLaw {
        private static final int BIAS = 0x84, CLIP = 32635;

        static byte encode(short sample) {
            int s = sample;
            int sign = (s >> 8) & 0x80;
            if (sign != 0) s = -s;
            if (s > CLIP) s = CLIP;
            s += BIAS;
            int exp = 7;
            for (int mask = 0x4000; (s & mask) == 0 && exp > 0; mask >>= 1) exp--;
            int man = (s >> (exp + 3)) & 0x0F;
            return (byte) ~(sign | (exp << 4) | man);
        }

        static short decode(byte b) {
            int u = ~b & 0xFF;
            int sign = u & 0x80, exp = (u >> 4) & 0x07, man = u & 0x0F;
            int s = ((man << 3) + BIAS) << exp;
            s -= BIAS;
            return (short) (sign != 0 ? -s : s);
        }
    }
}
