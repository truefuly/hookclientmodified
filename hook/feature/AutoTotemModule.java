package hook.feature;

import hook.event.EventListener;
import hook.event.events.TickEvent;
import hook.mixin.ItemUseCooldownAccessor;
import hook.mixin.KeyBindingAccessor;
import hook.mixin.MouseSpotAccessor;
import hook.mixin.ScreenSpotAccessor;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.utils.EncryptedString;
import net.minecraft.class_11908;
import net.minecraft.class_1657;
import net.minecraft.class_1713;
import net.minecraft.class_1735;
import net.minecraft.class_1792;
import net.minecraft.class_1802;
import net.minecraft.class_304;
import net.minecraft.class_3675;
import net.minecraft.class_490;
import net.minecraft.class_746;
import org.lwjgl.glfw.GLFW;

/**
 * Keeps a totem in the off hand. It does what you would do, only quicker: opens the inventory, moves the mouse onto a
 * totem, presses the key for the off hand and closes the inventory again. Looked at every frame, so it starts right
 * after a totem popped.
 */
public final class AutoTotemModule extends Module {
    private static AutoTotemModule instance;

    private final NumberSetting speed = NumberSetting.speed(8.0);
    private final NumberSetting delay = new NumberSetting(EncryptedString.of("Delay"), 0.0, 5.0, 1.0, 1.0);
    private final BooleanSetting open = new BooleanSetting(EncryptedString.of("Open Inventory"), true).setDescription(EncryptedString.of("Opens the inventory, moves the mouse onto a totem and presses your off hand key"));
    private final BooleanSetting onlyLow = new BooleanSetting(EncryptedString.of("Only When Low"), false).setDescription(EncryptedString.of("Leaves your shield or other item in the off hand until your health is low"));
    private final NumberSetting below = (NumberSetting) new NumberSetting(EncryptedString.of("Below Health"), 1.0, 20.0, 10.0, 1.0).setDescription(EncryptedString.of("Takes a totem at this health or less, 20 = full. Golden hearts count too"));
    private int delayCounter;

    private enum Step { IDLE, MOVE, CLOSE }

    private Step step = Step.IDLE;
    /** The inventory this module opened (or that was open already). */
    private class_490 screen;
    private boolean opened, useHeld, attackHeld;
    private int slot;
    private long since, rest;
    private double fromX, fromY;

    /** For the hidden test: how the last totem got there and how long it took. */
    static String lastWay = "";
    static long lastTook;

    public AutoTotemModule() {
        super(EncryptedString.of("Auto Totem"), EncryptedString.of("Keeps a totem of undying in your off hand"), -1, Category.COMBAT);
        this.delay.follow(this.speed, 0, 5);
        this.addSettings(this.speed, this.open, this.onlyLow, this.below);
        hook.module.setting.SettingVisibility.set(this.below, this.onlyLow::getValue);
        instance = this;
    }

    @Override
    public void onDisable() {
        if (step != Step.IDLE) finish();
        super.onDisable();
    }

    private static long now() {
        return System.nanoTime() / 1000000L;
    }

    /** How long the way of the mouse takes: 8 ms at speed 10, 28 at 8, 98 at 1. */
    private long pace() {
        return 8 + (10 - speed.getIntValue()) * 10L;
    }

    private boolean hasTotem() {
        if (this.onlyLow.getValue() && mc.field_1724.method_6032() + mc.field_1724.method_6067() > this.below.getValue()) return true;
        return ClientBots.totemsTaken() || mc.field_1724.method_6079().method_31574(class_1802.field_8288);
    }

    // ------------------------------------------------------------------ with the inventory, every frame

    public static void frame() {
        AutoTotemModule m = instance;
        if (m == null || !m.isEnabled()) return;
        if (m.mc.field_1724 == null || m.mc.field_1761 == null) {
            m.step = Step.IDLE;
            m.screen = null;
            return;
        }
        m.run(m.mc.field_1724);
    }

    /** True when the inventory can be used for it now; else the slot is swapped without it. */
    private boolean byInventory() {
        return open.getValue() && !mc.field_1724.method_31549().field_7477 && (mc.field_1755 == null || mc.field_1755 instanceof class_490);
    }

