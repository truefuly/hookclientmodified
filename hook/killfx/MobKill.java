package hook.killfx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.class_1309;
import net.minecraft.class_2960;

/**
 * Kill animations for mobs, quick and simple. The rarer or harder the mob, the better the show. Every mob has its own line: how its real body goes (see {@link MobBody}),
 * the Minecraft things it leaves for a moment, one small touch and one sound; its {@link Rank} adds the rest.
 */
final class MobKill extends Quick {
    enum Rank {
        /** Everyday animals: just the short move. */
        ANIMAL(1.25f),
        /** Seldom ones: a sparkling spiral and light on top. */
        RARE(1.8f),
        /** Common monsters: a hit you can see. */
        MONSTER(1.5f),
        /** Strong or special ones: shock wave, light and a crack in the ground. */
        TOUGH(2.3f),
        /** Each with its own finale. */
        BOSS(4f);

        final float length;

        Rank(float length) { this.length = length; }
    }

    /** things: "name*count:way", a name with # is a block. touch: "name#colour". air = it dies where it flies. */
    record Look(Rank rank, MobBody body, String[] things, String[] touch, String sound, float pitch, boolean air) { }

    private static final Map<String, Look> LOOKS = new HashMap<>();

    private static void mob(Rank r, String id, MobBody body, String things, String touch, String sound) {
        boolean air = id.startsWith("^");
        int at = sound.indexOf('@');
        LOOKS.put(air ? id.substring(1) : id, new Look(r, body, words(things), words(touch), at < 0 ? sound : sound.substring(0, at), at < 0 ? 1f : Float.parseFloat(sound.substring(at + 1)), air));
    }

    private static String[] words(String s) { return s.isEmpty() ? new String[0] : s.split(" "); }

