package hook.killfx;

import hook.feature.CartTest;
import java.util.Locale;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_310;
import net.minecraft.class_745;
import net.minecraft.class_746;

/** Hidden test: films every kill animation and checks that kills are noticed. */
public final class KillFxTest {
    private static int clock, shot, show = -1, wait, fpsN;
    private static double fpsSum;
    private static Scene scene;
    private static class_745 fake;
    /** Which scene, where the camera stands (x y z yaw pitch; the victim is at 0,0,0 and the killer at -Z), and when to take pictures. */
    private record Show(int effect, double x, double y, double z, float yaw, float pitch, float... at) {
    }

    private static final Show[] SHOWS = {
        new Show(0, -4.5, 1, -8, -28, -10, 0.7f, 1.3f, 1.9f, 2.6f, 3.4f, 4.1f, 4.5f, 5.0f, 5.3f, 5.5f, 5.65f, 5.85f),
        new Show(1, -3.6, 0.4, -3.6, -45, -6, 0.3f, 0.8f, 1.22f, 1.5f, 1.9f, 2.5f, 2.64f, 2.9f, 3.38f, 3.75f, 3.97f, 4.13f, 4.5f, 5.1f, 5.4f, 5.75f, 6.1f),
        new Show(2, -5, 0.8, -8, -28, -19, 0.4f, 0.75f, 1.1f, 1.4f, 2.3f, 2.8f, 3.3f, 3.9f, 4.5f, 5.2f),
        new Show(2, -2, 0.6, -12, -4, -30, 3.8f, 4.6f, 5.4f, 5.65f, 6.2f, 6.8f, 7.5f, 7.75f),
        new Show(3, -3.6, 0.5, -4.4, -42, -2, 0.3f, 0.55f, 0.8f, 1.2f, 1.55f, 2.0f, 2.52f, 3.0f, 3.2f, 3.9f, 4.12f, 4.4f, 4.9f, 5.6f, 6.4f),
        new Show(4, -1.9, 0.1, -3.1, -31, 10, 0.1f, 0.3f, 0.6f, 0.75f, 0.9f, 1.1f, 1.5f, 2.2f, 3.0f),
        new Show(5, -1.9, 0.1, -3.1, -31, 6, 0.08f, 0.25f, 0.44f, 0.53f, 0.62f, 0.8f, 1.1f, 1.7f, 2.3f),
        new Show(6, -1.2, 0.1, -3.4, -19, 10, 0.1f, 0.35f, 0.55f, 0.8f, 1.1f, 1.5f, 2.2f, 3.1f, 5.5f),
        new Show(7, -1.9, 0.1, -3.4, -29, 0, 0.1f, 0.35f, 0.6f, 0.85f, 1.15f, 1.5f, 1.78f, 1.95f, 2.3f),
        new Show(8, -1.9, 0.1, -3.4, -29, 8, 0.1f, 0.35f, 0.6f, 0.9f, 1.2f, 1.5f, 1.7f, 1.8f, 1.95f),
        new Show(9, -1.9, 0.1, -3.6, -28, 2, 0.1f, 0.13f, 0.2f, 0.33f, 0.55f, 0.78f, 1.0f, 1.35f, 1.8f),
    };

    private static String tag() {
        return Integer.toString(show, 36);
    }

    private static void shot(class_310 mc, String name) {
        net.minecraft.class_318.method_22690(mc.field_1697, name + ".png", mc.method_1522(), 1, m -> {
        });
    }