    private void run(class_746 p) {
        long now = now();
        if (step == Step.IDLE) {
            if (now < rest || !byInventory() || mc.method_18506() != null || !p.method_5805() || p.method_7325() || hasTotem() || p.field_7512 != p.field_7498 || !p.field_7512.method_34255().method_7960()) return;
            int at = findItemSlot(class_1802.field_8288);
            if (at < 0) return;
            slot = at;
            since = now;
            opened = mc.field_1755 == null;
            if (opened) {
                useHeld = mc.field_1690.field_1904.method_1434();
                attackHeld = mc.field_1690.field_1886.method_1434();
                mc.method_1507(new class_490(p));
            }
            if (!(mc.field_1755 instanceof class_490 s)) {
                step = Step.IDLE;
                rest = now + 500;
                return;
            }
            screen = s;
            fromX = mc.field_1729.method_1603();
            fromY = mc.field_1729.method_1604();
            step = Step.MOVE;
        }
        if (mc.field_1755 != screen || !p.method_5805()) {
            // closed by somebody else
            step = Step.IDLE;
            screen = null;
            rest = now + 100;
            return;
        }
        if (step == Step.MOVE) {
            if (hasTotem() || !p.method_31548().method_5438(slot).method_31574(class_1802.field_8288)) {
                finish();
                return;
            }
            class_1735 target = screen.method_17577().method_7611(convertSlotIndex(slot));
            float way = Math.min(1f, (now - since) / (float) pace());
            way = way * way * (3f - 2f * way);
            ScreenSpotAccessor spot = (ScreenSpotAccessor) screen;
            var w = mc.method_22683();
            double x = (spot.hook$left() + target.field_7873 + 8.0) * w.method_4480() / w.method_4486(), y = (spot.hook$top() + target.field_7872 + 8.0) * w.method_4507() / w.method_4502();
            mouse(fromX + (x - fromX) * way, fromY + (y - fromY) * way);
            // the slot under the mouse is known once a picture with it there was drawn
            boolean there = way >= 1f && spot.hook$hovered() == target;
            if (!there && now - since < pace() + 250) return;
            boolean key = there && pressKey();
            if (!hasTotem()) {
                key = false;
                mc.field_1761.method_2906(screen.method_17577().field_7763, target.field_7874, 40, class_1713.field_7791, (class_1657) p);
            }
            lastWay = key ? "key" : "click";
            lastTook = now() - since;
            since = now();
            step = Step.CLOSE;
        } else if (now - since >= pace() / 2) finish();
    }

    /** Your own key for the off hand, given to the inventory just like from the keyboard. */
    private boolean pressKey() {
        class_3675.class_306 key = ((KeyBindingAccessor) mc.field_1690.field_1831).getBoundKey();
        int code = key.method_1444();
        if (code < 0) return false;
        if (key.method_1442() == class_3675.class_307.field_1668) screen.method_25404(new class_11908(code, 0, 0));
        else if (key.method_1442() == class_3675.class_307.field_1671) screen.method_25404(new class_11908(-1, code, 0));
        return hasTotem();
    }

    private void mouse(double x, double y) {
        MouseSpotAccessor m = (MouseSpotAccessor) mc.field_1729;
        m.hook$setX(x);
        m.hook$setY(y);
        long window = mc.method_22683().method_4490();
        // the real mouse only while you are in the game
        if (!Boolean.getBoolean("hook.apart") && mc.method_1569() && GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == 1) GLFW.glfwSetCursorPos(window, x, y);
    }

    private void finish() {
        boolean close = opened && mc.field_1755 == screen;
        step = Step.IDLE;
        screen = null;
        // a server that says no is not asked again at once
        rest = now() + 200;
        if (!close) return;
        mc.method_1507(null);
        // go on with what you were doing: the game forgets held mouse buttons and blocks the first hit after a screen
        if (useHeld && down(mc.field_1690.field_1904)) mc.field_1690.field_1904.method_23481(true);
        if (attackHeld && down(mc.field_1690.field_1886)) mc.field_1690.field_1886.method_23481(true);
        ((ItemUseCooldownAccessor) mc).hook$setMissTime(0);
    }

    private boolean down(class_304 k) {
        class_3675.class_306 key = ((KeyBindingAccessor) k).getBoundKey();
        long window = mc.method_22683().method_4490();
        int code = key.method_1444();
        if (code < 0) return false;
        if (key.method_1442() == class_3675.class_307.field_1672) return GLFW.glfwGetMouseButton(window, code) == GLFW.GLFW_PRESS;
        return key.method_1442() == class_3675.class_307.field_1668 && GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS;
    }

    // ------------------------------------------------------------------ without it

    @EventListener
    public void onTick(TickEvent event) {
        if (this.mc.field_1724 == null || this.step != Step.IDLE || this.byInventory()) {
            return;
        }
        // with a chest/container open the slot ids belong to that container - wait until it is closed
        if (this.mc.field_1724.field_7512 != this.mc.field_1724.field_7498) {
            return;
        }
        if (this.hasTotem()) {
            this.delayCounter = this.delay.getIntValue();
        } else if (this.delayCounter > 0) {
            --this.delayCounter;
        } else {
            int slot = this.findItemSlot(class_1802.field_8288);
            if (slot != -1) {
                this.mc.field_1761.method_2906(this.mc.field_1724.field_7512.field_7763, AutoTotemModule.convertSlotIndex(slot), 40, class_1713.field_7791, (class_1657)this.mc.field_1724);
                this.delayCounter = this.delay.getIntValue();
            }
        }
    }

    public int findItemSlot(class_1792 item) {
        if (this.mc.field_1724 == null) {
            return -1;
        }
        for (int slot = 0; slot < 36; ++slot) {
            if (!this.mc.field_1724.method_31548().method_5438(slot).method_31574(item)) continue;
            return slot;
        }
        return -1;
    }

    private static int convertSlotIndex(int slot) {
        return slot < 9 ? slot + 36 : slot;
    }
}
