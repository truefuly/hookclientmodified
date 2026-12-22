package hook.feature;

import corzbots.Server;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How the settings of the bots are laid out: a few that matter in clear words, the fine tuning under "More settings".
 * One line per topic: "Topic: Original Name = New Name | description; ...". Topics after "MORE" are the fine tuning.
 * In front of a name: $ only where the bots can buy, # only on DonutSMP, @ only on other servers, - never here.
 */
final class BotPages {
    /** Where a setting goes and what it is called there. */
    record Spot(String topic, String name, String text, boolean more, char when, int order) {
        boolean here() {
            return switch (this.when) {
                case '$' -> Server.buys();
                case '#' -> Server.donut();
                case '@' -> !Server.donut();
                case '%' -> !Server.donut() && Server.shop;
                case '-' -> false;
                default -> true;
            };
        }
    }

    private static final String SHOP_WORDS = """
        Auction House Words: %AH Title Word; %Price Keyword; %Confirm Yes Word; %Confirm No Word; %Confirm Title Word; %Next Page Word; %Already-Bought Word; %AH Search By = Search Names
        """;

    private static final Map<String, String> TEXT = Map.ofEntries(
        Map.entry("AutoAreaMiner", """
            Area: Corner 1: Feet = Corner 1 At My Feet; Corner 2: Feet = Corner 2 At My Feet
            Mining: Pickaxe | The tool you mine with. The bot finds the quickest way through the area for it; Place Blocks | Pillars up, bridges gaps and plugs lava and water
            MORE
            Corners: Corner 1; Corner 2; Corner 1: Looking = Corner 1 Where I Look; Corner 2: Looking = Corner 2 Where I Look
            Survival: Auto Eat; Gapple After Losing = Golden Apple After Losing; XP Repair | Mends your tool with XP bottles; Repair At
            Display: Show Area; Show Path; Notify When Done
            Fine Tuning: Sprint; Pause In GUI = Pause In Menus; Drill Name | Only needed when the bot does not find your drill by itself
            Hidden: -Reach; -Sweep Leftovers
            """),
        Map.entry("AutoBuilder", """
            Building: Auto Move = Walk By Itself; Mine Out Schematic = Remove Instead Of Build | Digs away every block the schematic covers
            Chests: Restock When Empty = Refill From Chests | Walks to a marked chest when it runs out of blocks; Mark Restock Bind = Mark Chest Key | Look at a chest and press this key
            Auction House: $Buy Materials; $Max Total Spend = Most In Total | Stops buying after this many coins, 0 = no limit
            MORE
            Aiming: Placement Mode = Camera | Normal turns your camera to every block. Aggressive leaves the camera to you; V2Speed = Fast Building | Quick, smooth aim and a click the moment the block is in view
            More Chests: Restock Walk Distance = Chest Distance; Clear Restock Marks = Forget All Chests; Show Restock Containers = Outline Marked Chests
            Preview: Show Preview; Preview Mode
            Buying: $Estimate Cost; $Spending Limit Per Item = Most Per Item | The most coins for one item, 0 = no limit; $Stockpile In Chests = Store Bought Blocks In Chests
            Staff: #Stop On Staff Nearby = Leave When Staff Is Near; #Staff Detect Range = Staff Distance
            """ + SHOP_WORDS + """
            Hidden: -Open Folder; -Teammates; -Refresh; -Show Materials; -Creative Materials Get; -Paste Schematic; -Preview Schematic; -Cancel Preview; -Capture Snapshot; -Origin: Player; -Origin: Looking; -Nudge X+; -Nudge X-; -Nudge Y+; -Nudge Y-; -Nudge Z+; -Nudge Z-; -Rotation; -Mirror; -Show Restock Labels; -Restock Render Distance; -Restock Outline Alpha; -Restock Label Scale; -Auto-Buy Key; -Stack Price Tolerance %; -Max Overbuy; -Price Is Per; -Buy Notifications; -Buy Temp Dirt; -Textured Preview; -Ghost Fill; -Render Correct; -Render Missing; -Render Incorrect; -Show Build Box; -Show Origin Marker; -Preview Preset; -Litematica Translucent Blocks; -Outline Strength; -Interior Clarity; -Interior Fade Radius; -Missing Through Walls; -Missing Opacity; -Wrong Block Opacity; -Wrong State Opacity; -Occluded Opacity; -Outlines; -Outline Width; -Layer Mode; -Rebuild Budget; -Airplace MultiAction; -Buy Click Spacing; -Buy Mode; -Logoff Delay; -Logoff Message; -Max AH Pages; -Max Price Jump x; -Prefer Stacks; -Preview Range; -Restock Temp Dirt; -Silent Piston Place; -Spending Limit Per Buy
            """),
        Map.entry("VillagerTradeBot", """
            Trading: Automation Mode = What It Does; Selection Mode = Which Villager; Navigation = Walk By Itself
            Chests: Auto Withdraw Materials = Take Materials From Chests; Auto Deposit Outputs = Put Results Into Chests
            MORE
            Emeralds: Auto Acquire Emeralds = Make Emeralds When Short; Emerald Source = Sell To; Sell Item = What To Sell; Emerald Reserve = Emeralds To Keep
            Items: Search Range = Villager Distance; Auto Drop Output = Throw Results Away | Drops what it bought, on your drop spot if you marked one
            Pausing: Pause When Moving = Pause When I Walk; Pause On Your GUI = Pause In Menus
            Display: Status Overlay = Status Card; Villager ESP = Mark Villagers
            Hidden: -Interaction Range; -Turn Speed; -Trade Delay; -Interaction Delay; -Retry Delay; -GUI Timeout; -Restock Check Delay
            """),
        Map.entry("AutoAuctionFlipper", """
            Flipping: Auto-Pick Items = Pick Items For Me; Items to Flip = Items | Which items to buy cheap and sell again; Mode | Flip buys and sells again, Snipe Only keeps what it buys, Analyze only reads prices
            Money: Min Profit / Item = Least Profit Per Item; Max Total Spend = Most In Total | Turns the bot off after this many coins, 0 = no limit
            Commands: @Search Command | How your server searches the auction house. {item} is the item name; @Sell Command | How your server lists an item. {price} is the price, {count} the amount
            MORE
            Prices: Max Unit Price = Most Per Item | Never pays more than this for one item, 0 = no limit; Min Return % = Least Profit %; Sales Tax %; Resell % = Sell At % Of The Price
            Tools: Scan Prices; Reset Profit; Notifications
            Words On Your Server: @Search By = Search Names; @AH Title Word; @Price Keyword; @Confirm Yes Word; @Confirm No Word; @Confirm Title Word; @Sell Confirm Slot; @Next Page Word; @Already-Bought Word; @Listed Word; @List-Fail Word
            Hidden: -Reference %; -Min Listings; -Price Is Per; -Max AH Pages; -Max Flips / Sweep; -Click Spacing; -Refresh Cooldown
            """),
        Map.entry("SpawnerProtect", """
            Alarm: Detect Range = Player Distance | How close a player must come; Ignore Friends
            MORE
            Mining: Spawner Range = Spawner Distance; Auto Tool = Pick Best Tool; #Sneak Mine = Take Whole Stacks | Crouches so each break takes 64 spawners of a stack
            Messages: Chat Feedback = Chat Messages; Logoff Message = Log Off Message
            Hidden: -Break Delay; -Rotate Speed; -Max Mine Time; -Pickup Wait
            """),
        Map.entry("AutoTpaHere", """
            Requests: Request Interval = Seconds Between Requests; Home Name | Your home inside the trap. Leave it empty for plain /home; Ignore Friends
            MORE
            Players: Player Cooldown = Minutes Per Player; Wait For Accept = Wait For An Answer; Skip Players; Wait After Death
            """),
        Map.entry("AutoElytraFinder", """
            Flight: Flight Altitude = Flight Height; Firework Minimum Count = Least Rockets | Lands safely when you have fewer
            Loot: Auto Store Elytra = Store Elytras | Puts them into a shulker box in your ender chest; Combat Shulkers = Fight Shulkers
            MORE
            Elytra: Auto Mending = Mend With XP Bottles; Minimum Elytra Durability = Least Elytra Durability; Fly Collected Elytra = Wear Found Elytras
            Display: Notifications; Status Card
            """),
        Map.entry("AutoElytraPilot", """
            Trip: Destination; Flight Height; Log Off On Arrival
            MORE
            Supplies: Auto Mending = Mend With XP Bottles; $Auto Buy Rockets = Buy Rockets; $Auto Buy XP Bottles = Buy XP Bottles; $Price Limit; $Trip Budget; $Rocket Stacks; $XP Bottle Stacks
            Display: Waypoint Line = Route Line; Status Card; Notifications
            """),
        Map.entry("RtpBaseAlert", """
            Teleports: #Region; Delay = Seconds Between Teleports
            When It Finds A Base: Flag Action = Then; Min Flags = Least Signs | How many signs of a base it needs
            Safety: Stop On Player = Stop When A Player Is Near
            MORE
            Players: TPAHere = Call Players; TPAHere Names = Players To Call
            Fine Tuning: #Every 10th = Every 10th Time; Anti Death = Leave On Low Health; Health = Leave At Health
            """),
        Map.entry("AnchorHunter", """
            Hunt: #Region; Stop After = Stop After Anchors; Ender Chest Stash = Store In Ender Chest
            Safety: Log Out If Caught = Log Off If Caught
            MORE
            Ways: Dig To Hidden Anchors; Pearl Travel = Use Ender Pearls
            Players: Player Range = Player Distance; Ignore Friends
            Display: Notifications; Status Card; Show Path
            """),
        Map.entry("CrystalPvpBot", """
            Fight: Playstyle | Terminator never lets go, Balanced is careful; Fight Range = Fight Distance; Combos; Use Anchors
            MORE
            Survival: Eat Gapples = Eat Golden Apples; Escape Pearls = Escape With Pearls; Protect Loot
            Fine Tuning: Turn Speed; Build Obsidian; Aggro Pearls = Chase With Pearls; Learn Opponents
            """),
        Map.entry("SwordPvpBot", """
            Fight: Playstyle; Fight Range = Fight Distance; Strafe = Circle Around Enemy
            MORE
            Fine Tuning: Turn Speed; Jump Reset = Less Knockback; Crit Hits = Critical Hits; Learn Opponents
            """));

    private static final Map<String, Map<String, Spot>> SPOTS = new HashMap<>();

    private BotPages() {
    }

    static Map<String, Spot> of(String bot) {
        return SPOTS.computeIfAbsent(bot, k -> {
            Map<String, Spot> out = new LinkedHashMap<>();
            boolean more = false;
            for (String line : TEXT.getOrDefault(bot, "").split("\n")) {
                line = line.trim();
                if (line.equals("MORE")) { more = true; continue; }
                int cut = line.indexOf(": ");
                if (cut < 0) continue;
                for (String part : line.substring(cut + 2).split("; ")) {
                    part = part.trim();
                    char when = "$#@%-".indexOf(part.charAt(0)) >= 0 ? part.charAt(0) : ' ';
                    if (when != ' ') part = part.substring(1);
                    String text = null;
                    int bar = part.indexOf(" | ");
                    if (bar > 0) { text = part.substring(bar + 3).trim(); part = part.substring(0, bar).trim(); }
                    int is = part.indexOf(" = ");
                    String from = is < 0 ? part : part.substring(0, is).trim();
                    out.put(from, new Spot(line.substring(0, cut), is < 0 ? from : part.substring(is + 3).trim(), text, more, when, out.size()));
                }
            }
            return out;
        });
    }
}
