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

    private static java.util.Random fuzz;
    private static int fuzzErrors;
    private static final String[] APPS = {"messages", "contacts", "settings", "appstore", "beeline", "calc", "notes", "world", "camera", "gallery", "facetime", "tiktok"};

    private static void fuzzStep(PhoneScreen s, java.util.Random r, int clock) {
        PhoneApps.App a = s.app;
        float x = r.nextFloat() * PhoneGfx.W, y = r.nextFloat() * PhoneGfx.H;
        switch (r.nextInt(16)) {
            case 0 -> { if (r.nextInt(4) == 0) s.setFocused(!s.focused); }
            case 1 -> { if (r.nextInt(3) == 0) s.launch(PhoneApps.create(APPS[r.nextInt(APPS.length)]), x, y); }
            case 2 -> { if (r.nextInt(3) == 0) s.closeApp(); }
            case 3 -> { if (a != null) a.press(s, x, y); }
            case 4 -> { if (a != null) a.drag(s, r.nextFloat() * 40 - 20, r.nextFloat() * 40 - 20); }
            case 5 -> { if (a != null) a.release(s); }
            case 6 -> { if (a != null) a.scroll(s, r.nextBoolean() ? 1f : -1f); }
            case 7 -> { if (a != null) a.key(s, new int[]{32, 257, 259, 262, 263, 264, 265, 82, 65}[r.nextInt(9)]); }
            case 8 -> { if (a != null) a.chr(s, "ab1+=-*/ .9".charAt(r.nextInt(11))); }
            case 9 -> s.volume(r.nextBoolean() ? 0.1f : -0.1f);
            case 10 -> { if (a instanceof PhoneApps.Camera c && r.nextInt(3) == 0) c.shoot(s); }
            case 11 -> { if (a != null && r.nextInt(3) == 0) s.homeButton(); }
            default -> s.tapRandomForTest(r);
        }
    }

    /** -Dhook.mapsTest: App Store, Maps with waypoints, a shared waypoint in a chat, Netflix and the Christmas theme. */
    private static void maps(class_310 mc, int clock, PhoneScreen s) {
        String fake = "069a79f4-44e9-4726-a5be-fca90e38aaf5";
        if (clock == 60) {
            PhoneModule.ensureOn();
            PhoneData.get().settings.installed.clear();
            PhoneData.get().settings.installed.add("world");
            mc.method_1507(new PhoneScreen());
        }
        if (clock == 100 && s != null) s.launch(PhoneApps.create("appstore"), 90, 100);
        if (clock == 150 && s != null && s.app instanceof PhoneApps.AppStore st) st.page = PhoneApps.info("maps");
        if (clock == 180 && s != null) {
            PhoneData.get().settings.installed.addAll(java.util.List.of("maps", "netflix"));
            s.launch(PhoneApps.create("maps"), 90, 100);
        }
        if (clock == 300) {
            String k = PhoneMaps.currentKey(), d = PhoneMaps.currentDim();
            var pl = mc.field_1724;
            int x = pl == null ? 0 : pl.method_31477(), z = pl == null ? 0 : pl.method_31479();
            PhoneMaps.add("Home base", k, PhoneMaps.currentName(), d, x + 20, 70, z - 15, PhoneMaps.COLORS[0]);
            PhoneMaps.add("Spawner under the old village", k, PhoneMaps.currentName(), d, x - 40, 40, z + 30, PhoneMaps.COLORS[3]);
            PhoneMaps.add("Shop", k, PhoneMaps.currentName(), d, x + 5, 64, z + 45, PhoneMaps.COLORS[5]);
            System.out.println("CARTTEST PHONE maps key=" + k + " dim=" + d + " wps=" + PhoneMaps.waypoints().size() + " " + PhoneMaps.debug());
        }
        if (clock == 340 && s != null && s.app instanceof PhoneApps.Maps m) m.mode = 1;
        if (clock == 370 && s != null && s.app instanceof PhoneApps.Maps m) m.edit(s, PhoneMaps.waypoints().get(1));
        if (clock == 400) {
            PhoneData.Msg m = new PhoneData.Msg();
            m.id = "t1";
            m.kind = "waypoint";
            m.text = "Waypoint: Diamond cave";
            m.wp = PhoneMaps.toJson(PhoneMaps.add("tmp", "mp_play.example.net", "Example", "minecraft:overworld", 120, 12, -340, PhoneMaps.COLORS[2])).toString();
            PhoneMaps.remove(PhoneMaps.waypoints().get(PhoneMaps.waypoints().size() - 1));
            m.wp = m.wp.replace("\"tmp\"", "\"Diamond cave\"");
            m.at = System.currentTimeMillis();
            PhoneData.get().add(fake, m);
            PhoneData.Msg mine = new PhoneData.Msg();
            mine.id = "t2";
            mine.mine = true;
            mine.kind = "waypoint";
            mine.text = "Waypoint: Home base";
            mine.wp = PhoneMaps.toJson(PhoneMaps.waypoints().get(0)).toString();
            mine.at = System.currentTimeMillis();
            mine.state = 1;
            PhoneData.get().add(fake, mine);
            PhoneApps.Messages c = new PhoneApps.Messages();
            c.chat = fake;
            if (s != null) s.launch(c, 90, 100);
        }
        if (clock == 470 && s != null) s.launch(PhoneApps.create("netflix"), 90, 100);
        if (clock == 700) System.out.println("CARTTEST PHONE netflix ready=" + PhoneNetflix.ready + " problem=" + PhoneNetflix.problem + " land=" + (s != null && s.landT > 0.5f));
        if (clock == 702) PhoneNetflix.evalForTest("location.href.slice(0,60)+' w='+innerWidth+' dpr='+devicePixelRatio+' | '+document.title");
        if (clock == 760 && s != null) s.close();
        if (clock == 780) {
            hook.module.modules.client.Hook.theme.setModeIndex(hook.feature.UiPalette.Christmas.ordinal());
            mc.method_1507(new hook.feature.HookClickGuiScreen());
        }
        if (clock == 800 && mc.field_1755 instanceof hook.feature.HookClickGuiScreen gui) gui.testPage(hook.Hook.INSTANCE.getModuleManager().getModuleByClass(hook.module.modules.client.Hook.class));
        if (clock == 880) {
            PhoneData.get().settings.installed.addAll(java.util.List.of("calc", "notes", "beeline"));
            mc.method_1507(new PhoneScreen());
        }
        String[] tour = {"settings", "contacts", "notes", "calc", "world", "gallery"};
        for (int i = 0; i < tour.length; i++) if (clock == 930 + i * 40 && s != null) s.launch(PhoneApps.create(tour[i]), 90, 100);
        if (clock == 931 + 6 * 40 && s != null) s.closeApp();
    }

    private static com.google.gson.JsonObject chessMsg(String a, String id, boolean senderWhite, String... moves) {
        com.google.gson.JsonObject p = new com.google.gson.JsonObject();
        p.addProperty("k", "chess");
        p.addProperty("a", a);
        p.addProperty("g", id);
        p.addProperty("w", senderWhite);
        com.google.gson.JsonArray m = new com.google.gson.JsonArray();
        for (String x : moves) m.add(x);
        p.add("m", m);
        return p;
    }

    private static void chess(class_310 mc, int clock, PhoneScreen s) {
        String steve = "069a79f4-44e9-4726-a5be-fca90e38aaf5", alex = "853c80ef-3c37-49fd-aa49-938b674adae6";
        if (clock == 60) {
            PhoneModule.ensureOn();
            PhoneData d = PhoneData.get();
            d.settings.installed.clear();
            for (PhoneApps.Info i : PhoneApps.APPS) if (i.store() && !i.id().equals("chess")) d.settings.installed.add(i.id());
            try {
                // a damaged file on disk must be thrown away and downloaded again
                java.nio.file.Path bad = PhoneData.dir().resolve("apps").resolve("calc").resolve("icon.png");
                java.nio.file.Files.createDirectories(bad.getParent());
                java.nio.file.Files.writeString(bad, "not a picture");
            } catch (Exception ignored) {
            }
            PhoneInstall.install("chess");
            d.names.put(steve, "Steve");
            d.names.put(alex, "Alex");
            PhoneApps.Home.page = 0;
            mc.method_1507(new PhoneScreen());
        }
        if (clock == 100) {
            System.out.println("CARTTEST PHONE install chess=" + PhoneInstall.progress("chess") + " complete=" + PhoneInstall.complete("chess") + " calcRepaired=" + PhoneInstall.complete("calc") + " tiktok=" + PhoneInstall.complete("tiktok"));
            if (Float.valueOf(2f).equals(PhoneInstall.progress("chess"))) PhoneData.get().settings.installed.add("chess");
        }
        if (clock == 110) PhoneApps.Home.page = 1;
        if (clock == 150) {
            PhoneApps.Home.page = 0;
            PhoneChess.receive(steve, chessMsg("invite", "tsteve000001", true));
            PhoneChess.receive(alex, chessMsg("invite", "talex0000001", false));
            PhoneChess.Game ga = PhoneChess.game("talex0000001");
            PhoneChess.accept(ga);
            for (String u : new String[]{"e2e4", "c7c5", "g1f3", "d7d6", "d2d4"}) {
                if (ga.myTurn()) PhoneChess.move(ga, ga.pos().find(u));
                else {
                    java.util.List<String> all = new java.util.ArrayList<>(ga.moves);
                    all.add(u);
                    PhoneChess.receive(alex, chessMsg("move", "talex0000001", false, all.toArray(new String[0])));
                }
            }
            PhoneChess.Game done = PhoneChess.practice(true);
            PhoneChess.resign(done);
            if (s != null) s.launch(PhoneApps.create("chess"), 90, 100);
            System.out.println("CARTTEST PHONE chess games=" + PhoneChess.games().size() + " waiting=" + PhoneChess.waiting() + " alex=" + ga.moves + " state=" + ga.state);
        }
        if (clock == 220 && s != null && s.app instanceof PhoneChess.ChessApp c) {
            PhoneChess.Game g = PhoneChess.practice(true);
            c.show(g);
            PhoneChess.move(g, g.pos().find("e2e4"));
        }
        if (clock == 260 && s != null && s.app instanceof PhoneChess.ChessApp c && c.open != null) {
            PhoneChess.Game g = c.open;
            if (g.myTurn()) PhoneChess.move(g, g.pos().find("g1f3"));
        }
        if (clock == 290 && s != null && s.app instanceof PhoneChess.ChessApp c && c.open != null) {
            c.sel = 5; // f1 bishop: shows where it may go
            System.out.println("CARTTEST PHONE chess practice moves=" + c.open.moves);
        }
        if (clock == 330 && s != null && s.app instanceof PhoneChess.ChessApp c) c.show(PhoneChess.game("talex0000001"));
        if (clock == 370 && s != null && s.app instanceof PhoneChess.ChessApp c) c.show(PhoneChess.game("tsteve000001"));
        if (clock == 410 && s != null) {
            PhoneApps.Messages m = new PhoneApps.Messages();
            m.chat = steve;
            s.launch(m, 90, 100);
        }
        if (clock == 460 && s != null) s.launch(PhoneApps.create("netflix"), 90, 100);
        if (clock == 600 || clock == 800) System.out.println("CARTTEST PHONE nf tex=" + (PhoneNetflix.texture() == null ? "null" : PhoneNetflix.texture().w() + "x" + PhoneNetflix.texture().h()) + " status=" + PhoneNetflix.status);
        if (clock == 820) System.out.println("CARTTEST PHONE netflix ready=" + PhoneNetflix.ready + " land=" + PhoneNetflix.land + " landT=" + (s == null ? -1 : s.landT) + " problem=" + PhoneNetflix.problem);
        if (clock == 830) PhoneNetflix.evalForTest("location.href.slice(0,50)+' w='+innerWidth+'x'+innerHeight+' dpr='+devicePixelRatio");
        if (clock == 880 && s != null) s.homeButton();
        if (clock == 900) System.out.println("CARTTEST PHONE after close app=" + (s == null ? "none" : String.valueOf(s.app)));
    }

    private static PhoneData.Msg gmsg(String from, String text, long at) {
        PhoneData.Msg m = new PhoneData.Msg();
        m.id = Long.toHexString(at) + text.length();
        m.mid = m.id;
        m.mine = from == null;
        m.from = from;
        m.text = text;
        m.at = at;
        m.state = 1;
        return m;
    }

    /** -Dhook.groupTest: group chats, voice messages, reactions, quick reply (phone and in game), new icons. */
    private static void groups(class_310 mc, int clock, PhoneScreen s) {
        String steve = "069a79f4-44e9-4726-a5be-fca90e38aaf5", alex = "853c80ef-3c37-49fd-aa49-938b674adae6", kai = "61699b2e-d327-4a01-9f1e-0ea8c3f06bc6";
        String chat = "g:testgroup0001";
        if (clock >= 60 && clock % 20 == 0) {
            PhoneNet.meUuid = "00000000-0000-0000-0000-000000000001";
            PhoneNet.meName = "LoaderTest";
            PhoneNet.friends = java.util.List.of(new PhoneNet.Friend(steve, "Steve", new byte[0], 0, true, false, false), new PhoneNet.Friend(alex, "Alex", new byte[0], 0, false, false, false));
        }
        if (clock == 60) {
            PhoneModule.ensureOn();
            PhoneData d = PhoneData.get();
            d.settings.installed.clear();
            for (PhoneApps.Info i : PhoneApps.APPS) if (i.store()) d.settings.installed.add(i.id());
            d.names.put(steve, "Steve");
            d.names.put(alex, "Alex");
            d.names.put(kai, "Kai");
            d.settings.volume = 0f; // silent test (voice playback does not go through the game sound)
            d.settings.font = Integer.getInteger("hook.phoneFont", 0);
            PhoneData.Group gr = new PhoneData.Group();
            gr.id = "testgroup0001";
            gr.name = "Base builders";
            gr.owner = steve;
            gr.members.addAll(java.util.List.of(PhoneNet.meUuid, steve, alex, kai));
            gr.at = System.currentTimeMillis();
            d.groups.put(gr.id, gr);
            long t = System.currentTimeMillis() - 600_000L;
            PhoneData.Msg n = gmsg(null, "Steve created the group", t);
            n.mine = false;
            n.kind = "notice";
            d.add(chat, n);
            d.add(chat, gmsg(steve, "Who is online tonight? I want to finish the wall", t + 1000));
            PhoneData.Msg a1 = gmsg(alex, "Me! Bring the stone bricks", t + 5000);
            a1.reacts = new java.util.LinkedHashMap<>(java.util.Map.of("me", "like", steve, "like"));
            d.add(chat, a1);
            d.add(chat, gmsg(alex, "and some lanterns too", t + 7000));
            PhoneData.Msg m1 = gmsg(null, "On my way, 5 minutes", t + 60_000);
            m1.reacts = new java.util.LinkedHashMap<>(java.util.Map.of(steve, "heart", alex, "fire", kai, "heart"));
            d.add(chat, m1);
            byte[] ul = new byte[8000 * 6];
            for (int i = 0; i < ul.length; i++) {
                double env = Math.abs(Math.sin(i / 8000.0 * 2.3)) * (0.3 + 0.7 * Math.abs(Math.sin(i / 1300.0)));
                ul[i] = PhoneCall.MuLaw.encode((short) (Math.sin(i * 0.19) * 12000 * env));
            }
            PhoneData.Msg v = gmsg(kai, "", t + 90_000);
            v.kind = "voice";
            v.voice = PhoneVoice.save(ul);
            v.secs = 6;
            d.add(chat, v);
            PhoneData.Msg v2 = gmsg(null, "", t + 120_000);
            v2.kind = "voice";
            v2.voice = PhoneVoice.save(ul);
            v2.secs = 6;
            v2.reacts = new java.util.LinkedHashMap<>(java.util.Map.of(alex, "haha"));
            d.add(chat, v2);
            d.add(steve, gmsg(steve, "Did you see the new phone icons?", t + 30_000));
            PhoneApps.Home.page = 0;
            mc.method_1507(new PhoneScreen());
        }
        if (clock == 150 || clock == 600) { java.nio.file.Path ad = PhoneData.dir().resolve("apps"); System.out.println("CARTTEST PHONE icons tiktokOld=" + java.nio.file.Files.exists(ad.resolve("tiktok/icon.png")) + " tiktokNew=" + java.nio.file.Files.exists(ad.resolve("tiktok/icon_v2.png")) + " chessOld=" + java.nio.file.Files.exists(ad.resolve("chess/icon.png")) + " completeAll=" + PhoneInstall.complete("tiktok") + PhoneInstall.complete("chess") + PhoneInstall.complete("calc")); }
        if (clock == 100) System.out.println("CARTTEST PHONE group voices=" + PhoneData.get().chat(chat).size() + " grp=" + (PhoneData.get().group(chat) != null));
        if (clock == 120 && s != null) s.launch(PhoneApps.create("messages"), 90, 100);
        if (clock == 160 && s != null && s.app instanceof PhoneApps.Messages m) m.openChat(s, chat);
        if (clock == 200 && s != null && s.app instanceof PhoneApps.Messages m) {
            java.util.List<PhoneData.Msg> c = PhoneData.get().chat(chat);
            m.reactFor = c.get(c.size() - 4);
        }
        if (clock == 240 && s != null && s.app instanceof PhoneApps.Messages m) {
            m.reactFor = null;
            java.util.List<PhoneData.Msg> c = PhoneData.get().chat(chat);
            PhoneVoice.toggle(c.get(c.size() - 2).voice);
        }
        if (clock == 280 && s != null && s.app instanceof PhoneApps.Messages m) {
            PhoneVoice.stopPlay();
            m.info = true;
        }
        if (clock == 320 && s != null && s.app instanceof PhoneApps.Messages m) {
            m.info = false;
            m.chat = null;
            s.focus = null;
            s.closeApp();
            PhoneNet.banners.add(new PhoneNet.Banner(steve, "Steve", "Are you coming to the base? We need more torches", "text", System.currentTimeMillis(), steve));
        }
        if (clock == 345 && s != null) {
            s.startReply();
            if (s.replyField != null) s.replyField.set("Yes, I'm on my way!");
        }
        if (clock == 400 && s != null) {
            s.closeReply();
            s.close();
        }
        if (clock == 420) PhoneNet.banners.add(new PhoneNet.Banner(alex, "Base builders", "Alex: Who has the key to the storage room?", "text", System.currentTimeMillis(), chat));
        if (clock == 465) {
            PhoneNet.Banner b = PhoneHud.shown();
            System.out.println("CARTTEST PHONE hud banner=" + (b == null ? "none" : b.chat() + " replyable=" + b.replyable()));
            if (b != null) PhoneReply.Box.open(b);
        }
        if (clock == 470 && mc.field_1755 instanceof PhoneReply.Box box) box.type("I have it, coming");
        if (clock == 510) mc.method_1507(null);
        if (clock == 520) {
            PhoneCall.peer = steve;
            PhoneCall.video = false;
            PhoneCall.stateAt = System.currentTimeMillis();
            PhoneCall.state = PhoneCall.State.INCOMING;
        }
        if (clock == 560) PhoneCall.state = PhoneCall.State.IDLE;
        if (clock == 570) mc.method_1507(new PhoneScreen());
        if (clock == 590 && s != null) {
            PhoneApps.Messages m = new PhoneApps.Messages();
            m.creating = true;
            m.picked.add(steve);
            m.groupName.set("Nether trip");
            s.launch(m, 90, 100);
        }
        if (clock == 640 && s != null) {
            PhoneApps.Messages m = new PhoneApps.Messages();
            s.launch(m, 90, 100);
            m.openChat(s, steve);
        }
        // swipe between home pages with the mouse (drag to the left, let go)
        if (clock == 690 && s != null) {
            s.closeApp();
            PhoneApps.Home.page = 0;
        }
        if (clock >= 700 && clock < 706 && s != null) s.home.drag(s, -14f, 0.5f);
        if (clock == 706 && s != null) System.out.println("CARTTEST PHONE swipe mid page=" + PhoneApps.Home.page + " swiping=" + s.home.swiping());
        if (clock == 708 && s != null) {
            s.home.release(s);
            System.out.println("CARTTEST PHONE swipe done page=" + PhoneApps.Home.page);
        }
        if (clock >= 740 && clock < 744 && s != null) s.home.drag(s, 20f, 0f);
        if (clock == 744 && s != null) {
            s.home.release(s);
            System.out.println("CARTTEST PHONE swipe back page=" + PhoneApps.Home.page);
        }
        String[] tour = {"settings", "contacts", "appstore", "facetime", "camera", "gallery", "notes", "calc", "world", "chess", "maps"};
        for (int i = 0; i < tour.length; i++) {
            if (clock != 780 + i * 36 || s == null) continue;
            try {
                s.launch(PhoneApps.create(tour[i]), 90, 100);
            } catch (Throwable t) {
                t.printStackTrace(System.out);
            }
            System.out.println("CARTTEST PHONE tour " + tour[i] + " app=" + (s.app == null ? "-" : s.app.getClass().getSimpleName()) + " current=" + (PhoneScreen.current == s));
        }
        if (clock == 1176 && s != null) {
            s.launch(PhoneApps.create("settings"), 90, 100);
            if (s.app instanceof PhoneApps.Settings st) st.page = "display";
        }
        if (clock == 700 || clock == 935 || clock == 1290 || clock == 1302) System.out.println("CARTTEST PHONE perf clock=" + clock + " fills=" + PhoneScreen.lastFills + " fps=" + net.minecraft.class_310.method_1551().method_47599());
        // home editor: wiggle mode, the delete question, deleting an app with its files, moving an app
        if (clock == 1260 && s != null) {
            s.closeApp();
            PhoneApps.Home.page = 0;
            s.home.editing = true;
        }
        if (clock == 1290 && s != null) s.askDelete(PhoneApps.info("calc"));
        if (clock == 1310 && s != null) {
            s.home.testMove("chess", 0, false);
            s.home.testMove("tiktok", 1, true);
            PhoneInstall.uninstall("calc");
            s.closeDelete();
        }
        if (clock == 1340) {
            PhoneData.Settings st = PhoneData.get().settings;
            System.out.println("CARTTEST PHONE edit calcInstalled=" + st.installed.contains("calc") + " calcFiles=" + java.nio.file.Files.exists(PhoneData.dir().resolve("apps").resolve("calc")) + " order=" + st.order + " dock=" + st.dock);
        }
        if (clock == 1215 && PhoneData.get().settings.installed.contains("chess")) {
            // the App Store page of one app
            if (s != null) {
                PhoneApps.AppStore st = new PhoneApps.AppStore();
                st.page = PhoneApps.info("chess");
                s.launch(st, 90, 100);
            }
        }
    }

    public static void tick(class_310 mc, int clock) {
        PhoneScreen s = screen();
        if (System.getProperty("hook.groupTest") != null) {
            groups(mc, clock, s);
            return;
        }
        if (System.getProperty("hook.chessTest") != null) {
            chess(mc, clock, s);
            return;
        }
        if (System.getProperty("hook.mapsTest") != null) {
            maps(mc, clock, s);
            return;
        }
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
        boolean yt = System.getProperty("hook.ytTest") != null; // YouTube instead of TikTok in this run
        if (clock == 1268 && yt) PhoneData.get().settings.installed.add("youtube");
        boolean wa = System.getProperty("hook.waTest") != null; // WhatsApp instead of TikTok in this run
        if (wa) {
            if (clock == 1268) PhoneData.get().settings.installed.add("whatsapp");
            if (clock == 1270 && s != null) s.launch(PhoneApps.create("whatsapp"), 90, 100);
            if (clock == 1400 || clock == 1500) PhoneWhatsApp.evalForTest("location.href+' w='+innerWidth+' linked='+!!document.querySelector('#side')+' qr='+!!document.querySelector('canvas')+' notif='+(typeof Notification)+'/'+Notification.permission+' feel='+!!document.getElementById('hk-wa')");
            if (clock == 1440) PhoneWhatsApp.evalForTest("new Notification('Lisa',{body:'Kommst du heute Abend noch auf den Server?'});1");
            if (clock == 1441) PhoneWhatsApp.evalForTest("'notes='+(window.__hkNotes||[]).length+' N='+(window.Notification===undefined?'none':String(window.Notification).slice(0,40))");
            if (clock == 1452) System.out.println("CARTTEST PHONE banners queued=" + PhoneNet.banners.size() + " shown=" + (s == null ? "-" : String.valueOf(s.bannerShown())));
            return;
        }
        if (clock == 1270 && s != null) s.launch(PhoneApps.create(yt ? "youtube" : "tiktok"), 90, 100);
        if (clock == 1331 && yt) System.out.println("CARTTEST PHONE yt ready=" + PhoneYouTube.ready + " problem=" + PhoneYouTube.problem + " app=" + (s == null ? "no phone" : s.app));
        if (yt) {
            if (clock == 1330) PhoneYouTube.evalForTest("location.href+' dark='+matchMedia('(prefers-color-scheme: dark)').matches+' ads='+!!document.getElementById('hk-ads')+' loop='+!!window.__hkAdLoop");
            if (clock == 1340) PhoneYouTube.evalForTest("location.href='https://m.youtube.com/watch?v=dQw4w9WgXcQ';1");
            if (clock == 1380 || clock == 1420 || clock == 1460) PhoneYouTube.evalForTest("(()=>{const pl=document.querySelector('.html5-video-player');const v=document.querySelector('video');return 'ad='+(pl&&pl.classList.contains('ad-showing'))+' t='+(v&&v.currentTime.toFixed(1))+' paused='+(v&&v.paused)+' muted='+(v&&v.muted)+' adSlots='+document.querySelectorAll('ad-slot-renderer,ytm-promoted-sparkles-web-renderer').length+' title='+document.title.slice(0,40)})()");
            if (clock == 1400) { PhoneYouTube.touch("touchStart", 180, 100); }
            if (clock == 1401) { PhoneYouTube.touch("touchEnd", 180, 100); }
            if (clock == 1440) PhoneYouTube.evalForTest("(()=>{const v=document.querySelector('video');const pl=document.querySelector('#movie_player');return 'play t='+(v&&v.currentTime.toFixed(1))+' paused='+(v&&v.paused)+' playerMuted='+(pl&&pl.isMuted&&pl.isMuted())+' vol='+(pl&&pl.getVolume&&pl.getVolume())+' dpr='+devicePixelRatio+' skipped='+(window.__hkSkipped||0)})()");
            if (clock == 1441) PhoneData.get().settings.volume = 0.6f;
            if (clock == 1442) PhoneData.get().settings.dark = false;
            if (clock == 1462) PhoneYouTube.evalForTest("'light? dark='+matchMedia('(prefers-color-scheme: dark)').matches");
            if (clock == 1463) PhoneData.get().settings.dark = true;
            // full screen turns the phone sideways
            if (clock == 1495) PhoneYouTube.run("(()=>{const p=document.querySelector('#movie_player,.html5-video-player');if(p)p.requestFullscreen()})()"); // like YouTube's own full-screen button
            if (clock == 1505 || clock == 1528 || clock == 1590) System.out.println("CARTTEST PHONE land=" + PhoneYouTube.land + " fs=" + PhoneYouTube.fullscreen + " manual=" + PhoneYouTube.manualLand + " landT=" + (s == null ? -9 : s.landT));
            if (clock == 1506) PhoneYouTube.evalForTest("'size='+innerWidth+'x'+innerHeight+' fsEl='+!!document.fullscreenElement");
            // a video key: pause, check, play again
            if (clock == 1538 && s != null) PhoneKeys.run(s, "playpause");
            if (clock == 1544) PhoneYouTube.evalForTest("(()=>{const v=document.querySelector('video');return 'after key paused='+(v&&v.paused)})()");
            if (clock == 1545 && s != null) PhoneKeys.run(s, "playpause");
            if (clock == 1552 && s != null) s.setFocused(false); // sideways at the side
            if (clock == 1575) PhoneYouTube.rotate(); // and upright again
            // the pop-ups: a message banner and an incoming call
            if (clock == 1598) PhoneNet.banners.add(new PhoneNet.Banner("069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch", "Hey! Are you on the server tonight? I found a huge spawner under the old base, come look", "msg", System.currentTimeMillis()));
            if (clock == 1600) {
                PhoneCall.peer = "069a79f4-44e9-4726-a5be-fca90e38aaf5";
                PhoneCall.video = true;
                PhoneCall.stateAt = System.currentTimeMillis();
                PhoneCall.state = PhoneCall.State.INCOMING;
            }
            if (clock == 1614) PhoneCall.state = PhoneCall.State.IDLE;
        }
        if ((clock == 830 || clock == 835) && s != null) s.volume(-0.1f); // the volume pop-up in the ph_home2 shot
        if (clock == 1400) PhoneTikTok.touch("touchStart", 101, 561);
        if (clock == 1401) PhoneTikTok.touch("touchEnd", 101, 561);
        if (clock == 1420) PhoneTikTok.evalForTest("(()=>{const b=[...document.querySelectorAll('[aria-label],button,div[role=button]')].find(e=>/close|schlie/i.test(e.getAttribute('aria-label')||''));if(b)b.click();return !!b})()");
        if (clock == 1462) PhoneTikTok.evalForTest("(()=>{const v=[...document.querySelectorAll('video')].find(v=>{const r=v.getBoundingClientRect();return r.top>-50&&r.top<200&&r.height>100});return (v?v.currentSrc.slice(-40):'none')+' y='+Math.round(scrollY)})()");
        if (System.getProperty("hook.tiktokLoginTest") != null) {
            // the real sign-in window: open it from the running phone picture, check it stays open, close it again
            if (clock == 1300) PhoneTikTok.openLogin();
            if (clock == 1302 || clock == 1320 || clock == 1380) System.out.println("CARTTEST PHONE login t=" + clock + " loggingIn=" + PhoneTikTok.loggingIn() + " ready=" + PhoneTikTok.ready + " problem=" + PhoneTikTok.problem);
            if (clock == 1382) PhoneTikTok.cancelLogin();
            if (clock == 1440) System.out.println("CARTTEST PHONE login after cancel loggingIn=" + PhoneTikTok.loggingIn() + " ready=" + PhoneTikTok.ready);
        }
        if (clock == 1460) System.out.println("CARTTEST PHONE tiktok ready=" + PhoneTikTok.ready + " problem=" + PhoneTikTok.problem + " status=" + PhoneTikTok.status);
        if (clock == 1480 && s != null && s.app != null) { s.app.scroll(s, -1f); s.app.scroll(s, -1f); s.app.scroll(s, -1f); } // three notches at once = one video
        // search: magnifier, type, Enter
        if (clock == 1496) PhoneTikTok.touch("touchStart", 332, 21);
        if (clock == 1497) PhoneTikTok.touch("touchEnd", 332, 21);
        if (clock == 1507) for (char ch : "minecraft".toCharArray()) PhoneTikTok.type(ch);
        if (clock == 1511) PhoneTikTok.key(257);
        if (clock == 1495 || clock == 1515 || clock == 1527) System.out.println("CARTTEST PHONE tt t=" + clock + " ready=" + PhoneTikTok.ready + " streaming? problem=" + PhoneTikTok.problem + " login=" + PhoneTikTok.loggingIn());
        if (clock == 1493) PhoneTikTok.evalForTest("[...document.querySelectorAll('[aria-label],a[href*=search],button')].filter(e=>/such|search/i.test((e.getAttribute('aria-label')||'')+(e.getAttribute('href')||''))).slice(0,3).map(e=>{const r=e.getBoundingClientRect();return e.tagName+' '+Math.round(r.x+r.width/2)+','+Math.round(r.y+r.height/2)}).join(' | ')");
        if (clock == 1494 || clock == 1504 || clock == 1510 || clock == 1520) PhoneTikTok.evalForTest("location.href.slice(0,90)+' focus='+(document.activeElement&&document.activeElement.tagName)+' val='+(document.activeElement&&document.activeElement.value)");
        if (clock == 1509) System.out.println("CARTTEST PHONE signin google=" + PhoneTikTok.isSignInSite("https://accounts.google.com/o/oauth2/v2/auth?x") + " apple=" + PhoneTikTok.isSignInSite("https://appleid.apple.com/auth/authorize") + " feed=" + PhoneTikTok.isSignInSite("https://www.tiktok.com/foryou"));
        if (clock == 1550) PhoneTikTok.evalForTest("location.href.slice(0,120)+' w='+innerWidth+' sw='+document.documentElement.scrollWidth+' | '+(document.querySelector('main')||document.body).innerText.replace(/\s+/g,' ').slice(0,400)");
        if (clock == 1601 && false) PhoneTikTok.evalForTest("performance.getEntriesByType('resource').filter(e=>/search/i.test(e.name)).slice(-6).map(e=>e.name.slice(0,110)+' '+e.responseStatus+' '+Math.round(e.duration)).join(' || ')");
        if (clock == 1527) PhoneTikTok.evalForTest("location.href.slice(0,90)+' | '+document.body.innerText.replace(/\s+/g,' ').slice(0,300)");
        if (clock == 1540 && s != null) s.setFocused(false);
        if (clock == 1570) PhoneTikTok.flick(true);
        if (clock == 1552) PhoneTikTok.evalForTest("location.href='/foryou';1"); // back to the feed
        if (clock == 1582 || clock == 1594 || clock == 1606) PhoneTikTok.flick(true); // the guest feed limit
        if (clock == 1611) System.out.println("CARTTEST PHONE wall=" + PhoneTikTok.wall);
        if (clock == 1608) PhoneTikTok.wall = true; // the prompt as it looks
        if (clock == 1613) PhoneTikTok.dismissWall();
        if (clock == 1615 && s != null) s.closeApp();
        if (clock == 1638) System.out.println("CARTTEST PHONE tiktok after close ready=" + PhoneTikTok.ready);
        if (clock == 1640 && s != null) s.launch(PhoneApps.create("camera"), 90, 100);
        if (clock == 1665) System.out.println("CARTTEST PHONE photos before=" + PhoneMedia.photos().size() + " focused=" + (s != null && s.focused));
        if (clock == 1666 && s != null && s.app instanceof PhoneApps.Camera c) c.shoot(s);
        if (clock == 1662 && s != null && s.app instanceof PhoneApps.Camera c) System.out.println("CARTTEST PHONE preview " + c.previewInfo());
        if (clock == 1670 && s != null && s.app instanceof PhoneApps.Camera c) c.flip();
        if (clock == 1672 && s != null && s.app instanceof PhoneApps.Camera c) for (int i = 0; i < 5; i++) c.scroll(s, -1f); // wide selfie
        if (clock == 1680 && s != null && s.app instanceof PhoneApps.Camera c) System.out.println("CARTTEST PHONE zoom=" + c.zoom + " shown=" + c.zoomShown + " selfieDist=" + PhoneScreen.selfieDistance() + " camZoom=" + PhoneScreen.cameraZoom());
        if (clock == 1686 && s != null && s.app instanceof PhoneApps.Camera c) c.flip();
        if (clock == 1690) System.out.println("CARTTEST PHONE photos after=" + PhoneMedia.photos().size());
        if (clock == 1692 && s != null) s.setFocused(true);
        // ---- hard test: hundreds of random actions (taps, keys, apps, modes), any error is printed
        if (clock == 1720) {
            fuzz = new java.util.Random(System.nanoTime());
            PhoneData.get().settings.installed.addAll(java.util.List.of("beeline", "calc", "notes", "world"));
        }
        if (clock >= 1720 && clock < 2320 && fuzz != null) {
            try {
                if (s == null) s = PhoneScreen.takeOut(fuzz.nextBoolean());
                fuzzStep(s, fuzz, clock);
                if (clock % 40 == 0 || clock == 1899 || clock == 2099) System.out.println("CARTTEST PHONE FUZZ " + clock + " focused=" + s.focused + " screen=" + (mc.field_1755 == null ? "-" : mc.field_1755.getClass().getSimpleName()) + " hud=" + mc.field_1690.field_1842 + " app=" + (s.app == null ? "-" : s.app.getClass().getSimpleName()) + " cur=" + (PhoneScreen.current == s));
            } catch (Throwable t) {
                fuzzErrors++;
                System.out.println("CARTTEST PHONE FUZZ ERROR at " + clock + ": " + t);
                t.printStackTrace(System.out);
            }
        }
        if (clock == 2330) {
            // a focused photo, then straight to the side: the HUD must come back
            if (s == null) s = PhoneScreen.takeOut(true);
            s.setFocused(true);
            s.launch(PhoneApps.create("camera"), 90, 100);
        }
        if (clock == 2345 && s != null && s.app instanceof PhoneApps.Camera c) {
            c.shoot(s);
            s.setFocused(false);
        }
        if (clock == 2350) System.out.println("CARTTEST PHONE hud hidden after cancelled photo=" + mc.field_1690.field_1842);
        if (clock == 2355 && s != null) {
            s.closeApp();
            s.setFocused(true);
        }
        if (clock == 2356 && s != null) { s.setFocused(false); s.setFocused(true, true); System.out.println("CARTTEST PHONE held on focused=" + s.focused + " held=" + s.held + " screen=" + (mc.field_1755 == s)); }
        if (clock == 2360 && s != null) System.out.println("CARTTEST PHONE held after release focused=" + s.focused + " held=" + s.held + " screen=" + mc.field_1755);
        if (clock == 2370 && s != null) s.close();
        if (clock == 2372 || clock == 2390) System.out.println("CARTTEST PHONE close t=" + clock + " cur=" + PhoneScreen.current + " s=" + s + " screen=" + mc.field_1755 + (s == null ? "" : " focused=" + s.focused + " home=" + s.onHome()));
        if (clock == 2400) System.out.println("CARTTEST PHONE FUZZ done errors=" + fuzzErrors + " phoneOut=" + (PhoneScreen.current != null) + " screen=" + mc.field_1755 + " hud=" + mc.field_1690.field_1842 + " perspective=" + mc.field_1690.method_31044());
    }
}