    static {
        Rank a = Rank.ANIMAL, q = Rank.RARE, m = Rank.MONSTER, t = Rank.TOUGH, b = Rank.BOSS;
        // ---- animals and friends
        mob(a, "cow", MobBody.TIP, "milk_bucket:rise", "drops#FFFFFF", "entity.cow.milk");
        mob(q, "mooshroom", MobBody.SQUASH, "#red_mushroom*5:burst", "", "entity.mooshroom.shear");
        mob(a, "pig", MobBody.HOP, "porkchop*3:burst", "", "entity.pig.ambient@1.5");
        mob(a, "sheep", MobBody.POP, "#white_wool*7:burst", "", "entity.sheep.shear");
        mob(a, "chicken", MobBody.SHRINK, "feather*7:sail egg:burst", "", "entity.chicken.egg");
        mob(a, "^parrot", MobBody.FLY, "feather*2:sail", "notes", "entity.parrot.ambient@1.2");
        mob(a, "rabbit", MobBody.DIVE, "carrot*2:burst", "", "entity.rabbit.jump");
        mob(a, "horse", MobBody.REAR, "golden_apple:rise", "dust#B89A6A", "entity.horse.gallop");
        mob(a, "donkey", MobBody.TIP, "wheat*4:burst", "", "entity.donkey.ambient@1.2");
        mob(a, "mule", MobBody.REAR, "apple*3:burst", "", "entity.mule.ambient@1.2");
        mob(a, "camel", MobBody.KNEEL, "#cactus_side*2:burst", "dust#E0C48A", "entity.camel.sit");
        mob(a, "llama", MobBody.TIP, "leather*2:burst", "spit#F4FFF4", "entity.llama.spit");
        mob(q, "trader_llama", MobBody.HOP, "lead*2:burst", "spit#F4FFF4", "entity.llama.spit@1.2");
        mob(q, "goat", MobBody.CHARGE, "goat_horn:rise", "dust#E8E8E8", "entity.goat.ram_impact");
        mob(a, "polar_bear", MobBody.KNEEL, "cod*2:burst", "snow#FFFFFF", "block.snow.break");
        mob(a, "wolf", MobBody.TIP, "bone*3:orbit", "", "entity.wolf.shake");
        mob(a, "cat", MobBody.FLOAT, "string:rise", "hearts#FF7A95", "entity.cat.purr");
        mob(q, "ocelot", MobBody.CHARGE, "salmon*2:burst", "", "entity.cat.hiss@1.2");
        mob(a, "fox", MobBody.DIVE, "sweet_berries*4:burst", "", "block.sweet_berry_bush.pick_berries");
        mob(q, "panda", MobBody.ROLL, "bamboo*5:burst", "", "block.bamboo.break");
        mob(a, "turtle", MobBody.FLIP, "turtle_scute*3:burst", "bubbles#8FDCFF", "entity.turtle.shamble");
        mob(q, "frog", MobBody.HOP, "slime_ball*2:burst", "", "entity.frog.tongue");
        mob(a, "tadpole", MobBody.SHRINK, "", "bubbles#8FDCFF", "entity.tadpole.flop");
        mob(q, "axolotl", MobBody.FLIP, "tropical_fish:rise", "hearts#FF9AD0", "entity.axolotl.splash");
        mob(a, "^bee", MobBody.SPIN, "honeycomb*2:burst", "drops#FFB52A", "block.honey_block.slide");
        mob(a, "^bat", MobBody.FLY, "", "smoke#2A2430", "entity.bat.takeoff");
        mob(a, "cod", MobBody.FLIP, "cod:rise", "bubbles#8FDCFF", "entity.cod.flop");
        mob(a, "salmon", MobBody.HOP, "salmon:rise", "splash#7ACBFF", "entity.salmon.flop");
        mob(a, "tropical_fish", MobBody.SPIN, "tropical_fish*2:orbit", "bubbles#8FDCFF", "entity.tropical_fish.flop");
        mob(a, "pufferfish", MobBody.SWELL, "pufferfish:rise", "ring#F2D84A", "entity.puffer_fish.blow_up");
        mob(q, "nautilus", MobBody.SPIN, "nautilus_shell:rise", "bubbles#8FDCFF", "entity.fish.swim");
        mob(a, "squid", MobBody.SQUASH, "ink_sac*2:burst", "ink#10141E", "entity.squid.squirt");
        mob(q, "glow_squid", MobBody.FLOAT, "glow_ink_sac*2:rise", "sparks#5CFFE0", "entity.glow_squid.squirt");
        mob(a, "dolphin", MobBody.HOP, "cod*2:burst", "splash#7ACBFF", "entity.dolphin.splash");
        mob(q, "armadillo", MobBody.ROLL, "armadillo_scute*3:burst", "", "entity.armadillo.roll");
        mob(q, "sniffer", MobBody.KNEEL, "#torchflower:rise torchflower_seeds*5:sail", "", "entity.sniffer.digging");
        mob(a, "strider", MobBody.SINK, "string*2:burst", "drops#FF7A1E", "block.lava.pop");
        mob(q, "^allay", MobBody.SPIN, "amethyst_shard*3:orbit", "notes", "block.amethyst_block.chime");
        mob(q, "^happy_ghast", MobBody.SWELL, "white_harness:rise", "hearts#FF8AA5 smoke#FFFFFF", "entity.experience_orb.pickup@0.8");
        mob(q, "copper_golem", MobBody.CRUMBLE, "copper_ingot*4:burst", "", "block.copper.break");
        mob(a, "snow_golem", MobBody.SQUASH, "#carved_pumpkin:burst snowball*5:burst", "snow#FFFFFF", "entity.snow_golem.death");
        mob(a, "villager", MobBody.SHAKE, "emerald*5:burst", "", "entity.villager.no");
        mob(q, "wandering_trader", MobBody.FADE, "emerald*2:orbit", "ring#6A8AE0", "entity.wandering_trader.disappeared");
        mob(q, "skeleton_horse", MobBody.CRUMBLE, "bone*7:burst", "", "entity.skeleton_horse.death");
        mob(q, "zombie_horse", MobBody.SINK, "rotten_flesh*3:burst", "", "entity.zombie_horse.death");
        mob(q, "camel_husk", MobBody.KNEEL, "rotten_flesh*2:burst #sand*4:burst", "", "block.sand.break");
        // ---- monsters
        mob(m, "zombie", MobBody.SINK, "#dirt*6:burst", "hand#4E7A3A", "block.gravel.break@0.8");
        mob(m, "zombie_villager", MobBody.SHAKE, "golden_apple:rise", "ring#FFD85A", "entity.zombie_villager.cure@1.4");
        mob(t, "zombie_nautilus", MobBody.FLIP, "nautilus_shell:rise rotten_flesh*2:burst", "bubbles#7AB89A", "entity.drowned.death_water");
        mob(m, "husk", MobBody.SINK, "#sand*8:burst", "dust#E0C48A", "block.sand.break@0.8");
        mob(m, "drowned", MobBody.KNEEL, "trident:rise", "splash#5CB8E8", "entity.drowned.shoot");
        mob(m, "skeleton", MobBody.CRUMBLE, "bone*8:burst bow:burst", "", "entity.skeleton.death");
        mob(m, "parched", MobBody.CRUMBLE, "bone*5:burst #sand*4:burst", "dust#E0C48A", "entity.skeleton.death@0.8");
        mob(m, "stray", MobBody.FREEZE, "#ice*9:burst bone*3:burst", "snow#FFFFFF", "block.glass.break");
        mob(m, "bogged", MobBody.CRUMBLE, "bone*5:burst #brown_mushroom*3:burst", "sparks#8AD84A", "entity.bogged.death");
        mob(t, "wither_skeleton", MobBody.CRUMBLE, "coal*5:burst #wither_rose:rise", "smoke#1A1A1E", "entity.wither_skeleton.death");
        mob(m, "creeper", MobBody.SWELL, "gunpowder*4:burst", "firework#5CE04A", "entity.firework_rocket.blast");
        mob(m, "spider", MobBody.FLIP, "string*4:sail", "web#FFFFFF", "entity.spider.death");
        mob(m, "cave_spider", MobBody.FLIP, "spider_eye*3:burst", "smoke#5AB84A", "entity.spider.death@1.4");
        mob(m, "enderman", MobBody.IMPLODE, "ender_pearl:rise", "sparks#C85AFF", "entity.enderman.teleport");
        mob(m, "endermite", MobBody.SPIN, "", "sparks#C85AFF", "entity.enderman.teleport@1.6");
        mob(m, "silverfish", MobBody.DIVE, "#cobblestone*4:burst", "", "block.stone.break");
        mob(m, "slime", MobBody.SQUASH, "slime_ball*3:burst", "blobs#6CD85A", "entity.slime.squish");
        mob(m, "magma_cube", MobBody.SQUASH, "magma_cream*3:burst", "blobs#FF7A1E", "entity.magma_cube.squish");
        mob(m, "witch", MobBody.MELT, "glass_bottle*4:burst", "smoke#B05AE0", "entity.splash_potion.break");
        mob(m, "^phantom", MobBody.FADE, "phantom_membrane*4:sail", "", "entity.phantom.flap");
        mob(m, "^blaze", MobBody.SPIN, "blaze_rod*8:orbit", "flames#FF9A2A", "entity.blaze.burn");
        mob(m, "^ghast", MobBody.FLOAT, "ghast_tear*3:sail", "smoke#FFFFFF", "entity.ghast.scream");
        mob(m, "piglin", MobBody.SHAKE, "gold_ingot*6:burst", "", "entity.piglin.jealous");
        mob(m, "zombified_piglin", MobBody.SINK, "gold_nugget*6:burst", "", "entity.zombified_piglin.death");
        mob(t, "hoglin", MobBody.ROLL, "leather*2:burst porkchop*2:burst", "dust#8A3A34", "entity.hoglin.attack");
        mob(t, "zoglin", MobBody.CHARGE, "rotten_flesh*4:burst", "dust#8A3A34", "entity.zoglin.attack");
        mob(m, "guardian", MobBody.FLIP, "prismarine_shard*5:burst", "bubbles#5CFFE0", "entity.guardian.death");
        mob(t, "shulker", MobBody.FLOAT, "shulker_shell*2:burst", "sparks#E8C8FF", "entity.shulker.open");
        mob(m, "pillager", MobBody.TIP, "arrow*6:burst", "", "item.crossbow.shoot");
        mob(t, "vindicator", MobBody.CHOP, "iron_axe:rise", "slash#FFFFFF", "entity.player.attack.crit");
        mob(m, "^vex", MobBody.FLY, "iron_sword:orbit", "smoke#BFD8EA", "entity.vex.charge");
        mob(t, "illusioner", MobBody.FADE, "bow:rise", "sparks#8AA8FF", "entity.illusioner.mirror_move");
        mob(t, "breeze", MobBody.SPIN, "breeze_rod*2:burst wind_charge*3:orbit", "ring#DCEBFF", "entity.breeze.wind_burst");
        mob(t, "creaking", MobBody.CRUMBLE, "#pale_oak_log*5:burst resin_clump*3:burst", "", "entity.creaking.death");
        mob(t, "giant", MobBody.TIP, "rotten_flesh*8:burst", "dust#8A7A5A", "entity.zombie.death@0.6");
        // ---- tough ones
        mob(t, "iron_golem", MobBody.CRUMBLE, "iron_ingot*8:burst #poppy:rise", "", "entity.iron_golem.death");
        mob(t, "ravager", MobBody.CHARGE, "saddle:burst", "dust#8A7A6A ring#D8C8B0", "entity.ravager.stunned");
        mob(t, "evoker", MobBody.KNEEL, "totem_of_undying:rise", "fangs sparks#FFE05A", "entity.evoker_fangs.attack");
        mob(t, "piglin_brute", MobBody.CHOP, "golden_axe:rise gold_ingot*5:burst", "slash#FFD85A", "entity.piglin_brute.death");
        // ---- bosses
        mob(b, "elder_guardian", MobBody.SPIN, "#wet_sponge*3:burst prismarine_crystals*8:burst", "splash#5CC8FF bubbles#5CFFE0", "entity.elder_guardian.death");
        mob(b, "warden", MobBody.WARDEN, "echo_shard*4:rise #sculk*10:burst", "", "entity.warden.heartbeat");
        mob(b, "^wither", MobBody.WITHER, "nether_star:rise coal*6:burst", "", "entity.wither.death");
        mob(b, "^ender_dragon", MobBody.DRAGON, "#dragon_egg:rise", "", "entity.ender_dragon.growl");
    }

