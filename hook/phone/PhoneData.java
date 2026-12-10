package hook.phone;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Everything the phone keeps on this PC: identity key, settings, chats, call log, notes. One file, encrypted for this
 * Windows user with DPAPI (AES-GCM with a machine-bound key elsewhere). Photos are plain PNGs in the photos folder.
 */
public final class PhoneData {
    private static final byte[] MAGIC = "HPD1".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ENTROPY = "HookVisuals Phone v1".getBytes(StandardCharsets.US_ASCII);
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static PhoneData instance;

    public static final class Msg {
        public String id;
        public boolean mine;
        public String kind = "text"; // text, image, missed, call, score, notice
        public String text = "";
        public String img;            // photo file name
        public String wp;             // a shared waypoint (JSON), kind "waypoint"
        public String game;           // a chess game id, kind "chess"
        public long at;
        public int state;             // 0 sending, 1 sent, 2 failed, 3 read
        public String mid;            // the writer's own id of the message (the same on every phone: groups, reactions)
        public String from;           // group chats: who wrote it
        public String voice;          // a voice message file (see PhoneVoice), kind "voice"
        public int secs;              // its length
        public Map<String, String> reacts; // who reacted how ("me" = you)

        /** The id other phones know this message by. */
        public String key() {
            return this.mid != null ? this.mid : this.id;
        }
    }

    /** A group chat. Its chat is stored under "g:" + id. */
    public static final class Group {
        public String id, name, owner;
        public List<String> members = new ArrayList<>(); // everyone in it, you included
        public long at;
    }

    public static final class Call {
        public String uuid, name;
        public long at;
        public boolean outgoing, video, missed;
        public int secs;
    }

    public static final class Settings {
        public String wallpaper = "taiga";
        public boolean dark = true;
        public int textSize = 1;      // 0 small, 1 normal, 2 large
        public int font = 0;          // 0 Minecraft, 1 Poppins
        public int phoneSize = 1;     // 0 small, 1 medium, 2 large
        public int accent = 0xFF2F8CFF;
        public boolean showToOthers = true;
        public boolean banners = true;
        public boolean previews = true;
        public boolean sounds = true;
        public boolean dnd = false;
        public boolean openRequests = true;
        public boolean clock24 = true;
        public boolean readReceipts = true;
        public float brightness = 1.0f;
        public float volume = 0.8f;
        public List<String> installed = new ArrayList<>();
        public List<String> dock = new ArrayList<>(List.of("messages", "facetime", "camera", "settings"));
        public List<String> order = new ArrayList<>(); // home screen: the apps in the order you put them
        /** Video keys (action id -> GLFW key code, -1 = none), set in Settings > Keybinds. */
        public Map<String, Integer> keys = new LinkedHashMap<>();
        /** Call devices by name ("" = the system default). */
        public String micDevice = "", speakerDevice = "";
        /** WhatsApp is linked on this PC: it starts with the game (hidden) so its messages and calls pop up. */
        public boolean waLinked;
    }

    public String priv, pub;
    public Settings settings = new Settings();
    public Map<String, String> pins = new LinkedHashMap<>();       // friend uuid -> first seen public key
    public Map<String, Long> keyChanged = new LinkedHashMap<>();   // friend uuid -> when their key changed
    public Map<String, String> names = new LinkedHashMap<>();
    public Map<String, List<Msg>> chats = new LinkedHashMap<>();
    public Map<String, Long> readUpTo = new LinkedHashMap<>();
    public List<Call> calls = new ArrayList<>();
    public List<String> notes = new ArrayList<>();
    public int gameBest;
    public List<PhoneChess.Game> chess = new ArrayList<>();
    public Map<String, Group> groups = new LinkedHashMap<>();
    public transient volatile boolean dirty;

    static boolean isGroup(String chat) {
        return chat != null && chat.startsWith("g:");
    }

    public synchronized Group group(String chat) {
        return isGroup(chat) ? this.groups.get(chat.substring(2)) : null;
    }

