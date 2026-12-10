package hook.phone;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import net.minecraft.class_310;

/**
 * The phone's connection to the HookVisuals relay. Signs in with the official Minecraft session check, keeps the friend
 * list and mailbox in sync, delivers end-to-end encrypted messages and holds the live socket that carries call frames.
 */
public final class PhoneNet {
    public record Friend(String uuid, String name, byte[] pub, long keyAt, boolean online, boolean held, boolean keyChanged) {}
    public record Request(String uuid, String name, long at) {}
    /** A pop-up. {@code chat} is where a quick reply goes (a friend, a group "g:...", a WhatsApp chat name). */
    public record Banner(String uuid, String title, String text, String kind, long at, String chat) {
        public Banner(String uuid, String title, String text, String kind, long at) {
            this(uuid, title, text, kind, at, uuid);
        }

        /** Answerable straight from the pop-up. */
        boolean replyable() {
            if ("whatsapp".equals(this.kind)) return this.chat != null && !this.chat.isBlank() && !"WhatsApp".equals(this.chat);
            return this.chat != null && switch (this.kind) {
                case "text", "image", "score", "waypoint", "voice", "react" -> true;
                default -> false;
            };
        }
    }

    static volatile String status = "Offline";
    static volatile boolean online;
    static volatile String meUuid, meName;
    static volatile List<Friend> friends = List.of();
    static volatile List<Request> incoming = List.of(), outgoing = List.of();
    static volatile Set<UUID> heldBy = Set.of();
    static final ConcurrentLinkedQueue<Banner> banners = new ConcurrentLinkedQueue<>();
    static volatile boolean phoneOpen;

