package hook.feature;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_310;
import net.minecraft.class_5134;
import net.minecraft.class_746;

/**
 * Some servers send fake or random health for other players. This watches whether the shown health makes sense
 * (it should drop when the player gets hit and not jump around without a reason) and, when it does not, keeps its own
 * guess: hits take off an estimated amount, and health slowly comes back over time.
 */
final class HealthEstimate {
    private static final class State {
        int age = -1, hurt, odd, good;
        int eating, healEvery, healLeft;
        boolean enchanted;
        float reported = -1.0f, guess, absorb, healPart;
        boolean fake;
    }

    private static final Map<Integer, State> STATES = new HashMap<>();
    private static int cleanAge;

    private HealthEstimate() {
    }

    /** The estimated health when the server's value can't be trusted, else NaN. */
    static float of(class_1309 e) {
        if (!(e instanceof class_1657)) return Float.NaN;
        class_310 mc = class_310.method_1551();
        class_746 me = mc.field_1724;
        if (me == null) return Float.NaN;
        if (me.field_6012 - cleanAge > 600) {
            cleanAge = me.field_6012;
            STATES.entrySet().removeIf(en -> mc.field_1687 == null || mc.field_1687.method_8469(en.getKey()) == null);
        }
        float max = Math.max(1.0f, e.method_6063());
        State s = STATES.computeIfAbsent(e.method_5628(), k -> new State());
        float hp = e.method_6032();
        if (s.age < 0) {
            s.age = e.field_6012;
            s.reported = hp;
            s.guess = hp > 0.0f && hp <= max ? hp : max;
            s.hurt = e.field_6235;
        }
        // one step per game tick of that player
        while (s.age < e.field_6012) {
            s.age++;
            s.guess = Math.min(max, s.guess + 1.0f / 80.0f);
            // a golden apple: watch them eat it, then add its absorption and regeneration
            net.minecraft.class_1799 using = e.method_6115() ? e.method_6030() : null;
            boolean gold = using != null && using.method_7909() == net.minecraft.class_1802.field_8463;
            boolean god = using != null && using.method_7909() == net.minecraft.class_1802.field_8367;
            if (gold || god) {
                s.eating++;
                s.enchanted = god;
            } else {
                if (s.eating >= 28) {
                    // golden: absorption 4, regeneration II for 5 s; enchanted: absorption 16, regeneration II for 20 s
                    s.absorb = Math.max(s.absorb, s.enchanted ? 16.0f : 4.0f);
                    s.healEvery = 25;
                    s.healLeft = s.enchanted ? 400 : 100;
                }
                s.eating = 0;
            }
            if (s.healLeft > 0) {
                s.healLeft--;
                if (++s.healPart >= s.healEvery) {
                    s.healPart = 0;
                    s.guess = Math.min(max, s.guess + 1.0f);
                }
            }
        }
        boolean hit = e.field_6235 > s.hurt && e.field_6235 >= 8;
        s.hurt = e.field_6235;
        float change = hp - s.reported;
        boolean impossible = hp <= 0.0f && e.method_5805() || hp > max + 0.01f || Float.isNaN(hp);
        if (hit) {
            float d = damage(me, e);
            float fromAbsorb = Math.min(s.absorb, d);
            s.absorb -= fromAbsorb;
            s.guess = Math.max(0.5f, s.guess - (d - fromAbsorb));
            // a real hit lowers the health; a value that stays or goes up on a hit is not real
            if (change >= -0.01f) s.odd++; else s.good++;
        } else if (change > 2.5f) {
            // health jumping up by a lot without any reason
            s.odd++;
        } else if (change < -0.01f) {
            s.good++;
        }
        if (impossible) s.odd += 2;
        s.reported = hp;
        if (!s.fake && s.odd >= 2 && s.odd > s.good) s.fake = true;
        if (s.fake && s.good > s.odd + 6) {
            s.fake = false;
            s.odd = s.good = 0;
        }
        if (!s.fake) {
            if (!impossible) s.guess = hp;
            return Float.NaN;
        }
        return s.guess + s.absorb;
    }

    /** About how much one hit took: your weapon against their armor when it was you, else a normal hit. */
    private static float damage(class_746 me, class_1309 e) {
        class_310 mc = class_310.method_1551();
        float dmg = 2.0f;
        if (mc.field_1692 == e && me.method_5739(e) <= 4.5f) dmg = (float) me.method_45325(class_5134.field_23721);
        float armor = e.method_6096();
        float tough = (float) e.method_45325(class_5134.field_23725);
        float cut = Math.min(20.0f, Math.max(armor / 5.0f, armor - dmg / (2.0f + tough / 4.0f)));
        return Math.max(0.5f, dmg * (1.0f - cut / 25.0f));
    }
}
