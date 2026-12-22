package hook.module;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where every module sits in the click GUI: its tab and the section inside the tab. Combat is split by the way you
 * fight (Sword, Mace, Crystal, Cart...), the other tabs by what the module is for. Modules not listed here keep the
 * tab they were registered in and land in "Other".
 */
public final class ModuleLayout {
    private record Spot(Category category, String sub) {
    }

    private static final Map<String, Spot> SPOTS = new HashMap<>();
    private static final Map<Category, List<String>> ORDER = new HashMap<>();

    static {
        tab(Category.COMBAT, "Sword", "Kill Aura", "Trigger Bot", "Aim Assist", "Auto Clicker", "HitBox", "Shield Breaker", "Movement Sync", "True Jump Reset", "Auto Web");
        tab(Category.COMBAT, "Mace", "Mace Swap", "Spear Macro", "Pearl Catch");
        tab(Category.COMBAT, "Crystal", "Crystal Optimizer", "Auto Crystal", "Triple Tap", "Anchor Macro", "Double Anchor");
        tab(Category.COMBAT, "Cart", "Xbow Cart", "Bow Cart");
        tab(Category.COMBAT, "Totem", "Auto Totem", "Hover Totem");

        // ESP: marks things in the world
        tab(Category.RENDER, "Players and Mobs", "Player ESP", "Nametags", "Mob ESP", "Logout Spots", "Clean Hitboxes", "Hit Glow");
        tab(Category.RENDER, "Items and Blocks", "Storage ESP", "Block ESP", "Item ESP", "Block Notifier");
        tab(Category.RENDER, "Fight Info", "Target HUD", "Trajectories", "Effect Timer", "Armor HUD");

        // Base Finder: clues that lead to bases
        tab(Category.DONUT, "Bases", "Base Finder", "Base Map", "Stash Finder");
        tab(Category.DONUT, "Signals", "Hidden Containers", "Activity Finder", "Visited Chunks");
        tab(Category.DONUT, "Underground", "Light Finder", "Tunnel Finder", "Placed Blocks");
        tab(Category.DONUT, "Traces", "Growth Finder", "Farm Finder", "Spawner Finder", "Portal Finder", "Entity Finder");
        tab(Category.DONUT, "World", "Chunk Borders", "Slime Chunks");
        tab(Category.DONUT, "Seed", "Seed Cracker");

        // Survival: moving, mining, staying alive
        tab(Category.MISC, "Movement", "Fly", "No Fall", "Creative");
        tab(Category.MISC, "Mining", "Auto Miner", "Auto Tool", "Anti Break", "Fast Use");
        tab(Category.MISC, "Staying Alive", "Auto Eat", "Auto Respawn", "Auto Breed");

        // Utility: small helpers
        tab(Category.AUTOMATION, "Server", "Auto Reconnect", "Auto Tpa", "XP Shop", "Crate Opener");
        tab(Category.AUTOMATION, "Privacy", "Name Protect", "Skin Protect", "Resource Blocker");
        tab(Category.AUTOMATION, "Tools", "Schematic Builder", "Phone", "Quick Utilities");

        tab(Category.BOTS, "Work", "Auto Builder", "Auto Area Miner", "Auto Villager Trade", "Auto Auction Flipper", "Spawner Protect", "Auto TPA Here");
        tab(Category.BOTS, "Scout", "Auto Elytra Finder", "Auto Elytra Pilot", "RTP Base Alert", "Anchor Hunter");
        tab(Category.BOTS, "Fight", "Crystal PvP Bot", "Sword PvP Bot");

        // Visuals: how the game and you look
        tab(Category.VISUALS, "Clear View", "Fullbright", "No Fog", "No Particles", "No Render", "Force Render");
        tab(Category.VISUALS, "Camera", "Freecam", "Freelook");
        tab(Category.VISUALS, "World", "Custom Skys", "custom-skys", "Block Overlay", "block-overlay");
        tab(Category.VISUALS, "You", "Visuals", "3D Character", "character-3d", "Kill Animation", "Halloween");
        tab(Category.VISUALS, "Hands", "Item Outline", "Swing Speed", "Custom Tools", "Custom Totem");

        tab(Category.CLIENT, "General", "HookVisuals", "Panic Button");
        tab(Category.CLIENT, "HUD", "HUD", "HUD Lyrics");
        tab(Category.CLIENT, "Music", "Music");
    }

    private static void tab(Category category, String sub, String... names) {
        for (String n : names) SPOTS.put(n.toLowerCase(java.util.Locale.ROOT), new Spot(category, sub));
        List<String> order = ORDER.computeIfAbsent(category, c -> new java.util.ArrayList<>());
        if (!order.contains(sub)) order.add(sub);
    }

    private ModuleLayout() {
    }

    /** Moves the module into its tab and section. Macros from the old Macros tab go to Utility › Server. */
    public static void apply(Module module) {
        Spot spot = SPOTS.get(module.getName().toString().toLowerCase(java.util.Locale.ROOT));
        if (spot != null) {
            module.setCategory(spot.category());
            module.setSub(spot.sub());
        } else if (module.getCategory() == Category.MACROS || module.getCategory() == Category.GLAZED) {
            module.setCategory(Category.AUTOMATION);
            module.setSub("Server");
        } else {
            module.setSub("Other");
        }
    }

    /** Position of the section inside its tab ("Other" last). */
    public static int subOrder(Module module) {
        List<String> order = ORDER.get(module.getCategory());
        int i = order == null ? -1 : order.indexOf(module.getSub());
        return i < 0 ? 999 : i;
    }
}
