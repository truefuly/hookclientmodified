package hook.feature;

import hook.event.EventListener;
import hook.event.events.PostItemUseEvent;
import hook.event.events.PreItemUseEvent;
import hook.event.events.TickEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.utils.BlockUtil;
import hook.utils.EncryptedString;
import hook.utils.InventoryUtil;
import net.minecraft.class_1268;
import net.minecraft.class_1661;
import net.minecraft.class_1713;
import net.minecraft.class_1750;
import net.minecraft.class_1792;
import net.minecraft.class_1802;
import net.minecraft.class_1937;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_239;
import net.minecraft.class_3965;
import net.minecraft.class_746;

/**
 * You place a respawn anchor, the macro does the rest: one glowstone in, over to the totem in the hotbar (or back to
 * the anchor when there is none, or when you want it that way), and boom.
 */
public final class AnchorMacroModule extends Module {
    public enum Back { Totem, Anchor }

    private static final int TAKE = 0, CHARGE = 1, RETURN = 2, BLOW = 3;
    /** Ticks it waits for the crosshair to come back to the anchor before it gives up. */
    private static final int PATIENCE = 20;

    private final NumberSetting speed = NumberSetting.speed(8.0);
    private final ModeSetting<Back> back = new ModeSetting<Back>(EncryptedString.of("Blow Up With"), Back.Totem, Back.class).setDescription(EncryptedString.of("Totem: goes to the totem in your hotbar first (without one it uses the anchor). Anchor: always goes back to the anchor"));
    private final BooleanSetting fromInventory = new BooleanSetting(EncryptedString.of("Glowstone From Inventory"), true).setDescription(EncryptedString.of("Also works when the glowstone is in your inventory and not in the hotbar"));
    private final BooleanSetting standing = new BooleanSetting(EncryptedString.of("Standing Anchors Too"), false).setDescription(EncryptedString.of("Also does it when you right click an anchor that is already there"));

    /** The anchor it works on, null = nothing to do. */
    private class_2338 target;
    private int step, anchorSlot, waited;
    /** Inventory slot the glowstone came from, -1 = it was in the hotbar. */
    private int borrowed = -1;
    private double tick, due;
    /** Where an anchor could appear with the click that is going on. */
    private class_2338 spot;
    private class_2338 blown;
    private double blownAt;

    public AnchorMacroModule() {
        super(EncryptedString.of("Anchor Macro"), EncryptedString.of("Place a respawn anchor and it charges it and blows it up by itself"), -1, Category.COMBAT);
        this.addSettings(this.speed, this.back, this.fromInventory, this.standing);
    }

    @Override
    public void onDisable() {
        stop();
        blown = null;
        super.onDisable();
    }

    /** Ticks between two steps; 0 = all at once. */
    private double pause() {
        return (10.0 - this.speed.getValue()) * 0.6;
    }

    // ------------------------------------------------------------------ your click

    @EventListener
    public void onPreUse(PreItemUseEvent event) {
        this.spot = null;
        class_746 p = this.mc.field_1724;
        if (p == null || this.mc.field_1687 == null) return;
        if (this.target != null) {
            // your held mouse button must not get in between
            event.cancel();
            return;
        }
        if (!(this.mc.field_1765 instanceof class_3965 hit) || hit.method_17783() != class_239.class_240.field_1332) return;
        class_2338 at = hit.method_17777();
        if (at.equals(this.blown)) {
            event.cancel();
            return;
        }
        if (BlockUtil.isBlockAtPosition(at, class_2246.field_23152) && !p.method_21823()) {
            if (this.standing.getValue() && start(at)) event.cancel();
            return;
        }
        class_1268 hand = p.method_6047().method_31574(class_1802.field_23141) ? class_1268.field_5808 : p.method_6079().method_31574(class_1802.field_23141) ? class_1268.field_5810 : null;
        if (hand != null) this.spot = new class_1750(p, hand, p.method_5998(hand), hit).method_8037().method_10062();
    }

    @EventListener
    public void onPostUse(PostItemUseEvent event) {
        class_2338 at = this.spot;
        this.spot = null;
        if (at == null || this.mc.field_1687 == null || !BlockUtil.isRespawnAnchorUncharged(at)) return;
        if (start(at)) run();
    }

    private boolean start(class_2338 at) {
        // in the nether an anchor only sets your spawn
        if (this.mc.field_1687.method_27983() == class_1937.field_25180) return false;
        boolean charged = BlockUtil.isRespawnAnchorCharged(at);
        if (!charged && hotbar(class_1802.field_8801) < 0 && stored() < 0) return false;
        this.target = at.method_10062();
        this.anchorSlot = this.mc.field_1724.method_31548().method_67532();
        this.step = charged ? RETURN : TAKE;
        this.borrowed = -1;
        this.waited = 0;
        this.due = this.tick + pause();
        return true;
    }