    private static final Look OTHER = new Look(Rank.MONSTER, MobBody.SHRINK, new String[0], new String[]{"smoke#C8C8C8"}, "entity.experience_orb.pickup", 1f, false);

    static String idOf(class_1309 who) {
        return net.minecraft.class_7923.field_41177.method_10221(who.method_5864()).method_12832();
    }

    static Look lookOf(class_1309 who) {
        Look l = LOOKS.getOrDefault(idOf(who), OTHER);
        // wool in its own colour
        if (who instanceof net.minecraft.class_1472 sheep) return new Look(l.rank, l.body, new String[]{"#" + sheep.method_6633().method_15434() + "_wool*7:burst"}, l.touch, l.sound, l.pitch, l.air);
        return l;
    }

    /** Self-test. */
    static Look test(String id) { return LOOKS.get(id); }

    static java.util.Set<String> known() { return LOOKS.keySet(); }

    private final Look look;
    private final String id;
    /** Size of the mob in blocks. */
    private final float w, h, s;
    /** The moment its body goes and its things come out. */
    private final float go;

    MobKill(Place p, Look look, String id, float wide, float high) {
        super(p, id.equals("ender_dragon") ? 6f : look.rank.length);
        this.look = look;
        this.id = id;
        this.w = Math.max(0.3f, Math.min(wide, 5f));
        this.h = Math.max(0.3f, Math.min(high, 5f));
        this.s = Math.max(0.5f, Math.min(1.7f, (this.w + this.h) / 2.6f));
        this.go = look.body.out;
        this.light = accent();
        for (String thing : look.things) add(thing);
    }

    final long born = System.currentTimeMillis();
    boolean testing;

    /** How its real body stands right now; null once it is gone. */
    boolean pose(net.minecraft.class_4587 m, float yaw) {
        return look.body.pose(m, yaw, t, w, h);
    }

    /** Colour of its light. */
    private int accent() {
        for (String word : look.touch) { int i = word.indexOf('#'); if (i > 0 && !word.startsWith("dust") && !word.startsWith("smoke") && !word.startsWith("hand")) return Integer.parseInt(word.substring(i + 1), 16); }
        return switch (id) {
            case "ender_dragon" -> 0xC858FF;
            case "wither" -> 0x6AB8FF;
            case "mooshroom" -> 0xFF5A4A;
            case "panda", "zombie", "zombie_horse" -> 0x8AE05A;
            case "sniffer", "goat", "creaking" -> 0xFFB04A;
            case "skeleton_horse", "shulker" -> 0xBFE8FF;
            case "copper_golem", "armadillo" -> 0xFFA070;
            case "allay" -> 0x7AD8FF;
            case "hoglin", "zoglin" -> 0xFF7A5A;
            case "wither_skeleton" -> 0x5AD8FF;
            case "happy_ghast" -> 0xFFF0C0;
            default -> 0xFFE9B0;
        };
    }

    boolean bodyGone() { return t >= look.body.end; }

    private float floor() { return look.air ? 0f : Math.max(-1f, ground(0f, 0f)); }

    private float mid() { return floor() + h * 0.5f; }

    // ------------------------------------------------------------------ real things of the game

    private static final class Thing {
        class_2960 tex;
        boolean cube;
        String way;
        int i, n;
        float x, y, z, vx, vy, vz, size, turn, spin, start, life;
        boolean down;
    }

    private final List<Thing> things = new ArrayList<>();

    private void add(String word) {
        int star = word.indexOf('*'), dot = word.indexOf(':');
        String name = word.substring(0, star < 0 ? dot : star), way = word.substring(dot + 1);
        int n = star < 0 ? 1 : Integer.parseInt(word.substring(star + 1, dot));
        boolean block = name.startsWith("#");
        if (block) name = name.substring(1);
        // plants are flat pictures like items
        boolean cube = block && !name.endsWith("mushroom") && !name.equals("poppy") && !name.equals("wither_rose") && !name.equals("torchflower");
        for (int i = 0; i < n; i++) {
            Thing o = new Thing();
            o.tex = class_2960.method_60656("textures/" + (block ? "block/" : "item/") + name + ".png");
            o.cube = cube;
            o.way = way;
            o.i = i;
            o.n = n;
            o.turn = rr(0f, TAU);
            float a = i * TAU / n + rr(-0.4f, 0.4f), v = rr(1.1f, 2.3f) * (0.7f + 0.3f * s);
            o.x = cos(a) * w * 0.2f;
            o.z = sin(a) * w * 0.2f;
            o.vx = cos(a) * v;
            o.vz = sin(a) * v;
            o.start = go + (way.equals("burst") ? 0f : 0.02f * i);
            o.life = length - o.start;
            switch (way) {
                case "rise" -> { o.x = o.z = 0f; if (n > 1) { o.x = cos(a) * w * 0.5f; o.z = sin(a) * w * 0.5f; } o.size = 0.6f; o.spin = 2.6f; }
                case "orbit" -> { o.size = 0.42f; o.spin = 3f; }
                case "sail" -> { o.vx *= 0.7f; o.vz *= 0.7f; o.vy = rr(1f, 2.4f); o.size = 0.38f; o.spin = rr(-2.5f, 2.5f); }
                default -> { o.vy = rr(3f, 5f); o.size = cube ? 0.22f : 0.4f; o.spin = rr(-5f, 5f); }
            }
            o.size *= (0.55f + 0.45f * s) * (id.equals("ender_dragon") ? 1.7f : id.equals("wither") && n == 1 ? 1.8f : n == 1 ? 1.25f : 1f);
            o.y = -99f;
            things.add(o);
        }
    }

