package hook;

import com.spotifyclient.SpotifyModClient;
import com.spotifyclient.module.Binds;
import net.fabricmc.api.ClientModInitializer;

/** Initializes VerseFall's visuals and HUD but disables its separate click GUI entry key. */
public final class VerseFallClientInitializer implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        hook.utils.VersionLabel.showOnTitleScreen();
        new SpotifyModClient().onInitializeClient();
        new thetruetrident.cartcore.CartcoreClient().onInitializeClient();
        new thetruetrident.cartcore.crossCartin().onInitializeClient();
        // the old CartCore crossbow logic stays off: Xbow Cart / Bow Cart replace it (its use-block hook blocked their clicks)
        thetruetrident.cartcore.CartcoreCore.cartConfig.crossbowCarting = false;
        thetruetrident.cartcore.CartcoreCore.cartConfig.instaCarting = false; // Insta Cart is gone for good
        thetruetrident.cartcore.CartcoreCore.cartConfig.save();
        Binds.openClickGui = () -> {};
        hook.feature.SwordcoreModuleSupport.initialize();
        hook.feature.ProxyScreen.registerButton(); // "Proxies" on the multiplayer screen
        if (hook.feature.AntiScreenshareTest.ENABLED)
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> hook.feature.AntiScreenshareTest.tick());
        if (hook.feature.XbowCartModule.testEnabled())
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> hook.feature.XbowCartModule.testKeepAlive());
        if (hook.feature.AuroraTest.ENABLED)
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> hook.feature.AuroraTest.tick());
        if (hook.feature.RenderModulesTest.ENABLED)
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> hook.feature.RenderModulesTest.tick());
        if (System.getProperty("hook.pearltest") != null) // the test runs inside the module, so it has to be on
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> {
                if (c.field_1724 != null) for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if (m instanceof hook.feature.PearlCatchModule != m.isEnabled()) m.toggle();
            });
        if (hook.feature.AutoBreedTest.ENABLED)
            net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(c -> hook.feature.AutoBreedTest.tick());
    }
}
