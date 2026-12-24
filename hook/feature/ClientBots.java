package hook.feature;

import hook.bots.base.ModuleRegistry;
import hook.bots.config.BooleanSetting;
import hook.bots.config.ConfigSetting;
import hook.bots.config.DoubleSetting;
import hook.bots.config.EnumSetting;
import hook.bots.config.IntegerSetting;
import hook.bots.config.KeybindSetting;
import hook.bots.config.StringBase;
import hook.bots.gui.ButtonBase;
import hook.bots.inventory.ItemList;
import hook.Hook;
import hook.module.Category;
import hook.module.Module;
import hook.module.ModuleManager;
import hook.bots.HookBots;
import hookbots.Server;
import hook.module.setting.BindSetting;
import hook.module.setting.ButtonSetting;
import hook.module.setting.ChoiceSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.Setting;
import hook.module.setting.SettingVisibility;
import hook.module.setting.StringSetting;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The bots of libs/hook-bots.jar. This puts them into the Bots tab and keeps both sides' switches and settings equal. */
public final class ClientBots {
    static final List<Bot> BOTS = new ArrayList<>();
    private static final List<Link<?>> LINKS = new ArrayList<>();
    private record Info(String bot, String name, String glyph, String text) {
    }

    private static final Info[] INFOS = {
        new Info("AutoAreaMiner", "Auto Area Miner", "pickaxe", "Mines out the area between two corners, layer by layer"),
        new Info("AutoBuilder", "Auto Builder", "plan", "Builds a schematic for you"),
        new Info("VillagerTradeBot", "Auto Villager Trade", "villager", "Trades with villagers on its own"),
        new Info("AutoAuctionFlipper", "Auto Auction Flipper", "flip", "Buys cheap items in the auction house and sells them again. It spends your money: set the limits first"),
        new Info("SpawnerProtect", "Spawner Protect", "cage", "Mines your spawners and leaves when a player comes close"),
        new Info("AutoTpaHere", "Auto TPA Here", "call", "Sends teleport requests to players and walks through your list"),
        new Info("AutoElytraFinder", "Auto Elytra Finder", "ship", "Flies through the End and collects elytras from ships"),
        new Info("AutoElytraPilot", "Auto Elytra Pilot", "plane", "Flies you to a place with your elytra"),
        new Info("RtpBaseAlert", "RTP Base Alert", "radar", "Random teleports until it finds signs of a base"),
        new Info("AnchorHunter", "Anchor Hunter", "anchor", "Travels around and collects respawn anchors"),
        new Info("CrystalPvpBot", "Crystal PvP Bot", "crystal", "Fights players with crystals, anchors and pearls"),
        new Info("SwordPvpBot", "Sword PvP Bot", "sword", "Fights players with your sword"),
    };
    /** Bots saved as "on" must not start by themselves with the game. */
    private static boolean started;



    private static final class Link<T> {
        final Supplier<T> hook, bots;
        final Consumer<T> toHook, toBot;
        T last;

        Link(Supplier<T> hook, Consumer<T> toHook, Supplier<T> bots, Consumer<T> toBot) {
            this.hook = hook;
            this.toHook = toHook;
            this.bots = bots;
            this.toBot = toBot;
            this.last = bots.get();
            toHook.accept(this.last);
        }

        void sync() {
            T h = this.hook.get(), c = this.bots.get();
            if (Objects.equals(h, c)) {
                this.last = c;
                return;
            }
            // the side that moved since the last look wins
            if (!Objects.equals(c, this.last)) this.toHook.accept(c);
            else this.toBot.accept(h);
            this.last = this.bots.get();
            this.toHook.accept(this.last);
        }
    }

    static final class Bot extends Module {
        final transient hook.bots.base.Module bot;
        final transient UiGlyph tile;
        /** Where each setting stands on the page. */
        final transient java.util.Map<Setting, BotPages.Spot> spots = new java.util.IdentityHashMap<>();
        transient hook.module.setting.BooleanSetting more;

