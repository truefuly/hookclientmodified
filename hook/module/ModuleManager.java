/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.class_408
 *  net.minecraft.class_437
 */
package hook.module;

import hook.event.EventListener;
import hook.event.events.KeyEvent;
import hook.event.events.MouseButtonEvent;
import hook.event.events.TickEvent;
import hook.feature.AnchorMacroModule;
import hook.feature.ShieldBreakerModule;
import hook.feature.SpearMacroModule;
import hook.feature.AutoCrystalModule;
import hook.feature.AutoEatModule;
import hook.feature.SwordcoreModuleSupport;
import hook.feature.MovementSyncModule;
import hook.feature.TrueJumpResetModule;
import hook.feature.AutoToolModule;
import hook.feature.AutoTotemModule;
import hook.feature.AutoClickerModule;
import hook.feature.ForceRenderModule;
import hook.feature.NoParticlesModule;
import hook.feature.AntiBreakModule;
import hook.feature.AutoMinerModule;
import hook.feature.AutoBreedModule;
import hook.feature.AutoTpaModule;
import hook.feature.XbowCartModule;
import hook.feature.BedrockEspModule;
import hook.feature.BlockEspModule;
import hook.feature.TunnelEspModule;
import hook.feature.DeepslateRotationEspModule;
import hook.feature.BlockNotifierModule;
import hook.feature.BlockOverlayModule;
import hook.feature.Character3dModule;
import hook.feature.CustomSkysModule;
import hook.feature.CustomToolsModule;
import hook.feature.CustomTotemModule;
import hook.feature.DoubleAnchorModule;
import hook.feature.FastPlaceModule;
import hook.feature.FlyModule;
import hook.feature.FreecamModule;
import hook.feature.FreelookModule;
import hook.feature.FullbrightModule;
import hook.feature.HalloweenModule;
import hook.feature.HitboxModule;
import hook.feature.HookClickGuiScreen;
import hook.feature.HoverTotemModule;
import hook.feature.HudModule;
import hook.feature.ItemOutlineModule;
import hook.feature.MaceSwapModule;
import hook.feature.NameProtectModule;
import hook.feature.PearlCatchModule;
import hook.feature.PanicButtonModule;
import hook.feature.PlayerEspModule;
import hook.feature.MobEspModule;
import hook.feature.ItemEspModule;
import hook.feature.SkinProtectModule;
import hook.feature.SwingSpeedModule;
import hook.feature.TargetHudModule;
import hook.feature.TriggerBotModule;
import hook.feature.VerseFallModuleBridge;
import hook.feature.VerseFallBackendSettingsModule;
import hook.feature.XpShopModule;
import hook.feature.CrateOpenerModule;
import hook.feature.ResourceBlockerModule;
import hook.feature.NametagsModule;
import hook.feature.NoFogModule;
import hook.feature.HitGlowModule;
import hook.module.Category;
import hook.module.Module;
import hook.module.modules.client.Hook;
import hook.module.setting.BindSetting;
import hook.utils.EncryptedString;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.class_408;
import net.minecraft.class_437;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<Module>();
    private final Map<Class<?>, Module> modulesByClass = new HashMap();
    private final Map<Category, List<Module>> modulesByCategory = new EnumMap<Category, List<Module>>(Category.class);

    public ModuleManager() {
        this.a();
        this.d();
    }

    public void a() {
        // Combat: things that help in a fight
        this.in(Category.COMBAT, new hook.feature.KillAuraModule());
        this.in(Category.COMBAT, new TriggerBotModule());
        this.in(Category.COMBAT, new HitboxModule());
        this.in(Category.COMBAT, new AutoCrystalModule());
        this.in(Category.COMBAT, new hook.feature.CrystalOptimizerModule());
        this.in(Category.COMBAT, new AutoTotemModule());
        this.in(Category.COMBAT, new HoverTotemModule());
        this.in(Category.COMBAT, new MovementSyncModule());
        this.in(Category.COMBAT, new TrueJumpResetModule());
        this.in(Category.COMBAT, new MaceSwapModule());
        this.in(Category.COMBAT, new ShieldBreakerModule());
        this.in(Category.COMBAT, new SpearMacroModule());
        this.in(Category.COMBAT, new hook.feature.AimAssistModule());
        this.in(Category.COMBAT, new hook.feature.AutoWebModule());
        // Macros: scripted sequences you start with a key
        this.in(Category.COMBAT, new hook.feature.TripleTapModule());
        this.in(Category.COMBAT, new AnchorMacroModule());
        this.in(Category.COMBAT, new DoubleAnchorModule());
        this.in(Category.COMBAT, new PearlCatchModule());
        this.in(Category.COMBAT, new XbowCartModule());
        this.in(Category.COMBAT, new hook.feature.BowCartModule());
        this.in(Category.COMBAT, new AutoClickerModule());
        this.in(Category.MACROS, new AutoTpaModule());
        this.in(Category.MACROS, new XpShopModule());
        this.in(Category.MACROS, new CrateOpenerModule());
        // Utility: quality of life for the player
        this.in(Category.MISC, new hook.feature.QuickUtilitiesModule());
        this.in(Category.MISC, new hook.phone.PhoneModule());
        this.in(Category.MISC, new FastPlaceModule());
        this.in(Category.MISC, new FlyModule());
        this.in(Category.MISC, new hook.feature.NoFallModule());
        this.in(Category.MISC, new AutoToolModule());
        this.in(Category.MISC, new SwingSpeedModule());
        this.in(Category.VISUALS, new hook.killfx.VisualsModule());
        this.in(Category.VISUALS, new hook.killfx.KillAnimationModule());
        this.in(Category.MISC, new AutoEatModule());
        this.in(Category.MISC, new hook.feature.AutoRespawnModule());
        this.in(Category.AUTOMATION, new hook.feature.AutoReconnectModule());
        this.in(Category.MISC, new NameProtectModule());
        this.in(Category.MISC, new SkinProtectModule());
        this.in(Category.MISC, new ResourceBlockerModule());
        this.in(Category.MISC, new AntiBreakModule());
        this.in(Category.MISC, new AutoMinerModule());
        this.in(Category.MISC, new AutoBreedModule());
        this.in(Category.MISC, new hook.feature.SchematicBuilderModule());
        this.in(Category.MISC, new hook.feature.SeedCrackerModule());
        this.in(Category.BOTS, new hook.feature.WorkBots.AreaMiner());
        this.in(Category.BOTS, new hook.feature.WorkBots.OreMiner());
        this.in(Category.BOTS, new hook.feature.WorkBots.TreeFarmer());
        this.in(Category.BOTS, new hook.feature.WorkBots.VillagerTrader());
        this.in(Category.BOTS, new hook.feature.ScoutBots.ElytraFinder());
        this.in(Category.BOTS, new hook.feature.ScoutBots.ElytraPilot());
        this.in(Category.BOTS, new hook.feature.ScoutBots.BaseAlert());
        this.in(Category.BOTS, new hook.feature.ScoutBots.AnchorHunter());
        this.in(Category.BOTS, new hook.feature.FightBots.CrystalBot());
        this.in(Category.BOTS, new hook.feature.FightBots.SwordBot());
        this.in(Category.BOTS, new hook.feature.FightBots.MaceBot());
        this.in(Category.BOTS, new hook.feature.FightBots.UhcBot());
        this.in(Category.BOTS, new hook.feature.FightBots.SmpBot());
        this.in(Category.MISC, new hook.feature.CreativeModule());
        this.in(Category.DONUT, new hook.feature.BaseFinderModules.NewChunks());
        this.in(Category.DONUT, new hook.feature.BaseFinderModules.KelpEsp());
        this.in(Category.DONUT, new hook.feature.BaseFinderModules.AmethystEsp());
        this.in(Category.DONUT, new hook.feature.BaseFinderModules.Growth());
        this.in(Category.DONUT, new hook.feature.BaseFinderModules.Light());
        this.in(Category.DONUT, new hook.feature.BaseFinderModules.Portals());
        this.in(Category.DONUT, new hook.feature.BaseFinderModules.EntityClues());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.SusChunks());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.CaveAnalyzer());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.BlockEntityEsp());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.ClusterEsp());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.TunnelBases());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.MediaBases());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.HoleEsp());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.SpawnerBeam());
        this.in(Category.DONUT, new hook.feature.BaseHuntModules.Radar());
        // Render: seeing things in the world
        this.in(Category.RENDER, new FreecamModule());
        this.a(new FreelookModule());
        this.in(Category.RENDER, new PlayerEspModule());
        this.in(Category.RENDER, new MobEspModule());
        this.in(Category.RENDER, new ItemEspModule());
        this.in(Category.RENDER, new BlockEspModule());
        this.in(Category.RENDER, new TunnelEspModule());
        this.in(Category.RENDER, new DeepslateRotationEspModule());
        this.in(Category.RENDER, new BlockNotifierModule());
        this.in(Category.RENDER, new BedrockEspModule());
        this.in(Category.RENDER, new TargetHudModule());
        this.in(Category.RENDER, new NametagsModule());
        this.in(Category.RENDER, new NoFogModule());
        this.in(Category.RENDER, new hook.feature.EffectTimerModule());
        this.in(Category.RENDER, new hook.feature.ArmorHudModule());
        this.in(Category.RENDER, new ForceRenderModule());
        this.in(Category.RENDER, new NoParticlesModule());
        this.in(Category.RENDER, new hook.feature.NoRenderModule());
        this.in(Category.RENDER, new hook.feature.TrajectoriesModule());
        this.in(Category.RENDER, new HitGlowModule());
        this.in(Category.RENDER, new hook.feature.ChunkBordersModule());
        this.in(Category.RENDER, new hook.feature.SlimeChunkModule());
        this.in(Category.RENDER, new hook.feature.CleanHitboxesModule());
        this.a(new VerseFallModuleBridge("HUD Lyrics", "Shows the lyrics of the current song on your HUD.", "HUD Lyrics"));
        this.safe("3D Character", Character3dModule::new);
        this.safe("Custom Skys", CustomSkysModule::new);
        this.safe("Block Overlay", BlockOverlayModule::new);
        this.safe("Fullbright", FullbrightModule::new);
        this.a(new Hook());
        this.a(new PanicButtonModule());
        this.a(new VerseFallBackendSettingsModule());
        this.a(new HudModule());
        try {
            this.a(new ItemOutlineModule());
        }
        catch (Throwable var2) {
            System.err.println("Hook: Item Outline unavailable: " + var2.getClass().getSimpleName());
        }
        this.sortModules();
    }

    private void in(Category category, Module module) {
        module.setCategory(category);
        this.a(module);
    }

    /** Category order, then section (Sword, Crystal...), then A-Z; the HookVisuals settings stay first in Client. */
    private void sortModules() {
        for (Module module : this.modules) ModuleLayout.apply(module);
        java.util.Comparator<Module> order = java.util.Comparator
                .comparing((Module m) -> m.getCategory().ordinal())
                .thenComparing(ModuleLayout::subOrder)
                .thenComparing(m -> !(m instanceof Hook))
                .thenComparing(m -> m.getName().toString().toLowerCase(java.util.Locale.ROOT));
        this.modules.sort(order);
        this.modulesByCategory.clear();
        for (Module module : this.modules) {
            this.modulesByCategory.computeIfAbsent(module.getCategory(), c -> new ArrayList<>()).add(module);
        }
    }

    public List<Module> b() {
        return this.modules.stream().filter(Module::isEnabled).toList();
    }

    public List<Module> c() {
        return this.modules;
    }

    public void d() {
        hook.Hook.INSTANCE.getEventBus().register(this);
        hook.Hook.INSTANCE.getEventBus().register(new hook.feature.SbGhost());
        for (Module var2 : this.modules) {
            hook.module.SettingHelp.apply(var2);
            if (var2 instanceof hook.feature.CrystalOptimizerModule) continue; // only on and off, nothing to set
            var2.addSetting(new BindSetting(EncryptedString.of("Keybind"), var2.getKeybind(), true).setDescription(EncryptedString.of("Press this key to turn the module on or off")));
        }
    }

    /** Middle-click a player: friend on / off. Works no matter which modules are on. */
    @EventListener
    public void middleClickFriend(hook.event.events.MouseButtonEvent event) {
        net.minecraft.class_310 mc = net.minecraft.class_310.method_1551();
        if (event.button != 2 || event.actions != 1 || mc.field_1755 != null || mc.field_1724 == null || !hook.module.modules.client.Hook.middleClickFriend.getValue()) return;
        if (!(mc.field_1692 instanceof net.minecraft.class_1657 p) || p == mc.field_1724) return;
        hook.manager.Friends.toggle(p);
        event.cancel();
    }

    @EventListener
    public void keepHudAnchored(hook.event.events.Render2DEvent event) {
        hook.feature.VerseFallHudAnchors.update();
        // the "HUD Editor" button in the chat (and the editor itself) is there even while the HUD module is off
        hook.feature.HudModule h = (hook.feature.HudModule) this.getModuleByClass(hook.feature.HudModule.class);
        if (h != null && !h.isEnabled()) h.renderWhileOff(event);
    }

    @EventListener
    public void hudEditorMouse(hook.event.events.MouseButtonEvent event) {
        hook.feature.HudModule h = (hook.feature.HudModule) this.getModuleByClass(hook.feature.HudModule.class);
        if (h != null && !h.isEnabled()) h.onMouseButton(event);
    }

    @EventListener
    public void hudEditorScroll(hook.event.events.MouseScrolledEvent event) {
        hook.feature.HudModule h = (hook.feature.HudModule) this.getModuleByClass(hook.feature.HudModule.class);
        if (h != null && !h.isEnabled()) h.onMouseScrolled(event);
    }

    @EventListener
    public void syncMediaBackend(TickEvent event) {
        VerseFallBackendSettingsModule settings = (VerseFallBackendSettingsModule)this.getModuleByClass(VerseFallBackendSettingsModule.class);
        if (settings != null) {
            com.spotifyclient.media.MediaBackend.setMode(settings.backend.getMode());
        }
        // the floating 3D lyric words in the world ("Lyrics Text") are removed for good - only HUD Lyrics stays
        com.spotifyclient.ModSettings.enable3DLyrics = false;
        try {
            com.spotifyclient.module.ClientModule lyricsText = com.spotifyclient.module.ModuleRegistry.byName("Lyrics Text");
            if (lyricsText != null && lyricsText.hasToggle() && lyricsText.isOn()) lyricsText.setOn(false);
        } catch (Throwable ignored) {
        }
        for (Module module : this.modules) {
            if (module instanceof VerseFallModuleBridge bridge) bridge.syncSettings();
        }
        SwordcoreModuleSupport.sync(this);
        // autosave every 10 seconds (only writes when something changed), so nothing is lost on a crash
        if (++this.autosaveTicks >= 200) {
            this.autosaveTicks = 0;
            hook.Hook.INSTANCE.getSettingsManager().saveIfChanged();
        }
    }

    private int autosaveTicks;

    public List<Module> a(Category var1) {
        return this.modulesByCategory.getOrDefault((Object)var1, List.of());
    }

    public Module getModuleByClass(Class<? extends Module> var1) {
        Module var2 = this.modulesByClass.get(var1);
        if (var2 != null) {
            return var2;
        }
        for (Module var4 : this.modules) {
            if (!var1.isInstance(var4)) continue;
            return var4;
        }
        return null;
    }

    private void safe(String var1, Supplier<? extends Module> var2) {
        try {
            this.a(var2.get());
        }
        catch (Throwable var4) {
            System.err.println("Hook: " + var1 + " unavailable: " + String.valueOf(var4));
            var4.printStackTrace(System.err);
        }
    }

    private void macro(Module var1) {
        var1.setCategory(Category.MACROS);
        this.a(var1);
    }

    public void a(Module var1) {
        hook.Hook.INSTANCE.getEventBus().register(var1);
        this.modules.add(var1);
        this.modulesByClass.put(var1.getClass(), var1);
        this.modulesByCategory.computeIfAbsent(var1.getCategory(), var0 -> new ArrayList()).add(var1);
    }

    @EventListener
    public void a(KeyEvent var1) {
        HookClickGuiScreen var2;
        class_437 class_4372;
        if (!(var1.mode != 1 || hook.Hook.mc != null && (class_4372 = hook.Hook.mc.field_1755) instanceof HookClickGuiScreen && (var2 = (HookClickGuiScreen)class_4372).isTyping())) {
            this.modules.forEach(var1x -> {
                boolean var2x;
                // The menu key only works in-game (no screen) or to close the menu itself - never in chat,
                // inventories, the pause menu or any other screen.
                if (var1x.getKeybind() == var1.key && ((var2x = var1x instanceof Hook) ? menuKeyAllowed() : playingNormally())) {
                    var1x.toggle();
                    this.autosaveTicks = 180; // save about a second after a keybind toggle
                }
            });
        }
    }

    @EventListener
    public void onMouseButton(MouseButtonEvent var1) {
        if (var1.actions == 1 && var1.button >= 0 && var1.button <= 7 && !(hook.Hook.mc.field_1755 instanceof HookClickGuiScreen) && !(hook.Hook.mc.field_1755 instanceof class_408)) {
            this.modules.forEach(var1x -> {
                boolean var2;
                if (var1x.getKeybind() == var1.button && ((var2 = var1x instanceof Hook) ? menuKeyAllowed() : playingNormally())) {
                    var1x.toggle();
                    this.autosaveTicks = 180; // save about a second after a keybind toggle
                }
            });
        }
    }

    /** Module keybinds only work while you play: in a world with no screen (chat, inventory, menus, editors) open. */
    private static boolean playingNormally() {
        return hook.Hook.mc != null && hook.Hook.mc.field_1724 != null && hook.Hook.mc.field_1690 != null && hook.Hook.mc.field_1755 == null;
    }

    private static boolean menuKeyAllowed() {
        if (hook.Hook.mc == null) return false;
        class_437 screen = hook.Hook.mc.field_1755;
        return screen == null || screen instanceof HookClickGuiScreen || screen instanceof net.minecraft.class_442;
    }
}

