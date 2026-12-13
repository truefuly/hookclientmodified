package hook.phone;

import hook.event.EventListener;
import hook.event.events.KeyEvent;
import hook.event.events.MouseButtonEvent;
import hook.event.events.MouseScrolledEvent;
import hook.event.events.Render2DEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BindSetting;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.Setting;
import hook.utils.EncryptedString;
import java.net.http.HttpClient;
import java.util.List;
import java.util.UUID;

/**
 * Hook Phone: the module around the phone. The phone itself (screen, apps, calls, camera) is the library
 * libs/hook-phone.jar; this class gives it the keys, the mouse, the ticks and the HookVisuals settings.
 */
public final class PhoneModule extends Module {
    private static PhoneModule instance;
    private static final boolean WELCOME_TEST = Boolean.getBoolean("hookphone.welcome");
    private final BindSetting openKey = new BindSetting(EncryptedString.of("Open Key"), 79, false); // O
    private final BindSetting focusKey = new BindSetting(EncryptedString.of("Focus Key"), 342, false); // Left Alt
    private final BooleanSetting openFocused = new BooleanSetting(EncryptedString.of("Open Focused"), false);
    private final NumberSetting focusSize = new NumberSetting(EncryptedString.of("Focused Size"), 1.0, 2.0, 1.45, 0.05);
    private final BindSetting photoKey = new BindSetting(EncryptedString.of("Take Photo Key"), 257, false); // Enter
    private final BooleanSetting clickPhoto = new BooleanSetting(EncryptedString.of("Left Click Takes Photo"), true);
    private final BindSetting flipKey = new BindSetting(EncryptedString.of("Switch Camera Key"), 82, false); // R
    private final BooleanSetting wheelTikTok = new BooleanSetting(EncryptedString.of("Scroll TikTok Unfocused"), true);
    private final BindSetting declineKey = new BindSetting(EncryptedString.of("Decline Call Key"), 78, false); // N
    private final BooleanSetting showOthers = new BooleanSetting(EncryptedString.of("Show Others' Phones"), true);
    private final BindSetting replyKey = new BindSetting(EncryptedString.of("Quick Reply Key"), 257, false); // Enter
    private final Shared[] shared = {new Shared(this.openFocused, "openFocused"), new Shared(this.clickPhoto, "clickPhoto"), new Shared(this.wheelTikTok, "wheelTikTok"), new Shared(this.showOthers, "showOthers")};
    private double lastSize = Double.NaN;

    /** A switch that is in these settings and in the phone's own Settings app. Whichever was changed last counts. */
    private static final class Shared {
        final BooleanSetting setting;
        final String id;
        Boolean last;

        Shared(BooleanSetting setting, String id) {
            this.setting = setting;
            this.id = id;
        }

        void sync() {
            boolean here = this.setting.getValue(), phone = PhoneCore.flag(this.id);
            if (here != phone) {
                if (this.last != null && here == this.last) this.setting.setValue(here = phone);
                else PhoneCore.flag(this.id, here);
            }
            this.last = here;
        }
    }

    public PhoneModule() {
        super(EncryptedString.of("Phone"), EncryptedString.of("A real phone in your hand: messages, calls and friends with other HookVisuals players (end-to-end encrypted), camera, gallery, App Store and more. Press the key to take it out."), -1, Category.MISC);
        this.openKey.setDescription(EncryptedString.of("Takes the phone out. While it is out: makes it big in the middle. Answers a call"));
        this.focusKey.setDescription(EncryptedString.of("Hold it: the mouse uses the phone where it is. Let go: back to the game. (Open key while it is out: big in the middle)"));
        this.openFocused.setDescription(EncryptedString.of("Take the phone out straight into focused mode (off: it starts at the side)"));
        this.focusSize.setDescription(EncryptedString.of("How much bigger the phone gets in focused mode"));
        this.photoKey.setDescription(EncryptedString.of("Takes a photo with the camera app open"));
        this.clickPhoto.setDescription(EncryptedString.of("At the side with the camera open, left click takes a photo instead of attacking"));
        this.flipKey.setDescription(EncryptedString.of("Switches between the back and the front (selfie) camera"));
        this.wheelTikTok.setDescription(EncryptedString.of("At the side with TikTok open, the mouse wheel goes to the next / previous video"));
        this.declineKey.setDescription(EncryptedString.of("Declines an incoming call while you play (the open key answers it)"));
        this.showOthers.setDescription(EncryptedString.of("Draw the phone in the hand of other HookVisuals players while they use theirs"));
        this.replyKey.setDescription(EncryptedString.of("While a message pop-up shows: answer it right there, without opening the phone (also WhatsApp)"));
        this.addSettings(this.openKey, this.focusKey, this.openFocused, this.focusSize, this.replyKey, this.photoKey, this.clickPhoto, this.flipKey, this.wheelTikTok, this.declineKey, this.showOthers);
        instance = this;
        PhoneCore.host = new Host();
    }

