package hook.phone;

import net.minecraft.class_310;

/** Test scenario for -Dhook.carttest.only=phone (drives the phone, prints state, the test script takes screenshots). */
public final class PhoneTest {
    private PhoneTest() {
    }

    private static PhoneScreen screen() {
        return PhoneScreen.current;
    }

    private static String buddy() {
        for (PhoneNet.Friend f : PhoneNet.friends) if (f.name().equals("PhoneBuddy")) return f.uuid();
        return null;
    }

    private static void state(String tag) {
        String b = buddy();
        System.out.println("CARTTEST PHONE " + tag + " status=" + PhoneNet.status + " friends=" + PhoneNet.friends.size() + " incoming=" + PhoneNet.incoming.size()
            + " chat=" + (b == null ? -1 : PhoneData.get().chat(b).size()) + " call=" + PhoneCall.state + " frame=" + (PhoneCall.remoteFrame != null) + " peerLevel=" + PhoneCall.peerLevel
            + " held=" + PhoneNet.heldBy.size() + " app=" + (screen() == null || screen().app == null ? "-" : screen().app.getClass().getSimpleName()));
        if (b != null) for (PhoneData.Msg m : PhoneData.get().chat(b)) System.out.println("CARTTEST PHONE   msg mine=" + m.mine + " kind=" + m.kind + " state=" + m.state + " text=" + m.text);
    }

    public static void tick(class_310 mc, int clock) {
        PhoneScreen s = screen();
        if (clock == 60) {
            PhoneModule.ensureOn();
            PhoneData.get().settings.installed.clear();
            mc.method_1507(new PhoneScreen());
        }
        if (clock == 100) state("home");
        if (clock == 200) {
            state("before-accept");
            for (PhoneNet.Request r : PhoneNet.incoming) PhoneNet.respond(r.uuid(), true);
        }
        if (clock == 260 && s != null) s.launch(PhoneApps.create("contacts"), 90, 100);
        if (clock == 300) state("contacts");
        if (clock == 320 && s != null && buddy() != null) {
            PhoneApps.Messages m = new PhoneApps.Messages();
            m.chat = buddy();
            s.launch(m, 90, 100);
        }
        if (clock == 340 && buddy() != null) PhoneNet.sendText(buddy(), "Hello from the Hook Phone test!");
        if (clock == 420) state("chat");
        if (clock == 440 && s != null) s.launch(PhoneApps.create("settings"), 90, 100);
        if (clock == 478 && s != null && s.app instanceof PhoneApps.Settings st) st.page = "display";
        if (clock == 500 && s != null) s.launch(PhoneApps.create("appstore"), 90, 100);
        if (clock == 520) PhoneData.get().settings.installed.addAll(java.util.List.of("beeline", "tiktok", "calc", "notes", "world"));
        if (clock == 560 && s != null) s.launch(PhoneApps.create("beeline"), 90, 100);
        if (clock >= 562 && clock < 640 && clock % 9 == 0 && s != null && s.app != null) s.app.key(s, 32);
        if (clock == 660 && s != null) s.launch(PhoneApps.create("camera"), 90, 100);
        if (clock == 672 && s != null && s.app instanceof PhoneApps.Camera c) c.zoom = 3f;
        if (clock == 700 && s != null && s.app instanceof PhoneApps.Camera c) c.shoot(s);
        if (clock == 740 && s != null) s.launch(PhoneApps.create("gallery"), 90, 100);
        if (clock == 780 && s != null) s.launch(PhoneApps.create("world"), 90, 100);
        if (clock == 820 && s != null) {
            s.closeApp();
            state("home2");
        }
        if (clock == 860 && buddy() != null) PhoneApps.startCall(s, buddy(), true);
        if (clock == 980) state("call");
        if (clock == 1000) PhoneCall.hangUp();
        if (clock == 1040 && s != null) {
            s.launch(PhoneApps.create("calc"), 90, 100);
            mc.field_1690.method_31043(net.minecraft.class_5498.field_26666);
        }
        if (clock == 1050 && s != null && s.app != null) for (char ch : "12+7=".toCharArray()) s.app.chr(s, ch);
        if (clock == 1100) {
            mc.field_1690.method_31043(net.minecraft.class_5498.field_26664);
            if (s != null) s.close();
        }
        if (clock == 1110) {
            // looks only: a ringing call while playing (no network)
            PhoneCall.peer = "069a79f444e94726a5befca90e38aaf5";
            PhoneCall.video = false;
            PhoneCall.stateAt = System.currentTimeMillis();
            PhoneCall.state = PhoneCall.State.INCOMING;
        }
        if (clock == 1150) PhoneCall.state = PhoneCall.State.IDLE;
        if (clock == 1130 && buddy() != null) PhoneNet.sendText(buddy(), "Banner test");
        if (clock == 1230) state("end");
        if (clock == 1250) mc.method_1507(new PhoneScreen());
        if (clock == 1270 && s != null) s.launch(PhoneApps.create("tiktok"), 90, 100);
        if (clock == 1400) PhoneTikTok.touch("touchStart", 101, 581);
        if (clock == 1401) PhoneTikTok.touch("touchEnd", 101, 581);
        if (clock == 1420) PhoneTikTok.evalForTest("(()=>{const b=[...document.querySelectorAll('[aria-label],button,div[role=button]')].find(e=>/close|schlie/i.test(e.getAttribute('aria-label')||''));if(b)b.click();return !!b})()");
        if (clock == 1462 || clock == 1528) PhoneTikTok.evalForTest("(()=>{const v=[...document.querySelectorAll('video')].find(v=>{const r=v.getBoundingClientRect();return r.top>-50&&r.top<200&&r.height>100});return (v?v.currentSrc.slice(-40):'none')+' y='+Math.round(scrollY)})()");
        if (clock == 1460) System.out.println("CARTTEST PHONE tiktok ready=" + PhoneTikTok.ready + " problem=" + PhoneTikTok.problem + " status=" + PhoneTikTok.status);
        if (clock == 1480 && s != null && s.app != null) { s.app.scroll(s, -1f); s.app.scroll(s, -1f); s.app.scroll(s, -1f); } // three notches at once = one video
        if (clock == 1540 && s != null) s.setFocused(false);
        if (clock == 1570) PhoneTikTok.flick(true);
        if (clock == 1615 && s != null) s.closeApp();
        if (clock == 1638) System.out.println("CARTTEST PHONE tiktok after close ready=" + PhoneTikTok.ready);
        if (clock == 1640 && s != null) s.launch(PhoneApps.create("camera"), 90, 100);
        if (clock == 1665) System.out.println("CARTTEST PHONE photos before=" + PhoneMedia.photos().size() + " focused=" + (s != null && s.focused));
        if (clock == 1666 && s != null && s.app instanceof PhoneApps.Camera c) c.shoot(s);
        if (clock == 1690) System.out.println("CARTTEST PHONE photos after=" + PhoneMedia.photos().size());
        if (clock == 1692 && s != null) s.setFocused(true);
    }
}
