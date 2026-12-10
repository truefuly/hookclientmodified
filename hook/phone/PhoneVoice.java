package hook.phone;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

/**
 * Voice messages: recorded from the phone's microphone (Settings > Audio), stored as 8 kHz mu-law (telephone quality,
 * 8 KB a second, small enough for the encrypted mailbox) and played through the phone's speaker device.
 */
final class PhoneVoice {
    static final int RATE = 8000, MAX_SECS = 40;

    private PhoneVoice() {
    }

    // ------------------------------------------------------------------ recording

    static volatile boolean recording;
    static volatile long recStart;
    static volatile String problem;
    /** The last levels while recording (0..1), newest last: the live waveform. */
    static final float[] live = new float[40];
    private static volatile Thread recThread;
    private static ByteArrayOutputStream rec;

    static boolean start() {
        if (recording || PhoneCall.busy()) return false;
        stopPlay();
        problem = null;
        rec = new ByteArrayOutputStream();
        java.util.Arrays.fill(live, 0f);
        recStart = System.currentTimeMillis();
        recording = true;
        final ByteArrayOutputStream out = rec;
        Thread t = new Thread(() -> {
            TargetDataLine mic = null;
            try {
                mic = PhoneCall.micLine();
                mic.open(PhoneCall.FORMAT, 16000 * 2 / 5);
                mic.start();
                byte[] buf = new byte[1280]; // 40 ms at 16 kHz
                while (recording) {
                    int n = mic.read(buf, 0, buf.length);
                    if (n <= 0) continue;
                    int peak = 0;
                    for (int i = 0; i + 3 < n; i += 4) {
                        // 16 kHz -> 8 kHz: the average of each pair (a simple low-pass against hiss)
                        int a = (short) ((buf[i] & 0xFF) | buf[i + 1] << 8), b = (short) ((buf[i + 2] & 0xFF) | buf[i + 3] << 8);
                        int s = (a + b) / 2;
                        peak = Math.max(peak, Math.abs(s));
                        out.write(PhoneCall.MuLaw.encode((short) s));
                    }
                    synchronized (live) {
                        System.arraycopy(live, 1, live, 0, live.length - 1);
                        live[live.length - 1] = Math.min(1f, (float) Math.sqrt(peak / 22000.0));
                    }
                    if (System.currentTimeMillis() - recStart > MAX_SECS * 1000L) break;
                }
            } catch (Throwable e) {
                problem = "No microphone found (Settings > Audio)";
            } finally {
                if (mic != null) {
                    try {
                        mic.stop();
                        mic.close();
                    } catch (Throwable ignored) {
                    }
                }
                if (System.currentTimeMillis() - recStart > MAX_SECS * 1000L) full = true;
            }
        }, "Hook Phone voice recorder");
        t.setDaemon(true);
        recThread = t;
        t.start();
        return true;
    }

    /** The recording reached its limit: the chat sends it on its own. */
    static volatile boolean full;

    static float recSeconds() {
        return recording || full ? Math.min(MAX_SECS, (System.currentTimeMillis() - recStart) / 1000f) : 0f;
    }

    /** Stops recording; the mu-law sound, or null when it was too short (or failed). */
    static byte[] finish() {
        recording = false;
        full = false;
        Thread t = recThread;
        if (t != null) {
            try {
                t.join(600);
            } catch (InterruptedException ignored) {
            }
        }
        recThread = null;
        ByteArrayOutputStream r = rec;
        rec = null;
        if (r == null) return null;
        byte[] b = r.toByteArray();
        return b.length < RATE * 6 / 10 ? null : b;
    }

    static void cancel() {
        recording = false;
        full = false;
        rec = null;
    }

    // ------------------------------------------------------------------ files

    static Path dir() {
        Path d = PhoneData.dir().resolve("voice");
        try {
            Files.createDirectories(d);
        } catch (Exception ignored) {
        }
        return d;
    }

    /** A voice file by name (only names this class made; nothing else on the disk can be reached). */
    static Path file(String name) {
        if (name == null || !name.matches("v_[a-z0-9]{8,32}\\.ul")) return null;
        return dir().resolve(name);
    }

