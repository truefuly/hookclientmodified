package hook.killfx;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.class_1309;

/**
 * Kill animations for mobs. Every mob has its own colours and its own moves; the harder it is to kill, the bigger it
 * gets: animals are a small puff of what they are made of, monsters a little show, bosses a whole finale.
 */
final class MobKill extends Quick {
    enum Rank {
        ANIMAL(1.3f), MONSTER(1.9f), TOUGH(2.8f), BOSS(5.5f);

        final float length;

        Rank(float length) { this.length = length; }
    }

    /** a and b are the colours of its pieces, c the one of its magic. air = it dies where it flies. */
    record Look(Rank rank, int a, int b, int c, String[] moves, boolean air) {
        boolean has(String m) {
            for (String s : this.moves) if (s.equals(m)) return true;
            return false;
        }
    }

    private static final Map<String, Look> LOOKS = new HashMap<>();

    private static void mob(Rank r, String ids, int a, int b, int c, String moves) {
        boolean air = moves.startsWith("air ");
        for (String id : ids.split(" ")) LOOKS.put(id, new Look(r, a, b, c, (air ? moves.substring(4) : moves).split(" "), air));
    }

    static {
        Rank a = Rank.ANIMAL, m = Rank.MONSTER, t = Rank.TOUGH, b = Rank.BOSS;
        // ---- animals and friends
        mob(a, "cow", 0x4A3626, 0xEDE7DF, 0xFFFFFF, "milk");
        mob(a, "mooshroom", 0xA41E1E, 0xF2ECE4, 0xFF6A5A, "milk spores");
        mob(a, "pig", 0xF0A5A2, 0xD87F7F, 0x7A5638, "mud");
        mob(a, "sheep", 0xF2F2F2, 0xE8B79A, 0xFFFFFF, "wool");
        mob(a, "chicken", 0xFFFFFF, 0xE33B2E, 0xF4C430, "feathers");
        mob(a, "parrot", 0xE02A2A, 0x2A6BE0, 0xF7D02C, "air feathers notes");
        mob(a, "rabbit", 0xB08A62, 0xE8DCC8, 0xFF8A1E, "carrots");
        mob(a, "horse donkey mule", 0x8A5A34, 0x4A3020, 0xE8C15A, "hay");
        mob(a, "camel", 0xE0A856, 0xB8823C, 0xF0D79A, "sand");
        mob(a, "llama trader_llama", 0xD8C6A4, 0x9A6B3E, 0x4AA0E0, "wool spit");
        mob(a, "goat", 0xE6E0D4, 0xA89C88, 0xDFF4FF, "snow");
        mob(a, "polar_bear", 0xF4F4F0, 0xD8D8D0, 0xDFF4FF, "snow ice");
        mob(a, "wolf", 0xD8D4CE, 0x9A948C, 0xF0ECE0, "bones");
        mob(a, "cat ocelot", 0xE8B04A, 0x8A5A2A, 0xFFD6E0, "hearts");
        mob(a, "fox", 0xE8802A, 0xF6F0E8, 0xD84A2A, "leaves");
        mob(a, "panda", 0xF2F2EE, 0x22241F, 0x5CA83A, "bamboo");
        mob(a, "turtle", 0x3E9A46, 0xD8C68A, 0x5CC8FF, "bubbles");
        mob(a, "frog tadpole", 0xD07A3A, 0xE8D8A0, 0x6CD85A, "slime bubbles");
        mob(a, "axolotl", 0xFBB8D8, 0xE86AA8, 0xFFC8E8, "bubbles hearts");
        mob(a, "bee", 0xF5C32C, 0x3A2A1E, 0xFFA81E, "air honey");
        mob(a, "bat", 0x4A3A30, 0x1E1612, 0x2A2430, "air smoke");
        mob(a, "cod salmon tropical_fish pufferfish nautilus", 0xF08A4A, 0xE8D8B0, 0x5CC8FF, "splash bubbles");
        mob(a, "squid", 0x3A5268, 0x24384A, 0x10141E, "ink bubbles");
        mob(a, "glow_squid", 0x2AB8A8, 0x1A7A78, 0x5CFFE0, "glowink bubbles");
        mob(a, "dolphin", 0x8AA0B4, 0xD8E4EC, 0x5CC8FF, "splash");
        mob(a, "armadillo", 0xB06A5A, 0x7A4438, 0xE8B08A, "shell");
        mob(a, "sniffer", 0xB83A2E, 0x3E8A5A, 0xFFC04A, "petals");
        mob(a, "strider", 0xA83A3A, 0x6A2A30, 0xFF7A1E, "lava");
        mob(a, "allay", 0x5AC8FF, 0xBFEFFF, 0x8AE4FF, "air notes sparkle");
        mob(a, "happy_ghast", 0xFFFFFF, 0xE8E8E8, 0xFFE08A, "air cloud hearts");
        mob(a, "copper_golem", 0xD8804A, 0x5AB89A, 0xFFB47A, "ingots sparkle");
        mob(a, "snow_golem", 0xF8FCFF, 0xE88A1E, 0xDFF4FF, "snow");
        mob(a, "villager wandering_trader", 0x7A5A40, 0xC89A7A, 0x3AE06A, "emeralds");
        mob(a, "skeleton_horse zombie_horse camel_husk", 0xE8E4DA, 0x8A8A7A, 0x9AFFC8, "bones soul");
        // ---- monsters
        mob(m, "zombie zombie_villager zombie_nautilus", 0x4E7A3A, 0x2E5A8A, 0x7ACB5A, "soil hands soul");
        mob(m, "husk", 0xB89A62, 0x7A6238, 0xE8D08A, "sand whirl");
        mob(m, "drowned", 0x4A9A8A, 0x2E5A5A, 0x5CC8FF, "splash bubbles whirl");
        mob(m, "skeleton parched", 0xDCDCD4, 0xB8B8AE, 0xF4F4EA, "bones frame arrows");
        mob(m, "stray", 0xB8CCD4, 0x7A929C, 0xBFEFFF, "bones ice snow frame");
        mob(m, "bogged", 0x8A9A5A, 0x5A6A3A, 0x7ACB3A, "bones spores frame");
        mob(m, "wither_skeleton", 0x2A2A2C, 0x141416, 0x5AE4FF, "bones soulfire frame");
        mob(m, "creeper", 0x4FB83E, 0x2E7A28, 0x8AFF6A, "fizz");
        mob(m, "spider", 0x3A302A, 0x1E1814, 0xF0F0F0, "web eyes");
        mob(m, "cave_spider", 0x1E4A54, 0x12303A, 0x5AE04A, "web poison eyes");
        mob(m, "enderman", 0x141418, 0x08080A, 0xC85AFF, "implode ender");
        mob(m, "endermite", 0x3A2A4A, 0x1E1428, 0xC85AFF, "ender");
        mob(m, "silverfish", 0x9A9A9A, 0x5A5A5A, 0xD8D8D8, "stone");
        mob(m, "slime", 0x6CD85A, 0x3EA83A, 0x9AFF7A, "blobs slime");
        mob(m, "magma_cube", 0x3A1410, 0xFF7A1E, 0xFFB03A, "blobs lava");
        mob(m, "witch", 0x4A2A5A, 0x2E5A3A, 0xE05AFF, "potions whirl");
        mob(m, "phantom", 0x4A5AA8, 0x2A3468, 0x8AFF9A, "air soul ghost");
        mob(m, "blaze", 0xF5B82C, 0xB86A14, 0xFF8A1E, "air fire rods whirl");
        mob(m, "ghast", 0xF8F8F8, 0xD8D8D8, 0xFF9A4A, "air cloud fireball tears");
        mob(m, "piglin", 0xE8A47A, 0x8A5A3A, 0xFFD23A, "ingots coins");
        mob(m, "zombified_piglin", 0xE09A8A, 0x6A8A4A, 0xFFD23A, "ingots coins soul");
        mob(m, "hoglin", 0xB8704A, 0x6A3E2A, 0xFFB08A, "soil shocks");
        mob(m, "zoglin", 0xC88A7A, 0x7A8A5A, 0xA8E08A, "soil shocks soul");
        mob(m, "guardian", 0x5A9A8A, 0xE8803A, 0x5CFFE0, "prisms laser bubbles");
        mob(m, "shulker", 0x9A6AA0, 0x6A4470, 0xF0C8FF, "panels stars");
        mob(m, "pillager", 0x5A5A62, 0x3E4A4A, 0xE8E8E8, "arrows smoke coins");
        mob(m, "vindicator", 0x5A5A62, 0x3A3A40, 0xDCE4EC, "slashes smoke");
        mob(m, "vex", 0xA8C0D8, 0x7A94B0, 0xBFE4FF, "air slashes ghost");
        mob(m, "illusioner", 0x3A4A9A, 0x24306A, 0x8AA8FF, "ghost stars");
        mob(m, "breeze", 0x8AA8E8, 0x5A6AB8, 0xDCEBFF, "air whirl gust");
        mob(m, "creaking", 0x7A6A62, 0x4A3E3A, 0xFF9A2A, "splinters eyes leaves");
        mob(m, "giant", 0x4E7A3A, 0x2E5A8A, 0x7ACB5A, "soil shocks soul");
        // ---- tough ones
        mob(t, "iron_golem", 0xE0DCD4, 0xB8A898, 0xE8443A, "ingots shocks petals crater");
        mob(t, "ravager", 0x6A6A70, 0x3E3E44, 0xFFC08A, "soil shocks crater smoke");
        mob(t, "evoker", 0x5A5A62, 0xD8B03A, 0xFFE08A, "fangs ghost beam");
        mob(t, "piglin_brute", 0xE8A47A, 0x3A2A20, 0xFFD23A, "ingots coins slashes crater beam");
        mob(b, "elder_guardian", 0xC8C4B0, 0x8A7A9A, 0x5CFFE0, "prisms laser bubbles");
        mob(b, "warden", 0x0E3A46, 0x062028, 0x2AF0F0, "warden");
        mob(b, "wither", 0x1E1E22, 0x3A3A40, 0x6AB8FF, "air wither");
        mob(b, "ender_dragon", 0x18141E, 0x2E2438, 0xD05AFF, "air dragon");
    }

