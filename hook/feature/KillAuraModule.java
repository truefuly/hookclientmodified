package hook.feature;

import hook.event.EventListener;
import hook.event.events.PacketReceiveEvent;
import hook.event.events.TickEvent;
import hook.manager.Friends;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.SettingVisibility;
import hook.utils.EncryptedString;
import hook.utils.EnchantmentUtil;
import hook.utils.InventoryUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.class_746;
import net.minecraft.class_9334;
import net.minecraft.class_2761;
import net.minecraft.class_3489;
import net.minecraft.class_3532;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_5354;
import net.minecraft.class_6025;
import net.minecraft.class_5134;
import net.minecraft.class_1531;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_9285;
import net.minecraft.class_12125;
import net.minecraft.class_1893;
import net.minecraft.class_238;
import net.minecraft.class_3966;
import net.minecraft.class_243;

/** Hits everything you allow around you. Only the server sees the turning, your own view stays where it is. */
public final class KillAuraModule extends Module {
    public enum Holding { Weapons, All }

    public enum Rotate { Always, OnHit, None }

    public enum Shields { Ignore, Break, None }

    public enum Priority { ClosestAngle, LowestDistance, HighestDistance, LowestHealth, HighestHealth }

    public enum Age { Adult, Baby, Both }

    private final ModeSetting<Holding> holding = new ModeSetting<>(EncryptedString.of("Attack When Holding"), Holding.Weapons, Holding.class).setDescription(EncryptedString.of("Weapons: only with the weapons picked below in your hand. All: with anything"));
    private final BooleanSetting swords = new BooleanSetting(EncryptedString.of("Swords"), true).setDescription(EncryptedString.of("Swords count as a weapon"));
    private final BooleanSetting axes = new BooleanSetting(EncryptedString.of("Axes"), true).setDescription(EncryptedString.of("Axes count as a weapon"));
    private final BooleanSetting maces = new BooleanSetting(EncryptedString.of("Maces"), true).setDescription(EncryptedString.of("Maces count as a weapon"));
    private final BooleanSetting spears = new BooleanSetting(EncryptedString.of("Spears"), true).setDescription(EncryptedString.of("Spears count as a weapon"));
    private final BooleanSetting tridents = new BooleanSetting(EncryptedString.of("Tridents"), true).setDescription(EncryptedString.of("Tridents count as a weapon"));
    private final ModeSetting<Rotate> rotate = new ModeSetting<>(EncryptedString.of("Rotate"), Rotate.Always, Rotate.class).setDescription(EncryptedString.of("Turns you to the target, only the server sees it. Always, only for the hit, or never"));
    private final BooleanSetting autoSwitch = new BooleanSetting(EncryptedString.of("Auto Switch"), false).setDescription(EncryptedString.of("Takes your strongest weapon from the hotbar when there is a target"));
    private final BooleanSetting swapBack = new BooleanSetting(EncryptedString.of("Swap Back"), false).setDescription(EncryptedString.of("Goes back to the old slot when nobody is left"));
    private final ModeSetting<Shields> shields = new ModeSetting<>(EncryptedString.of("Shield Mode"), Shields.Break, Shields.class).setDescription(EncryptedString.of("Players behind a shield. Ignore: does not hit them. Break: takes an axe. None: hits anyway"));
    private final BooleanSetting onlyOnClick = new BooleanSetting(EncryptedString.of("Only On Click"), false).setDescription(EncryptedString.of("Only while you hold left click"));
    private final BooleanSetting onlyOnLook = new BooleanSetting(EncryptedString.of("Only On Look"), false).setDescription(EncryptedString.of("Only the one you look at"));

