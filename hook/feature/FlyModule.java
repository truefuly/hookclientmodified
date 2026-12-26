package hook.feature;

import hook.event.EventListener;
import hook.event.events.TickEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.SettingVisibility;
import hook.utils.EncryptedString;
import net.minecraft.class_746;
import net.minecraft.class_2828;
import net.minecraft.class_243;

/** Flies in every game mode. Anti Kick goes down a tiny bit now and then, else a server throws you out for floating. */
public final class FlyModule extends Module {
    public enum Mode { Abilities, Velocity }

    /** A server counts you as floating unless a step goes down by more than 0.03125. */
    private static final double DIP = 0.0433;
    private final ModeSetting<Mode> mode = new ModeSetting<>(EncryptedString.of("Mode"), Mode.Abilities, Mode.class).setDescription(EncryptedString.of("Abilities: like creative flying. Velocity: starts and stops at once"));
    private final NumberSetting flySpeed = new NumberSetting(EncryptedString.of("Fly Speed"), 0.01, 1.0, 0.1, 0.01);
    private final BooleanSetting matchVertical = new BooleanSetting(EncryptedString.of("Vertical Speed Match"), false).setDescription(EncryptedString.of("Up and down as fast as sideways"));
    private final BooleanSetting antiKick = new BooleanSetting(EncryptedString.of("Anti Kick"), true).setDescription(EncryptedString.of("Stops servers from kicking you for floating"));
    private final NumberSetting kickDelay = (NumberSetting) new NumberSetting(EncryptedString.of("Anti Kick Delay"), 5.0, 70.0, 20.0, 1.0).setDescription(EncryptedString.of("Ticks between two small dips, a server kicks after 80"));
    private class_746 tracked;
    private float originalSpeed;
    private boolean originalFlying;
    private int sinceDip;

    private static FlyModule instance;

    public FlyModule() {
        super(EncryptedString.of("Fly"), EncryptedString.of("Lets you fly in every game mode"), -1, Category.MISC);
        this.addSettings(this.mode, this.flySpeed, this.matchVertical, this.antiKick, this.kickDelay);
        SettingVisibility.set(this.matchVertical, () -> this.mode.isMode(Mode.Velocity));
        SettingVisibility.set(this.kickDelay, this.antiKick::getValue);
        instance = this;
    }

    @Override
    public void onEnable() {
        this.tracked = null;
        this.sinceDip = 0;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        class_746 p = this.mc.field_1724;
        if (p != null && p == this.tracked) {
            var a = p.method_31549();
            a.method_7248(this.originalSpeed);
            a.field_7479 = a.field_7478 && this.originalFlying;
            if (a.field_7478) p.method_7355();
        }
        this.tracked = null;
        super.onDisable();
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 p = this.mc.field_1724;
        if (p == null || p.method_7325() || p.method_5765() || ClientBots.fights()) return;
        var a = p.method_31549();
        if (this.tracked != p) {
            this.tracked = p;
            this.originalSpeed = a.method_7252();
            this.originalFlying = a.field_7479;
        }
        if (this.mode.isMode(Mode.Abilities)) {
            a.method_7248(this.flySpeed.getFloatValue());
            if (!a.field_7479) {
                a.field_7479 = true;
                if (a.field_7478) p.method_7355();
            }
            return;
        }
        a.method_7248(this.originalSpeed);
        if (a.field_7479) a.field_7479 = false;
        // as fast as creative flying gets with the same number
        double speed = this.flySpeed.getValue() * (p.method_5624() ? 20.0 : 10.0), up = this.flySpeed.getValue() * (this.matchVertical.getValue() ? 10.0 : 5.0);
        var k = p.field_3913.field_54155;
        double f = (k.comp_3159() ? 1 : 0) - (k.comp_3160() ? 1 : 0), s = (k.comp_3161() ? 1 : 0) - (k.comp_3162() ? 1 : 0), len = Math.max(1.0, Math.sqrt(f * f + s * s));
        double yaw = Math.toRadians(p.method_36454()), sin = Math.sin(yaw), cos = Math.cos(yaw);
        p.method_18799(new class_243((s * cos - f * sin) / len * speed, ((k.comp_3163() ? 1 : 0) - (k.comp_3164() ? 1 : 0)) * up, (f * cos + s * sin) / len * speed));
        p.method_38785();
    }

    /** True when this tick's own movement packet was sent and the game's must stay away. */
    public static boolean dip(class_746 p) {
        FlyModule m = instance;
        if (m == null || !m.isEnabled() || !m.antiKick.getValue() || p != m.tracked || p.method_31549().field_7478 || ClientBots.fights() || p.method_24828() || p.method_5765() || p.method_6128()) {
            if (m != null) m.sinceDip = 0;
            return false;
        }
        if (++m.sinceDip < m.kickDelay.getIntValue()) return false;
        m.sinceDip = 0;
        // below the spot the server knows, also while you go up
        double y = Math.min(p.method_23318(), m.lastY) - DIP;
        if (!p.method_73183().method_8587(p, p.method_5829().method_989(0.0, y - p.method_23318(), 0.0))) return false;
        p.field_3944.method_52787(new class_2828.class_2830(new class_243(p.method_23317(), y, p.method_23321()), p.method_36454(), p.method_36455(), false, p.field_5976));
        return true;
    }

    private double lastY = Double.MAX_VALUE;

    static double sentY() {
        return instance == null ? 0.0 : instance.lastY;
    }

    /** The height of the last movement that went out. */
    public static void sent(net.minecraft.class_2596<?> packet) {
        if (instance != null && packet instanceof class_2828 m && m.method_36171()) instance.lastY = m.method_12268(0.0);
    }
}