    private static final Look OTHER = new Look(Rank.MONSTER, 0x8A8A8A, 0x5A5A5A, 0xFFFFFF, new String[]{"smoke", "soul"}, false);

    static String idOf(class_1309 who) {
        return net.minecraft.class_7923.field_41177.method_10221(who.method_5864()).method_12832();
    }

    static Look lookOf(class_1309 who) {
        Look l = LOOKS.getOrDefault(idOf(who), OTHER);
        if (who instanceof net.minecraft.class_1472 sheep) {
            int wool = sheep.method_6633().method_7787() & 0xFFFFFF;
            return new Look(l.rank, wool, l.b, wool, l.moves, l.air);
        }
        return l;
    }

    /** Self-test. */
    static Look test(String id) { return LOOKS.get(id); }

    static java.util.Set<String> known() { return LOOKS.keySet(); }

    private final Look look;
    private final String id;
    /** Size of the mob in blocks. */
    private final float w, h, s;

    MobKill(Place p, Look look, String id, float wide, float high) {
        super(p, id.equals("ender_dragon") ? 8f : id.equals("elder_guardian") ? 4f : look.rank.length);
        this.look = look;
        this.id = id;
        this.w = Math.max(0.3f, Math.min(wide, 5f));
        this.h = Math.max(0.3f, Math.min(high, 5f));
        this.s = Math.max(0.45f, Math.min(1.8f, (this.w + this.h) / 2.6f));
    }

    private float floor() { return look.air ? 0f : Math.max(-1f, ground(0f, 0f)); }

    /** The floor for things that fall, far below something that flew. */
    private float mid() { return floor() + h * 0.5f; }

    // ------------------------------------------------------------------ building blocks

    /** Falls apart into cubes of its own colours. */
    private void cubes(int n, float speed) {
        for (int i = burst(n); i > 0; i--) {
            float a = rr(0f, TAU), v = speed * rr(0.3f, 1f);
            bit(Bit.CUBE, rr(-0.4f, 0.4f) * w, floor() + rr(0.1f, 0.9f) * h, rr(-0.4f, 0.4f) * w, cos(a) * v, rr(1.5f, 5f) * (0.6f + 0.4f * s), sin(a) * v, rr(0.07f, 0.17f) * (0.7f + 0.5f * s), Fx.mix(rnd.nextInt(3) == 0 ? look.b : look.a, rnd.nextBoolean() ? 0 : 0xFFFFFF, rr(0f, 0.14f)), rr(0.7f, 1.2f) * (look.rank == Rank.ANIMAL ? 0.85f : 1.2f));
        }
    }

    private void puff(int n, int rgb, float size) {
        for (int i = burst(n); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(0.5f, 1.8f) * s;
            smoke(cos(a) * w * 0.25f, floor() + rr(0.15f, 0.9f) * h, sin(a) * w * 0.25f).vel(cos(a) * v, rr(0.1f, 0.9f), sin(a) * v).drag(2.6f).size(size * 0.5f, size * rr(1f, 1.6f)).life(rr(0.5f, 1f)).color(Fx.a(0.6f, rgb), Fx.a(0f, rgb));
        }
    }