    static String save(byte[] ulaw) {
        if (ulaw == null || ulaw.length == 0 || ulaw.length > RATE * (MAX_SECS + 2)) return null;
        try {
            byte[] r = new byte[10];
            PhoneCrypto.RNG.nextBytes(r);
            StringBuilder sb = new StringBuilder("v_");
            for (byte x : r) sb.append(String.format("%02x", x));
            String name = sb + ".ul";
            Files.write(dir().resolve(name), ulaw);
            return name;
        } catch (Exception e) {
            return null;
        }
    }

    static byte[] read(String name) {
        Path f = file(name);
        try {
            return f != null && Files.exists(f) ? Files.readAllBytes(f) : null;
        } catch (Exception e) {
            return null;
        }
    }

    static void delete(String name) {
        Path f = file(name);
        try {
            if (f != null) Files.deleteIfExists(f);
        } catch (Exception ignored) {
        }
        BARS.remove(name);
    }

    private static final Map<String, float[]> BARS = new ConcurrentHashMap<>();

    /** The waveform of a voice message in n bars (0..1), worked out once. */
    static float[] bars(String name, int n) {
        String key = name + "#" + n;
        float[] b = BARS.get(key);
        if (b != null) return b;
        byte[] u = read(name);
        b = new float[n];
        if (u != null && u.length > 0) {
            float max = 1;
            for (int i = 0; i < n; i++) {
                int from = (int) ((long) u.length * i / n), to = (int) ((long) u.length * (i + 1) / n);
                double sum = 0;
                for (int k = from; k < to; k++) {
                    int s = PhoneCall.MuLaw.decode(u[k]);
                    sum += (double) s * s;
                }
                b[i] = (float) Math.sqrt(sum / Math.max(1, to - from));
                max = Math.max(max, b[i]);
            }
            for (int i = 0; i < n; i++) b[i] = Math.max(0.12f, (float) Math.sqrt(b[i] / max));
        }
        BARS.put(key, b);
        return b;
    }

    // ------------------------------------------------------------------ playing

    static volatile String playing;
    static volatile float playPos;
    private static volatile Thread playThread;

    static void toggle(String name) {
        if (name != null && name.equals(playing)) {
            stopPlay();
            return;
        }
        play(name);
    }

    static void play(String name) {
        stopPlay();
        byte[] u = read(name);
        if (u == null) return;
        playing = name;
        playPos = 0f;
        Thread t = new Thread(() -> {
            SourceDataLine out = null;
            try {
                out = PhoneCall.speakerLine();
                out.open(PhoneCall.FORMAT, 16000 * 2 / 4);
                out.start();
                byte[] buf = new byte[160 * 4]; // 20 ms of 8 kHz, played at 16 kHz
                int prev = 0;
                for (int i = 0; i < u.length && name.equals(playing); i += 160) {
                    float vol = PhoneData.get().settings.volume;
                    int n = Math.min(160, u.length - i), o = 0;
                    for (int k = 0; k < n; k++) {
                        int s = PhoneCall.MuLaw.decode(u[i + k]);
                        int mid = (prev + s) / 2;
                        for (int v : new int[]{mid, s}) {
                            int x = Math.max(-32768, Math.min(32767, Math.round(v * vol)));
                            buf[o++] = (byte) x;
                            buf[o++] = (byte) (x >> 8);
                        }
                        prev = s;
                    }
                    out.write(buf, 0, o);
                    playPos = Math.min(1f, (i + n) / (float) u.length);
                }
                if (name.equals(playing)) out.drain();
            } catch (Throwable ignored) {
            } finally {
                if (out != null) {
                    try {
                        out.stop();
                        out.close();
                    } catch (Throwable ignored) {
                    }
                }
                if (name.equals(playing)) {
                    playing = null;
                    playPos = 0f;
                }
            }
        }, "Hook Phone voice player");
        t.setDaemon(true);
        playThread = t;
        t.start();
    }

    static void stopPlay() {
        playing = null;
        playPos = 0f;
    }

    static String clock(float secs) {
        int s = Math.round(secs);
        return s / 60 + ":" + String.format("%02d", s % 60);
    }
}
