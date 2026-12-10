package hook.phone;

import hook.event.EventListener;
import hook.event.events.KeyEvent;
import hook.event.events.MouseButtonEvent;
import hook.event.events.MouseScrolledEvent;
import hook.event.events.Render2DEvent;
import hook.event.events.Render3DEvent;
import hook.event.events.TickEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BindSetting;
import hook.module.setting.BooleanSetting;
import hook.module.setting.NumberSetting;
import hook.module.setting.Setting;
import hook.utils.EncryptedString;
import java.util.List;
import net.minecraft.class_310;

/**
 * Hook Phone: a working phone in your left hand. Messages, FaceTime and friends between HookVisuals players
 * (end-to-end encrypted), camera, gallery, an App Store with a game, TikTok, calculator, notes and a world app.
 * <p>
 * Two modes: unfocused (the phone sits at the side and you keep playing: look around, fight, watch TikTok, FaceTime)
 * and focused (the phone moves to the middle, gets bigger and takes the mouse). Esc on the home screen puts it away.
 */
public final class PhoneModule extends Module {
    static PhoneModule instance;
    final BindSetting openKey = new BindSetting(EncryptedString.of("Open Key"), 79, false); // O
    final BindSetting focusKey = new BindSetting(EncryptedString.of("Focus Key"), 342, false); // Left Alt
    final BooleanSetting openFocused = new BooleanSetting(EncryptedString.of("Open Focused"), false);
    final NumberSetting focusSize = new NumberSetting(EncryptedString.of("Focused Size"), 1.0, 2.0, 1.45, 0.05);
    final BindSetting photoKey = new BindSetting(EncryptedString.of("Take Photo Key"), 257, false); // Enter
    final BooleanSetting clickPhoto = new BooleanSetting(EncryptedString.of("Left Click Takes Photo"), true);
    final BindSetting flipKey = new BindSetting(EncryptedString.of("Switch Camera Key"), 82, false); // R
    final BooleanSetting wheelTikTok = new BooleanSetting(EncryptedString.of("Scroll TikTok Unfocused"), true);
    final BindSetting declineKey = new BindSetting(EncryptedString.of("Decline Call Key"), 78, false); // N
    final BooleanSetting showOthers = new BooleanSetting(EncryptedString.of("Show Others' Phones"), true);
    final BindSetting replyKey = new BindSetting(EncryptedString.of("Quick Reply Key"), 257, false); // Enter

    public PhoneModule() {
        super(EncryptedString.of("Phone"), EncryptedString.of("A real phone in your hand: messages, FaceTime and friends with other HookVisuals players (end-to-end encrypted), camera, gallery, App Store and more. Press the key to take it out."), -1, Category.MISC);
        this.openKey.setDescription(EncryptedString.of("Takes the phone out. While it is out: switches between focused and side mode"));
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
    }

    /** The phone's settings, shown in their own "Phone" section of the Quick Utilities settings too. */
    public static List<Setting> phoneSettings() {
        return instance == null ? List.of() : instance.getSettings();
    }

    public static boolean active() {
        return instance != null && instance.isEnabled();
    }

    static void ensureOn() {
        if (instance != null && !instance.isEnabled()) instance.setEnabled(true);
        PhoneNet.start();
    }

    static boolean showOthers() {
        return instance != null && instance.showOthers.getValue();
    }

    static boolean isKey(BindSetting b, int code) {
        return b != null && b.getValue() > 0 && b.getValue() == code;
    }

    static boolean isOpenKey(int code) {
        return instance != null && isKey(instance.openKey, code);
    }

    /** For the HUD editor: the phone's size at the side, in screen pixels, with the editor's size applied. */
    public static float[] sideBox(int sw, int sh, float hudScale) {
        float p = PhoneScreen.sideScale(sw, sh, hudScale);
        return new float[]{PhoneScreen.BODY_W * p, PhoneScreen.BODY_H * p};
    }

    public static float[] sideDefault(int sw, int sh, float w, float h) {
        return PhoneScreen.sideDefault(sw, sh, w, h);
    }

    /** The phone is out right now (then it shows itself in the HUD editor). */
    public static boolean phoneOut() {
        return PhoneScreen.current != null;
    }

    static float focusScale() {
        return instance == null ? 1.45f : (float) instance.focusSize.getValue();
    }

    @Override
    public void onEnable() {
        PhoneNet.start();
        PhoneNet.wake();
    }

    @Override
    public void onDisable() {
        PhoneScreen.forceAway();
    }

    @EventListener
    public void onTick(TickEvent event) {
        PhoneNet.start();
        PhoneSounds.tick();
        // closed video apps give their screen pictures back
        PhoneTikTok.tidy();
        PhoneYouTube.tidy();
        PhoneWhatsApp.tidy();
        PhoneNetflix.tidy();
        PhoneWhatsApp.keepAlive();
        if (PhoneApps.installed("maps")) PhoneMaps.tick();
        // a WhatsApp call comes in while the phone is out: WhatsApp opens, its answer button is right there
        PhoneScreen ps = PhoneScreen.current;
        if (PhoneWhatsApp.callFrom != null && PhoneWhatsApp.callLaunch && ps != null) {
            PhoneWhatsApp.callLaunch = false;
            if (!(ps.app instanceof PhoneApps.WhatsApp)) ps.launch(PhoneApps.create("whatsapp"), PhoneGfx.W / 2f, 20);
        }
        // left the world: the phone goes back in the pocket
        if (class_310.method_1551().field_1687 == null && PhoneScreen.current != null) PhoneScreen.forceAway();
        releaseHeld();
        PhoneScreen.tickClose();
    }

