package hook.feature;

import hook.bots.base.Module;
import hook.bots.base.ModuleRegistry;
import hook.bots.config.ConfigSetting;
import com.google.gson.JsonParser;
import java.net.InetAddress;
import net.minecraft.class_1802;
import net.minecraft.class_310;
import net.minecraft.class_746;

/** Tests only: two hidden games on this computer, the same crystal bot on both sides. The world can only be reached from this computer itself. */
final class MirrorTest {
    static final boolean GUEST = System.getProperty("hook.carttest") != null && "guest".equals(System.getProperty("hook.mirror")), HOST = System.getProperty("hook.carttest") != null && "host".equals(System.getProperty("hook.mirror"));
    static final boolean TWO = Boolean.getBoolean("hook.mirror.two");
    /** The sword bot on both sides instead of the crystal bot. */
    private static final boolean SWORD = Boolean.getBoolean("hook.mirror.sword");
    private static final int PORT = Integer.getInteger("hook.mirror.port", 25931);
    private static int ready, gone, dead;
    private static long last;

    static void open(class_310 mc) {
        try {
            var srv = mc.method_1576();
            srv.method_3864(false);
            srv.method_3787().method_14354(InetAddress.getLoopbackAddress(), PORT);
            System.out.println("CARTTEST BOT open on " + PORT);
        } catch (Exception e) {
            System.out.println("CARTTEST BOT FAIL open " + e);
        }
    }

    static void tick(class_310 mc, class_746 p) {
        if (System.nanoTime() - last < 40_000_000L && p != null && p.field_6012 % 1 == 0 && ready == p.field_6012) return;
        last = System.nanoTime();
        if (p == null || mc.field_1687 == null) {
            if (ready > 0 && ++gone > 200) mc.method_1592();
            return;
        }
        gone = 0;
        ready = p.field_6012;
        if (FIGHT != null) {
            fight(mc, p);
            return;
        }
        Module m = null;
        for (Module x : ModuleRegistry.getModules()) if (x.getClass().getSimpleName().equals(SWORD ? "SwordPvpBot" : "CrystalPvpBot")) m = x;
        ClientBots.Bot w = null;
        for (ClientBots.Bot x : ClientBots.BOTS) if (x.bot == m) w = x;
        if (w == null) return;
        if (!p.method_5805()) {
            if (m.isEnabled()) w.toggle();
            if (++dead % 12 == 3) p.method_7331();
            return;
        }
        dead = 0;
        if (mc.field_1755 instanceof net.minecraft.class_433) mc.method_1507(null);
        // the kit is there and the fight begins; without it he waits
        var other = mc.field_1687.method_18456().stream().filter(x -> x != p && !x.method_5477().getString().startsWith("Slam")).findFirst().orElse(null);
        boolean kit = SWORD ? p.method_31548().method_5438(0).method_31574(class_1802.field_8802) && p.method_6063() > 500.0F : p.method_31548().method_5438(1).method_31574(class_1802.field_8281) && (p.method_6079().method_31574(class_1802.field_8288) || m.isEnabled());
        boolean go = kit && !p.method_31549().field_7477 && other != null && !other.method_31549().field_7477;
        if (go && !m.isEnabled() && ++wait > 30) {
            for (String v : System.getProperty("hook.bots.set", "").split(";")) if (v.contains("=")) for (ConfigSetting c : m.getSettings())
                if (c.getSettingName().replace(" ", "").equals(v.substring(0, v.indexOf('=')))) c.applyJsonValue(JsonParser.parseString("\"" + v.substring(v.indexOf('=') + 1).replace('_', ' ') + "\""));
            System.out.println("CARTTEST BOT guest fights");
            if (!slowed) { slowed = true; SparringTest.slow(Integer.getInteger("hook.duel.ping", 0) / 2); }
            w.toggle();
            wait = 0;
        } else if (!kit && m.isEnabled()) w.toggle();
    }

    /** hook.mirror.bot=SpearMaceBot or CartBot: this one fights in the other game. */
    private static final String FIGHT = System.getProperty("hook.mirror.bot");

    private static void fight(class_310 mc, class_746 p) {
        FightBase b = null;
        for (FightBase x : FightBase.ALL) if (x.getClass().getSimpleName().equals(FIGHT)) b = x;
        if (b == null) return;
        if (!p.method_5805()) {
            if (b.isEnabled()) b.toggle();
            if (++dead % 12 == 3) p.method_7331();
            return;
        }
        dead = 0;
        if (b.isEnabled() && p.field_6012 % 500 == 499) System.out.println("CARTTEST FIT guest " + b.testState() + " | " + b.looks());
        if (mc.field_1755 instanceof net.minecraft.class_433) mc.method_1507(null);
        var other = mc.field_1687.method_18456().stream().filter(x -> x != p).findFirst().orElse(null);
        boolean kit = !p.method_31548().method_5438(0).method_7960() && (p.method_6079().method_31574(class_1802.field_8288) || b.isEnabled());
        if (kit && !b.isEnabled() && !p.method_31549().field_7477 && other != null && !other.method_31549().field_7477 && ++wait > 34) {
            wait = 0;
            System.out.println("CARTTEST FIT guest fights");
            b.toggle();
        } else if (!kit && b.isEnabled()) {
            System.out.println("CARTTEST FIT guest " + b.testState() + " | " + b.looks());
            b.toggle();
        }
    }

    private static int wait;
    private static boolean slowed;
}
