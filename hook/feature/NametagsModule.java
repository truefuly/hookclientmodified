package hook.feature;

import hook.Hook;
import hook.event.EventListener;
import hook.event.events.Render2DEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BooleanSetting;
import hook.module.setting.ModeSetting;
import hook.module.setting.NumberSetting;
import hook.utils.EncryptedString;
import hook.utils.RenderVisibility;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.class_1041;
import net.minecraft.class_1297;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1542;
import net.minecraft.class_1569;
import net.minecraft.class_1657;
import net.minecraft.class_1799;
import net.minecraft.class_1934;
import net.minecraft.class_243;
import net.minecraft.class_332;
import net.minecraft.class_640;

/**
 * Detailed tags above players (and optionally mobs and items) in the client's glass style:
 * name, health, ping, distance, game mode and equipment. Tags shrink with distance and the
 * overall size is adjustable. (Ported from SilentClient.)
 */
public final class NametagsModule extends Module {
    public enum HealthMode { Off, Number, Bar, Both }
    public enum Style { Client, Vanilla }
    private final ModeSetting<Style> style = new ModeSetting<Style>(EncryptedString.of("Style"), Style.Client, Style.class).setDescription(EncryptedString.of("Client = the glass tags, Vanilla = the normal Minecraft look with the extras next to the name"));
    private final hook.module.setting.ButtonSetting configure = new hook.module.setting.ButtonSetting(EncryptedString.of("Open Tag Studio"), () -> this.mc.method_1507(new NametagConfigScreen(this)));

    private static NametagsModule instance;
    private final BooleanSetting players = new BooleanSetting(EncryptedString.of("Players"), true).setDescription(EncryptedString.of("Tags above other players"));
    private final BooleanSetting hostiles = new BooleanSetting(EncryptedString.of("Hostile Mobs"), false).setDescription(EncryptedString.of("Zombies, skeletons, creepers..."));
    private final BooleanSetting passives = new BooleanSetting(EncryptedString.of("Passive Mobs"), false).setDescription(EncryptedString.of("Animals, villagers..."));
    private final BooleanSetting items = new BooleanSetting(EncryptedString.of("Dropped Items"), false).setDescription(EncryptedString.of("Item name and stack size"));
    private final BooleanSetting self = new BooleanSetting(EncryptedString.of("Yourself In Freecam"), true).setDescription(EncryptedString.of("Shows your own tag while Freecam is on"));
    private final NumberSetting size = new NumberSetting(EncryptedString.of("Size"), 50.0, 200.0, 100.0, 5.0).getValue(EncryptedString.of("Overall tag size in percent"));
    private final BooleanSetting shrink = new BooleanSetting(EncryptedString.of("Shrink With Distance"), true).setDescription(EncryptedString.of("Farther targets get smaller tags"));
    private final NumberSetting minSize = new NumberSetting(EncryptedString.of("Smallest Size"), 20.0, 100.0, 50.0, 5.0).getValue(EncryptedString.of("Size limit for far away targets in percent"));
    private final BooleanSetting zoomScaling = new BooleanSetting(EncryptedString.of("Zoom Aware"), true).setDescription(EncryptedString.of("Tags grow with the zoom of Zoomify and other zoom mods so they keep their size next to the zoomed in player"));
    private final BooleanSetting shrinkClose = new BooleanSetting(EncryptedString.of("Shrink Up Close"), true).setDescription(EncryptedString.of("Tags get smaller when you walk right up to someone so they do not cover them"));
    private final NumberSetting closeRange = new NumberSetting(EncryptedString.of("Close Range"), 2.0, 12.0, 6.0, 0.5).getValue(EncryptedString.of("Distance in blocks where tags start shrinking"));
    private final NumberSetting closeSize = new NumberSetting(EncryptedString.of("Close Size"), 30.0, 100.0, 60.0, 5.0).getValue(EncryptedString.of("Tag size in percent when right next to the target"));
    private final NumberSetting range = new NumberSetting(EncryptedString.of("Range"), 16.0, 256.0, 128.0, 8.0).getValue(EncryptedString.of("Maximum distance in blocks"));
    private final BooleanSetting throughWalls = new BooleanSetting(EncryptedString.of("Through Walls"), true).setDescription(EncryptedString.of("Also shows targets you cannot see"));
    private final ModeSetting<HealthMode> health = new ModeSetting<HealthMode>(EncryptedString.of("Health"), HealthMode.Number, HealthMode.class).setDescription(EncryptedString.of("How health is shown"));
    private final BooleanSetting estimate = new BooleanSetting(EncryptedString.of("Estimated Health"), true).setDescription(EncryptedString.of("On servers that send fake or random health: also shows an estimate in light blue (~)"));
    private final BooleanSetting ping = new BooleanSetting(EncryptedString.of("Ping"), true).setDescription(EncryptedString.of("Connection latency of players"));
    private final BooleanSetting distance = new BooleanSetting(EncryptedString.of("Distance"), false).setDescription(EncryptedString.of("How far away the target is"));
    private final BooleanSetting gameMode = new BooleanSetting(EncryptedString.of("Game Mode"), false).setDescription(EncryptedString.of("S / C / A / SP badge for players"));
    private final BooleanSetting equipment = new BooleanSetting(EncryptedString.of("Equipment"), true).setDescription(EncryptedString.of("Held items and armor above the tag"));
    private final BooleanSetting durability = new BooleanSetting(EncryptedString.of("Durability"), true).setDescription(EncryptedString.of("Durability bars on the equipment"));
    private final NumberSetting maxTags = new NumberSetting(EncryptedString.of("Max Tags"), 1.0, 64.0, 24.0, 1.0).getValue(EncryptedString.of("Only the closest targets get a tag"));
    private final NumberSetting background = new NumberSetting(EncryptedString.of("Background"), 0.0, 100.0, 85.0, 5.0).getValue(EncryptedString.of("Opacity of the tag panel in percent"));

