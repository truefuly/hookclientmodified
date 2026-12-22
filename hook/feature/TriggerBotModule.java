package hook.feature;

import hook.event.EventListener;
import hook.event.events.AttackEvent;
import hook.event.events.TickEvent;
import hook.manager.EventManager;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.utils.EncryptedString;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1802;
import net.minecraft.class_239;
import net.minecraft.class_3966;
import net.minecraft.class_1268;
import net.minecraft.class_243;
import net.minecraft.class_3532;
import net.minecraft.class_1792;
import net.minecraft.class_3489;

public final class TriggerBotModule extends Module {
    private final NumberSetting range = new NumberSetting(EncryptedString.of("Range"), 1.0, 6.0, 4.25, 0.05).getValue(EncryptedString.of("Maximum distance to the target in blocks"));
    private final BooleanSetting playersOnly = new BooleanSetting(EncryptedString.of("Players Only"), true).setDescription(EncryptedString.of("Ignores mobs and animals"));
    private final BooleanSetting ignoreFriends = hook.manager.Friends.setting(true, "Never attacks players on your friends list");
    private final BooleanSetting weaponsOnly = new BooleanSetting(EncryptedString.of("Weapons Only"), false).setDescription(EncryptedString.of("Only attacks while holding a sword, axe, mace or spear"));
    private final BooleanSetting swordOnly = new BooleanSetting(EncryptedString.of("Sword Only"), false).setDescription(EncryptedString.of("Only attacks while holding a sword"));
    private final BooleanSetting onlyCrit = new BooleanSetting(EncryptedString.of("Only Crit"), false).setDescription(EncryptedString.of("Only hits while falling, so every hit is a critical hit"));
    private final BooleanSetting verticalAim = new BooleanSetting(EncryptedString.of("Vertical Aim"), false).setDescription(EncryptedString.of("Moves your crosshair up or down to their head before the hit"));
    private final NumberSetting verticalAimSpeed = new NumberSetting(EncryptedString.of("Vertical Aim Speed"), 1.0, 90.0, 12.0, 1.0).getValue(EncryptedString.of("How fast it may turn, in degrees per tick"));
    private final BooleanSetting requireCooldown = new BooleanSetting(EncryptedString.of("Require Attack Cooldown"), true).setDescription(EncryptedString.of("Waits for a fully charged hit"));
    private final BooleanSetting attackWhileUsing = new BooleanSetting(EncryptedString.of("Attack While Using Items"), false).setDescription(EncryptedString.of("Also attacks while eating, blocking or drawing a bow"));

    private final NumberSetting reaction = new NumberSetting(EncryptedString.of("Reaction Time"), 0.0, 300.0, 60.0, 10.0).getValue(EncryptedString.of("Milliseconds from seeing a new target to the first hit, a bit different every time"));
    private final BooleanSetting natural = new BooleanSetting(EncryptedString.of("Natural Timing"), true).setDescription(EncryptedString.of("Hits now and then a moment later instead of always at the same instant"));
    private final BooleanSetting skipShields = new BooleanSetting(EncryptedString.of("Skip Shields"), true).setDescription(EncryptedString.of("Waits while they block you, unless you hold an axe or Shield Breaker is on"));
    private final BooleanSetting skipInvulnerable = new BooleanSetting(EncryptedString.of("Skip Red Targets"), false).setDescription(EncryptedString.of("Waits while they are still red from the last hit and take no full damage"));

    private int seen = -1, wait, lastTick = -1;
    private long seenAt, reactAfter, lastLook;

    public TriggerBotModule() {
        super(EncryptedString.of("Trigger Bot"), EncryptedString.of("Hits the target under your crosshair automatically"), -1, Category.COMBAT);
        this.addSettings(this.range, this.playersOnly, this.ignoreFriends, this.weaponsOnly, this.swordOnly, this.onlyCrit, this.verticalAim, this.verticalAimSpeed, this.reaction, this.skipShields, this.natural, this.skipInvulnerable, this.requireCooldown, this.attackWhileUsing);
        this.moreSettings(this.natural, this.skipInvulnerable, this.swordOnly, this.verticalAimSpeed, this.requireCooldown, this.attackWhileUsing);
    }