    public static void tick(class_310 mc, class_746 p) {
        clock++;
        KillAnimationModule m = KillAnimationModule.get();
        String only = System.getProperty("hook.killfx.show");
        if (clock == 30) {
            for (String c : new String[]{"gamemode creative", "difficulty peaceful", "gamerule advance_time false", "weather clear", "time set " + System.getProperty("hook.killfx.time", "3000"), "fill -24 149 -24 24 150 24 grass_block", "fill -24 151 -24 24 170 24 air",
                "fill 5 151 6 6 151 8 stone", "tp @s 0.5 152 0.5 0 0"}) CartTest.cmd(c);
            p.method_31549().field_7479 = true;
            for (hook.module.Module o : hook.Hook.INSTANCE.getModuleManager().c()) if (o.isEnabled()) o.toggle(false);
            m.toggle(true);
        }
        if (clock < 90 || VIDEO > 0 && clock > 92 && clock < 600) return;
        mc.field_1690.field_1842 = true;
        if (clock == 90) {
            fake = new class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.fromString("00000000-0000-0000-0000-0000000000" + System.getProperty("hook.killfx.who", "07")), System.getProperty("hook.killfx.name", "Victim")));
            fake.method_5808(0.5, 151, 0.5, 180f, 0f);
            fake.method_5673(class_1304.field_6174, new class_1799(class_1802.field_22028));
            fake.method_5673(class_1304.field_6172, new class_1799(class_1802.field_8396));
            fake.method_5673(class_1304.field_6166, new class_1799(class_1802.field_22030));
        }
        if (Boolean.getBoolean("hook.killfx.demo")) {
            demo(mc, p, m);
            return;
        }
        if ("perf".equals(only)) {
            perf(mc, p, m);
            return;
        }
        if (show >= SHOWS.length) {
            kills(mc, p, m);
            return;
        }
        if (scene == null) {
            show++;
            while (show < SHOWS.length && only != null && !only.contains(tag())) show++;
            shot = 0;
            wait = 0;
            if (show >= SHOWS.length) {
                wait = 0;
                return;
            }
            Show s = SHOWS[show];
            CartTest.cmd("tp @s " + (0.5 + s.x) + " " + (151 + s.y) + " " + (0.5 + s.z) + " " + s.yaw + " " + s.pitch);
            KillAnimationModule.testSpeed = VIDEO > 0 ? 0.17f : 0.35f;
            scene = m.play(s.effect, 0.5, 151, 0.5, 0f, Body.of(fake), Body.of(p));
            fpsSum = 0;
            fpsN = 0;
            return;
        }
        Show s = SHOWS[show];
        p.method_31549().field_7479 = true;
        p.method_36456(s.yaw);
        p.method_36457(s.pitch);
        if (VIDEO > 0) {
            // pictures at a steady pace, to be joined into a film
            if (scene.t * VIDEO >= shot) {
                shot(mc, "film" + show + "_" + String.format(Locale.ROOT, "%04d", shot));
                shot++;
            }
        } else if (shot < s.at.length && scene.t >= s.at[shot]) {
            shot(mc, "kill" + tag() + "_" + String.format(Locale.ROOT, "%02d_%.2f", shot, scene.t));
            shot++;
        }
        if (clock % 10 == 0) for (String c : new String[]{String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f", 0.5 + s.x, 151 + s.y, 0.5 + s.z)}) CartTest.cmd(c);
        fpsSum += mc.method_47599();
        fpsN++;
        if (!m.scenes().contains(scene)) {
            System.out.println("CARTTEST KILLFX show " + show + " effect " + s.effect + " done at " + scene.t + " shots " + shot + "/" + s.at.length + " fps " + Math.round(fpsSum / fpsN) + " quads " + m.fx().quads + " soft " + Fx.softShader() + " ready " + Fx.ready());
            scene = null;
        }
    }

    private static int pause = 200;
    private static long began;

    /** A visible show: every effect at normal speed, again and again. You can walk and look around freely all the time. */
    private static void demo(class_310 mc, class_746 p, KillAnimationModule m) {
        if (clock == 92) {
            CartTest.cmd("title @s times 5 35 10");
            CartTest.cmd("gamemode survival");
            p.method_31549().field_7479 = false;
            CartTest.cmd("tp @s 0.5 151 -4.5 0 0");
        }
        mc.field_1690.field_1842 = false;
        if (scene != null) {
            if (m.scenes().contains(scene)) return;
            scene = null;
            System.out.println("CARTTEST KILLFX took " + (System.currentTimeMillis() - began) / 1000f + " s");
            pause = 60;
        }
        if (pause == 50) {
            show = (show + 1) % m.effects().length;
            CartTest.cmd("title @s actionbar {\"text\":\"" + m.effects()[show].on().getName() + "  (" + (show + 1) + " of " + m.effects().length + ")\"}");
        }
        if (--pause > 0) return;
        KillAnimationModule.testSpeed = 1f;
        began = System.currentTimeMillis();
        // next to wherever you are standing right now
        double a = Math.toRadians(p.method_36454()), x = p.method_23317() - Math.sin(a) * 5, z = p.method_23321() + Math.cos(a) * 5;
        scene = m.play(show, x, 151, z, (float) -a, Body.of(fake), Body.of(p));
        System.out.println("CARTTEST KILLFX demo " + m.effects()[show].on().getName());
    }

    /** Pictures a second of film (0 = only the chosen moments). */
    private static final int VIDEO = Integer.getInteger("hook.killfx.video", 0);
    private static long since;
    private static int low = 9999;

    /** Frames per second without and with every scene at normal speed, seen from where the killer stands. */
    private static void perf(class_310 mc, class_746 p, KillAnimationModule m) {
        mc.method_61964().method_61939();
        if (clock == 90) {
            mc.field_1690.method_42524().method_41748(260);
            mc.field_1690.method_42433().method_41748(false);
            mc.method_61964().method_61938(1000);
            CartTest.cmd("tp @s 0.5 151 -2.9 0 -4");
        }
        int at = (clock - 110) % 130, round = (clock - 110) / 130;
        if (clock < 110) return;
        if (at == 0) {
            m.scenes().clear();
            if (round == 12) {
                System.out.println("CARTTEST DONE killfx");
                mc.method_1592();
                return;
            }
            if (round >= 1 && round <= 10) m.play(round - 1, 0.5, 151, 0.5, 0f, Body.of(fake), Body.of(p));
            if (round == 11) for (int i = 0; i < 3; i++) m.play(i + 1, 0.5 + (i - 1) * 4, 151, 1.5, 0f, Body.of(fake), Body.of(p));
            KillAnimationModule.cost = 0;
            KillAnimationModule.frames = 0;
            KillAnimationModule.quads = 0;
            fpsSum = 0;
            fpsN = 0;
            low = 9999;
        }
        if (at > 25) {
            fpsSum += mc.method_47599();
            fpsN++;
            low = Math.min(low, mc.method_47599());
        }
        if (at == 129) System.out.println(String.format(Locale.ROOT, "CARTTEST KILLFX perf %s: fps %.0f, lowest %d, cpu %.2f ms a frame, most quads %d", round == 0 ? "nothing" : round == 11 ? "three at once" : "effect " + (round - 1), fpsSum / fpsN, low,
            KillAnimationModule.cost / 1.0e6 / Math.max(1, KillAnimationModule.frames), KillAnimationModule.quads));
    }

    private static int before;

    /** Real ways to die: a player whose health drops to 0, a mob killed by the server, and a death that only the chat tells. */
    private static void kills(class_310 mc, class_746 p, KillAnimationModule m) {
        wait++;
        KillAnimationModule.testSpeed = 1f;
        if (wait == 1) {
            m.effects()[4].on().setValue(true);
            m.scenes().clear();
            CartTest.cmd("tp @s 0.5 151 -3.5 0 0");
            mc.field_1687.method_53875(fake);
        }
        if (wait == 20) {
            check("nobody died", m, 0);
            fake.method_6033(0f);
        }
        if (wait == 26) {
            check("died, but not hit by me", m, 0);
            fake.method_6033(20f);
            KillAnimationModule.onAttack(fake);
        }
        if (wait == 32) {
            check("hit by me, still alive", m, 0);
            fake.method_6033(0f);
        }
        if (wait == 36) {
            check("hit by me and died", m, 1);
            System.out.println("CARTTEST KILLFX body hidden " + KillAnimationModule.hides(fake));
            m.scenes().clear();
        }
        if (wait == 60) check("same death counted once", m, 0);
        if (wait == 130) {
            fake.method_6033(20f);
            KillAnimationModule.onAttack(fake);
            m.onPacket(new hook.event.events.PacketReceiveEvent(new net.minecraft.class_7439(net.minecraft.class_2561.method_43470("Victim: gg " + p.method_5477().getString() + " you killed me"), false)));
        }
        if (wait == 134) {
            check("only chatting about it", m, 0);
            m.onPacket(new hook.event.events.PacketReceiveEvent(new net.minecraft.class_7439(net.minecraft.class_2561.method_43470("⚔ Victim was killed by " + p.method_5477().getString()), false)));
        }
        if (wait == 138) {
            check("arena death message", m, 1);
            System.out.println("CARTTEST KILLFX living body hidden " + KillAnimationModule.hides(fake));
            m.scenes().clear();
            CartTest.cmd("difficulty easy");
            CartTest.cmd("summon husk 0.5 151 1.5 {NoAI:1b,Health:1f,Tags:[\"kf\"]}");
        }
        if (wait == 160) {
            for (var e : mc.field_1687.method_18112()) if (e instanceof class_1309 l && e.method_5864() == net.minecraft.class_1299.field_6071) {
                KillAnimationModule.onAttack(l);
                before++;
            }
            CartTest.cmd("kill @e[type=husk]");
        }
        if (wait == 185) {
            check("mob, Mob Kills off (" + before + " seen)", m, 0);
            m.testMobs(true);
            CartTest.cmd("summon husk 0.5 151 1.5 {NoAI:1b,Health:1f,Tags:[\"kf\"]}");
        }
        if (wait == 205) {
            for (var e : mc.field_1687.method_18112()) if (e instanceof class_1309 l && e.method_5864() == net.minecraft.class_1299.field_6071 && !l.method_29504()) KillAnimationModule.onAttack(l);
            CartTest.cmd("kill @e[tag=kf]");
        }
        if (wait == 215) {
            check("mob, Mob Kills on", m, 1);
            m.testMobs(false);
        }
        if (wait == 226) shot(mc, "kill_mob");
        if (wait >= 236) arena(mc, p, m);
    }

    private static final String[] ARENA = {"taken away with the death message", "taken away without a word", "gone long after the hit", "message long after the hit", "in a bundle", "you were killed by them", "title: You killed them", "moved away, nobody killed", "both names, no death", "mace death message", "message with a tag before the name", "they died by somebody else", "fell to death, message only", "fell to death, gone 2.5 s after the hit", "hit, then killed by somebody else", "hit, then they chat", "real fall damage, gone 5 s after the hit", "left the game long after"};
    private static final int[] WANT = {1, 1, 0, 1, 1, 0, 1, 0, 0, 1, 1, 0, 1, 1, 0, 0, 1, 0};
    private static int round = -1, step, peak;

    private static net.minecraft.class_7439 says(String s) {
        return new net.minecraft.class_7439(net.minecraft.class_2561.method_43470(s), false);
    }

    /** Duels: the loser is taken out of the world in the same moment. */
    private static void arena(class_310 mc, class_746 p, KillAnimationModule m) {
        peak = Math.max(peak, m.scenes().size());
        if (round < 0 || ++step == 130) {
            if (round >= 0) System.out.println("CARTTEST KILLFX " + (peak == WANT[round] ? "ok   " : "FAIL ") + "arena: " + ARENA[round] + ": scenes " + peak + " wanted " + WANT[round]);
            peak = 0;
            step = 0;
            m.scenes().clear();
            peak = 0;
            if (++round == ARENA.length) {
                System.out.println("CARTTEST DONE killfx");
                m.toggle(false);
                mc.method_1592();
                return;
            }
            CartTest.cmd("tp @s 0.5 151 -3.5 0 0");
            fake = new class_745(mc.field_1687, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Rival" + round));
            fake.method_5838(-990000 - round);
            fake.method_5808(0.5, 151, 0.5, 180f, 0f);
            mc.field_1687.method_53875(fake);
            return;
        }
        String me = p.method_5477().getString(), he = "Rival" + round;
        boolean noHit = round == 3 || round == 9 || round == 10 || round == 11;
        if (step == 15 && !noHit) KillAnimationModule.onAttack(fake);
        if (round == 16 && step == 110) m.onPacket(new hook.event.events.PacketReceiveEvent(new net.minecraft.class_8143(fake, mc.field_1687.method_48963().method_48827())));
        if (step != (round == 2 || round == 17 ? 105 : round == 13 ? 65 : round == 16 ? 115 : 17)) return;
        java.util.function.Consumer<net.minecraft.class_2596<?>> in = x -> m.onPacket(new hook.event.events.PacketReceiveEvent(x));
        switch (round) {
            case 0, 3 -> in.accept(says(he + " was killed by " + me));
            case 4 -> in.accept(new net.minecraft.class_8042(java.util.List.of(says(he + " was killed by " + me))));
            case 5 -> in.accept(says(me + " was killed by " + he));
            case 6 -> in.accept(new net.minecraft.class_5904(net.minecraft.class_2561.method_43470("You killed " + he)));
            case 7 -> CartTest.cmd("tp @s 0.5 151 -33.5 0 0");
            case 8 -> in.accept(says(he + " joined " + me));
            case 9 -> in.accept(says(he + " was smashed by " + me + " with [Mace]"));
            case 10 -> in.accept(says("\u2620 " + he + " was slain by [VIP] " + me));
            case 11, 14 -> in.accept(says(he + " was killed by Somebody"));
            case 12 -> in.accept(says(he + " fell from a high place"));
            case 15 -> in.accept(says(he + " \u00bb i fell lol"));
            default -> {
            }
        }
        if (round != 5 && round != 6 && round != 8 && round != 11 && round != 12 && round != 15) fake.method_31472();
    }

    private static void check(String what, KillAnimationModule m, int want) {
        System.out.println("CARTTEST KILLFX " + (m.scenes().size() == want ? "ok   " : "FAIL ") + what + ": scenes " + m.scenes().size() + " wanted " + want);
    }
}