    private final BooleanSetting players = new BooleanSetting(EncryptedString.of("Players"), true).setDescription(EncryptedString.of("Hits players"));
    private final BooleanSetting monsters = new BooleanSetting(EncryptedString.of("Monsters"), false).setDescription(EncryptedString.of("Hits hostile mobs"));
    private final BooleanSetting animals = new BooleanSetting(EncryptedString.of("Other Mobs"), false).setDescription(EncryptedString.of("Hits animals, villagers and all other mobs"));
    private final ModeSetting<Priority> priority = new ModeSetting<>(EncryptedString.of("Priority"), Priority.ClosestAngle, Priority.class).setDescription(EncryptedString.of("Who is hit first"));
    private final NumberSetting maxTargets = (NumberSetting) new NumberSetting(EncryptedString.of("Max Targets"), 1.0, 5.0, 1.0, 1.0).setDescription(EncryptedString.of("How many are hit at once"));
    private final NumberSetting range = (NumberSetting) new NumberSetting(EncryptedString.of("Range"), 0.0, 6.0, 4.5, 0.1).setDescription(EncryptedString.of("How far away a target may be"));
    private final NumberSetting wallsRange = (NumberSetting) new NumberSetting(EncryptedString.of("Walls Range"), 0.0, 6.0, 3.5, 0.1).setDescription(EncryptedString.of("How far it hits through walls"));
    private final ModeSetting<Age> age = new ModeSetting<>(EncryptedString.of("Mob Age"), Age.Adult, Age.class).setDescription(EncryptedString.of("Which mobs are hit: grown ones, babies or both"));
    private final BooleanSetting ignoreFriends = Friends.setting(true, "Never hits players on your friends list");
    private final BooleanSetting ignoreNamed = new BooleanSetting(EncryptedString.of("Ignore Named"), false).setDescription(EncryptedString.of("Leaves mobs with a name tag alone"));
    private final BooleanSetting ignorePassive = new BooleanSetting(EncryptedString.of("Ignore Passive"), true).setDescription(EncryptedString.of("Hits endermen, wolves, piglins and the like only when they are angry"));
    private final BooleanSetting ignoreTamed = new BooleanSetting(EncryptedString.of("Ignore Tamed"), false).setDescription(EncryptedString.of("Leaves tamed animals alone"));

    private final NumberSetting view = (NumberSetting) new NumberSetting(EncryptedString.of("Field Of View"), 30.0, 360.0, 360.0, 10.0).setDescription(EncryptedString.of("Only enemies inside this angle in front of you, 360 = all around"));
    private final BooleanSetting crits = new BooleanSetting(EncryptedString.of("Prefer Crits"), false).setDescription(EncryptedString.of("After a jump it waits until you fall, so the hit is a critical one"));
    private final BooleanSetting natural = new BooleanSetting(EncryptedString.of("Natural Timing"), true).setDescription(EncryptedString.of("Hits now and then a moment later instead of always at the same instant"));
    private final BooleanSetting pauseLag = new BooleanSetting(EncryptedString.of("Pause On Lag"), true).setDescription(EncryptedString.of("Waits while the server does not answer"));
    private final BooleanSetting pauseUse = new BooleanSetting(EncryptedString.of("Pause On Use"), false).setDescription(EncryptedString.of("Waits while you eat, block or draw a bow"));
    private final BooleanSetting pauseCrystal = new BooleanSetting(EncryptedString.of("Pause On Crystals"), true).setDescription(EncryptedString.of("Waits while Auto Crystal is at work"));
    private final BooleanSetting tpsSync = new BooleanSetting(EncryptedString.of("TPS Sync"), true).setDescription(EncryptedString.of("Hits slower when the server runs slower"));
    private final BooleanSetting customDelay = new BooleanSetting(EncryptedString.of("Custom Delay"), false).setDescription(EncryptedString.of("Your own time between hits instead of waiting for a full hit"));
    private final NumberSetting hitDelay = (NumberSetting) new NumberSetting(EncryptedString.of("Hit Delay"), 0.0, 60.0, 11.0, 1.0).setDescription(EncryptedString.of("Ticks between two hits"));
    private final NumberSetting switchDelay = (NumberSetting) new NumberSetting(EncryptedString.of("Switch Delay"), 0.0, 10.0, 0.0, 1.0).setDescription(EncryptedString.of("Ticks to wait after you changed the slot"));

    private static KillAuraModule instance;
    private final List<class_1309> targets = new ArrayList<>();
    /** Ticks since the last hit and until a hit is allowed after a slot change. */
    private int late;
    private int sinceHit = 1000, switchWait, lastSlot = -1, oldSlot = -1, lastTick = -1;
    private boolean ready, turned;
    private float realYaw, realPitch;
    /** The view the server sees while it differs from ours. */
    private final hook.utils.MouseTurn.Hand hand = new hook.utils.MouseTurn.Hand();
    private float seenYaw, seenPitch;
    private boolean turning, fresh;
    private class_1309 handFor;
    private volatile long timeAt;
    private volatile double tps = 20.0;

