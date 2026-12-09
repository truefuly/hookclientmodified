package hook.phone;

import hook.event.EventListener;
import hook.event.events.Render2DEvent;
import hook.event.events.TickEvent;
import hook.module.Category;
import hook.module.Module;
import hook.module.setting.BindSetting;
import hook.module.setting.BooleanSetting;
import hook.utils.EncryptedString;
import net.minecraft.class_310;
import net.minecraft.class_3675;

/**
 * Hook Phone: a working phone in your left hand. Messages, FaceTime and friends between HookVisuals players
 * (end-to-end encrypted), camera, gallery, an App Store with a game, TikTok, calculator, notes and a world app.
 */
public final class PhoneModule extends Module {
    static PhoneModule instance;
    final BindSetting openKey = new BindSetting(EncryptedString.of("Open Key"), 79, false); // O
    final BindSetting declineKey = new BindSetting(EncryptedString.of("Decline Call Key"), 78, false); // N
    final BooleanSetting showOthers = new BooleanSetting(EncryptedString.of("Show Others' Phones"), true);
    private boolean wasDown, declineWasDown;

    public PhoneModule() {
        super(EncryptedString.of("Phone"), EncryptedString.of("A real phone in your hand: messages, FaceTime and friends with other HookVisuals players (end-to-end encrypted), camera, gallery, App Store and more. Press the key to take it out."), -1, Category.MISC);
        this.openKey.setDescription(EncryptedString.of("Takes the phone out (and puts it away again)"));
        this.showOthers.setDescription(EncryptedString.of("Draw the phone in the hand of other HookVisuals players while they use theirs"));
        this.declineKey.setDescription(EncryptedString.of("Declines an incoming call while you play (the open key answers it)"));
        this.addSettings(this.openKey, this.declineKey, this.showOthers);
        instance = this;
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

    static boolean isOpenKey(int code) {
        return instance != null && instance.openKey.getValue() == code;
    }

    @Override
    public void onEnable() {
        PhoneNet.start();
        PhoneNet.wake();
    }

    @EventListener
    public void onTick(TickEvent event) {
        PhoneNet.start();
        PhoneSounds.tick();
        class_310 mc = class_310.method_1551();
        int key = this.openKey.getValue();
        boolean down = false;
        if (key > 0) {
            try {
                down = class_3675.method_15987(mc.method_22683(), key);
            } catch (Throwable ignored) {
            }
        }
        if (down && !this.wasDown && mc.field_1724 != null && mc.field_1755 == null) {
            // with a call ringing, the phone key answers it and opens the phone on the call
            if (PhoneCall.state == PhoneCall.State.INCOMING) PhoneCall.accept();
            PhoneApps.CallUi.minimized = false;
            mc.method_1507(new PhoneScreen());
        }
        this.wasDown = down;
        int dk = this.declineKey.getValue();
        boolean dDown = false;
        if (dk > 0) {
            try {
                dDown = class_3675.method_15987(mc.method_22683(), dk);
            } catch (Throwable ignored) {
            }
        }
        if (dDown && !this.declineWasDown && mc.field_1755 == null && PhoneCall.state == PhoneCall.State.INCOMING) PhoneCall.decline();
        this.declineWasDown = dDown;
    }

    @EventListener
    public void onRender2D(Render2DEvent event) {
        if (!(class_310.method_1551().field_1755 instanceof PhoneScreen)) {
            PhoneCall.renderTick();
            PhoneHud.render(event.context);
        }
    }
}