    private static volatile String token;
    private static volatile WebSocket ws;
    private static volatile boolean wake, wsConnecting, incomingLoaded;
    private static volatile long nextLogin;
    private static Thread thread;
    private static KeyPair identity;
    private static final ExecutorService ACTIONS = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Hook Phone actions");
        t.setDaemon(true);
        return t;
    });
    private static final List<String> ack = new ArrayList<>();
    private static HttpClient plain;

    private PhoneNet() {
    }

    static String base() {
        String test = System.getProperty("hook.phoneBase");
        return test != null && System.getProperty("hook.carttest") != null ? test : hook.manager.ConfigShare.base();
    }

    private static HttpClient http() throws Exception {
        if (base().startsWith("https:")) return hook.manager.ConfigShare.client();
        if (plain == null) plain = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(6)).build();
        return plain;
    }

    public static synchronized void start() {
        if (thread != null) return;
        thread = new Thread(PhoneNet::run, "Hook Phone");
        thread.setDaemon(true);
        thread.start();
    }

    public static void wake() {
        wake = true;
    }

    static KeyPair identity() throws Exception {
        if (identity == null) identity = PhoneData.get().identity();
        return identity;
    }

    public static Friend friend(String uuid) {
        for (Friend f : friends) if (f.uuid.equals(uuid)) return f;
        return null;
    }

    // ------------------------------------------------------------------ main loop

    private static void run() {
        long nextHeld = 0L, nextSave = 0L;
        while (true) {
            try {
                if (!PhoneModule.active()) {
                    if (ws != null) closeSocket();
                    online = false;
                    status = "Off";
                    Thread.sleep(1500L);
                    continue;
                }
                class_310 mc = class_310.method_1551();
                if (token == null) {
                    if (System.currentTimeMillis() < nextLogin) { Thread.sleep(500L); continue; }
                    login();
                }
                if (token != null && ws == null && !wsConnecting) connectSocket();
                if (token != null) sync();
                long now = System.currentTimeMillis();
                if (now >= nextHeld && mc.field_1687 != null) {
                    nextHeld = now + 2500L;
                    queryHeld(mc);
                }
                if (now >= nextSave) {
                    nextSave = now + 3000L;
                    PhoneData.get().saveIfDirty();
                }
                long wait = phoneOpen || PhoneCall.busy() ? 2000L : 6000L;
                for (long t = 0; t < wait && !wake; t += 100L) Thread.sleep(100L);
                wake = false;
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                try {
                    Thread.sleep(3000L);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private static boolean testMode() {
        return System.getProperty("hook.carttest") != null && System.getProperty("hook.phoneBase") != null;
    }

    private static void login() {
        class_310 mc = class_310.method_1551();
        try {
            status = "Signing in…";
            String name = mc.method_1548().method_1676();
            UUID id = mc.method_1548().method_44717();
            JsonObject body = new JsonObject();
            body.addProperty("name", name);
            body.addProperty("pub", Base64.getEncoder().encodeToString(PhoneCrypto.rawPublic(identity().getPublic())));
            if (testMode()) {
                body.addProperty("test", true);
            } else {
                String access = mc.method_1548().method_1674();
                if (id == null || access == null || access.isEmpty() || access.equals("0") || access.equals("FabricMC")) {
                    status = "Sign in with a Microsoft account to use the phone online";
                    nextLogin = System.currentTimeMillis() + 60_000L;
                    return;
                }
                JsonObject ch = new JsonObject();
                ch.addProperty("name", name);
                String serverId = post("/v1/ph/challenge", ch, false).get("serverId").getAsString();
                // the same check every Minecraft server does: the access token only goes to Mojang
                mc.method_73361().comp_837().joinServer(id, access, serverId);
                body.addProperty("serverId", serverId);
            }
            JsonObject res = post("/v1/ph/auth", body, false);
            token = res.get("token").getAsString();
            meUuid = res.get("uuid").getAsString();
            meName = res.get("name").getAsString();
            online = true;
            status = "Online";
            PhoneInstall.upgrade(); // new app files (icons) replace the old ones right away
        } catch (Throwable t) {
            online = false;
            status = "Can't reach Hook Phone servers";
            if (testMode()) System.out.println("CARTTEST PHONE login failed: " + t);
            String m = t.getMessage();
            if (m != null && m.contains("did not confirm")) status = "Minecraft did not confirm your account";
            nextLogin = System.currentTimeMillis() + 20_000L;
        }
    }

    static JsonObject post(String path, JsonObject body, boolean authed) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base() + path)).timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        if (authed) {
            String t = token;
            if (t == null) throw new IllegalStateException("Not signed in");
            b.header("Authorization", "Bearer " + t);
        }
        HttpResponse<String> res = http().send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() == 401 && authed) {
            token = null;
            closeSocket();
            throw new IllegalStateException("Signed out");
        }
        JsonObject json;
        try {
            json = JsonParser.parseString(res.body()).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IllegalStateException("The phone server answered strangely.");
        }
        if (res.statusCode() != 200 || !json.has("ok") || !json.get("ok").getAsBoolean()) {
            throw new IllegalStateException(json.has("error") ? json.get("error").getAsString() : "HTTP " + res.statusCode());
        }
        return json;
    }

    private static void sync() throws Exception {
        PhoneData d = PhoneData.get();
        JsonObject body = new JsonObject();
        body.addProperty("held", phoneOpen && d.settings.showToOthers);
        body.addProperty("open", d.settings.openRequests);
        JsonArray a = new JsonArray();
        synchronized (ack) {
            for (String id : ack) a.add(id);
            ack.clear();
        }
        body.add("ack", a);
        JsonObject res;
        try {
            res = post("/v1/ph/sync", body, true);
        } catch (Exception e) {
            synchronized (ack) {
                for (JsonElement el : a) ack.add(el.getAsString());
            }
            online = false;
            if (token != null) status = "Reconnecting…";
            throw e;
        }
        online = true;
        status = "Online";
        List<Friend> fs = new ArrayList<>();
        for (JsonElement el : res.getAsJsonArray("friends")) {
            JsonObject f = el.getAsJsonObject();
            String u = f.get("uuid").getAsString(), pub = f.get("pub").getAsString();
            byte[] raw;
            try {
                raw = Base64.getDecoder().decode(pub);
            } catch (Exception e) {
                continue;
            }
            boolean changed = false;
            synchronized (d) {
                d.names.put(u, f.get("name").getAsString());
                String pin = d.pins.get(u);
                if (pin == null) {
                    d.pins.put(u, pub);
                    d.changed();
                } else if (!pin.equals(pub)) {
                    d.pins.put(u, pub);
                    d.keyChanged.put(u, System.currentTimeMillis());
                    PhoneData.Msg m = new PhoneData.Msg();
                    m.kind = "notice";
                    m.text = f.get("name").getAsString() + "'s security code changed (new PC or reinstall). Compare it in Contacts.";
                    m.at = System.currentTimeMillis();
                    d.add(u, m);
                }
                changed = d.keyChanged.containsKey(u);
            }
            fs.add(new Friend(u, f.get("name").getAsString(), raw, f.get("keyAt").getAsLong(), f.get("online").getAsBoolean(), f.get("held").getAsBoolean(), changed));
        }
        fs.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
        friends = List.copyOf(fs);
        List<Request> in = requests(res.getAsJsonArray("incoming"));
        for (Request r : in) {
            boolean known = false;
            for (Request old : incoming) if (old.uuid.equals(r.uuid)) known = true;
            if (!known && incomingLoaded) {
                banners.add(new Banner(r.uuid, r.name, "Wants to be your friend", "request", System.currentTimeMillis()));
                if (d.settings.sounds && !d.settings.dnd) PhoneSounds.message();
            }
        }
        incomingLoaded = true;
        incoming = in;
        outgoing = requests(res.getAsJsonArray("outgoing"));
        for (JsonElement el : res.getAsJsonArray("mail")) receive(el.getAsJsonObject());
        if (res.getAsJsonArray("mail").size() > 0) wake = true;
    }

    private static List<Request> requests(JsonArray arr) {
        List<Request> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            String u = o.get("uuid").getAsString();
            if (seen.add(u)) out.add(new Request(u, o.get("name").getAsString(), o.has("at") ? o.get("at").getAsLong() : 0L));
        }
        return List.copyOf(out);
    }

    private static void receive(JsonObject mail) {
        String id = mail.get("id").getAsString(), from = mail.get("from").getAsString();
        long at = mail.get("at").getAsLong();
        PhoneData d = PhoneData.get();
        Friend f = friend(from);
        PhoneData.Msg m = new PhoneData.Msg();
        m.id = id;
        m.at = at;
        m.mine = false;
        m.state = 1;
        String chat = from;
        try {
            if (f == null) throw new IllegalStateException("not a friend");
            byte[] plain = PhoneCrypto.open(identity().getPrivate(), f.pub, from, meUuid, mail.get("ct").getAsString());
            JsonObject p = JsonParser.parseString(new String(plain, StandardCharsets.UTF_8)).getAsJsonObject();
            String kind = p.has("k") ? p.get("k").getAsString() : "text";
            if ("chess".equals(kind)) {
                // game moves go to the Chess app, not into the chat
                PhoneChess.receive(from, p);
                synchronized (ack) {
                    ack.add(id);
                }
                return;
            }
            String mid = p.has("mid") ? p.get("mid").getAsString() : null;
            if (mid != null && !mid.matches("[a-z0-9]{8,40}")) mid = null;
            m.mid = mid;
            // group chats: the message says which group; only members of it are listened to
            if (p.has("g") && p.get("g").isJsonObject()) {
                chat = groupOf(from, p.getAsJsonObject("g"), kind);
                if (chat == null || kind.startsWith("g")) {
                    synchronized (ack) {
                        ack.add(id);
                    }
                    return;
                }
                m.from = from;
            }
            if ("react".equals(kind)) {
                reacted(chat, from, p);
                synchronized (ack) {
                    ack.add(id);
                }
                return;
            }
            m.kind = switch (kind) {
                case "image", "missed", "score", "text", "waypoint", "voice" -> kind;
                default -> "text";
            };
            m.text = p.has("text") ? clip(p.get("text").getAsString(), 2000) : "";
            if ("voice".equals(m.kind)) {
                byte[] snd = p.has("voice") ? Base64.getDecoder().decode(p.get("voice").getAsString()) : null;
                m.voice = PhoneVoice.save(snd);
                m.secs = p.has("secs") ? Math.max(1, Math.min(PhoneVoice.MAX_SECS + 1, p.get("secs").getAsInt())) : 1;
                if (m.voice == null) {
                    m.kind = "text";
                    m.text = "[voice message could not be played]";
                }
            }
            if ("waypoint".equals(m.kind)) {
                PhoneMaps.Waypoint w = p.has("wp") ? PhoneMaps.fromJson(p.get("wp").toString()) : null;
                if (w == null) m.kind = "text";
                else m.wp = PhoneMaps.toJson(w).toString();
            }
            if ("image".equals(m.kind) && p.has("img")) {
                byte[] img = Base64.getDecoder().decode(p.get("img").getAsString());
                m.img = PhoneMedia.saveReceived(img, d.name(from));
                if (m.img == null) {
                    m.kind = "text";
                    m.text = "[photo could not be shown]";
                }
            }
        } catch (Throwable t) {
            m.kind = "notice";
            m.text = "A message could not be decrypted (their security code changed).";
        }
        d.add(chat, m);
        synchronized (ack) {
            ack.add(id);
        }
        if (!"notice".equals(m.kind)) notify(chat, from, m);
    }

    // ------------------------------------------------------------------ groups

    private static final java.util.regex.Pattern MEMBER = java.util.regex.Pattern.compile("[0-9a-fA-F-]{32,36}");
    static final int GROUP_MAX = 12;

    /**
     * Checks and applies the group part of a message. A group is created by a message from one of its members that
     * names you as a member; after that, only its members are heard. Returns the chat ("g:" + id), or null.
     */
    private static String groupOf(String from, JsonObject g, String kind) {
        String gid = g.has("id") ? g.get("id").getAsString() : "";
        if (!gid.matches("[a-z0-9]{8,32}")) return null;
        String name = clip(g.has("n") ? g.get("n").getAsString() : "Group", 40).trim();
        if (name.isEmpty()) name = "Group";
        List<String> members = new ArrayList<>();
        if (g.has("m") && g.get("m").isJsonArray()) {
            for (JsonElement e : g.getAsJsonArray("m")) {
                String u = e.getAsString();
                if (MEMBER.matcher(u).matches() && !members.contains(u) && members.size() < GROUP_MAX) members.add(u);
            }
        }
        PhoneData d = PhoneData.get();
        String me = meUuid;
        String chat = "g:" + gid;
        String notice = null;
        synchronized (d) {
            // the names of members you are not friends with (only shown, never trusted for anything)
            if (g.has("nm") && g.get("nm").isJsonObject()) {
                for (var e : g.getAsJsonObject("nm").entrySet()) {
                    if (members.contains(e.getKey()) && friend(e.getKey()) == null && !d.names.containsKey(e.getKey())) d.names.put(e.getKey(), clip(e.getValue().getAsString(), 16));
                }
            }
            PhoneData.Group gr = d.groups.get(gid);
            String who = d.name(from);
            if (gr == null) {
                if (me == null || !members.contains(me) || !members.contains(from) || "gleave".equals(kind)) return null;
                gr = new PhoneData.Group();
                gr.id = gid;
                gr.name = name;
                gr.owner = from;
                gr.members = members;
                gr.at = System.currentTimeMillis();
                d.groups.put(gid, gr);
                notice = who + " added you to \"" + name + "\"";
            } else {
                if (!gr.members.contains(from)) return null;
                switch (kind) {
                    case "gname" -> {
                        if (!name.equals(gr.name)) notice = who + " named the group \"" + name + "\"";
                        gr.name = name;
                    }
                    case "gadd" -> {
                        List<String> added = new ArrayList<>();
                        for (String u : members) if (!gr.members.contains(u) && gr.members.size() < GROUP_MAX) {
                            gr.members.add(u);
                            added.add(d.name(u));
                        }
                        if (!added.isEmpty()) notice = who + " added " + String.join(", ", added);
                    }
                    case "gleave" -> {
                        gr.members.remove(from);
                        notice = who + " left the group";
                    }
                    default -> {
                    }
                }
            }
            d.changed();
        }
        if (notice != null) {
            PhoneData.Msg n = new PhoneData.Msg();
            n.kind = "notice";
            n.text = notice;
            n.at = System.currentTimeMillis();
            d.add(chat, n);
        }
        return chat;
    }

    private static JsonObject groupJson(PhoneData.Group gr) {
        PhoneData d = PhoneData.get();
        JsonObject o = new JsonObject();
        o.addProperty("id", gr.id);
        o.addProperty("n", gr.name);
        JsonArray m = new JsonArray();
        JsonObject nm = new JsonObject();
        synchronized (d) {
            for (String u : gr.members) {
                m.add(u);
                nm.addProperty(u, u.equals(meUuid) && meName != null ? meName : d.name(u));
            }
        }
        o.add("m", m);
        o.add("nm", nm);
        return o;
    }

    static String newId() {
        byte[] r = new byte[9];
        PhoneCrypto.RNG.nextBytes(r);
        StringBuilder sb = new StringBuilder();
        for (byte b : r) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    /** Starts a group with friends. Returns its chat ("g:" + id), or null. */
    static String createGroup(String name, List<String> friendsIn) {
        if (meUuid == null) return null;
        PhoneData d = PhoneData.get();
        PhoneData.Group gr = new PhoneData.Group();
        gr.id = newId();
        gr.name = name == null || name.isBlank() ? "Group" : clip(name.trim(), 40);
        gr.owner = meUuid;
        gr.members.add(meUuid);
        for (String u : friendsIn) if (!gr.members.contains(u) && gr.members.size() < GROUP_MAX) gr.members.add(u);
        gr.at = System.currentTimeMillis();
        synchronized (d) {
            d.groups.put(gr.id, gr);
            d.changed();
        }
        String chat = "g:" + gr.id;
        PhoneData.Msg n = new PhoneData.Msg();
        n.kind = "notice";
        n.text = "You created \"" + gr.name + "\"";
        n.at = System.currentTimeMillis();
        d.add(chat, n);
        JsonObject p = new JsonObject();
        p.addProperty("k", "gnew");
        deliver(chat, p, null);
        return chat;
    }

    static void renameGroup(String chat, String name) {
        PhoneData d = PhoneData.get();
        PhoneData.Group gr = d.group(chat);
        if (gr == null || name == null || name.isBlank()) return;
        gr.name = clip(name.trim(), 40);
        d.changed();
        PhoneData.Msg n = new PhoneData.Msg();
        n.kind = "notice";
        n.text = "You named the group \"" + gr.name + "\"";
        n.at = System.currentTimeMillis();
        d.add(chat, n);
        JsonObject p = new JsonObject();
        p.addProperty("k", "gname");
        deliver(chat, p, null);
    }

    static void addToGroup(String chat, List<String> add) {
        PhoneData d = PhoneData.get();
        PhoneData.Group gr = d.group(chat);
        if (gr == null) return;
        List<String> names = new ArrayList<>();
        synchronized (d) {
            for (String u : add) if (!gr.members.contains(u) && gr.members.size() < GROUP_MAX) {
                gr.members.add(u);
                names.add(d.name(u));
            }
            d.changed();
        }
        if (names.isEmpty()) return;
        PhoneData.Msg n = new PhoneData.Msg();
        n.kind = "notice";
        n.text = "You added " + String.join(", ", names);
        n.at = System.currentTimeMillis();
        d.add(chat, n);
        JsonObject p = new JsonObject();
        p.addProperty("k", "gadd");
        deliver(chat, p, null);
    }

    /** Leaves a group: the others are told, then it is gone from this phone. */
    static void leaveGroup(String chat) {
        PhoneData d = PhoneData.get();
        PhoneData.Group gr = d.group(chat);
        if (gr == null) return;
        JsonObject p = new JsonObject();
        p.addProperty("k", "gleave");
        action(() -> {
            deliverNow(chat, p, null);
            synchronized (d) {
                d.groups.remove(gr.id);
                List<PhoneData.Msg> msgs = d.chats.remove(chat);
                if (msgs != null) for (PhoneData.Msg m : msgs) if (m.voice != null) PhoneVoice.delete(m.voice);
                d.readUpTo.remove(chat);
                d.changed();
            }
        });
    }

    // ------------------------------------------------------------------ reactions

    static final List<String> REACTIONS = List.of("heart", "like", "haha", "wow", "sad", "fire");

    private static void reacted(String chat, String from, JsonObject p) {
        String ref = p.has("ref") ? p.get("ref").getAsString() : null;
        String e = p.has("e") ? p.get("e").getAsString() : "";
        if (!e.isEmpty() && !REACTIONS.contains(e)) return;
        PhoneData d = PhoneData.get();
        PhoneData.Msg target;
        synchronized (d) {
            target = d.find(chat, ref);
            if (target == null) return;
            if (target.reacts == null) target.reacts = new java.util.LinkedHashMap<>();
            if (e.isEmpty()) target.reacts.remove(from);
            else target.reacts.put(from, e);
            d.changed();
        }
        if (!e.isEmpty() && target.mine && !PhoneScreen.viewingChat(chat)) {
            String what = switch (e) {
                case "heart" -> "Loved";
                case "like" -> "Liked";
                case "haha" -> "Laughed at";
                case "wow" -> "Was amazed by";
                case "sad" -> "Felt sad about";
                default -> "Says fire to";
            };
            String q = PhoneApps.Messages.preview(target).replaceFirst("^You: ", "");
            String text = what + " \"" + (q.length() > 40 ? q.substring(0, 40) + "…" : q) + "\"";
            String title = PhoneData.isGroup(chat) ? d.name(from) + " · " + d.name(chat) : d.name(from);
            banners.add(new Banner(from, title, d.settings.previews ? text : "Reacted to your message", "react", System.currentTimeMillis(), chat));
            while (banners.size() > 6) banners.poll();
            if (d.settings.sounds && !d.settings.dnd) PhoneSounds.message();
        }
    }

    /** Puts your reaction on a message (the same one again takes it away) and tells the chat. */
    static void react(String chat, PhoneData.Msg target, String e) {
        if (target == null || target.key() == null) return;
        PhoneData d = PhoneData.get();
        String now;
        synchronized (d) {
            if (target.reacts == null) target.reacts = new java.util.LinkedHashMap<>();
            now = e.equals(target.reacts.get("me")) ? "" : e;
            if (now.isEmpty()) target.reacts.remove("me");
            else target.reacts.put("me", now);
            d.changed();
        }
        JsonObject p = new JsonObject();
        p.addProperty("k", "react");
        p.addProperty("ref", target.key());
        p.addProperty("e", now);
        deliver(chat, p, null);
    }

    private static String clip(String s, int max) {
        s = s.replaceAll("[\\u0000-\\u0008\\u000b-\\u001f\\u007f]", "");
        return s.length() > max ? s.substring(0, max) : s;
    }

    static void notify(String from, PhoneData.Msg m) {
        notify(from, from, m);
    }

    static void notify(String chat, String from, PhoneData.Msg m) {
        PhoneData d = PhoneData.get();
        if (PhoneScreen.viewingChat(chat)) return;
        boolean group = PhoneData.isGroup(chat);
        String text = switch (m.kind) {
            case "image" -> group ? "Sent a photo" : "Sent you a photo";
            case "missed" -> "Tried to call you";
            case "score" -> m.text;
            case "waypoint" -> group ? "Sent a waypoint" : "Sent you a waypoint";
            case "chess" -> "Wants to play chess";
            case "voice" -> "Voice message (" + PhoneVoice.clock(m.secs) + ")";
            default -> m.text;
        };
        if (!d.settings.previews) text = "New message";
        else if (group) text = d.name(from) + ": " + text;
        banners.add(new Banner(from, d.name(chat), text, m.kind, System.currentTimeMillis(), chat));
        while (banners.size() > 6) banners.poll();
        if (d.settings.sounds && !d.settings.dnd) PhoneSounds.message();
    }

    private static void queryHeld(class_310 mc) {
        try {
            JsonArray ids = new JsonArray();
            UUID me = mc.field_1724 == null ? null : mc.field_1724.method_5667();
            for (net.minecraft.class_742 p : mc.field_1687.method_18456()) {
                if (ids.size() >= 300) break;
                UUID u = p.method_5667();
                if (u.equals(me) || !hook.manager.HookUsers.uses(u)) continue;
                ids.add(u.toString().replace("-", ""));
            }
            if (ids.isEmpty() && !testMode()) {
                heldBy = Set.of();
                return;
            }
            if (testMode()) for (Friend f : friends) ids.add(f.uuid);
            JsonObject body = new JsonObject();
            body.add("uuids", ids);
            JsonObject res = post("/v1/ph/held", body, false);
            Set<UUID> out = new HashSet<>();
            for (JsonElement el : res.getAsJsonArray("held")) {
                String s = el.getAsString();
                out.add(UUID.fromString(s.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5")));
            }
            heldBy = out;
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ actions

    static void action(Runnable r) {
        ACTIONS.submit(() -> {
            try {
                r.run();
            } catch (Throwable ignored) {
            }
        });
    }

    /** Sends a friend request (by player name). The callback gets a short human answer. */
    public static void request(String name, Consumer<String> done) {
        action(() -> {
            try {
                JsonObject b = new JsonObject();
                b.addProperty("name", name.trim());
                JsonObject r = post("/v1/ph/request", b, true);
                String state = r.get("state").getAsString();
                done.accept(state.equals("friends") ? "You are friends now!" : "Request sent to " + (r.has("name") ? r.get("name").getAsString() : name));
                wake = true;
            } catch (Exception e) {
                done.accept(e.getMessage() == null ? "Could not send" : e.getMessage());
            }
        });
    }

    public static void respond(String uuid, boolean accept) {
        action(() -> {
            try {
                JsonObject b = new JsonObject();
                b.addProperty("uuid", uuid);
                b.addProperty("accept", accept);
                post("/v1/ph/respond", b, true);
                wake = true;
            } catch (Exception ignored) {
            }
        });
    }

    public static void unfriend(String uuid) {
        action(() -> {
            try {
                JsonObject b = new JsonObject();
                b.addProperty("uuid", uuid);
                post("/v1/ph/remove", b, true);
                wake = true;
            } catch (Exception ignored) {
            }
        });
    }

    public static void sendText(String to, String text) {
        JsonObject p = new JsonObject();
        p.addProperty("k", "text");
        p.addProperty("text", clip(text, 2000));
        PhoneData.Msg m = local("text", text);
        PhoneData.get().add(to, m);
        deliver(to, p, m);
    }

    public static void sendScore(String to, int score) {
        JsonObject p = new JsonObject();
        p.addProperty("k", "score");
        String text = "I scored " + score + " in Bee Line. Beat that!";
        p.addProperty("text", text);
        PhoneData.Msg m = local("score", text);
        PhoneData.get().add(to, m);
        deliver(to, p, m);
    }

    /** A waypoint for the friend's Maps app (older phones just show the text). */
    static void sendWaypoint(String to, PhoneMaps.Waypoint w) {
        JsonObject p = new JsonObject();
        p.addProperty("k", "waypoint");
        String text = "Waypoint: " + w.name + " (" + w.x + " / " + w.y + " / " + w.z + ")";
        p.addProperty("text", text);
        JsonObject wp = PhoneMaps.toJson(w);
        p.add("wp", wp);
        PhoneData.Msg m = local("waypoint", text);
        m.wp = wp.toString();
        PhoneData.get().add(to, m);
        deliver(to, p, m);
    }

    /** Sends a sealed payload that is not a chat message (chess moves). */
    static void sendRaw(String to, JsonObject payload, Runnable ok, Runnable failed) {
        action(() -> {
            try {
                Friend f = friend(to);
                if (f == null) throw new IllegalStateException("not a friend");
                String ct = PhoneCrypto.seal(identity().getPrivate(), f.pub, meUuid, to, payload.toString().getBytes(StandardCharsets.UTF_8));
                JsonObject b = new JsonObject();
                b.addProperty("to", to);
                b.addProperty("ct", ct);
                post("/v1/ph/send", b, true);
                ok.run();
            } catch (Exception e) {
                failed.run();
            }
        });
    }

    /** A pop-up from an app (chess), with the same banner, preview and sound settings as messages. */
    static void alert(String from, String text, String kind) {
        PhoneData d = PhoneData.get();
        banners.add(new Banner(from, d.name(from), d.settings.previews ? text : "New activity", kind, System.currentTimeMillis()));
        while (banners.size() > 6) banners.poll();
        if (d.settings.sounds && !d.settings.dnd) PhoneSounds.message();
    }

    static void sendMissed(String to) {
        JsonObject p = new JsonObject();
        p.addProperty("k", "missed");
        p.addProperty("text", "Missed call");
        deliver(to, p, null);
    }

    public static void sendPhoto(String to, Path file) {
        PhoneData.Msg m = local("image", "");
        m.img = file.getFileName().toString();
        PhoneData.get().add(to, m);
        action(() -> {
            try {
                byte[] jpg = PhoneMedia.jpegForSending(file);
                JsonObject p = new JsonObject();
                p.addProperty("k", "image");
                p.addProperty("img", Base64.getEncoder().encodeToString(jpg));
                deliverNow(to, p, m);
            } catch (Exception e) {
                m.state = 2;
                PhoneData.get().changed();
            }
        });
    }

    private static PhoneData.Msg local(String kind, String text) {
        PhoneData.Msg m = new PhoneData.Msg();
        m.mine = true;
        m.kind = kind;
        m.text = text;
        m.at = System.currentTimeMillis();
        m.state = 0;
        m.mid = newId();
        return m;
    }

    /** Sends a voice message (mu-law sound from PhoneVoice). */
    static void sendVoice(String to, byte[] ulaw) {
        String name = PhoneVoice.save(ulaw);
        if (name == null) return;
        PhoneData.Msg m = local("voice", "");
        m.voice = name;
        m.secs = Math.max(1, Math.round(ulaw.length / (float) PhoneVoice.RATE));
        PhoneData.get().add(to, m);
        deliver(to, voicePayload(m, ulaw), m);
    }

    private static JsonObject voicePayload(PhoneData.Msg m, byte[] ulaw) {
        JsonObject p = new JsonObject();
        p.addProperty("k", "voice");
        p.addProperty("text", "Voice message (" + PhoneVoice.clock(m.secs) + ")"); // what older phones show
        p.addProperty("voice", Base64.getEncoder().encodeToString(ulaw));
        p.addProperty("secs", m.secs);
        return p;
    }

    private static void deliver(String to, JsonObject payload, PhoneData.Msg m) {
        action(() -> deliverNow(to, payload, m));
    }

    private static void deliverNow(String to, JsonObject payload, PhoneData.Msg m) {
        if (m != null && m.mid != null) payload.addProperty("mid", m.mid);
        if (PhoneData.isGroup(to)) {
            // a group: the same message sealed for every member separately (the server never sees who is in it)
            PhoneData.Group gr = PhoneData.get().group(to);
            boolean ok = gr != null;
            if (gr != null) {
                payload.add("g", groupJson(gr));
                List<String> members;
                synchronized (PhoneData.get()) {
                    members = new ArrayList<>(gr.members);
                }
                for (String u : members) {
                    if (u.equals(meUuid)) continue;
                    Friend f = friend(u);
                    if (f == null) continue; // not your friend: your phone cannot write to them
                    try {
                        String ct = PhoneCrypto.seal(identity().getPrivate(), f.pub, meUuid, u, payload.toString().getBytes(StandardCharsets.UTF_8));
                        JsonObject b = new JsonObject();
                        b.addProperty("to", u);
                        b.addProperty("ct", ct);
                        post("/v1/ph/send", b, true);
                    } catch (Exception e) {
                        ok = false;
                    }
                }
            }
            if (m != null) {
                if (m.id == null) m.id = m.mid;
                m.state = ok ? 1 : 2;
            }
            PhoneData.get().changed();
            return;
        }
        try {
            Friend f = friend(to);
            if (f == null) throw new IllegalStateException("not a friend");
            String ct = PhoneCrypto.seal(identity().getPrivate(), f.pub, meUuid, to, payload.toString().getBytes(StandardCharsets.UTF_8));
            JsonObject b = new JsonObject();
            b.addProperty("to", to);
            b.addProperty("ct", ct);
            JsonObject r = post("/v1/ph/send", b, true);
            if (m != null) {
                m.id = r.get("id").getAsString();
                m.state = 1;
            }
        } catch (Exception e) {
            if (m != null) m.state = 2;
        }
        PhoneData.get().changed();
    }

    /** Sends a failed message again. */
    public static void retry(String to, PhoneData.Msg m) {
        m.state = 0;
        if ("image".equals(m.kind) && m.img != null) {
            Path f = PhoneData.photos().resolve(m.img);
            if (Files.exists(f)) {
                action(() -> {
                    try {
                        JsonObject p = new JsonObject();
                        p.addProperty("k", "image");
                        p.addProperty("img", Base64.getEncoder().encodeToString(PhoneMedia.jpegForSending(f)));
                        deliverNow(to, p, m);
                    } catch (Exception e) {
                        m.state = 2;
                    }
                });
                return;
            }
        }
        if ("voice".equals(m.kind)) {
            byte[] snd = PhoneVoice.read(m.voice);
            if (snd == null) {
                m.state = 2;
                return;
            }
            deliver(to, voicePayload(m, snd), m);
            return;
        }
        JsonObject p = new JsonObject();
        p.addProperty("k", m.kind);
        p.addProperty("text", m.text);
        if ("waypoint".equals(m.kind) && m.wp != null) p.add("wp", JsonParser.parseString(m.wp));
        deliver(to, p, m);
    }

    public static String safetyCode(String uuid) {
        Friend f = friend(uuid);
        if (f == null || meUuid == null) return "-";
        try {
            return PhoneCrypto.safetyCode(meUuid, PhoneCrypto.rawPublic(identity().getPublic()), uuid, f.pub);
        } catch (Exception e) {
            return "-";
        }
    }

    public static void verified(String uuid) {
        PhoneData d = PhoneData.get();
        synchronized (d) {
            d.keyChanged.remove(uuid);
            d.changed();
        }
        wake = true;
    }

    // ------------------------------------------------------------------ live socket

    private static void connectSocket() {
        wsConnecting = true;
        try {
            String url = base().replaceFirst("^http", "ws") + "/v1/ph/ws";
            http().newWebSocketBuilder().connectTimeout(Duration.ofSeconds(8)).buildAsync(URI.create(url), new Listener())
                .whenComplete((socket, err) -> {
                    wsConnecting = false;
                    if (err != null || socket == null) return;
                    ws = socket;
                    JsonObject hello = new JsonObject();
                    hello.addProperty("t", "hello");
                    hello.addProperty("token", token);
                    socket.sendText(hello.toString(), true);
                });
        } catch (Exception e) {
            wsConnecting = false;
        }
    }

    static void closeSocket() {
        WebSocket s = ws;
        ws = null;
        if (s != null) {
            try {
                s.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
            } catch (Exception ignored) {
            }
        }
    }

    static boolean socketReady() {
        return ws != null;
    }

    private static final Object SEND_LOCK = new Object();
    private static CompletionStage<WebSocket> sendChain;

    static void sendJson(JsonObject o) {
        WebSocket s = ws;
        if (s == null) return;
        synchronized (SEND_LOCK) {
            String txt = o.toString();
            sendChain = sendChain == null ? s.sendText(txt, true) : sendChain.thenCompose(w -> w.sendText(txt, true)).exceptionally(e -> null);
        }
    }

    /** Sends a call frame; dropped when the socket is busy (real-time data: late is useless). */
    static void sendFrame(byte[] frame) {
        WebSocket s = ws;
        if (s == null) return;
        synchronized (SEND_LOCK) {
            if (sendChain != null && !sendChain.toCompletableFuture().isDone()) {
                pending++;
                if (pending > 12) return;
            } else {
                pending = 0;
            }
            sendChain = sendChain == null ? s.sendBinary(ByteBuffer.wrap(frame), true) : sendChain.thenCompose(w -> w.sendBinary(ByteBuffer.wrap(frame), true)).exceptionally(e -> null);
        }
    }

    private static int pending;

    private static final class Listener implements WebSocket.Listener {
        private final StringBuilder text = new StringBuilder();
        private java.io.ByteArrayOutputStream bin = new java.io.ByteArrayOutputStream();

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            this.text.append(data);
            if (last) {
                String s = this.text.toString();
                this.text.setLength(0);
                try {
                    JsonObject m = JsonParser.parseString(s).getAsJsonObject();
                    String t = m.get("t").getAsString();
                    switch (t) {
                        case "mail", "friends" -> wake = true;
                        case "ready" -> wake = true;
                        default -> PhoneCall.signal(t, m);
                    }
                } catch (Exception ignored) {
                }
            }
            socket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket socket, ByteBuffer data, boolean last) {
            byte[] chunk = new byte[data.remaining()];
            data.get(chunk);
            this.bin.write(chunk, 0, chunk.length);
            if (last) {
                byte[] all = this.bin.toByteArray();
                this.bin = new java.io.ByteArrayOutputStream();
                PhoneCall.frame(all);
            }
            socket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
            if (ws == socket) ws = null;
            synchronized (SEND_LOCK) {
                sendChain = null;
            }
            if (code == 4001) token = null;
            PhoneCall.socketLost();
            return null;
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            if (ws == socket) ws = null;
            synchronized (SEND_LOCK) {
                sendChain = null;
            }
            PhoneCall.socketLost();
        }
    }
}
