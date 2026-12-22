package hook.feature;

import ai.auth.ModuleRegistry;
import com.corz.client.config.BooleanSetting;
import com.corz.client.config.ConfigSetting;
import com.corz.client.config.DoubleSetting;
import com.corz.client.config.EnumSetting;
import com.corz.client.config.IntegerSetting;
import com.corz.client.config.KeybindSetting;
import com.corz.client.config.StringBase;
import com.corz.client.gui.ButtonBase;
import com.corz.client.inventory.ItemList;
import hook.Hook;
import hook.module.Category;
import hook.module.Module;
import hook.module.ModuleManager;
import com.corz.client.CorzClient;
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
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.class_1792;
import net.minecraft.class_1802;

/** The Corz bots (by a36c, used with permission): their own code runs unchanged in libs/corz-bots.jar. This puts them into the Bots tab and keeps both sides' switches and settings equal. */
public final class CorzBots {
    static final List<Bot> BOTS = new ArrayList<>();
    private static final List<Link<?>> LINKS = new ArrayList<>();
    private record Info(String bot, String name, class_1792 tile, String text) {
    }

    private static final Info[] INFOS = {
        new Info("AutoAreaMiner", "Auto Area Miner", class_1802.field_8250, "Mines out the area between two corners, layer by layer"),
        new Info("AutoBuilder", "Auto Builder", class_1802.field_20390, "Builds a schematic for you"),
        new Info("VillagerTradeBot", "Auto Villager Trade", class_1802.field_8687, "Trades with villagers on its own"),
        new Info("AutoAuctionFlipper", "Auto Auction Flipper", class_1802.field_8695, "Buys cheap items in the auction house and sells them again. It spends your money: set the limits first"),
        new Info("SpawnerProtect", "Spawner Protect", class_1802.field_8849, "Mines your spawners and leaves when a player comes close"),
        new Info("AutoTpaHere", "Auto TPA Here", class_1802.field_8634, "Sends teleport requests to players and walks through your list"),
        new Info("AutoElytraFinder", "Auto Elytra Finder", class_1802.field_8833, "Flies through the End and collects elytras from ships"),
        new Info("AutoElytraPilot", "Auto Elytra Pilot", class_1802.field_8639, "Flies you to a place with your elytra"),
        new Info("RtpBaseAlert", "RTP Base Alert", class_1802.field_8251, "Random teleports until it finds signs of a base"),
        new Info("AnchorHunter", "Anchor Hunter", class_1802.field_23141, "Travels around and collects respawn anchors"),
        new Info("CrystalPvpBot", "Crystal PvP Bot", class_1802.field_8301, "Fights players with crystals, anchors and pearls"),
        new Info("SwordPvpBot", "Sword PvP Bot", class_1802.field_8802, "Fights players with your sword"),
    };
    /** Bots saved as "on" must not start by themselves with the game. */
    private static boolean started;



    private static final class Link<T> {
        final Supplier<T> hook, corz;
        final Consumer<T> toHook, toCorz;
        T last;

        Link(Supplier<T> hook, Consumer<T> toHook, Supplier<T> corz, Consumer<T> toCorz) {
            this.hook = hook;
            this.toHook = toHook;
            this.corz = corz;
            this.toCorz = toCorz;
            this.last = corz.get();
            toHook.accept(this.last);
        }

        void sync() {
            T h = this.hook.get(), c = this.corz.get();
            if (Objects.equals(h, c)) {
                this.last = c;
                return;
            }
            // the side that moved since the last look wins
            if (!Objects.equals(c, this.last)) this.toHook.accept(c);
            else this.toCorz.accept(h);
            this.last = this.corz.get();
            this.toHook.accept(this.last);
        }
    }

    static final class Bot extends Module {
        final transient ai.auth.Module bot;
        final class_1792 tile;
        /** The section each setting belongs to, as in the original menu. */
        final transient java.util.Map<Setting, String> groups = new java.util.IdentityHashMap<>();

        Bot(ai.auth.Module bot, Info info) {
            super(info.name, info.text, bot.getBindKey(), Category.BOTS);
            this.bot = bot;
            this.tile = info.tile;
        }

