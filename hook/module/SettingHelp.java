package hook.module;

import hook.module.setting.Setting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain-language help for every module setting, in one place.
 *
 * <p>Each entry is "Module|Setting|Description". A setting written as "-Setting" is fine-tuning: it moves behind the
 * module's "More Settings" switch so the first view only shows what most players need. An empty description keeps
 * the one the module already has. Setting names are never changed here, so saved configs keep working.
 */
public final class SettingHelp {
    private static final String[] TABLE = {
        // Combat
        "Shield Breaker|Only Players|Only reacts when you hit a player, not mobs",
        "Shield Breaker|-Consistency|",
        "Movement Sync|Inner Range|How close (in blocks) you try to stay to your target",
        "Movement Sync|-Neutral Mode|",
        "Movement Sync|-Movement Equalizer|",
        "Movement Sync|-Equalizer Range|",
        "Mace Swap|Preferred Mace|Which mace it takes when you have more than one",
        "Mace Swap|Only Players|Only swaps when you hit a player, not mobs",
        "Mace Swap|Switch Back|Goes back to the item you held after the hit",
        "Anchor Macro|Totem Slot|Hotbar slot (1-9) where your totem is; it switches there after the blast",
        "Double Anchor|Totem Slot|Hotbar slot (1-9) where your totem is; it switches there after the blast",
        "Pearl Catch|-Max Pitch|",
        "Hover Totem|-Auto Switch To Totem|",
        "Trigger Bot|-Only Crit|",
        // Visuals
        "Clean Hitboxes|Player Color|Colour of player hitboxes",
        "Clean Hitboxes|Hostile Color|Colour of hostile mob hitboxes",
        "Clean Hitboxes|Passive Color|Colour of animal and villager hitboxes",
        "Clean Hitboxes|Item Color|Colour of dropped item hitboxes",
        "Clean Hitboxes|Projectile Color|Colour of arrow, pearl and trident hitboxes",
        "Clean Hitboxes|Other Color|Colour of every other hitbox",
        "Hit Glow|Glow Color|Colour of the glow",
        "Hit Glow|-Blink Before Fading|",
        "Hit Glow|-Ignored Players|",
        "Player ESP|Custom Color|Colour used when Color is set to Custom",
        "Target HUD|X|Left/right position on the screen",
        "Target HUD|Y|Up/down position on the screen",
        "Target HUD|-X|",
        "Target HUD|-Y|",
        "Target HUD|-Fade Speed|",
        "Trajectories|Color|Colour of the flight path",
        "Trajectories|Hit Color|Colour of the spot where it will hit",
        "Trajectories|-Line Width|",
        "Trajectories|-Hit Color|",
        "Nametags|-Hostile Mobs|",
        "Nametags|-Passive Mobs|",
        "Nametags|-Dropped Items|",
        "No Fog|Fog Color|Colour the remaining fog gets",
        "Freecam|Speed|How fast the camera flies",
        "Freecam|Scroll Sensitivity|How much the mouse wheel changes the speed",
        "Freecam|Keep Walking|Your real player keeps walking if you were holding the walk keys",
        "Freecam|Keep Jumping|Your real player keeps jumping if you were holding space",
        "Freecam|Keep Sneaking|Your real player keeps sneaking if you were holding shift",
        "Freecam|-Scroll Sensitivity|",
        "Freecam|-Keep Walking|",
        "Freecam|-Keep Jumping|",
        "Freecam|-Keep Sneaking|",
        "Chunk Borders|-Height|",
        "Chunk Borders|-Height Rings|",
        "Chunk Borders|-Line Width|",
        "Chunk Borders|-Through Walls|",
        "Freelook|Distance|How far the camera is away from you",
        "Freelook|Sensitivity|Mouse speed while you look around",
        "Freelook|Zoom Sensitivity|How much the mouse wheel zooms in and out",
        "Freelook|Through Walls|The camera goes through blocks instead of stopping at them",
        "Freelook|Invert Y|Flips up and down mouse movement",
        "Freelook|Keep Player Head Still|Your player's head stays still while you look around",
        "Freelook|-Zoom Sensitivity|",
        "Freelook|-Invert Y|",
        "Freelook|-Keep Player Head Still|",
        "Block Overlay|Style|Outline, filled, or both",
        "Block Overlay|Color Mode|One colour, a gradient of two colours, or the client theme",
        "Block Overlay|Color|Main colour",
        "Block Overlay|Second Color|Second colour, used by the gradient",
        "Block Overlay|Flow|The colours slowly move around the block",
        "Block Overlay|Fill Opacity|How solid the fill is",
        "Block Overlay|Width|Thickness of the outline",
        "Block Overlay|Glow|Soft glow around the outline",
        "Block Overlay|Smooth|Slides smoothly from block to block",
        "Block Overlay|Smooth Speed|How fast it slides",
        "Block Overlay|Mining Progress|The fill grows while you mine the block",
        "Block Overlay|Face Only|Only the side of the block you look at",
        "Block Overlay|See Through|Visible through other blocks",
        "Block Overlay|-Second Color|",
        "Block Overlay|-Flow|",
        "Block Overlay|-Width|",
        "Block Overlay|-Smooth Speed|",
        "Block Overlay|-Face Only|",
        "Block Overlay|-See Through|",
        "Custom Skys|Theme|The look of the sky",
        "Custom Skys|Sky Color|Night sky colour (Custom theme)",
        "Custom Skys|Sunset Color|Sunset colour (Custom theme)",
        "Custom Skys|Aurora Color|Aurora colour (Custom theme)",
        "Custom Skys|Stars|Shows stars at night",
        "Custom Skys|Aurora|When the aurora (northern lights) is shown",
        "Custom Skys|Nether & End|Also uses the custom sky in the Nether and the End",
        "Kill Animation|UFO Invasion|A flying saucer pulls the victim up its beam and zips away",
        "Kill Animation|Car Ran You Over|You race in with a sports car, hit the victim, drift and drive over them",
        "Kill Animation|Kung Fu Showdown|You finish the victim with a martial arts combo and a K.O.",
        "Kill Animation|Rocket To The Moon|A rocket is built around the victim, counts down and hits the moon",
        "Kill Animation|Pinata Party|The victim becomes a pinata that you smash open with a bat",
        "Kill Animation|Order|Random, or one after the other. Only the effects that are on are used",
        "Kill Animation|Whose Kills|Mine: only your kills. Everyone: every death near you",
        "Kill Animation|Mobs Too|Also plays when you kill a mob",
        "Kill Animation|Volume|How loud the effects are",
        "Kill Animation|-Detail|How many particles. Lower = more FPS",
        "Kill Animation|-Camera Shake|Hits and explosions shake the picture. Your aim does not move",
        "Kill Animation|-Hide Dead Body|Hides the falling body while the animation plays",
        "Kill Animation|Preview Key|Shows the next effect in front of you, without a kill",
        "3D Character|Character|Which character replaces your player model",
        "3D Character|Detail|Model quality. Lower = more FPS",
        "3D Character|Held Items|Shows the items in the character's hands",
        "3D Character|Open Characters Folder|Opens the folder where you can add your own characters",
        "Item Outline|Color|Colour of the outline",
        "Item Outline|Rainbow Speed|How fast the rainbow moves",
        "Item Outline|Thickness|How thick the outline is",
        "Item Outline|-Rainbow Speed|",
        "Item Outline|-Fade|",
        "HUD Lyrics|Coordinates|Where the lyrics sit on the screen",
        "HUD Lyrics|Cinematic fade|Lines fade in and out smoothly",
        "HUD Lyrics|Soft shadow|A soft shadow behind the text",
        "HUD Lyrics|Bounce|A small bounce on every new line",
        "Fly|Fly Speed|How fast you fly. 1 = normal",
        // Finders
        "Block ESP|Blocks|Tick the blocks you want to see, each with its own colour",
        "Block Notifier|Blocks To Find|Blocks that trigger an alert when a chunk with them loads",
        "Block Notifier|Notification Mode|Where you get told: chat, a popup, or both",
        "Block Notifier|Disconnect On Find|Leaves the server as soon as one is found",
        "Block Notifier|Notifications|Shows a message when one is found",
        "Block Notifier|Webhook Enabled|Also sends every find to a Discord webhook",
        "Block Notifier|Webhook URL|The Discord webhook link",
        "Block Notifier|Self Ping|Pings you in the Discord message",
        "Block Notifier|Discord ID|Your Discord user ID, for the ping",
        "Block Notifier|Show ESP|Highlights the found blocks in the world",
        "Block Notifier|Alpha|How see-through the highlight is",
        "Block Notifier|Outlines|Draws an outline around found blocks",
        "Block Notifier|Tracers|Lines from your crosshair to the found blocks",
        "Block Notifier|Only Render New|Only highlights blocks in chunks that loaded after you turned it on",
        "Block Notifier|Render Distance|Only highlights blocks closer than this (blocks)",
        "Block Notifier|-Disconnect On Find|",
        "Entity Clues|Color|Colour of the boxes",
        "Entity Clues|Item Frames & Armor Stands|Marks item frames and armor stands",
        "Entity Clues|Tamed / Named / Leashed|Pets, mobs with a name tag and mobs on a lead",
        "Entity Clues|Animal Farms|Many animals of one kind close together",
        "Entity Clues|Crystals, Boats, Carts|End crystals and parked boats or minecarts",
        "Light ESP|Color|Colour of the boxes",
        "Portal ESP|Color|Colour of the boxes",
        "Amethyst ESP|Color|Colour of the boxes",
        "Growth Detector|Color|Colour of the boxes and chunks",
        "Kelp ESP|Color|Colour of the boxes",
        "New Chunks|New Color|Colour of new chunks (nobody was here)",
        "New Chunks|Old Color|Colour of old chunks (someone was here)",
        "New Chunks|Fill Opacity|How solid the layer is",
        "Bedrock ESP|Minimum Void Size|Smallest gap (in blocks) that gets shown",
        "Bedrock ESP|Color|Colour of the gaps",
        "Bedrock ESP|Chat Feedback|Chat message when a gap is found",
        "Deepslate Rotation ESP|Blocks|Blocks that are checked",
        "Tunnel ESP|Blocks|Blocks that are shown",
        // Utility
        "Auto Tool|Anti Break|Never uses a tool that is about to break",
        "Auto Tool|Anti Break Percentage|Durability (%) at which a tool is not used anymore",
        "Auto Tool|-Anti Break Percentage|",
        "Auto Tool|-Legit|",
        "Auto Miner|Block|The block it places and breaks",
        "Fast Use|-Delay|",
        "Name Protect|Fake Name|The name shown instead of yours",
        "Auto Tpa|Mode|TPA: you go to them. TPAHERE: they come to you",
        "Auto Tpa|Delay|Random wait between requests (seconds)",
        "Auto Tpa|Player|Name of the player who gets the requests",
        "Schematic Builder|Unmark All Storage|Forgets all chests you marked as storage",
        "Schematic Builder|Show Missing Materials|Lists in chat which blocks you still need",
        "Schematic Builder|-Hologram Range|",
        "Schematic Builder|-Hologram Box|",
        "Schematic Builder|-Keep Hotbar Slots|",
        "Schematic Builder|-Finish Sound|",
        "Schematic Builder|-Max Fall|",
        "Schematic Builder|-Pause Below Health|",
        "Schematic Builder|-Eat Below Hunger|",
        "Schematic Builder|-Save Tools|",
        "Schematic Builder|-Auto Mend|",
        "Schematic Builder|-Clear Area|",
        "Schematic Builder|-Break Obstacles|",
        "Schematic Builder|-Remove Scaffolding|",
        "Schematic Builder|-Redstone Last|",
        "Schematic Builder|-Anticheat Safe|",
        "Schematic Builder|-Light Up Area|",
        "Schematic Builder|-Defend Yourself|",
        "Light ESP|-Night-Only Spots|",
        "Light ESP|-Light Numbers|",
        "Auto Breed|-Range|",
        "Auto Reconnect|-Max Attempts|",
        "Quick Utilities|-Blur|",
        "Quick Utilities|-Sounds|",
    };