    // ------------------------------------------------------------------ the steps

    @EventListener
    public void onTick(TickEvent event) {
        this.tick++;
        if (this.mc.field_1724 == null || this.mc.field_1687 == null || !this.mc.field_1724.method_5805()) {
            this.target = null;
            this.borrowed = -1;
            this.blown = null;
            return;
        }
        if (this.blown != null && (this.tick - this.blownAt > 12 || !BlockUtil.isBlockAtPosition(this.blown, class_2246.field_23152))) this.blown = null;
        if (this.target != null) run();
    }

    private void run() {
        while (this.target != null && this.due <= this.tick) {
            if (this.mc.field_1755 != null || !BlockUtil.isBlockAtPosition(this.target, class_2246.field_23152)) {
                stop();
                return;
            }
            if (!doStep()) {
                // not looking at the anchor (or sneaking): wait a moment for it
                if (++this.waited > PATIENCE) stop();
                return;
            }
            this.waited = 0;
            // the last step comes a tick sooner, whatever the speed is
            this.due += this.step == BLOW ? Math.max(0.0, pause() - 1.0) : pause();
        }
    }

    private boolean doStep() {
        class_1661 inv = this.mc.field_1724.method_31548();
        switch (this.step) {
            case TAKE -> {
                int slot = hotbar(class_1802.field_8801);
                if (slot < 0) {
                    slot = stored();
                    if (slot < 0) {
                        stop();
                        return true;
                    }
                    // trade places with what is in the hand, and back again afterwards
                    InventoryUtil.swap(this.anchorSlot);
                    trade(slot);
                    this.borrowed = slot;
                } else InventoryUtil.swap(slot);
                this.step = CHARGE;
            }
            case CHARGE -> {
                if (!this.mc.field_1724.method_6047().method_31574(class_1802.field_8801)) {
                    stop();
                    return true;
                }
                class_3965 hit = aim();
                if (hit == null) return false;
                BlockUtil.interactWithBlock(hit, true);
                this.step = RETURN;
            }
            case RETURN -> {
                giveBack();
                int slot = this.back.isMode(Back.Totem) ? hotbar(class_1802.field_8288) : -1;
                if (slot < 0) slot = inv.method_5438(this.anchorSlot).method_31574(class_1802.field_23141) ? this.anchorSlot : hotbar(class_1802.field_23141);
                // the last anchor is gone: any hand works, only not glowstone
                if (slot < 0 && inv.method_5438(this.anchorSlot).method_31574(class_1802.field_8801)) for (int i = 0; i < 9 && slot < 0; i++) if (!inv.method_5438(i).method_31574(class_1802.field_8801)) slot = i;
                InventoryUtil.swap(slot < 0 ? this.anchorSlot : slot);
                this.step = BLOW;
            }
            case BLOW -> {
                if (!BlockUtil.isRespawnAnchorCharged(this.target)) return false;
                class_3965 hit = aim();
                if (hit == null) return false;
                BlockUtil.interactWithBlock(hit, true);
                this.blown = this.target;
                this.blownAt = this.tick;
                this.target = null;
            }
        }
        return true;
    }

    private void stop() {
        if (this.target == null) return;
        this.target = null;
        if (this.mc.field_1724 == null) return;
        giveBack();
        if (this.step != TAKE) InventoryUtil.swap(this.anchorSlot);
    }

    // ------------------------------------------------------------------ helpers

    /** The anchor under the crosshair, null when you look somewhere else. */
    private class_3965 aim() {
        class_746 p = this.mc.field_1724;
        if (p.method_21823()) return null;
        return p.method_5745(p.method_55754(), 1f, false) instanceof class_3965 hit && hit.method_17783() == class_239.class_240.field_1332 && hit.method_17777().equals(this.target) ? hit : null;
    }

    private int hotbar(class_1792 item) {
        class_1661 inv = this.mc.field_1724.method_31548();
        for (int i = 0; i < 9; i++) if (inv.method_5438(i).method_31574(item)) return i;
        return -1;
    }

    private int stored() {
        class_746 p = this.mc.field_1724;
        if (!this.fromInventory.getValue() || p.field_7512 != p.field_7498) return -1;
        for (int i = 9; i < 36; i++) if (p.method_31548().method_5438(i).method_31574(class_1802.field_8801)) return i;
        return -1;
    }

    private void trade(int slot) {
        class_746 p = this.mc.field_1724;
        this.mc.field_1761.method_2906(p.field_7498.field_7763, slot, this.anchorSlot, class_1713.field_7791, p);
    }

    private void giveBack() {
        if (this.borrowed < 0) return;
        if (this.mc.field_1724.field_7512 == this.mc.field_1724.field_7498) trade(this.borrowed);
        this.borrowed = -1;
    }
}