    private void step(Thing o, float dt) {
        if (t < o.start) return;
        if (o.y < -90f) o.y = id.equals("ender_dragon") ? heart() : id.equals("wither") && o.way.equals("rise") ? mid() : floor() + h * (o.way.equals("rise") ? 0.45f : rr(0.3f, 0.75f));
        o.turn += o.spin * dt;
        if (o.way.equals("rise") || o.way.equals("orbit")) return;
        boolean sail = o.way.equals("sail");
        o.vy -= (sail ? 3f : 15f) * dt;
        if (sail) { o.vy = Math.max(o.vy, -0.8f); o.vx += sin(t * 4f + o.i) * 1.6f * dt; o.vz += cos(t * 3.6f + o.i * 2) * 1.6f * dt; }
        o.x += o.vx * dt;
        o.y += o.vy * dt;
        o.z += o.vz * dt;
        float g = ground(o.x, o.z) + o.size * (o.cube ? 0.5f : 0.45f);
        if (o.y < g && o.vy < 0f && o.y > g - 1.5f) {
            o.y = g;
            o.vy = sail || o.vy > -1f ? 0f : -o.vy * 0.4f;
            o.vx *= 0.55f;
            o.vz *= 0.55f;
            o.spin *= 0.5f;
        }
    }

    private void draw(Fx f, Thing o) {
        float age = t - o.start;
        if (age <= 0f || o.y < -90f) return;
        float k = outBack(seg(age, 0f, 0.18f)) * (1f - in3(seg(age, o.life - 0.3f, o.life))), x = o.x, y = o.y, z = o.z;
        if (k <= 0.01f) return;
        if (o.way.equals("rise") && !id.equals("ender_dragon")) y += out3(seg(age, 0f, 0.9f)) * (id.equals("wither") ? 0.5f + 0.3f * h : 0.5f + 0.35f * h) + 0.05f * sin(age * 4f);
        if (o.way.equals("orbit")) {
            float a = o.i * TAU / o.n + age * 4.2f, r = (w * 0.5f + 0.35f) * out3(seg(age, 0f, 0.3f));
            x = cos(a) * r;
            z = sin(a) * r;
            y += 0.7f * smooth(seg(age, 0f, o.life)) * h * 0.6f;
        }
        f.push();
        f.m.translate(x, y, z).rotateY(o.turn).scale(o.size * k);
        f.even = o.cube ? 0.72f : 0.95f;
        if (o.cube) cube(f, o.tex);
        else item(f, o.tex);
        f.even = 0f;
        f.pop();
    }

    /** An item as it lies in the world: its picture, one pixel thick. */
    private static void item(Fx f, class_2960 tex) {
        for (int i = 0; i < 4; i++) {
            float z = -0.03125f + i * 0.0208f;
            f.face(tex, 0xFFFFFF, new float[]{-0.5f, 0.5f, z, 0.5f, 0.5f, z, 0.5f, -0.5f, z, -0.5f, -0.5f, z}, 0f, 0f, 1f, 1f);
        }
    }

    private static void cube(Fx f, class_2960 tex) {
        float r = 0.5f;
        float[][] c = {{-r, r, r, r, r, r, r, -r, r, -r, -r, r}, {r, r, -r, -r, r, -r, -r, -r, -r, r, -r, -r}, {r, r, r, r, r, -r, r, -r, -r, r, -r, r},
            {-r, r, -r, -r, r, r, -r, -r, r, -r, -r, -r}, {-r, r, -r, r, r, -r, r, r, r, -r, r, r}, {-r, -r, r, r, -r, r, r, -r, -r, -r, -r, -r}};
        for (float[] q : c) f.face(tex, 0xFFFFFF, q, 0f, 0f, 1f, 1f);
    }

    // ------------------------------------------------------------------ one small touch