        Bot(hook.bots.base.Module bot, Info info) {
            super(info.name, info.text, bot.getBindKey(), Category.BOTS);
            this.bot = bot;
            this.tile = UiGlyph.of(info.glyph);
        }

        /** The page: a few topics that matter, the fine tuning under "More settings". */
        List<Object> page(List<Object> items) {
            java.util.Map<String, List<Setting>> main = new java.util.LinkedHashMap<>(), extra = new java.util.LinkedHashMap<>();
            for (Object o : items) {
                if (!(o instanceof Setting s) || s == this.more || s instanceof BindSetting k && k.isModuleKey()) continue;
                BotPages.Spot at = this.spots.get(s);
                (at != null && at.more() ? extra : main).computeIfAbsent(at == null ? "Main" : at.topic(), k -> new ArrayList<>()).add(s);
            }
            List<Object> out = new ArrayList<>();
            main.forEach((title, list) -> out.add(new SettingTiles.Group(title, list, null, 0)));
            if (this.more == null) return out;
            int hidden = 0;
            for (BotPages.Spot at : this.spots.values()) if (at.more() && at.here()) hidden++;
            out.add(new SettingTiles.Group("More", List.of(), this.more, hidden));
            extra.forEach((title, list) -> out.add(new SettingTiles.Group(title, list, null, 0)));
            return out;
        }

        hook.module.setting.BooleanSetting fold(List<Setting> extra) {
            return this.moreSettings(extra.toArray(new Setting[0]));
        }

        /** For the menu: what a running bot does, null when it is off. */
        String live() {
            return this.isEnabled() ? "Running" : null;
        }

        @Override
        public void onEnable() {
            if (!started) return;
            if (this.bot instanceof hook.bots.categories.bots.CrystalPvpBot || this.bot instanceof hook.bots.categories.bots.SwordPvpBot) for (FightBase f : FightBase.ALL) if (f.isEnabled()) f.toggle();
            this.bot.setEnabled(true);
        }

        @Override
        public void onDisable() {
            if (started) this.bot.setEnabled(false);
        }
    }

    /** Called once while HookVisuals makes its modules. */
    public static List<Module> create() {
        try {
            HookBots.prepare();
            for (Info i : INFOS) {
                for (hook.bots.base.Module bot : ModuleRegistry.getModules()) {
                    if (!bot.getClass().getSimpleName().equals(i.bot)) continue;
                    Bot b = new Bot(bot, i);
                    settings(b);
                    BOTS.add(b);
                }
            }
            HookBots.onStarted = () -> started = true;
            HookBots.onTick = () -> {
                sync();
                hook.bots.render.MatrixEspUtils.updateFlagTime();
            };
            HookBots.mayDraw = () -> {
                if (AntiScreenshareModule.CLEAN_PASS) return false;
                if (AntiScreenshareModule.FULL_PASS) for (Bot b : BOTS) if (b.isEnabled()) {
                    AntiScreenshareModule.drew(true);
                    break;
                }
                return true;
            };
            // announcements, arrival screen and card colors in the look of HookVisuals
            hook.bots.render.MatrixEspUtils.accent = ClientBots::cardColor;
            hook.bots.render.MatrixEspUtils.panel = ClientBots::windowColor;
            hook.bots.render.MatrixEspUtils.glow = ClientBots::windowGlow;
            hook.bots.gui.DisabledEnabled.painter = new BotToasts();
            hook.bots.gui.ArrivalScreen.maker = BotArrivalScreen::new;
            // the builder's own settings page leaves out what this server has no use for
            Server.shown = s -> {
                BotPages.Spot at = BotPages.of("AutoBuilder").get(s.getSettingName());
                return !"Multiplayer".equals(s.getGroupName()) && !"Capture Snapshot".equals(s.getSettingName()) && (at == null || at.when() == '-' ? !"Auto-Buy".equals(s.getGroupName()) || Server.buys() : at.here());
            };
        } catch (Throwable t) {
            System.err.println("Hook: the bots could not be loaded");
            t.printStackTrace(System.err);
        }
        List<Module> all = new ArrayList<>(BOTS);
        all.add(new SpearMaceBot());
        all.add(new CartBot());
        return all;
    }