    /** The focus key was let go: the mouse goes back to the game (checked every tick). */
    static void releaseHeld() {
        PhoneScreen s = PhoneScreen.current;
        PhoneModule m = instance;
        if (s == null || m == null || !s.held || !s.focused) return;
        int key = m.focusKey.getValue();
        boolean down;
        try {
            long w = class_310.method_1551().method_22683().method_4490();
            down = key >= 0 && (key < 8 ? org.lwjgl.glfw.GLFW.glfwGetMouseButton(w, key) == 1 : org.lwjgl.glfw.GLFW.glfwGetKey(w, key) == 1);
        } catch (Throwable t) {
            down = false;
        }
        if (!down) s.setFocused(false);
    }

    /** Keys while playing (no screen open). In focused mode the phone screen gets the keys itself. */
    @EventListener
    public void onKey(KeyEvent e) {
        if (e.mode != 1) return;
        class_310 mc = class_310.method_1551();
        if (mc.field_1724 == null || mc.field_1755 != null) return;
        int code = e.key;
        PhoneScreen s = PhoneScreen.current;
        if (isKey(this.openKey, code)) {
            boolean ringing = PhoneCall.state == PhoneCall.State.INCOMING;
            if (ringing) PhoneCall.accept();
            PhoneApps.CallUi.minimized = false;
            if (s == null) PhoneScreen.takeOut(this.openFocused.getValue());
            else if (!ringing) s.setFocused(true);
            e.cancel();
            return;
        }
        if (s != null && isKey(this.focusKey, code)) {
            s.setFocused(true, true); // only while it is held: the phone stays where it is, the mouse uses it
            e.cancel();
            return;
        }
        if (isKey(this.declineKey, code) && PhoneCall.state == PhoneCall.State.INCOMING) {
            PhoneCall.decline();
            e.cancel();
            return;
        }
        // quick reply: the pop-up that shows right now gets a text box (in game), or the phone's own pop-up does
        if (isKey(this.replyKey, code) && PhoneCall.state != PhoneCall.State.INCOMING) {
            PhoneNet.Banner b = s == null || s.isLand() ? PhoneHud.shown() : s.bannerShowing();
            if (b != null && b.replyable()) {
                if (s == null || s.isLand()) PhoneReply.Box.open(b);
                else {
                    s.setFocused(true);
                    s.startReply();
                }
                e.cancel();
                return;
            }
        }
        if (s == null || s.focused) return;
        // video keys (Settings > Keybinds): play / pause, skip, next, mute, sideways
        String media = PhoneKeys.actionFor(code);
        if (media != null && PhoneKeys.run(s, media)) {
            e.cancel();
            return;
        }
        if (code == 256 && s.onHome()) { // Esc on the home screen puts the phone away
            s.close();
            e.cancel();
            return;
        }
        if (s.app instanceof PhoneApps.Camera cam) {
            if (isKey(this.photoKey, code)) {
                cam.shoot(s);
                e.cancel();
            } else if (isKey(this.flipKey, code)) {
                cam.flip();
                e.cancel();
            }
        }
    }

    @EventListener
    public void onMouse(MouseButtonEvent e) {
        class_310 mc = class_310.method_1551();
        PhoneScreen s = PhoneScreen.current;
        if (s == null || s.focused || mc.field_1755 != null || mc.field_1724 == null) return;
        if (e.button == 0 && this.clickPhoto.getValue() && s.app instanceof PhoneApps.Camera cam) {
            if (e.actions == 1) cam.shoot(s);
            e.cancel(); // no attack while the camera takes the click
        }
    }

    @EventListener
    public void onScroll(MouseScrolledEvent e) {
        class_310 mc = class_310.method_1551();
        PhoneScreen s = PhoneScreen.current;
        if (s == null || s.focused || mc.field_1755 != null || mc.field_1724 == null) return;
        if (this.wheelTikTok.getValue() && s.app instanceof PhoneApps.TikTok && e.amount != 0) {
            PhoneTikTok.flick(e.amount < 0);
            e.cancel();
        } else if (s.app instanceof PhoneApps.YouTube && e.amount != 0) {
            PhoneYouTube.wheel(PhoneYouTube.cw() / 2.0, PhoneYouTube.ch() / 2.0, -e.amount * 140); // side mode: the wheel scrolls YouTube
            e.cancel();
        } else if (s.app instanceof PhoneApps.Camera cam && e.amount != 0) {
            cam.scroll(s, (float) e.amount); // the wheel zooms the camera in and out (0.5x - 10x)
            e.cancel();
        }
    }

    @EventListener
    public void onRender3D(Render3DEvent e) {
        PhoneScreen s = PhoneScreen.current;
        if (s != null && s.app instanceof PhoneApps.Camera cam) {
            cam.captureWorldIfAsked();
            if (!s.focused) cam.updatePreview();
        }
    }

    @EventListener
    public void onRender2D(Render2DEvent event) {
        if (!(class_310.method_1551().field_1755 instanceof PhoneScreen)) {
            PhoneCall.renderTick();
            PhoneScreen.renderSide(event.context);
            PhoneHud.render(event.context);
        }
    }
}