    private Part spark(int cell, boolean glow, int rgb, float speed, float size, float life) {
        float a = rr(0f, TAU), e = rr(-0.2f, 1.3f), v = speed * rr(0.5f, 1f);
        return part(cell, glow).at(cos(a) * w * 0.25f, floor() + rr(0.2f, 0.8f) * h, sin(a) * w * 0.25f).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).size(size, size * 0.5f).life(life * rr(0.7f, 1.1f)).color(Fx.a(1f, rgb), Fx.a(0f, rgb));
    }

    private void touch(String word) {
        int cut = word.indexOf('#'), c = cut < 0 ? 0xFFFFFF : Integer.parseInt(word.substring(cut + 1), 16);
        switch (cut < 0 ? word : word.substring(0, cut)) {
            case "drops" -> { for (int i = burst(14); i > 0; i--) spark(Fx.DROP, false, c, 2.6f, 0.08f, 0.9f).fall(10f).bounce(0.15f); }
            case "spit" -> { for (int i = burst(9); i > 0; i--) part(Fx.DROP, false).at(0f, floor() + h * 0.8f, 0f).vel(rr(-0.4f, 0.4f), rr(0.6f, 1.6f), -rr(2f, 4f)).fall(9f).bounce(0f).size(0.08f, 0.05f).life(0.8f).color(Fx.a(1f, c), Fx.a(0f, c)); }
            case "splash" -> { for (int i = burst(20); i > 0; i--) { float q = rr(0f, TAU), v = rr(0.8f, 1.8f); part(Fx.DROP, false).at(0f, floor() + 0.1f, 0f).vel(cos(q) * v, rr(2.4f, 4.4f), sin(q) * v).fall(11f).bounce(0f).size(0.09f, 0.04f).life(0.9f).color(Fx.a(0.95f, c), Fx.a(0f, c)); } wave(0f, 0f, 0f, 0.2f, 1.3f * s, 0.5f, Fx.RING, c, true); }
            case "bubbles" -> { for (int i = burst(11); i > 0; i--) spark(Fx.RING, true, c, 0.6f, rr(0.05f, 0.11f), 1.1f).fall(-1.6f); }
            case "hearts" -> { for (int i = burst(4); i > 0; i--) spark(Fx.HEART, true, c, 0.6f, 0.17f, 1.1f).fall(-1f); }
            case "notes" -> { for (int i = burst(5); i > 0; i--) spark(Fx.NOTE, true, Fx.hue(rnd.nextFloat(), 0.6f, 1f) & 0xFFFFFF, 0.9f, 0.17f, 1.1f).fall(-1f); }
            case "sparks" -> { for (int i = burst(18); i > 0; i--) spark(Fx.SPARK, true, c, 1.7f, 0.07f, 0.9f).drag(1.6f); }
            case "flames" -> { for (int i = burst(14); i > 0; i--) spark(Fx.FLAME, true, c, 1.1f, 0.24f, 0.6f).fall(-1.8f); }
            case "snow" -> { for (int i = burst(16); i > 0; i--) spark(Fx.STAR, false, c, 1.5f, 0.06f, 1.1f).fall(2.4f).drag(1.4f).lit(); }
            case "dust" -> dustRing(0f, 0f, 9, 1.5f * s, 0.32f * s, c);
            case "smoke", "ink" -> { for (int i = burst(10); i > 0; i--) { float q = rr(0f, TAU), v = rr(0.3f, 1f) * s; smoke(cos(q) * w * 0.2f, floor() + rr(0.2f, 0.8f) * h, sin(q) * w * 0.2f).vel(cos(q) * v, rr(0.1f, 0.6f), sin(q) * v).drag(2f).size(0.22f * s, 0.5f * s).life(rr(0.6f, 1f)).color(Fx.a(0.7f, c), Fx.a(0f, c)); } }
            case "ring" -> wave(0f, 0f, 0f, 0.2f, 1.9f * s, 0.55f, Fx.RING, c, true);
            case "firework" -> { for (int i = burst(46); i > 0; i--) spark(Fx.STAR, true, rnd.nextInt(4) == 0 ? 0xFFFFFF : c, 5f, 0.11f, 1f).drag(2.6f).fall(2.6f); lamp(0f, mid(), 0f, c, 1.4f, 6f, 0.35f); }
            case "blobs" -> { for (int i = 0; i < 4; i++) { float q = i * TAU / 4f + 0.6f; blobs.add(new float[]{0f, floor() + h * 0.3f, 0f, cos(q) * 1.5f, rr(3f, 4.2f), sin(q) * 1.5f, Math.max(0.12f, w * 0.16f), c}); } }
            default -> { }
        }
    }

    private final int light;

    /** The moment its body goes: what everybody gets, and more the higher the rank. */
    private void burst() {
        float m = mid();
        for (int i = burst(look.rank == Rank.ANIMAL ? 4 : 7); i > 0; i--) { float a = rr(0f, TAU), v = rr(0.5f, 1.2f) * s; smoke(cos(a) * w * 0.3f, floor() + rr(0.1f, 0.5f) * h, sin(a) * w * 0.3f).vel(cos(a) * v, rr(0.1f, 0.5f), sin(a) * v).drag(2.6f).size(0.16f * s, 0.34f * s).life(rr(0.35f, 0.6f)).color(0x90FFFFFF, 0x00FFFFFF); }
        switch (look.rank) {
            case RARE -> { wave(0f, 0f, 0f, 0.2f, 1.6f * s, 0.5f, Fx.RING, light, true); lamp(0f, m, 0f, light, 1.1f, 5f, 0.6f); sound("twinkle", 0.45f, 1.3f, 0f, 1f, 0f); }
            case MONSTER -> { impact(0f, m, 0f, 0.42f * s, light); for (int i = burst(9); i > 0; i--) streaks(m, 4f, light); }
            case TOUGH -> {
                impact(0f, m, 0f, 0.8f * s, light);
                shock(0f, m, 0f, 4.5f, 0.035f, 0.4f);
                wave(0f, 0f, 0f, 0.3f, 3f * s, 0.55f, Fx.SHOCK, light, true);
                if (!look.air) { crater(0f, 0f, 0.9f * s, 1.6f); chunks(0f, 0f, 10, 3.4f); }
                for (int i = burst(22); i > 0; i--) streaks(m, 6f, light);
                shake(0.4f);
                sound("bighit", 0.55f, 1.05f, 0f, 1f, 0f);
            }
            default -> { }
        }
    }

    private void streaks(float y, float speed, int rgb) {
        float a = rr(0f, TAU), e = rr(-0.2f, 1.2f), v = speed * rr(0.5f, 1f);
        part(Fx.STREAK, true).at(0f, y, 0f).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).drag(2.4f).fall(3f).stretch(0.07f).size(0.05f, 0.01f).life(rr(0.3f, 0.6f)).color(0xFFFFFFFF, Fx.a(0f, rgb));
    }

    /** x y z vx vy vz size colour */
    private final List<float[]> blobs = new ArrayList<>();

    @Override
    void update(float dt) {
        if (at(0.01f) && look.body != MobBody.WARDEN && look.body != MobBody.DRAGON) real(look.sound, look.rank == Rank.ANIMAL || look.rank == Rank.RARE ? 0.6f : 0.75f, look.pitch, 0f, 1f, 0f);
        for (int i = 0; i < look.touch.length; i++) if (at(go + 0.05f * i)) touch(look.touch[i]);
        if (at(go)) burst();
        if (look.rank == Rank.RARE && during(go, go + 0.75f)) for (int n = count(110f, dt); n > 0; n--) {
            // two bands of sparks wind up around the place
            float k = seg(t, go, go + 0.75f), a = k * 11f + (n % 2) * PI, q = (w * 0.5f + 0.35f) * (1f - 0.35f * k);
            part(n % 3 == 0 ? Fx.STAR : Fx.SPARK, true).at(cos(a) * q, floor() + k * (h + 0.7f), sin(a) * q).vel(rr(-0.15f, 0.15f), 0.2f, rr(-0.15f, 0.15f)).size(0.11f, 0.02f).life(rr(0.35f, 0.65f)).color(Fx.a(1f, n % 3 == 0 ? 0xFFFFFF : light), Fx.a(0f, light));
        }
        for (Thing o : things) step(o, dt);
        for (float[] b : blobs) {
            b[4] -= 15f * dt;
            b[0] += b[3] * dt; b[1] += b[4] * dt; b[2] += b[5] * dt;
            float g = ground(b[0], b[2]) + b[6];
            if (b[1] < g && b[4] < 0f && b[1] > g - 1.5f) { b[1] = g; b[4] = -b[4] * 0.6f; b[3] *= 0.8f; b[5] *= 0.8f; }
        }
        switch (id) {
            case "elder_guardian" -> {
                if (during(0.05f, go)) for (int n = count(120f, dt); n > 0; n--) { float a = rr(0f, TAU), y = rr(0f, h * 1.3f), q = 1.6f + 0.5f * sin(y * 3f); part(n % 3 == 0 ? Fx.RING : Fx.STREAK, true).at(cos(a) * q, floor() + y, sin(a) * q).vel(-sin(a) * 7f, 1.6f, cos(a) * 7f).swirl(4.4f).stretch(0.05f).size(0.08f, 0.03f).life(0.5f).color(0x105CFFE0, 0xD0AFFFF4); }
                if (at(go)) { boom(1.1f, 0x2AC8C0); for (int n = burst(50); n > 0; n--) spark(Fx.DROP, false, 0x7ADCFF, 7f, 0.13f, 1.3f).fall(11f).bounce(0.1f); real("entity.generic.splash", 0.9f, 0.7f, 0f, 1f, 0f); }
                if (during(go, 3f)) for (int n = count(30f, dt); n > 0; n--) spark(Fx.RING, true, 0x8FF4FF, 0.8f, rr(0.06f, 0.18f), 1.3f).fall(-2f);
            }
            case "warden" -> {
                // the heart beats three times, then everything it ever heard comes out at once
                for (int n = 0; n < 3; n++) if (at(0.05f + n * 0.42f)) { real("entity.warden.heartbeat", 1f, 0.9f + n * 0.2f, 0f, 1f, 0f); wave(0f, 0f, 0f, 0.4f, 2.6f + 1.3f * n, 0.6f, Fx.SHOCK, 0x2AF0F0, true); lamp(0f, mid(), 0f, 0x2AF0F0, 1.2f + 0.5f * n, 7f + n, 0.35f); shake(0.15f + 0.1f * n); }
                if (at(0.75f)) real("entity.warden.sonic_charge", 0.9f, 1.5f, 0f, 1f, 0f);
                if (at(go)) {
                    real("entity.warden.sonic_boom", 1f, 0.9f, 0f, 1f, 0f);
                    boom(1f, 0x18B8C8);
                    crater(0f, 0f, 2.4f, 2.6f);
                    chunks(0f, 0f, 26, 6f);
                    for (int n = burst(70); n > 0; n--) spark(Fx.SPARK, true, n % 3 == 0 ? 0xFFFFFF : 0x2AF0F0, 9f, 0.13f, 1.2f).drag(2f);
                }
                if (during(go + 0.2f, 3.2f)) for (int n = count(24f, dt); n > 0; n--) { float a = rr(0f, TAU), q = rr(0.2f, 2.2f); part(n % 3 == 0 ? Fx.SKULL : Fx.WISP, true).at(cos(a) * q, floor() + 0.1f, sin(a) * q).vel(0f, rr(1.4f, 2.8f), 0f).swirl(1f).size(0.26f, 0.1f).life(rr(0.8f, 1.3f)).color(0xD05CFFFF, 0x002AF0F0); }
            }
            case "wither" -> {
                if (during(0.1f, go)) {
                    for (int n = count(40f, dt); n > 0; n--) smoke(rr(-1.2f, 1.2f), rr(0.2f, 1f) * h, rr(-0.5f, 0.5f)).vel(0f, rr(0.5f, 1.4f), 0f).size(0.25f, 0.8f).life(0.7f).color(0xA0141418, 0x00141418);
                    pull(200f, dt, 5f, mid(), 0x6AB8FF);
                    shake(0.25f * t / go);
                }
                if (at(0.3f)) sound("charge", 0.9f, 1f, 0f, 1f, 0f);
                if (at(go)) {
                    boom(1.7f, 0x4A8AFF);
                    real("entity.generic.explode", 1f, 0.7f, 0f, 1f, 0f);
                    for (int n = burst(26); n > 0; n--) spark(Fx.SKULL, true, 0x9AD4FF, 6f, 0.36f, 1.2f).drag(1.6f);
                    for (int n = burst(90); n > 0; n--) spark(Fx.SPARK, true, n % 2 == 0 ? 0xFFFFFF : 0x6AB8FF, 11f, 0.14f, 1.3f).drag(2f);
                }
                if (at(go + 0.2f)) { real("block.beacon.activate", 1f, 1.3f, 0f, 1f, 0f); sound("twinkle", 0.8f, 0.9f, 0f, 1f, 0f); }
            }
            case "ender_dragon" -> dragon(dt);
            case "evoker" -> { for (int i = 0; i < 6; i++) if (at(go + i * 0.05f)) real("entity.evoker_fangs.attack", 0.3f, 1f + i * 0.06f, cos(i * TAU / 6f), 0f, sin(i * TAU / 6f)); }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ bosses

    private void boom(float size, int rgb) {
        float m = heart();
        fireball(0f, m, 0f, size, rgb);
        for (int i = 0; i < 2; i++) { shock(0f, m, 0f, 7f + i * 4f, 0.05f, 0.55f + i * 0.2f); wave(0f, m, 0f, 0.5f, (5f + i * 2f) * size, 0.7f + i * 0.2f, i == 0 ? Fx.SHOCK : Fx.RING, light, false); }
        lamp(0f, m, 0f, light, 1.6f, 14f, 0.6f);
        shake(0.9f);
        sound("boom", 0.9f, 0.8f, 0f, 0f, 0f);
    }

    /** Light rushes in from all sides. */
    private void pull(float many, float dt, float far, float y, int rgb) {
        for (int i = count(many, dt); i > 0; i--) {
            float a = rr(0f, TAU), e = rr(-1.4f, 1.4f), q = rr(0.6f, 1f) * far, v = 2.6f;
            part(Fx.STREAK, true).at(cos(a) * cos(e) * q, y + sin(e) * q, sin(a) * cos(e) * q).vel(-cos(a) * cos(e) * q * v, -sin(e) * q * v, -sin(a) * cos(e) * q * v).swirl(-1.2f).stretch(0.1f).size(0.07f, 0.02f).life(0.38f).color(Fx.a(0.1f, rgb), 0xFFFFFFFF);
        }
    }

    /** Middle of the show; the dying dragon rises, its light goes with it. */
    private float heart() { return id.equals("ender_dragon") ? 1.5f + 2f * Math.min(t, go) : mid(); }

    private void dragon(float dt) {
        float y = heart();
        if (at(0.02f)) { real("entity.ender_dragon.growl", 1f, 0.9f, 0f, 1f, 0f); sound("riser", 0.9f, 1f, 0f, 1f, 0f); shake(0.4f); }
        if (at(0.9f)) sound("charge", 1f, 0.8f, 0f, 1f, 0f);
        // cracks of light run over the body, faster and faster
        for (int i = 0; i < 10; i++) if (at(0.25f + 1.7f * (float) Math.sqrt(i / 9f))) {
            float a = rr(0f, TAU), q = rr(0.5f, 3.6f), v = y + rr(-1f, 1.4f);
            impact(cos(a) * q, v, sin(a) * q, 0.9f + i * 0.08f, light);
            real("entity.generic.explode", 0.3f, 1.5f, cos(a) * q, v, sin(a) * q);
            shake(0.15f + 0.04f * i);
        }
        if (during(0.1f, go)) pull(140f + 160f * t, dt, 9f, y, light);
        if (at(go)) {
            boom(2.6f, 0xB03AFF);
            real("entity.ender_dragon.death", 0.9f, 1.6f, 0f, 1f, 0f);
            real("entity.generic.explode", 1f, 0.5f, 0f, 1f, 0f);
            shake(1f);
            for (int i = 0; i < 4; i++) wave(0f, y, 0f, 1f, 12f + i * 5f, 0.8f + i * 0.22f, i % 2 == 0 ? Fx.SHOCK : Fx.RING, i % 2 == 0 ? light : 0xFFFFFF, i % 2 == 1);
            for (int i = burst(260); i > 0; i--) { float a = rr(0f, TAU), e = rr(-1.4f, 1.4f), v = rr(6f, 20f); int c = i % 3 == 0 ? 0xFFFFFF : i % 2 == 0 ? light : 0x7A3AFF; part(i % 3 == 0 ? Fx.STAR : Fx.SPARK, true).at(0f, y, 0f).vel(cos(a) * cos(e) * v, sin(e) * v, sin(a) * cos(e) * v).drag(1.6f).size(rr(0.14f, 0.3f), 0.05f).life(rr(1.2f, 2.2f)).color(Fx.a(1f, c), Fx.a(0f, c)); }
            for (int i = burst(30); i > 0; i--) { float a = rr(0f, TAU), v = rr(3f, 11f); bit(Bit.SHARD, 0f, y, 0f, cos(a) * v, rr(3f, 12f), sin(a) * v, rr(0.2f, 0.45f), 0x3A1A5A, 2.4f); }
        }
        if (at(go + 0.35f)) { real("block.end_portal.spawn", 0.6f, 1.3f, 0f, 1f, 0f); sound("twinkle", 1f, 0.8f, 0f, 1f, 0f); }
        if (during(go + 0.3f, 5.4f)) for (int i = count(80f, dt); i > 0; i--) { int c = i % 2 == 0 ? 0xE8A0FF : 0xFFFFFF; part(Fx.STAR, true).at(rr(-8f, 8f), y + rr(1f, 6f), rr(-8f, 8f)).vel(rr(-0.4f, 0.4f), rr(-2.4f, -0.8f), rr(-0.4f, 0.4f)).size(0.05f, rr(0.08f, 0.18f)).spin(rr(0f, 6f), 2f).life(rr(0.9f, 1.5f)).color(Fx.a(0f, c), Fx.a(0.9f, c)).fadeIn(0.3f); }
    }

    /** Sheets of light out of the middle, more and longer over time. */
    private void rays(Fx f, float y, float k, int n, float reach, int rgb, int seed) {
        java.util.Random q = new java.util.Random(seed);
        for (int i = 0; i < n; i++) {
            float a = q.nextFloat() * TAU + t * (q.nextFloat() - 0.5f) * 1.6f, e = (q.nextFloat() - 0.35f) * 2.2f, len = reach * k * (0.5f + 0.5f * q.nextFloat()), wide = 0.05f + 0.08f * q.nextFloat();
            float x = cos(a) * cos(e), z = sin(a) * cos(e), v = sin(e), sx = -sin(a) * wide * len, sz = cos(a) * wide * len;
            int in = Fx.a(0.42f * k, Fx.mix(rgb, 0xFFFFFF, 0.4f)), out = Fx.a(0f, rgb);
            f.four(true, 0f, y, 0f, in, 0f, y, 0f, in, x * len + sx, y + v * len, z * len + sz, out, x * len - sx, y + v * len, z * len - sz, out);
            f.four(true, 0f, y, 0f, Fx.a(0.35f * k, rgb), 0f, y, 0f, Fx.a(0.35f * k, rgb), x * len, y + v * len + wide * len, z * len, out, x * len, y + v * len - wide * len, z * len, out);
        }
    }

    private void column(Fx f, float from, float to, float r, float y, int rgb) {
        float k = seg(t, from, from + 0.2f) * (1f - seg(t, to - 0.5f, to));
        if (k <= 0.01f) return;
        float top = Math.min(ceiling, 40f);
        f.cone(true, r * k, y, r * 0.8f * k, y + top, 18, Fx.a(0.11f * k, rgb), Fx.a(0f, rgb), t * 2f, 0.55f);
        f.cone(true, r * 0.5f * k, y, r * 0.42f * k, y + top * 0.8f, 14, Fx.a(0.05f * k, Fx.mix(rgb, 0xFFFFFF, 0.3f)), Fx.a(0f, rgb), -t * 3f, 0.5f);
        // streaks of light run up inside
        for (int i = 0; i < 7; i++) { float a = i * 2.4f + t * 1.5f, up = (t * (5f + i) + i * 3.7f) % 14f; f.beam(cos(a) * r * 0.6f, y + up, sin(a) * r * 0.6f, cos(a) * r * 0.6f, y + up + 1.6f, sin(a) * r * 0.6f, 0.03f * r, Fx.a(0.55f * k * (1f - up / 14f), Fx.mix(rgb, 0xFFFFFF, 0.5f))); }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    void draw(Fx f) {
        float g = floor();
        for (Thing o : things) draw(f, o);
        for (float[] b : blobs) {
            float r = b[6] * (1f - in3(seg(t, length - 0.35f, length))), flat = 1f + 0.3f * clamp(Math.abs(b[4]) / 5f);
            if (r > 0.01f) f.box(b[0] - r, b[1] - r, b[2] - r, b[0] + r, b[1] - r + 2f * r * flat, b[2] + r, (int) b[7], 0.35f, 0.2f);
        }
        for (String word : look.touch) {
            if (word.startsWith("web")) {
                float k = outBack(seg(t, 0.05f, 0.35f)), a = 1f - seg(t, length - 0.5f, length), r = 1.2f * s * k;
                for (int i = 0; i < 8; i++) {
                    float u = i * TAU / 8f, v = (i + 1) * TAU / 8f;
                    f.beam(0f, g + 0.04f, 0f, cos(u) * r, g + 0.04f, sin(u) * r, 0.01f, Fx.a(0.7f * a, 0xFFFFFF));
                    for (int q = 1; q <= 3; q++) { float d = r * q / 3f * 0.92f; f.beam(cos(u) * d, g + 0.04f, sin(u) * d, cos(v) * d, g + 0.04f, sin(v) * d, 0.008f, Fx.a(0.6f * a, 0xFFFFFF)); }
                }
            }
            if (word.startsWith("hand")) {
                // one hand reaches out of the ground once more
                float up = outBack(seg(t, 0.7f, 0.86f)) * (1f - in3(seg(t, 1.2f, 1.42f))), sway = 0.05f * sin(t * 16f);
                if (up > 0.02f) f.wedge(-0.12f, 0.12f, -0.12f, 0.12f, g - 0.2f, -0.12f + sway, 0.12f + sway, -0.12f, 0.12f, g + 0.6f * up, 0x5C8A48, 0f, 0f);
            }
            if (word.startsWith("slash")) {
                float k = seg(t, go - 0.08f, go) * (1f - seg(t, go + 0.05f, go + 0.3f));
                if (k > 0.01f) f.sprite(true, 0f, mid(), 0f, 1.3f * s, 0.7f * s, -0.8f, Fx.SLASH, Fx.a(k, Integer.parseInt(word.substring(6), 16)), true);
            }
            if (word.startsWith("fangs")) for (int i = 0; i < 6; i++) {
                float a = i * TAU / 6f, k = outBack(seg(t, go + i * 0.05f, go + 0.14f + i * 0.05f)) * (1f - in3(seg(t, 1.1f, 1.4f)));
                if (k <= 0.02f) continue;
                float x = cos(a) * 1.1f, z = sin(a) * 1.1f, y = ground(x, z);
                for (int e = -1; e <= 1; e += 2) f.wedge(x - 0.13f, x + 0.13f, z - 0.05f + e * 0.13f, z + 0.05f + e * 0.13f, y, x - 0.03f, x + 0.03f, z - 0.02f + e * 0.03f, z + 0.02f + e * 0.03f, y + 0.65f * k, 0xC8BC9A, 0.2f, 0f);
            }
        }
        float m = heart(), after = seg(t, go, go + 0.12f) * (1f - seg(t, go + 0.45f, go + 0.95f));
        if (look.rank == Rank.RARE) f.sprite(true, 0f, m + 0.4f * h, 0f, 1.1f * s, 1.1f * s, t * 0.8f, Fx.RAYS, Fx.a(0.4f * after, light), true);
        if (look.rank == Rank.TOUGH) { rays(f, m, after, 12, 2.6f * s, light, 7); if (!look.air) column(f, go, go + 0.95f, 0.45f * s, g, light); }
        if (look.rank != Rank.BOSS) return;
        // all four: light breaks out of the body until it bursts, then a pillar stands there
        float build = seg(t, 0.1f, go) * (1f - seg(t, go, go + 0.25f));
        boolean dragon = id.equals("ender_dragon");
        rays(f, m, build, dragon ? 20 + (int) (40 * build) : 22, dragon ? 13f : 5.5f, light, 5);
        f.glow(0f, m, 0f, (dragon ? 4.8f : 1.9f) * build, Fx.a(0.8f * build, Fx.mix(light, 0xFFFFFF, 0.6f)));
        column(f, go, length - (dragon ? 0.6f : 0.8f), dragon ? 2.8f : 1.1f, dragon ? -6f : g, id.equals("wither") ? 0x6AB8FF : light);
        if (id.equals("warden")) {
            float b = t < go ? MobBody.beat(t) : 0f;
            f.sprite(true, 0f, g + h * 0.6f, 0f, 0.35f + 0.3f * b, 0.35f + 0.3f * b, 0f, Fx.HEART, Fx.a(t < go ? 0.9f : 0f, 0xC8FFFF), true);
            // rings of the sonic boom stand in the air
            for (int i = 0; i < 5; i++) { float q = seg(t, go + i * 0.06f, go + 0.8f + i * 0.06f); if (q > 0f && q < 1f) f.cone(true, 0.8f + 5f * out3(q), g + 0.4f + i * 0.7f, 0.8f + 5.4f * out3(q), g + 0.65f + i * 0.7f, 26, Fx.a(0.5f * (1f - q), light), Fx.a(0.2f * (1f - q), 0xFFFFFF), 0f, 0f); }
        }
        // the star, or the egg, shines while it hangs there
        float k = outBack(seg(t, go + 0.15f, go + 0.5f)) * (1f - in3(seg(t, length - 0.5f, length))), y = things.isEmpty() ? m : m + out3(seg(t, go, go + 0.9f)) * (dragon ? 0f : 0.5f + 0.3f * h);
        if (k <= 0.01f || !dragon && !id.equals("wither")) return;
        int gold = dragon ? 0xE8A0FF : 0xFFF2B0;
        f.glow(0f, y, 0f, (dragon ? 2.4f : 1.6f) * k, Fx.a(0.6f, gold));
        rays(f, y, 0.55f * k, 14, dragon ? 5f : 3.2f, gold, 21);
        f.sprite(true, 0f, y, 0f, 1.6f * k, 1.6f * k, t * 0.6f, Fx.RAYS, Fx.a(0.4f, gold), true);
        if (dragon) for (int i = 0; i < 8; i++) {
            // the end crystals circle around the egg
            float a = i * TAU / 8f + t * 1.6f, x = cos(a) * 4.4f * k, z = sin(a) * 4.4f * k, v = y + 0.6f * sin(t * 2.4f + i);
            f.push();
            f.m.translate(x, v, z).rotateY(t * 3f + i).rotateX(0.8f).scale(0.4f * k);
            f.box(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0xE86AFF, 0.7f, 0.5f);
            f.pop();
            f.beam(x, v, z, 0f, y, 0f, 0.03f, Fx.a(0.5f * k, 0xF0B8FF));
        }
    }
}