    /** The theme color, dark enough for the white text on the bots' own buttons. */
    private static int cardColor() {
        int c = UiPalette.accent(1f);
        float r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, k = Math.min(1f, 140f / Math.max(1f, 0.299f * r + 0.587f * g + 0.114f * b));
        return Math.round(r * k) << 16 | Math.round(g * k) << 8 | Math.round(b * k);
    }

    /** Color of the bots' windows: the theme's panel color, always dark enough for white text. */
    private static int windowColor() {
        int c = mix(UiPalette.glass(1f), UiPalette.matteColor(1f), 0.35f);
        float light = 0.299f * (c >> 16 & 255) + 0.587f * (c >> 8 & 255) + 0.114f * (c & 255);
        return light > 34f ? mix(0, c, 34f / light) : c;
    }

    /** The soft light in the corners of those windows. */
    private static int[] windowGlow() {
        int a = UiPalette.accent(1f), b = UiPalette.light(1f);
        return new int[]{0xFF000000 | b, 0xFF000000 | a, 0xFF000000 | mix(b, a, 0.5f), 0xFF000000 | windowColor()};
    }

    private static int mix(int a, int b, float t) {
        int o = 0;
        for (int s = 16; s >= 0; s -= 8) o |= Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * t) << s;
        return o;
    }

    /** Is a bot at work? */
    public static boolean anyOn() {
        for (Bot b : BOTS) if (b.bot.isEnabled()) return true;
        return false;
    }

    /** The fighting bots and the gliding elytra finder have a hand of their own, built into their aim. */
    public static boolean ownHand(net.minecraft.class_746 p) {
        for (Bot b : BOTS) if (b.bot.isEnabled() && (b.bot instanceof hook.bots.categories.bots.SwordPvpBot || b.bot instanceof hook.bots.categories.bots.CrystalPvpBot
            || p.method_6128() && b.bot instanceof hook.bots.categories.bots.AutoElytraFinder)) return true;
        return false;
    }

    /** The crystal bot handles its totems itself, so the totem modules leave them alone. */
    static boolean totemsTaken() {
        for (Bot b : BOTS) if (b.bot instanceof hook.bots.categories.bots.CrystalPvpBot && b.bot.isEnabled()) return true;
        return FightBase.anyOn();
    }

    /** Only one of them can fight at a time. */
    static void stopFighters() {
        for (Bot b : BOTS) if (b.isEnabled() && (b.bot instanceof hook.bots.categories.bots.CrystalPvpBot || b.bot instanceof hook.bots.categories.bots.SwordPvpBot)) b.toggle();
    }

    private ClientBots() {
    }

    private static void settings(Bot w) {
        String kind = w.bot.getClass().getSimpleName();
        java.util.Map<String, BotPages.Spot> page = BotPages.of(kind);
        if (w.bot instanceof hook.bots.categories.bots.AutoBuilder b) {
            put(w, new ButtonSetting("Open Builder", () -> hook.bots.gui.SideNudgeSchematic.handleScreenInstance(b)), "Start", "Pick a schematic, place it and start. Files go into the folder schematics", ' ');
            put(w, new ButtonSetting("Use Chests Near Me", () -> hookbots.Chests.markNearby(b)), "Start", "Marks every chest, barrel and shulker box within " + hookbots.Chests.RANGE + " blocks, the builder takes its blocks from them", ' ');
        }
        if (w.bot instanceof hook.bots.categories.bots.VillagerTradeBot v) {
            put(w, new ButtonSetting("Open Trader", () -> hook.bots.inventory.VillagerTrader.handleScreenInstance(v)), "Start", "Add trades and mark your chests, then turn the bot on", ' ');
        }
        server(w, kind);
        List<Setting> extra = new ArrayList<>();
        java.util.TreeMap<Integer, Setting> sorted = new java.util.TreeMap<>();
        for (ConfigSetting s : w.bot.getSettings()) {
            if (s.isHiddenFromList()) continue;
            // building in a team runs over the Bots server and needs a Bots account
            if ("Multiplayer".equals(s.getGroupName())) continue;
            String name = s.getSettingName().replace(" \u2192 ", ": ");
            BotPages.Spot at = page.get(name);
            if (at == null) at = new BotPages.Spot("Fine Tuning", name, null, true, ' ', 1000 + sorted.size());
            if (at.when() == '-') continue;
            Setting made = make(s, at.name());
            if (made == null) {
                System.err.println("Hook: no menu entry for " + w.getName() + " / " + name + " (" + s.getSettingType() + ")");
                continue;
            }
            made.setDescription(at.text() != null ? at.text() : s.getDescription() == null ? "" : s.getDescription());
            BotPages.Spot spot = at;
            SettingVisibility.set(made, () -> !s.isHiddenFromList() && spot.here());
            w.spots.put(made, at);
            sorted.put(at.order(), made);
            if (at.more()) extra.add(made);
        }
        sorted.values().forEach(w::addSetting);
        if (!extra.isEmpty()) w.more = w.fold(extra);
        LINKS.add(new Link<>(w::getKeybind, v -> {
            w.setKeybind(v);
            for (Setting s : w.getSettings()) if (s instanceof BindSetting k && "Keybind".equals(String.valueOf(s.getName())) && !k.isListening()) k.setValue(v);
        }, w.bot::getBindKey, w.bot::setBindKey));
    }

    private static void put(Bot w, Setting s, String topic, String text, char when) {
        s.setDescription(text);
        BotPages.Spot at = new BotPages.Spot(topic, s.getName().toString(), text, false, when, 0);
        if (when != ' ') SettingVisibility.set(s, at::here);
        w.spots.put(s, at);
        w.addSetting(s);
    }

    /** The bots were made for DonutSMP: on other servers they use other commands and do without its auction house. All bots share these. */
    private static void server(Bot w, String kind) {
        if (Set.of("AutoAreaMiner", "VillagerTradeBot", "CrystalPvpBot", "SwordPvpBot").contains(kind)) return; // the same everywhere
        ChoiceSetting mode = new ChoiceSetting("Playing On", Server.AUTO, List.of(Server.AUTO, Server.DONUT, Server.OTHER));
        LINKS.add(new Link<>(mode::getMode, mode::setMode, () -> Server.mode, v -> Server.mode = v));
        put(w, mode, "Server", switch (kind) {
            case "AutoBuilder" -> "Automatic knows DonutSMP by its address. On other servers the builder takes its blocks from your chests";
            case "SpawnerProtect" -> "Automatic knows DonutSMP by its address. On other servers it breaks spawners one by one, with silk touch";
            case "AutoElytraFinder", "AutoElytraPilot" -> "Automatic knows DonutSMP by its address. On other servers the bot uses the rockets and bottles you carry";
            default -> "Automatic knows DonutSMP by its address. On other servers you can set the commands below";
        }, ' ');
        if (Set.of("AutoBuilder", "AutoElytraFinder", "AutoElytraPilot").contains(kind)) {
            hook.module.setting.BooleanSetting shop = new hook.module.setting.BooleanSetting("Server Has An Auction House", false);
            LINKS.add(new Link<>(shop::getValue, shop::setValue, () -> Server.shop, v -> Server.shop = v));
            put(w, shop, "Server", "Lets the bot buy there. Works with auction houses that look like the one on DonutSMP", '@');
            text(w, "Auction Command", "How your server searches the auction house. {item} is the item name", '%', () -> Server.shopCommand, v -> Server.shopCommand = v);
        }
        if (Set.of("RtpBaseAlert", "AnchorHunter").contains(kind)) text(w, "Teleport Command", "The random teleport of your server, for example rtp or wild", '@', () -> Server.rtpCommand, v -> Server.rtpCommand = v);
        if (Set.of("RtpBaseAlert", "AutoTpaHere").contains(kind)) text(w, "Request Command", "How your server asks a player to teleport to you. {player} is the name", '@', () -> Server.askCommand, v -> Server.askCommand = v);
        if (kind.equals("AutoTpaHere")) text(w, "Home Command", "How you get home on your server. The home name is added behind it", '@', () -> Server.homeCommand, v -> Server.homeCommand = v);
    }

    private static void text(Bot w, String name, String text, char when, Supplier<String> get, Consumer<String> set) {
        StringSetting s = new StringSetting(name, get.get());
        LINKS.add(new Link<>(s::getValue, s::setValue, get, set));
        put(w, s, "Server", text, when);
    }

    private static Setting make(ConfigSetting s, String name) {
        if (s instanceof BooleanSetting b) {
            hook.module.setting.BooleanSetting h = new hook.module.setting.BooleanSetting(name, b.isFlag3());
            LINKS.add(new Link<>(h::getValue, h::setValue, b::isEnabled, b::handle));
            return h;
        }
        if (s instanceof IntegerSetting i) {
            NumberSetting h = new NumberSetting(name, i.getMinValue(), i.getMaxValue(), i.getValue3(), Math.max(1, i.getStepSize()));
            LINKS.add(new Link<>(() -> (int) Math.round(h.getValue()), v -> h.getValue((double) v), i::getValue, i::handleMax));
            return h;
        }
        if (s instanceof DoubleSetting d) {
            double step = d.getStepSize() > 0 ? d.getStepSize() : 0.1;
            NumberSetting h = new NumberSetting(name, d.getMinValue(), d.getMaxValue(), d.getAmount3(), step);
            LINKS.add(new Link<>(() -> round(h.getValue()), v -> h.getValue((double) v), () -> round(d.getValue()), d::handleMaxAmount));
            return h;
        }
        if (s instanceof EnumSetting e) {
            ChoiceSetting h = new ChoiceSetting(name, e.getDefaultOption(), e.getOptions());
            LINKS.add(new Link<>(h::getMode, v -> {
                h.setModes(e.getOptions());
                h.setMode(v);
            }, e::getCurrentOption, e::handle));
            return h;
        }
        if (s instanceof StringBase t) {
            StringSetting h = new StringSetting(name, t.getCurrentText());
            LINKS.add(new Link<>(h::getValue, h::setValue, t::getCurrentText, t::handleText));
            return h;
        }
        if (s instanceof KeybindSetting k) {
            BindSetting h = new BindSetting(name, k.getValue(), false);
            LINKS.add(new Link<>(h::getValue, h::setValue, k::getKeyCode, k::setValue2));
            return h;
        }
        if (s instanceof ItemList l) {
            StringSetting h = new StringSetting(name, l.formatText());
            LINKS.add(new Link<>(h::getValue, h::setValue, l::formatText, l::handle));
            return h;
        }
        if (s instanceof ButtonBase b) {
            ButtonSetting h = new ButtonSetting(name, b::updateAction);
            // some buttons change their text, like "Scanning..."
            String first = b.formatSupplier();
            LINKS.add(new Link<>(() -> h.getName().toString(), h::getDescription, () -> {
                String now = b.formatSupplier();
                return Objects.equals(now, first) ? name : name + ": " + now;
            }, v -> { }));
            return h;
        }
        return null;
    }

    private static double round(double v) {
        return Math.round(v * 1e4) / 1e4;
    }

    /** Once per tick, also while the menu is open. */
    private static void sync() {
        for (Link<?> l : LINKS) {
            try {
                l.sync();
            } catch (Throwable t) {
                System.err.println("Hook: bot setting: " + t);
            }
        }
        for (Bot w : BOTS) if (w.isEnabled() != w.bot.isEnabled()) w.toggle(); // the bot stopped by itself
    }
}