    private static final class_1304[] SLOTS = {class_1304.field_6173, class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166, class_1304.field_6171};
    private final float[] screen = new float[2];

    public NametagsModule() {
        super(EncryptedString.of("Nametags"), EncryptedString.of("Detailed tags with health, ping and equipment above players"), -1, Category.RENDER);
        this.addSettings(this.style, this.configure, this.players, this.hostiles, this.passives, this.items, this.self, this.size, this.shrink, this.minSize, this.zoomScaling, this.shrinkClose, this.closeRange, this.closeSize, this.range, this.throughWalls,
                this.health, this.estimate, this.ping, this.distance, this.gameMode, this.equipment, this.durability, this.maxTags, this.background);
        hook.module.setting.SettingVisibility.set(this.minSize, this.shrink::getValue);
        hook.module.setting.SettingVisibility.set(this.closeRange, this.shrinkClose::getValue);
        hook.module.setting.SettingVisibility.set(this.closeSize, this.shrinkClose::getValue);
        this.moreSettings(this.self, this.shrink, this.minSize, this.zoomScaling, this.shrinkClose, this.closeRange, this.closeSize, this.throughWalls, this.maxTags);
        // everything about the look lives in the Tag Studio now
        for (hook.module.setting.Setting st : new hook.module.setting.Setting[]{this.style, this.health, this.estimate, this.ping, this.distance, this.gameMode, this.equipment, this.durability, this.size, this.background}) {
            hook.module.setting.SettingVisibility.set(st, () -> false);
        }
        instance = this;
    }

    /** For the configurator. */
    Object setting(String key) {
        return switch (key) {
            case "style" -> this.style;
            case "health" -> this.health;
            case "estimate" -> this.estimate;
            case "ping" -> this.ping;
            case "distance" -> this.distance;
            case "gameMode" -> this.gameMode;
            case "equipment" -> this.equipment;
            case "durability" -> this.durability;
            case "size" -> this.size;
            case "background" -> this.background;
            default -> throw new IllegalArgumentException(key);
        };
    }

    /** Whether this entity gets one of our tags (and loses its vanilla one). */
    public static boolean targets(class_1297 entity) {
        NametagsModule m = instance;
        if (m == null || !m.isEnabled() || entity == null || !entity.method_5805()) return false;
        if (entity == m.mc.field_1724) {
            return m.self.getValue() && freecamOn();
        }
        if (entity instanceof class_1657 player) return m.players.getValue() && !player.method_7325();
        if (entity instanceof class_1542) return m.items.getValue();
        if (entity instanceof class_1569) return m.hostiles.getValue();
        if (entity instanceof class_1309) return m.passives.getValue();
        return false;
    }

