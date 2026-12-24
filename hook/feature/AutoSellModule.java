package hook.feature;

import hook.event.EventListener;
import hook.event.events.KeyEvent;
import hook.event.events.MouseButtonEvent;
import hook.event.events.Render2DEvent;
import hook.event.events.TickEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.utils.EncryptedString;
import hook.utils.KeyUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.class_1703;
import net.minecraft.class_1713;
import net.minecraft.class_1799;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_364;
import net.minecraft.class_4069;
import net.minecraft.class_408;
import net.minecraft.class_437;
import net.minecraft.class_463;
import net.minecraft.class_465;
import net.minecraft.class_471;
import net.minecraft.class_473;
import net.minecraft.class_481;
import net.minecraft.class_497;
import net.minecraft.class_507;
import net.minecraft.class_6599;
import net.minecraft.class_746;
import net.minecraft.class_7529;
import net.minecraft.class_7743;

/**
 * Sells the whole inventory through /sell, over and over: AutoSellLogic decides, this class is the hand in the game.
 * Its key needs two presses to switch it on and also works in container menus, so ModuleManager leaves it alone.
 */
public final class AutoSellModule extends Module {
    private static final String NAME = "DaniSMP Autosell";
    private static final int KEY_K = 75, MOST_ERRORS = 10, LOGGED = 5;
    private static AutoSellModule instance;

    public enum Spot {
        BottomRight("Bottom Right"), BottomLeft("Bottom Left"), TopLeft("Top Left"), TopCenter("Top Center"), TopRight("Top Right");

        private final String label;

        Spot(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return this.label;
        }
    }

    private final BooleanSetting status = new BooleanSetting(EncryptedString.of("Show Status"), true).setDescription(EncryptedString.of("Small sign on the HUD and on open menus: off, on, what it does and how often it sold"));
    private final BooleanSetting whileOff = new BooleanSetting(EncryptedString.of("Show When Off"), true).setDescription(EncryptedString.of("Keeps the sign there while the module is off"));
    private final ModeSetting<Spot> spot = new ModeSetting<Spot>(EncryptedString.of("Position"), Spot.BottomRight, Spot.class).setDescription(EncryptedString.of("Where the sign is"));
    private final AutoSellLogic logic = new AutoSellLogic();
    private final AutoSellLogic.Key press = new AutoSellLogic.Key();
    private final Game game = new Game();
    private boolean busy;
    private int errors, logged;

