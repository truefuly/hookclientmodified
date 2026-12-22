package hook.manager;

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
 * Who else runs HookVisuals and which 3D character they wear. Every player keeps a small card on free public relays
 * (see hook.phone.PhoneLink), signed with the certificate Minecraft itself has for the account, so nobody can pose
 * as somebody else. This class only says who is around and reads their cards.
 */
public final class HookUsers {
    private static final class_2583 ICON_STYLE = class_2583.field_24360.method_27704(new class_11719.class_11721(class_2960.method_60655("hook", "icons")));
    private static volatile Set<UUID> users = Set.of();
    private static final Set<UUID> testUsers = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final String TEST_CHARACTER = System.getProperty("hook.carttest") == null ? null : System.getProperty("hook.linkCharacter");
    private static Thread thread;
    private static volatile java.util.Map<UUID, String> characters = java.util.Map.of();
    private static final java.util.Map<UUID, String> testCharacters = new java.util.concurrent.ConcurrentHashMap<>();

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

    /** Tell the others now (your character changed). */
    public static void pingSoon() {
        synchronized (LOCK) {
            LOCK.notifyAll();
        }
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

    public static synchronized void start() {
        if (thread != null) return;
        thread = new Thread(HookUsers::run, "HookVisuals users");
        thread.setDaemon(true);
        thread.start();
    }

    private static final Object LOCK = new Object();

    private static boolean playing(class_310 mc) {
        return enabled() && mc.method_1562() != null && mc.field_1724 != null;
    }

    private static void run() {
        while (true) {
            try {
                class_310 mc = class_310.method_1551();
                if (playing(mc)) {
                    hook.phone.PhoneLink.around(around(mc), TEST_CHARACTER != null ? TEST_CHARACTER : hook.feature.Character3dModule.sharedId());
                    take(hook.phone.PhoneLink.players());
                } else if (!users.isEmpty()) take(java.util.Map.of());
                synchronized (LOCK) {
                    LOCK.wait(1000L);
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                try {
                    Thread.sleep(5000L);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private static Set<UUID> around(class_310 mc) {
        Set<UUID> ids = new HashSet<>();
        net.minecraft.class_634 net = mc.method_1562();
        if (net == null) return ids;
        for (class_640 e : java.util.List.copyOf(net.method_2880())) {
            if (ids.size() >= 300) break;
            ids.add(e.method_2966().id());
        }
        String test = System.getProperty("hook.carttest") == null ? null : System.getProperty("hook.linkPeer");
        if (test != null) ids.add(UUID.fromString(test));
        return ids;
    }

    private static void take(java.util.Map<UUID, String> who) {
        java.util.Map<UUID, String> chars = new java.util.HashMap<>();
        who.forEach((u, c) -> {
            if (!c.isEmpty()) chars.put(u, c);
        });
        users = Set.copyOf(who.keySet());
        if (chars.equals(characters)) return;
        if (System.getProperty("hook.carttest") != null) System.out.println("CARTTEST characters " + System.currentTimeMillis() + " " + chars.values());
        characters = chars;
        // the models of a few of them are loaded now, not when you first look at them
        Set<String> few = new HashSet<>();
        UUID me = class_310.method_1551().method_1548().method_44717();
        for (java.util.Map.Entry<UUID, String> c : chars.entrySet()) if (!c.getKey().equals(me) && few.size() < 4) few.add(c.getValue());
        if (!few.isEmpty()) class_310.method_1551().execute(() -> hook.feature.Character3dModule.expect(few));
    }
}
