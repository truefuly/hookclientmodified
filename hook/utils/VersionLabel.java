package hook.utils;

import net.fabricmc.loader.api.FabricLoader;

/** The one name players see: "HookVisuals V2 -b.207". The build number is put into fabric.mod.json by the release build. */
public final class VersionLabel {
    private VersionLabel() {
    }

    public static String text() {
        String version = FabricLoader.getInstance().getModContainer("hook")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("2");
        return "HookVisuals V" + version.replaceFirst("-", " -");
    }

    /** The loader writes the release tag on the title screen; loaders never update themselves, so the mod sets its text. */
    public static void showOnTitleScreen() {
        try {
            Class.forName("hookloader.Status").getField("message").set(null, text());
        } catch (ReflectiveOperationException | LinkageError noLoader) {
            // started without the loader: nothing is drawn there
        }
    }
}
