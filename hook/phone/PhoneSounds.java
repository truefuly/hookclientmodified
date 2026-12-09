package hook.phone;

import net.minecraft.class_1109;
import net.minecraft.class_310;
import net.minecraft.class_3414;
import net.minecraft.class_3417;

/** Phone sounds, made from vanilla note block sounds (so they fit the game and follow its volume sliders). */
final class PhoneSounds {
    private static volatile boolean ringing, ringback;
    private static int ringTick;

    private PhoneSounds() {
    }

    private static boolean on() {
        return PhoneData.get().settings.sounds;
    }

    private static void play(class_3414 s, float pitch, float vol) {
        try {
            class_310 mc = class_310.method_1551();
            float v = vol * PhoneData.get().settings.volume;
            if (v <= 0.001f) return;
            mc.execute(() -> mc.method_1483().method_4873(class_1109.method_4757(s, pitch, v)));
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings("unchecked")
    private static class_3414 note(Object ref) {
        return (class_3414) ((net.minecraft.class_6880<class_3414>) ref).comp_349();
    }

    static void tap() {
        if (on()) play(note(class_3417.field_15015), 1.9f, 0.12f);
    }

    static void message() {
        if (!on()) return;
        play(note(class_3417.field_14725), 1.5f, 0.5f);
        secondNoteAt = System.currentTimeMillis() + 110L;
    }

    private static volatile long secondNoteAt;

    static void shutter() {
        if (on()) play(note(class_3417.field_18311), 1.6f, 0.4f);
    }

    static void ring() {
        ringing = true;
        ringback = false;
        ringTick = 0;
    }

    static void ringback() {
        ringback = true;
        ringing = false;
        ringTick = 0;
    }

    static void stopRing() {
        ringing = false;
        ringback = false;
    }

    static void hangup() {
        stopRing();
        if (on()) play(note(class_3417.field_14793), 0.7f, 0.35f);
    }

    /** Called every client tick. */
    static void tick() {
        long due = secondNoteAt;
        if (due > 0 && System.currentTimeMillis() >= due) {
            secondNoteAt = 0;
            play(note(class_3417.field_14725), 2.0f, 0.5f);
        }
        if (!ringing && !ringback) return;
        if (!PhoneCall.busy() || PhoneCall.state == PhoneCall.State.LIVE) {
            stopRing();
            return;
        }
        int t = ringTick++ % (ringing ? 40 : 60);
        if (ringing && !PhoneData.get().settings.dnd) {
            float[] tune = {1.06f, 1.34f, 1.59f, 1.34f, 2.0f};
            if (t < 10 && t % 2 == 0) play(note(class_3417.field_14776), tune[t / 2], 0.7f);
        } else if (ringback) {
            if (t == 0 || t == 8) play(note(class_3417.field_15114), 0.84f, 0.25f);
        }
    }
}