        /** The settings of the page under their own headings, those without one first. */
        List<Object> sections(List<Object> items) {
            java.util.Map<String, List<Object>> by = new java.util.LinkedHashMap<>();
            by.put("Main", new ArrayList<>());
            for (Object o : items) by.computeIfAbsent(this.groups.getOrDefault(o, "Main"), k -> new ArrayList<>()).add(o);
            if (by.size() == 1) return items;
            List<Object> out = new ArrayList<>();
            by.forEach((title, list) -> {
                if (list.isEmpty()) return;
                out.add(title);
                out.addAll(list);
            });
            return out;
        }

        /** For the menu: what a running bot does, null when it is off. */
        String live() {
            return this.isEnabled() ? "Running" : null;
        }

        @Override
        public void onEnable() {
            if (!started) return;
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
            CorzClient.prepare();
            for (Info i : INFOS) {
                for (ai.auth.Module bot : ModuleRegistry.getModules()) {
                    if (!bot.getClass().getSimpleName().equals(i.bot)) continue;
                    Bot b = new Bot(bot, i);
                    settings(b);
                    BOTS.add(b);
                }
            }
            CorzClient.onStarted = () -> started = true;
            CorzClient.onTick = () -> {
                sync();
                com.corz.client.render.MatrixEspUtils.updateFlagTime();
            };
            // announcements, arrival screen and card colors in the look of HookVisuals
            com.corz.client.render.MatrixEspUtils.accent = CorzBots::cardColor;
            com.corz.client.render.MatrixEspUtils.panel = CorzBots::windowColor;
            com.corz.client.render.MatrixEspUtils.glow = CorzBots::windowGlow;
            com.corz.client.gui.DisabledEnabled.painter = new BotToasts();
            com.corz.client.gui.ArrivalScreen.maker = BotArrivalScreen::new;
        } catch (Throwable t) {
            System.err.println("Hook: the bots could not be loaded");
            t.printStackTrace(System.err);
        }
        return new ArrayList<>(BOTS);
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

    /** The crystal bot handles its totems itself, so the totem modules leave them alone. */
    static boolean totemsTaken() {
        for (Bot b : BOTS) if (b.bot instanceof com.corz.client.categories.bots.CrystalPvpBot) return b.bot.isEnabled();
        return false;
    }

    private CorzBots() {
    }

    private static void settings(Bot w) {
        Set<String> used = new HashSet<>();
        if (w.bot instanceof com.corz.client.categories.bots.AutoBuilder b) {
            w.addSetting(new ButtonSetting("Open Builder", () -> com.corz.client.gui.SideNudgeSchematic.handleScreenInstance(b)).setDescription("Pick a schematic, place it and start. Files go into the folder schematics"));
        }
        if (w.bot instanceof com.corz.client.categories.bots.VillagerTradeBot v) {
            w.addSetting(new ButtonSetting("Open Trader", () -> com.corz.client.inventory.VillagerTrader.handleScreenInstance(v)).setDescription("Add trades and mark your chests, then turn the bot on"));
        }
        for (ConfigSetting s : w.bot.getSettings()) {
            if (s.isHiddenFromList()) continue;
            // building in a team runs over the Corz server and needs a Corz account
            if ("Multiplayer".equals(s.getGroupName())) continue;
            String name = s.getSettingName().replace(" \u2192 ", ": ");
            if (name.equalsIgnoreCase("Keybind")) name = "Bot Keybind";
            while (!used.add(name)) name += " 2";
            Setting made = make(s, name);
            if (made == null) {
                System.err.println("Hook: no menu entry for " + w.getName() + " / " + name + " (" + s.getSettingType() + ")");
                continue;
            }
            if (s.getGroupName() != null && !s.getGroupName().isBlank()) w.groups.put(made, s.getGroupName());
            made.setDescription(s.getDescription() == null ? "" : s.getDescription());
            SettingVisibility.set(made, () -> !s.isHiddenFromList());
            w.addSetting(made);
        }
        LINKS.add(new Link<>(w::getKeybind, v -> {
            w.setKeybind(v);
            for (Setting s : w.getSettings()) if (s instanceof BindSetting k && "Keybind".equals(String.valueOf(s.getName())) && !k.isListening()) k.setValue(v);
        }, w.bot::getBindKey, w.bot::setBindKey));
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