    public static synchronized PhoneData get() {
        if (instance == null) instance = load();
        return instance;
    }

    static Path dir() {
        Path d = Path.of("config", "hook", "phone");
        try {
            Files.createDirectories(d.resolve("photos"));
        } catch (Exception ignored) {
        }
        return d;
    }

    public static Path photos() {
        return dir().resolve("photos");
    }

    private static Path file() {
        return dir().resolve("phone.bin");
    }

    private static PhoneData load() {
        PhoneData d = null;
        try {
            Path f = file();
            if (Files.exists(f)) {
                byte[] raw = Files.readAllBytes(f);
                if (raw.length > 5 && raw[0] == MAGIC[0] && raw[1] == MAGIC[1] && raw[2] == MAGIC[2] && raw[3] == MAGIC[3]) {
                    byte[] body = java.util.Arrays.copyOfRange(raw, 5, raw.length);
                    byte[] plain = raw[4] == 'D' ? dpapi(body, false) : aes(body, false);
                    d = GSON.fromJson(new String(plain, StandardCharsets.UTF_8), PhoneData.class);
                }
            }
        } catch (Throwable t) {
            System.err.println("Hook Phone: could not read saved data, starting fresh: " + t);
            try {
                Files.move(file(), file().resolveSibling("phone.bin.broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
            }
        }
        if (d == null) d = new PhoneData();
        if (d.settings == null) d.settings = new Settings();
        if (d.settings.installed == null) d.settings.installed = new ArrayList<>();
        if (d.settings.dock == null) d.settings.dock = new ArrayList<>(List.of("messages", "facetime", "camera", "settings"));
        if (d.pins == null) d.pins = new LinkedHashMap<>();
        if (d.keyChanged == null) d.keyChanged = new LinkedHashMap<>();
        if (d.names == null) d.names = new LinkedHashMap<>();
        if (d.chats == null) d.chats = new LinkedHashMap<>();
        if (d.readUpTo == null) d.readUpTo = new LinkedHashMap<>();
        if (d.calls == null) d.calls = new ArrayList<>();
        if (d.notes == null) d.notes = new ArrayList<>();
        if (d.chess == null) d.chess = new ArrayList<>();
        if (d.groups == null) d.groups = new LinkedHashMap<>();
        d.groups.values().removeIf(gr -> gr == null || gr.id == null);
        for (Group gr : d.groups.values()) {
            if (gr.members == null) gr.members = new ArrayList<>();
            if (gr.name == null) gr.name = "Group";
        }
        d.chess.removeIf(java.util.Objects::isNull);
        for (PhoneChess.Game g : d.chess) if (g.moves == null) g.moves = new ArrayList<>();
        return d;
    }

    KeyPair identity() throws Exception {
        synchronized (this) {
            if (this.priv == null || this.pub == null) {
                KeyPair kp = PhoneCrypto.newIdentity();
                this.priv = Base64.getEncoder().encodeToString(PhoneCrypto.privateBytes(kp));
                this.pub = Base64.getEncoder().encodeToString(PhoneCrypto.rawPublic(kp.getPublic()));
                this.saveNow();
                return kp;
            }
            return PhoneCrypto.restore(Base64.getDecoder().decode(this.priv), Base64.getDecoder().decode(this.pub));
        }
    }

    public synchronized List<Msg> chat(String uuid) {
        return this.chats.computeIfAbsent(uuid, k -> new ArrayList<>());
    }

    public synchronized void add(String uuid, Msg m) {
        List<Msg> c = this.chat(uuid);
        if (m.id != null) for (Msg o : c) if (m.id.equals(o.id)) return;
        // a group message can arrive twice (sent again after a failure): the writer's id finds it
        if (m.mid != null && !m.mine) for (Msg o : c) if (m.mid.equals(o.mid) && java.util.Objects.equals(m.from, o.from)) return;
        c.add(m);
        while (c.size() > 1500) c.remove(0);
        this.changed();
    }

    public synchronized int unread(String uuid) {
        long seen = this.readUpTo.getOrDefault(uuid, 0L);
        int n = 0;
        for (Msg m : this.chat(uuid)) if (!m.mine && m.at > seen && !"notice".equals(m.kind)) n++;
        return n;
    }

    public synchronized int unreadAll() {
        int n = 0;
        for (String u : this.chats.keySet()) n += this.unread(u);
        return n;
    }

    public synchronized void markRead(String uuid) {
        List<Msg> c = this.chat(uuid);
        long last = c.isEmpty() ? 0L : c.get(c.size() - 1).at;
        if (this.readUpTo.getOrDefault(uuid, 0L) < last) {
            this.readUpTo.put(uuid, last);
            this.changed();
        }
    }

    /** A message of a chat by the id every phone knows it by. */
    public synchronized Msg find(String chat, String key) {
        if (key == null) return null;
        for (Msg m : this.chat(chat)) if (key.equals(m.key())) return m;
        return null;
    }

    public synchronized void logCall(Call c) {
        this.calls.add(0, c);
        while (this.calls.size() > 200) this.calls.remove(this.calls.size() - 1);
        this.changed();
    }

    public String name(String uuid) {
        if (isGroup(uuid)) {
            Group gr = this.groups.get(uuid.substring(2));
            return gr == null ? "Group" : gr.name;
        }
        String n = this.names.get(uuid);
        return n == null ? uuid.substring(0, 8) : n;
    }

    public void changed() {
        this.dirty = true;
    }

    /** Called every few seconds by the network thread. */
    void saveIfDirty() {
        if (this.dirty) this.saveNow();
    }

    synchronized void saveNow() {
        this.dirty = false;
        try {
            byte[] plain = GSON.toJson(this).getBytes(StandardCharsets.UTF_8);
            byte mode;
            byte[] body;
            try {
                body = dpapi(plain, true);
                mode = 'D';
            } catch (Throwable t) {
                body = aes(plain, true);
                mode = 'A';
            }
            byte[] out = new byte[5 + body.length];
            System.arraycopy(MAGIC, 0, out, 0, 4);
            out[4] = mode;
            System.arraycopy(body, 0, out, 5, body.length);
            Path f = file(), tmp = f.resolveSibling("phone.bin.tmp");
            Files.write(tmp, out);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Throwable t) {
            this.dirty = true;
            System.err.println("Hook Phone: could not save: " + t);
        }
    }

    private static byte[] dpapi(byte[] data, boolean protect) {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) throw new UnsupportedOperationException();
        return protect
            ? com.sun.jna.platform.win32.Crypt32Util.cryptProtectData(data, ENTROPY, 1, "HookVisuals Phone", null)
            : com.sun.jna.platform.win32.Crypt32Util.cryptUnprotectData(data, ENTROPY, 1, null);
    }

    private static byte[] aes(byte[] data, boolean encrypt) throws Exception {
        String host = "";
        try {
            host = java.net.InetAddress.getLocalHost().getHostName();
        } catch (Exception ignored) {
        }
        byte[] k = MessageDigest.getInstance("SHA-256").digest(("HookVisuals Phone|" + System.getProperty("user.name") + "|" + System.getProperty("user.home") + "|" + host).getBytes(StandardCharsets.UTF_8));
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        if (encrypt) {
            byte[] iv = new byte[12];
            PhoneCrypto.RNG.nextBytes(iv);
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, iv));
            c.updateAAD(MAGIC);
            byte[] ct = c.doFinal(data);
            byte[] out = new byte[12 + ct.length];
            System.arraycopy(iv, 0, out, 0, 12);
            System.arraycopy(ct, 0, out, 12, ct.length);
            return out;
        }
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, data, 0, 12));
        c.updateAAD(MAGIC);
        return c.doFinal(data, 12, data.length - 12);
    }
}