    /** Settings shared by every ESP that uses the common style block: only the basics stay in front. */
    private static final String[] STYLE_EXTRAS = {
        "Outline Opacity", "Outline Width", "Glow Strength", "Pulse", "Distance Fade", "Box Size", "Tracer Width", "Tracer Opacity",
    };

    private static Map<String, List<String[]>> byModule;

    private SettingHelp() {
    }

    private static Map<String, List<String[]>> table() {
        if (byModule == null) {
            byModule = new HashMap<>();
            for (String row : TABLE) {
                String[] p = row.split("\\|", 3);
                byModule.computeIfAbsent(p[0], k -> new ArrayList<>()).add(p);
            }
        }
        return byModule;
    }

    public static void apply(Module module) {
        String name = String.valueOf(module.getName());
        List<Setting> settings = module.getSettings();
        boolean hasColorMode = find(settings, "Color Mode") != null;
        List<Setting> hide = new ArrayList<>();
        for (String[] p : table().getOrDefault(name, List.of())) {
            boolean advanced = p[1].startsWith("-");
            Setting s = find(settings, advanced ? p[1].substring(1) : p[1]);
            if (s == null) continue;
            if (!p[2].isEmpty()) s.setDescription(p[2]);
            if (advanced) hide.add(s);
        }
        boolean styled = find(settings, "Outline Opacity") != null && find(settings, "Glow Strength") != null;
        if (styled) {
            for (String extra : STYLE_EXTRAS) {
                Setting s = find(settings, extra);
                if (s != null && !hide.contains(s)) hide.add(s);
            }
        }
        for (Setting s : settings) {
            if (s.getDescription() != null) continue;
            String n = String.valueOf(s.getName());
            if (n.equals("Style")) s.setDescription("How it looks");
            else if (n.equals("Color") && hasColorMode) s.setDescription("Colour used when Color Mode is Static");
            else if (n.endsWith("Color")) s.setDescription("Colour of " + n.substring(0, n.length() - 5).trim().toLowerCase() + (n.equals("Color") ? "the highlight" : ""));
        }
        module.hideAdvanced(hide.toArray(new Setting[0]));
    }

    private static Setting find(List<Setting> settings, String name) {
        for (Setting s : settings) {
            if (name.equals(String.valueOf(s.getName()))) return s;
        }
        return null;
    }
}
