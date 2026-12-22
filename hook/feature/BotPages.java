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
            Area: Corner 1; Corner 2; Corner 1: Feet = Corner 1 At My Feet; Corner 2: Feet = Corner 2 At My Feet; Corner 1: Looking = Corner 1 Where I Look; Corner 2: Looking = Corner 2 Where I Look
            Mining: Place Blocks | Pillars up, bridges gaps and plugs lava and water; Sprint; Auto Eat; XP Repair | Mends your tool with XP bottles
            MORE
            Fine Tuning: Layer Height; Pass Width; Reach; Sweep Leftovers; Repair At; Gapple After Losing = Golden Apple After Losing; Pause In GUI = Pause In Menus
            Drill: #Drill Name
            Display: Show Area; Show Path; Notify When Done
            """),
        Map.entry("AutoBuilder", """
            Building: Auto Move = Walk By Itself; V2Speed = Fast Building | Quick, smooth aim and a click the moment the block is in view; Mine Out Schematic = Remove Instead Of Build | Digs away every block the schematic covers; Placement Mode = Camera | Normal turns your camera to every block. Aggressive leaves the camera to you
            Chests: Restock When Empty = Refill From Chests | Walks to a marked chest when it runs out of blocks; Mark Restock Bind = Mark Chest Key | Look at a chest and press this key; Restock Walk Distance = Chest Distance; Clear Restock Marks = Forget All Chests
            Auction House: $Buy Materials; $Estimate Cost; $Spending Limit Per Item = Most Per Item | The most coins for one item, 0 = no limit; $Max Total Spend = Most In Total | Stops buying after this many coins, 0 = no limit
            Safety: #Stop On Staff Nearby = Leave When Staff Is Near
            MORE
            Preview: Show Preview; Preview Mode; Preview Range; Show Restock Containers = Outline Marked Chests
            Fine Tuning: Airplace MultiAction = Several Blocks At Once | Plain full blocks go down one after another without waiting for the server; Silent Piston Place = Quick Pistons | Places pistons, observers and barrels from any side; Restock Temp Dirt = Dirt From Chests | Also takes this much dirt for pillars
            Buying: $Buy Mode; $Stockpile In Chests = Store Bought Blocks In Chests; $Spending Limit Per Buy = Most Per Purchase; $Max Price Jump x = Most Times The Cheapest Price; $Prefer Stacks; $Max AH Pages = Pages To Read; $Buy Click Spacing = Click Delay
            Staff: #Staff Detect Range = Staff Distance; #Logoff Delay = Log Off Delay; #Logoff Message = Log Off Message
            """ + SHOP_WORDS + """
            Hidden: -Open Folder; -Refresh; -Show Materials; -Creative Materials Get; -Paste Schematic; -Preview Schematic; -Cancel Preview; -Capture Snapshot; -Origin: Player; -Origin: Looking; -Nudge X+; -Nudge X-; -Nudge Y+; -Nudge Y-; -Nudge Z+; -Nudge Z-; -Rotation; -Mirror; -Show Restock Labels; -Restock Render Distance; -Restock Outline Alpha; -Restock Label Scale; -Auto-Buy Key; -Stack Price Tolerance %; -Max Overbuy; -Price Is Per; -Buy Notifications; -Buy Temp Dirt; -Textured Preview; -Ghost Fill; -Render Correct; -Render Missing; -Render Incorrect; -Show Build Box; -Show Origin Marker; -Preview Preset; -Litematica Translucent Blocks; -Outline Strength; -Interior Clarity; -Interior Fade Radius; -Missing Through Walls; -Missing Opacity; -Wrong Block Opacity; -Wrong State Opacity; -Occluded Opacity; -Outlines; -Outline Width; -Layer Mode; -Rebuild Budget
            """),
        Map.entry("VillagerTradeBot", """
            Trading: Automation Mode = What It Does; Selection Mode = Which Villager; Navigation = Walk By Itself; Auto Acquire Emeralds = Make Emeralds When Short; Search Range = Villager Distance
            Items: Auto Withdraw Materials = Take Materials From Chests; Auto Deposit Outputs = Put Results Into Chests; Auto Drop Output = Throw Results Away | Drops what it bought, on your drop spot if you marked one
            MORE
            Emeralds: Emerald Source = Sell To; Sell Item = What To Sell; Emerald Reserve = Emeralds To Keep
            Pausing: Pause When Moving = Pause When I Walk; Pause On Your GUI = Pause In Menus
            Display: Status Overlay = Status Card; Villager ESP = Mark Villagers
            Fine Tuning: Interaction Range = Trade Distance; Turn Speed; Trade Delay; Interaction Delay = Villager Delay; Retry Delay; GUI Timeout = Menu Timeout; Restock Check Delay
            """),
        Map.entry("AutoAuctionFlipper", """
            Flipping: Items to Flip = Items | Which items to buy cheap and sell again; Auto-Pick Items = Pick Items For Me; Mode | Flip buys and sells again, Snipe Only keeps what it buys, Analyze only reads prices; Min Profit / Item = Least Profit Per Item
            Limits: Max Total Spend = Most In Total | Turns the bot off after this many coins, 0 = no limit; Max Unit Price = Most Per Item | Never pays more than this for one item, 0 = no limit
            Tools: Scan Prices; Reset Profit
            Commands: @Search Command | How your server searches the auction house. {item} is the item name; @Sell Command | How your server lists an item. {price} is the price, {count} the amount
            MORE
            Prices: Min Return % = Least Profit %; Sales Tax %; Resell % = Sell At % Of The Price; Reference % = Market Price %; Min Listings = Least Listings; Price Is Per
            Fine Tuning: Max AH Pages = Pages To Read; Max Flips / Sweep = Most Flips Per Round; Click Spacing = Click Delay; Refresh Cooldown = Round Delay; Notifications
            Words On Your Server: @Search By = Search Names; @AH Title Word; @Price Keyword; @Confirm Yes Word; @Confirm No Word; @Confirm Title Word; @Sell Confirm Slot; @Next Page Word; @Already-Bought Word; @Listed Word; @List-Fail Word
            """),
        Map.entry("SpawnerProtect", """
            Alarm: Detect Range = Player Distance | How close a player must come; Ignore Friends
            Mining: Spawner Range = Spawner Distance; Auto Tool = Pick Best Tool; #Sneak Mine = Take Whole Stacks | Crouches so each break takes 64 spawners of a stack
            MORE
            Fine Tuning: #Break Delay; Rotate Speed = Turn Speed; Max Mine Time = Longest Time; Pickup Wait = Wait For Items
            Messages: Chat Feedback = Chat Messages; Logoff Message = Log Off Message
            """),
        Map.entry("AutoTpaHere", """
            Requests: Request Interval = Seconds Between Requests; Player Cooldown = Minutes Per Player; Home Name | Your home inside the trap. Leave it empty for plain /home
            Players: Wait For Accept = Wait For An Answer; Ignore Friends; Skip Players
            MORE
            Fine Tuning: Wait After Death
            """),
        Map.entry("AutoElytraFinder", """
            Flight: Flight Altitude = Flight Height; Firework Minimum Count = Least Rockets | Lands safely when you have fewer
            Loot: Auto Store Elytra = Store Elytras | Puts them into a shulker box in your ender chest; Combat Shulkers = Fight Shulkers; Auto Mending = Mend With XP Bottles
            MORE
            Fine Tuning: Minimum Elytra Durability = Least Elytra Durability; Fly Collected Elytra = Wear Found Elytras
            Display: Notifications; Status Card
            """),
        Map.entry("AutoElytraPilot", """
            Trip: Destination; Flight Height; Log Off On Arrival; Auto Mending = Mend With XP Bottles
            Auction House: $Auto Buy Rockets = Buy Rockets; $Auto Buy XP Bottles = Buy XP Bottles; $Price Limit; $Trip Budget
            MORE
            Fine Tuning: $Rocket Stacks; $XP Bottle Stacks
            Display: Waypoint Line = Route Line; Status Card; Notifications
            """),
        Map.entry("RtpBaseAlert", """
            Teleports: #Region; #Every 10th = Every 10th Time; Delay = Seconds Between Teleports
            When It Finds A Base: Flag Action = Then; Min Flags = Least Signs | How many signs of a base it needs; TPAHere = Call Players; TPAHere Names = Players To Call
            Safety: Stop On Player = Stop When A Player Is Near; Anti Death = Leave On Low Health
            MORE
            Fine Tuning: Health = Leave At Health
            """),
        Map.entry("AnchorHunter", """
            Hunt: #Region; Dig To Hidden Anchors; Pearl Travel = Use Ender Pearls; Ender Chest Stash = Store In Ender Chest; Stop After = Stop After Anchors
            Safety: Player Range = Player Distance; Ignore Friends; Log Out If Caught = Log Off If Caught
            MORE
            Display: Notifications; Status Card; Show Path
            """),
        Map.entry("CrystalPvpBot", """
            Fight: Playstyle | Terminator never lets go, Balanced is careful; Fight Range = Fight Distance; Turn Speed
            Attacks: Combos; Use Anchors; Build Obsidian; Aggro Pearls = Chase With Pearls
            Survival: Eat Gapples = Eat Golden Apples; Escape Pearls = Escape With Pearls
            MORE
            Fine Tuning: Learn Opponents; Protect Loot
            """),
        Map.entry("SwordPvpBot", """
            Fight: Playstyle; Fight Range = Fight Distance; Turn Speed
            Moves: Strafe = Circle Around Enemy; Jump Reset = Less Knockback; Crit Hits = Critical Hits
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