    public AutoSellModule() {
        super(EncryptedString.of(NAME), EncryptedString.of("Sells your whole inventory through /sell, over and over. Press the key twice to start, once to stop"), KEY_K, Category.MACROS);
        this.addSettings(this.status, this.whileOff, this.spot);
        instance = this;
        this.EVENT_BUS.register(new Always());
        try {
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) ->
                    net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> this.guard(() -> {
                        if (!own(s)) this.draw(ctx, true);
                    })));
        } catch (Throwable t) {
            this.failed(t);
        }
    }

    @Override
    public void onEnable() {
        this.errors = 0;
        this.press.clear();
        this.logic.start();
    }

    @Override
    public void onDisable() {
        this.press.clear();
        this.logic.stop();
    }

    @EventListener
    public void onTick(TickEvent event) {
        this.run();
    }

    /** Right after the server sent the content of a container or one slot of it. Always on the client thread. */
    public static void content() {
        AutoSellModule m = instance;
        if (m != null && m.isEnabled()) m.run();
    }

    public static void joined() {
        if (instance != null) instance.logic.joined();
    }

    /** Minecraft slows down to about 10 frames while it is minimized or you are away: too slow for this. */
    public static int frames(int limit, boolean throttled) {
        AutoSellModule m = instance;
        return throttled && limit < 60 && m != null && m.isEnabled() && m.mc.field_1687 != null ? 60 : limit;
    }

    private void run() {
        if (this.busy || !this.mc.method_18854()) return;
        this.busy = true;
        try {
            if (!this.logic.on()) this.logic.start();
            this.logic.run(this.game);
            this.errors = 0;
        } catch (Throwable t) {
            this.failed(t);
        } finally {
            this.busy = false;
        }
    }

    private void guard(Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            this.failed(t);
        }
    }

    private void failed(Throwable t) {
        if (this.logged++ < LOGGED) {
            System.err.println("Hook: " + NAME + ": " + t);
            t.printStackTrace(System.err);
        }
        if (++this.errors < MOST_ERRORS || !this.isEnabled()) return;
        this.errors = 0;
        this.toggle(false);
    }

    /** Runs whether the module is on or not: the key and the sign. */
    public final class Always {
        @EventListener
        public void onKey(KeyEvent event) {
            guard(() -> AutoSellModule.this.key(event.key, event.mode));
        }

        @EventListener
        public void onMouse(MouseButtonEvent event) {
            guard(() -> AutoSellModule.this.key(event.button, event.actions));
        }

        @EventListener
        public void onHud(Render2DEvent event) {
            if (mc.field_1755 == null || own(mc.field_1755)) guard(() -> draw(event.context, false));
        }
    }

    private void key(int key, int action) {
        if (key < 0 || key != this.getKeybind()) return;
        if (action == 0) this.press.release();
        else if (action == 1 && this.press.press(System.nanoTime() / 1000000L, this.isEnabled(), (this.isEnabled() || this.mc.field_1724 != null) && !this.typing())) this.toggle();
    }

    /** The menus of this client and its addons: they have their own text fields and key fields. */
    private static boolean own(class_437 s) {
        String n = s.getClass().getName();
        return n.startsWith("hook.") || n.startsWith("com.spotifyclient.") || n.startsWith("thetruetrident.");
    }

    private boolean typing() {
        class_437 s = this.mc.field_1755;
        if (s == null) return false;
        if (s instanceof class_408 || s instanceof class_7743 || s instanceof class_473 || s instanceof class_471 || s instanceof class_6599 || s instanceof class_463 || s instanceof class_497 || own(s)) return true;
        class_364 f = s;
        for (int i = 0; i < 8 && f instanceof class_4069 parent; i++) f = parent.method_25399();
        return f instanceof class_7529 || f instanceof class_342 || this.field(s, 0);
    }

    private static final Map<Class<?>, List<Field>> FIELDS = new ConcurrentHashMap<>();

    /** A text field that is written in: the search of the creative menu and of the recipe book do not tell the screen. */
    private boolean field(Object of, int depth) {
        for (Field f : FIELDS.computeIfAbsent(of.getClass(), AutoSellModule::fields)) {
            try {
                Object v = f.get(of);
                if (v instanceof class_342 box && box.method_20315()) return true;
                if (depth == 0 && v instanceof class_507<?> book && book.method_2605() && this.field(book, 1)) return true;
            } catch (IllegalAccessException ignored) {
            }
        }
        return false;
    }

    private static List<Field> fields(Class<?> of) {
        List<Field> found = new ArrayList<>();
        for (Class<?> c = of; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !class_342.class.isAssignableFrom(f.getType()) && !class_507.class.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    found.add(f);
                } catch (RuntimeException ignored) {
                }
            }
        }
        return found;
    }

    private void draw(class_332 ctx, boolean over) {
        boolean on = this.isEnabled(), again = !on && this.press.waiting(System.nanoTime() / 1000000L);
        if (!this.status.getValue() || !on && !again && !this.whileOff.getValue()) return;
        if (this.mc.field_1724 == null || this.mc.field_1690.field_1842 || AntiScreenshareModule.CLEAN_PASS) return;
        AntiScreenshareModule.drew(false);
        String text = "OFF";
        if (again) text = "Press " + KeyUtils.getKey(this.getKeybind()) + " again";
        else if (on) text = "ON, " + this.logic.sales() + (this.logic.sales() == 1 ? " sale" : " sales");
        float s = this.mc.method_22683().method_4495();
        int sw = this.mc.method_22683().method_4489(), sh = this.mc.method_22683().method_4506();
        if (s <= 0 || sw <= 0 || sh <= 0) return; // minimized
        float u = UiTheme.unit(sw, sh) * 1.05f;
        if (over) ctx.method_71048();
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1.0f / s, 1.0f / s);
        try {
            UiRenderer ui = new MinecraftUiRenderer(ctx, s);
            String doing = on ? this.logic.state() : "";
            float a = 13.5f * u, b = 12f * u, pad = 13 * u, dot = 7 * u;
            float w = 2 * pad + dot + 8 * u + Math.max(ui.textWidth(NAME, a, 1) + 12 * u + ui.textWidth(text, a, 1), ui.textWidth(doing, b, 0));
            float h = on ? 45 * u : 29 * u, edge = 14 * u;
            Spot at = (Spot) this.spot.getValue();
            float x = at == Spot.TopCenter ? (sw - w) / 2f : at == Spot.TopLeft || at == Spot.BottomLeft ? edge : sw - w - edge;
            float y = at == Spot.BottomLeft || at == Spot.BottomRight ? sh - h - edge : edge;
            float r = 12 * u;
            ui.round(x, y, w, h, r, UiPalette.glass(0.6f));
            UiTheme.glass(ui, x, y, w, h, r, u, 2.3f);
            int tone = on || again ? UiPalette.accent(1f) : UiRenderer.white(0.34f);
            ui.circle(x + pad + dot / 2f, y + 14.5f * u, dot / 2f, tone);
            float tx = x + pad + dot + 8 * u, ty = y + 7 * u;
            ui.text(NAME, tx, ty, a, 1, UiTheme.TEXT);
            ui.textRight(text, x + w - pad, ty, a, 1, on || again ? tone : UiTheme.SUB);
            if (on) ui.text(doing, tx, y + 25 * u, b, 0, UiTheme.SUB);
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    /** The real game for the logic. */
    private final class Game implements AutoSellLogic.World {
        private final class_310 mc = AutoSellModule.this.mc;

        private class_1703 open() {
            class_746 p = this.mc.field_1724;
            return p == null || p.field_7512 == p.field_7498 ? null : p.field_7512;
        }

        @Override
        public long now() {
            return System.nanoTime() / 1000000L;
        }

        @Override
        public boolean ready() {
            return this.mc.field_1724 != null && this.mc.field_1687 != null && this.mc.field_1761 != null && this.mc.method_1562() != null
                    && this.mc.method_1562().method_48296() != null && this.mc.method_1562().method_48296().method_10758();
        }

        @Override
        public Object session() {
            return this.mc.method_1562();
        }

        @Override
        public boolean dead() {
            return this.mc.field_1724.method_29504();
        }

        @Override
        public boolean away() {
            // the active flag alone is wrong for a window that never had the focus
            return !this.mc.method_1569() || this.mc.method_22683().method_65966() || this.mc.method_22683().method_61946();
        }

        @Override
        public boolean screen() {
            return this.mc.field_1755 != null;
        }

        @Override
        public Object menu() {
            return this.open();
        }

        @Override
        public int size() {
            return this.open().field_7761.size();
        }

        @Override
        public int stateId() {
            return this.open().method_37421();
        }

        @Override
        public String title() {
            return this.mc.field_1755 instanceof class_465<?> s && s.method_17577() == this.open() && !(s instanceof class_481) ? s.method_25440().getString() : "";
        }

        @Override
        public Object item(int slot) {
            class_1799 i = this.open().method_7611(slot).method_7677();
            return i.method_7960() ? null : i;
        }

        @Override
        public int count(int slot) {
            return this.open().method_7611(slot).method_7677().method_7947();
        }

        @Override
        public boolean same(Object a, Object b) {
            return class_1799.method_31577((class_1799) a, (class_1799) b);
        }

        @Override
        public Object copy(Object item) {
            return ((class_1799) item).method_7972();
        }

        @Override
        public void command() {
            this.mc.method_1562().method_45730("sell");
        }

        @Override
        public void shiftClick(int slot) {
            this.mc.field_1761.method_2906(this.open().field_7763, slot, 0, class_1713.field_7794, this.mc.field_1724);
        }

        @Override
        public void close() {
            if (this.mc.field_1755 instanceof class_465<?> s && s.method_17577() == this.open()) s.method_25419();
            else this.mc.field_1724.method_7346();
        }
    }
}
