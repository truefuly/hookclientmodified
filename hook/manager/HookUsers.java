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
        long nextPing = 0L;
        while (true) {
            try {
                class_310 mc = class_310.method_1551();
                if (enabled() && mc.method_1562() != null && mc.field_1724 != null) {
                    long now = System.currentTimeMillis();
                    if (now >= nextPing || pingNow) {
                        pingNow = false;
                        JsonObject ping = new JsonObject();
                        ping.addProperty("uuid", mc.field_1724.method_5667().toString());
                        String own = hook.feature.Character3dModule.sharedId();
                        if (own != null) ping.addProperty("character", own);
                        ConfigShare.post("/v1/hk/ping", ping);
                        nextPing = now + 120_000L;
                    }
                    JsonArray ids = new JsonArray();
                    for (class_640 e : mc.method_1562().method_2880()) {
                        if (ids.size() >= 300) break;
                        ids.add(e.method_2966().id().toString());
                    }
                    Set<UUID> found = new HashSet<>();
                    java.util.Map<UUID, String> chars = new java.util.HashMap<>();
                    if (!ids.isEmpty()) {
                        JsonObject ask = new JsonObject();
                        ask.add("uuids", ids);
                        JsonObject who = ConfigShare.post("/v1/hk/who", ask);
                        for (JsonElement u : who.getAsJsonArray("users")) {
                            found.add(uuidOf(u.getAsString()));
                        }
                        if (who.has("characters") && who.get("characters").isJsonObject()) {
                            for (java.util.Map.Entry<String, JsonElement> c : who.getAsJsonObject("characters").entrySet()) {
                                chars.put(uuidOf(c.getKey()), c.getValue().getAsString());
                            }
                        }
                    }
                    users = found;
                    characters = chars;
                    for (int i = 0; i < 30 && !pingNow; i++) Thread.sleep(1_000L);
                } else {
                    users = Set.of();
                    nextPing = 0L;
                    Thread.sleep(3_000L);
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                try {
                    Thread.sleep(60_000L);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }
}