    public KillAuraModule() {
        super(EncryptedString.of("Kill Aura"), EncryptedString.of("Hits the enemies around you by itself"), -1, Category.COMBAT);
        this.addSettings(this.holding, this.swords, this.axes, this.maces, this.spears, this.tridents, this.rotate, this.autoSwitch, this.swapBack, this.shields, this.onlyOnClick, this.onlyOnLook,
            this.players, this.monsters, this.animals, this.priority, this.maxTargets, this.range, this.wallsRange, this.age, this.ignoreFriends, this.ignoreNamed, this.ignorePassive, this.ignoreTamed,
            this.view, this.crits, this.natural, this.pauseLag, this.pauseUse, this.pauseCrystal, this.tpsSync, this.customDelay, this.hitDelay, this.switchDelay);
        for (BooleanSetting s : new BooleanSetting[]{this.swords, this.axes, this.maces, this.spears, this.tridents}) SettingVisibility.set(s, () -> this.holding.isMode(Holding.Weapons));
        SettingVisibility.set(this.swapBack, this.autoSwitch::getValue);
        SettingVisibility.set(this.maxTargets, () -> !this.onlyOnLook.getValue());
        SettingVisibility.set(this.priority, () -> !this.onlyOnLook.getValue());
        SettingVisibility.set(this.hitDelay, this.customDelay::getValue);
        SettingVisibility.set(this.tpsSync, () -> !this.customDelay.getValue());
        this.moreSettings(this.swords, this.axes, this.maces, this.spears, this.tridents, this.onlyOnClick, this.onlyOnLook, this.age, this.ignoreNamed, this.ignorePassive, this.ignoreTamed,
            this.natural, this.pauseLag, this.pauseUse, this.pauseCrystal, this.tpsSync, this.customDelay, this.hitDelay, this.switchDelay);
        instance = this;
    }

    @Override
    public void onEnable() {
        this.targets.clear();
        this.ready = false;
        this.oldSlot = this.lastSlot = -1;
        this.switchWait = 0;
        this.sinceHit = 1000;
        this.timeAt = 0;
        this.tps = 20.0;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        this.halt(this.mc.field_1724);
        super.onDisable();
    }

    private void halt(class_746 p) {
        this.targets.clear();
        this.ready = false;
        if (this.oldSlot >= 0 && p != null && this.swapBack.getValue()) InventoryUtil.swap(this.oldSlot);
        this.oldSlot = -1;
    }

    /** The server tells the time once every 20 of its ticks. */
    @EventListener
    public void onPacket(PacketReceiveEvent event) {
        if (!(event.packet instanceof class_2761)) return;
        long now = System.currentTimeMillis(), took = now - this.timeAt;
        if (this.timeAt != 0 && took > 200) this.tps = this.tps * 0.6 + class_3532.method_15350(20000.0 / took, 1.0, 20.0) * 0.4;
        this.timeAt = now;
    }

    @EventListener
    public void onTick(TickEvent event) {
        class_746 p = this.mc.field_1724;
        // this event comes twice in a tick (from the player and from the game)
        if (p != null && p.field_6012 == this.lastTick) return;
        this.lastTick = p == null ? -1 : p.field_6012;
        this.sinceHit++;
        if (p == null || this.mc.field_1687 == null || this.mc.field_1761 == null || !p.method_5805() || p.method_7325()) {
            this.halt(null);
            return;
        }
        if (this.pauseUse.getValue() && p.method_6115() || this.onlyOnClick.getValue() && !this.mc.field_1690.field_1886.method_1434()
                || this.pauseLag.getValue() && this.timeAt != 0 && System.currentTimeMillis() - this.timeAt > 2000
                || this.pauseCrystal.getValue() && this.crystals(p)) {
            this.halt(p);
            return;
        }
        this.find(p);
        if (this.targets.isEmpty()) {
            this.halt(p);
            return;
        }
        if (this.autoSwitch.getValue()) {
            boolean axe = this.shields.isMode(Shields.Break) && this.targets.stream().anyMatch(t -> shielded(p, t));
            int slot = axe ? ShieldBreakerModule.findAxeSlot() : -1;
            if (slot < 0) slot = this.best(p);
            int now = p.method_31548().method_67532();
            if (slot >= 0 && slot != now) {
                if (this.oldSlot < 0) this.oldSlot = now;
                InventoryUtil.swap(slot);
            }
        }
        if (!this.weapon(p.method_6047())) {
            this.halt(p);
            return;
        }
        this.ready = this.charged(p) && (!this.crits.getValue() || p.method_24828() || p.method_5799() || p.method_6101() || p.method_5765() || p.method_31549().field_7479 || p.field_6017 > 0.0 && p.method_18798().field_1351 < 0.0);
        if (this.ready && this.late > 0) {
            this.late--;
            this.ready = false;
        }
        // riding: the game sends its movement in another way, so the hit goes out right here
        if (p.method_5765()) this.hits(p);
    }