    private Part glitter(int cell, int rgb, float speed, float size, float life) {
        float a = rr(0f, TAU), e = rr(-0.3f, 1.3f), v = speed * rr(0.4f, 1f);
        return part(cell, true).at(rr(-0.3f, 0.3f) * w, floor() + rr(0.2f, 0.9f) * h, rr(-0.3f, 0.3f) * w).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).size(size, size * 0.4f).spin(rr(0f, 6f), rr(-3f, 3f)).life(life * rr(0.7f, 1.2f)).color(Fx.a(1f, rgb), Fx.a(0f, rgb));
    }

    /** Drops that splash up and fall. */
    private void drops(int n, int rgb, boolean glow) {
        for (int i = burst(n); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(0.8f, 3f) * (0.6f + 0.4f * s);
            part(Fx.DROP, glow).at(rr(-0.2f, 0.2f) * w, floor() + rr(0.3f, 0.8f) * h, rr(-0.2f, 0.2f) * w).vel(cos(a) * v, rr(2f, 5f), sin(a) * v).fall(12f).bounce(0.15f).size(rr(0.06f, 0.12f), 0.03f).life(rr(0.6f, 1.1f)).color(Fx.a(0.95f, rgb), Fx.a(0.1f, rgb));
        }
    }

    /** Light things that sail down. */
    private void flakes(int n, int cell, int rgb, int other, float size) {
        for (int i = burst(n); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(0.8f, 2.4f);
            int c = rnd.nextInt(3) == 0 ? other : rgb;
            part(cell, false).at(rr(-0.3f, 0.3f) * w, floor() + rr(0.3f, 1f) * h, rr(-0.3f, 0.3f) * w).vel(cos(a) * v, rr(1f, 3f), sin(a) * v).drag(2.2f).fall(2.4f).flutter().bounce(0f).size(size * rr(0.7f, 1.2f), size).spin(rr(0f, 6f), rr(-5f, 5f)).life(rr(1f, 1.6f)).color(Fx.a(1f, c), Fx.a(0f, c)).lit();
        }
    }

    private void things(int kind, int n, int rgb, float size) {
        for (int i = burst(n); i > 0; i--) {
            float a = rr(0f, TAU), v = rr(0.8f, 3f);
            bit(kind, 0f, mid(), 0f, cos(a) * v, rr(3f, 6.5f), sin(a) * v, size * rr(0.8f, 1.2f), rgb, rr(1f, 1.7f));
        }
    }

    // ------------------------------------------------------------------ the moves

    private void start(String m) {
        int a = look.a, b = look.b, c = look.c;
        float f = floor();
        switch (m) {
            case "milk" -> { drops(26, 0xFFFFFF, false); real("entity.cow.milk", 0.6f, 1.2f, 0, 1, 0); }
            case "mud" -> { drops(18, c, false); puff(6, c, 0.4f); }
            case "wool" -> { for (int i = burst(22); i > 0; i--) { float q = rr(0f, TAU), v = rr(0.6f, 2f); smoke(cos(q) * 0.2f, f + rr(0.3f, 1f) * h, sin(q) * 0.2f).vel(cos(q) * v, rr(0.6f, 2.2f), sin(q) * v).drag(2.4f).fall(1.6f).size(0.16f, rr(0.2f, 0.32f)).life(rr(0.9f, 1.4f)).color(Fx.a(1f, a), Fx.a(0f, a)); } real("entity.sheep.shear", 0.7f, 1.1f, 0, 1, 0); }
            case "feathers" -> flakes(26, Fx.WISP, a, b, 0.13f);
            case "notes" -> { for (int i = burst(8); i > 0; i--) glitter(Fx.NOTE, Fx.hue(rnd.nextFloat(), 0.7f, 1f) & 0xFFFFFF, 1.6f, 0.2f, 1.1f).fall(-1.2f); real("block.note_block.chime", 0.7f, 1.4f, 0, 1, 0); }
            case "carrots" -> { things(Bit.SHARD, 5, c, 0.2f); flakes(6, Fx.WISP, 0x4AA83A, 0x4AA83A, 0.12f); }
            case "hay" -> flakes(24, Fx.STREAK, c, 0xC89A3A, 0.12f);
            case "sand" -> { puff(16, c, 0.6f); dustRing(0f, 0f, 14, 2.4f, 0.5f, c); real("block.sand.break", 0.8f, 0.9f, 0, 1, 0); }
            case "spit" -> drops(10, 0xF0FFF0, false);
            case "snow" -> { flakes(30, Fx.STAR, c, 0xFFFFFF, 0.08f); puff(10, 0xF4FAFF, 0.5f); real("block.snow.break", 0.9f, 1f, 0, 1, 0); }
            case "ice" -> { things(Bit.SHARD, 12, c, 0.22f); real("block.glass.break", 0.6f, 1.5f, 0, 1, 0); }
            case "bones" -> {
                for (int i = burst(look.rank == Rank.ANIMAL ? 5 : 12); i > 0; i--) { float q = rr(0f, TAU), v = rr(0.8f, 2.6f); bones.add(new float[]{rr(-0.2f, 0.2f), f + rr(0.2f, 0.95f) * h, rr(-0.2f, 0.2f), cos(q) * v, rr(2f, 5f), sin(q) * v, rr(0f, 6f), rr(-9f, 9f), rr(0.16f, 0.3f) * s, 0f}); }
                real("entity.skeleton.death", 0.7f, 1.1f, 0, 1, 0);
            }
            case "hearts" -> { for (int i = burst(6); i > 0; i--) glitter(Fx.HEART, 0xFF5A7A, 1f, 0.2f, 1f).fall(-1.4f); }
            case "leaves" -> flakes(22, Fx.WISP, c, 0xE8A03A, 0.12f);
            case "bamboo" -> { flakes(16, Fx.WISP, c, 0x7AC84A, 0.13f); things(Bit.CUBE, 5, 0x6AA83A, 0.1f); }
            case "bubbles" -> { for (int i = burst(18); i > 0; i--) glitter(Fx.RING, c, 1.1f, rr(0.06f, 0.14f), 1.1f).fall(-2f); real("block.bubble_column.bubble_pop", 0.8f, 1f, 0, 1, 0); }
            case "splash" -> { drops(34, c, false); wave(0f, 0f, 0f, 0.2f, 1.8f * s, 0.5f, Fx.RING, c, true); real("entity.generic.splash", 0.6f, 1.2f, 0, 1, 0); }
            case "honey" -> { drops(14, c, true); for (int i = burst(8); i > 0; i--) glitter(Fx.STAR, 0xFFD85A, 1.4f, 0.1f, 0.8f); }
            case "slime" -> { drops(24, c, false); real("entity.slime.squish", 0.9f, 0.9f, 0, 1, 0); }
            case "ink", "glowink" -> { puff(26, m.equals("ink") ? c : 0x0E5A58, 0.7f); if (m.equals("glowink")) for (int i = burst(26); i > 0; i--) glitter(Fx.SPARK, c, 1.8f, 0.09f, 1.1f); }
            case "shell" -> things(Bit.CAP, 8, a, 0.24f);
            case "petals" -> { flakes(24, Fx.HEART, c, 0xFFFFFF, 0.1f); flakes(8, Fx.WISP, 0x4AA83A, 0x4AA83A, 0.12f); }
            case "lava" -> { drops(26, c, true); for (int i = burst(14); i > 0; i--) glitter(Fx.FLAME, c, 1.6f, 0.24f, 0.6f).fall(-1f); real("block.lava.pop", 1f, 0.9f, 0, 1, 0); }
            case "sparkle" -> { for (int i = burst(26); i > 0; i--) glitter(Fx.STAR, c, 2.2f, 0.11f, 0.9f); sound("twinkle", 0.6f, 1.2f, 0, 1, 0); }
            case "cloud" -> puff(26, a, 0.9f);
            case "emeralds" -> { things(Bit.INGOT, 7, c, 0.13f); real("entity.experience_orb.pickup", 0.6f, 1.2f, 0, 1, 0); }
            case "spores" -> { for (int i = burst(30); i > 0; i--) glitter(Fx.GLOW, c, 1.4f, 0.09f, 1.3f).drag(1.5f); }
            case "soil" -> { chunks(0f, 0f, look.rank == Rank.MONSTER ? 10 : 22, 3.6f); dustRing(0f, 0f, 10, 2f, 0.4f, groundRgb); real("block.gravel.break", 0.8f, 0.8f, 0, 0, 0); }
            case "soul" -> real("particle.soul_escape", 1f, 1f, 0, 1, 0);
            case "whirl" -> real("entity.breeze.wind_burst", 0.5f, 1.2f, 0, 1, 0);
            case "arrows" -> { for (int i = burst(6); i > 0; i--) { float q = rr(0f, TAU); part(Fx.STREAK, false).at(0f, mid(), 0f).vel(cos(q) * 5f, rr(2f, 5f), sin(q) * 5f).stretch(0.11f).fall(12f).bounce(0f).size(0.05f, 0.05f).life(1.1f).color(0xFFC8B08A, 0x00C8B08A); } }
            case "fizz" -> real("entity.creeper.primed", 1f, 1.2f, 0, 1, 0);
            case "eyes" -> { for (int i = 0; i < 6; i++) glitter(Fx.GLOW, id.equals("creaking") ? 0xFF9A2A : 0xFF2A2A, 2f, 0.1f, 1.2f).fall(5f).bounce(0.3f); }
            case "web" -> real("entity.spider.death", 0.5f, 1.2f, 0, 1, 0);
            case "poison" -> { puff(14, c, 0.6f); for (int i = burst(20); i > 0; i--) glitter(Fx.RING, c, 1.3f, 0.09f, 1f).fall(-1f); }
            case "implode" -> { sound("charge", 0.7f, 1.4f, 0, 1, 0); real("entity.enderman.teleport", 0.9f, 0.8f, 0, 1, 0); }
            case "ender" -> { for (int i = burst(40); i > 0; i--) glitter(Fx.SPARK, c, 2.6f, 0.08f, 1f).drag(1.4f); }
            case "stone" -> { chunks(0f, 0f, 8, 2.6f); }
            case "blobs" -> {
                for (int i = 0; i < 6; i++) { float q = i * TAU / 6f + rr(-0.3f, 0.3f), v = rr(1.6f, 2.8f); blobs.add(new float[]{0f, mid(), 0f, cos(q) * v, rr(3.5f, 5.5f), sin(q) * v, rr(0.2f, 0.36f) * s, 0f}); }
                real("entity.slime.death", 1f, 1f, 0, 1, 0);
            }
            case "potions" -> { int[] hues = {0xE05AFF, 0x5AE04A, 0x5AB8FF, 0xFF5A5A}; for (int k = 0; k < 4; k++) { float q = k * TAU / 4f; for (int i = burst(7); i > 0; i--) smoke(cos(q) * 0.5f, mid(), sin(q) * 0.5f).vel(cos(q) * rr(0.5f, 2f), rr(0.3f, 1.4f), sin(q) * rr(0.5f, 2f)).drag(2f).size(0.2f, rr(0.5f, 0.8f)).life(rr(0.8f, 1.4f)).color(Fx.a(0.7f, hues[k]), Fx.a(0f, hues[k])); } things(Bit.SHARD, 10, 0xE8F4FF, 0.12f); real("entity.splash_potion.break", 0.9f, 1f, 0, 1, 0); }
            case "fire" -> { for (int i = burst(40); i > 0; i--) glitter(Fx.FLAME, c, 2.4f, 0.42f, 0.7f).fall(-2.5f).drag(1.6f); real("entity.blaze.death", 0.6f, 1f, 0, 1, 0); }
            case "rods" -> { for (int i = burst(9); i > 0; i--) { float q = rr(0f, TAU), v = rr(1f, 3f); Bit r = bit(Bit.INGOT, cos(q) * 0.4f, mid(), sin(q) * 0.4f, cos(q) * v, rr(2f, 5f), sin(q) * v, 0.17f, 0xFFC83A, 1.4f); r.trail = 1; } }
            case "fireball" -> { fireball(0f, mid(), 0f, 0.8f); real("entity.ghast.death", 0.5f, 1.2f, 0, 1, 0); }
            case "tears" -> { for (int i = burst(8); i > 0; i--) part(Fx.DROP, true).at(rr(-1f, 1f), mid(), rr(-1f, 1f)).vel(0f, rr(0f, 1f), 0f).fall(5f).size(0.2f, 0.16f).life(1.4f).color(0xFFE8FAFF, 0x00E8FAFF); }
            case "ingots" -> { things(Bit.INGOT, look.rank == Rank.TOUGH ? 14 : 6, id.equals("iron_golem") ? 0xE4E4E4 : id.equals("copper_golem") ? 0xE8885A : 0xFFD23A, 0.17f); real("entity.iron_golem.damage", 0.6f, 1.2f, 0, 1, 0); }
            case "coins" -> { things(Bit.COIN, look.rank == Rank.TOUGH ? 16 : 8, c, 0.13f); sound("clank", 0.6f, 1.3f, 0, 1, 0); }
            case "shocks" -> { shake(0.5f); shock(0f, f + 0.4f, 0f, 4f, 0.03f, 0.4f); wave(0f, 0f, 0f, 0.3f, 3f * s, 0.5f, Fx.SHOCK, c, true); sound("bighit", 0.6f, 0.9f, 0, 0, 0); }
            case "prisms" -> { things(Bit.SHARD, look.rank == Rank.BOSS ? 26 : 12, c, 0.24f); real("entity.guardian.death", 0.8f, 1f, 0, 1, 0); }
            case "laser" -> sound("laser", 0.6f, 1.2f, 0, 1, 0);
            case "panels" -> { things(Bit.PANEL, 10, a, 0.3f); real("entity.shulker.death", 0.8f, 1f, 0, 1, 0); }
            case "stars" -> { for (int i = burst(24); i > 0; i--) glitter(Fx.STAR, c, 1.6f, 0.14f, 1.3f).fall(-1.6f); }
            case "smoke" -> puff(18, 0x3A3A40, 0.8f);
            case "slashes" -> { sound("whoosh", 0.8f, 1.3f, 0, 1, 0); real("entity.player.attack.sweep", 0.8f, 1f, 0, 1, 0); }
            case "gust" -> { wave(0f, 0f, 0f, 0.3f, 3.4f, 0.5f, Fx.SWIRL, c, true); for (int i = burst(20); i > 0; i--) glitter(Fx.SWIRL, c, 3f, 0.34f, 0.7f).drag(2f); }
            case "splinters" -> { things(Bit.CUBE, 14, a, 0.11f); real("block.wood.break", 1f, 0.7f, 0, 1, 0); }
            case "crater" -> { crater(0f, 0f, 1.3f * s, 2.2f); shake(0.6f); sound("rubble", 0.8f, 1f, 0, 0, 0); }
            case "fangs" -> real("entity.evoker.prepare_attack", 0.8f, 1.2f, 0, 1, 0);
            case "beam" -> { sound("riser", 0.6f, 1.2f, 0, 1, 0); real("block.beacon.activate", 0.8f, 1.3f, 0, 1, 0); }
            default -> { }
        }
    }

    /** x y z vx vy vz spin speed length down */
    private final java.util.List<float[]> bones = new java.util.ArrayList<>(), blobs = new java.util.ArrayList<>();

    @Override
    void update(float dt) {
        float f = floor();
        fall(bones, dt, 0.35f, 9);
        fall(blobs, dt, 0.62f, 7);
        if (id.equals("ender_dragon")) { dragon(dt); return; }
        if (id.equals("wither")) { wither(dt); return; }
        if (id.equals("warden")) { warden(dt); return; }
        boolean late = look.has("implode") || look.has("fizz");
        float go = late ? 0.5f : 0.03f;
        if (at(go)) {
            part(Fx.GLOW, true).at(0f, mid(), 0f).size(h * 1.2f, h * 0.5f).life(0.16f).color(Fx.a(0.8f, 0xFFFFFF), Fx.a(0f, look.c)).fadeIn(0.01f);
            cubes(switch (look.rank) { case ANIMAL -> 14; case MONSTER -> 24; case TOUGH -> 44; default -> 60; }, look.rank == Rank.ANIMAL ? 1.8f : 2.8f);
            sound("poof", look.rank == Rank.ANIMAL ? 0.4f : 0.6f, 1.3f - 0.2f * s, 0f, 1f, 0f);
            if (look.rank != Rank.ANIMAL) { impact(0f, mid(), 0f, 0.5f * s, look.c); lamp(0f, mid(), 0f, look.c, 1.4f, 5f * s, 0.3f); }
        }
        for (int i = 0; i < look.moves.length; i++) if (at(late && i == 0 ? 0.02f : go + 0.03f + 0.09f * i)) start(look.moves[i]);
        if (look.has("fizz")) {
            if (during(0.05f, 0.5f)) for (int i = count(60f, dt); i > 0; i--) glitter(Fx.SPARK, look.c, 1.2f, 0.07f, 0.4f);
            if (at(0.5f)) {
                // green fireworks instead of a real blast
                fireball(0f, mid(), 0f, 0.55f, look.a);
                for (int i = burst(70); i > 0; i--) glitter(Fx.STAR, rnd.nextInt(4) == 0 ? 0xFFFFFF : look.c, 6f, 0.14f, 1.1f).drag(2.4f).fall(3f);
                puff(20, 0x5AB84A, 1f);
                real("entity.generic.explode", 0.7f, 1.2f, 0, 1, 0);
            }
        }
        if (look.has("implode") && during(0.02f, 0.5f)) for (int i = count(150f, dt); i > 0; i--) {
            float a = rr(0f, TAU), y = rr(-1f, 1f), r = rr(1.2f, 2.2f);
            part(Fx.STREAK, true).at(cos(a) * r, mid() + y, sin(a) * r).vel(-cos(a) * r * 3f, -y * 3f, -sin(a) * r * 3f).swirl(-2f).stretch(0.09f).size(0.04f, 0.01f).life(0.32f).color(0x20C85AFF, 0xFFF0B0FF);
        }
        if (look.has("whirl") && during(go, length - 0.6f)) for (int i = count(70f, dt); i > 0; i--) {
            float a = rr(0f, TAU), y = rr(0f, h * 1.2f), r = (0.4f + y * 0.45f) * s;
            part(rnd.nextInt(3) == 0 ? Fx.WISP : Fx.STREAK, true).at(cos(a) * r, f + y, sin(a) * r).vel(-sin(a) * 4f, 1.6f, cos(a) * 4f).swirl(4f / r).stretch(0.06f).size(0.05f, 0.02f).life(0.45f).color(Fx.a(0f, look.c), Fx.a(0.8f, look.c));
        }
        if (look.has("soulfire") && during(go, length - 0.7f)) for (int i = count(50f, dt); i > 0; i--) part(Fx.FLAME, true).at(rr(-0.5f, 0.5f) * w, f + rr(0f, 0.3f), rr(-0.5f, 0.5f) * w).vel(0f, rr(1.4f, 3f), 0f).size(0.3f, 0.05f).spin(rr(0f, 6f), 2f).life(rr(0.35f, 0.7f)).color(0xE05AE4FF, 0x002A6AFF);
        if (look.has("soul") && during(go + 0.2f, length - 0.4f)) for (int i = count(26f, dt); i > 0; i--) part(Fx.WISP, true).at(rr(-0.25f, 0.25f), f + soulAt() + rr(-0.2f, 0.2f), rr(-0.25f, 0.25f)).vel(rr(-0.2f, 0.2f), rr(-0.4f, 0.1f), rr(-0.2f, 0.2f)).size(0.16f, 0.03f).spin(rr(0f, 6f), 2f).life(0.6f).color(Fx.a(0.7f, look.c), Fx.a(0f, look.c));
        if (look.has("fangs")) for (int i = 0; i < 8; i++) if (at(0.25f + i * 0.09f)) { float a = i * TAU / 8f; real("entity.evoker_fangs.attack", 0.4f, 0.9f + i * 0.05f, cos(a), 0, sin(a)); chunks(cos(a) * 1.5f, sin(a) * 1.5f, 4, 2.4f); }
        if (id.equals("elder_guardian")) {
            if (at(0.5f) || at(1.1f) || at(1.7f)) { shake(0.4f); wave(0f, 0f, 0f, 0.4f, 6f, 0.7f, Fx.SHOCK, look.c, true); shock(0f, mid(), 0f, 6f, 0.035f, 0.6f); real("entity.elder_guardian.curse", 0.5f, 1.4f, 0, 1, 0); }
            if (during(0.2f, 2.4f)) for (int i = count(80f, dt); i > 0; i--) glitter(Fx.RING, look.c, 2.4f, rr(0.08f, 0.24f), 1.3f).fall(-2.4f);
            if (at(2.4f)) { fireball(0f, mid(), 0f, 1.1f, 0x2AC8C0); drops(80, 0x5CC8FF, false); things(Bit.SHARD, 30, look.c, 0.3f); real("entity.elder_guardian.death", 0.9f, 1f, 0, 1, 0); }
        }
    }

    private float soulAt() { return h * 0.6f + 2.2f * smooth(seg(t, 0.3f, length)); }

    private void fall(java.util.List<float[]> l, float dt, float spring, int age) {
        for (float[] b : l) {
            b[4] -= 17f * dt;
            b[0] += b[3] * dt; b[1] += b[4] * dt; b[2] += b[5] * dt;
            if (age == 9) b[6] += b[7] * dt;
            float g = ground(b[0], b[2]) + (age == 7 ? b[6] : 0.05f);
            if (b[1] < g && b[4] < 0f && b[1] > g - 1.5f) {
                b[1] = g;
                b[4] = -b[4] * spring;
                b[3] *= 0.7f; b[5] *= 0.7f;
                if (age == 9) b[7] *= 0.4f;
                b[age == 7 ? 7 : 9] = 1f;
            }
        }
    }

    // ------------------------------------------------------------------ the bosses

    private void warden(float dt) {
        float f = floor();
        if (at(0.02f)) { real("entity.warden.death", 1f, 1f, 0, 1, 0); cubes(26, 2f); shake(0.4f); }
        // the heart beats faster and faster
        for (float k : new float[]{0.3f, 0.95f, 1.45f, 1.85f, 2.15f, 2.4f}) if (at(k)) {
            real("entity.warden.heartbeat", 1f, 0.9f + k * 0.15f, 0, 1, 0);
            wave(0f, 0f, 0f, 0.4f, 2.4f + k * 1.6f, 0.6f, Fx.SHOCK, look.c, true);
            lamp(0f, mid(), 0f, look.c, 1f + k, 6f + k * 2f, 0.35f);
            shake(0.16f + k * 0.12f);
        }
        if (during(0.2f, 2.6f)) for (int i = count(110f, dt); i > 0; i--) {
            float a = rr(0f, TAU), r = rr(2f, 4.5f);
            part(Fx.WISP, true).at(cos(a) * r, f + rr(0f, 0.4f), sin(a) * r).vel(-cos(a) * r * 1.1f, rr(1.2f, 2.4f), -sin(a) * r * 1.1f).swirl(-1.2f).size(0.2f, 0.05f).spin(rr(0f, 6f), 3f).life(0.9f).color(0x002AF0F0, 0xD0A8FFFF);
        }
        if (at(2.1f)) { real("entity.warden.sonic_charge", 1f, 1f, 0, 1, 0); sound("charge", 0.9f, 0.6f, 0, 1, 0); }
        if (at(2.7f)) {
            real("entity.warden.sonic_boom", 1f, 0.8f, 0, 1, 0);
            sound("boom", 1f, 0.7f, 0, 0, 0);
            shake(1f);
            crater(0f, 0f, 3f, 3f);
            chunks(0f, 0f, 46, 7f);
            cubes(60, 5f);
            lamp(0f, mid(), 0f, look.c, 4f, 22f, 0.7f);
            for (int i = 0; i < 3; i++) shock(0f, mid(), 0f, 7f + i * 4f, 0.06f, 0.6f + i * 0.2f);
            for (int i = burst(120); i > 0; i--) glitter(Fx.SPARK, rnd.nextInt(3) == 0 ? 0xFFFFFF : look.c, 11f, 0.14f, 1.4f).drag(2f);
            puff(40, 0x0A2A32, 2f);
        }
        for (int i = 0; i < 5; i++) if (at(2.75f + i * 0.13f)) wave(0f, 0f, 0f, 0.6f, 9f - i, 0.9f, i % 2 == 0 ? Fx.SHOCK : Fx.RING, look.c, true);
        // the souls it took go free
        if (during(3f, 4.9f)) for (int i = count(34f, dt); i > 0; i--) {
            float a = rr(0f, TAU), r = rr(0.2f, 2.6f);
            part(rnd.nextInt(3) == 0 ? Fx.SKULL : Fx.WISP, true).at(cos(a) * r, f + 0.2f, sin(a) * r).vel(cos(a) * 0.3f, rr(1.6f, 3.4f), sin(a) * 0.3f).swirl(1f).size(0.3f, 0.12f).life(rr(1.2f, 1.9f)).color(0xE05CFFFF, 0x002AF0F0);
        }
        if (at(3.1f)) real("block.sculk_shrieker.shriek", 0.8f, 1f, 0, 1, 0);
    }

    private void wither(float dt) {
        if (at(0.02f)) { real("entity.wither.death", 0.9f, 1f, 0, 1, 0); cubes(24, 2.4f); shake(0.4f); }
        if (during(0.1f, 2.7f)) {
            for (int i = count(60f, dt); i > 0; i--) smoke(rr(-1.4f, 1.4f), rr(0f, h), rr(-0.6f, 0.6f)).vel(rr(-0.5f, 0.5f), rr(0.8f, 2f), rr(-0.5f, 0.5f)).size(0.3f, 1f).life(rr(0.7f, 1.2f)).color(0xA0141418, 0x00141418);
            for (int i = count(70f, dt); i > 0; i--) part(Fx.FLAME, true).at(rr(-1.2f, 1.2f), rr(0f, h), rr(-0.5f, 0.5f)).vel(0f, rr(1f, 2.6f), 0f).size(0.34f, 0.06f).spin(rr(0f, 6f), 2f).life(0.55f).color(0xC06AB8FF, 0x00203AFF);
        }
        // the three heads burst one after the other
        for (int i = 0; i < 3; i++) if (at(0.7f + i * 0.6f)) {
            float x = i == 0 ? -1.2f : i == 1 ? 1.2f : 0f, y = h * (i == 2 ? 0.95f : 0.8f);
            fireball(x, y, 0f, 0.6f, 0x4A8AFF);
            things(Bit.CUBE, 12, look.a, 0.16f);
            for (int n = burst(16); n > 0; n--) { Part p = glitter(Fx.SKULL, 0x9AD4FF, 3f, 0.3f, 1.2f); p.x = x; p.y = y; }
            real("entity.wither.break_block", 0.7f, 1f, x, 1, 0);
            shake(0.5f);
        }
        if (during(2.3f, 3f)) { shake(0.2f); for (int i = count(260f, dt); i > 0; i--) { float a = rr(0f, TAU), e = rr(-1.4f, 1.4f), r = rr(3f, 6f); part(Fx.STREAK, true).at(cos(a) * cos(e) * r, mid() + sin(e) * r, sin(a) * cos(e) * r).vel(-cos(a) * cos(e) * r * 2.4f, -sin(e) * r * 2.4f, -sin(a) * cos(e) * r * 2.4f).stretch(0.1f).size(0.06f, 0.02f).life(0.4f).color(0x206AB8FF, 0xFFFFFFFF); } }
        if (at(2.3f)) { sound("charge", 1f, 0.7f, 0, 1, 0); sound("riser", 0.8f, 0.8f, 0, 1, 0); }
        if (at(3f)) {
            real("entity.generic.explode", 1f, 0.6f, 0, 1, 0);
            sound("boom", 1f, 0.7f, 0, 0, 0);
            shake(1f);
            fireball(0f, mid(), 0f, 2f, 0x4A8AFF);
            cubes(60, 6f);
            for (int i = 0; i < 3; i++) { shock(0f, mid(), 0f, 8f + i * 4f, 0.06f, 0.6f + i * 0.2f); wave(0f, mid(), 0f, 0.6f, 9f + i * 2f, 0.7f + i * 0.2f, Fx.SHOCK, look.c, false); }
            for (int i = burst(150); i > 0; i--) glitter(Fx.SPARK, rnd.nextBoolean() ? 0xFFFFFF : look.c, 13f, 0.15f, 1.6f).drag(2f);
            lamp(0f, mid(), 0f, 0xBFE0FF, 4f, 24f, 0.8f);
        }
        // what is left is a star
        if (during(3.2f, 5.2f)) for (int i = count(60f, dt); i > 0; i--) glitter(Fx.STAR, rnd.nextBoolean() ? 0xFFFFFF : 0xFFF2B0, 1.8f, 0.12f, 1f).drag(1f);
        if (at(3.3f)) { real("block.beacon.activate", 1f, 1.2f, 0, 1, 0); sound("twinkle", 0.9f, 0.9f, 0, 1, 0); }
    }

    private static final float DRAGON_END = 5f;

    private void dragon(float dt) {
        if (at(0.02f)) { real("entity.ender_dragon.growl", 1f, 0.8f, 0, 1, 0); sound("riser", 0.8f, 0.5f, 0, 1, 0); shake(0.5f); cubes(40, 5f); }
        // cracks of light, small blasts all over the body
        for (int i = 0; i < 14; i++) if (at(0.4f + i * 0.32f)) {
            float a = rnd.nextFloat() * TAU, r = rr(0.5f, 4f), y = rr(-0.5f, 2.6f);
            impact(cos(a) * r, y, sin(a) * r, 1f + i * 0.08f, look.c);
            for (int n = burst(10); n > 0; n--) bit(Bit.CUBE, cos(a) * r, y, sin(a) * r, cos(a) * rr(1f, 5f), rr(2f, 6f), sin(a) * rr(1f, 5f), rr(0.12f, 0.3f), n % 3 == 0 ? 0x5A2A8A : look.a, 1.8f);
            real("entity.generic.explode", 0.35f, 1.3f - i * 0.03f, cos(a) * r, y, sin(a) * r);
            shake(0.2f + 0.03f * i);
        }
        if (during(0.3f, DRAGON_END - 0.1f)) for (int i = count(120f + 60f * t, dt); i > 0; i--) {
            float a = rr(0f, TAU), e = rr(-1.4f, 1.4f), r = rr(4f, 9f), k = 1.2f + 0.3f * t;
            part(Fx.STREAK, true).at(cos(a) * cos(e) * r, 1.2f + sin(e) * r, sin(a) * cos(e) * r).vel(-cos(a) * cos(e) * r * k, -sin(e) * r * k, -sin(a) * cos(e) * r * k).swirl(-0.9f).stretch(0.12f).size(0.07f, 0.02f).life(0.7f).color(0x00D05AFF, 0xFFFFD8FF);
        }
        if (at(3.2f)) { sound("charge", 1f, 0.6f, 0, 1, 0); real("block.end_portal.spawn", 0.8f, 1f, 0, 1, 0); }
        if (at(DRAGON_END)) {
            real("entity.ender_dragon.death", 1f, 1.4f, 0, 1, 0);
            real("entity.generic.explode", 1f, 0.5f, 0, 1, 0);
            sound("boom", 1f, 0.6f, 0, 0, 0);
            shake(1f);
            fireball(0f, 1.2f, 0f, 2.6f, 0xB03AFF);
            cubes(80, 9f);
            lamp(0f, 1.2f, 0f, 0xE8A0FF, 5f, 34f, 1.1f);
            for (int i = 0; i < 4; i++) { shock(0f, 1.2f, 0f, 10f + i * 6f, 0.07f, 0.7f + i * 0.25f); wave(0f, 1.2f, 0f, 1f, 14f + i * 5f, 0.9f + i * 0.25f, i % 2 == 0 ? Fx.SHOCK : Fx.RING, i % 2 == 0 ? look.c : 0xFFFFFF, i % 2 == 1); }
            for (int i = burst(340); i > 0; i--) glitter(rnd.nextInt(3) == 0 ? Fx.STAR : Fx.SPARK, rnd.nextInt(3) == 0 ? 0xFFFFFF : rnd.nextBoolean() ? look.c : 0x7A3AFF, 20f, rr(0.12f, 0.3f), 2.4f).drag(1.5f);
            for (int i = burst(40); i > 0; i--) { float a = rr(0f, TAU), v = rr(3f, 12f); bit(Bit.SHARD, 0f, 1.2f, 0f, cos(a) * v, rr(4f, 14f), sin(a) * v, rr(0.2f, 0.5f), 0x3A1A5A, 2.6f); }
        }
        // stardust comes down for a while
        if (during(DRAGON_END + 0.3f, 7.4f)) for (int i = count(110f, dt); i > 0; i--) part(Fx.STAR, true).at(rr(-9f, 9f), rr(3f, 9f), rr(-9f, 9f)).vel(rr(-0.4f, 0.4f), rr(-2.4f, -0.8f), rr(-0.4f, 0.4f)).size(0.05f, rr(0.08f, 0.2f)).spin(rr(0f, 6f), 2f).life(rr(1f, 1.7f)).color(0x00FFFFFF, Fx.a(0.9f, rnd.nextBoolean() ? 0xE8A0FF : 0xFFFFFF)).fadeIn(0.3f);
        if (at(DRAGON_END + 0.5f)) sound("twinkle", 1f, 0.7f, 0, 1, 0);
    }

    // ------------------------------------------------------------------ drawing

    /** Sheets of light out of the middle, more and longer over time. */
    private void rays(Fx f, float y, float k, int n, float reach, int rgb, int seed) {
        Random q = new Random(seed);
        for (int i = 0; i < n; i++) {
            float a = q.nextFloat() * TAU + t * (q.nextFloat() - 0.5f) * 1.6f, e = (q.nextFloat() - 0.35f) * 2.2f, len = reach * k * (0.5f + 0.5f * q.nextFloat()), wide = 0.05f + 0.08f * q.nextFloat();
            float x = cos(a) * cos(e), z = sin(a) * cos(e), v = sin(e), sx = -sin(a) * wide * len, sz = cos(a) * wide * len;
            int in = Fx.a(0.75f * k, 0xFFFFFF), out = Fx.a(0f, rgb);
            f.four(true, 0f, y, 0f, in, 0f, y, 0f, in, x * len + sx, y + v * len, z * len + sz, out, x * len - sx, y + v * len, z * len - sz, out);
            f.four(true, 0f, y, 0f, Fx.a(0.5f * k, rgb), 0f, y, 0f, Fx.a(0.5f * k, rgb), x * len, y + v * len + wide * len, z * len, out, x * len, y + v * len - wide * len, z * len, out);
        }
    }

    private void column(Fx f, float from, float to, float r, float y, int rgb) {
        float k = seg(t, from, from + 0.2f) * (1f - seg(t, to - 0.5f, to));
        if (k <= 0.01f) return;
        float top = Math.min(ceiling, 40f);
        f.cone(true, r * k, y, r * 0.8f * k, y + top, 18, Fx.a(0.26f * k, rgb), Fx.a(0f, rgb), t * 2f, 0.55f);
        f.cone(true, r * 0.5f * k, y, r * 0.42f * k, y + top * 0.8f, 14, Fx.a(0.2f * k, Fx.mix(rgb, 0xFFFFFF, 0.6f)), Fx.a(0f, rgb), -t * 3f, 0.5f);
        // streaks of light run up inside
        for (int i = 0; i < 7; i++) { float a = i * 2.4f + t * 1.5f, up = (t * (5f + i) + i * 3.7f) % 14f; f.beam(cos(a) * r * 0.6f, y + up, sin(a) * r * 0.6f, cos(a) * r * 0.6f, y + up + 1.6f, sin(a) * r * 0.6f, 0.03f * r, Fx.a(0.55f * k * (1f - up / 14f), Fx.mix(rgb, 0xFFFFFF, 0.5f))); }
    }

    @Override
    void draw(Fx f) {
        float g = floor(), m = mid();
        for (float[] b : bones) {
            float k = 1f - seg(t, length - 0.35f, length);
            if (k <= 0f) continue;
            float dx = cos(b[6]) * b[8] * 0.5f, dz = sin(b[6]) * b[8] * 0.5f, dy = b[9] > 0f ? 0f : sin(b[6] * 1.7f) * b[8] * 0.4f;
            f.bar(b[0] - dx, b[1] - dy, b[2] - dz, b[0] + dx, b[1] + dy, b[2] + dz, 0.035f * k * s, look.a, 0.1f, 0.05f);
            f.ball(b[0] - dx, b[1] - dy, b[2] - dz, 0.05f * k * s, look.a, 4, 0.1f, 0.05f);
            f.ball(b[0] + dx, b[1] + dy, b[2] + dz, 0.05f * k * s, look.a, 4, 0.1f, 0.05f);
        }
        for (float[] b : blobs) {
            float k = 1f - in3(seg(t, length - 0.5f, length)), flat = 1f + 0.35f * Math.max(-1f, Math.min(1f, b[4] / 5f));
            int skin = id.equals("magma_cube") ? 0x3A1410 : look.a;
            float r = b[6] * k;
            f.box(b[0] - r, b[1] - r * flat, b[2] - r, b[0] + r, b[1] + r * flat, b[2] + r, skin, 0.4f, id.equals("magma_cube") ? 0.1f : 0.25f);
            if (id.equals("magma_cube")) f.box(b[0] - r * 1.02f, b[1] - r * 0.2f, b[2] - r * 1.02f, b[0] + r * 1.02f, b[1] + r * 0.15f, b[2] + r * 1.02f, 0xFF8A1E, 0f, 1f);
        }
        if (look.has("soul")) {
            float k = seg(t, 0.25f, 0.5f) * (1f - seg(t, length - 0.4f, length)), y = g + soulAt();
            f.sprite(true, 0.12f * sin(t * 5f), y, 0f, 0.42f * s, 0.42f * s, 0.15f * sin(t * 4f), Fx.SKULL, Fx.a(0.8f * k, look.c), true);
            f.glow(0f, y, 0f, 0.9f * s, Fx.a(0.3f * k, look.c));
        }
        if (look.has("ghost")) {
            float k = seg(t, 0.1f, 0.3f) * (1f - seg(t, 0.5f, length - 0.2f));
            for (int i = 0; i < 4; i++) { float a = i * TAU / 4f + t * 2.4f, r = 0.4f + t * 0.9f; f.sprite(true, cos(a) * r, m + 0.4f * t, sin(a) * r, 0.5f * s, 0.5f * s, a, Fx.WISP, Fx.a(0.7f * k, look.c), true); }
        }
        if (look.has("frame") && t < 0.34f) {
            // for a moment only its bones stand there
            f.push();
            f.m.translate(0f, g, 0f).scale(h / 2f);
            bonesOf(f, look.a);
            f.pop();
        }
        if (look.has("web")) {
            float k = outBack(seg(t, 0.05f, 0.3f)), a = 1f - seg(t, length - 0.6f, length), r = 1.7f * s * k;
            for (int i = 0; i < 8; i++) {
                float u = i * TAU / 8f, v = (i + 1) * TAU / 8f;
                f.beam(0f, g + 0.06f, 0f, cos(u) * r, g + 0.06f, sin(u) * r, 0.012f, Fx.a(0.8f * a, 0xFFFFFF));
                for (int q = 1; q <= 4; q++) { float d = r * q / 4f * 0.94f; f.beam(cos(u) * d, g + 0.06f, sin(u) * d, cos(v) * d, g + 0.06f, sin(v) * d, 0.009f, Fx.a(0.7f * a, 0xFFFFFF)); }
            }
        }
        if (look.has("hands")) for (int i = 0; i < 3; i++) {
            // hands reach out of the ground once more
            float a = i * TAU / 3f + 0.5f, up = outBack(seg(t, 0.25f + i * 0.1f, 0.5f + i * 0.1f)) * (1f - in3(seg(t, 1.2f, 1.6f))), x = cos(a) * 0.8f, z = sin(a) * 0.8f, y = ground(x, z);
            if (up <= 0.02f) continue;
            float sway = 0.06f * sin(t * 9f + i);
            f.box(x - 0.08f + sway * 0.4f, y - 0.4f, z - 0.08f, x + 0.08f + sway * 0.4f, y + 0.55f * up, z + 0.08f, look.a);
            for (int q = 0; q < 3; q++) f.box(x - 0.09f + q * 0.07f + sway, y + 0.55f * up, z - 0.05f, x - 0.045f + q * 0.07f + sway, y + 0.7f * up, z + 0.02f, look.a);
        }
        if (look.has("slashes")) for (int i = 0; i < 3; i++) {
            float k = seg(t, 0.06f + i * 0.13f, 0.12f + i * 0.13f) * (1f - seg(t, 0.2f + i * 0.13f, 0.45f + i * 0.13f));
            if (k > 0.01f) f.sprite(true, 0f, m, 0f, 1.7f * s, 0.9f * s, i * 1.1f - 0.9f, Fx.SLASH, Fx.a(k, look.c), true);
        }
        if (look.has("fangs")) for (int i = 0; i < 8; i++) {
            float a = i * TAU / 8f, k = outBack(seg(t, 0.25f + i * 0.09f, 0.38f + i * 0.09f)) * (1f - in3(seg(t, 1.2f + i * 0.05f, 1.6f + i * 0.05f)));
            if (k <= 0.02f) continue;
            float x = cos(a) * 1.5f, z = sin(a) * 1.5f, y = ground(x, z);
            for (int e = -1; e <= 1; e += 2) f.wedge(x - 0.16f, x + 0.16f, z - 0.05f + e * 0.16f, z + 0.05f + e * 0.16f, y, x - 0.03f, x + 0.03f, z - 0.02f + e * 0.03f, z + 0.02f + e * 0.03f, y + 0.85f * k, 0xC8BC9A, 0.2f, 0f);
        }
        if (look.has("beam")) column(f, 0.5f, length, 0.7f * s, g, look.c);
        if (look.has("laser")) {
            float k = seg(t, 0.12f, 0.2f) * (1f - seg(t, 0.8f, id.equals("elder_guardian") ? 2.4f : 1.1f));
            for (int i = 0; i < (look.rank == Rank.BOSS ? 9 : 5); i++) { float a = i * 2.4f + t * 3f, e = sin(i * 1.7f) * 0.6f, r = 3f * s; f.beam(0f, m, 0f, cos(a) * r, m + e * r, sin(a) * r, 0.03f, Fx.a(0.8f * k, i % 2 == 0 ? look.c : 0xFFB04A)); }
        }
        if (id.equals("elder_guardian")) { rays(f, m, seg(t, 0.6f, 2.4f) * (1f - seg(t, 2.4f, 2.8f)), 22, 5f, look.c, 5); column(f, 2.4f, 4f, 1.2f, g, look.c); }
        if (id.equals("warden")) {
            float beat = 0.6f + 0.4f * Math.abs(sin(t * (3f + 3f * t))), k = seg(t, 0f, 0.2f) * (1f - seg(t, 2.65f, 2.75f));
            f.glow(0f, m, 0f, (0.9f + 0.6f * t) * beat, Fx.a(0.7f * k, look.c));
            f.sprite(true, 0f, m, 0f, 0.55f * beat + 0.12f * t, 0.55f * beat + 0.12f * t, 0f, Fx.HEART, Fx.a(k, 0xC8FFFF), true);
            rays(f, m, seg(t, 1f, 2.7f) * (1f - seg(t, 2.7f, 3f)), 20, 5f, look.c, 9);
            // rings of the sonic boom stand in the air
            for (int i = 0; i < 6; i++) { float q = seg(t, 2.7f + i * 0.07f, 3.7f + i * 0.07f); if (q > 0f && q < 1f) f.cone(true, 1f + 6f * out3(q), g + 0.4f + i * 0.7f, 1f + 6.4f * out3(q), g + 0.7f + i * 0.7f, 26, Fx.a(0.5f * (1f - q), look.c), Fx.a(0.2f * (1f - q), 0xFFFFFF), 0f, 0f); }
            column(f, 2.75f, 5.4f, 1.5f, g, look.c);
        }
        if (id.equals("wither")) {
            float k = 1f - seg(t, 2.9f, 3f);
            for (int i = 0; i < 3; i++) {
                float gone = 0.7f + i * 0.6f;
                if (t < gone) { float x = (i == 0 ? -1.2f : i == 1 ? 1.2f : 0f) + 0.05f * sin(t * 60f + i), y = h * (i == 2 ? 0.95f : 0.8f); head(f, x, y, 0f, 0.3f, 0.3f * sin(t * 9f + i)); }
            }
            rays(f, m, seg(t, 1f, 3f) * k, 24, 6f, look.c, 3);
            f.glow(0f, m, 0f, 2.4f * seg(t, 2f, 3f) * k, Fx.a(0.9f, 0xDCEEFF));
            float star = outBack(seg(t, 3.2f, 3.6f)) * (1f - in3(seg(t, 5f, 5.5f)));
            if (star > 0.01f) {
                float y = m + 0.15f * sin(t * 3f);
                f.sprite(true, 0f, y, 0f, 1.1f * star, 1.1f * star, t * 1.4f, Fx.FLARE, 0xFFFFFFFF, true);
                f.sprite(true, 0f, y, 0f, 0.7f * star, 0.7f * star, -t, Fx.STAR, 0xFFFFF6C8, true);
                f.glow(0f, y, 0f, 2f * star, 0x90FFF2B0);
                rays(f, y, 0.55f * star, 14, 3.4f, 0xFFF2B0, 21);
            }
            column(f, 3.1f, 5.5f, 1.2f, 0f, 0xBFE0FF);
        }
        if (id.equals("ender_dragon")) {
            float k = seg(t, 0.2f, DRAGON_END) * (1f - seg(t, DRAGON_END, DRAGON_END + 0.35f));
            rays(f, 1.2f, k, 18 + (int) (46 * seg(t, 0f, DRAGON_END)), 14f, look.c, 77);
            f.glow(0f, 1.2f, 0f, 1f + 4.5f * k, Fx.a(0.85f * Math.min(1f, k * 2f), 0xF6D8FF));
            for (int i = 0; i < 3; i++) f.sprite(true, 0f, 1.2f, 0f, (1.2f + i) * k * 2f, (1.2f + i) * k * 2f, t * (1.4f - i * 0.9f), Fx.SPIRAL, Fx.a(0.5f * k, i == 1 ? 0xFFFFFF : look.c), true);
            column(f, DRAGON_END, 8f, 3.2f, -6f, look.c);
            // the crystals circle once more
            float c = outBack(seg(t, DRAGON_END + 0.2f, DRAGON_END + 0.7f)) * (1f - in3(seg(t, 7.3f, 7.9f)));
            if (c > 0.01f) for (int i = 0; i < 8; i++) {
                float a = i * TAU / 8f + t * 0.9f, x = cos(a) * 5f * c, z = sin(a) * 5f * c, y = 1.2f + 0.6f * sin(t * 2f + i);
                f.push();
                f.m.translate(x, y, z).rotateY(t * 3f + i).rotateX(0.8f).scale(0.42f * c);
                f.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0xE86AFF, 0.7f, 0.5f);
                f.pop();
                f.beam(x, y, z, 0f, 1.2f, 0f, 0.03f, Fx.a(0.5f * c, 0xF0B8FF));
            }
        }
    }

    /** A dark skull with glowing eyes. */
    private void head(Fx f, float x, float y, float z, float r, float turn) {
        f.push();
        f.m.translate(x, y, z).rotateY(turn);
        f.box(-r, -r, -r, r, r, r, look.a, 0.1f, 0f);
        for (int e = -1; e <= 1; e += 2) for (int q = -1; q <= 1; q += 2) f.box(e * r * 0.5f - r * 0.24f, r * 0.05f, q * r * 1.02f - 0.01f, e * r * 0.5f + r * 0.24f, r * 0.4f, q * r * 1.02f + 0.01f, 0xEAF6FF, 0f, 1f);
        f.pop();
    }

    private static void bonesOf(Fx f, int w) {
        f.box(-0.03f, 0.75f, -0.03f, 0.03f, 1.45f, 0.03f, w, 0f, 0.3f);
        for (int i = 0; i < 4; i++) f.box(-0.19f + i * 0.012f, 0.95f + i * 0.11f, -0.08f, 0.19f - i * 0.012f, 1f + i * 0.11f, 0.08f, w, 0f, 0.3f);
        for (int h = -1; h <= 1; h += 2) {
            f.bar(h * 0.11f, 0.72f, 0f, h * 0.18f, 0.04f, 0f, 0.035f, w, 0f, 0.3f);
            f.bar(h * 0.2f, 1.37f, 0f, h * 0.36f, 0.8f, 0f, 0.03f, w, 0f, 0.3f);
        }
        f.box(-0.18f, 1.5f, -0.18f, 0.18f, 1.86f, 0.18f, w, 0f, 0.3f);
        for (int s = -1; s <= 1; s += 2) for (int h = -1; h <= 1; h += 2) f.box(h * 0.08f - 0.04f, 1.66f, s * 0.182f - 0.01f, h * 0.08f + 0.04f, 1.76f, s * 0.182f + 0.01f, 0x050507, 0f, 0f);
    }
}