    /** What the phone asks HookVisuals for. */
    private static final class Host implements PhoneHost {
        @Override
        public boolean active() {
            return PhoneModule.active();
        }

        @Override
        public void ensureOn() {
            if (instance != null && !instance.isEnabled()) instance.setEnabled(true);
        }

        @Override
        public float hudScale() {
            return hook.feature.HudModule.phoneScale();
        }

        @Override
        public float[] hudPos(float w, float h, int sw, int sh) {
            return hook.feature.HudModule.phonePos(w, h, sw, sh);
        }

        @Override
        public String base() {
            return hook.manager.ConfigShare.base();
        }

        @Override
        public HttpClient client() throws Exception {
            return hook.manager.ConfigShare.client();
        }

        @Override
        public boolean user(UUID id) {
            return hook.manager.HookUsers.uses(id);
        }
    }

    /** The phone's settings, shown in their own "Phone" section of the Quick Utilities settings too. */
    public static List<Setting> phoneSettings() {
        return instance == null ? List.of() : instance.getSettings();
    }

    public static boolean active() {
        return instance != null && instance.isEnabled();
    }

    /** For the HUD editor: the phone's size at the side, in screen pixels, with the editor's size applied. */
    public static float[] sideBox(int sw, int sh, float hudScale) {
        return PhoneCore.sideBox(sw, sh, hudScale);
    }

    public static float[] sideDefault(int sw, int sh, float w, float h) {
        return PhoneCore.sideDefault(sw, sh, w, h);
    }

    /** The phone is out right now (then it shows itself in the HUD editor). */
    public static boolean phoneOut() {
        return PhoneCore.phoneOut();
    }

    /** Only for the self test (-Dhookphone.selftest=folder). */
    public static void selfTest(net.minecraft.class_310 mc) {
        if (!active()) instance.setEnabled(true);
        PhoneSelfTest.tick(mc);
    }

    private void sync() {
        PhoneCore c = PhoneCore.get();
        c.openKey.code = this.openKey.getValue();
        c.focusKey.code = this.focusKey.getValue();
        c.photoKey.code = this.photoKey.getValue();
        c.flipKey.code = this.flipKey.getValue();
        c.declineKey.code = this.declineKey.getValue();
        c.replyKey.code = this.replyKey.getValue();
        for (Shared s : this.shared) s.sync();
        double here = this.focusSize.getValue(), phone = PhoneCore.focusSize();
        if (Math.abs(here - phone) > 0.001) {
            if (here == this.lastSize) {
                this.focusSize.getValue(phone); // (this overload sets the value)
                here = this.focusSize.getValue();
            }
            PhoneCore.focusSize((float) here);
        }
        this.lastSize = here;
    }

    @Override
    public void onEnable() {
        PhoneCore.switchedOn();
    }

    @Override
    public void onDisable() {
        PhoneCore.switchedOff();
    }

    /**
     * Once per game tick, also on the title screen (from MinecraftClientMixin). Not a TickEvent: that one comes twice
     * a tick in a world and never on the title screen.
     */
    public static void clientTick(net.minecraft.class_310 mc) {
        if (WELCOME_TEST && instance != null && !active()) instance.setEnabled(true);
        if (!active()) return;
        instance.sync();
        PhoneCore.get().onTick();
        if (WELCOME_TEST) PhoneSelfTest.tick(mc);
    }

    @EventListener
    public void onKey(KeyEvent e) {
        if (PhoneCore.get().onKey(e.key, e.mode)) e.cancel();
    }

    @EventListener
    public void onMouse(MouseButtonEvent e) {
        if (PhoneCore.get().onMouse(e.button, e.actions)) e.cancel();
    }

    @EventListener
    public void onScroll(MouseScrolledEvent e) {
        if (PhoneCore.get().onScroll(e.amount)) e.cancel();
    }

    @EventListener
    public void onRender2D(Render2DEvent event) {
        PhoneCore.get().onRender2D(event.context);
    }
}
