package hook.feature;

import hook.event.EventListener;
import hook.event.events.PacketSendEvent;
import hook.event.events.TickEvent;
import hook.mixin.MovePacketAccessor;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.SettingVisibility;
import hook.utils.BlockUtil;
import hook.utils.EncryptedString;
import hook.utils.InventoryUtil;
import net.minecraft.class_746;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2828;
import net.minecraft.class_1268;
import net.minecraft.class_1747;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_239;
import net.minecraft.class_243;

/** Takes the damage out of a fall. */
public final class NoFallModule extends Module {
    public enum Mode { Packet, AirPlace, WaterBucket }

    private final ModeSetting<Mode> mode = new ModeSetting<>(EncryptedString.of("Mode"), Mode.Packet, Mode.class).setDescription(EncryptedString.of("Packet: tells the server you stand. Air Place: puts blocks under you. Water Bucket: lands in water"));
    private final BooleanSetting maceFalls = new BooleanSetting(EncryptedString.of("Pause With Mace"), true).setDescription(EncryptedString.of("Keeps the fall while you use a mace, else smash hits lose their damage"));
    private final BooleanSetting pickUp = new BooleanSetting(EncryptedString.of("Pick Water Up"), true);
    private final BooleanSetting onlyDeadly = new BooleanSetting(EncryptedString.of("Only Deadly Falls"), false).setDescription(EncryptedString.of("Small falls hurt like normal, only falls that could kill you are caught"));
    /** How far the server thinks we have fallen, and the height it knows. */
    private double fallen, lastY = Double.NaN;
    private class_2338 water;
    private int waterTicks;

    public NoFallModule() {
        super(EncryptedString.of("No Fall"), EncryptedString.of("No damage from falling"), -1, Category.MISC);
        this.addSettings(this.mode, this.onlyDeadly, this.maceFalls, this.pickUp);
        SettingVisibility.set(this.pickUp, () -> this.mode.isMode(Mode.WaterBucket));
    }

    @Override
    public void onEnable() {
        this.fallen = this.mc.field_1724 == null ? 0 : this.mc.field_1724.field_6017;
        this.lastY = Double.NaN;
        this.water = null;
        super.onEnable();
    }

    /** Blocks we may fall before something has to happen. */
    private double allowed(class_746 p) {
        return this.onlyDeadly.getValue() ? Math.max(3.0, p.method_6032() + p.method_6067() - 1.0) : 3.0;
    }

    private boolean paused(class_746 p) {
        return p.method_31549().field_7478 || p.method_6128() || p.method_5765() || this.maceFalls.getValue() && (p.method_6047().method_31574(class_1802.field_49814) || MaceSwapModule.needsFall());
    }

    @EventListener
    public void onPacket(PacketSendEvent event) {
        if (!(event.packet instanceof class_2828 move)) return;
        class_746 p = this.mc.field_1724;
        if (p == null) return;
        double from = Double.isNaN(this.lastY) ? p.method_23318() : this.lastY, y = move.method_12268(from);
        boolean packet = this.mode.isMode(Mode.Packet) && !this.paused(p);
        double down = from - y;
        this.lastY = y;
        if (down > 0) this.fallen += down;
        else if (down < 0) this.fallen = 0;
        // "standing" ends the fall so far, before the next step makes it long enough to hurt
        if (packet && down > 0 && this.fallen + down + 0.1 > this.allowed(p) - 0.1) ((MovePacketAccessor) move).hook$onGround(true);
        if (move.method_12273()) this.fallen = 0;
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 p = this.mc.field_1724;
        if (p == null || this.mc.field_1687 == null || this.mc.field_1761 == null) return;
        if (this.water != null) this.takeBack(p);
        // the server counts a step before it looks whether we stand and takes one step a tick, so no step may hurt by itself
        class_243 v = p.method_18798();
        if (this.mode.isMode(Mode.Packet) && v.field_1351 < -2.8 && !this.paused(p)) p.method_18800(v.field_1352, -2.8, v.field_1350);
        if (this.mode.isMode(Mode.Packet) || this.water != null || p.method_24828() || p.method_5799() || p.method_18798().field_1351 > -0.3 || this.mc.field_1755 != null || this.paused(p)) return;
        class_243 feet = p.method_73189();
        class_3965 ground = this.mc.field_1687.method_17742(new class_3959(feet, feet.method_1031(0.0, -40.0, 0.0), class_3959.class_3960.field_17558, class_3959.class_242.field_1347, p));
        double left = ground.method_17783() == class_239.class_240.field_1333 ? 40.0 : feet.field_1351 - ground.method_17784().field_1351;
        if (p.field_6017 + left <= this.allowed(p)) return;
        if (this.mode.isMode(Mode.AirPlace)) {
            if (p.field_6017 < 1.3) return;
            class_2338 at = class_2338.method_49637(feet.field_1352, feet.field_1351 - 1.0E-4, feet.field_1350).method_10074();
            int slot = this.block();
            if (slot < 0 || !this.mc.field_1687.method_8320(at).method_45474()) return;
            this.with(p, slot, () -> BlockUtil.interactWithBlock(new class_3965(class_243.method_24953(at), class_2350.field_11036, at, false), true));
            return;
        }
        // the bucket reaches as far as the hand, and the next step must not land first
        if (ground.method_17783() == class_239.class_240.field_1333 || p.method_5751() + left > p.method_55754() || !this.mc.field_1687.method_8316(ground.method_17777()).method_15769()) return;
        int slot = this.slot(class_1802.field_8705);
        if (slot < 0) return;
        this.with(p, slot, () -> this.useDown(p));
        this.water = ground.method_17777().method_10084();
        this.waterTicks = 0;
    }

    private void takeBack(class_746 p) {
        if (++this.waterTicks > 60 || !this.pickUp.getValue()) {
            this.water = null;
            return;
        }
        if (!p.method_5799() && !p.method_24828() || this.waterTicks < 4) return;
        int slot = this.slot(class_1802.field_8550);
        if (slot >= 0 && this.mc.field_1687.method_8316(this.water).method_15771()) this.with(p, slot, () -> this.useDown(p));
        this.water = null;
    }

    private void useDown(class_746 p) {
        float pitch = p.method_36455();
        p.method_36457(hook.utils.MouseTurn.down(p));
        try {
            this.mc.field_1761.method_2919(p, class_1268.field_5808);
        } finally {
            p.method_36457(pitch);
        }
    }

    private void with(class_746 p, int slot, Runnable use) {
        int before = p.method_31548().method_67532();
        InventoryUtil.swap(slot);
        use.run();
        InventoryUtil.swap(before);
    }

    private int slot(net.minecraft.class_1792 item) {
        for (int i = 0; i < 9; i++) if (this.mc.field_1724.method_31548().method_5438(i).method_31574(item)) return i;
        return -1;
    }

    /** A full block that stays where it is put. */
    private int block() {
        for (int i = 0; i < 9; i++) {
            class_1799 s = this.mc.field_1724.method_31548().method_5438(i);
            if (s.method_7909() instanceof class_1747 b && !(b.method_7711() instanceof net.minecraft.class_2346) && !(b.method_7711() instanceof net.minecraft.class_2343)
                    && b.method_7711().method_9564().method_26234(this.mc.field_1687, class_2338.field_10980)) return i;
        }
        return -1;
    }
}
