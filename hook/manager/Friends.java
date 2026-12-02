package hook.manager;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import hook.module.setting.BooleanSetting;
import hook.utils.EncryptedString;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_640;

/**
 * Your friends list (config/hook-friends.json). It is kept apart from the configs, so sharing or loading a config never
 * gives away or changes your friends. Modules ask {@link #skip} before they act on a player.
 */
public final class Friends {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hook-friends.json");
    private static final int MAX = 500;
    /** lower-case name -> friend */
    private static final TreeMap<String, Friend> ALL = new TreeMap<>();
    private static boolean loaded;

    public record Friend(String name, UUID id) {
    }

    private Friends() {
    }

    /** The switch every module that can leave friends alone gets. */
    public static BooleanSetting setting(boolean on, String description) {
        return new BooleanSetting(EncryptedString.of("Ignore Friends"), on).setDescription(EncryptedString.of(description));
    }

    public static boolean validName(String name) {
        return name != null && name.matches("[.*]?\\w{2,16}");
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            if (!Files.isRegularFile(FILE)) return;
            for (JsonElement e : JsonParser.parseString(Files.readString(FILE)).getAsJsonArray()) {
                JsonObject o = e.getAsJsonObject();
                String name = o.get("name").getAsString();
                if (!validName(name)) continue;
                ALL.put(key(name), new Friend(name, o.has("uuid") ? UUID.fromString(o.get("uuid").getAsString()) : null));
            }
        } catch (Exception e) {
            // keep the unreadable file instead of overwriting it with the next change
            System.err.println("Hook: couldn't read the friends list: " + e);
            try {
                Files.copy(FILE, FILE.resolveSibling("hook-friends.broken.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (Exception ignored) {
            }
        }
    }

    private static void save() {
        JsonArray a = new JsonArray();
        for (Friend f : ALL.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", f.name());
            if (f.id() != null) o.addProperty("uuid", f.id().toString());
            a.add(o);
        }
        try {
            ConfigLibrary.writeAtomic(FILE, a.toString());
        } catch (Exception e) {
            System.err.println("Hook: couldn't save the friends list: " + e);
        }
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static synchronized List<Friend> all() {
        load();
        return new ArrayList<>(ALL.values());
    }

    public static synchronized boolean is(String name) {
        load();
        return name != null && ALL.containsKey(key(name));
    }

    public static synchronized boolean is(class_1297 e) {
        load();
        return !ALL.isEmpty() && e instanceof class_1657 p && p != class_310.method_1551().field_1724 && matches(p.method_7334().name(), p.method_5667());
    }

    /** By name, or by account when a friend changed their name. */
    private static boolean matches(String name, UUID id) {
        if (ALL.containsKey(key(name))) return true;
        for (Friend f : ALL.values()) if (f.id() != null && f.id().equals(id)) return true;
        return false;
    }

    /** True when a module must leave this entity alone. */
    public static boolean skip(BooleanSetting ignore, class_1297 e) {
        return (ignore.getValue() || hook.module.modules.client.Hook.protectFriends.getValue()) && is(e);
    }

    /** The colour friends are shown in (RGB), or -1 for none. */
    public static int color(class_1297 e) {
        return hook.module.modules.client.Hook.colorFriends.getValue() && is(e) ? hook.module.modules.client.Hook.friendColor.getArgb() & 0xFFFFFF : -1;
    }

    /** Null when it worked, otherwise why not. */
    public static synchronized String add(String name, UUID id) {
        load();
        if (!validName(name)) return "That is not a valid player name.";
        class_310 mc = class_310.method_1551();
        if (name.equalsIgnoreCase(mc.method_1548().method_1676())) return "That's you.";
        if (ALL.containsKey(key(name))) return name + " is already your friend.";
        if (ALL.size() >= MAX) return "Your friends list is full.";
        if (id == null) for (class_640 info : online()) if (info.method_2966().name().equalsIgnoreCase(name)) {
            name = info.method_2966().name();
            id = info.method_2966().id();
            break;
        }
        ALL.put(key(name), new Friend(name, id));
        save();
        return null;
    }

    public static synchronized boolean remove(String name) {
        load();
        if (name == null || ALL.remove(key(name)) == null) return false;
        save();
        return true;
    }

    /** Adds or removes a player you clicked; also finds friends that changed their name. */
    public static synchronized void toggle(class_1657 p) {
        load();
        String name = p.method_7334().name();
        UUID id = p.method_5667();
        if (matches(name, id)) {
            ALL.values().removeIf(f -> f.name().equalsIgnoreCase(name) || id.equals(f.id()));
            save();
            say("§c- §f" + name + " §7is no longer your friend", true);
        } else {
            String problem = add(name, id);
            say(problem == null ? "§a+ §f" + name + " §7is now your friend" : "§c" + problem, true);
        }
    }

    /** Real players in the tab list, sorted, without yourself. */
    public static List<class_640> online() {
        class_310 mc = class_310.method_1551();
        List<class_640> out = new ArrayList<>();
        if (mc.method_1562() == null) return out;
        String me = mc.method_1548().method_1676();
        for (class_640 info : mc.method_1562().method_2880()) {
            String n = info.method_2966().name();
            if (validName(n) && !n.equalsIgnoreCase(me)) out.add(info);
        }
        out.sort(Comparator.comparing((class_640 i) -> key(i.method_2966().name())));
        return out;
    }

    private static void say(String text, boolean bar) {
        class_310 mc = class_310.method_1551();
        if (mc.field_1724 != null) mc.field_1724.method_7353(class_2561.method_43470(text), bar);
    }

    /** Called for every chat line you send. True = it was a .friend command and must not go to the server. */
    public static boolean onChat(String msg) {
        if (msg == null) return false;
        String[] p = msg.trim().split("\\s+");
        if (!p[0].equalsIgnoreCase(".friend") && !p[0].equalsIgnoreCase(".friends")) return false;
        String cmd = p.length > 1 ? p[1].toLowerCase(Locale.ROOT) : "list";
        String name = p.length > 2 ? p[2] : "";
        class_310.method_1551().execute(() -> {
            switch (cmd) {
                case "add" -> {
                    String problem = add(name, null);
                    say(problem == null ? "§a" + name + " is now your friend" : "§c" + problem, false);
                }
                case "remove", "del", "delete" -> say(remove(name) ? "§7" + name + " is no longer your friend" : "§c" + name + " is not on your friends list", false);
                case "list" -> {
                    List<String> names = new ArrayList<>();
                    for (Friend f : all()) names.add(f.name());
                    say(names.isEmpty() ? "§7No friends yet. Use §f.friend add <name>" : "§aFriends (" + names.size() + "): §f" + String.join(", ", names), false);
                }
                default -> say("§7.friend add <name>, .friend remove <name>, .friend list", false);
            }
        });
        return true;
    }
}
