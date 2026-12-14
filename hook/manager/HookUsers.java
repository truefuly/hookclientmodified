package hook.manager;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.class_11719;
import net.minecraft.class_2561;
import net.minecraft.class_2583;
import net.minecraft.class_2960;
import net.minecraft.class_310;
import net.minecraft.class_5250;
import net.minecraft.class_640;

/**
 * Who else runs HookVisuals: the client tells the HookVisuals server its own Minecraft UUID every two minutes
 * and asks which of the players in the tab list did the same. Those players get the HK icon next to their name
 * tag and in the tab list. Only UUIDs are sent, nothing else.
 */
public final class HookUsers {
    private static final class_2583 ICON_STYLE = class_2583.field_24360.method_27704(new class_11719.class_11721(class_2960.method_60655("hook", "icons")));
    private static volatile Set<UUID> users = Set.of();
    private static final Set<UUID> testUsers = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static Thread thread;
    private static volatile java.util.Map<UUID, String> characters = java.util.Map.of();
    private static final java.util.Map<UUID, String> testCharacters = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile boolean pingNow;

    private HookUsers() {
    }

    public static boolean enabled() {
        if (hook.feature.AntiScreenshareModule.CLEAN_PASS) return false;
        try {
            return hook.module.modules.client.Hook.hookBadge.getValue();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean uses(UUID id) {
        if (id == null || hook.feature.AntiScreenshareModule.CLEAN_PASS || !enabled()) return false;
        if (thread == null) start();
        class_310 mc = class_310.method_1551();
        if (mc.field_1724 != null && id.equals(mc.field_1724.method_5667()) || users.contains(id) || testUsers.contains(id)) {
            hook.feature.AntiScreenshareModule.drew(true);
            return true;
        }
        return false;
    }

    /** The HK icon followed by a space, to put in front of a name. */
    public static class_5250 icon() {
        return class_2561.method_43473().method_10852(class_2561.method_43470("\ue000").method_10862(ICON_STYLE)).method_10852(class_2561.method_43470(" "));
    }

    /** name with the icon in front when this player runs HookVisuals, otherwise name itself. */
    public static class_2561 tag(UUID id, class_2561 name) {
        if (name == null || !uses(id)) return name;
        return icon().method_10852(name);
    }

    /** The built-in 3D character this HookVisuals player wears, or null. */
    public static String character(UUID id) {
        if (id == null || !uses(id)) return null;
        String t = testCharacters.get(id);
        return t != null ? t : characters.get(id);
    }

    /** Tell the server soon (your character changed). */
    public static void pingSoon() {
        pingNow = true;
    }

    /** Tests only: gives a player a character. */
    public static void testCharacter(UUID id, String character) {
        testUsers.add(id);
        testCharacters.put(id, character);
    }

    /** Tests only: marks a player as a HookVisuals user. */
    public static void testAdd(UUID id) {
        testUsers.add(id);
    }

    private static UUID uuidOf(String s) {
        return UUID.fromString(s.contains("-") ? s : s.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
    }

    public static synchronized void start() {
        if (thread != null) return;
        thread = new Thread(HookUsers::run, "HookVisuals users");
        thread.setDaemon(true);
        thread.start();
    }

    private static void run() {
        long nextPing = 0L, wait = 5_000L;
        UUID told = null;
        while (true) {
            try {
                class_310 mc = class_310.method_1551();
                if (enabled() && mc.method_1562() != null && mc.field_1724 != null) {
                    long now = System.currentTimeMillis();
                    UUID me = mc.field_1724.method_5667();
                    if (now >= nextPing || pingNow || !me.equals(told)) {
                        pingNow = false;
                        JsonObject ping = new JsonObject();
                        ping.addProperty("uuid", me.toString());
                        String own = hook.feature.Character3dModule.sharedId();
                        if (own != null) ping.addProperty("character", own);
                        ConfigShare.post("/v1/hk/ping", ping);
                        told = me;
                        nextPing = now + 120_000L;
                    }
                    Set<UUID> around = around(mc);
                    if (around.isEmpty()) {
                        take(new JsonObject());
                        sig = "";
                        Thread.sleep(500L);
                    } else watch(mc, around);
                    wait = 5_000L;
                } else {
                    users = Set.of();
                    characters = java.util.Map.of();
                    sig = "";
                    nextPing = 0L;
                    Thread.sleep(500L);
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                // the server does not answer right now. asks less and less often, so nobody floods it
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException e) {
                    return;
                }
                wait = Math.min(60_000L, wait * 2);
            }
        }
    }

    private static String sig = "";

    private static Set<UUID> around(class_310 mc) {
        Set<UUID> ids = new HashSet<>();
        net.minecraft.class_634 net = mc.method_1562();
        if (net == null) return ids;
        for (class_640 e : net.method_2880()) {
            if (ids.size() >= 300) break;
            ids.add(e.method_2966().id());
        }
        return ids;
    }

    /**
     * One question to the server, answered the moment one of these players joins, changes or leaves their 3D
     * character. Asked again at once when other players are around or your own character changed.
     */
    private static void watch(class_310 mc, Set<UUID> around) throws Exception {
        JsonArray ids = new JsonArray();
        for (UUID u : around) ids.add(u.toString());
        JsonObject ask = new JsonObject();
        ask.add("uuids", ids);
        ask.addProperty("sig", sig);
        long at = System.currentTimeMillis();
        java.util.concurrent.CompletableFuture<JsonObject> answer = ConfigShare.postLater("/v1/hk/watch", ask, 40);
        while (true) {
            try {
                JsonObject who = answer.get(250L, java.util.concurrent.TimeUnit.MILLISECONDS);
                take(who);
                sig = who.has("sig") ? who.get("sig").getAsString() : "";
                long rest = 700L - (System.currentTimeMillis() - at);
                if (rest > 0) Thread.sleep(rest);
                return;
            } catch (java.util.concurrent.TimeoutException e) {
                boolean late = System.currentTimeMillis() - at > 1_500L;
                if (pingNow || mc.field_1724 == null || late && !around(mc).equals(around)) {
                    answer.cancel(true);
                    return;
                }
            }
        }
    }

    private static void take(JsonObject who) {
        Set<UUID> found = new HashSet<>();
        java.util.Map<UUID, String> chars = new java.util.HashMap<>();
        if (who.has("users")) {
            for (JsonElement u : who.getAsJsonArray("users")) found.add(uuidOf(u.getAsString()));
        }
        if (who.has("characters") && who.get("characters").isJsonObject()) {
            for (java.util.Map.Entry<String, JsonElement> c : who.getAsJsonObject("characters").entrySet()) {
                chars.put(uuidOf(c.getKey()), c.getValue().getAsString());
            }
        }
        users = found;
        if (System.getProperty("hook.carttest") != null && !chars.equals(characters)) System.out.println("CARTTEST characters " + System.currentTimeMillis() + " " + chars.values());
        characters = chars;
        if (chars.isEmpty()) return;
        // the models of a few of them are loaded now, not when you first look at them
        Set<String> few = new HashSet<>();
        UUID me = class_310.method_1551().method_1548().method_44717();
        for (java.util.Map.Entry<UUID, String> c : chars.entrySet()) if (!c.getKey().equals(me) && few.size() < 4) few.add(c.getValue());
        class_310.method_1551().execute(() -> hook.feature.Character3dModule.expect(few));
    }
}