    private static boolean freecamOn() {
        try {
            Module freecam = Hook.INSTANCE.getModuleManager().getModuleByClass(FreecamModule.class);
            return freecam != null && freecam.isEnabled();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * How much the view is zoomed in compared to the normal FOV setting (1 = no zoom). Read from this frame's
     * projection, so it works with any zoom mod. Wider views (sprinting, speed) count as 1.
     */
    private float zoomFactor() {
        float scale = RenderVisibility.projectionScaleY();
        if (scale <= 0.0f) return 1.0f;
        int fov = (Integer) this.mc.field_1690.method_41808().method_41753();
        float normal = (float) (1.0 / Math.tan(Math.toRadians(fov) / 2.0));
        return Math.max(1.0f, scale / normal);
    }

    private float sizeAt(double blocks, float zoom) {
        if (this.preview) return this.previewScale;
        float factor = (float) (this.size.getValue() / 100.0);
        if (this.shrink.getValue()) {
            factor *= (float) Math.max(this.minSize.getValue() / 100.0, Math.min(1.0, 10.0 / (Math.max(blocks, 0.0) + 4.0)));
        }
        if (this.shrinkClose.getValue()) {
            // uses the real distance, so zooming never makes tags smaller
            double near = this.closeRange.getValue();
            if (blocks < near) {
                double t = Math.max(0.0, Math.min(1.0, (blocks - 1.0) / Math.max(0.5, near - 1.0)));
                double low = this.closeSize.getValue() / 100.0;
                factor *= (float) (low + (1.0 - low) * t);
            }
        }
        if (this.zoomScaling.getValue()) {
            // zooming magnifies the target on screen by exactly this much; the tag grows with it, so it keeps the
            // same size relative to the player instead of looking smaller
            // grows with the zoom, but much less than the player does (square root), so tags never get huge
            factor *= (float) Math.sqrt(Math.min(16.0f, zoom));
        }
        return factor;
    }

    float previewScale = 1.0f;
    private float smoothZoom = 1.0f;
    private long lastFrame;
    private final java.util.Map<Integer, long[]> sight = new java.util.HashMap<>();

    record Tag(class_1297 entity, double distance, float x, float y, float zoom) {
    }

    @EventListener
    public void onRender2D(Render2DEvent event) {
        if (this.mc.field_1687 == null || this.mc.field_1724 == null || this.mc.field_1690.field_1842) return;
        class_1041 window = this.mc.method_22683();
        int ww = window.method_4489();
        int wh = window.method_4506();
        double max = this.range.getValue();
        // the zoom follows smoothly instead of jumping every frame, so the tags don't stutter while zooming
        long now = System.nanoTime();
        float dt = this.lastFrame == 0L ? 1.0f : Math.min(1.0f, (now - this.lastFrame) / 1.0e9f);
        this.lastFrame = now;
        float wanted = this.zoomFactor();
        this.smoothZoom += (wanted - this.smoothZoom) * (1.0f - (float) Math.exp(-18.0f * dt));
        if (Math.abs(wanted - this.smoothZoom) < 0.002f) this.smoothZoom = wanted;
        float zoom = this.smoothZoom;
        double max2 = max * max;
        int tick = this.mc.field_1724.field_6012;
        if (this.sight.size() > 256) this.sight.clear();
        List<Tag> tags = new ArrayList<>();
        for (class_1297 entity : this.mc.field_1687.method_18112()) {
            if (NoRenderModule.hides(entity)) continue;
            if (!targets(entity)) continue;
            class_243 feet = entity.method_30950(event.tickDelta);
            double hx = feet.field_1352, hy = feet.field_1351 + entity.method_17682() + (entity instanceof class_1542 ? 0.2 : 0.35), hz = feet.field_1350;
            double dist = RenderVisibility.cameraDistance(hx, hy, hz);
            if (dist > max) continue;
            if (!this.throughWalls.getValue() && entity instanceof class_1309 living && !this.canSee(living, tick)) continue;
            if (!RenderVisibility.project(hx, hy, hz, ww, wh, this.screen)) continue;
            if (this.screen[0] < -300 || this.screen[0] > ww + 300 || this.screen[1] < -300 || this.screen[1] > wh + 300) continue;
            tags.add(new Tag(entity, dist, this.screen[0], this.screen[1], zoom));
        }
        if (tags.isEmpty()) return;
        tags.sort(Comparator.comparingDouble(Tag::distance).reversed());
        int start = Math.max(0, tags.size() - this.maxTags.getIntValue());
        class_332 ctx = event.context;
        float gui = Math.max(1.0f, window.method_4495());
        ctx.method_51448().pushMatrix();
        ctx.method_51448().scale(1.0f / gui, 1.0f / gui);
        try {
            MinecraftUiRenderer ui = new MinecraftUiRenderer(ctx, gui);
            for (int i = start; i < tags.size(); i++) {
                this.drawTag(ctx, ui, gui, tags.get(i));
            }
        } finally {
            ctx.method_51448().popMatrix();
        }
    }

    /** One piece of the tag's row. id names the setting it belongs to (for the configurator), alpha < 1 = turned off (preview only). */
    record Part(String text, int color, int weight, String id, float alpha) {
    }

    /** Set by the configurator: draw every part (off ones faded) and record where each one is. */
    boolean preview;
    final List<Object[]> regions = new ArrayList<>();

    private void region(String id, float x, float y, float w, float h) {
        if (this.preview) this.regions.add(new Object[]{id, new float[]{x, y, w, h}});
    }

    private static int fade(int color, float alpha) {
        return alpha >= 1.0f ? color : (Math.round((color >>> 24) * alpha) << 24) | (color & 0xFFFFFF);
    }

    /** The texts next to the name, in order. Shared by both styles. */
    private List<Part> parts(class_1297 entity, class_640 info, double distance, float[] health) {
        List<Part> out = new ArrayList<>();
        if (entity instanceof class_1542 item) {
            class_1799 stack = item.method_6983();
            out.add(new Part(stack.method_7964().getString(), UiRenderer.white(0.96f), 1, "name", 1.0f));
            if (stack.method_7947() > 1) out.add(new Part("x" + stack.method_7947(), UiRenderer.white(0.55f), 0, "name", 1.0f));
            return out;
        }
        int friend = hook.manager.Friends.color(entity);
        int team = friend >= 0 ? friend : entity.method_22861() & 0xFFFFFF;
        out.add(new Part(entity.method_5477().getString(), team == 0xFFFFFF ? UiRenderer.white(0.96f) : 0xFF000000 | team, 1, "name", 1.0f));
        HealthMode mode = (HealthMode) this.health.getValue();
        if (entity instanceof class_1309 living && (mode != HealthMode.Off || this.preview)) {
            float hp = living.method_6032();
            float absorption = living.method_6067();
            health[1] = absorption > 0.0f ? 1 : 0;
            health[0] = Math.max(0.0f, Math.min(1.0f, hp / Math.max(1.0f, living.method_6063())));
            boolean number = mode == HealthMode.Number || mode == HealthMode.Both;
            if (number || this.preview) {
                float total = hp + absorption;
                String text = Math.abs(total - Math.round(total)) < 0.05f ? Integer.toString(Math.round(total)) : String.format("%.1f", total);
                if (this.isVanilla()) text += "\u2764";
                out.add(new Part(text, absorption > 0.0f ? 0xFFFFC74D : healthColor(health[0]), 1, "health", number ? 1.0f : 0.3f));
                float guess = this.estimate.getValue() ? HealthEstimate.of(living) : Float.NaN;
                if (this.preview && Float.isNaN(guess)) guess = Math.max(1.0f, Math.round(total * 0.7f));
                if (!Float.isNaN(guess) && (number || this.preview)) out.add(new Part("~" + Math.round(guess), 0xFF7FD4FF, 1, "estimate", this.estimate.getValue() && number ? 1.0f : 0.3f));
            }
        }
        int ms = info != null ? info.method_2959() : 23;
        if ((this.ping.getValue() || this.preview) && (info != null || this.preview)) out.add(new Part(ms + "ms", pingColor(ms), 0, "ping", this.ping.getValue() ? 1.0f : 0.3f));
        if (this.distance.getValue() || this.preview) out.add(new Part(Math.round(distance) + "m", UiRenderer.white(0.55f), 0, "distance", this.distance.getValue() ? 1.0f : 0.3f));
        return out;
    }

    private String badge(class_640 info) {
        if (!this.gameMode.getValue() && !this.preview) return null;
        if (info == null) return this.preview ? "S" : null;
        class_1934 mode = info.method_2958();
        return mode == class_1934.field_9220 ? "C" : mode == class_1934.field_9216 ? "A" : mode == class_1934.field_9219 ? "SP" : "S";
    }

    boolean isVanilla() {
        return this.style.getValue() == Style.Vanilla;
    }

    /** Line of sight costs a ray trace: once per tick per entity is enough. */
    private boolean canSee(class_1309 living, int tick) {
        long[] c = this.sight.get(living.method_5628());
        if (c != null && c[0] == tick) return c[1] != 0;
        boolean v = this.mc.field_1724.method_6057(living);
        this.sight.put(living.method_5628(), new long[]{tick, v ? 1 : 0});
        return v;
    }

    void drawTag(class_332 ctx, UiRenderer ui, float gui, Tag tag) {
        if (this.isVanilla()) this.drawVanilla(ctx, gui, tag);
        else this.drawClient(ctx, ui, gui, tag);
    }

    private void drawClient(class_332 ctx, UiRenderer ui, float gui, Tag tag) {
        class_1297 entity = tag.entity();
        float unit = gui * this.sizeAt(tag.distance(), tag.zoom());
        float textPx = 7.5f * unit;
        float smallPx = 5.5f * unit;
        float gap = 4.0f * unit;
        float pad = 5.0f * unit;
        class_640 info = entity instanceof class_1657 p && this.mc.method_1562() != null ? this.mc.method_1562().method_2871(p.method_5667()) : null;
        String badge = this.badge(info);
        float[] health = {-1.0f, 0.0f};
        List<Part> parts = this.parts(entity, info, tag.distance(), health);
        float ratio = health[0];
        boolean absorbing = health[1] > 0;
        HealthMode mode = (HealthMode) this.health.getValue();

        float content = 0.0f;
        float[] widths = new float[parts.size()];
        for (int i = 0; i < parts.size(); i++) {
            widths[i] = ui.textWidth(parts.get(i).text(), textPx, parts.get(i).weight());
            content += widths[i] + (i > 0 ? gap : 0.0f);
        }
        boolean hk = entity instanceof class_1657 hp && (hook.manager.HookUsers.uses(hp.method_5667()) || this.preview && hp == this.mc.field_1724);
        float hkW = hk ? textPx * 0.85f : 0.0f;
        if (hk) content += hkW + gap;
        float badgeW = 0.0f;
        if (badge != null) {
            badgeW = ui.textWidth(badge, smallPx, 1) + 6.0f * unit;
            content += badgeW + gap;
        }
        boolean barOn = mode == HealthMode.Bar || mode == HealthMode.Both;
        boolean bar = ratio >= 0.0f && (barOn || this.preview);
        float w = content + pad * 2.0f;
        float h = (bar ? 16.5f : 13.5f) * unit;
        float x = tag.x() - w / 2.0f;
        float y = tag.y() - h;
        float r = 5.0f * unit;
        float opacity = (float) (this.background.getValue() / 100.0);

        ui.shadow(x, y, w, h, r, 4.0f * unit, UiRenderer.argb(0.3f * opacity, 0, 0, 0));
        ui.round(x, y, w, h, r, UiEasing.mix(UiPalette.glass(0.88f * opacity), UiRenderer.argb(0.88f * opacity, 10, 11, 14), 0.4f));
        ui.outline(x, y, w, h, r, Math.max(1.0f, unit * 0.35f), UiRenderer.white(0.12f * opacity));
        this.region("background", x, y, w, h);

        float rowY = y + 6.75f * unit - textPx / 2.0f;
        float cursor = x + pad;
        if (badge != null) {
            float bh = 9.0f * unit;
            float a = this.gameMode.getValue() ? 1.0f : 0.3f;
            ui.round(cursor, y + 6.75f * unit - bh / 2.0f, badgeW, bh, 3.0f * unit, fade(UiPalette.accent(0.3f), a));
            ui.textCentered(badge, cursor + badgeW / 2.0f, y + 6.75f * unit - smallPx / 2.0f, smallPx, 1, fade(UiPalette.accent(1.0f), a));
            this.region("gamemode", cursor, y + 6.75f * unit - bh / 2.0f, badgeW, bh);
            cursor += badgeW + gap;
        }
        if (hk) {
            ui.image("hk_badge", cursor, y + 6.75f * unit - hkW / 2.0f, hkW, -1);
            cursor += hkW + gap;
        }
        for (int i = 0; i < parts.size(); i++) {
            Part part = parts.get(i);
            ui.text(part.text(), cursor, rowY, textPx, part.weight(), fade(part.color(), part.alpha()));
            this.region(part.id(), cursor, rowY - unit, widths[i], textPx + 2.0f * unit);
            cursor += widths[i] + gap;
        }
        if (bar) {
            float a = barOn ? 1.0f : 0.3f;
            float barH = Math.max(1.0f, 2.0f * unit);
            float barX = x + pad, barW = w - pad * 2.0f, barY = y + 12.5f * unit;
            ui.round(barX, barY, barW, barH, barH / 2.0f, UiRenderer.white(0.16f * a));
            ui.round(barX, barY, Math.max(barH, barW * ratio), barH, barH / 2.0f, fade(absorbing ? 0xFFFFC74D : healthColor(ratio), a));
            this.region("bar", barX, barY - 1.5f * unit, barW, barH + 3.0f * unit);
        }
        if ((this.equipment.getValue() || this.preview) && entity instanceof class_1309 living) {
            this.drawEquipment(ctx, living, tag.x(), y - 2.0f * unit, unit);
        }
    }

    /** The plain Minecraft look: a see-through dark strip with the vanilla font, extras next to and above the name. */
    private void drawVanilla(class_332 ctx, float gui, Tag tag) {
        class_1297 entity = tag.entity();
        float unit = gui * this.sizeAt(tag.distance(), tag.zoom());
        // vanilla text is 9 px high; one font pixel = this many screen pixels
        float px = unit * 0.85f;
        class_640 info = entity instanceof class_1657 p && this.mc.method_1562() != null ? this.mc.method_1562().method_2871(p.method_5667()) : null;
        String badge = this.badge(info);
        float[] health = {-1.0f, 0.0f};
        List<Part> parts = this.parts(entity, info, tag.distance(), health);
        HealthMode mode = (HealthMode) this.health.getValue();
        boolean barOn = mode == HealthMode.Bar || mode == HealthMode.Both;
        boolean bar = health[0] >= 0.0f && (barOn || this.preview);
        net.minecraft.class_327 font = this.mc.field_1772;
        int space = font.method_1727(" ");
        int[] widths = new int[parts.size()];
        int total = 0;
        if (badge != null) total += font.method_1727("[" + badge + "]") + space;
        for (int i = 0; i < parts.size(); i++) {
            widths[i] = font.method_1727(parts.get(i).text());
            total += widths[i] + (i > 0 ? space : 0);
        }
        int lineH = bar ? 12 : 9;
        float w = (total + 2) * px, h = (lineH + 1) * px;
        float x = tag.x() - w / 2.0f, y = tag.y() - h;
        ctx.method_51448().pushMatrix();
        ctx.method_51448().translate(x, y);
        ctx.method_51448().scale(px, px);
        int bg = (int) (this.background.getValue() / 100.0 * 0.3 * 255) << 24;
        ctx.method_25294(0, 0, total + 2, lineH + 1, bg);
        int cx = 1;
        if (badge != null) {
            String b = "[" + badge + "]";
            ctx.method_51433(font, b, cx, 1, fade(0xFFAAAAAA, this.gameMode.getValue() ? 1.0f : 0.3f), false);
            this.vregion("gamemode", x, y, px, cx, font.method_1727(b));
            cx += font.method_1727(b) + space;
        }
        for (int i = 0; i < parts.size(); i++) {
            Part part = parts.get(i);
            int color = part.id().equals("name") || part.id().equals("ping") || part.weight() == 1 ? part.color() : 0xFFAAAAAA;
            ctx.method_51433(font, part.text(), cx, 1, fade(color, part.alpha()), false);
            this.vregion(part.id(), x, y, px, cx, widths[i]);
            cx += widths[i] + space;
        }
        if (bar) {
            int a = barOn ? 0xFF : 0x4D;
            ctx.method_25294(1, 10, total + 1, 11, (a / 3) << 24 | 0xFFFFFF);
            ctx.method_25294(1, 10, 1 + Math.max(1, Math.round(total * health[0])), 11, (a << 24) | (healthColor(health[0]) & 0xFFFFFF));
            this.region("bar", x, y + 9 * px, w, 3 * px);
        }
        ctx.method_51448().popMatrix();
        this.region("background", x, y, w, h);
        if ((this.equipment.getValue() || this.preview) && entity instanceof class_1309 living) {
            this.drawEquipment(ctx, living, tag.x(), y - 1.5f * unit, unit);
        }
    }

    private void vregion(String id, float x, float y, float px, int fx, int fw) {
        this.region(id, x + (fx - 1) * px, y, (fw + 2) * px, 10 * px);
    }

    private void drawEquipment(class_332 ctx, class_1309 living, float centerX, float bottom, float unit) {
        List<class_1799> stacks = new ArrayList<>();
        for (class_1304 slot : SLOTS) {
            class_1799 stack = living.method_6118(slot);
            if (!stack.method_7960()) stacks.add(stack);
        }
        if (this.preview) {
            // the studio always shows a full diamond set, a bit worn, so the durability bars can be seen and toggled
            stacks.clear();
            net.minecraft.class_1792[] set = {net.minecraft.class_1802.field_8802, net.minecraft.class_1802.field_8805, net.minecraft.class_1802.field_8058, net.minecraft.class_1802.field_8348, net.minecraft.class_1802.field_8285};
            float[] worn = {0.35f, 0.15f, 0.6f, 0.3f, 0.8f};
            for (int i = 0; i < set.length; i++) {
                class_1799 st = new class_1799(set[i]);
                st.method_7974(Math.round(st.method_7936() * worn[i]));
                stacks.add(st);
            }
        }
        if (stacks.isEmpty()) return;
        float itemPx = 12.0f * unit;
        float spacing = unit;
        float total = stacks.size() * itemPx + (stacks.size() - 1) * spacing;
        float left = centerX - total / 2.0f;
        float top = bottom - itemPx;
        this.region("equipment", left, top, total, itemPx * 0.8f);
        this.region("durability", left, top + itemPx * 0.8f, total, itemPx * 0.3f);
        for (int i = 0; i < stacks.size(); i++) {
            class_1799 stack = stacks.get(i);
            ctx.method_51448().pushMatrix();
            ctx.method_51448().translate(left + i * (itemPx + spacing), top);
            ctx.method_51448().scale(itemPx / 16.0f);
            ctx.method_51427(stack, 0, 0);
            if (this.durability.getValue() || this.preview) {
                ctx.method_51431(this.mc.field_1772, stack, 0, 0);
                // turned off (studio only): the bar is shown faded
                if (!this.durability.getValue()) ctx.method_25294(1, 12, 15, 15, 0xB0101114);
            }
            ctx.method_51448().popMatrix();
        }
        if (this.preview && !this.equipment.getValue()) {
            // faded look for the turned-off equipment row
            ctx.method_25294((int) left, (int) top, (int) (left + total), (int) (top + itemPx), 0xA0101114);
        }
    }

    /** Green (good) -> light green -> yellow -> orange -> light red -> red (bad), blended smoothly between the steps. */
    static int pingColor(int ms) {
        int[] at = {0, 50, 90, 140, 200, 300, 450};
        int[] col = {0xFF4CE07A, 0xFF9BE35A, 0xFFE6E35A, 0xFFFFC04D, 0xFFFF8A4D, 0xFFFF5A5A, 0xFFD62F3A};
        if (ms <= at[0]) return col[0];
        for (int i = 1; i < at.length; i++) {
            if (ms <= at[i]) return lerp(col[i - 1], col[i], (ms - at[i - 1]) / (float) (at[i] - at[i - 1]));
        }
        return col[col.length - 1];
    }

    private static int healthColor(float ratio) {
        return ratio > 0.5f ? lerp(0xFFFFD95A, 0xFF7CE38B, (ratio - 0.5f) * 2.0f) : lerp(0xFFFF5A5A, 0xFFFFD95A, ratio * 2.0f);
    }

    private static int lerp(int from, int to, float t) {
        int r = Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * t);
        int g = Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