    private boolean crystals(class_746 p) {
        if (!p.method_6047().method_31574(class_1802.field_8301) && !p.method_6079().method_31574(class_1802.field_8301)) return false;
        Module m = hook.Hook.INSTANCE.getModuleManager().getModuleByClass(AutoCrystalModule.class);
        return m != null && m.isEnabled() && this.mc.field_1690.field_1904.method_1434();
    }

    private boolean charged(class_746 p) {
        int slot = p.method_31548().method_67532();
        if (slot != this.lastSlot) {
            if (this.lastSlot >= 0) this.switchWait = this.switchDelay.getIntValue();
            this.lastSlot = slot;
        }
        if (this.switchWait > 0) {
            this.switchWait--;
            return false;
        }
        if (p.method_75202(p.method_6047(), 0)) return false;
        if (this.customDelay.getValue()) return this.sinceHit >= this.hitDelay.getIntValue();
        if (this.tpsSync.getValue() && this.tps < 19.0 && this.sinceHit < p.method_7279() * 20.0 / this.tps) return false;
        return p.method_7261(0.5f) >= 1.0f;
    }

    // ------------------------------------------------------------------ targets

    private void find(class_746 p) {
        this.targets.clear();
        if (this.onlyOnLook.getValue()) {
            if (this.mc.field_1765 instanceof class_3966 hit && this.allowed(p, hit.method_17782())) this.targets.add((class_1309) hit.method_17782());
            return;
        }
        for (class_1297 e : this.mc.field_1687.method_18112()) if (this.allowed(p, e)) this.targets.add((class_1309) e);
        Comparator<class_1309> order = switch ((Priority) this.priority.getValue()) {
            case LowestDistance -> Comparator.comparingDouble(p::method_5858);
            case HighestDistance -> Comparator.<class_1309>comparingDouble(p::method_5858).reversed();
            case LowestHealth -> Comparator.comparingDouble(class_1309::method_6032);
            case HighestHealth -> Comparator.<class_1309>comparingDouble(class_1309::method_6032).reversed();
            default -> Comparator.comparingDouble(e -> {
                float[] a = angles(p, e);
                return Math.hypot(class_3532.method_15393(a[0] - p.method_36454()), a[1] - p.method_36455());
            });
        };
        this.targets.sort(order);
        int most = this.maxTargets.getIntValue();
        if (this.targets.size() > most) this.targets.subList(most, this.targets.size()).clear();
    }

    private boolean allowed(class_746 p, class_1297 entity) {
        if (!(entity instanceof class_1309 e) || e == p || e == this.mc.method_1560() || !e.method_5805() || e instanceof class_1531) return false;
        double away = Math.sqrt(near(p, e).method_1025(p.method_33571()));
        if (this.view.getValue() < 360.0) {
            float[] a = angles(p, e);
            if (Math.hypot(class_3532.method_15393(a[0] - p.method_36454()), a[1] - p.method_36455()) > this.view.getValue() / 2.0) return false;
        }
        if (away > this.range.getValue() || away > this.wallsRange.getValue() && !p.method_6057(e)) return false;
        if (e instanceof class_1657 other) {
            if (!this.players.getValue() || other.method_68878() || other.method_7325() || Friends.skip(this.ignoreFriends, e)) return false;
            return !this.shields.isMode(Shields.Ignore) || !shielded(p, e);
        }
        if (!(e instanceof class_1569 ? this.monsters : this.animals).getValue()) return false;
        if (this.ignoreNamed.getValue() && e.method_16914()) return false;
        if (this.ignoreTamed.getValue() && e instanceof class_6025 pet && pet.method_66287() != null) return false;
        // the client knows it from their raised arms and red eyes
        if (this.ignorePassive.getValue() && calm(e)) return false;
        return this.age.isMode(Age.Both) || e.method_6109() == this.age.isMode(Age.Baby);
    }

