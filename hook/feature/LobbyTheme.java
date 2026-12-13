package hook.feature;

/** Lobby themes: the menu background (and custom buttons) before you join a world. */
public enum LobbyTheme {
    // the enum order is fixed (settings store the index), titles and art can change
    Standard("Standard", null, false, "Vanilla Minecraft menus and buttons"),
    OverworldCastle("Overworld", "overworld", false, "Golden hour over a river valley and a village"),
    OverworldCaves("The Caves", "caves", false, "Lush cave, glowing lake, lava fall and a geode"),
    Nether("The Nether", "nether", false, "Crimson forest, lava sea and a fortress bridge"),
    End("End", "end", false, "The main island, the pillar ring and the ender dragon"),
    // takes the old Halloween slot: settings store the index, so the other themes keep theirs
    HookVisualsDark("HookVisuals Dark", "hookdark", false, "Dark mode with the glowing HK icon"),
    Winter("Winter Edition", "winter", true, "Snowy village, ice lake and snowfall"),
    // retired: anyone still on it gets HookVisuals Dark
    HookVisuals("HookVisuals Special", "hookdark", false, "Retired"),
    HookVisualsLight("HookVisuals Light", "hooklight", false, "Light mode with the glowing HK icon");

    /** Order of the tiles in the theme picker (the enum order is fixed by saved settings). */
    public static final LobbyTheme[] DISPLAY = {Standard, HookVisualsDark, HookVisualsLight, OverworldCastle, OverworldCaves, Nether, End, Winter};

    public final String title;
    public final String folder;
    public final boolean limited;
    public final String description;

    LobbyTheme(String title, String folder, boolean limited, String description) {
        this.title = title;
        this.folder = folder;
        this.limited = limited;
        this.description = description;
    }

    @Override
    public String toString() {
        return this.title;
    }

    public static LobbyTheme selected() {
        if (AntiScreenshareModule.CLEAN_PASS) return Standard; // recordings see the normal Minecraft menus
        try {
            Enum<?> value = hook.module.modules.client.Hook.lobbyTheme.getValue();
            if (value != Standard) AntiScreenshareModule.drew(false);
            if (value == HookVisuals) return HookVisualsDark;
            return value instanceof LobbyTheme theme ? theme : OverworldCastle;
        } catch (Throwable t) {
            return OverworldCastle;
        }
    }
}