    @EventListener
    public void onTick(TickEvent event) {
        if (this.mc.field_1724 == null || this.mc.field_1687 == null || this.mc.field_1755 != null) return;
        if (!this.attackWhileUsing.getValue() && this.mc.field_1724.method_6115()) return;
        // this event comes twice in a tick
        boolean fresh = this.mc.field_1724.field_6012 != this.lastTick;
        this.lastTick = this.mc.field_1724.field_6012;
        class_1297 look = this.mc.field_1765 instanceof class_3966 h ? h.method_17782() : null;
        long now = System.currentTimeMillis();
        if (look != null && look.method_5628() != this.seen) {
            // the same one again within a moment needs no new reaction
            this.seen = look.method_5628();
            this.seenAt = now;
            this.reactAfter = (long) (this.reaction.getValue() * Math.max(0.6, Math.min(1.5, 1.0 + java.util.concurrent.ThreadLocalRandom.current().nextGaussian() * 0.2)));
            this.lastLook = now;
        }
        if (look != null) this.lastLook = now;
        else if (now - this.lastLook > 400) this.seen = -1;
        if (this.requireCooldown.getValue() && this.mc.field_1724.method_7261(0.5f) < 1.0f) return;
        if (this.onlyCrit.getValue() && !this.canCrit()) return;
        if (!(this.mc.field_1765 instanceof class_3966 hit)) return;

        class_1297 target = hit.method_17782();
        if (!this.wanted(target) || now - this.seenAt < this.reactAfter) return;
        class_1309 living = (class_1309) target;
        if (this.skipShields.getValue() && KillAuraModule.shielded(this.mc.field_1724, living) && !(this.mc.field_1724.method_6047().method_7909() instanceof net.minecraft.class_1743)) {
            Module breaker = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(ShieldBreakerModule.class);
            if (breaker == null || !breaker.isEnabled() || ShieldBreakerModule.findAxeSlot() < 0) return;
        }
        if (this.skipInvulnerable.getValue() && living.field_6235 > 0) return;
        // a crit has only a few ticks, there it never waits
        if (this.natural.getValue() && !this.onlyCrit.getValue() && this.wait > 0) {
            if (fresh) this.wait--;
            return;
        }

        // sprinting turns a crit into a knockback hit: drop the sprint right before the hit
        if (this.onlyCrit.getValue() && this.mc.field_1724.method_5624()) {
            this.mc.field_1724.method_5728(false);
            this.mc.method_1562().method_52787(new net.minecraft.class_2848(this.mc.field_1724, net.minecraft.class_2848.class_2849.field_12985));
        }
        AttackEvent attackEvent = new AttackEvent();
        EventManager.b(attackEvent);
        if (attackEvent.isCancelled()) return;
        this.mc.field_1761.method_2918(this.mc.field_1724, target);
        this.mc.field_1724.method_6104(class_1268.field_5808);
        double r = java.util.concurrent.ThreadLocalRandom.current().nextDouble();
        this.wait = r < 0.6 ? 0 : r < 0.92 ? 1 : 2;
    }

    /** Same checks vanilla uses for a critical hit: charged, falling, in the air, not climbing/swimming/riding/blind (sprint is dropped before the hit). */
    private boolean canCrit() {
        class_1657 p = this.mc.field_1724;
        return p.method_7261(0.5f) > 0.9f && p.field_6017 > 0.0 && p.method_18798().field_1351 < 0.0 && !p.method_24828() && !p.method_6101() && !p.method_5799() && !p.method_5765() && !p.method_6059(net.minecraft.class_1294.field_5919);
    }

    private final hook.utils.MouseTurn.Hand hand = new hook.utils.MouseTurn.Hand();
    private final hook.utils.MouseTurn.Rest rest = new hook.utils.MouseTurn.Rest();
    private class_1297 aimed;
    private long lastFrame;

    /** Vertical Aim: up or down to the head at the speed of a hand, while the next hit charges. */
    @EventListener
    public void onFrame(hook.event.events.Render3DEvent event) {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - this.lastFrame) / 1.0e9);
        this.lastFrame = now;
        net.minecraft.class_746 p = this.mc.field_1724;
        class_1309 target = p != null && this.verticalAim.getValue() && this.mc.field_1755 == null && this.mc.field_1765 instanceof class_3966 hit
            && hit.method_17782() instanceof class_1309 e && p.method_7261(0.5f) > 0.6f && this.wanted(e) ? e : null;
        if (target == null) {
            this.aimed = null;
            return;
        }
        class_243 d = target.method_5836(event.tickDelta).method_1020(p.method_5836(event.tickDelta));
        double left = -Math.toDegrees(Math.atan2(d.field_1351, Math.sqrt(d.field_1352 * d.field_1352 + d.field_1350 * d.field_1350))) - p.method_36455();
        if (target != this.aimed) {
            this.aimed = target;
            this.hand.stop();
            this.rest.clear();
            this.hand.start(this.verticalAimSpeed.getValue(), Math.abs(left));
        }
        hook.utils.MouseTurn.by(p, 0.0, this.hand.move(0.0, left, Math.max(0.0005, dt))[1], this.rest);
    }

    /** Someone the settings allow to hit, with an allowed weapon in your hand. */
    private boolean wanted(class_1297 target) {
        net.minecraft.class_746 p = this.mc.field_1724;
        if (!this.attackWhileUsing.getValue() && p.method_6115()) return false;
        class_1792 held = p.method_6047().method_7909();
        if (this.swordOnly.getValue() && !held.method_40131().method_40220(class_3489.field_42611)) return false;
        if (!this.swordOnly.getValue() && this.weaponsOnly.getValue() && !held.method_40131().method_40220(class_3489.field_48305)) return false;
        if (!(target instanceof class_1309) || target == p || !target.method_5805()) return false;
        if (this.playersOnly.getValue() && !(target instanceof class_1657) || hook.manager.Friends.skip(this.ignoreFriends, target)) return false;
        if (target instanceof class_1657 player && player.method_68878()) return false;
        return p.method_5739(target) <= this.range.getValue() && p.method_6057(target);
    }
}