    private static boolean calm(class_1309 e) {
        if (e instanceof net.minecraft.class_1560 m) return !m.method_7028();
        if (e instanceof net.minecraft.class_4836 || e instanceof net.minecraft.class_1590) return !((net.minecraft.class_1308) e).method_6510();
        return e instanceof class_5354 n && e instanceof net.minecraft.class_1493 && !n.method_29511();
    }

    /** The point of its box that is closest to our eyes. */
    private static class_243 near(class_746 p, class_1297 e) {
        class_238 b = e.method_5829();
        class_243 eye = p.method_33571();
        return new class_243(class_3532.method_15350(eye.field_1352, b.field_1323, b.field_1320), class_3532.method_15350(eye.field_1351, b.field_1322, b.field_1325), class_3532.method_15350(eye.field_1350, b.field_1321, b.field_1324));
    }

    /** Behind a shield, seen from where we stand. */
    static boolean shielded(class_746 p, class_1309 e) {
        if (!(e instanceof class_1657) || !ShieldBreakerModule.isShielding(e)) return false;
        double yaw = Math.toRadians(e.method_5791());
        return (p.method_23317() - e.method_23317()) * -Math.sin(yaw) + (p.method_23321() - e.method_23321()) * Math.cos(yaw) > 0.0;
    }

    // ------------------------------------------------------------------ weapons

    private boolean weapon(class_1799 s) {
        if (this.holding.isMode(Holding.All)) return true;
        return this.swords.getValue() && s.method_31573(class_3489.field_42611) || this.axes.getValue() && s.method_31573(class_3489.field_42612) || this.maces.getValue() && s.method_31574(class_1802.field_49814)
            || this.spears.getValue() && s.method_31573(class_3489.field_63257) || this.tridents.getValue() && s.method_31574(class_1802.field_8547);
    }

