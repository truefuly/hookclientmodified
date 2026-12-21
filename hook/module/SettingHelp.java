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
        "Visuals|Hat|The hat on your head",
        "Visuals|Who Wears It|Me: only you. Friends: also your friends. Everyone: every player near you",
        "Visuals|Own Hat Color|Dye the hat in your own color",
        "Visuals|Hat Color|The color of the hat",
        "Visuals|Custom Crosshair|Your own crosshair instead of the normal one",
        "Visuals|Crosshair Style|The shape of the crosshair",
        "Visuals|Crosshair Color|The color of the crosshair",
        "Visuals|Crosshair Size|How long the lines are",
        "Visuals|Crosshair Gap|Free space in the middle",
        "Visuals|Crosshair Thickness|How thick the lines are",
        "Visuals|Crosshair Outline|Dark edge, so you see it on every background",
        "Visuals|Moving Crosshair|Opens up while you run or jump",
        "Visuals|Color On Target|Changes color while you aim at someone in reach",
        "Visuals|Target Color|The color while you aim at someone",
        "Visuals|Cooldown Bar|Small bar until your weapon hits with full strength again",
        "Visuals|Jump Rings|Rings of light on the ground when you jump and land",
        "Visuals|Rings For|Only you, or every player near you",
        "Visuals|Ring Size|How wide the rings get",
        "Visuals|Ring Time|How long a ring stays, in seconds",
        "Visuals|Critical Particles|Clean particles on critical hits. Also works with particles turned off",
        "Visuals|Particle Style|What the particles look like",
        "Visuals|Every Hit|Also a few particles on normal hits",
        "Visuals|Particle Amount|How many particles a critical hit has",
        "Visuals|Trail|A ribbon of light behind you while you move",
        "Visuals|Trail Length|How long the ribbon stays, in seconds",
        "Visuals|Target Ring|A ring of light glides up and down around the one you hit",
        "Visuals|Rainbow|Rings, particles, trail and target ring in all colors",
        "Visuals|Main Color|First color of rings, particles, trail and target ring",
        "Visuals|Second Color|Second color, both flow into each other",
        "Custom Skys|Sky|Which sky you see, by day and by night",
        "Custom Skys|Light From The Sky|The world gets as bright as the sky you picked, also at night",
        "Custom Skys|Block Clouds|Keeps the block clouds of the game in the color of the sky",
        "Custom Skys|Also In The End|Uses the same sky in the End",
        "Custom Skys|Edit This Sky|Opens this sky in the editor as My Sky, so you can change it",
        "Custom Skys|Surprise Me|Rolls a new sky with colors that fit together",
        "Custom Skys|Top Color|The sky straight above you",
        "Custom Skys|Middle Color|The sky between top and horizon",
        "Custom Skys|Horizon Color|Where the sky meets the land, also the color of the fog",
        "Custom Skys|Middle Height|How high the middle color reaches",
        "Custom Skys|In The Sky|Sun, moon, planet or nothing",
        "Custom Skys|Sun / Moon Color|Color of the sun, moon or planet",
        "Custom Skys|Sun / Moon Size|How big it is",
        "Custom Skys|Direction|Where it stands: 0 north, 90 east, 180 south, 270 west",
        "Custom Skys|Height|How high it stands, 0 is the horizon",
        "Custom Skys|Moves With Time|It rises and sets with the time of the world",
        "Custom Skys|Glow Color|Color of the light around it",
        "Custom Skys|Glow|How strong the light around it is",
        "Custom Skys|Stars|How many stars shine, 0 is off",
        "Custom Skys|Star Size|How big the stars are",
        "Custom Skys|Shooting Stars|How often one flies by, 0 is off",
        "Custom Skys|Turning Speed|How fast the stars turn",
        "Custom Skys|Galaxy|Colored band of a galaxy, 0 is off",
        "Custom Skys|Galaxy Color|First color of the galaxy",
        "Custom Skys|Second Galaxy Color|Second color of the galaxy",
        "Custom Skys|Northern Lights|Waving lights in the sky, 0 is off",
        "Custom Skys|Lights Color|Color at the bottom of the lights",
        "Custom Skys|Second Lights Color|Color at the top of the lights",
        "Custom Skys|Painted Clouds|Soft clouds, 0 is off",
        "Custom Skys|Cloud Color|Color of the painted clouds",
        "Custom Skys|World Brightness|How bright the world is under this sky",
        "Kill Animation|UFO Abduction|A flying saucer pulls the body up its beam and zips away",
        "Kill Animation|Kung Fu Finisher|You finish them with a martial arts combo and a K.O.",
        "Kill Animation|Moon Rocket|A rocket is built around them, counts down and hits the moon",
        "Kill Animation|Pinata Smash|They become a pinata that you smash open with a bat",
        "Kill Animation|Brick Break|They turn into toy bricks and fall into a heap",
        "Kill Animation|Glass Shatter|They freeze into glass and burst into splinters",
        "Kill Animation|Gravestone|A gravestone with their name shoots out of the ground",
        "Kill Animation|Stardust|A ring of light turns them into stardust",
        "Kill Animation|Black Hole|A black hole pulls them in piece by piece",
        "Kill Animation|Lightning Strike|Lightning strikes them and they crumble to ash",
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
        "Fly|Fly Speed|How fast you fly. 0.1 = like creative",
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