    /** The slot that hurts most, -1 = none. */
    private int best(class_746 p) {
        int best = -1, held = p.method_31548().method_67532();
        double most = 0.0;
        for (int i = 0; i < 9; i++) {
            class_1799 s = p.method_31548().method_5438(i);
            if (s.method_7960() || !this.weapon(s)) continue;
            double d = s.method_58695(class_9334.field_49636, class_9285.field_49326).method_57481(class_5134.field_23721, 1.0, class_1304.field_6173);
            if (EnchantmentUtil.hasEnchantment(s, class_1893.field_9118)) d += 3.0;
            double fall = p.field_6017;
            if (s.method_31574(class_1802.field_49814) && fall > 1.5) d += fall <= 3 ? 4 * fall : fall <= 8 ? 12 + 2 * (fall - 3) : 22 + fall - 8;
            if (d > most || d == most && i == held) {
                most = d;
                best = i;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ turning and hitting

    private static float[] angles(class_746 p, class_1309 e) {
        class_243 eye = p.method_33571();
        double x = e.method_23317() - eye.field_1352, y = e.method_23318() + e.method_5751() / 2 - eye.field_1351, z = e.method_23321() - eye.field_1350;
        return new float[]{(float) Math.toDegrees(Math.atan2(z, x)) - 90.0f, class_3532.method_15363((float) -Math.toDegrees(Math.atan2(y, Math.sqrt(x * x + z * z))), -90.0f, 90.0f)};
    }

    /** Right before the movement of this tick goes out: the server sees a hand turning us to the target, and back again afterwards. */
    public static void before(class_746 p) {
        KillAuraModule m = instance;
        if (m == null || p != m.mc.field_1724) return;
        class_1309 at = m.isEnabled() && !m.targets.isEmpty() && !p.method_5765() && (m.rotate.isMode(Rotate.Always) || m.rotate.isMode(Rotate.OnHit) && m.soon(p)) ? m.targets.getFirst() : null;
        if (at == null && !m.turning) return;
        m.realYaw = p.method_36454();
        m.realPitch = p.method_36455();
        if (!m.turning) {
            m.turning = true;
            m.seenYaw = m.realYaw;
            m.seenPitch = m.realPitch;
            m.hand.stop();
            m.handFor = null;
            m.fresh = true;
        }
        float[] a = at == null ? new float[]{m.realYaw, m.realPitch} : angles(p, at);
        // back the way it came, not all the way round
        double y = at == null && Math.abs(a[0] - m.seenYaw) < 270.0f ? a[0] - m.seenYaw : class_3532.method_15393(a[0] - m.seenYaw), x = a[1] - m.seenPitch, left = Math.hypot(y, x);
        if (at == null && left < hook.utils.MouseTurn.step() * 0.75) {
            m.turning = false;
            // the server may have seen a full turn: go on from there, on the screen it looks the same
            float round = Math.round((m.seenYaw - m.realYaw) / 360.0f) * 360.0f;
            if (round != 0.0f) {
                p.method_36456(m.realYaw + round);
                p.field_5982 += round;
            }
            return;
        }
        if (at != m.handFor || m.fresh) m.hand.start(130.0, left);
        m.handFor = at;
        m.fresh = false;
        double[] go = m.hand.move(y, x, 0.05);
        float[] to = hook.utils.MouseTurn.from(m.seenYaw, m.seenPitch, go[0], go[1]);
        // close to the end a step may be all that is left
        if (to[0] == m.seenYaw && to[1] == m.seenPitch) to = hook.utils.MouseTurn.from(m.seenYaw, m.seenPitch, y, x);
        m.turned = true;
        p.method_36456(m.seenYaw = to[0]);
        p.method_36457(m.seenPitch = to[1]);
    }

    /** Is the next hit so close that the hand has to start now? */
    private boolean soon(class_746 p) {
        return this.ready || (this.customDelay.getValue() ? this.sinceHit >= this.hitDelay.getIntValue() - 6 : p.method_7261(6.5f) >= 1.0f);
    }

    /** Does the server see us looking at them? */
    private boolean facing(class_746 p, class_1309 e) {
        class_243 eye = p.method_33571();
        class_238 b = e.method_5829().method_1014(0.1);
        return b.method_1006(eye) || b.method_992(eye, eye.method_1019(class_243.method_1030(this.seenPitch, this.seenYaw).method_1021(8.0))).isPresent();
    }

    /** Right after it: the hit, then our own view again. */
    public static void after(class_746 p) {
        KillAuraModule m = instance;
        if (m == null || p != m.mc.field_1724) return;
        try {
            if (m.isEnabled()) m.hits(p);
        } finally {
            if (m.turned) {
                m.turned = false;
                p.method_36456(m.realYaw);
                p.method_36457(m.realPitch);
            }
        }
    }

    private void hits(class_746 p) {
        if (!this.ready) return;
        if (!this.rotate.isMode(Rotate.None) && !p.method_5765() && (!this.turning || this.targets.isEmpty() || !this.facing(p, this.targets.getFirst()))) return;
        this.ready = false;
        // sprinting turns a crit into a knockback hit
        if (this.crits.getValue() && !p.method_24828() && p.method_5624() && p.field_6017 > 0.0) {
            p.method_5728(false);
            this.mc.method_1562().method_52787(new net.minecraft.class_2848(p, net.minecraft.class_2848.class_2849.field_12985));
        }
        class_12125 spear = p.method_6047().method_58694(class_9334.field_63631);
        boolean hit = false;
        if (spear != null) {
            // a spear stabs where we look and hits all in its way
            this.mc.field_1761.method_75407(spear);
            p.method_6104(class_1268.field_5808);
            hit = true;
        } else for (class_1309 e : this.targets) {
            if (!e.method_5805() || e.method_31481()) continue;
            this.mc.field_1761.method_2918(p, e);
            p.method_6104(class_1268.field_5808);
            hit = true;
        }
        if (hit) {
            this.sinceHit = 0;
            double r = java.util.concurrent.ThreadLocalRandom.current().nextDouble();
            this.late = !this.natural.getValue() || this.customDelay.getValue() || r < 0.6 ? 0 : r < 0.92 ? 1 : 2;
        }
    }

    static String testState() {
        return "delay " + instance.customDelay.getValue() + " " + instance.hitDelay.getIntValue() + " targets " + instance.targets.size() + " ready " + instance.ready + " tps " + Math.round(instance.tps);
    }
}
