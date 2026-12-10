package hook.phone;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.class_310;

/** The apps of the Hook Phone. */
final class PhoneApps {
    private PhoneApps() {
    }

    record Info(String id, String name, String icon, boolean store, String blurb) {}

    static final List<Info> APPS = List.of(
        new Info("messages", "Messages", "icon_messages.png", false, ""),
        new Info("facetime", "FaceTime", "icon_facetime.png", false, ""),
        new Info("contacts", "Contacts", "icon_contacts.png", false, ""),
        new Info("camera", "Camera", "icon_camera.png", false, ""),
        new Info("gallery", "Gallery", "icon_gallery.png", false, ""),
        new Info("appstore", "App Store", "icon_appstore.png", false, ""),
        new Info("settings", "Settings", "icon_settings.png", false, ""),
        new Info("beeline", "Bee Line", "icon_game.png", true, "Fly the bee through the log gates. Tap or press Space. Send your score to friends."),
        new Info("tiktok", "TikTok", "icon_tiktok.png", true, "Your real For You feed right on the phone. You sign in on tiktok.com itself."),
        new Info("youtube", "YouTube", "icon_youtube.png", true, "Real YouTube with your Google account, light or dark like your phone, and a built-in ad blocker."),
        new Info("whatsapp", "WhatsApp", "icon_whatsapp.png", true, "Your WhatsApp chats on the phone. Link it once with the QR code (WhatsApp > Linked devices). New messages pop up in game. Calls only work in the WhatsApp phone app."),
        new Info("calc", "Calculator", "icon_calc.png", true, "Quick maths without leaving the game."),
        new Info("notes", "Notes", "icon_notes.png", true, "Coordinates, shopping lists, plans. Saved encrypted on this PC."),
        new Info("world", "Compass", "icon_world.png", true, "Live compass, coordinates, Nether coords, biome, light level and moon phase."),
        new Info("maps", "Maps", "icon_maps.png", true, "A map of every server you play on, drawn as you explore. Save waypoints, rename and recolour them, and send them to friends."),
        new Info("netflix", "Netflix", "icon_netflix.png", true, "Real Netflix with your own account, full screen and in high quality. Sign in once, then just press play."),
        new Info("chess", "Chess", "icon_chess.png", true, "Play chess with your friends, move by move, even when one of you is offline. Moves are end-to-end encrypted like your messages. No friends online? Practise against the phone.")
    );

    static Info info(String id) {
        for (Info i : APPS) if (i.id.equals(id)) return i;
        return null;
    }

    static boolean installed(String id) {
        Info i = info(id);
        return i != null && (!i.store || PhoneData.get().settings.installed.contains(id));
    }

    static App create(String id) {
        return switch (id) {
            case "messages" -> new Messages();
            case "facetime" -> new FaceTime();
            case "contacts" -> new Contacts();
            case "camera" -> new Camera();
            case "gallery" -> new Gallery();
            case "appstore" -> new AppStore();
            case "settings" -> new Settings();
            case "beeline" -> new BeeLine();
            case "tiktok" -> new TikTok();
            case "youtube" -> new YouTube();
            case "whatsapp" -> new WhatsApp();
            case "calc" -> new Calc();
            case "notes" -> new Notes();
            case "world" -> new World();
            case "maps" -> new Maps();
            case "netflix" -> new Netflix();
            case "chess" -> new PhoneChess.ChessApp();
            default -> null;
        };
    }

    abstract static class App {
        final PhoneUi.Scroller sc = new PhoneUi.Scroller();

        void opened(PhoneScreen s) {
        }

        void closed() {
        }

        abstract void render(PhoneScreen s, PhoneGfx g);

        /** In-app back (Esc / right click). false = close the app. */
        boolean back(PhoneScreen s) {
            return false;
        }

        boolean key(PhoneScreen s, int code) {
            return false;
        }

        void chr(PhoneScreen s, char c) {
        }

        void scroll(PhoneScreen s, float v) {
            this.sc.wheel(v);
        }

        void drag(PhoneScreen s, float dx, float dy) {
            if (this.sc.grabbed) this.sc.barDrag(dy);
            else this.sc.drag(dy);
        }

        void press(PhoneScreen s, float x, float y) {
            this.sc.press(x, y);
        }

        void release(PhoneScreen s) {
            this.sc.release();
        }

        boolean lightStatus() {
            return false;
        }
    }

    // =================================================================== Home screen

    static final class Home {
        /** Edit mode (hold the screen or an app): apps wiggle, can be dragged around and deleted. */
        boolean editing;
        private long pressAt = -1;
        private String pressId, hoverId, dragId;
        private boolean pressInDock, hoverInDock, dragFromDock;
        private float dragX, dragY, edgeFor;
        /** Where each icon is drawn right now: icons glide to their new place when the order changes. */
        private final java.util.Map<String, float[]> pos = new java.util.HashMap<>();

        void render(PhoneScreen s, PhoneGfx g) {
            PhoneData.Settings st = s.data.settings;
            if (st.order == null) st.order = new ArrayList<>();
            String wall = st.wallpaper;
            PhoneGfx.Tex t = null;
            if (wall.startsWith("photo:")) {
                Path f = PhoneData.photos().resolve(wall.substring(6));
                if (Files.exists(f)) t = PhoneGfx.photo(f, 720);
            } else {
                t = PhoneGfx.asset("wall_" + wall + ".jpg");
            }
            if (t != null) g.cover(t, 0, 0, PhoneGfx.W, PhoneGfx.H, 0xFFFFFFFF);
            else g.gradient(0, 0, PhoneGfx.W, PhoneGfx.H, 0xFF1F3B73, 0xFF0B1020);
            if (!st.dark) g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0x10FFFFFF);
            else g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0x18000000);
            // hold (without moving) to start editing, like on a real phone
            if (!this.editing && this.pressAt > 0 && s.mouseDown && !s.dragging && !s.asking() && System.currentTimeMillis() - this.pressAt > 480L) {
                this.editing = true;
                this.pressAt = -1;
                s.cancelTap();
                PhoneSounds.tap();
            }
            if (!s.mouseDown) this.pressAt = -1;
            // editing: tap anywhere empty to finish
            if (this.editing) s.hit(0, 0, PhoneGfx.W, PhoneGfx.H, () -> this.editing = false);
            this.hoverId = null;
            if (this.editing) editBar(s, g);
            else widgets(s, g);
            // app grid (everything not in the dock), in your order
            List<Info> grid = new ArrayList<>();
            for (Info i : APPS) if (installed(i.id) && !st.dock.contains(i.id)) grid.add(i);
            grid.sort(java.util.Comparator.comparingInt(i -> {
                int k = st.order.indexOf(i.id);
                return k < 0 ? 1000 + APPS.indexOf(i) : k;
            }));
            List<Info> dock = new ArrayList<>();
            for (String id : st.dock) if (installed(id)) dock.add(info(id));
            float cw = PhoneGfx.W / 4f, top = 96;
            float dockH = 42, dockTop = PhoneGfx.H - 16 - dockH, dy = dockTop + (dockH - ICON) / 2;
            int rows = Math.max(1, (int) ((dockTop - 20 - top) / 56));
            int perPage = rows * 4;
            // while dragging: the picked app leaves its place and the others make room where it would land
            Info dragged = this.dragId == null ? null : info(this.dragId);
            boolean overDock = false;
            int target = -1;
            if (dragged != null) {
                grid.removeIf(i -> i.id.equals(this.dragId));
                dock.removeIf(i -> i.id.equals(this.dragId));
                this.dragX = s.mx;
                this.dragY = s.my;
                overDock = this.dragY > dockTop - 8;
                if (overDock) {
                    target = Math.max(0, Math.min(dock.size(), (int) (this.dragX / (PhoneGfx.W / Math.max(1f, dock.size() + 1f)))));
                    if (dock.size() >= 4) overDock = false; // the dock is full: it lands in the grid
                }
                if (!overDock) {
                    int col = Math.max(0, Math.min(3, (int) (this.dragX / cw)));
                    int row = Math.max(0, Math.min(rows - 1, (int) ((this.dragY - top + 10) / 56)));
                    target = Math.min(grid.size(), page * perPage + row * 4 + col);
                }
                // hold it at the edge: the next page
                if (this.dragX < 10 || this.dragX > PhoneGfx.W - 10) {
                    this.edgeFor += s.dt;
                    if (this.edgeFor > 0.6f) {
                        this.edgeFor = 0;
                        if (this.dragX < 10 && page > 0) {
                            page--;
                            this.slide = -PhoneGfx.W * 0.6f;
                        } else if (this.dragX > PhoneGfx.W - 10) {
                            page++;
                            this.slide = PhoneGfx.W * 0.6f;
                        }
                    }
                } else this.edgeFor = 0;
            }
            List<Info> gridShown = new ArrayList<>(grid), dockShown = new ArrayList<>(dock);
            if (dragged != null) {
                if (overDock) dockShown.add(Math.min(target, dockShown.size()), null);
                else gridShown.add(Math.min(target, gridShown.size()), null);
            }
            int pages = Math.max(1, (gridShown.size() + perPage - 1) / perPage);
            if (dragged != null) pages = Math.max(pages, page + 1);
            page = Math.max(0, Math.min(pages - 1, page));
            this.pages = pages;
            // the pages follow the mouse while it drags sideways, then glide into place
            if (!this.swiping) this.slide *= (float) Math.exp(-s.dt * 16f);
            if (Math.abs(this.slide) < 0.05f) this.slide = 0f;
            for (int pg = Math.max(0, page - 1); pg <= Math.min(pages - 1, page + 1); pg++) {
                float off = this.slide + (pg - page) * PhoneGfx.W;
                if (Math.abs(off) >= PhoneGfx.W) continue;
                for (int i = pg * perPage; i < Math.min(gridShown.size(), (pg + 1) * perPage); i++) {
                    Info a = gridShown.get(i);
                    if (a == null) continue;
                    int k = i - pg * perPage;
                    float cx = off + cw * (k % 4) + cw / 2, y = top + (k / 4) * 56;
                    appIcon(s, g, a, cx, y, true, false);
                }
            }
            if (pages > 1) pager(s, g, pages, dockTop - 16);
            // dock
            g.round(8, dockTop, PhoneGfx.W - 16, dockH, 12, 0x55FFFFFF);
            g.round(8, dockTop, PhoneGfx.W - 16, dockH, 12, 0x30000000);
            // up to four: the same columns as the apps above, so everything lines up
            int dn = dockShown.size();
            float dw = dn <= 4 ? cw : (PhoneGfx.W - 16) / dn, dx0 = dn <= 4 ? (4 - dn) * cw / 2 : 8;
            for (int i = 0; i < dn; i++) if (dockShown.get(i) != null) appIcon(s, g, dockShown.get(i), dx0 + dw * i + dw / 2, dy, false, true);
            // the app in your hand, a little bigger, over everything
            if (dragged != null) {
                float big = ICON * 1.15f;
                g.round(this.dragX - big / 2 + 1, this.dragY - big / 2 + 3, big, big, 8, 0x40000000);
                g.image(PhoneGfx.asset(dragged.icon), this.dragX - big / 2, this.dragY - big / 2, big, big);
                this.lastTarget = target;
                this.lastOverDock = overDock;
            }
        }

        private int lastTarget = -1;
        private boolean lastOverDock;

        /** Edit mode: Wallpaper on the left, Done on the right (where the widgets are). */
        private void editBar(PhoneScreen s, PhoneGfx g) {
            float y = 26;
            float ww = g.tw("Wallpaper", 0.62f) + 22;
            boolean hw = s.hit(12, y, ww, 18, () -> {
                this.editing = false;
                Settings st = (Settings) create("settings");
                st.page = "wallpaper";
                s.launch(st, 12 + ww / 2, y + 9);
            });
            g.round(12, y, ww, 18, 9, hw ? 0x66FFFFFF : 0x44FFFFFF);
            PhoneUi.glyph(g, "photo", 18, y + 5, 8, 0xFFFFFFFF);
            g.text("Wallpaper", 29, y + 9 - g.th(0.62f) / 2, 0xFFFFFFFF, 0.62f);
            float dw = g.tw("Done", 0.62f) + 18;
            boolean hd = s.hit(PhoneGfx.W - 12 - dw, y, dw, 18, () -> this.editing = false);
            g.round(PhoneGfx.W - 12 - dw, y, dw, 18, 9, hd ? 0xFFFFFFFF : 0xEEFFFFFF);
            g.textC("Done", PhoneGfx.W - 12 - dw / 2, y + 9 - g.th(0.62f) / 2, 0xFF111114, 0.62f);
            g.textC("Drag apps to move them", PhoneGfx.W / 2, y + 30, 0xCCFFFFFF, 0.55f);
            g.textC("Tap − to delete an app", PhoneGfx.W / 2, y + 30 + g.th(0.55f) + 3, 0x99FFFFFF, 0.55f);
        }

        void press(PhoneScreen s, float x, float y) {
            this.pressAt = System.currentTimeMillis();
            this.pressId = this.hoverId;
            this.pressInDock = this.hoverInDock;
        }

        /** Home screen page (more apps than fit on one page). */
        static int page;

        /** Small arrows and dots above the dock: the arrows flip between the pages of apps. */
        private void pager(PhoneScreen s, PhoneGfx g, int pages, float y) {
            float dotW = 7, cx = PhoneGfx.W / 2, dotsW = pages * dotW;
            g.round(cx - dotsW / 2 - 22, y - 1, dotsW + 44, 12, 6, 0x33000000);
            for (int i = 0; i < pages; i++) g.circle(cx - dotsW / 2 + dotW * i + dotW / 2, y + 5, 2f, i == page ? 0xFFFFFFFF : 0x77FFFFFF);
            boolean canL = page > 0, canR = page < pages - 1;
            float lx = cx - dotsW / 2 - 18, rx = cx + dotsW / 2 + 12;
            if (canL) {
                boolean h = s.hit(lx - 6, y - 4, 18, 18, () -> { page--; this.slide = -PhoneGfx.W * 0.6f; });
                PhoneUi.glyph(g, "back", lx, y + 2, 6, h ? 0xFFFFFFFF : 0xCCFFFFFF);
            } else PhoneUi.glyph(g, "back", lx, y + 2, 6, 0x44FFFFFF);
            if (canR) {
                boolean h = s.hit(rx - 6, y - 4, 18, 18, () -> { page++; this.slide = PhoneGfx.W * 0.6f; });
                PhoneUi.glyph(g, "next", rx, y + 2, 6, h ? 0xFFFFFFFF : 0xCCFFFFFF);
            } else PhoneUi.glyph(g, "next", rx, y + 2, 6, 0x44FFFFFF);
        }

        private void widgets(PhoneScreen s, PhoneGfx g) {
            // clock + date widget
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            float y = 22;
            g.round(8, y, 82, 66, 12, 0x40000000);
            String time = s.data.settings.clock24 ? String.format("%02d:%02d", now.getHour(), now.getMinute())
                : String.format("%d:%02d", now.getHour() % 12 == 0 ? 12 : now.getHour() % 12, now.getMinute());
            g.text(time, 15, y + 9, 0xFFFFFFFF, 1.6f);
            g.text(now.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH), 15, y + 34, 0xDDFFFFFF, 0.72f);
            g.text(now.getDayOfMonth() + " " + now.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH), 15, y + 46, 0xAAFFFFFF, 0.65f);
            // friends widget: who is online right now
            g.round(94, y, 78, 66, 12, 0x40000000);
            List<PhoneNet.Friend> on = new ArrayList<>();
            for (PhoneNet.Friend f : PhoneNet.friends) if (f.online()) on.add(f);
            g.text("Friends", 101, y + 8, 0xFFFFFFFF, 0.72f);
            if (!PhoneNet.online) {
                g.text(g.fit(PhoneNet.status, 64, 0.55f), 101, y + 22, 0xAAFFFFFF, 0.55f);
            } else if (on.isEmpty()) {
                g.text(PhoneNet.friends.isEmpty() ? "Add some in" : "Nobody online", 101, y + 24, 0xAAFFFFFF, 0.6f);
                g.text(PhoneNet.friends.isEmpty() ? "Contacts" : "right now", 101, y + 35, 0xAAFFFFFF, 0.6f);
            } else {
                for (int i = 0; i < Math.min(6, on.size()); i++) {
                    PhoneNet.Friend f = on.get(i);
                    float hx = 101 + (i % 3) * 22, hy = y + 22 + (i / 3) * 21;
                    g.head(f.uuid(), f.name(), hx, hy, 17);
                    g.circle(hx + 16, hy + 16, 3, 0xFF34C759);
                }
                g.text(on.size() + " online", 101, y + 54, 0xAAFFFFFF, 0.55f);
            }
            s.hit(94, y, 78, 66, () -> s.launch(create("contacts"), 133, y + 33));
        }

        /** Home screen icon size (points): a little smaller than before, so the grid and the dock breathe. */
        static final float ICON = 30;

        private void appIcon(PhoneScreen s, PhoneGfx g, Info i, float tx, float ty, boolean label, boolean inDock) {
            float size = ICON;
            // glide to the new place when apps move (not across pages: that is the page slide)
            float[] p = this.pos.computeIfAbsent(i.id, k -> new float[]{tx, ty});
            if (Math.abs(p[0] - tx) > 70 || Math.abs(p[1] - ty) > 120 || !this.editing) {
                p[0] = tx;
                p[1] = ty;
            } else {
                float f = Math.min(1f, s.dt * 16f);
                p[0] += (tx - p[0]) * f;
                p[1] += (ty - p[1]) * f;
            }
            float cx = p[0], y = p[1];
            boolean hov = s.over(cx - size / 2, y, size, size);
            if (hov) {
                this.hoverId = i.id;
                this.hoverInDock = inDock;
            }
            float k = hov && s.mouseDown && !this.editing ? 0.9f : 1f;
            float sz = size * k;
            PhoneGfx.Tex t = PhoneGfx.asset(i.icon);
            boolean wiggle = this.editing;
            if (wiggle) {
                // the edit-mode wiggle: a small rock around the icon's centre, each app a bit out of step
                double ph = System.currentTimeMillis() / 1000.0 * 15.0 + (i.id.hashCode() & 7);
                float ang = (float) Math.toRadians(Math.sin(ph) * 1.8);
                float px = g.X(cx), py = g.Y(y + size / 2);
                g.ctx.method_51448().pushMatrix();
                g.ctx.method_51448().translate(px, py);
                g.ctx.method_51448().rotate(ang);
                g.ctx.method_51448().translate(-px, -py);
            }
            g.round(cx - sz / 2, y + (size - sz) / 2 + 1.5f, sz, sz, 7, 0x38000000);
            if (t != null) g.image(t, cx - sz / 2, y + (size - sz) / 2, sz, sz);
            if (hov && !s.mouseDown && !this.editing) g.round(cx - sz / 2, y, sz, sz, 7, 0x22FFFFFF);
            if (this.editing && i.store) {
                // the minus: delete (asks first)
                float mx = cx - size / 2 + 1, my = y + 1;
                g.circle(mx, my, 5.2f, 0xF2E5E5EA);
                g.rect(mx - 2.6f, my - 0.55f, 5.2f, 1.1f, 0xFF1C1C1E);
            }
            if (wiggle) g.ctx.method_51448().popMatrix();
            if (this.editing) {
                if (i.store) s.hit(cx - size / 2 - 5, y - 5, 12, 12, () -> s.askDelete(i));
                s.hit(cx - size / 2, y, size, size, () -> {
                });
            } else {
                s.hit(cx - size / 2, y, size, size, () -> s.launch(create(i.id), cx, y + size / 2));
            }
            int n = switch (i.id) {
                case "messages" -> s.data.unreadAll();
                case "contacts" -> PhoneNet.incoming.size();
                case "facetime" -> FaceTime.missedBadge();
                case "chess" -> PhoneChess.waiting();
                default -> 0;
            };
            if (!this.editing) PhoneUi.badge(g, n, cx + size / 2 - 3, y + 3);
            if (label) {
                String name = g.fit(i.name, 44, 0.58f);
                g.textC(name, cx + 0.4f, y + size + 3.4f, 0x99000000, 0.58f);
                g.textC(name, cx, y + size + 3, 0xFFFFFFFF, 0.58f);
            }
        }

        /** Sideways offset of the pages while swiping (points), and how many pages there are. */
        private float slide, flick;
        private boolean swiping;
        private int pages = 1;

        void drag(PhoneScreen s, float dx, float dy) {
            // editing: pressing an app and moving picks it up
            if (this.editing && this.pressId != null && !this.swiping) {
                if (this.dragId == null) {
                    this.dragId = this.pressId;
                    this.dragFromDock = this.pressInDock;
                    s.cancelTap();
                }
                return;
            }
            // not editing yet, but held long enough on an app: it goes straight into your hand
            if (this.pages <= 1) return;
            if (!this.swiping && Math.abs(dx) < Math.abs(dy)) return; // up/down is not a page swipe
            this.swiping = true;
            float next = this.slide + dx;
            // pulling past the first / last page only gives a little
            if ((page == 0 && next > 0) || (page == this.pages - 1 && next < 0)) next = this.slide + dx * 0.3f;
            this.slide = Math.max(-PhoneGfx.W, Math.min(PhoneGfx.W, next));
            this.flick = dx / Math.max(0.004f, s.dt);
        }

        void release(PhoneScreen s) {
            if (this.dragId != null) {
                drop(s);
                this.dragId = null;
                this.pressId = null;
                return;
            }
            this.pressId = null;
            if (!this.swiping) return;
            this.swiping = false;
            boolean fast = Math.abs(this.flick) > 220f;
            if ((this.slide < -PhoneGfx.W * 0.25f || (fast && this.flick < 0 && this.slide < -6)) && page < this.pages - 1) {
                page++;
                this.slide += PhoneGfx.W; // the new page continues from where the finger left it
            } else if ((this.slide > PhoneGfx.W * 0.25f || (fast && this.flick > 0 && this.slide > 6)) && page > 0) {
                page--;
                this.slide -= PhoneGfx.W;
            }
            this.flick = 0;
        }

        /** Puts the app in your hand where it was let go: a place in the grid, or in the dock. */
        private void drop(PhoneScreen s) {
            PhoneData.Settings st = s.data.settings;
            String id = this.dragId;
            int target = this.lastTarget;
            synchronized (s.data) {
                List<String> grid = new ArrayList<>();
                for (Info i : APPS) if (installed(i.id) && !st.dock.contains(i.id)) grid.add(i.id);
                grid.sort(java.util.Comparator.comparingInt(a -> {
                    int k = st.order.indexOf(a);
                    return k < 0 ? 1000 + APPS.indexOf(info(a)) : k;
                }));
                grid.remove(id);
                st.dock.remove(id);
                if (this.lastOverDock && st.dock.size() < 4) st.dock.add(Math.max(0, Math.min(target, st.dock.size())), id);
                else grid.add(Math.max(0, Math.min(target < 0 ? grid.size() : target, grid.size())), id);
                st.order = new ArrayList<>(grid);
            }
            s.data.changed();
            this.lastTarget = -1;
        }


        /** Self-test: moves an app to a place in the grid or the dock, like a drag and drop would. */
        void testMove(String id, int target, boolean toDock) {
            this.dragId = id;
            this.lastTarget = target;
            this.lastOverDock = toDock;
            drop(PhoneScreen.current);
            this.dragId = null;
        }

        boolean swiping() {
            return this.swiping;
        }
    }

    // =================================================================== Call screen (over every app)

    static final class CallUi {
        static boolean minimized;

        static void render(PhoneScreen s, PhoneGfx g) {
            PhoneCall.State st = PhoneCall.state;
            String peer = PhoneCall.peer;
            String name = peer == null ? "" : s.data.name(peer);
            BufferedImageHolder.update();
            PhoneGfx.Tex video = PhoneCall.remoteWorldCam ? PhoneGfx.videoFrame(PhoneCall.remoteFrame) : null;
            if (video != null) {
                g.cover(video, 0, 0, PhoneGfx.W, PhoneGfx.H, 0xFFFFFFFF);
                g.gradient(0, 0, PhoneGfx.W, 90, 0xAA000000, 0x00000000);
                g.gradient(0, PhoneGfx.H - 110, PhoneGfx.W, 110, 0x00000000, 0xCC000000);
            } else {
                PhoneGfx.Tex wall = PhoneGfx.asset("wall_" + (s.data.settings.wallpaper.startsWith("photo:") ? "taiga" : s.data.settings.wallpaper) + ".jpg");
                if (wall != null) g.cover(wall, 0, 0, PhoneGfx.W, PhoneGfx.H, 0xFF4A4A4A);
                g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0x99000000);
                // the friend's skin face, lip-synced to their voice
                float hs = 84, hx = PhoneGfx.W / 2 - hs / 2, hy = 76;
                float lvl = st == PhoneCall.State.LIVE ? PhoneCall.peerLevel : 0f;
                float pulse = st == PhoneCall.State.INCOMING || st == PhoneCall.State.OUTGOING ? (float) (Math.sin(System.currentTimeMillis() / 260.0) * 0.5 + 0.5) : lvl;
                g.round(hx - 6 - pulse * 6, hy - 6 - pulse * 6, hs + 12 + pulse * 12, hs + 12 + pulse * 12, 10 + pulse * 4, PhoneGfx.alpha(0xFFFFFFFF, 0.10f + pulse * 0.15f));
                g.head(peer, name, hx, hy, hs);
                if (lvl > 0.04f) {
                    float mw = hs * 0.32f, mh = hs / 8f * Math.min(1.6f, 0.4f + lvl * 3f);
                    g.rect(PhoneGfx.W / 2 - mw / 2, hy + hs * 0.70f, mw, mh, 0xFF3A1E16);
                }
                if (PhoneCall.remoteMuted && st == PhoneCall.State.LIVE) PhoneUi.glyph(g, "micoff", hx + hs - 4, hy + hs - 4, 12, 0xFFFF453A);
            }
            g.textC(g.fit(name, PhoneGfx.W - 20, 1.25f), PhoneGfx.W / 2, 30, 0xFFFFFFFF, 1.25f);
            String sub = switch (st) {
                case OUTGOING -> PhoneCall.video ? "FaceTime..." : "Calling...";
                case INCOMING -> PhoneCall.video ? "FaceTime call" : "Hook call";
                case LIVE -> String.format("%02d:%02d", PhoneCall.seconds() / 60, PhoneCall.seconds() % 60) + (PhoneDirect.direct() ? "  ·  HD direct" : "");
                case ENDED -> PhoneCall.endReason;
                default -> "";
            };
            g.textC(sub, PhoneGfx.W / 2, 50, 0xCCFFFFFF, 0.78f);
            if (st == PhoneCall.State.LIVE || st == PhoneCall.State.ENDED) {
                PhoneUi.glyph(g, "lock", PhoneGfx.W / 2 - 34, 63, 6, 0x88FFFFFF);
                g.text("End-to-end encrypted", PhoneGfx.W / 2 - 25, 63.5f, 0x88FFFFFF, 0.55f);
            }
            if (PhoneCall.micProblem != null && st == PhoneCall.State.LIVE) g.textC(g.fit(PhoneCall.micProblem, PhoneGfx.W - 16, 0.55f), PhoneGfx.W / 2, 178, 0xFFFFB340, 0.55f);
            float by = PhoneGfx.H - 70;
            if (st == PhoneCall.State.INCOMING) {
                round(s, g, PhoneGfx.W / 2 - 52, by, 0xFFFF3B30, "end", "Decline", PhoneCall::decline);
                round(s, g, PhoneGfx.W / 2 + 52, by, 0xFF34C759, PhoneCall.video ? "video" : "phone", "Accept", PhoneCall::accept);
            } else if (st == PhoneCall.State.OUTGOING || st == PhoneCall.State.LIVE) {
                if (st == PhoneCall.State.LIVE) {
                    round(s, g, PhoneGfx.W / 2 - 58, by - 58, PhoneCall.muted ? 0xFFFFFFFF : 0x55FFFFFF, PhoneCall.muted ? "micoff" : "mic", "Mute", PhoneCall::toggleMute);
                    round(s, g, PhoneGfx.W / 2, by - 58, PhoneCall.worldCam ? 0xFFFFFFFF : 0x55FFFFFF, "video", "World cam", PhoneCall::toggleWorldCam);
                    round(s, g, PhoneGfx.W / 2 + 58, by - 58, PhoneCall.speaker ? 0xFFFFFFFF : 0x55FFFFFF, "speaker", "Speaker", () -> PhoneCall.speaker = !PhoneCall.speaker);
                }
                round(s, g, PhoneGfx.W / 2, by, 0xFFFF3B30, "end", "End", PhoneCall::hangUp);
                PhoneUi.iconButton(s, g, "down", 10, 22, 9, 0xCCFFFFFF, () -> minimized = true);
            }
            // your own picture in the corner
            if (st == PhoneCall.State.LIVE) {
                float px = PhoneGfx.W - 44, py = 74;
                g.round(px - 1, py - 1, 36, 36, 6, 0x66FFFFFF);
                g.head(PhoneNet.meUuid, PhoneNet.meName, px, py, 34);
                if (PhoneCall.myLevel > 0.05f && !PhoneCall.muted) g.rect(px + 11, py + 24, 12, 3 + PhoneCall.myLevel * 4, 0xFF3A1E16);
                if (PhoneCall.worldCam) g.text("LIVE", px + 2, py + 2, 0xFFFF3B30, 0.5f);
            }
        }

        private static void round(PhoneScreen s, PhoneGfx g, float cx, float cy, int color, String glyph, String label, Runnable r) {
            boolean h = s.hit(cx - 18, cy - 18, 36, 36, r);
            g.circle(cx, cy, h ? 19 : 18, color);
            int gc = (color & 0xFFFFFF) == 0xFFFFFF && (color >>> 24) == 0xFF ? 0xFF111111 : 0xFFFFFFFF;
            PhoneUi.glyph(g, glyph, cx - 7, cy - 7, 14, gc);
            g.textC(label, cx, cy + 22, 0xDDFFFFFF, 0.6f);
        }

        /** Small green pill at the top while the call screen is minimized. */
        static void pill(PhoneScreen s, PhoneGfx g) {
            String name = PhoneCall.peer == null ? "" : s.data.name(PhoneCall.peer);
            String t = PhoneCall.state == PhoneCall.State.LIVE ? String.format("%02d:%02d", PhoneCall.seconds() / 60, PhoneCall.seconds() % 60) : "...";
            s.hit(PhoneGfx.W / 2 - 22, 1, 44, 13, () -> minimized = false);
            if (PhoneCall.state == PhoneCall.State.INCOMING) minimized = false;
        }
    }

    /** Lets the call screen upload the newest video frame on the render thread. */
    static final class BufferedImageHolder {
        static void update() {
            if (PhoneCall.remoteFrame != null && System.currentTimeMillis() - PhoneCall.remoteFrameAt > 3000L) PhoneCall.remoteFrame = null;
        }
    }

    // =================================================================== Messages

    static final class Messages extends App {
        String chat;
        boolean picking, pickPhoto;
        final PhoneUi.Field input = new PhoneUi.Field("Message", null);
        private int lastCount = -1;
        private Path viewing;
        /** New group: its name and who is picked. */
        boolean creating;
        final PhoneUi.Field groupName = new PhoneUi.Field("Group name", null);
        final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<>();
        /** Group info page (and its "add people" picker). */
        boolean info, adding, confirmLeave;
        final PhoneUi.Field rename = new PhoneUi.Field("Group name", null);
        /** The message whose reaction bar is open. */
        PhoneData.Msg reactFor;
        private String recNote;
        private long recNoteAt;

        Messages() {
            this.input.max = 1500;
            this.input.submit = v -> send();
            this.groupName.max = 40;
            this.rename.max = 40;
        }

        @Override
        void opened(PhoneScreen s) {
            if (this.chat != null) s.focus = this.input;
        }

        @Override
        void closed() {
            if (PhoneVoice.recording) PhoneVoice.cancel();
            PhoneVoice.stopPlay();
        }

        private void send() {
            String v = this.input.value().trim();
            if (v.isEmpty() || this.chat == null) return;
            PhoneNet.sendText(this.chat, v);
            this.input.set("");
            PhoneSounds.tap();
            this.lastCount = -1;
        }

        @Override
        boolean back(PhoneScreen s) {
            if (this.reactFor != null) {
                this.reactFor = null;
                return true;
            }
            if (PhoneVoice.recording) {
                PhoneVoice.cancel();
                return true;
            }
            if (this.viewing != null) {
                this.viewing = null;
                return true;
            }
            if (this.pickPhoto) {
                this.pickPhoto = false;
                return true;
            }
            if (this.adding) {
                this.adding = false;
                this.picked.clear();
                return true;
            }
            if (this.info) {
                this.info = false;
                this.confirmLeave = false;
                s.focus = this.input;
                return true;
            }
            if (this.creating) {
                this.creating = false;
                s.focus = null;
                return true;
            }
            if (this.picking) {
                this.picking = false;
                return true;
            }
            if (this.chat != null) {
                this.chat = null;
                s.focus = null;
                this.sc.off = 0;
                PhoneVoice.stopPlay();
                return true;
            }
            return false;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, s.bg());
            if (this.viewing != null) {
                Gallery.viewer(s, g, this.viewing, () -> this.viewing = null);
                return;
            }
            if (this.chat != null && this.info) {
                if (this.adding) addPeople(s, g);
                else groupInfo(s, g);
                return;
            }
            if (this.chat != null) {
                chat(s, g);
                return;
            }
            if (this.creating) {
                newGroup(s, g);
                return;
            }
            if (this.picking) {
                pick(s, g);
                return;
            }
            this.sc.update(s.dt, contentH(), PhoneGfx.H - 20);
            this.sc.top = -1;
            g.clip(0, 18, PhoneGfx.W, PhoneGfx.H - 18);
            float y = PhoneUi.largeTitle(s, g, "Messages", 0) - this.sc.off;
            PhoneUi.iconButton(s, g, "edit", PhoneGfx.W - 21, 25 - this.sc.off, 11, s.accent(), () -> this.picking = true);
            List<String> order = conversations();
            if (order.isEmpty()) {
                g.textC("No messages yet", PhoneGfx.W / 2, y + 40, s.sub(), 0.8f);
                g.textC("Tap the pencil to write a friend", PhoneGfx.W / 2, y + 54, s.sub(), 0.65f);
            }
            for (String u : order) {
                List<PhoneData.Msg> c;
                synchronized (s.data) {
                    c = new ArrayList<>(s.data.chat(u));
                }
                PhoneData.Msg last = c.isEmpty() ? null : c.get(c.size() - 1);
                boolean h = s.hit(0, y, PhoneGfx.W, 38, () -> openChat(s, u));
                if (h) g.rect(0, y, PhoneGfx.W, 38, s.sep());
                int unread = s.data.unread(u);
                if (unread > 0) g.circle(5, y + 19, 2.6f, s.accent());
                avatar(s, g, u, 11, y + 7, 24);
                g.text(g.fit(s.data.name(u), 100, 0.85f), 41, y + 7, s.fg(), 0.85f);
                if (last != null) {
                    g.textR(PhoneUi.ago(last.at), PhoneGfx.W - 8, y + 8, s.sub(), 0.6f);
                    String pv = preview(last);
                    if (PhoneData.isGroup(u) && !last.mine && last.from != null && !"notice".equals(last.kind)) pv = s.data.name(last.from) + ": " + pv;
                    g.text(g.fit(pv, PhoneGfx.W - 52, 0.68f), 41, y + 21, unread > 0 ? s.fg() : s.sub(), 0.68f);
                }
                PhoneUi.rowSep(s, g, 41, y + 37.5f);
                y += 38;
            }
            g.unclip();
            g.rect(0, 0, PhoneGfx.W, 18, s.bg());
        }

        /** A friend's face, or for a group a round badge with the group symbol in its own colour. */
        static void avatar(PhoneScreen s, PhoneGfx g, String chat, float x, float y, float size) {
            if (PhoneData.isGroup(chat)) {
                int hash = s.data.name(chat).hashCode() ^ chat.hashCode();
                int c1 = 0xFF000000 | (java.awt.Color.HSBtoRGB((hash & 0xFF) / 255f, 0.55f, 0.85f) & 0xFFFFFF);
                g.circle(x + size / 2, y + size / 2, size / 2, c1);
                g.circle(x + size / 2, y + size / 2 - size * 0.08f, size * 0.42f, 0x22FFFFFF);
                PhoneUi.glyph(g, "group", x + size * 0.2f, y + size * 0.2f, size * 0.6f, 0xFFFFFFFF);
            } else {
                g.headRound(chat, s.data.name(chat), x, y, size);
            }
        }

        private float contentH() {
            return 60 + conversations().size() * 38;
        }

        private List<String> conversations() {
            PhoneData d = PhoneData.get();
            List<String> out = new ArrayList<>();
            synchronized (d) {
                for (var e : d.chats.entrySet()) {
                    if (e.getValue().isEmpty()) continue;
                    if (PhoneData.isGroup(e.getKey()) && d.group(e.getKey()) == null) continue;
                    out.add(e.getKey());
                }
            }
            out.sort((a, b) -> Long.compare(lastAt(b), lastAt(a)));
            return out;
        }

        private static long lastAt(String u) {
            List<PhoneData.Msg> c = PhoneData.get().chat(u);
            return c.isEmpty() ? 0 : c.get(c.size() - 1).at;
        }

        static String preview(PhoneData.Msg m) {
            String p = switch (m.kind) {
                case "image" -> "Photo";
                case "missed" -> "Missed call";
                case "waypoint" -> "Waypoint";
                case "voice" -> "Voice message (" + PhoneVoice.clock(m.secs) + ")";
                case "chess" -> m.mine ? "Chess invite" : "Wants to play chess";
                default -> m.text.replace('\n', ' ');
            };
            return (m.mine && !"notice".equals(m.kind) ? "You: " : "") + p;
        }

        void openChat(PhoneScreen s, String u) {
            this.chat = u;
            this.picking = false;
            this.creating = false;
            this.info = false;
            this.reactFor = null;
            this.lastCount = -1;
            s.focus = this.input;
        }

        private void pick(PhoneScreen s, PhoneGfx g) {
            PhoneUi.navBar(s, g, "New message", "Back", () -> this.picking = false);
            float y = 44;
            if (PhoneNet.friends.isEmpty()) {
                g.textC("No friends yet", PhoneGfx.W / 2, 80, s.sub(), 0.8f);
                PhoneUi.button(s, g, 40, 100, 100, 20, "Open Contacts", s.accent(), 0xFFFFFFFF, () -> s.launch(create("contacts"), 90, 110));
                return;
            }
            // a new group first, then every friend
            boolean hg = s.hit(0, y, PhoneGfx.W, 30, () -> {
                this.creating = true;
                this.picked.clear();
                this.groupName.set("");
                s.focus = this.groupName;
            });
            if (hg) g.rect(0, y, PhoneGfx.W, 30, s.sep());
            g.circle(20, y + 15, 10, s.accent());
            PhoneUi.glyph(g, "group", 14, y + 9, 12, 0xFFFFFFFF);
            g.text("New group", 36, y + 15 - g.th(0.8f) / 2, s.accent(), 0.8f);
            PhoneUi.rowSep(s, g, 36, y + 29.5f);
            y += 30;
            for (PhoneNet.Friend f : PhoneNet.friends) {
                boolean h = s.hit(0, y, PhoneGfx.W, 30, () -> openChat(s, f.uuid()));
                if (h) g.rect(0, y, PhoneGfx.W, 30, s.sep());
                g.headRound(f.uuid(), f.name(), 10, y + 5, 20);
                g.text(f.name(), 36, y + 15 - g.th(0.8f) / 2, s.fg(), 0.8f);
                if (f.online()) g.textR("online", PhoneGfx.W - 10, y + 15 - g.th(0.6f) / 2, 0xFF34C759, 0.6f);
                y += 30;
            }
        }

        /** New group: a name and up to 11 friends. */
        private void newGroup(PhoneScreen s, PhoneGfx g) {
            PhoneUi.navBar(s, g, "New group", "Back", () -> back(s));
            boolean can = !this.picked.isEmpty();
            float cw = g.tw("Create", 0.8f);
            boolean hc = can && s.hit(PhoneGfx.W - cw - 14, 14, cw + 12, 22, () -> {
                String c = PhoneNet.createGroup(this.groupName.value(), new ArrayList<>(this.picked));
                if (c != null) openChat(s, c);
            });
            g.text("Create", PhoneGfx.W - cw - 8, 21.5f, can ? (hc ? PhoneGfx.mix(s.accent(), 0xFFFFFFFF, 0.3f) : s.accent()) : s.sub(), 0.8f);
            float y = 44;
            this.groupName.render(s, g, 10, y, PhoneGfx.W - 20, 22, 0.75f);
            y += 30;
            g.text("ADD FRIENDS  " + this.picked.size() + " / " + (PhoneNet.GROUP_MAX - 1), 12, y, s.sub(), 0.55f);
            y += 10;
            float listTop = y;
            this.sc.update(s.dt, PhoneNet.friends.size() * 28 + 8, PhoneGfx.H - listTop - 8);
            this.sc.top = listTop;
            g.clip(0, listTop, PhoneGfx.W, PhoneGfx.H - listTop - 8);
            y -= this.sc.off;
            for (PhoneNet.Friend f : PhoneNet.friends) {
                boolean on = this.picked.contains(f.uuid());
                boolean h = s.hit(0, y, PhoneGfx.W, 28, () -> {
                    if (!this.picked.remove(f.uuid()) && this.picked.size() < PhoneNet.GROUP_MAX - 1) this.picked.add(f.uuid());
                });
                if (h) g.rect(0, y, PhoneGfx.W, 28, s.sep());
                g.headRound(f.uuid(), f.name(), 10, y + 4, 20);
                g.text(f.name(), 36, y + 14 - g.th(0.8f) / 2, s.fg(), 0.8f);
                checkCircle(s, g, PhoneGfx.W - 22, y + 7, on);
                y += 28;
            }
            g.unclip();
            if (PhoneNet.friends.isEmpty()) g.textC("Add friends in Contacts first", PhoneGfx.W / 2, listTop + 30, s.sub(), 0.65f);
        }

        private static void checkCircle(PhoneScreen s, PhoneGfx g, float x, float y, boolean on) {
            if (on) {
                g.circle(x + 7, y + 7, 7, s.accent());
                PhoneUi.glyph(g, "check", x + 3, y + 3, 8, 0xFFFFFFFF);
            } else {
                g.ring(x, y, 14, 14, 7, 0.8f, s.dark() ? 0x66FFFFFF : 0x55000000);
            }
        }

        /** Group info: its name, who is in it, add people, leave. */
        private void groupInfo(PhoneScreen s, PhoneGfx g) {
            PhoneData.Group gr = s.data.group(this.chat);
            PhoneUi.navBar(s, g, "Group info", "Chat", () -> back(s));
            if (gr == null) {
                this.info = false;
                return;
            }
            List<String> members;
            synchronized (s.data) {
                members = new ArrayList<>(gr.members);
            }
            float y = 44;
            avatar(s, g, this.chat, PhoneGfx.W / 2 - 20, y, 40);
            y += 46;
            if (s.focus != this.rename && !this.rename.value().equals(gr.name) && this.rename.value().isEmpty()) this.rename.set(gr.name);
            this.rename.submit = v -> {
                PhoneNet.renameGroup(this.chat, v);
                s.focus = null;
            };
            this.rename.render(s, g, 10, y, PhoneGfx.W - 62, 22, 0.75f);
            boolean changed = !this.rename.value().isBlank() && !this.rename.value().trim().equals(gr.name);
            PhoneUi.button(s, g, PhoneGfx.W - 48, y + 1, 38, 20, "Save", changed ? s.accent() : (s.dark() ? 0xFF3A3B43 : 0xFFD0D0D6), 0xFFFFFFFF, () -> {
                if (changed) {
                    PhoneNet.renameGroup(this.chat, this.rename.value());
                    s.focus = null;
                }
            });
            y += 30;
            g.text(members.size() + " MEMBERS", 12, y, s.sub(), 0.55f);
            y += 10;
            float listTop = y, bottomH = 58;
            this.sc.update(s.dt, members.size() * 26 + 6, PhoneGfx.H - listTop - bottomH);
            this.sc.top = listTop;
            g.clip(0, listTop, PhoneGfx.W, PhoneGfx.H - listTop - bottomH);
            float ly = y - this.sc.off;
            for (String u : members) {
                boolean me = u.equals(PhoneNet.meUuid);
                g.headRound(u, me ? PhoneNet.meName : s.data.name(u), 10, ly + 3, 20);
                g.text(g.fit(me ? "You" : s.data.name(u), PhoneGfx.W - 110, 0.75f), 36, ly + 13 - g.th(0.75f) / 2, s.fg(), 0.75f);
                String tag = me ? "" : u.equals(gr.owner) ? "Creator" : PhoneNet.friend(u) == null ? "Not your friend" : "";
                if (u.equals(gr.owner) && me) tag = "Creator";
                if (!tag.isEmpty()) g.textR(tag, PhoneGfx.W - 10, ly + 13 - g.th(0.55f) / 2, PhoneNet.friend(u) == null && !me && !u.equals(gr.owner) ? 0xFFFF9F0A : s.sub(), 0.55f);
                PhoneUi.rowSep(s, g, 36, ly + 25.5f);
                ly += 26;
            }
            g.unclip();
            float by = PhoneGfx.H - bottomH + 6;
            boolean full = members.size() >= PhoneNet.GROUP_MAX;
            PhoneUi.button(s, g, 10, by, PhoneGfx.W - 20, 20, full ? "Group is full (" + PhoneNet.GROUP_MAX + ")" : "Add people", full ? (s.dark() ? 0xFF3A3B43 : 0xFFD0D0D6) : s.accent(), 0xFFFFFFFF, () -> {
                if (!full) {
                    this.adding = true;
                    this.picked.clear();
                }
            });
            if (this.confirmLeave) {
                PhoneUi.button(s, g, 10, by + 24, (PhoneGfx.W - 26) / 2, 20, "Cancel", s.dark() ? 0xFF3A3B43 : 0xFFD0D0D6, s.fg(), () -> this.confirmLeave = false);
                PhoneUi.button(s, g, 16 + (PhoneGfx.W - 26) / 2, by + 24, (PhoneGfx.W - 26) / 2, 20, "Leave", 0xFFFF3B30, 0xFFFFFFFF, () -> {
                    PhoneNet.leaveGroup(this.chat);
                    this.info = false;
                    this.confirmLeave = false;
                    this.chat = null;
                    s.focus = null;
                });
            } else {
                PhoneUi.button(s, g, 10, by + 24, PhoneGfx.W - 20, 20, "Leave group", s.dark() ? 0xFF2C1A1C : 0xFFFFE5E3, 0xFFFF453A, () -> this.confirmLeave = true);
            }
        }

        private void addPeople(PhoneScreen s, PhoneGfx g) {
            PhoneData.Group gr = s.data.group(this.chat);
            PhoneUi.navBar(s, g, "Add people", "Back", () -> back(s));
            if (gr == null) return;
            int room = PhoneNet.GROUP_MAX - gr.members.size();
            boolean can = !this.picked.isEmpty();
            float cw = g.tw("Add", 0.8f);
            boolean hc = can && s.hit(PhoneGfx.W - cw - 14, 14, cw + 12, 22, () -> {
                PhoneNet.addToGroup(this.chat, new ArrayList<>(this.picked));
                this.adding = false;
                this.picked.clear();
            });
            g.text("Add", PhoneGfx.W - cw - 8, 21.5f, can ? (hc ? PhoneGfx.mix(s.accent(), 0xFFFFFFFF, 0.3f) : s.accent()) : s.sub(), 0.8f);
            float y = 44;
            int n = 0;
            for (PhoneNet.Friend f : PhoneNet.friends) {
                if (gr.members.contains(f.uuid())) continue;
                n++;
                boolean on = this.picked.contains(f.uuid());
                boolean h = s.hit(0, y, PhoneGfx.W, 28, () -> {
                    if (!this.picked.remove(f.uuid()) && this.picked.size() < room) this.picked.add(f.uuid());
                });
                if (h) g.rect(0, y, PhoneGfx.W, 28, s.sep());
                g.headRound(f.uuid(), f.name(), 10, y + 4, 20);
                g.text(f.name(), 36, y + 14 - g.th(0.8f) / 2, s.fg(), 0.8f);
                checkCircle(s, g, PhoneGfx.W - 22, y + 7, on);
                y += 28;
            }
            if (n == 0) g.textC("All your friends are in it", PhoneGfx.W / 2, 80, s.sub(), 0.7f);
        }

        // ------------------------------------------------------------------ the chat

        private static final float REACT_H = 11;

        private void chat(PhoneScreen s, PhoneGfx g) {
            String u = this.chat;
            PhoneData d = s.data;
            d.markRead(u);
            boolean group = PhoneData.isGroup(u);
            PhoneData.Group gr = d.group(u);
            PhoneNet.Friend f = group ? null : PhoneNet.friend(u);
            List<PhoneData.Msg> msgs;
            synchronized (d) {
                msgs = new ArrayList<>(d.chat(u));
            }
            float inputH = 32;
            float top = 52, bottom = PhoneGfx.H - inputH - 6;
            // measure
            float maxW = PhoneGfx.W * 0.68f;
            float indent = group ? 17 : 0;
            List<float[]> boxes = new ArrayList<>();
            List<List<String>> lines = new ArrayList<>();
            float y = 6;
            long prev = 0;
            String prevFrom = null;
            for (PhoneData.Msg m : msgs) {
                if (m.at - prev > 15 * 60_000L) {
                    y += 14;
                    prevFrom = null;
                }
                prev = m.at;
                List<String> ls;
                float w, h;
                if ("image".equals(m.kind)) {
                    ls = List.of();
                    w = 90;
                    h = 90;
                } else if ("waypoint".equals(m.kind) && m.wp != null) {
                    ls = List.of();
                    w = maxW;
                    h = 52;
                } else if ("chess".equals(m.kind)) {
                    ls = List.of();
                    w = maxW;
                    h = 48;
                } else if ("voice".equals(m.kind)) {
                    ls = List.of();
                    w = Math.min(maxW, 104 + Math.min(20, m.secs));
                    h = 28;
                } else if ("notice".equals(m.kind) || "missed".equals(m.kind)) {
                    ls = g.wrap(m.kind.equals("missed") ? (m.mine ? "You missed their call" : "Missed call") : m.text, PhoneGfx.W - 40, 0.6f);
                    w = PhoneGfx.W - 30;
                    h = ls.size() * (g.th(0.6f) + 2) + 6;
                } else {
                    ls = g.wrap(m.text, maxW - 12 - indent, 0.75f);
                    float tw = 0;
                    for (String l : ls) tw = Math.max(tw, g.tw(l, 0.75f));
                    w = tw + 12;
                    h = ls.size() * (g.th(0.75f) + 2.5f) + 7;
                }
                boolean notice = "notice".equals(m.kind) || "missed".equals(m.kind);
                // in groups: the writer's name over the first of their messages in a row
                float label = group && !m.mine && !notice && m.from != null && !m.from.equals(prevFrom) ? 10 : 0;
                prevFrom = notice ? null : m.mine ? "me" : m.from;
                y += label;
                float rh = m.reacts != null && !m.reacts.isEmpty() ? REACT_H : 0;
                boxes.add(new float[]{y, w, h, label, rh});
                lines.add(ls);
                y += h + 3 + rh;
            }
            float content = y + 14;
            if (msgs.size() != this.lastCount) {
                this.sc.update(0, content, bottom - top);
                this.sc.toBottom();
                this.lastCount = msgs.size();
            }
            this.sc.update(s.dt, content, bottom - top);
            this.sc.top = top;
            g.clip(0, top, PhoneGfx.W, bottom - top);
            float oy = top - this.sc.off;
            prev = 0;
            int lastMine = -1;
            for (int i = 0; i < msgs.size(); i++) if (msgs.get(i).mine) lastMine = i;
            float[] reactBox = null;
            for (int i = 0; i < msgs.size(); i++) {
                PhoneData.Msg m = msgs.get(i);
                float[] b = boxes.get(i);
                float by = oy + b[0];
                if (m.at - prev > 15 * 60_000L) g.textC(stamp(m.at), PhoneGfx.W / 2, by - b[3] - 11, s.sub(), 0.55f);
                prev = m.at;
                if (by > bottom + 10 || by + b[2] + b[4] < top - 10) continue;
                if ("notice".equals(m.kind) || "missed".equals(m.kind)) {
                    float ly = by + 3;
                    for (String l : lines.get(i)) {
                        g.textC(l, PhoneGfx.W / 2, ly, "missed".equals(m.kind) ? 0xFFFF453A : s.sub(), 0.6f);
                        ly += g.th(0.6f) + 2;
                    }
                    continue;
                }
                float bx = m.mine ? PhoneGfx.W - 8 - b[1] : 8 + (group ? indent : 0);
                if (group && !m.mine && m.from != null) {
                    if (b[3] > 0) g.text(g.fit(d.name(m.from), PhoneGfx.W - 40, 0.55f), bx + 3, by - 8.5f, nameColour(m.from), 0.55f);
                    // the writer's face beside the last bubble of their run
                    boolean lastOfRun = i + 1 >= msgs.size() || boxes.get(i + 1)[3] > 0 || msgs.get(i + 1).mine || !m.from.equals(msgs.get(i + 1).from);
                    if (lastOfRun) g.headRound(m.from, d.name(m.from), 6, by + b[2] - 13, 13);
                }
                int bc = m.mine ? ("score".equals(m.kind) ? 0xFFFF9F0A : s.accent()) : (s.dark() ? 0xFF2C2D35 : 0xFFE9E9EE);
                int tc = m.mine ? 0xFFFFFFFF : s.fg();
                if ("waypoint".equals(m.kind) && m.wp != null) {
                    waypointCard(s, g, m, bx, by, b[1], b[2]);
                } else if ("chess".equals(m.kind)) {
                    chessCard(s, g, m, bx, by, b[1], b[2]);
                } else if ("image".equals(m.kind)) {
                    Path file = m.img == null ? null : PhoneData.photos().resolve(m.img);
                    PhoneGfx.Tex t = file != null && Files.exists(file) ? PhoneGfx.photo(file, 256) : null;
                    g.round(bx - 1, by - 1, b[1] + 2, b[2] + 2, 8, bc);
                    if (t != null) g.cover(t, bx, by, b[1], b[2], 0xFFFFFFFF);
                    else g.textC("Photo", bx + b[1] / 2, by + b[2] / 2 - 3, tc, 0.65f);
                    if (file != null) s.hit(bx, by, b[1], b[2], () -> this.viewing = file);
                } else if ("voice".equals(m.kind)) {
                    voiceBubble(s, g, m, bx, by, b[1], b[2], bc, tc);
                } else {
                    g.round(bx, by, b[1], b[2], 7, bc);
                    float ly = by + 4;
                    for (String l : lines.get(i)) {
                        g.text(l, bx + 6, ly, tc, 0.75f);
                        ly += g.th(0.75f) + 2.5f;
                    }
                    s.hit(bx, by, b[1], b[2], () -> this.reactFor = this.reactFor == m ? null : m);
                }
                // hover: a small smiley beside the bubble opens the reactions
                boolean mineSide = m.mine;
                float smx = mineSide ? bx - 15 : bx + b[1] + 3;
                if (m.key() != null && (s.over(bx, by, b[1], b[2]) || s.over(smx - 2, by, 16, b[2]) || this.reactFor == m)) {
                    boolean hs = s.hit(smx - 2, by + b[2] / 2 - 7, 16, 14, () -> this.reactFor = this.reactFor == m ? null : m);
                    PhoneUi.glyph(g, "smile", smx, by + b[2] / 2 - 5.5f, 11, hs || this.reactFor == m ? s.accent() : PhoneGfx.alpha(s.sub(), 0.8f));
                }
                if (b[4] > 0) reactions(s, g, m, bx, by + b[2], b[1]);
                if (this.reactFor == m) reactBox = new float[]{bx, by, b[1], b[2]};
                if (i == lastMine || m.state == 2) {
                    String st = switch (m.state) {
                        case 0 -> "Sending...";
                        case 2 -> "Not delivered - tap to retry";
                        default -> "Delivered";
                    };
                    float sy = by + b[2] + 1.5f + b[4];
                    g.textR(st, PhoneGfx.W - 9, sy, m.state == 2 ? 0xFFFF453A : s.sub(), 0.5f);
                    if (m.state == 2) s.hit(PhoneGfx.W - 120, sy - 2, 112, 10, () -> PhoneNet.retry(u, m));
                }
            }
            if (msgs.isEmpty() || msgs.size() == 1 && "notice".equals(msgs.get(0).kind) && group) {
                float ty = top + (msgs.isEmpty() ? 40 : 60);
                g.textC(group ? "Say hi to everyone" : "Say hi to " + d.name(u), PhoneGfx.W / 2, ty, s.sub(), 0.7f);
                PhoneUi.glyph(g, "lock", PhoneGfx.W / 2 - 4, ty + 16, 8, s.sub());
                g.textC("Messages are end-to-end encrypted.", PhoneGfx.W / 2, ty + 28, s.sub(), 0.55f);
                g.textC(group ? "Only the members can read them." : "Only you and " + d.name(u) + " can read them.", PhoneGfx.W / 2, ty + 38, s.sub(), 0.55f);
            }
            g.unclip();
            // the reaction bar over everything
            if (this.reactFor != null && reactBox != null) reactionBar(s, g, u, reactBox, top);
            else if (reactBox == null) this.reactFor = null;
            // header
            g.rect(0, 0, PhoneGfx.W, 50, s.dark() ? 0xF0141519 : 0xF2F7F7FA);
            g.rect(0, 50, PhoneGfx.W, 0.6f, s.sep());
            boolean hb = s.hit(0, 16, 30, 30, () -> back(s));
            PhoneUi.glyph(g, "back", 6, 25, 10, hb ? PhoneGfx.mix(s.accent(), 0xFFFFFFFF, 0.3f) : s.accent());
            if (group) {
                boolean hi = s.hit(PhoneGfx.W / 2 - 50, 15, 100, 34, () -> {
                    this.info = true;
                    this.reactFor = null;
                    this.rename.set(gr == null ? "" : gr.name);
                    s.focus = null;
                });
                avatar(s, g, u, PhoneGfx.W / 2 - 9, 17, 18);
                g.textC(g.fit(d.name(u), 110, 0.62f), PhoneGfx.W / 2, 38, hi ? s.accent() : s.fg(), 0.62f);
                PhoneUi.iconButton(s, g, "info", PhoneGfx.W - 22, 24, 11, s.accent(), () -> {
                    this.info = true;
                    this.reactFor = null;
                    this.rename.set(gr == null ? "" : gr.name);
                    s.focus = null;
                });
            } else {
                g.headRound(u, d.name(u), PhoneGfx.W / 2 - 9, 17, 18);
                if (f != null && f.online()) g.circle(PhoneGfx.W / 2 + 8, 34, 2.6f, 0xFF34C759);
                g.textC(g.fit(d.name(u), 110, 0.62f), PhoneGfx.W / 2, 38, s.fg(), 0.62f);
                PhoneUi.iconButton(s, g, "video", PhoneGfx.W - 23, 23, 12, s.accent(), () -> startCall(s, u, true));
                PhoneUi.iconButton(s, g, "phone", PhoneGfx.W - 43, 23, 11, s.accent(), () -> startCall(s, u, false));
            }
            if (f != null && f.keyChanged()) {
                g.rect(0, 51, PhoneGfx.W, 12, 0xFFFFCC00);
                g.textC("Security code changed - check in Contacts", PhoneGfx.W / 2, 53, 0xFF222222, 0.5f);
                s.hit(0, 51, PhoneGfx.W, 12, () -> {
                    Contacts c = new Contacts();
                    c.detail = u;
                    s.launch(c, PhoneGfx.W / 2, 57);
                });
            }
            // input bar
            float iy = PhoneGfx.H - inputH;
            g.rect(0, iy - 4, PhoneGfx.W, inputH + 4, s.dark() ? 0xF0141519 : 0xF2F7F7FA);
            g.rect(0, iy - 4, PhoneGfx.W, 0.5f, s.sep());
            boolean canWrite = group ? gr != null : f != null;
            if (!canWrite) {
                g.textC(group ? "You are not in this group anymore" : "You are no longer friends", PhoneGfx.W / 2, iy + 10, s.sub(), 0.65f);
            } else if (PhoneVoice.recording || PhoneVoice.full) {
                recordBar(s, g, u, iy);
            } else {
                PhoneUi.iconButton(s, g, "photo", 7, iy + 7, 12, s.accent(), () -> this.pickPhoto = !this.pickPhoto);
                this.input.render(s, g, 25, iy + 2, PhoneGfx.W - 51, 22, 0.75f);
                boolean typed = !this.input.value().isBlank();
                float cx = PhoneGfx.W - 14, cy = iy + 13;
                if (typed) {
                    boolean h = s.hit(PhoneGfx.W - 24, iy + 3, 20, 20, this::send);
                    g.circle(cx, cy, 9, h ? PhoneGfx.mix(s.accent(), 0xFFFFFFFF, 0.2f) : s.accent());
                    PhoneUi.glyph(g, "send", cx - 5, cy - 5, 10, 0xFFFFFFFF);
                } else {
                    // nothing typed: the button records a voice message
                    boolean h = s.hit(PhoneGfx.W - 24, iy + 3, 20, 20, () -> {
                        if (PhoneCall.busy()) note("Not during a call");
                        else if (!PhoneVoice.start()) note("Can't record right now");
                        else {
                            PhoneVoice.stopPlay();
                            s.focus = null;
                        }
                    });
                    g.circle(cx, cy, 9, h ? (s.dark() ? 0xFF3A3B43 : 0xFFD8D8DE) : 0x00000000);
                    PhoneUi.glyph(g, "mic", cx - 6, cy - 6, 12, s.accent());
                }
                if (this.recNote != null && System.currentTimeMillis() - this.recNoteAt < 2500L) {
                    float nw = g.tw(this.recNote, 0.55f) + 12;
                    g.round(PhoneGfx.W / 2 - nw / 2, iy - 18, nw, 12, 3, 0xEE1C1D24);
                    g.textC(this.recNote, PhoneGfx.W / 2, iy - 12 - g.th(0.55f) / 2, 0xFFFFFFFF, 0.55f);
                }
            }
            if (PhoneVoice.problem != null && !PhoneVoice.recording) {
                note(PhoneVoice.problem);
                PhoneVoice.problem = null;
            }
            if (this.pickPhoto) photoSheet(s, g, u);
        }

        private void note(String text) {
            this.recNote = text;
            this.recNoteAt = System.currentTimeMillis();
        }

        /** Recording: a red dot, the time, the live waveform; trash throws it away, the arrow sends it. */
        private void recordBar(PhoneScreen s, PhoneGfx g, String chat, float iy) {
            float secs = PhoneVoice.recSeconds();
            if (PhoneVoice.full) {
                sendRecording(chat);
                return;
            }
            boolean ht = s.hit(3, iy + 3, 20, 20, PhoneVoice::cancel);
            PhoneUi.glyph(g, "trash", 7, iy + 6, 12, ht ? 0xFFFF6B5E : 0xFFFF453A);
            g.round(25, iy + 2, PhoneGfx.W - 51, 22, 11, s.dark() ? 0xFF22232A : 0xFFFFFFFF);
            float blink = (System.currentTimeMillis() / 500L) % 2 == 0 ? 1f : 0.35f;
            g.circle(33, iy + 13, 3, PhoneGfx.alpha(0xFFFF3B30, blink));
            g.text(PhoneVoice.clock(secs), 40, iy + 13 - g.th(0.68f) / 2, s.fg(), 0.68f);
            float wx = 40 + g.tw("0:00", 0.68f) + 6, ww = PhoneGfx.W - 51 + 25 - wx - 6;
            int n = Math.max(8, (int) (ww / 2.6f));
            synchronized (PhoneVoice.live) {
                for (int i = 0; i < n && i < PhoneVoice.live.length; i++) {
                    float lv = PhoneVoice.live[PhoneVoice.live.length - 1 - i];
                    float bh = 2 + lv * 13;
                    g.round(wx + ww - (i + 1) * 2.6f, iy + 13 - bh / 2, 1.5f, bh, 0.75f, PhoneGfx.alpha(s.accent(), 0.5f + lv * 0.5f));
                }
            }
            float cx = PhoneGfx.W - 14, cy = iy + 13;
            boolean h = s.hit(PhoneGfx.W - 24, iy + 3, 20, 20, () -> sendRecording(chat));
            g.circle(cx, cy, 9, h ? PhoneGfx.mix(s.accent(), 0xFFFFFFFF, 0.2f) : s.accent());
            PhoneUi.glyph(g, "send", cx - 5, cy - 5, 10, 0xFFFFFFFF);
            if (secs > PhoneVoice.MAX_SECS - 5) g.textC("Max " + PhoneVoice.MAX_SECS + " seconds", PhoneGfx.W / 2, iy - 10, s.sub(), 0.5f);
        }

        private void sendRecording(String chat) {
            byte[] snd = PhoneVoice.finish();
            if (snd == null) {
                note("Hold on a bit longer - too short");
                return;
            }
            PhoneNet.sendVoice(chat, snd);
            PhoneSounds.tap();
            this.lastCount = -1;
        }

        /** A voice message: play / pause, its waveform (filling up while it plays) and its length. */
        private void voiceBubble(PhoneScreen s, PhoneGfx g, PhoneData.Msg m, float x, float y, float w, float h, int bc, int tc) {
            g.round(x, y, w, h, 7, bc);
            boolean playing = m.voice != null && m.voice.equals(PhoneVoice.playing);
            float cx = x + 14, cy = y + h / 2;
            boolean hp = s.hit(x, y, 28, h, () -> PhoneVoice.toggle(m.voice));
            int btn = m.mine ? 0xFFFFFFFF : s.accent();
            g.circle(cx, cy, 9, hp ? PhoneGfx.mix(btn, m.mine ? s.accent() : 0xFFFFFFFF, 0.2f) : btn);
            PhoneUi.glyph(g, playing ? "pause" : "play", cx - 4.5f + (playing ? 0 : 0.8f), cy - 4.5f, 9, m.mine ? s.accent() : 0xFFFFFFFF);
            float wx = x + 28, ww = w - 28 - 30;
            int n = Math.max(8, (int) (ww / 2.6f));
            float[] bars = m.voice == null ? new float[n] : PhoneVoice.bars(m.voice, n);
            float pos = playing ? PhoneVoice.playPos : 0f;
            for (int i = 0; i < n; i++) {
                float bh = 2 + bars[i] * 12;
                boolean done = playing && (i + 0.5f) / n <= pos;
                int c = done ? tc : PhoneGfx.alpha(tc, 0.45f);
                g.round(wx + i * 2.6f, cy - bh / 2, 1.5f, bh, 0.75f, c);
            }
            s.hit(wx, y, ww, h, () -> this.reactFor = this.reactFor == m ? null : m);
            String t = playing ? PhoneVoice.clock(m.secs * PhoneVoice.playPos) : PhoneVoice.clock(m.secs);
            g.textR(t, x + w - 6, cy - g.th(0.55f) / 2, PhoneGfx.alpha(tc, 0.85f), 0.55f);
        }

        /** The reactions under a bubble: a small pill with each kind once and how many. */
        private void reactions(PhoneScreen s, PhoneGfx g, PhoneData.Msg m, float bx, float bottomY, float bw) {
            java.util.Map<String, Integer> count = new java.util.LinkedHashMap<>();
            java.util.Map<String, String> r;
            synchronized (s.data) {
                r = m.reacts == null ? java.util.Map.of() : new java.util.LinkedHashMap<>(m.reacts);
            }
            for (String e : r.values()) count.merge(e, 1, Integer::sum);
            if (count.isEmpty()) return;
            int total = r.size();
            float iw = 9, pw = count.size() * (iw + 1) + 6 + (total > 1 ? g.tw(String.valueOf(total), 0.5f) + 3 : 0), ph = 12;
            float px = m.mine ? bx + bw - pw - 2 : bx + 2, py = bottomY - 3;
            g.round(px, py, pw, ph, 6, s.dark() ? 0xFF26272F : 0xFFFFFFFF);
            g.ring(px, py, pw, ph, 6, 0.6f, s.bg());
            float x = px + 3;
            for (String e : count.keySet()) {
                PhoneUi.glyph(g, "r_" + e, x, py + 1.5f, iw, 0xFFFFFFFF);
                x += iw + 1;
            }
            if (total > 1) g.text(String.valueOf(total), x + 1, py + 6 - g.th(0.5f) / 2, s.sub(), 0.5f);
            // tap the pill: who reacted how (as a short note)
            s.hit(px, py, pw, ph, () -> {
                List<String> who = new ArrayList<>();
                for (var e : r.entrySet()) who.add(("me".equals(e.getKey()) ? "You" : s.data.name(e.getKey())));
                note(String.join(", ", who));
            });
        }

        /** Six reactions over the picked message; yours is ringed, picking it again takes it away. */
        private void reactionBar(PhoneScreen s, PhoneGfx g, String chat, float[] box, float top) {
            PhoneData.Msg m = this.reactFor;
            s.hit(0, 0, PhoneGfx.W, PhoneGfx.H, () -> this.reactFor = null);
            List<String> all = PhoneNet.REACTIONS;
            float cell = 19, bw = all.size() * cell + 8, bh = 25;
            boolean mine = m.mine;
            float x = mine ? box[0] + box[2] - bw : box[0];
            x = Math.max(4, Math.min(PhoneGfx.W - 4 - bw, x));
            float y = box[1] - bh - 4;
            if (y < top + 2) y = box[1] + box[3] + 4;
            g.round(x + 1, y + 2, bw, bh, 12.5f, 0x40000000);
            g.round(x, y, bw, bh, 12.5f, s.dark() ? 0xFF2A2B33 : 0xFFFFFFFF);
            g.ring(x, y, bw, bh, 12.5f, 0.5f, s.dark() ? 0x22FFFFFF : 0x18000000);
            String current;
            synchronized (s.data) {
                current = m.reacts == null ? null : m.reacts.get("me");
            }
            for (int i = 0; i < all.size(); i++) {
                String e = all.get(i);
                float cx = x + 4 + i * cell + cell / 2, cy = y + bh / 2;
                boolean h = s.hit(cx - cell / 2, y, cell, bh, () -> {
                    PhoneNet.react(chat, m, e);
                    this.reactFor = null;
                    PhoneSounds.tap();
                });
                if (e.equals(current)) g.circle(cx, cy, 8.5f, PhoneGfx.alpha(s.accent(), 0.35f));
                float sz = h ? 15 : 13;
                PhoneUi.glyph(g, "r_" + e, cx - sz / 2, cy - sz / 2, sz, 0xFFFFFFFF);
            }
        }

        private static int nameColour(String uuid) {
            int hash = uuid.hashCode();
            return 0xFF000000 | (java.awt.Color.HSBtoRGB((hash & 0xFF) / 255f, 0.55f, 0.95f) & 0xFFFFFF);
        }

        /** A shared waypoint: pin, name, place, and an Add button that puts it into Maps. */
        private void waypointCard(PhoneScreen s, PhoneGfx g, PhoneData.Msg m, float x, float y, float w, float h) {
            PhoneMaps.Waypoint wp = PhoneMaps.fromJson(m.wp);
            int card = s.dark() ? 0xFF2C2D35 : 0xFFE9E9EE;
            g.round(x, y, w, h, 8, card);
            if (wp == null) return;
            g.circle(x + 13, y + 13, 7, wp.color);
            PhoneUi.glyph(g, "pin", x + 10, y + 10, 6, 0xFFFFFFFF);
            g.text(g.fit(wp.name, w - 32, 0.7f), x + 25, y + 6, s.fg(), 0.7f);
            g.text(g.fit(wp.x + " / " + wp.y + " / " + wp.z + " · " + PhoneMaps.dimName(wp.dim), w - 32, 0.5f), x + 25, y + 16, s.sub(), 0.5f);
            float by = y + h - 20, bw = w - 12;
            if (m.mine) {
                g.textC("Waypoint sent", x + w / 2, by + (16 - g.th(0.55f)) / 2, s.sub(), 0.55f);
                return;
            }
            if (!PhoneApps.installed("maps")) {
                PhoneUi.button(s, g, x + 6, by, bw, 16, "Get Maps to add it", s.accent(), 0xFFFFFFFF, () -> s.launch(create("appstore"), x + w / 2, by + 8));
            } else if (PhoneMaps.has(wp)) {
                g.round(x + 6, by, bw, 16, 8, s.dark() ? 0xFF3A3B43 : 0xFFDADAE0);
                float tw = g.tw("Added to Maps", 0.6f) + 10;
                PhoneUi.glyph(g, "check", x + w / 2 - tw / 2, by + 4.5f, 7, 0xFF34C759);
                g.text("Added to Maps", x + w / 2 - tw / 2 + 10, by + (16 - g.th(0.6f)) / 2 + 0.5f, s.fg(), 0.6f);
            } else {
                PhoneUi.button(s, g, x + 6, by, bw, 16, "Add to Maps", 0xFF34C759, 0xFFFFFFFF, () -> {
                    PhoneMaps.addShared(wp);
                    PhoneSounds.tap();
                });
            }
        }

        /** A chess invite: who plays, and a button that opens the game in Chess. */
        private void chessCard(PhoneScreen s, PhoneGfx g, PhoneData.Msg m, float x, float y, float w, float h) {
            g.round(x, y, w, h, 8, s.dark() ? 0xFF2C2D35 : 0xFFE9E9EE);
            g.round(x + 6, y + 6, 16, 16, 4, PhoneChess.ChessApp.DARK);
            PhoneChess.piece(g, 6, x + 7, y + 7, 14);
            g.text(g.fit(m.mine ? "Chess invite sent" : "Let's play chess!", w - 32, 0.7f), x + 27, y + 6, s.fg(), 0.7f);
            PhoneChess.Game game = PhoneChess.game(m.game);
            String sub = game == null ? (m.mine ? "Invite" : "Invite expired") : switch (game.state) {
                case 0 -> "Waiting for an answer";
                case 1 -> "Tap to answer";
                case 2 -> game.myTurn() ? "Your move" : "Game running";
                case 3 -> game.result > 0 ? "You won" : game.result < 0 ? "You lost" : "Draw";
                default -> "Declined";
            };
            g.text(g.fit(sub, w - 32, 0.5f), x + 27, y + 16, s.sub(), 0.5f);
            float by = y + h - 20, bw = w - 12;
            if (!PhoneApps.installed("chess")) {
                PhoneUi.button(s, g, x + 6, by, bw, 16, "Get Chess to play", s.accent(), 0xFFFFFFFF, () -> s.launch(create("appstore"), x + w / 2, by + 8));
            } else if (game != null) {
                PhoneUi.button(s, g, x + 6, by, bw, 16, game.state == 1 ? "Open invite" : "Open game", m.mine ? s.accent() : 0xFF34C759, 0xFFFFFFFF, () -> {
                    PhoneChess.ChessApp c = new PhoneChess.ChessApp();
                    c.show(game);
                    s.launch(c, x + w / 2, by + 8);
                });
            }
        }

        private void photoSheet(PhoneScreen s, PhoneGfx g, String u) {
            float h = 120, y = PhoneGfx.H - 36 - h;
            g.round(4, y, PhoneGfx.W - 8, h, 10, s.card());
            g.text("Send a photo", 12, y + 7, s.fg(), 0.7f);
            PhoneUi.iconButton(s, g, "x", PhoneGfx.W - 20, y + 7, 7, s.sub(), () -> this.pickPhoto = false);
            List<Path> ph = PhoneMedia.photos();
            if (ph.isEmpty()) g.textC("No photos yet - open Camera", PhoneGfx.W / 2, y + 55, s.sub(), 0.65f);
            for (int i = 0; i < Math.min(8, ph.size()); i++) {
                Path p = ph.get(i);
                float tx = 10 + (i % 4) * 41, ty = y + 22 + (i / 4) * 47;
                PhoneGfx.Tex t = PhoneGfx.photo(p, 128);
                g.rect(tx, ty, 38, 44, s.sep());
                if (t != null) g.cover(t, tx, ty, 38, 44, 0xFFFFFFFF);
                if (s.hit(tx, ty, 38, 44, () -> {
                    PhoneNet.sendPhoto(u, p);
                    this.pickPhoto = false;
                    this.lastCount = -1;
                })) g.rect(tx, ty, 38, 44, 0x33FFFFFF);
            }
        }

        private static String stamp(long at) {
            java.time.LocalDateTime t = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
            java.time.LocalDate today = java.time.LocalDate.now();
            String day = t.toLocalDate().equals(today) ? "Today" : t.toLocalDate().equals(today.minusDays(1)) ? "Yesterday" : t.getDayOfMonth() + "." + t.getMonthValue() + ".";
            return day + " " + String.format("%02d:%02d", t.getHour(), t.getMinute());
        }
    }

    static void startCall(PhoneScreen s, String uuid, boolean video) {
        String problem = PhoneCall.call(uuid, video);
        CallUi.minimized = false;
        if (problem != null) s.showBanner(new PhoneNet.Banner(uuid, "Can't call", problem, "info", System.currentTimeMillis()));
    }

    // =================================================================== FaceTime

    static final class FaceTime extends App {
        static long seenCallsAt;
        int tab;

        static int missedBadge() {
            int n = 0;
            for (PhoneData.Call c : PhoneData.get().calls) if (c.missed && c.at > seenCallsAt) n++;
            return n;
        }

        @Override
        void opened(PhoneScreen s) {
            seenCallsAt = System.currentTimeMillis();
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, s.bg());
            float y = PhoneUi.largeTitle(s, g, "FaceTime", 0);
            PhoneUi.segmented(s, g, 10, y - 2, PhoneGfx.W - 20, new String[]{"Friends", "Recents"}, this.tab, i -> {
                this.tab = i;
                this.sc.off = 0;
            });
            y += 20;
            float top = y;
            int n = this.tab == 0 ? PhoneNet.friends.size() : PhoneData.get().calls.size();
            this.sc.update(s.dt, n * 34 + 20, PhoneGfx.H - top);
            g.clip(0, top, PhoneGfx.W, PhoneGfx.H - top);
            y = top - this.sc.off;
            if (this.tab == 0) {
                if (PhoneNet.friends.isEmpty()) g.textC("Add friends in Contacts first", PhoneGfx.W / 2, y + 30, s.sub(), 0.7f);
                for (PhoneNet.Friend f : PhoneNet.friends) {
                    g.head(f.uuid(), f.name(), 10, y + 6, 22);
                    if (f.online()) g.circle(30, y + 26, 2.8f, 0xFF34C759);
                    g.text(g.fit(f.name(), 80, 0.8f), 38, y + 8, s.fg(), 0.8f);
                    g.text(f.online() ? (f.held() ? "Has the phone out" : "Online") : "Offline", 38, y + 20, f.online() ? 0xFF34C759 : s.sub(), 0.6f);
                    PhoneUi.iconButton(s, g, "phone", PhoneGfx.W - 46, y + 12, 10, f.online() ? s.accent() : s.sub(), () -> startCall(s, f.uuid(), false));
                    PhoneUi.iconButton(s, g, "video", PhoneGfx.W - 24, y + 12, 11, f.online() ? s.accent() : s.sub(), () -> startCall(s, f.uuid(), true));
                    PhoneUi.rowSep(s, g, 38, y + 33.5f);
                    y += 34;
                }
            } else {
                List<PhoneData.Call> calls = new ArrayList<>(PhoneData.get().calls);
                if (calls.isEmpty()) g.textC("No calls yet", PhoneGfx.W / 2, y + 30, s.sub(), 0.7f);
                for (PhoneData.Call c : calls) {
                    g.head(c.uuid, c.name, 10, y + 6, 22);
                    g.text(g.fit(c.name, 80, 0.8f), 38, y + 8, c.missed ? 0xFFFF453A : s.fg(), 0.8f);
                    String d = (c.outgoing ? "Outgoing " : c.missed ? "Missed " : "Incoming ") + (c.video ? "FaceTime" : "call") + (c.secs > 0 ? " - " + c.secs / 60 + ":" + String.format("%02d", c.secs % 60) : "");
                    g.text(g.fit(d, 100, 0.55f), 38, y + 20, s.sub(), 0.55f);
                    g.textR(PhoneUi.ago(c.at), PhoneGfx.W - 30, y + 9, s.sub(), 0.55f);
                    PhoneUi.iconButton(s, g, c.video ? "video" : "phone", PhoneGfx.W - 22, y + 12, 10, s.accent(), () -> startCall(s, c.uuid, c.video));
                    PhoneUi.rowSep(s, g, 38, y + 33.5f);
                    y += 34;
                }
            }
            g.unclip();
        }
    }

    // =================================================================== Contacts

    static final class Contacts extends App {
        String detail;
        String result = "";
        long resultAt;
        boolean confirmRemove;
        final PhoneUi.Field add = new PhoneUi.Field("Player name", null);

        Contacts() {
            this.add.max = 16;
            this.add.submit = v -> request(v);
        }

        private void request(String name) {
            String n = name.trim();
            if (!n.matches("[A-Za-z0-9_]{1,16}")) {
                this.result = "That is not a Minecraft name";
                this.resultAt = System.currentTimeMillis();
                return;
            }
            this.result = "Sending...";
            this.resultAt = System.currentTimeMillis();
            PhoneNet.request(n, r -> {
                this.result = r;
                this.resultAt = System.currentTimeMillis();
            });
            this.add.set("");
        }

        @Override
        boolean back(PhoneScreen s) {
            if (this.detail != null) {
                this.detail = null;
                this.confirmRemove = false;
                return true;
            }
            return false;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, s.bg());
            if (this.detail != null) {
                detail(s, g);
                return;
            }
            this.sc.update(s.dt, height(), PhoneGfx.H - 18);
            g.clip(0, 18, PhoneGfx.W, PhoneGfx.H - 18);
            float y = PhoneUi.largeTitle(s, g, "Contacts", 0) - this.sc.off;
            // add a friend
            this.add.render(s, g, 10, y, PhoneGfx.W - 46, 20, 0.72f);
            PhoneUi.button(s, g, PhoneGfx.W - 33, y, 23, 20, "Add", s.accent(), 0xFFFFFFFF, () -> request(this.add.value()));
            y += 24;
            if (!this.result.isEmpty() && System.currentTimeMillis() - this.resultAt < 6000L) {
                g.text(g.fit(this.result, PhoneGfx.W - 20, 0.6f), 12, y, s.sub(), 0.6f);
            } else if (!PhoneNet.online) {
                g.text(g.fit(PhoneNet.status, PhoneGfx.W - 20, 0.6f), 12, y, 0xFFFF9F0A, 0.6f);
            } else {
                g.text("Your friend needs HookVisuals too.", 12, y, s.sub(), 0.55f);
            }
            y += 14;
            if (!PhoneNet.incoming.isEmpty()) {
                PhoneUi.sectionLabel(s, g, "Friend requests", y);
                y += 10;
                PhoneUi.group(s, g, y, PhoneNet.incoming.size() * 30);
                for (PhoneNet.Request r : PhoneNet.incoming) {
                    g.head(r.uuid(), r.name(), 15, y + 5, 20);
                    g.text(g.fit(r.name(), 60, 0.78f), 40, y + 10, s.fg(), 0.78f);
                    PhoneUi.button(s, g, PhoneGfx.W - 82, y + 6, 36, 18, "Accept", 0xFF34C759, 0xFFFFFFFF, () -> PhoneNet.respond(r.uuid(), true));
                    PhoneUi.button(s, g, PhoneGfx.W - 43, y + 6, 28, 18, "No", s.dark() ? 0xFF3A3B43 : 0xFFE2E2E8, s.fg(), () -> PhoneNet.respond(r.uuid(), false));
                    y += 30;
                }
                y += 8;
            }
            PhoneUi.sectionLabel(s, g, "Friends (" + PhoneNet.friends.size() + ")", y);
            y += 10;
            if (PhoneNet.friends.isEmpty()) {
                PhoneUi.group(s, g, y, 30);
                g.text("No friends yet - add someone above", 16, y + 11, s.sub(), 0.6f);
                y += 38;
            } else {
                PhoneUi.group(s, g, y, PhoneNet.friends.size() * 30);
                for (PhoneNet.Friend f : PhoneNet.friends) {
                    boolean h = s.hit(8, y, PhoneGfx.W - 16, 30, () -> this.detail = f.uuid());
                    if (h) g.rect(8, y, PhoneGfx.W - 16, 30, s.sep());
                    g.head(f.uuid(), f.name(), 15, y + 5, 20);
                    if (f.online()) g.circle(33, y + 23, 2.6f, 0xFF34C759);
                    g.text(g.fit(f.name(), 90, 0.78f), 40, y + 7, s.fg(), 0.78f);
                    g.text(f.keyChanged() ? "Security code changed" : f.online() ? "Online" : "Offline", 40, y + 18, f.keyChanged() ? 0xFFFF9F0A : s.sub(), 0.55f);
                    PhoneUi.glyph(g, "next", PhoneGfx.W - 20, y + 12, 6, s.sub());
                    y += 30;
                }
                y += 8;
            }
            if (!PhoneNet.outgoing.isEmpty()) {
                PhoneUi.sectionLabel(s, g, "Waiting for answer", y);
                y += 10;
                PhoneUi.group(s, g, y, PhoneNet.outgoing.size() * 26);
                for (PhoneNet.Request r : PhoneNet.outgoing) {
                    g.head(r.uuid(), r.name(), 15, y + 4, 18);
                    g.text(g.fit(r.name(), 80, 0.72f), 40, y + 9, s.fg(), 0.72f);
                    PhoneUi.button(s, g, PhoneGfx.W - 58, y + 5, 43, 16, "Cancel", s.dark() ? 0xFF3A3B43 : 0xFFE2E2E8, s.fg(), () -> PhoneNet.unfriend(r.uuid()));
                    y += 26;
                }
                y += 8;
            }
            List<String[]> near = nearby();
            if (!near.isEmpty()) {
                PhoneUi.sectionLabel(s, g, "HookVisuals players here", y);
                y += 10;
                PhoneUi.group(s, g, y, near.size() * 26);
                for (String[] n : near) {
                    g.head(n[0], n[1], 15, y + 4, 18);
                    g.text(g.fit(n[1], 80, 0.72f), 40, y + 9, s.fg(), 0.72f);
                    PhoneUi.button(s, g, PhoneGfx.W - 52, y + 5, 37, 16, "Add", s.accent(), 0xFFFFFFFF, () -> request(n[1]));
                    y += 26;
                }
            }
            g.unclip();
            g.rect(0, 0, PhoneGfx.W, 18, s.bg());
        }

        private float height() {
            return 120 + PhoneNet.incoming.size() * 30 + Math.max(1, PhoneNet.friends.size()) * 30 + PhoneNet.outgoing.size() * 26 + nearby().size() * 26 + 60;
        }

        /** Players in this world who run HookVisuals and are not your friends yet. */
        private static List<String[]> nearby() {
            List<String[]> out = new ArrayList<>();
            class_310 mc = class_310.method_1551();
            if (mc.field_1687 == null || mc.field_1724 == null) return out;
            for (net.minecraft.class_742 p : mc.field_1687.method_18456()) {
                if (p == mc.field_1724) continue;
                java.util.UUID id = p.method_5667();
                String u = id.toString().replace("-", "");
                if (!hook.manager.HookUsers.uses(id) || PhoneNet.friend(u) != null) continue;
                boolean pending = false;
                for (PhoneNet.Request r : PhoneNet.outgoing) if (r.uuid().equals(u)) pending = true;
                for (PhoneNet.Request r : PhoneNet.incoming) if (r.uuid().equals(u)) pending = true;
                if (!pending) out.add(new String[]{u, p.method_5477().getString()});
                if (out.size() >= 8) break;
            }
            return out;
        }

        private void detail(PhoneScreen s, PhoneGfx g) {
            String u = this.detail;
            PhoneNet.Friend f = PhoneNet.friend(u);
            String name = s.data.name(u);
            PhoneUi.navBar(s, g, "", "Contacts", () -> back(s));
            float y = 46;
            g.head(u, name, PhoneGfx.W / 2 - 28, y, 56);
            y += 62;
            g.textC(name, PhoneGfx.W / 2, y, s.fg(), 1.1f);
            y += 14;
            g.textC(f == null ? "Not a friend" : f.online() ? (f.held() ? "Online - phone out" : "Online") : "Offline", PhoneGfx.W / 2, y, f != null && f.online() ? 0xFF34C759 : s.sub(), 0.62f);
            y += 16;
            float bw = (PhoneGfx.W - 32) / 3f;
            String[][] acts = {{"send", "message"}, {"phone", "call"}, {"video", "video"}};
            for (int i = 0; i < 3; i++) {
                float bx = 10 + i * (bw + 6);
                int idx = i;
                boolean h = s.hit(bx, y, bw, 36, () -> {
                    if (idx == 0) {
                        Messages m = new Messages();
                        m.chat = u;
                        s.launch(m, PhoneGfx.W / 2, 140);
                    } else {
                        startCall(s, u, idx == 2);
                    }
                });
                g.round(bx, y, bw, 36, 8, h ? PhoneGfx.mix(s.card(), s.accent(), 0.15f) : s.card());
                PhoneUi.glyph(g, acts[i][0], bx + bw / 2 - 5, y + 7, 10, s.accent());
                g.textC(acts[i][1], bx + bw / 2, y + 22, s.accent(), 0.6f);
            }
            y += 46;
            // safety code
            PhoneUi.sectionLabel(s, g, "Security code", y);
            y += 10;
            PhoneUi.group(s, g, y, 66);
            String code = PhoneNet.safetyCode(u);
            String[] parts = code.split(" ");
            for (int i = 0; i < parts.length; i++) {
                g.text(parts[i], 18 + (i % 3) * 50, y + 8 + (i / 3) * 13, s.fg(), 0.8f);
            }
            g.text("Same numbers on both phones = nobody", 16, y + 36, s.sub(), 0.5f);
            g.text("can read your messages or calls.", 16, y + 45, s.sub(), 0.5f);
            if (f != null && f.keyChanged()) PhoneUi.button(s, g, PhoneGfx.W - 74, y + 46, 60, 15, "Verified", 0xFF34C759, 0xFFFFFFFF, () -> PhoneNet.verified(u));
            y += 74;
            if (f != null) {
                if (!this.confirmRemove) {
                    PhoneUi.button(s, g, 10, y, PhoneGfx.W - 20, 22, "Remove friend", s.card(), 0xFFFF453A, () -> this.confirmRemove = true);
                } else {
                    PhoneUi.button(s, g, 10, y, (PhoneGfx.W - 26) / 2, 22, "Remove", 0xFFFF3B30, 0xFFFFFFFF, () -> {
                        PhoneNet.unfriend(u);
                        this.detail = null;
                        this.confirmRemove = false;
                    });
                    PhoneUi.button(s, g, 16 + (PhoneGfx.W - 26) / 2, y, (PhoneGfx.W - 26) / 2, 22, "Keep", s.card(), s.fg(), () -> this.confirmRemove = false);
                }
            }
        }
    }

    // =================================================================== Camera

    static final class Camera extends App {
        boolean selfie, grid = true;
        /** Zoom the user asked for and the zoom shown right now (eased). */
        float zoom = 1f, zoomShown = 1f;
        static final float MIN_ZOOM = 0.5f;
        static final float VF_TOP = 40, VF_BOTTOM = 80;
        private net.minecraft.class_5498 before;
        private boolean hudBefore;
        private long flashAt;
        private Path last;
        private float flyT = 1f;

        @Override
        boolean lightStatus() {
            return true;
        }

        @Override
        void opened(PhoneScreen s) {
            this.active = true;
            this.selfie = false;
            this.before = class_310.method_1551().field_1690.method_31044();
            List<Path> p = PhoneMedia.photos();
            this.last = p.isEmpty() ? null : p.get(0);
        }

        @Override
        void closed() {
            if (this.hiding) {
                this.hiding = false;
                class_310.method_1551().field_1690.field_1842 = this.hudBefore;
            }
            this.worldShot = false;
            this.active = false;
            this.selfie = false;
            dropPreview();
            if (this.before != null) class_310.method_1551().field_1690.method_31043(this.before);
            this.zoom = this.zoomShown = 1f;
        }

        @Override
        void scroll(PhoneScreen s, float v) {
            // 0.5x is the wide lens (zoomed out), up to 10x in
            float z = Math.max(MIN_ZOOM, Math.min(10f, this.zoom * (v > 0 ? 1.2f : 1f / 1.2f)));
            if (Math.abs(z - 1f) < 0.04f) z = 1f;
            this.zoom = z;
        }

        private boolean active;

        void flip() {
            if (!this.active) return; // a camera that is closing (or closed) no longer switches the view
            this.selfie = !this.selfie;
            class_310.method_1551().field_1690.method_31043(this.selfie ? net.minecraft.class_5498.field_26666 : (this.before == null ? net.minecraft.class_5498.field_26664 : this.before));
        }

        private volatile boolean worldShot;
        /** Side mode: a live copy of the framed area, shown in the viewfinder. */
        private net.minecraft.class_1043 preview;
        private PhoneGfx.Tex previewTex;
        private long previewAt;
        private boolean previewFailed;

        /** Copies the framed part of the game picture into the viewfinder texture (on the graphics card, every frame). */
        void updatePreview() {
            try {
                class_310 mc = class_310.method_1551();
                net.minecraft.class_276 fb = mc.method_1522();
                com.mojang.blaze3d.textures.GpuTexture src = fb.method_30277();
                if (src == null) return;
                int w = src.getWidth(0), h = src.getHeight(0);
                if (w < 4 || h < 4) return;
                if (this.preview == null || this.previewTex.w() != w || this.previewTex.h() != h) {
                    dropPreview();
                    this.preview = new net.minecraft.class_1043(() -> "Hook phone camera", w, h, false);
                    net.minecraft.class_2960 id = net.minecraft.class_2960.method_60655("hook", "phone_camera/" + System.nanoTime());
                    mc.method_1531().method_4616(id, this.preview);
                    this.previewTex = new PhoneGfx.Tex(id, w, h);
                }
                com.mojang.blaze3d.textures.GpuTexture dst = this.preview.method_68004();
                if (dst == null) return;
                // the game picture's rows start at the bottom: copy from there, drawn flipped back below
                // the whole picture 1:1 (cheap on the graphics card); the viewfinder shows the framed part of it
                com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(src, dst, 0, 0, 0, 0, 0, w, h);
                this.previewAt = System.currentTimeMillis();
            } catch (Throwable t) {
                this.previewAt = 0;
                if (!this.previewFailed) {
                    this.previewFailed = true;
                    System.err.println("Hook Phone: camera preview unavailable: " + t);
                    if (System.getProperty("hook.carttest") != null) t.printStackTrace(System.out);
                }
            }
        }

        String previewInfo() {
            return "tex=" + this.previewTex + " age=" + (System.currentTimeMillis() - this.previewAt) + " rect=" + java.util.Arrays.toString(centreRect());
        }

        private void dropPreview() {
            if (this.previewTex != null) class_310.method_1551().method_1531().method_4615(this.previewTex.id());
            this.preview = null;
            this.previewTex = null;
        }

        /** The part of the game screen an unfocused photo keeps: the viewfinder's shape around the crosshair. */
        static int[] centreRect() {
            class_310 mc = class_310.method_1551();
            int sw = mc.method_22683().method_4489(), sh = mc.method_22683().method_4506();
            float h = sh * 0.62f, w = h * PhoneGfx.W / (PhoneGfx.H - VF_TOP - VF_BOTTOM);
            if (w > sw * 0.9f) {
                w = sw * 0.9f;
                h = w * (PhoneGfx.H - VF_TOP - VF_BOTTOM) / PhoneGfx.W;
            }
            return new int[]{Math.round(sw / 2f - w / 2f), Math.round(sh / 2f - h / 2f), Math.round(sw / 2f + w / 2f), Math.round(sh / 2f + h / 2f)};
        }

        /** Unfocused photo: taken while the world is drawn, before hand, HUD and phone. */
        void captureWorldIfAsked() {
            if (!this.worldShot) return;
            this.worldShot = false;
            int[] r = centreRect();
            save(r[0], r[1], r[2], r[3]);
            this.flashAt = System.currentTimeMillis();
            PhoneSounds.shutter();
        }

        private boolean hiding;

        /** A focused photo hides the HUD for a frame; undo that if the photo never gets taken. */
        void cancelShot(PhoneScreen s) {
            if (!this.hiding) return;
            this.hiding = false;
            s.hideFrames = 0;
            class_310.method_1551().field_1690.field_1842 = this.hudBefore;
        }

        void shoot(PhoneScreen s) {
            class_310 mc = class_310.method_1551();
            if (!s.focused) {
                this.worldShot = true;
                return;
            }
            if (this.hiding) return;
            this.hiding = true;
            this.hudBefore = mc.field_1690.field_1842;
            mc.field_1690.field_1842 = true;
            s.hideFrames = 2;
        }

        /** Called on the hidden frame: the world is on screen without HUD and phone. */
        void captureNow(PhoneScreen s) {
            if (s.hideFrames > 0) return;
            class_310 mc = class_310.method_1551();
            this.hiding = false;
            // only what the viewfinder shows, not the whole game screen
            save(s.g.X(0), s.g.Y(VF_TOP), s.g.X(PhoneGfx.W), s.g.Y(PhoneGfx.H - VF_BOTTOM));
            mc.field_1690.field_1842 = this.hudBefore;
            this.flashAt = System.currentTimeMillis();
            PhoneSounds.shutter();
        }

        private void save(int cx0, int cy0, int cx1, int cy1) {
            class_310 mc = class_310.method_1551();
            Path file = PhoneMedia.newPhotoFile(this.selfie ? "selfie" : null);
            try {
                net.minecraft.class_318.method_1663(mc.method_1522(), img -> {
                    net.minecraft.class_1011 crop = null;
                    try {
                        int x0 = Math.max(0, cx0), y0 = Math.max(0, cy0), x1 = Math.min(img.method_4307(), cx1), y1 = Math.min(img.method_4323(), cy1);
                        if (x1 - x0 < 8 || y1 - y0 < 8) {
                            img.method_4314(file);
                        } else {
                            crop = new net.minecraft.class_1011(x1 - x0, y1 - y0, false);
                            for (int y = y0; y < y1; y++) {
                                for (int x = x0; x < x1; x++) crop.method_61941(x - x0, y - y0, img.method_61940(x, y));
                            }
                            crop.method_4314(file);
                        }
                        this.last = file;
                        this.flyT = 0f;
                    } catch (Exception ignored) {
                    } finally {
                        if (crop != null) crop.close();
                        img.close();
                    }
                });
            } catch (Throwable ignored) {
            }
        }

        @Override
        void drag(PhoneScreen s, float dx, float dy) {
            // drag the viewfinder to look around
            class_310 mc = class_310.method_1551();
            if (mc.field_1724 == null) return;
            float k = (this.selfie ? -0.9f : 0.9f) / this.zoomShown;
            mc.field_1724.method_36456(mc.field_1724.method_36454() - dx * k);
            mc.field_1724.method_36457(Math.max(-90f, Math.min(90f, mc.field_1724.method_36455() - dy * 0.9f / this.zoomShown)));
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            PhoneModule m = PhoneModule.instance;
            if (code == 32 || m != null && PhoneModule.isKey(m.photoKey, code)) {
                shoot(s);
                return true;
            }
            if (m != null && PhoneModule.isKey(m.flipKey, code)) {
                flip();
                return true;
            }
            return false;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            // the viewfinder is a window: the world shows through. At the side it shows the framed area live instead
            if (!s.focused) {
                g.rect(0, VF_TOP, PhoneGfx.W, PhoneGfx.H - VF_TOP - VF_BOTTOM, 0xFF000000);
                if (this.previewTex != null && System.currentTimeMillis() - this.previewAt < 500L) {
                    PhoneGfx.Tex t = this.previewTex;
                    int[] r = centreRect();
                    // rows of the game picture start at the bottom: drawn flipped
                    g.region(t, 0, VF_TOP, PhoneGfx.W, PhoneGfx.H - VF_TOP - VF_BOTTOM, r[0], t.h() - r[1], r[2] - r[0], -(r[3] - r[1]), 0xFFFFFFFF);
                }
            }
            if (this.grid) {
                for (int i = 1; i < 3; i++) {
                    g.rect(PhoneGfx.W * i / 3f, 40, 0.6f, PhoneGfx.H - 120, 0x44FFFFFF);
                    g.rect(0, 40 + (PhoneGfx.H - 120) * i / 3f, PhoneGfx.W, 0.6f, 0x44FFFFFF);
                }
            }
            g.rect(0, 0, PhoneGfx.W, 40, 0xCC000000);
            g.rect(0, PhoneGfx.H - 80, PhoneGfx.W, 80, 0xCC000000);
            g.textC("PHOTO", PhoneGfx.W / 2, PhoneGfx.H - 76, 0xFFFFCC00, 0.62f);
            String hint = !s.focused ? "Click or " + PhoneHud.keyName(PhoneModule.instance.photoKey.getValue(), "Enter") + ": photo   " + PhoneHud.keyName(PhoneModule.instance.flipKey.getValue(), "R") + ": switch   Wheel: zoom"
                : this.selfie ? "Selfie - drag to turn" : "Drag to look, scroll to zoom";
            g.textC(g.fit(hint, PhoneGfx.W - 30, 0.55f), PhoneGfx.W / 2, 26, 0xAAFFFFFF, 0.55f);
            // zoom: eased towards the wanted value; buttons like on a phone
            this.zoomShown += (this.zoom - this.zoomShown) * Math.min(1f, s.dt * 10f);
            if (Math.abs(this.zoom - this.zoomShown) < 0.005f) this.zoomShown = this.zoom;
            float[] presets = {0.5f, 1f, 2f, 5f};
            float py = PhoneGfx.H - VF_BOTTOM - 20;
            g.round(PhoneGfx.W / 2 - 53, py - 2, 106, 18, 9, 0x55000000);
            for (int i = 0; i < presets.length; i++) {
                float z = presets[i], px = PhoneGfx.W / 2 - 39 + i * 26;
                boolean near = Math.abs(this.zoom - z) < 0.05f || (i == presets.length - 1 ? this.zoom > z : this.zoom > z - 0.05f && this.zoom < presets[i + 1] - 0.05f);
                s.hit(px - 9, py - 2, 18, 18, () -> this.zoom = z);
                g.circle(px, py + 7, near ? 8 : 6.5f, near ? 0xCC000000 : 0x66000000);
                String label = near && Math.abs(this.zoom - z) >= 0.05f ? String.format(Locale.ROOT, "%.1f", this.zoom) : z < 1f ? ".5x" : (int) z + "x";
                g.textC(label, px, py + 7 - g.th(near ? 0.55f : 0.5f) / 2, near ? 0xFFFFCC00 : 0xFFFFFFFF, near ? 0.55f : 0.5f);
            }
            PhoneUi.iconButton(s, g, "grid", 10, 24, 8, this.grid ? 0xFFFFCC00 : 0xFFFFFFFF, () -> this.grid = !this.grid);
            // shutter
            float cy = PhoneGfx.H - 40;
            boolean h = s.hit(PhoneGfx.W / 2 - 20, cy - 20, 40, 40, () -> shoot(s));
            g.circle(PhoneGfx.W / 2, cy, 18, 0xFFFFFFFF);
            g.circle(PhoneGfx.W / 2, cy, 15.5f, 0xFF000000);
            g.circle(PhoneGfx.W / 2, cy, h && s.mouseDown ? 12.5f : 14, 0xFFFFFFFF);
            // last photo -> gallery
            float tx = 16, ty = cy - 14;
            g.round(tx - 1, ty - 1, 30, 30, 5, 0x88FFFFFF);
            if (this.last != null) {
                PhoneGfx.Tex t = PhoneGfx.photo(this.last, 128);
                if (t != null) {
                    float k = this.flyT < 1f ? 1f + (1f - PhoneScreen.ease(this.flyT)) * 2.5f : 1f;
                    this.flyT = Math.min(1f, this.flyT + s.dt * 2.5f);
                    float w = 28 * k;
                    g.cover(t, tx + 14 - w / 2, ty + 14 - w / 2, w, w, 0xFFFFFFFF);
                }
            }
            s.hit(tx, ty, 28, 28, () -> s.launch(create("gallery"), tx + 14, ty + 14));
            PhoneUi.iconButton(s, g, "flip", PhoneGfx.W - 36, cy - 9, 18, 0xFFFFFFFF, this::flip);
            long since = System.currentTimeMillis() - this.flashAt;
            if (since < 250) g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, PhoneGfx.alpha(0xFFFFFFFF, 1f - since / 250f));
        }
    }

    // =================================================================== Gallery

    static final class Gallery extends App {
        Path open;
        boolean sharing, confirmDelete;
        String toast = "";
        long toastAt;

        @Override
        boolean back(PhoneScreen s) {
            if (this.sharing) {
                this.sharing = false;
                return true;
            }
            if (this.open != null) {
                this.open = null;
                this.confirmDelete = false;
                return true;
            }
            return false;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, s.bg());
            List<Path> photos = PhoneMedia.photos();
            if (this.open != null) {
                if (!Files.exists(this.open)) {
                    this.open = null;
                    return;
                }
                viewer(s, g, this.open, () -> this.open = null);
                actions(s, g, photos);
                return;
            }
            float tile = (PhoneGfx.W - 4) / 3f;
            int rows = (photos.size() + 2) / 3;
            this.sc.update(s.dt, 60 + rows * (tile + 2), PhoneGfx.H - 18);
            g.clip(0, 18, PhoneGfx.W, PhoneGfx.H - 18);
            float y = PhoneUi.largeTitle(s, g, "Gallery", 0) - this.sc.off;
            g.textR(photos.size() + " photos", PhoneGfx.W - 10, 30 - this.sc.off, s.sub(), 0.6f);
            if (photos.isEmpty()) {
                g.textC("No photos yet", PhoneGfx.W / 2, y + 40, s.sub(), 0.8f);
                PhoneUi.button(s, g, 50, y + 58, 80, 20, "Open Camera", s.accent(), 0xFFFFFFFF, () -> s.launch(create("camera"), 90, y + 68));
            }
            for (int i = 0; i < photos.size(); i++) {
                float tx = 1 + (i % 3) * (tile + 1), ty = y + (i / 3) * (tile + 1);
                if (ty > PhoneGfx.H || ty + tile < 18) continue;
                Path p = photos.get(i);
                PhoneGfx.Tex t = PhoneGfx.photo(p, 160);
                g.rect(tx, ty, tile, tile, s.sep());
                if (t != null) g.cover(t, tx, ty, tile, tile, 0xFFFFFFFF);
                if (s.hit(tx, ty, tile, tile, () -> this.open = p)) g.rect(tx, ty, tile, tile, 0x22FFFFFF);
            }
            g.unclip();
            g.rect(0, 0, PhoneGfx.W, 18, s.bg());
        }

        static void viewer(PhoneScreen s, PhoneGfx g, Path file, Runnable back) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0xFF000000);
            PhoneGfx.Tex t = PhoneGfx.photo(file, 900);
            if (t != null) g.contain(t, 0, 36, PhoneGfx.W, PhoneGfx.H - 90);
            else g.textC("Loading...", PhoneGfx.W / 2, PhoneGfx.H / 2, 0xAAFFFFFF, 0.7f);
            boolean h = s.hit(0, 16, 60, 22, back);
            PhoneUi.glyph(g, "back", 6, 22, 8, h ? 0xFFFFFFFF : 0xDDFFFFFF);
            String n = file.getFileName().toString();
            g.textC(n.length() >= 15 ? n.substring(6, 8) + "." + n.substring(4, 6) + "." + n.substring(0, 4) + "  " + n.substring(9, 11) + ":" + n.substring(11, 13) : n, PhoneGfx.W / 2, 23, 0xDDFFFFFF, 0.62f);
        }

        private void actions(PhoneScreen s, PhoneGfx g, List<Path> photos) {
            if (this.open != null && !Files.exists(this.open)) { // deleted meanwhile: back to the grid
                this.open = null;
                return;
            }
            float y = PhoneGfx.H - 46;
            int idx = photos.indexOf(this.open);
            if (idx > 0) PhoneUi.iconButton(s, g, "back", 6, PhoneGfx.H / 2 - 5, 10, 0xCCFFFFFF, () -> this.open = photos.get(idx - 1));
            if (idx >= 0 && idx < photos.size() - 1) PhoneUi.iconButton(s, g, "next", PhoneGfx.W - 16, PhoneGfx.H / 2 - 5, 10, 0xCCFFFFFF, () -> this.open = photos.get(idx + 1));
            if (this.sharing) {
                float h = Math.min(160, 26 + PhoneNet.friends.size() * 24);
                float sy = PhoneGfx.H - h - 4;
                g.round(4, sy, PhoneGfx.W - 8, h, 10, s.card());
                g.text("Send to", 12, sy + 7, s.fg(), 0.7f);
                float yy = sy + 22;
                if (PhoneNet.friends.isEmpty()) g.text("No friends yet", 12, yy + 4, s.sub(), 0.6f);
                for (PhoneNet.Friend f : PhoneNet.friends) {
                    if (yy > PhoneGfx.H - 26) break;
                    boolean hv = s.hit(4, yy, PhoneGfx.W - 8, 24, () -> {
                        PhoneNet.sendPhoto(f.uuid(), this.open);
                        this.sharing = false;
                        this.toast = "Sent to " + f.name();
                        this.toastAt = System.currentTimeMillis();
                    });
                    if (hv) g.rect(4, yy, PhoneGfx.W - 8, 24, s.sep());
                    g.head(f.uuid(), f.name(), 12, yy + 3, 18);
                    g.text(f.name(), 36, yy + 8, s.fg(), 0.72f);
                    yy += 24;
                }
                return;
            }
            float bw = (PhoneGfx.W - 20) / 3f;
            if (this.confirmDelete) {
                PhoneUi.button(s, g, 8, y + 4, (PhoneGfx.W - 22) / 2, 24, "Delete photo", 0xFFFF3B30, 0xFFFFFFFF, () -> {
                    try {
                        PhoneGfx.forget(this.open);
                        Files.deleteIfExists(this.open);
                    } catch (Exception ignored) {
                    }
                    if (s.data.settings.wallpaper.equals("photo:" + this.open.getFileName())) s.data.settings.wallpaper = "taiga";
                    this.open = null;
                    this.confirmDelete = false;
                });
                PhoneUi.button(s, g, 14 + (PhoneGfx.W - 22) / 2, y + 4, (PhoneGfx.W - 22) / 2, 24, "Keep", 0xFF2C2D35, 0xFFFFFFFF, () -> this.confirmDelete = false);
                return;
            }
            PhoneUi.button(s, g, 8, y + 4, bw - 4, 24, "Send", 0xFF2C2D35, 0xFFFFFFFF, () -> this.sharing = true);
            PhoneUi.button(s, g, 8 + bw, y + 4, bw - 4, 24, "Wallpaper", 0xFF2C2D35, 0xFFFFFFFF, () -> {
                s.data.settings.wallpaper = "photo:" + this.open.getFileName();
                s.data.changed();
                this.toast = "Set as wallpaper";
                this.toastAt = System.currentTimeMillis();
            });
            PhoneUi.button(s, g, 8 + bw * 2, y + 4, bw - 4, 24, "Delete", 0xFF2C2D35, 0xFFFF453A, () -> this.confirmDelete = true);
            if (System.currentTimeMillis() - this.toastAt < 2000L) {
                g.round(PhoneGfx.W / 2 - 50, y - 22, 100, 16, 8, 0xDD2C2D35);
                g.textC(this.toast, PhoneGfx.W / 2, y - 18, 0xFFFFFFFF, 0.6f);
            }
        }
    }

    // =================================================================== Settings

    static final class Settings extends App {
        String page;
        private boolean confirmTikTok;
        private String tiktokNote = "";
        private boolean confirmYouTube;
        private String youtubeNote = "";
        private String netflixNote = "";
        private boolean confirmNetflix;
        private boolean confirmWhatsApp;
        private String whatsappNote = "";
        /** Keybinds page: the action waiting for a key press. */
        private String capturing;
        private java.util.List<String> micList, speakerList;

        private static final int BLUE = 0xFF0A84FF, INDIGO = 0xFF5856D6, RED = 0xFFFF3B30, PINK = 0xFFFF2D55, GREEN = 0xFF34C759, GREY = 0xFF8E8E93, TEAL = 0xFF30B0C7;

        @Override
        boolean back(PhoneScreen s) {
            if (this.capturing != null) {
                this.capturing = null; // Esc while waiting for a key: nothing changes
                return true;
            }
            if (this.page != null) {
                this.page = null;
                this.confirmTikTok = false;
                this.confirmYouTube = false;
                this.confirmWhatsApp = false;
                this.sc.off = 0;
                return true;
            }
            return false;
        }

        private void open(String p) {
            this.page = p;
            this.sc.off = 0;
            this.sc.vel = 0;
        }

        private static String myName() {
            return PhoneNet.meName == null ? class_310.method_1551().method_1548().method_1676() : PhoneNet.meName;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, s.bg());
            PhoneData.Settings st = s.data.settings;
            if (this.page == null) {
                main(s, g, st);
                return;
            }
            String title = switch (this.page) {
                case "wallpaper" -> "Wallpaper";
                case "display" -> "Display";
                case "notifications" -> "Notifications";
                case "privacy" -> "Privacy & Security";
                case "keybinds" -> "Keybinds";
                case "audio" -> "Audio";
                default -> "General";
            };
            float top = 37;
            float content = switch (this.page) {
                case "wallpaper" -> wallpapers(s, g, st, top - this.sc.off + 10, true);
                case "display" -> display(s, g, st, top - this.sc.off + 10, true);
                case "notifications" -> notifications(s, g, st, top - this.sc.off + 10, true);
                case "privacy" -> privacy(s, g, st, top - this.sc.off + 10, true);
                case "keybinds" -> keybinds(s, g, st, top - this.sc.off + 10, true);
                case "audio" -> audio(s, g, st, top - this.sc.off + 10, true);
                default -> general(s, g, st, top - this.sc.off + 10, true);
            };
            this.sc.update(s.dt, content - (top - this.sc.off) + 12, PhoneGfx.H - top);
            this.sc.top = top;
            g.clip(0, top, PhoneGfx.W, PhoneGfx.H - top);
            float y = top - this.sc.off + 10;
            switch (this.page) {
                case "wallpaper" -> wallpapers(s, g, st, y, false);
                case "display" -> display(s, g, st, y, false);
                case "notifications" -> notifications(s, g, st, y, false);
                case "privacy" -> privacy(s, g, st, y, false);
                case "keybinds" -> keybinds(s, g, st, y, false);
                case "audio" -> audio(s, g, st, y, false);
                default -> general(s, g, st, y, false);
            }
            g.unclip();
            PhoneUi.navBar(s, g, title, "Settings", () -> back(s));
        }

        // ---------------------------------------------------------------- main list

        private void main(PhoneScreen s, PhoneGfx g, PhoneData.Settings st) {
            this.sc.update(s.dt, 362, PhoneGfx.H - 18);
            this.sc.top = 18;
            g.clip(0, 18, PhoneGfx.W, PhoneGfx.H - 18);
            float y = PhoneUi.largeTitle(s, g, "Settings", 0) - this.sc.off;
            // account card
            PhoneUi.group(s, g, y, 42);
            g.head(PhoneNet.meUuid, myName(), 14, y + 6, 30);
            g.text(myName(), 52, y + 9, s.fg(), 0.85f);
            g.text(g.fit(PhoneNet.online ? "Hook Phone account - online" : PhoneNet.status, PhoneGfx.W - 70, 0.55f), 52, y + 24, PhoneNet.online ? GREEN : 0xFFFF9F0A, 0.55f);
            y += 52;
            PhoneUi.group(s, g, y, 48);
            PhoneUi.row(s, g, y, BLUE, "photo", "Wallpaper", null, () -> open("wallpaper"));
            PhoneUi.rowSep(s, g, 37, y + 24);
            PhoneUi.row(s, g, y + 24, INDIGO, "sun", "Display", st.dark ? "Dark" : "Light", () -> open("display"));
            y += 58;
            PhoneUi.group(s, g, y, 72);
            PhoneUi.row(s, g, y, RED, "bell", "Notifications", null, () -> open("notifications"));
            PhoneUi.rowSep(s, g, 37, y + 24);
            PhoneUi.row(s, g, y + 24, PINK, "speaker", "Sounds", null, null);
            PhoneUi.toggle(s, g, PhoneGfx.W - 42, y + 29, st.sounds, () -> flip(s, () -> st.sounds = !st.sounds));
            PhoneUi.rowSep(s, g, 37, y + 48);
            PhoneUi.row(s, g, y + 48, INDIGO, "moon", "Do Not Disturb", null, null);
            PhoneUi.toggle(s, g, PhoneGfx.W - 42, y + 53, st.dnd, () -> flip(s, () -> st.dnd = !st.dnd));
            y += 82;
            PhoneUi.group(s, g, y, 48);
            PhoneUi.row(s, g, y, BLUE, "hand", "Privacy & Security", null, () -> open("privacy"));
            PhoneUi.rowSep(s, g, 37, y + 24);
            PhoneUi.row(s, g, y + 24, GREY, "gear", "General", null, () -> open("general"));
            y += 58;
            PhoneUi.group(s, g, y, 48);
            PhoneUi.row(s, g, y, TEAL, "keys", "Keybinds", null, () -> open("keybinds"));
            PhoneUi.rowSep(s, g, 37, y + 24);
            PhoneUi.row(s, g, y + 24, GREEN, "mic", "Audio", null, () -> {
                this.micList = null;
                open("audio");
            });
            y += 60;
            g.textC("Hook Phone 1.0", PhoneGfx.W / 2, y, s.sub(), 0.55f);
            g.unclip();
            g.rect(0, 0, PhoneGfx.W, 18, s.bg());
        }

        private static void flip(PhoneScreen s, Runnable r) {
            r.run();
            s.data.changed();
            PhoneNet.wake();
        }

        /** A plain row with a switch on the right. */
        private static float toggleRow(PhoneScreen s, PhoneGfx g, float y, String label, boolean on, Runnable flip, boolean sep, boolean measure) {
            if (!measure) {
                PhoneUi.labelCentre(s, g, y, 24, label, 16);
                PhoneUi.toggle(s, g, PhoneGfx.W - 42, y + 5, on, () -> flip(s, flip));
                if (sep) PhoneUi.rowSep(s, g, 16, y + 24);
            }
            return y + 24;
        }

        private static float footer(PhoneScreen s, PhoneGfx g, float y, String text, boolean measure) {
            List<String> lines = g.wrap(text, PhoneGfx.W - 32, 0.52f);
            if (!measure) for (int i = 0; i < lines.size(); i++) g.text(lines.get(i), 16, y + 4 + i * 8.5f, s.sub(), 0.52f);
            return y + 8 + lines.size() * 8.5f;
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            if (this.capturing == null) return false;
            // Backspace / Delete: no key for this action
            PhoneKeys.set(this.capturing, code == 259 || code == 261 ? -1 : code);
            this.capturing = null;
            PhoneSounds.tap();
            return true;
        }

        // ---------------------------------------------------------------- pages

        private float keybinds(PhoneScreen s, PhoneGfx g, PhoneData.Settings st, float y, boolean measure) {
            y = footer(s, g, y - 4, "Keys for YouTube and TikTok that work while you play with the phone at the side. Tap a row, then press a key (Backspace removes it).", measure) + 6;
            int n = PhoneKeys.ACTIONS.size();
            if (!measure) PhoneUi.group(s, g, y, n * 30);
            for (int i = 0; i < n; i++) {
                PhoneKeys.Action a = PhoneKeys.ACTIONS.get(i);
                float ry = y + i * 30;
                if (!measure) {
                    boolean wait = a.id().equals(this.capturing);
                    String v = wait ? "Press a key…" : PhoneKeys.name(PhoneKeys.key(a.id()));
                    boolean h = s.hit(8, ry, PhoneGfx.W - 16, 30, () -> {
                        this.capturing = a.id().equals(this.capturing) ? null : a.id();
                        PhoneSounds.tap();
                    });
                    if (h) g.rect(8, ry, PhoneGfx.W - 16, 30, s.sep());
                    g.text(a.label(), 16, ry + 6, s.fg(), 0.66f);
                    g.text(g.fit(a.hint(), 100, 0.48f), 16, ry + 18, s.sub(), 0.48f);
                    float bw = Math.max(34, g.tw(v, 0.58f) + 12);
                    g.round(PhoneGfx.W - 14 - bw, ry + 8, bw, 14, 4, wait ? s.accent() : s.sep());
                    g.textC(v, PhoneGfx.W - 14 - bw / 2, ry + 15 - g.th(0.58f) / 2, wait ? 0xFFFFFFFF : s.fg(), 0.58f);
                    if (i < n - 1) PhoneUi.rowSep(s, g, 16, ry + 30);
                }
            }
            y += n * 30 + 6;
            if (!measure) {
                PhoneUi.group(s, g, y, 24);
                PhoneUi.button(s, g, 8, y, PhoneGfx.W - 16, 24, "Remove all keys", s.card(), 0xFFFF453A, () -> {
                    for (PhoneKeys.Action a : PhoneKeys.ACTIONS) PhoneKeys.set(a.id(), -1);
                    this.capturing = null;
                });
            }
            return y + 30;
        }

        private float deviceList(PhoneScreen s, PhoneGfx g, float y, String title, java.util.List<String> names, String chosen, java.util.function.Consumer<String> pick, boolean measure) {
            if (!measure) PhoneUi.sectionLabel(s, g, title, y);
            y += 10;
            int n = names.size() + 1;
            if (!measure) {
                PhoneUi.group(s, g, y, n * 22);
                for (int i = 0; i < n; i++) {
                    String name = i == 0 ? "" : names.get(i - 1);
                    float ry = y + i * 22;
                    boolean sel = name.equals(chosen) || i == 0 && (chosen == null || chosen.isEmpty() || !names.contains(chosen));
                    boolean h = s.hit(8, ry, PhoneGfx.W - 16, 22, () -> {
                        pick.accept(name);
                        PhoneSounds.tap();
                    });
                    if (h) g.rect(8, ry, PhoneGfx.W - 16, 22, s.sep());
                    g.text(g.fit(i == 0 ? "Windows default" : name, PhoneGfx.W - 50, 0.62f), 16, ry + 11 - g.th(0.62f) / 2, s.fg(), 0.62f);
                    if (sel) PhoneUi.glyph(g, "check", PhoneGfx.W - 26, ry + 7, 8, s.accent());
                    if (i < n - 1) PhoneUi.rowSep(s, g, 16, ry + 22);
                }
            }
            return y + n * 22 + 8;
        }

        private float audio(PhoneScreen s, PhoneGfx g, PhoneData.Settings st, float y, boolean measure) {
            if (this.micList == null) {
                this.micList = PhoneCall.mics();
                this.speakerList = PhoneCall.speakers();
            }
            y = deviceList(s, g, y, "Microphone", this.micList, st.micDevice, n -> {
                st.micDevice = n;
                s.data.changed();
                PhoneCall.devicesChanged();
            }, measure);
            y = deviceList(s, g, y + 4, "Headphones / Speakers", this.speakerList, st.speakerDevice, n -> {
                st.speakerDevice = n;
                s.data.changed();
                PhoneCall.devicesChanged();
            }, measure);
            return footer(s, g, y, "Used for FaceTime calls. A change works at once, even during a call.", measure);
        }

        private float wallpapers(PhoneScreen s, PhoneGfx g, PhoneData.Settings st, float y, boolean measure) {
            String[] walls = {"taiga", "amethyst", "badlands", "cabin", "lush_cave", "nether"};
            float gap = 7, tw = (PhoneGfx.W - 16 - gap * 2) / 3f, th = tw * 16f / 9f;
            if (!measure) {
                for (int i = 0; i < walls.length; i++) {
                    String w = walls[i];
                    float x = 8 + (i % 3) * (tw + gap), ty = y + (i / 3) * (th + gap);
                    PhoneGfx.Tex t = PhoneGfx.asset("wall_" + w + ".jpg");
                    boolean sel = st.wallpaper.equals(w);
                    if (sel) g.round(x - 2, ty - 2, tw + 4, th + 4, 7, s.accent());
                    g.round(x, ty, tw, th, 5, s.sep());
                    if (t != null) g.cover(t, x, ty, tw, th, 0xFFFFFFFF);
                    if (sel) {
                        g.circle(x + tw - 8, ty + 8, 5.5f, s.accent());
                        PhoneUi.glyph(g, "check", x + tw - 11.5f, ty + 4.5f, 7, 0xFFFFFFFF);
                    }
                    if (s.hit(x, ty, tw, th, () -> {
                        st.wallpaper = w;
                        s.data.changed();
                    })) g.rect(x, ty, tw, th, 0x22FFFFFF);
                }
            }
            y += 2 * (th + gap) + 4;
            if (!measure) {
                float by = y;
                PhoneUi.group(s, g, y, 24);
                PhoneUi.row(s, g, y, 0xFFFF9500, "photo", "Choose from Gallery", st.wallpaper.startsWith("photo:") ? "In use" : null, () -> s.launch(create("gallery"), PhoneGfx.W / 2, by + 12));
            }
            y += 26;
            return footer(s, g, y, "In Gallery, open a photo and tap Wallpaper.", measure);
        }

        private float display(PhoneScreen s, PhoneGfx g, PhoneData.Settings st, float y, boolean measure) {
            if (!measure) PhoneUi.sectionLabel(s, g, "Appearance", y);
            y += 10;
            if (!measure) {
                PhoneUi.group(s, g, y, 96);
                for (int i = 0; i < 2; i++) {
                    boolean dark = i == 1, sel = st.dark == dark;
                    float cx = PhoneGfx.W / 4f + i * PhoneGfx.W / 2f - (i == 0 ? -6 : 6), px = cx - 17, py = y + 8;
                    boolean h = s.hit(px - 6, py - 4, 46, 90, () -> flip(s, () -> st.dark = dark));
                    g.round(px - 1.5f, py - 1.5f, 37, 59, 6, sel ? s.accent() : (h ? s.sub() : s.sep()));
                    g.round(px, py, 34, 56, 5, dark ? 0xFF0F1015 : 0xFFF2F2F7);
                    for (int r = 0; r < 3; r++) g.round(px + 4, py + 10 + r * 10, 26, 7, 2, dark ? 0xFF2A2B33 : 0xFFFFFFFF);
                    g.rect(px + 4, py + 4, 14, 3, dark ? 0xFFF4F4F6 : 0xFF141418);
                    g.textC(dark ? "Dark" : "Light", cx, py + 62, s.fg(), 0.62f);
                    g.circle(cx, py + 79, 5, sel ? s.accent() : s.sep());
                    if (sel) PhoneUi.glyph(g, "check", cx - 3, py + 76, 6, 0xFFFFFFFF);
                }
            }
            y += 106;
            if (!measure) PhoneUi.sectionLabel(s, g, "Font", y);
            y += 10;
            if (!measure) {
                PhoneUi.group(s, g, y, 58);
                String[] names = {"Minecraft", "Poppins"};
                float cw = (PhoneGfx.W - 16 - 16 - 8) / 2f;
                for (int i = 0; i < 2; i++) {
                    int f = i;
                    boolean sel = st.font == i;
                    float cx0 = 16 + i * (cw + 8), cy0 = y + 6;
                    boolean h = s.hit(cx0, cy0, cw, 46, () -> flip(s, () -> st.font = f));
                    g.round(cx0, cy0, cw, 46, 5, s.dark() ? 0xFF22232A : 0xFFF2F2F7);
                    g.ring(cx0, cy0, cw, 46, 5, sel ? 1.2f : 0.6f, sel ? s.accent() : (h ? s.sub() : s.sep()));
                    // each card shows its own font, whatever the phone uses right now
                    int before = st.font;
                    st.font = i;
                    g.textC("Aa", cx0 + cw / 2, cy0 + 6, s.fg(), 1.3f);
                    g.textC(names[i], cx0 + cw / 2, cy0 + 32, sel ? s.accent() : s.sub(), 0.6f);
                    st.font = before;
                }
            }
            y += 68;
            if (!measure) PhoneUi.sectionLabel(s, g, "Size", y);
            y += 10;
            if (!measure) {
                PhoneUi.group(s, g, y, 48);
                PhoneUi.labelCentre(s, g, y, 24, "Text", 16);
                PhoneUi.segmented(s, g, PhoneGfx.W - 16 - 84, y + 4, 84, new String[]{"S", "M", "L"}, st.textSize, i -> flip(s, () -> st.textSize = i));
                PhoneUi.rowSep(s, g, 16, y + 24);
                PhoneUi.labelCentre(s, g, y + 24, 24, "Phone", 16);
                PhoneUi.segmented(s, g, PhoneGfx.W - 16 - 84, y + 28, 84, new String[]{"S", "M", "L"}, st.phoneSize, i -> flip(s, () -> st.phoneSize = i));
            }
            y += 58;
            if (!measure) PhoneUi.sectionLabel(s, g, "Brightness", y);
            y += 10;
            if (!measure) {
                PhoneUi.group(s, g, y, 26);
                PhoneUi.glyph(g, "sun", 16, y + 10, 6, s.sub());
                PhoneUi.slider(s, g, 30, y + 6, PhoneGfx.W - 60, (st.brightness - 0.35f) / 0.65f, v -> {
                    st.brightness = 0.35f + v * 0.65f;
                    s.data.changed();
                });
                PhoneUi.glyph(g, "sun", PhoneGfx.W - 25, y + 8, 9, s.sub());
            }
            y += 36;
            if (!measure) PhoneUi.sectionLabel(s, g, "Accent colour", y);
            y += 10;
            if (!measure) {
                PhoneUi.group(s, g, y, 28);
                int[] accents = {0xFF2F8CFF, 0xFF34C759, 0xFFFF9F0A, 0xFFFF375F, 0xFFAF52DE, 0xFF5AC8FA, 0xFFFFCC00};
                float step = 21, x0 = PhoneGfx.W / 2f - step * (accents.length - 1) / 2f;
                for (int i = 0; i < accents.length; i++) {
                    int c = accents[i];
                    float cx = x0 + i * step;
                    s.hit(cx - 9, y + 5, 18, 18, () -> flip(s, () -> st.accent = c));
                    if (st.accent == c) g.circle(cx, y + 14, 8.5f, s.fg());
                    g.circle(cx, y + 14, 7, c);
                }
            }
            return y + 36;
        }

        private float notifications(PhoneScreen s, PhoneGfx g, PhoneData.Settings st, float y, boolean measure) {
            if (!measure) PhoneUi.group(s, g, y, 48);
            y = toggleRow(s, g, y, "Banners in game", st.banners, () -> st.banners = !st.banners, true, measure);
            y = toggleRow(s, g, y, "Show message text", st.previews, () -> st.previews = !st.previews, false, measure);
            y = footer(s, g, y + 2, "Banners show new messages, calls and friend requests at the top of the screen while you play.", measure);
            y += 8;
            if (!measure) PhoneUi.group(s, g, y, 24);
            y = toggleRow(s, g, y, "Do Not Disturb", st.dnd, () -> st.dnd = !st.dnd, false, measure);
            return footer(s, g, y + 2, "Keeps the phone quiet: no banners, no ringing. Messages still arrive.", measure);
        }

        private float privacy(PhoneScreen s, PhoneGfx g, PhoneData.Settings st, float y, boolean measure) {
            if (!measure) PhoneUi.group(s, g, y, 48);
            y = toggleRow(s, g, y, "Others see my phone", st.showToOthers, () -> st.showToOthers = !st.showToOthers, true, measure);
            y = toggleRow(s, g, y, "Allow friend requests", st.openRequests, () -> st.openRequests = !st.openRequests, false, measure);
            y = footer(s, g, y + 2, "Other HookVisuals players see the phone in your hand while you use it.", measure);
            y += 8;
            if (!measure) {
                PhoneUi.group(s, g, y, 50);
                g.round(14, y + 7, 16, 16, 4, GREEN);
                PhoneUi.glyph(g, "lock", 18, y + 11, 8, 0xFFFFFFFF);
                g.text("End-to-end encrypted", 37, y + 15 - g.th(0.68f) / 2, s.fg(), 0.68f);
                List<String> l = g.wrap("Messages, photos and calls are locked with keys that never leave this PC. The server only passes on sealed data.", PhoneGfx.W - 32, 0.5f);
                for (int i = 0; i < Math.min(3, l.size()); i++) g.text(l.get(i), 16, y + 28 + i * 8, s.sub(), 0.5f);
            }
            y += 58;
            if (!measure) PhoneUi.sectionLabel(s, g, "TikTok", y);
            y += 10;
            if (!measure) {
                float by = y;
                PhoneUi.group(s, g, y, 24);
                if (!this.confirmTikTok) {
                    PhoneUi.button(s, g, 8, by, PhoneGfx.W - 16, 24, "Sign out of TikTok", s.card(), 0xFFFF453A, () -> this.confirmTikTok = true);
                } else {
                    float w = (PhoneGfx.W - 22) / 2;
                    PhoneUi.button(s, g, 8, by, w, 24, "Sign out", 0xFFFF3B30, 0xFFFFFFFF, () -> {
                        this.confirmTikTok = false;
                        this.tiktokNote = "Signing out…";
                        PhoneNet.action(() -> this.tiktokNote = PhoneTikTok.signOut() ? "Signed out of TikTok on this PC" : "Could not remove the TikTok login");
                    });
                    PhoneUi.button(s, g, 14 + w, by, w, 24, "Cancel", s.card(), s.fg(), () -> this.confirmTikTok = false);
                }
            }
            y += 26;
            y = footer(s, g, y, this.tiktokNote.isEmpty() ? "Removes the TikTok login and browsing data that are kept on this PC." : this.tiktokNote, measure);
            y += 8;
            if (!measure) PhoneUi.sectionLabel(s, g, "YouTube", y);
            y += 10;
            if (!measure) {
                float by = y;
                PhoneUi.group(s, g, y, 24);
                if (!this.confirmYouTube) {
                    PhoneUi.button(s, g, 8, by, PhoneGfx.W - 16, 24, "Sign out of YouTube", s.card(), 0xFFFF453A, () -> this.confirmYouTube = true);
                } else {
                    float w = (PhoneGfx.W - 22) / 2;
                    PhoneUi.button(s, g, 8, by, w, 24, "Sign out", 0xFFFF3B30, 0xFFFFFFFF, () -> {
                        this.confirmYouTube = false;
                        this.youtubeNote = "Signing out…";
                        PhoneNet.action(() -> this.youtubeNote = PhoneYouTube.signOut() ? "Signed out of YouTube on this PC" : "Could not remove the YouTube login");
                    });
                    PhoneUi.button(s, g, 14 + w, by, w, 24, "Cancel", s.card(), s.fg(), () -> this.confirmYouTube = false);
                }
            }
            y += 26;
            y = footer(s, g, y, this.youtubeNote.isEmpty() ? "Removes the Google login and browsing data that YouTube keeps on this PC." : this.youtubeNote, measure);
            y += 8;
            if (!measure) PhoneUi.sectionLabel(s, g, "Netflix", y);
            y += 10;
            if (!measure) {
                float by = y;
                PhoneUi.group(s, g, y, 24);
                if (!this.confirmNetflix) {
                    PhoneUi.button(s, g, 8, by, PhoneGfx.W - 16, 24, "Sign out of Netflix", s.card(), 0xFFFF453A, () -> this.confirmNetflix = true);
                } else {
                    float w = (PhoneGfx.W - 22) / 2;
                    PhoneUi.button(s, g, 8, by, w, 24, "Sign out", 0xFFFF3B30, 0xFFFFFFFF, () -> {
                        this.confirmNetflix = false;
                        this.netflixNote = "Signing out…";
                        PhoneNet.action(() -> this.netflixNote = PhoneNetflix.signOut() ? "Signed out of Netflix on this PC" : "Could not remove the Netflix login");
                    });
                    PhoneUi.button(s, g, 14 + w, by, w, 24, "Cancel", s.card(), s.fg(), () -> this.confirmNetflix = false);
                }
            }
            y += 26;
            y = footer(s, g, y, this.netflixNote.isEmpty() ? "Removes the Netflix login and browsing data that are kept on this PC." : this.netflixNote, measure);
            y += 8;
            if (!measure) PhoneUi.sectionLabel(s, g, "WhatsApp", y);
            y += 10;
            if (!measure) {
                float by = y;
                PhoneUi.group(s, g, y, 24);
                if (!this.confirmWhatsApp) {
                    PhoneUi.button(s, g, 8, by, PhoneGfx.W - 16, 24, "Unlink WhatsApp", s.card(), 0xFFFF453A, () -> this.confirmWhatsApp = true);
                } else {
                    float w = (PhoneGfx.W - 22) / 2;
                    PhoneUi.button(s, g, 8, by, w, 24, "Unlink", 0xFFFF3B30, 0xFFFFFFFF, () -> {
                        this.confirmWhatsApp = false;
                        this.whatsappNote = "Unlinking…";
                        PhoneNet.action(() -> this.whatsappNote = PhoneWhatsApp.signOut() ? "WhatsApp unlinked from this PC" : "Could not remove the WhatsApp data");
                    });
                    PhoneUi.button(s, g, 14 + w, by, w, 24, "Cancel", s.card(), s.fg(), () -> this.confirmWhatsApp = false);
                }
            }
            y += 26;
            return footer(s, g, y, this.whatsappNote.isEmpty() ? "Removes the WhatsApp link and its data from this PC. (Also remove it on your phone under Linked devices.)" : this.whatsappNote, measure);
        }

        private float general(PhoneScreen s, PhoneGfx g, PhoneData.Settings st, float y, boolean measure) {
            if (!measure) PhoneUi.sectionLabel(s, g, "About", y);
            y += 10;
            String[][] about = {{"Name", myName()}, {"Status", PhoneNet.online ? "Online" : "Offline"}, {"Friends", String.valueOf(PhoneNet.friends.size())}, {"Photos", String.valueOf(PhoneMedia.photos().size())}, {"Version", "Hook Phone 1.0"}};
            if (!measure) {
                PhoneUi.group(s, g, y, about.length * 24);
                for (int i = 0; i < about.length; i++) {
                    float ry = y + i * 24;
                    PhoneUi.labelCentre(s, g, ry, 24, about[i][0], 16);
                    g.textR(g.fit(about[i][1], 90, 0.62f), PhoneGfx.W - 16, ry + 12 - g.th(0.62f) / 2, s.sub(), 0.62f);
                    if (i < about.length - 1) PhoneUi.rowSep(s, g, 16, ry + 24);
                }
            }
            y += about.length * 24 + 10;
            if (!measure) PhoneUi.sectionLabel(s, g, "Date & time", y);
            y += 10;
            if (!measure) PhoneUi.group(s, g, y, 24);
            return toggleRow(s, g, y, "24-hour clock", st.clock24, () -> st.clock24 = !st.clock24, false, measure) + 8;
        }
    }

    // =================================================================== App Store

    static final class AppStore extends App {
        private final java.util.Map<String, Long> installing = new java.util.HashMap<>();
        private final java.util.Set<String> failed = new java.util.HashSet<>();
        /** The app whose page is open, or null for the list. */
        Info page;
        private final long openedAt = System.currentTimeMillis();
        private static final String[] FEATURED = {"chess", "netflix", "maps", "beeline"};
        private static final java.util.Map<String, String> CATEGORY = java.util.Map.of(
            "beeline", "Game", "tiktok", "Social", "youtube", "Video", "whatsapp", "Chat", "calc", "Utilities",
            "notes", "Productivity", "world", "Navigation", "maps", "Navigation", "netflix", "Films & series", "chess", "Board game");
        private static final java.util.Map<String, String> TAGLINE = java.util.Map.of(
            "netflix", "Films and series", "maps", "Your worlds, mapped", "beeline", "How far can you fly?", "chess", "Checkmate your friends");
        private static final java.util.Map<String, String> ART = java.util.Map.of(
            "netflix", "wall_nether.jpg", "maps", "wall_taiga.jpg", "beeline", "wall_badlands.jpg", "chess", "wall_cabin.jpg");

        static String category(String id) {
            return CATEGORY.getOrDefault(id, "App");
        }

        @Override
        boolean back(PhoneScreen s) {
            if (this.page != null) {
                this.page = null;
                this.sc.off = 0;
                return true;
            }
            return false;
        }

        private void tickInstall(PhoneScreen s) {
            for (var it = this.installing.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                Float p = PhoneInstall.progress(e.getKey());
                if (p != null && p < 0f) {
                    // the download failed or did not pass the safety check: nothing is installed
                    it.remove();
                    PhoneInstall.forget(e.getKey());
                    this.failed.add(e.getKey());
                    continue;
                }
                if (p == null || p < 2f || System.currentTimeMillis() - e.getValue() < 700L) continue;
                it.remove();
                PhoneInstall.forget(e.getKey());
                if (!s.data.settings.installed.contains(e.getKey())) s.data.settings.installed.add(e.getKey());
                s.data.changed();
                PhoneSounds.message();
            }
        }

        /** GET / OPEN / progress ring, centred in a w x h pill at x, y. */
        private void action(PhoneScreen s, PhoneGfx g, Info i, float x, float y, float w, float h, boolean onDark) {
            Long started = this.installing.get(i.id);
            float cx = x + w / 2, cy = y + h / 2;
            if (started != null) {
                Float prog = PhoneInstall.progress(i.id);
                float t01 = prog == null ? 0f : Math.max(0f, Math.min(1f, prog));
                float r = h / 2 - 1;
                g.circle(cx, cy, r, onDark ? 0x55FFFFFF : s.sep());
                g.circle(cx, cy, r - 1.6f, onDark ? 0xFF1C1C1E : s.bg());
                for (int k = 0; k < 120; k++) {
                    if (k * 3 > t01 * 360f) break;
                    double a = Math.toRadians(k * 3 - 90);
                    g.circle(cx + (float) Math.cos(a) * (r - 0.8f), cy + (float) Math.sin(a) * (r - 0.8f), 0.85f, s.accent());
                }
                g.round(cx - 1.75f, cy - 1.75f, 3.5f, 3.5f, 0.8f, s.accent());
                return;
            }
            boolean has = s.data.settings.installed.contains(i.id);
            int bg = onDark ? 0x40FFFFFF : (s.dark() ? 0xFF2C2D35 : 0xFFE9E9EE);
            int fg = onDark ? 0xFFFFFFFF : s.accent();
            if (has) PhoneUi.button(s, g, x, y, w, h, "OPEN", bg, fg, () -> s.launch(create(i.id), cx, cy));
            else PhoneUi.button(s, g, x, y, w, h, this.failed.contains(i.id) ? "RETRY" : "GET", bg, this.failed.contains(i.id) ? 0xFFFF9F0A : fg, () -> {
                // the app is downloaded from the Hook server and checked before it shows up
                this.failed.remove(i.id);
                this.installing.put(i.id, System.currentTimeMillis());
                PhoneInstall.install(i.id);
            });
        }

        /** The store in sections, so it reads like a shop and not like a list. Apps not named here land in "More". */
        private static final String[][] SECTIONS = {
            {"Games", "beeline", "chess"},
            {"Watch", "youtube", "tiktok", "netflix"},
            {"Chat", "whatsapp"},
            {"Tools", "maps", "world", "notes", "calc"}};
        private static final float ROW = 42;

        private static List<Object[]> sections() {
            List<Object[]> out = new ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (String[] sec : SECTIONS) {
                List<Info> list = new ArrayList<>();
                for (int k = 1; k < sec.length; k++) {
                    Info i = info(sec[k]);
                    if (i != null && i.store) {
                        list.add(i);
                        seen.add(i.id);
                    }
                }
                if (!list.isEmpty()) out.add(new Object[]{sec[0], list});
            }
            List<Info> more = new ArrayList<>();
            for (Info i : APPS) if (i.store && !seen.contains(i.id)) more.add(i);
            if (!more.isEmpty()) out.add(new Object[]{"More", more});
            return out;
        }

        /** The first sentence of the description: what the app is, in one line. */
        private static String shortLine(Info i) {
            String b = i.blurb;
            int dot = b.indexOf(". ");
            return dot > 0 ? b.substring(0, dot) : b.endsWith(".") ? b.substring(0, b.length() - 1) : b;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            tickInstall(s);
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, s.bg());
            if (this.page != null) {
                page(s, g, this.page);
                return;
            }
            List<Object[]> secs = sections();
            int total = 0, have = 0;
            for (Info i : APPS) if (i.store) {
                total++;
                if (s.data.settings.installed.contains(i.id)) have++;
            }
            float listTop = 18, headH = 44, featH = 104;
            float content = headH + featH + 18;
            for (Object[] sec : secs) content += 14 + ((List<?>) sec[1]).size() * ROW + 12;
            content += 10;
            this.sc.update(s.dt, content, PhoneGfx.H - listTop);
            this.sc.top = listTop;
            g.clip(0, listTop, PhoneGfx.W, PhoneGfx.H - listTop);
            float y = 22 - this.sc.off;
            // header: title and how many apps you have
            g.text("App Store", 16, y, s.fg(), 1.35f);
            g.text(have + " of " + total + " apps installed", 16, y + g.th(1.35f) + 4, s.sub(), 0.55f);
            y += headH;
            // featured: one card at a time, changes every 5 seconds (or tap a dot)
            int fi = this.featured >= 0 ? this.featured : (int) ((System.currentTimeMillis() - this.openedAt) / 5000L) % FEATURED.length;
            Info f = info(FEATURED[fi]);
            float cx0 = 8, cw = PhoneGfx.W - 16, ch = 96;
            g.round(cx0, y, cw, ch, 8, 0xFF1C1C1E);
            PhoneGfx.Tex art = PhoneGfx.asset(ART.get(f.id));
            if (art != null) g.cover(art, cx0, y, cw, ch, 0xFFB8B8B8);
            g.gradient(cx0, y + 28, cw, ch - 28, 0x00000000, 0xEE000000);
            g.cornerMask(cx0, y, cw, ch, 8, s.bg());
            String tag = fi == 2 ? "FEATURED" : "NEW";
            float tagW = g.tw(tag, 0.5f) + 10;
            g.round(cx0 + 8, y + 8, tagW, 11, 2.5f, fi == 2 ? 0xFFFFCC00 : 0xFFFF453A);
            g.textC(tag, cx0 + 8 + tagW / 2, y + 8 + (11 - g.th(0.5f)) / 2, fi == 2 ? 0xFF1C1C1E : 0xFFFFFFFF, 0.5f);
            float iy = y + ch - 36;
            g.image(PhoneGfx.asset(f.icon), cx0 + 8, iy, 28, 28);
            g.text(g.fit(f.name, cw - 100, 0.85f), cx0 + 44, iy + 14 - g.th(0.85f) - 1, 0xFFFFFFFF, 0.85f);
            g.text(g.fit(TAGLINE.getOrDefault(f.id, ""), cw - 100, 0.55f), cx0 + 44, iy + 16, 0xCCFFFFFF, 0.55f);
            action(s, g, f, cx0 + cw - 52, iy + 6, 44, 16, true);
            final Info ff = f;
            s.hit(cx0, y, cw - 56, ch, () -> {
                this.page = ff;
                this.sc.off = 0;
            });
            float dotsY = y + ch + 7;
            for (int k = 0; k < FEATURED.length; k++) {
                float dx = PhoneGfx.W / 2 - (FEATURED.length - 1) * 4.5f + k * 9;
                int kk = k;
                s.hit(dx - 4, dotsY - 4, 8, 8, () -> this.featured = kk);
                if (k == fi) g.round(dx - 4, dotsY - 1.6f, 8, 3.2f, 1.6f, s.fg());
                else g.circle(dx, dotsY, 1.6f, s.sep());
            }
            y += featH + 18;
            // the sections
            for (Object[] sec : secs) {
                @SuppressWarnings("unchecked") List<Info> list = (List<Info>) sec[1];
                PhoneUi.sectionLabel(s, g, (String) sec[0], y);
                g.textR(String.valueOf(list.size()), PhoneGfx.W - 16, y, s.sub(), 0.6f);
                y += 14;
                PhoneUi.group(s, g, y, list.size() * ROW);
                for (int k = 0; k < list.size(); k++) {
                    Info i = list.get(k);
                    float ry = y + k * ROW;
                    boolean h = s.hit(8, ry, PhoneGfx.W - 16 - 60, ROW, () -> {
                        this.page = i;
                        this.sc.off = 0;
                    });
                    if (h) g.rect(8, ry, PhoneGfx.W - 16, ROW, PhoneGfx.alpha(s.sep(), 0.6f));
                    float is = 30, ix = 16, icy = ry + (ROW - is) / 2;
                    g.image(PhoneGfx.asset(i.icon), ix, icy, is, is);
                    float tx = ix + is + 9, tw = PhoneGfx.W - tx - 16 - 52;
                    float nameH = g.th(0.72f), lineH = g.th(0.52f), block = nameH + 3 + lineH, ty = ry + (ROW - block) / 2;
                    g.text(g.fit(i.name, tw, 0.72f), tx, ty, s.fg(), 0.72f);
                    g.text(g.fit(shortLine(i), tw, 0.52f), tx, ty + nameH + 3, s.sub(), 0.52f);
                    action(s, g, i, PhoneGfx.W - 16 - 46, ry + (ROW - 16) / 2, 46, 16, false);
                    if (k < list.size() - 1) PhoneUi.rowSep(s, g, tx, ry + ROW - 0.5f);
                }
                y += list.size() * ROW + 12;
            }
            g.unclip();
            this.sc.paint(s, g);
            g.rect(0, 0, PhoneGfx.W, 18, s.bg());
        }

        /** Featured card picked by a dot (-1: rotate by itself). */
        private int featured = -1;

        /** One app's page: picture, big icon, name, GET / OPEN, facts, the full description, remove. */
        private void page(PhoneScreen s, PhoneGfx g, Info i) {
            float top = 37;
            List<String> lines = g.wrap(i.blurb, PhoneGfx.W - 40, 0.62f);
            PhoneGfx.Tex art = PhoneGfx.asset(ART.getOrDefault(i.id, "wall_taiga.jpg"));
            float content = 8 + 64 + 12 + 40 + 14 + g.th(0.72f) + 8 + lines.size() * (g.th(0.62f) + 3) + 16 + (art != null ? 100 : 0) + 34;
            this.sc.update(s.dt, content, PhoneGfx.H - top);
            this.sc.top = top;
            g.clip(0, top, PhoneGfx.W, PhoneGfx.H - top);
            float y = top + 8 - this.sc.off;
            // icon, name, category, the button
            g.image(PhoneGfx.asset(i.icon), 16, y, 64, 64);
            float tx = 90, tw = PhoneGfx.W - tx - 16;
            g.text(g.fit(i.name, tw, 1f), tx, y + 4, s.fg(), 1f);
            g.text(g.fit(category(i.id), tw, 0.6f), tx, y + 6 + g.th(1f), s.sub(), 0.6f);
            action(s, g, i, tx, y + 64 - 18, 56, 18, false);
            y += 64 + 12;
            // three facts in a row, split by thin lines
            PhoneUi.group(s, g, y, 40);
            String[][] facts = {{"CATEGORY", category(i.id)}, {"PRICE", "Free"}, {"DEVELOPER", "Hook"}};
            float colW = (PhoneGfx.W - 16) / 3f;
            for (int k = 0; k < 3; k++) {
                float ccx = 8 + colW * k + colW / 2;
                g.textC(facts[k][0], ccx, y + 9, s.sub(), 0.45f);
                g.textC(g.fit(facts[k][1], colW - 8, 0.66f), ccx, y + 21, s.fg(), 0.66f);
                if (k > 0) g.rect(8 + colW * k, y + 9, 0.5f, 22, s.sep());
            }
            y += 40 + 14;
            // a look inside
            if (art != null) {
                float pw = PhoneGfx.W - 16, ph = 88;
                g.cover(art, 8, y, pw, ph, 0xFFFFFFFF);
                g.cornerMask(8, y, pw, ph, 8, s.bg());
                g.image(PhoneGfx.asset(i.icon), 8 + pw / 2 - 16, y + ph / 2 - 16, 32, 32);
                y += ph + 12;
            }
            g.text("About this app", 16, y, s.fg(), 0.72f);
            y += g.th(0.72f) + 8;
            for (String l : lines) {
                g.text(l, 16, y, s.sub(), 0.62f);
                y += g.th(0.62f) + 3;
            }
            y += 16;
            if (s.data.settings.installed.contains(i.id)) {
                PhoneUi.button(s, g, 16, y, PhoneGfx.W - 32, 20, "Delete app", s.dark() ? 0xFF2C2D35 : 0xFFE9E9EE, 0xFFFF453A, () -> s.askDelete(i));
            }
            g.unclip();
            this.sc.paint(s, g);
            PhoneUi.navBar(s, g, "", "Apps", () -> back(s));
        }
    }

    // =================================================================== Bee Line (game)

    static final class BeeLine extends App {
        private float beeY = 150, vel, t, speed = 62, nextGate;
        private final List<float[]> gates = new ArrayList<>(); // x, gapY, scored
        private int score;
        private int stateG; // 0 ready, 1 flying, 2 crashed
        private long crashedAt;
        private float acc;
        private boolean sharing;

        @Override
        boolean lightStatus() {
            return true;
        }

        private void flap() {
            if (this.stateG == 0) this.stateG = 1;
            if (this.stateG == 1) {
                this.vel = -118;
                PhoneSounds.tap();
            } else if (this.stateG == 2 && System.currentTimeMillis() - this.crashedAt > 500 && !this.sharing) {
                reset();
            }
        }

        private void reset() {
            this.beeY = 150;
            this.vel = 0;
            this.gates.clear();
            this.score = 0;
            this.stateG = 0;
            this.nextGate = 0;
            this.speed = 62;
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            if (code == 32 || code == 265 || code == 87) {
                flap();
                return true;
            }
            return false;
        }

        @Override
        void press(PhoneScreen s, float x, float y) {
            if (y > 20 && y < PhoneGfx.H && x > 0 && x < PhoneGfx.W && !this.sharing) flap();
        }

        @Override
        void drag(PhoneScreen s, float dx, float dy) {
        }

        private void step(float dt) {
            this.t += dt;
            if (this.stateG != 1) {
                if (this.stateG == 0) this.beeY = 150 + (float) Math.sin(this.t * 3) * 6;
                return;
            }
            this.vel += 380 * dt;
            this.beeY += this.vel * dt;
            this.speed = Math.min(110, 62 + this.score * 1.6f);
            this.nextGate -= dt * this.speed;
            if (this.nextGate <= 0) {
                float gap = 70 + (float) Math.random() * (PhoneGfx.H - 190);
                this.gates.add(new float[]{PhoneGfx.W + 10, gap, 0});
                this.nextGate = 96;
            }
            float gapH = Math.max(54, 70 - this.score * 0.6f);
            for (float[] gt : this.gates) {
                gt[0] -= this.speed * dt;
                if (gt[2] == 0 && gt[0] + 18 < 44) {
                    gt[2] = 1;
                    this.score++;
                    PhoneSounds.tap();
                }
                // collision (bee is a 12 x 10 box at x 44)
                if (gt[0] < 44 + 11 && gt[0] + 18 > 44 + 1) {
                    if (this.beeY - 4 < gt[1] - gapH / 2 || this.beeY + 4 > gt[1] + gapH / 2) crash();
                }
            }
            this.gates.removeIf(gt -> gt[0] < -30);
            if (this.beeY > PhoneGfx.H - 30 || this.beeY < 22) crash();
        }

        private void crash() {
            if (this.stateG != 1) return;
            this.stateG = 2;
            this.crashedAt = System.currentTimeMillis();
            PhoneData d = PhoneData.get();
            if (this.score > d.gameBest) {
                d.gameBest = this.score;
                d.changed();
            }
            PhoneSounds.hangup();
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            this.acc += s.dt;
            while (this.acc > 1 / 120f) {
                step(1 / 120f);
                this.acc -= 1 / 120f;
            }
            // sky, hills, clouds (parallax)
            g.gradient(0, 0, PhoneGfx.W, PhoneGfx.H, 0xFF6EC6FF, 0xFFBFE8FF);
            float far = (this.t * (this.stateG == 1 ? this.speed : 20) * 0.2f) % 60;
            for (int i = -1; i < 5; i++) {
                float cx = i * 60 - far;
                g.rect(cx + 10, 60 + (i & 1) * 18, 26, 6, 0xEEFFFFFF);
                g.rect(cx + 16, 56 + (i & 1) * 18, 14, 4, 0xEEFFFFFF);
            }
            float mid = (this.t * (this.stateG == 1 ? this.speed : 20) * 0.45f) % 40;
            for (int i = -1; i < 7; i++) {
                float hx = i * 40 - mid;
                float hh = 26 + (i * 37 & 15);
                g.rect(hx, PhoneGfx.H - 30 - hh, 40, hh, 0xFF59B84A);
                g.rect(hx, PhoneGfx.H - 30 - hh, 40, 3, 0xFF6FD25A);
            }
            // log gates
            float gapH = Math.max(54, 70 - this.score * 0.6f);
            for (float[] gt : this.gates) {
                float x = gt[0], top = gt[1] - gapH / 2, bot = gt[1] + gapH / 2;
                drawLog(g, x, 0, top);
                drawLog(g, x, bot, PhoneGfx.H - 30 - bot);
            }
            // ground (grass block)
            float gr = (this.t * (this.stateG == 1 ? this.speed : 20)) % 8;
            g.rect(0, PhoneGfx.H - 30, PhoneGfx.W, 30, 0xFF866043);
            g.rect(0, PhoneGfx.H - 30, PhoneGfx.W, 5, 0xFF5FAA3A);
            for (int i = -1; i < 25; i++) g.rect(i * 8 - gr, PhoneGfx.H - 25, 4, 2, 0xFF4E9030);
            // bee
            drawBee(g, 44, this.beeY, this.vel);
            // score
            String sc = String.valueOf(this.score);
            g.textC(sc, PhoneGfx.W / 2 + 0.8f, 30.8f, 0x88000000, 2f);
            g.textC(sc, PhoneGfx.W / 2, 30, 0xFFFFFFFF, 2f);
            if (this.stateG == 0) {
                g.round(30, 196, PhoneGfx.W - 60, 40, 8, 0x88000000);
                g.textC("Tap or press Space", PhoneGfx.W / 2, 204, 0xFFFFFFFF, 0.75f);
                g.textC("Best: " + PhoneData.get().gameBest, PhoneGfx.W / 2, 220, 0xFFFFDD55, 0.65f);
            }
            if (this.stateG == 2) {
                g.round(20, 110, PhoneGfx.W - 40, 110, 10, 0xEE1C1D24);
                g.textC("Crashed!", PhoneGfx.W / 2, 120, 0xFFFFFFFF, 1.1f);
                g.textC("Score " + this.score + "   Best " + PhoneData.get().gameBest, PhoneGfx.W / 2, 140, 0xFFFFDD55, 0.7f);
                if (this.sharing) {
                    float yy = 156;
                    if (PhoneNet.friends.isEmpty()) g.textC("No friends yet", PhoneGfx.W / 2, yy + 6, 0xAAFFFFFF, 0.6f);
                    for (PhoneNet.Friend f : PhoneNet.friends) {
                        if (yy > 205) break;
                        boolean h = s.hit(24, yy, PhoneGfx.W - 48, 16, () -> {
                            PhoneNet.sendScore(f.uuid(), this.score);
                            this.sharing = false;
                        });
                        if (h) g.rect(24, yy, PhoneGfx.W - 48, 16, 0x22FFFFFF);
                        g.head(f.uuid(), f.name(), 28, yy + 2, 12);
                        g.text(f.name(), 44, yy + 4, 0xFFFFFFFF, 0.62f);
                        yy += 16;
                    }
                } else {
                    PhoneUi.button(s, g, 30, 160, PhoneGfx.W - 60, 20, "Play again", 0xFF34C759, 0xFFFFFFFF, this::reset);
                    PhoneUi.button(s, g, 30, 186, PhoneGfx.W - 60, 20, "Send score to a friend", 0xFF2F8CFF, 0xFFFFFFFF, () -> this.sharing = true);
                }
            }
        }

        private static void drawLog(PhoneGfx g, float x, float y, float h) {
            if (h <= 0) return;
            g.rect(x, y, 18, h, 0xFF6B4F2A);
            for (float yy = y; yy < y + h; yy += 6) {
                g.rect(x + 3, yy + 1, 2, 4, 0xFF5A4122);
                g.rect(x + 11, yy + 3, 2, 3, 0xFF5A4122);
            }
            g.rect(x, y, 2, h, 0xFF7E5E34);
            g.rect(x + 16, y, 2, h, 0xFF4D381D);
        }

        private static void drawBee(PhoneGfx g, float x, float y, float vel) {
            float flap = (System.currentTimeMillis() / 60) % 2 == 0 ? -3 : 0;
            g.rect(x + 3, y - 8 + flap, 5, 4, 0xDDF4FBFF);
            g.rect(x + 2, y - 5, 12, 10, 0xFFFFD23A);
            g.rect(x + 5, y - 5, 2, 10, 0xFF2A2118);
            g.rect(x + 9, y - 5, 2, 10, 0xFF2A2118);
            g.rect(x + 12, y - 3, 2, 2, 0xFFFFFFFF);
            g.rect(x + 13, y - 3, 1, 1, 0xFF000000);
            g.rect(x, y - 1, 2, 2, 0xFF2A2118);
        }
    }

    // =================================================================== TikTok

    static final class TikTok extends App {
        /** The page sits between the status bar and a thin strip for the home bar (so TikTok's own bottom bar can be tapped). */
        static final float TOP = 18, SAFE = 10, VIEW_H = PhoneGfx.H - TOP - SAFE;
        private boolean touching;
        private float tx, ty;
        private long moveAt;

        @Override
        boolean lightStatus() {
            return true;
        }

        private static boolean inView(float x, float y) {
            return x >= 0 && x <= PhoneGfx.W && y >= TOP && y <= TOP + VIEW_H;
        }

        @Override
        void closed() {
            PhoneTikTok.close();
        }

        private static double cssX(float x) {
            return Math.max(0, Math.min(PhoneTikTok.CSS_W - 1, x / PhoneGfx.W * PhoneTikTok.CSS_W));
        }

        private static double cssY(float y) {
            return Math.max(0, Math.min(PhoneTikTok.CSS_H - 1, (y - TOP) / VIEW_H * PhoneTikTok.CSS_H));
        }

        @Override
        boolean back(PhoneScreen s) {
            // Esc / right click: one page back inside TikTok first, then out of the app
            if (PhoneTikTok.ready && PhoneTikTok.canGoBack()) {
                PhoneTikTok.back();
                return true;
            }
            return false;
        }

        @Override
        void press(PhoneScreen s, float x, float y) {
            this.touching = inView(x, y) && PhoneTikTok.ready && !PhoneTikTok.wall; // the login prompt takes the taps
            if (!this.touching) return;
            this.tx = x;
            this.ty = y;
            this.sy = y;
            this.swipe = PhoneTikTok.desktopFeed && PhoneTikTok.onFeed;
            PhoneTikTok.touch("touchStart", cssX(x), cssY(y));
        }

        private float sy;
        private boolean swipe;

        @Override
        void drag(PhoneScreen s, float dx, float dy) {
            if (!this.touching) return;
            this.tx += dx;
            this.ty += dy;
            long now = System.nanoTime();
            if (now - this.moveAt < 12_000_000L) return;
            this.moveAt = now;
            if (this.swipe) return; // the feed moves a whole video when the finger lifts
            PhoneTikTok.touch("touchMove", cssX(this.tx), cssY(this.ty));
        }

        @Override
        void release(PhoneScreen s) {
            if (!this.touching) return;
            this.touching = false;
            if (this.swipe && Math.abs(this.ty - this.sy) > 14) {
                PhoneTikTok.touch("touchEnd", cssX(this.tx), cssY(this.ty));
                PhoneTikTok.flick(this.ty < this.sy);
                return;
            }
            PhoneTikTok.touch("touchMove", cssX(this.tx), cssY(this.ty));
            PhoneTikTok.touch("touchEnd", cssX(this.tx), cssY(this.ty));
        }

        @Override
        void scroll(PhoneScreen s, float v) {
            // one wheel notch = exactly one video, however hard the wheel is turned
            if (v != 0) PhoneTikTok.flick(v < 0);
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            boolean ctrl = net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 341) || net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 345);
            if (ctrl && code == 86) {
                try {
                    PhoneTikTok.paste(org.lwjgl.glfw.GLFW.glfwGetClipboardString(class_310.method_1551().method_22683().method_4490()));
                } catch (Throwable ignored) {
                }
                return true;
            }
            PhoneTikTok.key(code);
            return true; // every key belongs to TikTok while it is open (Esc / home button leave)
        }

        @Override
        void chr(PhoneScreen s, char c) {
            PhoneTikTok.type(c);
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            PhoneTikTok.shown();
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0xFF000000);
            PhoneGfx.Tex t = PhoneTikTok.loggingIn() ? null : PhoneTikTok.texture();
            if (t != null) {
                PhoneTikTok.viewPixels(s.g.X(PhoneGfx.W) - s.g.X(0));
                g.pixelImage(t, 0, TOP, PhoneGfx.W, VIEW_H);
                if (PhoneTikTok.wall) {
                    // TikTok stops the feed for guests after about two videos: say so and offer the login
                    g.rect(0, TOP, PhoneGfx.W, VIEW_H, 0xB0000000);
                    float cy = PhoneGfx.H / 2 - 44;
                    g.round(14, cy, PhoneGfx.W - 28, 104, 12, 0xF21E1F26);
                    g.textC("Log in to keep watching", PhoneGfx.W / 2, cy + 12, 0xFFFFFFFF, 0.72f);
                    List<String> l = g.wrap("Without an account TikTok only shows a couple of videos. Log in once and the feed keeps going.", PhoneGfx.W - 50, 0.52f);
                    for (int i = 0; i < l.size(); i++) g.textC(l.get(i), PhoneGfx.W / 2, cy + 28 + i * 8.5f, 0xAAFFFFFF, 0.52f);
                    float by = cy + 34 + l.size() * 8.5f + 4;
                    PhoneUi.button(s, g, 26, by, PhoneGfx.W - 52, 20, "Log in", 0xFFFE2C55, 0xFFFFFFFF, PhoneTikTok::openLogin);
                    PhoneUi.button(s, g, 26, by + 24, PhoneGfx.W - 52, 16, "Not now", 0x00000000, 0xCCFFFFFF, PhoneTikTok::dismissWall);
                }
                return;
            }
            // splash, like an app starting
            PhoneGfx.Tex icon = PhoneGfx.asset("icon_tiktok.png");
            float pulse = (float) (Math.sin(System.currentTimeMillis() / 300.0) * 0.5 + 0.5);
            float iy = PhoneGfx.H / 2 - 40;
            g.image(icon, PhoneGfx.W / 2 - 24, iy, 48, 48);
            float y = iy + 62;
            if (PhoneTikTok.loggingIn()) {
                g.textC("Log in in the TikTok window", PhoneGfx.W / 2, y, 0xFFFFFFFF, 0.72f);
                List<String> l = g.wrap("When you are logged in, just close that window. Your login is saved on this PC, so you only do this once.", PhoneGfx.W - 36, 0.55f);
                for (int i = 0; i < l.size(); i++) g.textC(l.get(i), PhoneGfx.W / 2, y + 14 + i * 9, 0xAAFFFFFF, 0.55f);
                PhoneUi.button(s, g, 50, y + 22 + l.size() * 9, PhoneGfx.W - 100, 20, "Cancel", 0xFF2C2D35, 0xFFFFFFFF, PhoneTikTok::cancelLogin);
                return;
            }
            String p = PhoneTikTok.problem;
            if (p != null) {
                List<String> lines = g.wrap(p, PhoneGfx.W - 30, 0.6f);
                for (int i = 0; i < lines.size(); i++) g.textC(lines.get(i), PhoneGfx.W / 2, y + i * 10, 0xFFFF9F0A, 0.6f);
                PhoneUi.button(s, g, 50, y + 8 + lines.size() * 10, PhoneGfx.W - 100, 20, "Try again", 0xFFFE2C55, 0xFFFFFFFF, PhoneTikTok::retry);
            } else {
                for (int i = 0; i < 3; i++) {
                    float k = (float) (Math.sin(System.currentTimeMillis() / 180.0 - i * 0.9) * 0.5 + 0.5);
                    g.circle(PhoneGfx.W / 2 - 10 + i * 10, y + 4, 2.5f, PhoneGfx.alpha(i == 1 ? 0xFFFE2C55 : 0xFF25F4EE, 0.35f + k * 0.65f));
                }
            }
            PhoneUi.button(s, g, 50, PhoneGfx.H - 44, PhoneGfx.W - 100, 20, "Log in", 0xFFFE2C55, 0xFFFFFFFF, PhoneTikTok::openLogin);
            g.textC("Opens a separate sign-in window", PhoneGfx.W / 2, PhoneGfx.H - 18, PhoneGfx.alpha(0xFFFFFFFF, 0.45f + pulse * 0.0f), 0.5f);
        }
    }

    static final class YouTube extends App {
        /** The page sits between the status bar and a thin strip for the home bar (so YouTube's own bottom bar can be tapped). */
        static final float TOP = 18, SAFE = 10, VIEW_H = PhoneGfx.H - TOP - SAFE;
        private boolean touching;
        private float tx, ty;
        private long moveAt;

        @Override
        boolean lightStatus() {
            return PhoneData.get().settings.dark; // the status bar matches YouTube's light / dark look
        }

        private static boolean inView(PhoneScreen s, float x, float y) {
            if (s.isLand()) return x >= 0 && x <= PhoneGfx.H && y >= 0 && y <= PhoneGfx.W;
            return x >= 0 && x <= PhoneGfx.W && y >= TOP && y <= TOP + VIEW_H;
        }

        @Override
        void closed() {
            PhoneYouTube.close();
        }

        // sideways the whole screen is the page (LAND_W x LAND_H), upright it sits between status bar and home strip
        private static double cssX(PhoneScreen s, float x) {
            if (s.isLand()) return Math.max(0, Math.min(PhoneYouTube.LAND_W - 1, x / PhoneGfx.H * PhoneYouTube.LAND_W));
            return Math.max(0, Math.min(PhoneYouTube.CSS_W - 1, x / PhoneGfx.W * PhoneYouTube.CSS_W));
        }

        private static double cssY(PhoneScreen s, float y) {
            if (s.isLand()) return Math.max(0, Math.min(PhoneYouTube.LAND_H - 1, y / PhoneGfx.W * PhoneYouTube.LAND_H));
            return Math.max(0, Math.min(PhoneYouTube.CSS_H - 1, (y - TOP) / VIEW_H * PhoneYouTube.CSS_H));
        }

        /** Sideways: the video, edge to edge, pixel for pixel. */
        void renderLand(PhoneScreen s, PhoneGfx g) {
            PhoneYouTube.shown();
            PhoneGfx.Tex t = PhoneYouTube.texture();
            if (t == null || t.w() < t.h()) return; // the page is still upright for a moment
            PhoneYouTube.viewPixels(g.X(PhoneGfx.H) - g.X(0));
            g.pixelImage(t, 0, 0, PhoneGfx.H, PhoneGfx.W);
        }

        @Override
        boolean back(PhoneScreen s) {
            // Esc / right click while sideways: back upright first
            if (PhoneYouTube.land) {
                PhoneYouTube.rotate();
                return true;
            }
            // Esc / right click: one page back inside YouTube first, then out of the app
            if (PhoneYouTube.ready && PhoneYouTube.canGoBack()) {
                PhoneYouTube.back();
                return true;
            }
            return false;
        }

        @Override
        void press(PhoneScreen s, float x, float y) {
            this.touching = inView(s, x, y) && PhoneYouTube.ready;
            if (!this.touching) return;
            this.tx = x;
            this.ty = y;
            PhoneYouTube.touch("touchStart", cssX(s, x), cssY(s, y));
        }

        @Override
        void drag(PhoneScreen s, float dx, float dy) {
            if (!this.touching) return;
            this.tx += dx;
            this.ty += dy;
            long now = System.nanoTime();
            if (now - this.moveAt < 12_000_000L) return;
            this.moveAt = now;
            PhoneYouTube.touch("touchMove", cssX(s, this.tx), cssY(s, this.ty));
        }

        @Override
        void release(PhoneScreen s) {
            if (!this.touching) return;
            this.touching = false;
            PhoneYouTube.touch("touchMove", cssX(s, this.tx), cssY(s, this.ty));
            PhoneYouTube.touch("touchEnd", cssX(s, this.tx), cssY(s, this.ty));
        }

        @Override
        void scroll(PhoneScreen s, float v) {
            // the wheel scrolls the page (lists, comments)
            if (v != 0) PhoneYouTube.wheel(PhoneYouTube.cw() / 2.0, PhoneYouTube.ch() / 2.0, -v * 140);
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            boolean ctrl = net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 341) || net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 345);
            if (ctrl && code == 86) {
                try {
                    PhoneYouTube.paste(org.lwjgl.glfw.GLFW.glfwGetClipboardString(class_310.method_1551().method_22683().method_4490()));
                } catch (Throwable ignored) {
                }
                return true;
            }
            PhoneYouTube.key(code);
            return true; // every key belongs to YouTube while it is open (Esc / home button leave)
        }

        @Override
        void chr(PhoneScreen s, char c) {
            PhoneYouTube.type(c);
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            PhoneYouTube.shown();
            boolean dark = PhoneData.get().settings.dark;
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, dark ? 0xFF0F0F0F : 0xFFFFFFFF);
            int fg = dark ? 0xFFFFFFFF : 0xFF0F0F0F;
            PhoneGfx.Tex t = PhoneYouTube.loggingIn() ? null : PhoneYouTube.texture();
            if (t != null) {
                PhoneYouTube.viewPixels(s.g.X(PhoneGfx.W) - s.g.X(0));
                g.pixelImage(t, 0, TOP, PhoneGfx.W, VIEW_H);
                return;
            }
            // splash, like an app starting
            PhoneGfx.Tex icon = PhoneGfx.asset("icon_youtube.png");
            float pulse = (float) (Math.sin(System.currentTimeMillis() / 300.0) * 0.5 + 0.5);
            float iy = PhoneGfx.H / 2 - 40;
            g.image(icon, PhoneGfx.W / 2 - 24, iy, 48, 48);
            float y = iy + 62;
            if (PhoneYouTube.loggingIn()) {
                g.textC("Sign in in the Google window", PhoneGfx.W / 2, y, fg, 0.72f);
                List<String> l = g.wrap("Sign in with your Google account there, then just close that window. Your login is saved on this PC, so you only do this once.", PhoneGfx.W - 36, 0.55f);
                for (int i = 0; i < l.size(); i++) g.textC(l.get(i), PhoneGfx.W / 2, y + 14 + i * 9, PhoneGfx.alpha(fg, 0.67f), 0.55f);
                PhoneUi.button(s, g, 50, y + 22 + l.size() * 9, PhoneGfx.W - 100, 20, "Cancel", dark ? 0xFF2C2D35 : 0xFFE5E5EA, fg, PhoneYouTube::cancelLogin);
                return;
            }
            String p = PhoneYouTube.problem;
            if (p != null) {
                List<String> lines = g.wrap(p, PhoneGfx.W - 30, 0.6f);
                for (int i = 0; i < lines.size(); i++) g.textC(lines.get(i), PhoneGfx.W / 2, y + i * 10, 0xFFFF9F0A, 0.6f);
                PhoneUi.button(s, g, 50, y + 8 + lines.size() * 10, PhoneGfx.W - 100, 20, "Try again", 0xFFFF0033, 0xFFFFFFFF, PhoneYouTube::retry);
            } else {
                for (int i = 0; i < 3; i++) {
                    float k = (float) (Math.sin(System.currentTimeMillis() / 180.0 - i * 0.9) * 0.5 + 0.5);
                    g.circle(PhoneGfx.W / 2 - 10 + i * 10, y + 4, 2.5f, PhoneGfx.alpha(0xFFFF0033, 0.35f + k * 0.65f));
                }
            }
            PhoneUi.button(s, g, 40, PhoneGfx.H - 44, PhoneGfx.W - 80, 20, "Sign in with Google", 0xFFFF0033, 0xFFFFFFFF, PhoneYouTube::openLogin);
            g.textC("Opens a separate sign-in window", PhoneGfx.W / 2, PhoneGfx.H - 18, PhoneGfx.alpha(fg, 0.45f + pulse * 0.0f), 0.5f);
        }
    }

    // =================================================================== Maps (explored surface + waypoints)

    static final class Maps extends App {
        private static final float TOP = 50, BAR = 44;
        private static final int PAPER = 0xFF15171C;
        private String server, dim;
        private double cx, cz;
        private float zoom = 1f;
        private boolean follow = true;
        /** 0 map, 1 waypoint list, 2 edit, 3 send to a friend, 4 server list */
        int mode;
        private PhoneMaps.Waypoint editing;
        private final PhoneUi.Field name = new PhoneUi.Field("Name", v -> {});
        private boolean panning, moved;
        private float lastX, lastY, startX, startY;
        private String note;
        private long noteAt;

        @Override
        boolean lightStatus() {
            return true;
        }

        @Override
        void opened(PhoneScreen s) {
            this.server = PhoneMaps.currentKey();
            this.dim = PhoneMaps.currentDim();
            if (this.server == null) {
                // not in a world: the most recently played server
                PhoneMaps.Server best = null;
                for (PhoneMaps.Server sv : PhoneMaps.servers().values()) if (best == null || sv.seen > best.seen) best = sv;
                if (best != null) pickServer(best.key);
            }
        }

        @Override
        void closed() {
            commitName();
            PhoneMaps.saveAll();
        }

        private boolean here() {
            return this.server != null && this.server.equals(PhoneMaps.currentKey()) && this.dim.equals(PhoneMaps.currentDim());
        }

        private void pickServer(String key) {
            this.server = key;
            List<String> ds = PhoneMaps.dims(key);
            this.dim = key.equals(PhoneMaps.currentKey()) ? PhoneMaps.currentDim() : ds.contains("minecraft:overworld") || ds.isEmpty() ? "minecraft:overworld" : ds.get(0);
            centreOnData();
        }

        /** Somewhere with map data (newest tile), or the player if they are here. */
        private void centreOnData() {
            this.follow = here();
            if (this.follow) return;
            this.cx = this.cz = 0;
            try (var st = Files.list(PhoneMaps.dir().resolve(this.server).resolve(this.dim.replaceFirst(":", "_")))) {
                Path newest = st.filter(f -> f.toString().endsWith(".png")).max(java.util.Comparator.comparingLong(f -> f.toFile().lastModified())).orElse(null);
                if (newest != null) {
                    String[] p = newest.getFileName().toString().replace(".png", "").split("_");
                    this.cx = Integer.parseInt(p[0]) * PhoneMaps.TILE + PhoneMaps.TILE / 2.0;
                    this.cz = Integer.parseInt(p[1]) * PhoneMaps.TILE + PhoneMaps.TILE / 2.0;
                }
            } catch (Exception ignored) {
            }
        }

        private String serverName(String key) {
            if (key == null) return "No world";
            PhoneMaps.Server sv = PhoneMaps.servers().get(key);
            if (sv != null && sv.name != null && !sv.name.isBlank()) return sv.name;
            return key.replaceFirst("^(mp|sp)_", "");
        }

        private void toast(String t) {
            this.note = t;
            this.noteAt = System.currentTimeMillis();
        }

        private void commitName() {
            if (this.editing == null) return;
            String n = this.name.value().trim();
            if (!n.isEmpty() && !n.equals(this.editing.name)) {
                this.editing.name = n.length() > 32 ? n.substring(0, 32) : n;
                PhoneMaps.saveWaypoints();
            }
        }

        void edit(PhoneScreen s, PhoneMaps.Waypoint w) {
            this.editing = w;
            this.name.set(w.name);
            this.name.max = 32;
            this.mode = 2;
            this.sc.off = 0;
        }

        @Override
        boolean back(PhoneScreen s) {
            s.focus = null;
            if (this.mode == 3) {
                this.mode = 2;
                return true;
            }
            if (this.mode == 2) {
                commitName();
                this.mode = 1;
                return true;
            }
            if (this.mode != 0) {
                this.mode = 0;
                return true;
            }
            return false;
        }

        @Override
        void press(PhoneScreen s, float x, float y) {
            if (this.mode != 0) {
                super.press(s, x, y);
                return;
            }
            boolean inMap = y > TOP && y < PhoneGfx.H - BAR && !(x > PhoneGfx.W - 30 && y > PhoneGfx.H - BAR - 84);
            this.panning = inMap;
            this.moved = false;
            this.lastX = this.startX = x;
            this.lastY = this.startY = y;
        }

        @Override
        void drag(PhoneScreen s, float dx, float dy) {
            if (this.mode != 0) super.drag(s, dx, dy);
        }

        @Override
        void release(PhoneScreen s) {
            if (this.mode != 0) super.release(s);
            this.panning = false;
        }

        @Override
        void scroll(PhoneScreen s, float v) {
            if (this.mode != 0) {
                super.scroll(s, v);
                return;
            }
            zoomBy(v > 0 ? 1.25f : 0.8f);
        }

        private void zoomBy(float k) {
            this.zoom = Math.max(0.125f, Math.min(4f, this.zoom * k));
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            if (this.mode == 0) {
                if (code == 61 || code == 334) {
                    zoomBy(1.25f);
                    return true;
                }
                if (code == 45 || code == 333) {
                    zoomBy(0.8f);
                    return true;
                }
            }
            return false;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, this.mode == 0 ? PAPER : s.bg());
            switch (this.mode) {
                case 1 -> list(s, g);
                case 2 -> editor(s, g);
                case 3 -> share(s, g);
                case 4 -> servers(s, g);
                default -> map(s, g);
            }
            if (this.note != null && System.currentTimeMillis() - this.noteAt < 2200L) {
                float w = Math.min(PhoneGfx.W - 20, g.tw(this.note, 0.62f) + 20);
                g.round(PhoneGfx.W / 2 - w / 2, PhoneGfx.H - 74, w, 18, 9, 0xEE2C2D35);
                g.textC(g.fit(this.note, w - 10, 0.62f), PhoneGfx.W / 2, PhoneGfx.H - 74 + (18 - g.th(0.62f)) / 2 + 0.5f, 0xFFFFFFFF, 0.62f);
            }
        }

        // ------------------------------------------------------------ map

        private void map(PhoneScreen s, PhoneGfx g) {
            class_310 mc = class_310.method_1551();
            boolean here = here() && mc.field_1724 != null;
            if (this.server == null) {
                g.textC("No maps yet", PhoneGfx.W / 2, 140, 0xFFFFFFFF, 0.85f);
                List<String> l = g.wrap("Join a server or world. Maps draws everything you explore, by itself.", PhoneGfx.W - 40, 0.6f);
                for (int i = 0; i < l.size(); i++) g.textC(l.get(i), PhoneGfx.W / 2, 158 + i * 10, 0xAAFFFFFF, 0.6f);
                return;
            }
            float mapH = PhoneGfx.H - BAR - TOP, mx0 = PhoneGfx.W / 2, my0 = TOP + mapH / 2;
            // panning with the mouse held (works sideways too, independent of the phone's drag threshold)
            if (this.panning && s.mouseDown) {
                float dx = s.mx - this.lastX, dy = s.my - this.lastY;
                if (Math.abs(s.mx - this.startX) + Math.abs(s.my - this.startY) > 3) this.moved = true;
                if (this.moved && (dx != 0 || dy != 0)) {
                    this.follow = false;
                    this.cx -= dx / this.zoom;
                    this.cz -= dy / this.zoom;
                }
                this.lastX = s.mx;
                this.lastY = s.my;
            } else if (!s.mouseDown) {
                this.panning = false;
            }
            if (this.follow && here) {
                this.cx = mc.field_1724.method_23317();
                this.cz = mc.field_1724.method_23321();
            }
            g.clip(0, TOP, PhoneGfx.W, mapH);
            // unexplored: a faint grid every 16 blocks (once you zoom in) or 256 blocks
            int step = this.zoom >= 1f ? 16 : this.zoom >= 0.25f ? 64 : 256;
            double left = this.cx - mx0 / this.zoom, topB = this.cz - (my0 - TOP) / this.zoom;
            for (double gx = Math.floor(left / step) * step; (gx - left) * this.zoom < PhoneGfx.W; gx += step) {
                g.rect((float) ((gx - left) * this.zoom), TOP, 0.5f, mapH, 0x0FFFFFFF);
            }
            for (double gz = Math.floor(topB / step) * step; (gz - topB) * this.zoom < mapH; gz += step) {
                g.rect(0, TOP + (float) ((gz - topB) * this.zoom), PhoneGfx.W, 0.5f, 0x0FFFFFFF);
            }
            int t0x = (int) Math.floor(left / PhoneMaps.TILE), t0z = (int) Math.floor(topB / PhoneMaps.TILE);
            int t1x = (int) Math.floor((left + PhoneGfx.W / this.zoom) / PhoneMaps.TILE), t1z = (int) Math.floor((topB + mapH / this.zoom) / PhoneMaps.TILE);
            int[] uploads = {3};
            int loads = 2;
            float ts = PhoneMaps.TILE * this.zoom;
            for (int tz = t0z; tz <= t1z; tz++) {
                for (int tx = t0x; tx <= t1x; tx++) {
                    PhoneMaps.Tile t = PhoneMaps.cached(this.server, this.dim, tx, tz);
                    if (t == null && loads > 0 && !PhoneMaps.knownEmpty(this.server, this.dim, tx, tz)) {
                        loads--;
                        t = PhoneMaps.tile(this.server, this.dim, tx, tz, false);
                    }
                    if (t == null) continue;
                    PhoneGfx.Tex tex = PhoneMaps.texture(t, uploads);
                    if (tex != null) g.image(tex, (float) ((tx * (double) PhoneMaps.TILE - left) * this.zoom), TOP + (float) ((tz * (double) PhoneMaps.TILE - topB) * this.zoom), ts, ts);
                }
            }
            // waypoints of this world
            for (PhoneMaps.Waypoint w : new ArrayList<>(PhoneMaps.waypoints())) {
                if (!w.server.equals(this.server) || !w.dim.equals(this.dim)) continue;
                float px = (float) ((w.x + 0.5 - left) * this.zoom), py = TOP + (float) ((w.z + 0.5 - topB) * this.zoom);
                if (px < -40 || px > PhoneGfx.W + 40 || py < TOP - 20 || py > TOP + mapH + 20) continue;
                g.circle(px, py, 4.6f, 0xFFFFFFFF);
                g.circle(px, py, 3.4f, w.color);
                String label = g.fit(w.name, 70, 0.5f);
                float lw = g.tw(label, 0.5f) + 6;
                g.round(px - lw / 2, py + 6, lw, g.th(0.5f) + 3, 3, 0xB0000000);
                g.textC(label, px, py + 7.5f, 0xFFFFFFFF, 0.5f);
                s.hit(px - 7, py - 7, 14, 14, () -> {
                    if (!this.moved) edit(s, w);
                });
            }
            // the player: a blue dot with a white rim and a heading tick
            if (here) {
                var pl = mc.field_1724;
                float px = (float) ((pl.method_23317() - left) * this.zoom), py = TOP + (float) ((pl.method_23321() - topB) * this.zoom);
                double yaw = Math.toRadians(pl.method_36454());
                float hx = (float) -Math.sin(yaw), hz = (float) Math.cos(yaw);
                for (int i = 1; i <= 3; i++) g.circle(px + hx * (4 + i * 1.6f), py + hz * (4 + i * 1.6f), 1.5f - i * 0.25f, 0xFFFFFFFF);
                g.circle(px, py, 4.4f, 0xFFFFFFFF);
                g.circle(px, py, 3.3f, 0xFF0A84FF);
            }
            g.unclip();
            // top bar: server (tap: other servers) and dimension (tap: next dimension)
            g.rect(0, 0, PhoneGfx.W, TOP, 0xF2101216);
            g.rect(0, TOP, PhoneGfx.W, 0.6f, 0x22FFFFFF);
            String sn = g.fit(serverName(this.server), PhoneGfx.W - 40, 0.8f);
            boolean hs = s.hit(10, 19, PhoneGfx.W - 20, 15, () -> this.mode = 4);
            float nw = g.tw(sn, 0.8f);
            g.text(sn, PhoneGfx.W / 2 - (nw + 9) / 2, 22, hs ? 0xFFCCE4FF : 0xFFFFFFFF, 0.8f);
            PhoneUi.glyph(g, "down", PhoneGfx.W / 2 + (nw + 9) / 2 - 6, 23, 6, 0xAAFFFFFF);
            List<String> ds = PhoneMaps.dims(this.server);
            if (!ds.contains(this.dim)) ds.add(this.dim);
            String dn = PhoneMaps.dimName(this.dim) + (here ? "  ·  you are here" : "");
            boolean hd = ds.size() > 1 && s.hit(20, 34, PhoneGfx.W - 40, 13, () -> {
                int i = ds.indexOf(this.dim);
                this.dim = ds.get((i + 1) % ds.size());
                centreOnData();
            });
            g.textC(dn, PhoneGfx.W / 2, 37, hd ? 0xFFFFFFFF : 0x99FFFFFF, 0.55f);
            // coordinates of the player (or the map centre)
            String co = here ? "X " + mc.field_1724.method_31477() + "   Z " + mc.field_1724.method_31479() : "X " + (int) Math.floor(this.cx) + "   Z " + (int) Math.floor(this.cz);
            float cw = g.tw(co, 0.55f) + 12;
            g.round(8, TOP + 7, cw, 14, 7, 0xCC000000);
            g.text(co, 14, TOP + 7 + (14 - g.th(0.55f)) / 2 + 0.5f, 0xFFFFFFFF, 0.55f);
            // zoom and locate, stacked at the right
            float bx = PhoneGfx.W - 26, by = PhoneGfx.H - BAR - 80;
            g.round(bx, by, 20, 40, 10, 0xE62C2D35);
            g.rect(bx + 4, by + 20, 12, 0.6f, 0x33FFFFFF);
            boolean zi = s.hit(bx, by, 20, 20, () -> zoomBy(1.4f));
            boolean zo = s.hit(bx, by + 20, 20, 20, () -> zoomBy(1 / 1.4f));
            PhoneUi.glyph(g, "plus", bx + 6, by + 6, 8, zi ? 0xFFFFFFFF : 0xDDFFFFFF);
            PhoneUi.glyph(g, "minus", bx + 6, by + 26, 8, zo ? 0xFFFFFFFF : 0xDDFFFFFF);
            boolean lo = s.hit(bx, by + 46, 20, 20, () -> {
                if (here()) this.follow = true;
                else toast("You are not in this world");
            });
            g.circle(bx + 10, by + 56, 10, this.follow && here ? 0xFF0A84FF : 0xE62C2D35);
            PhoneUi.glyph(g, "target", bx + 6, by + 52, 8, lo ? 0xFFFFFFFF : 0xDDFFFFFF);
            // bottom bar
            float yb = PhoneGfx.H - BAR;
            g.rect(0, yb, PhoneGfx.W, BAR, 0xF2101216);
            g.rect(0, yb, PhoneGfx.W, 0.6f, 0x22FFFFFF);
            float bw = (PhoneGfx.W - 26) / 2f;
            PhoneUi.button(s, g, 10, yb + 8, bw, 20, "Add waypoint", 0xFF0A84FF, 0xFFFFFFFF, () -> {
                int x, y, z;
                if (here()) {
                    x = mc.field_1724.method_31477();
                    y = mc.field_1724.method_31478();
                    z = mc.field_1724.method_31479();
                } else {
                    x = (int) Math.floor(this.cx);
                    y = 64;
                    z = (int) Math.floor(this.cz);
                }
                int n = 1;
                for (PhoneMaps.Waypoint w : PhoneMaps.waypoints()) if (w.server.equals(this.server)) n++;
                PhoneMaps.Waypoint w = PhoneMaps.add("Waypoint " + n, this.server, serverName(this.server), this.dim, x, y, z, PhoneMaps.COLORS[(n - 1) % PhoneMaps.COLORS.length]);
                edit(s, w);
                s.focus = this.name;
            });
            int count = 0;
            for (PhoneMaps.Waypoint w : PhoneMaps.waypoints()) if (w.server.equals(this.server)) count++;
            PhoneUi.button(s, g, 16 + bw, yb + 8, bw, 20, "Waypoints" + (count > 0 ? " (" + count + ")" : ""), 0xFF2C2D35, 0xFFFFFFFF, () -> {
                this.mode = 1;
                this.sc.off = 0;
            });
        }

        // ------------------------------------------------------------ waypoint list

        private void list(PhoneScreen s, PhoneGfx g) {
            List<PhoneMaps.Waypoint> all = new ArrayList<>(PhoneMaps.waypoints());
            // this server first, then the others; newest first inside each
            all.sort((a, b) -> {
                boolean ah = a.server.equals(this.server), bh = b.server.equals(this.server);
                if (ah != bh) return ah ? -1 : 1;
                int c = a.serverName.compareToIgnoreCase(b.serverName);
                return c != 0 ? c : Long.compare(b.at, a.at);
            });
            float top = 37, view = PhoneGfx.H - top - 10;
            float content = 8;
            String sec = null;
            for (PhoneMaps.Waypoint w : all) {
                if (!w.serverName.equals(sec)) {
                    sec = w.serverName;
                    content += 18;
                }
                content += 30;
            }
            this.sc.update(s.dt, content + 10, view);
            this.sc.top = top;
            g.clip(0, top, PhoneGfx.W, view);
            float y = top + 8 - this.sc.off;
            class_310 mc = class_310.method_1551();
            sec = null;
            if (all.isEmpty()) {
                PhoneUi.glyph(g, "pin", PhoneGfx.W / 2 - 8, top + 50, 16, s.sub());
                g.textC("No waypoints yet", PhoneGfx.W / 2, top + 76, s.fg(), 0.75f);
                List<String> l = g.wrap("Press Add waypoint on the map to save the spot you are standing on.", PhoneGfx.W - 40, 0.58f);
                for (int i = 0; i < l.size(); i++) g.textC(l.get(i), PhoneGfx.W / 2, top + 92 + i * 9, s.sub(), 0.58f);
            }
            for (PhoneMaps.Waypoint w : all) {
                if (!w.serverName.equals(sec)) {
                    sec = w.serverName;
                    PhoneUi.sectionLabel(s, g, g.fit(sec.isBlank() ? "Unknown server" : sec, PhoneGfx.W - 32, 0.6f), y + 6);
                    y += 18;
                }
                if (y > top - 32 && y < top + view) {
                    float ry = y;
                    boolean h = s.hit(8, ry, PhoneGfx.W - 16, 28, () -> edit(s, w));
                    g.round(8, ry, PhoneGfx.W - 16, 28, 8, h ? PhoneGfx.mix(s.card(), s.fg(), 0.06f) : s.card());
                    g.circle(22, ry + 14, 6, w.color);
                    PhoneUi.glyph(g, "pin", 19, ry + 11, 6, 0xFFFFFFFF);
                    float right = PhoneGfx.W - 18;
                    String dist = null;
                    if (mc.field_1724 != null && w.server.equals(PhoneMaps.currentKey()) && w.dim.equals(PhoneMaps.currentDim())) {
                        double d = Math.hypot(mc.field_1724.method_23317() - w.x, mc.field_1724.method_23321() - w.z);
                        dist = d >= 1000 ? String.format(java.util.Locale.ROOT, "%.1fk", d / 1000) : Math.round(d) + " m";
                    }
                    PhoneUi.glyph(g, "next", right - 5, ry + 11, 6, s.sub());
                    right -= 12;
                    if (dist != null) {
                        g.textR(dist, right, ry + 14 - g.th(0.6f) / 2, s.sub(), 0.6f);
                        right -= g.tw(dist, 0.6f) + 6;
                    }
                    g.text(g.fit(w.name, right - 34, 0.7f), 34, ry + 5, s.fg(), 0.7f);
                    g.text(g.fit(w.x + " / " + w.y + " / " + w.z + "  ·  " + PhoneMaps.dimName(w.dim), right - 34, 0.52f), 34, ry + 17, s.sub(), 0.52f);
                }
                y += 30;
            }
            g.unclip();
            this.sc.paint(s, g);
            PhoneUi.navBar(s, g, "Waypoints", "Map", () -> this.mode = 0);
        }

        // ------------------------------------------------------------ edit one waypoint

        private void editor(PhoneScreen s, PhoneGfx g) {
            PhoneMaps.Waypoint w = this.editing;
            if (w == null || !PhoneMaps.waypoints().contains(w)) {
                this.mode = 1;
                return;
            }
            float y = 46;
            PhoneUi.sectionLabel(s, g, "Name", y);
            y += 10;
            this.name.render(s, g, 8, y, PhoneGfx.W - 16, 22, 0.75f);
            y += 32;
            PhoneUi.sectionLabel(s, g, "Colour", y);
            y += 10;
            PhoneUi.group(s, g, y, 26);
            float sw = (PhoneGfx.W - 16) / PhoneMaps.COLORS.length;
            for (int i = 0; i < PhoneMaps.COLORS.length; i++) {
                int c = PhoneMaps.COLORS[i];
                float ccx = 8 + sw * i + sw / 2, ccy = y + 13;
                boolean sel = (w.color | 0xFF000000) == c;
                s.hit(ccx - 9, ccy - 9, 18, 18, () -> {
                    w.color = c;
                    PhoneMaps.saveWaypoints();
                });
                if (sel) g.circle(ccx, ccy, 8, s.fg());
                g.circle(ccx, ccy, sel ? 6.5f : 7, c == 0xFFFFFFFF && !s.dark() ? 0xFFDADAE0 : c);
                if (c == 0xFFFFFFFF && !s.dark()) g.circle(ccx, ccy, 6, c);
            }
            y += 36;
            PhoneUi.sectionLabel(s, g, "Place", y);
            y += 10;
            PhoneUi.group(s, g, y, 48);
            infoRow(s, g, y, "Position", w.x + " / " + w.y + " / " + w.z);
            PhoneUi.rowSep(s, g, 16, y + 24);
            infoRow(s, g, y + 24, "World", g.fit(w.serverName, 90, 0.62f) + " · " + PhoneMaps.dimName(w.dim));
            y += 58;
            float bw = PhoneGfx.W - 16;
            PhoneUi.button(s, g, 8, y, bw, 20, "Show on map", 0xFF0A84FF, 0xFFFFFFFF, () -> {
                commitName();
                s.focus = null;
                if (!w.server.equals(this.server)) pickServer(w.server);
                this.dim = w.dim;
                this.cx = w.x + 0.5;
                this.cz = w.z + 0.5;
                this.follow = false;
                this.zoom = Math.max(this.zoom, 1f);
                this.mode = 0;
            });
            y += 26;
            PhoneUi.button(s, g, 8, y, bw, 20, "Send to a friend", s.dark() ? 0xFF2C2D35 : 0xFFE5E5EA, s.fg(), () -> {
                commitName();
                s.focus = null;
                this.mode = 3;
                this.sc.off = 0;
            });
            y += 26;
            PhoneUi.button(s, g, 8, y, bw, 20, "Delete waypoint", s.dark() ? 0xFF2C2D35 : 0xFFE5E5EA, 0xFFFF453A, () -> {
                PhoneMaps.remove(w);
                this.editing = null;
                s.focus = null;
                this.mode = 1;
                toast("Waypoint deleted");
            });
            PhoneUi.navBar(s, g, "Waypoint", "Back", () -> back(s));
        }

        private static void infoRow(PhoneScreen s, PhoneGfx g, float y, String label, String value) {
            float ty = y + 12 - g.th(0.65f) / 2;
            g.text(label, 16, ty, s.fg(), 0.65f);
            g.textR(g.fit(value, PhoneGfx.W - 90, 0.62f), PhoneGfx.W - 16, y + 12 - g.th(0.62f) / 2, s.sub(), 0.62f);
        }

        // ------------------------------------------------------------ send to a friend

        private void share(PhoneScreen s, PhoneGfx g) {
            PhoneMaps.Waypoint w = this.editing;
            float top = 37, view = PhoneGfx.H - top - 10;
            List<PhoneNet.Friend> fr = new ArrayList<>(PhoneNet.friends);
            this.sc.update(s.dt, 30 + fr.size() * 30 + 10, view);
            this.sc.top = top;
            g.clip(0, top, PhoneGfx.W, view);
            float y = top + 8 - this.sc.off;
            g.text(g.fit("Send \"" + (w == null ? "" : w.name) + "\" to", PhoneGfx.W - 32, 0.6f), 16, y + 4, s.sub(), 0.6f);
            y += 18;
            if (fr.isEmpty()) g.textC("Add friends in Contacts first", PhoneGfx.W / 2, y + 30, s.sub(), 0.65f);
            for (PhoneNet.Friend f : fr) {
                if (w != null && y > top - 30 && y < top + view) {
                    float ry = y;
                    boolean h = s.hit(8, ry, PhoneGfx.W - 16, 28, () -> {
                        PhoneNet.sendWaypoint(f.uuid(), w);
                        toast("Sent to " + f.name());
                        this.mode = 2;
                    });
                    g.round(8, ry, PhoneGfx.W - 16, 28, 8, h ? PhoneGfx.mix(s.card(), s.fg(), 0.06f) : s.card());
                    g.headRound(f.uuid(), f.name(), 14, ry + 5, 18);
                    g.text(g.fit(f.name(), PhoneGfx.W - 80, 0.7f), 38, ry + 14 - g.th(0.7f) / 2, s.fg(), 0.7f);
                    PhoneUi.glyph(g, "send", PhoneGfx.W - 26, ry + 10, 8, s.accent());
                }
                y += 30;
            }
            g.unclip();
            this.sc.paint(s, g);
            PhoneUi.navBar(s, g, "Send waypoint", "Back", () -> this.mode = 2);
        }

        // ------------------------------------------------------------ servers

        private void servers(PhoneScreen s, PhoneGfx g) {
            List<PhoneMaps.Server> all = new ArrayList<>(PhoneMaps.servers().values());
            all.sort((a, b) -> Long.compare(b.seen, a.seen));
            float top = 37, view = PhoneGfx.H - top - 10;
            this.sc.update(s.dt, 16 + all.size() * 30 + 10, view);
            this.sc.top = top;
            g.clip(0, top, PhoneGfx.W, view);
            float y = top + 8 - this.sc.off;
            String cur = PhoneMaps.currentKey();
            if (all.isEmpty()) g.textC("Play on a server to start its map", PhoneGfx.W / 2, top + 40, s.sub(), 0.65f);
            for (PhoneMaps.Server sv : all) {
                if (y > top - 30 && y < top + view) {
                    float ry = y;
                    boolean h = s.hit(8, ry, PhoneGfx.W - 16, 28, () -> {
                        pickServer(sv.key);
                        this.mode = 0;
                    });
                    boolean sel = sv.key.equals(this.server);
                    g.round(8, ry, PhoneGfx.W - 16, 28, 8, h ? PhoneGfx.mix(s.card(), s.fg(), 0.06f) : s.card());
                    g.round(14, ry + 5, 18, 18, 5, sv.key.startsWith("sp_") ? 0xFF34C759 : 0xFF0A84FF);
                    PhoneUi.glyph(g, sv.key.startsWith("sp_") ? "people" : "grid", 19, ry + 10, 8, 0xFFFFFFFF);
                    float right = PhoneGfx.W - 16;
                    if (sel) {
                        PhoneUi.glyph(g, "check", right - 8, ry + 10, 8, s.accent());
                        right -= 14;
                    }
                    g.text(g.fit(serverName(sv.key), right - 40, 0.7f), 38, ry + 5, s.fg(), 0.7f);
                    String sub = sv.key.equals(cur) ? "Playing now" : "Last played " + PhoneUi.ago(sv.seen);
                    g.text(g.fit(sub, right - 40, 0.52f), 38, ry + 17, sv.key.equals(cur) ? 0xFF34C759 : s.sub(), 0.52f);
                }
                y += 30;
            }
            g.unclip();
            this.sc.paint(s, g);
            PhoneUi.navBar(s, g, "Servers", "Map", () -> this.mode = 0);
        }
    }

    // =================================================================== Netflix (always sideways, like a tablet)

    static final class Netflix extends App {
        static final int RED = 0xFFE50914;
        /** Upright the page sits between the status bar and the home bar. */
        static final float TOP = 18, SAFE = 10, VIEW_H = PhoneGfx.H - TOP - SAFE;
        private boolean touching, moved, land;
        private float sx, sy, tx, ty;

        @Override
        boolean lightStatus() {
            return true;
        }

        @Override
        void closed() {
            PhoneNetflix.close();
        }

        private double cssX(float x) {
            float w = this.land ? PhoneGfx.H : PhoneGfx.W;
            return Math.max(0, Math.min(PhoneNetflix.cssW() - 1, x / w * PhoneNetflix.cssW()));
        }

        private double cssY(float y) {
            if (this.land) return Math.max(0, Math.min(PhoneNetflix.cssH() - 1, y / PhoneGfx.W * PhoneNetflix.cssH()));
            return Math.max(0, Math.min(PhoneNetflix.cssH() - 1, (y - TOP) / VIEW_H * PhoneNetflix.cssH()));
        }

        private boolean inView(float x, float y) {
            if (this.land) return x >= 0 && x <= PhoneGfx.H && y >= 0 && y <= PhoneGfx.W;
            return x >= 0 && x <= PhoneGfx.W && y >= TOP && y <= TOP + VIEW_H;
        }

        private static boolean live() {
            return PhoneNetflix.ready && !PhoneNetflix.loggingIn() && PhoneNetflix.texture() != null;
        }

        @Override
        boolean back(PhoneScreen s) {
            if (PhoneNetflix.land) {
                PhoneNetflix.exitFullscreen();
                return true;
            }
            if (PhoneNetflix.ready && PhoneNetflix.canGoBack()) {
                PhoneNetflix.back();
                return true;
            }
            return false;
        }

        @Override
        void press(PhoneScreen s, float x, float y) {
            this.land = s.isLand();
            this.touching = live() && inView(x, y) && (this.land || !PhoneNetflix.land);
            this.moved = false;
            this.sx = this.tx = x;
            this.sy = this.ty = y;
            if (this.touching) PhoneNetflix.hover(cssX(x), cssY(y));
        }

        @Override
        void drag(PhoneScreen s, float dx, float dy) {
            if (!this.touching) return;
            this.tx += dx;
            this.ty += dy;
            if (Math.abs(this.tx - this.sx) + Math.abs(this.ty - this.sy) > 5) this.moved = true;
            // dragging scrolls the page like a finger (rows sideways, the page up and down)
            float w = this.land ? PhoneGfx.H : PhoneGfx.W, h = this.land ? PhoneGfx.W : VIEW_H;
            if (this.moved) PhoneNetflix.wheel(cssX(this.sx), cssY(this.sy), -dx * PhoneNetflix.cssW() / w * 1.6, -dy * PhoneNetflix.cssH() / h * 1.6);
        }

        @Override
        void release(PhoneScreen s) {
            if (!this.touching) return;
            this.touching = false;
            if (!this.moved) PhoneNetflix.tap(cssX(this.sx), cssY(this.sy));
        }

        @Override
        void scroll(PhoneScreen s, float v) {
            this.land = s.isLand();
            if (v != 0 && live() && inView(s.mx, s.my)) PhoneNetflix.wheel(cssX(s.mx), cssY(s.my), 0, -v * 120);
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            boolean ctrl = net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 341) || net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 345);
            if (ctrl && code == 86) {
                try {
                    PhoneNetflix.paste(org.lwjgl.glfw.GLFW.glfwGetClipboardString(class_310.method_1551().method_22683().method_4490()));
                } catch (Throwable ignored) {
                }
                return true;
            }
            PhoneNetflix.key(code);
            return true;
        }

        @Override
        void chr(PhoneScreen s, char c) {
            PhoneNetflix.type(c);
        }

        /** Upright: the page edge to edge between status bar and home bar (only full screen video turns the phone). */
        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            PhoneNetflix.shown();
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0xFF000000);
            this.land = false;
            if (PhoneNetflix.land || s.landT > 0f) {
                // turning: just the logo
                g.image(PhoneGfx.asset("icon_netflix.png"), PhoneGfx.W / 2 - 24, PhoneGfx.H / 2 - 24, 48, 48);
                return;
            }
            PhoneGfx.Tex t = PhoneNetflix.loggingIn() ? null : PhoneNetflix.texture();
            if (t != null && t.h() > t.w()) {
                PhoneNetflix.viewPixels(g.X(PhoneGfx.W) - g.X(0));
                g.pixelImage(t, 0, TOP, PhoneGfx.W, VIEW_H);
                if (!this.touching && inView(s.mx, s.my)) PhoneNetflix.hover(cssX(s.mx), cssY(s.my));
                return;
            }
            start(s, g, PhoneGfx.W, PhoneGfx.H, t != null);
        }

        /** Sideways: the full screen video edge to edge. */
        void renderLand(PhoneScreen s, PhoneGfx g) {
            PhoneNetflix.shown();
            this.land = true;
            float w = PhoneGfx.H, h = PhoneGfx.W;
            g.rect(0, 0, w, h, 0xFF000000);
            PhoneGfx.Tex t = PhoneNetflix.loggingIn() ? null : PhoneNetflix.texture();
            if (t != null && t.w() > t.h()) {
                PhoneNetflix.viewPixels(g.X(w) - g.X(0));
                g.pixelImage(t, 0, 0, w, h);
                if (!this.touching && inView(s.mx, s.my)) PhoneNetflix.hover(cssX(s.mx), cssY(s.my));
                return;
            }
            start(s, g, w, h, t != null);
        }

        /** The start screen while Netflix loads or signs in (or turns). */
        private void start(PhoneScreen s, PhoneGfx g, float w, float h, boolean turning) {
            g.gradient(0, 0, w, h, 0xFF1A0003, 0xFF000000);
            float top = h > w ? 96 : 30;
            g.image(PhoneGfx.asset("icon_netflix.png"), w / 2 - 20, top, 40, 40);
            float y = top + 54;
            if (PhoneNetflix.loggingIn()) {
                List<String> l1 = g.wrap("Close that window when you are done. You stay signed in.", w - 30, 0.55f);
                g.textC("Sign in in the Netflix window", w / 2, y, 0xFFFFFFFF, 0.72f);
                for (int i = 0; i < l1.size(); i++) g.textC(l1.get(i), w / 2, y + 13 + i * 9, 0xAAFFFFFF, 0.55f);
                PhoneUi.button(s, g, w / 2 - 45, y + 20 + l1.size() * 9, 90, 18, "Cancel", 0xFF2C2D35, 0xFFFFFFFF, PhoneNetflix::cancelLogin);
                return;
            }
            String p = PhoneNetflix.problem;
            if (p != null) {
                List<String> lines = g.wrap(p, w - 30, 0.6f);
                for (int i = 0; i < Math.min(3, lines.size()); i++) g.textC(lines.get(i), w / 2, y + i * 10, 0xFFFF9F0A, 0.6f);
                PhoneUi.button(s, g, w / 2 - 45, y + 36, 90, 18, "Try again", RED, 0xFFFFFFFF, PhoneNetflix::retry);
                return;
            }
            for (int i = 0; i < 3; i++) {
                float k = (float) (Math.sin(System.currentTimeMillis() / 180.0 - i * 0.9) * 0.5 + 0.5);
                g.circle(w / 2 - 10 + i * 10, y + 4, 2.5f, PhoneGfx.alpha(RED, 0.35f + k * 0.65f));
            }
            if (turning) return;
            float by = h > w ? h - 62 : h - 40;
            PhoneUi.button(s, g, w / 2 - 60, by, 120, 18, "Sign in in a window", RED, 0xFFFFFFFF, PhoneNetflix::openLogin);
            List<String> hint = g.wrap("or sign in right here once Netflix has loaded", w - 30, 0.5f);
            for (int i = 0; i < hint.size(); i++) g.textC(hint.get(i), w / 2, by + 24 + i * 8, 0x88FFFFFF, 0.5f);
        }
    }

    // =================================================================== WhatsApp (WhatsApp Web, linked with a QR code)

    static final class WhatsApp extends App {
        static final float TOP = 18, SAFE = 10, VIEW_H = PhoneGfx.H - TOP - SAFE;
        private boolean down, moved;
        private float px, py, dragY;

        @Override
        boolean lightStatus() {
            return PhoneData.get().settings.dark;
        }

        private static boolean inView(float x, float y) {
            return x >= 0 && x <= PhoneGfx.W && y >= TOP && y <= TOP + VIEW_H;
        }

        private static double cssX(float x) {
            return Math.max(0, Math.min(PhoneWhatsApp.CSS_W - 1, x / PhoneGfx.W * PhoneWhatsApp.CSS_W));
        }

        private static double cssY(float y) {
            return Math.max(0, Math.min(PhoneWhatsApp.CSS_H - 1, (y - TOP) / VIEW_H * PhoneWhatsApp.CSS_H));
        }

        @Override
        void closed() {
            // WhatsApp keeps running in the background for a while: new messages still pop up in game
        }

        @Override
        boolean back(PhoneScreen s) {
            // Esc / right click: an open chat closes first, then the app
            if (PhoneWhatsApp.ready && PhoneWhatsApp.chatOpen) {
                PhoneWhatsApp.key(256);
                return true;
            }
            return false;
        }

        @Override
        void press(PhoneScreen s, float x, float y) {
            this.down = inView(x, y) && PhoneWhatsApp.ready;
            this.moved = false;
            this.px = x;
            this.py = y;
            this.dragY = 0;
        }

        @Override
        void drag(PhoneScreen s, float dx, float dy) {
            if (!this.down) return;
            this.dragY += dy;
            if (Math.abs(this.dragY) > 3) this.moved = true;
            // dragging scrolls like a finger: the list follows the mouse
            if (this.moved && dy != 0) PhoneWhatsApp.wheel(cssX(this.px), cssY(this.py), -dy / VIEW_H * PhoneWhatsApp.CSS_H);
        }

        @Override
        void release(PhoneScreen s) {
            if (!this.down) return;
            this.down = false;
            if (!this.moved) PhoneWhatsApp.tap(cssX(this.px), cssY(this.py));
        }

        @Override
        void scroll(PhoneScreen s, float v) {
            if (v != 0) PhoneWhatsApp.wheel(PhoneWhatsApp.CSS_W / 2.0, PhoneWhatsApp.CSS_H / 2.0, -v * 120);
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            boolean ctrl = net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 341) || net.minecraft.class_3675.method_15987(class_310.method_1551().method_22683(), 345);
            if (ctrl && code == 86) {
                try {
                    PhoneWhatsApp.paste(org.lwjgl.glfw.GLFW.glfwGetClipboardString(class_310.method_1551().method_22683().method_4490()));
                } catch (Throwable ignored) {
                }
                return true;
            }
            PhoneWhatsApp.key(code);
            return true; // typing goes to WhatsApp while it is open
        }

        @Override
        void chr(PhoneScreen s, char c) {
            PhoneWhatsApp.type(c);
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            PhoneWhatsApp.shown();
            boolean dark = PhoneData.get().settings.dark;
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, dark ? 0xFF111B21 : 0xFFFFFFFF);
            int fg = dark ? 0xFFE9EDEF : 0xFF111B21;
            PhoneGfx.Tex t = PhoneWhatsApp.texture();
            if (t != null) {
                PhoneWhatsApp.viewPixels(s.g.X(PhoneGfx.W) - s.g.X(0));
                g.pixelImage(t, 0, TOP, PhoneGfx.W, VIEW_H);
                if (!PhoneWhatsApp.linked) {
                    // the first time: how to link it
                    float hy = PhoneGfx.H - SAFE - 30;
                    g.round(6, hy, PhoneGfx.W - 12, 26, 8, 0xF0202C33);
                    g.textC("Phone: WhatsApp > Linked devices", PhoneGfx.W / 2, hy + 5, 0xFFFFFFFF, 0.55f);
                    g.textC("> Link a device, then scan this code", PhoneGfx.W / 2, hy + 15, 0xFFB0BEC5, 0.5f);
                }
                return;
            }
            PhoneGfx.Tex icon = PhoneGfx.asset("icon_whatsapp.png");
            float iy = PhoneGfx.H / 2 - 40;
            g.image(icon, PhoneGfx.W / 2 - 24, iy, 48, 48);
            float y = iy + 62;
            String p = PhoneWhatsApp.problem;
            if (p != null) {
                List<String> lines = g.wrap(p, PhoneGfx.W - 30, 0.6f);
                for (int i = 0; i < lines.size(); i++) g.textC(lines.get(i), PhoneGfx.W / 2, y + i * 10, 0xFFFF9F0A, 0.6f);
                PhoneUi.button(s, g, 50, y + 8 + lines.size() * 10, PhoneGfx.W - 100, 20, "Try again", 0xFF25D366, 0xFF0B141A, PhoneWhatsApp::retry);
            } else {
                for (int i = 0; i < 3; i++) {
                    float k = (float) (Math.sin(System.currentTimeMillis() / 180.0 - i * 0.9) * 0.5 + 0.5);
                    g.circle(PhoneGfx.W / 2 - 10 + i * 10, y + 4, 2.5f, PhoneGfx.alpha(0xFF25D366, 0.35f + k * 0.65f));
                }
                g.textC("Opening WhatsApp…", PhoneGfx.W / 2, y + 16, PhoneGfx.alpha(fg, 0.7f), 0.6f);
            }
        }
    }

    // =================================================================== Calculator

    static final class Calc extends App {
        private String display = "0";
        private double acc;
        private char op;
        private boolean fresh = true;
        /** The sum being typed, shown above the number (e.g. "12 + 7 ="). */
        private String expr = "";

        private static String sym(char op) {
            return switch (op) {
                case 'x' -> "×";
                case '/' -> "÷";
                default -> String.valueOf(op);
            };
        }

        private void press(String k) {
            PhoneSounds.tap();
            switch (k) {
                case "C" -> {
                    this.display = "0";
                    this.acc = 0;
                    this.op = 0;
                    this.fresh = true;
                    this.expr = "";
                }
                case "+/-" -> this.display = this.display.startsWith("-") ? this.display.substring(1) : "0".equals(this.display) ? "0" : "-" + this.display;
                case "%" -> this.display = fmt(val() / 100.0);
                case "+", "-", "x", "/" -> {
                    if (this.op != 0 && !this.fresh) equals();
                    else this.acc = val();
                    this.op = k.charAt(0);
                    this.fresh = true;
                    this.expr = fmt(this.acc) + " " + sym(this.op);
                }
                case "=" -> {
                    if (this.op != 0) {
                        String e = fmt(this.acc) + " " + sym(this.op) + " " + this.display + " =";
                        equals();
                        this.expr = e;
                    }
                    this.op = 0;
                    this.fresh = true;
                }
                case "." -> {
                    if (this.fresh) {
                        this.display = "0.";
                        this.fresh = false;
                    } else if (!this.display.contains(".")) this.display += ".";
                }
                default -> {
                    if (this.op == 0 && this.fresh && this.expr.endsWith("=")) this.expr = "";
                    if (this.fresh || "0".equals(this.display)) this.display = k;
                    else if (this.display.length() < 12) this.display += k;
                    this.fresh = false;
                }
            }
        }

        private double val() {
            try {
                return Double.parseDouble(this.display);
            } catch (Exception e) {
                return 0;
            }
        }

        private void equals() {
            double b = val();
            double r = switch (this.op) {
                case '+' -> this.acc + b;
                case '-' -> this.acc - b;
                case 'x' -> this.acc * b;
                case '/' -> b == 0 ? Double.NaN : this.acc / b;
                default -> b;
            };
            this.acc = r;
            this.display = fmt(r);
        }

        private static String fmt(double v) {
            if (Double.isNaN(v) || Double.isInfinite(v)) return "Error";
            if (v == Math.rint(v) && Math.abs(v) < 1e12) return String.valueOf((long) v);
            String s = String.format(Locale.ROOT, "%.8f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
            return s.length() > 12 ? String.format(Locale.ROOT, "%.6e", v) : s;
        }

        @Override
        void chr(PhoneScreen s, char c) {
            if ("0123456789.".indexOf(c) >= 0) press(String.valueOf(c));
            else if (c == '+' || c == '-' || c == '/') press(String.valueOf(c));
            else if (c == '*' || c == 'x') press("x");
            else if (c == '=') press("=");
            else if (c == '%') press("%");
        }

        @Override
        boolean key(PhoneScreen s, int code) {
            if (code == 257 || code == 335) {
                press("=");
                return true;
            }
            if (code == 259) {
                this.display = this.display.length() > 1 ? this.display.substring(0, this.display.length() - 1) : "0";
                return true;
            }
            return false;
        }

        @Override
        boolean lightStatus() {
            return true;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, 0xFF000000);
            String[][] keys = {{"C", "+/-", "%", "/"}, {"7", "8", "9", "x"}, {"4", "5", "6", "-"}, {"1", "2", "3", "+"}, {"0", ".", "="}};
            float gap = 6, bw = (PhoneGfx.W - 20 - gap * 3) / 4f;
            // keys sit on the bottom edge, the number and the sum above them
            float keysTop = PhoneGfx.H - 10 - keys.length * bw - (keys.length - 1) * gap;
            float size = this.display.length() > 9 ? 1.4f : 2.1f;
            g.textR(g.fit(this.display, PhoneGfx.W - 24, size), PhoneGfx.W - 12, keysTop - 10 - g.th(size), 0xFFFFFFFF, size);
            if (!this.expr.isEmpty()) g.textR(g.fit(this.expr, PhoneGfx.W - 24, 0.85f), PhoneGfx.W - 12, keysTop - 16 - g.th(size) - g.th(0.85f), 0xFF8E8E93, 0.85f);
            for (int r = 0; r < keys.length; r++) {
                float x = 10;
                for (String k : keys[r]) {
                    float w = "0".equals(k) ? bw * 2 + gap : bw;
                    float y = keysTop + r * (bw + gap);
                    boolean opKey = "/x-+=".contains(k);
                    boolean top = r == 0 && !opKey;
                    boolean lit = opKey && !"=".equals(k) && k.charAt(0) == this.op && this.fresh;
                    int c = opKey ? (lit ? 0xFFFFFFFF : 0xFFFF9F0A) : top ? 0xFFA5A5A5 : 0xFF333333;
                    boolean h = s.hit(x, y, w, bw, () -> press(k));
                    g.round(x, y, w, bw, bw / 2, h ? PhoneGfx.mix(c, 0xFFFFFFFF, 0.25f) : c);
                    int tc = top ? 0xFF000000 : (lit ? 0xFFFF9F0A : 0xFFFFFFFF);
                    String label = opKey ? sym(k.charAt(0)) : k;
                    if ("0".equals(k)) g.text(label, x + bw / 2 - g.tw(label, 1f) / 2, y + (bw - g.th(1f)) / 2 + 0.5f, tc, 1f);
                    else g.textC(label, x + w / 2, y + (bw - g.th(1f)) / 2 + 0.5f, tc, 1f);
                    x += w + gap;
                }
            }
        }
    }

    // =================================================================== Notes

    static final class Notes extends App {
        int editing = -1;
        final PhoneUi.Field field = new PhoneUi.Field("Start typing...", null);

        Notes() {
            this.field.multiline = true;
            this.field.max = 4000;
        }

        private void save() {
            PhoneData d = PhoneData.get();
            if (this.editing < 0) return;
            String v = this.field.value();
            synchronized (d) {
                if (v.isBlank()) {
                    if (this.editing < d.notes.size()) d.notes.remove(this.editing);
                } else if (this.editing < d.notes.size()) {
                    d.notes.set(this.editing, v);
                } else {
                    d.notes.add(0, v);
                }
                d.changed();
            }
        }

        @Override
        void closed() {
            save();
        }

        @Override
        boolean back(PhoneScreen s) {
            if (this.editing >= 0) {
                save();
                this.editing = -1;
                s.focus = null;
                return true;
            }
            return false;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.rect(0, 0, PhoneGfx.W, PhoneGfx.H, s.bg());
            PhoneData d = s.data;
            if (this.editing >= 0) {
                PhoneUi.navBar(s, g, "", "Notes", () -> back(s));
                PhoneUi.button(s, g, PhoneGfx.W - 42, 18, 34, 15, "Done", s.accent(), 0xFFFFFFFF, () -> back(s));
                this.field.render(s, g, 6, 42, PhoneGfx.W - 12, PhoneGfx.H - 50, 0.72f);
                return;
            }
            this.sc.update(s.dt, 70 + d.notes.size() * 34, PhoneGfx.H - 18);
            g.clip(0, 18, PhoneGfx.W, PhoneGfx.H - 18);
            float y = PhoneUi.largeTitle(s, g, "Notes", 0) - this.sc.off;
            PhoneUi.iconButton(s, g, "plus", PhoneGfx.W - 20, 26 - this.sc.off, 9, 0xFFFFB800, () -> {
                this.editing = d.notes.size();
                this.field.set("");
                s.focus = this.field;
            });
            if (d.notes.isEmpty()) g.textC("No notes - tap +", PhoneGfx.W / 2, y + 30, s.sub(), 0.7f);
            List<String> notes;
            synchronized (d) {
                notes = new ArrayList<>(d.notes);
            }
            for (int i = 0; i < notes.size(); i++) {
                String n = notes.get(i);
                int idx = i;
                String title = n.split("\n", 2)[0];
                String rest = n.contains("\n") ? n.substring(n.indexOf('\n') + 1).replace('\n', ' ') : "";
                PhoneUi.group(s, g, y, 30);
                boolean h = s.hit(8, y, PhoneGfx.W - 16, 30, () -> {
                    this.editing = idx;
                    this.field.set(n);
                    s.focus = this.field;
                });
                if (h) g.round(8, y, PhoneGfx.W - 16, 30, 8, s.sep());
                g.text(g.fit(title, PhoneGfx.W - 36, 0.75f), 16, y + 6, s.fg(), 0.75f);
                g.text(g.fit(rest.isEmpty() ? "No additional text" : rest, PhoneGfx.W - 36, 0.55f), 16, y + 18, s.sub(), 0.55f);
                y += 34;
            }
            g.unclip();
            g.rect(0, 0, PhoneGfx.W, 18, s.bg());
        }
    }

    // =================================================================== World

    static final class World extends App {
        private float shownYaw = Float.NaN;

        @Override
        boolean lightStatus() {
            return true;
        }

        @Override
        void render(PhoneScreen s, PhoneGfx g) {
            g.gradient(0, 0, PhoneGfx.W, PhoneGfx.H, 0xFF14301A, 0xFF07130A);
            class_310 mc = class_310.method_1551();
            if (mc.field_1724 == null || mc.field_1687 == null) {
                g.textC("Join a world first", PhoneGfx.W / 2, 150, 0xFFFFFFFF, 0.8f);
                return;
            }
            var pl = mc.field_1724;
            float yaw = ((pl.method_36454() % 360) + 360) % 360;
            if (Float.isNaN(this.shownYaw)) this.shownYaw = yaw;
            float diff = ((yaw - this.shownYaw + 540) % 360) - 180;
            this.shownYaw += diff * Math.min(1f, s.dt * 8f);
            // compass dial
            float cx = PhoneGfx.W / 2, cy = 84, r = 50;
            g.circle(cx, cy, r + 3, 0xFF0A1A0E);
            g.circle(cx, cy, r, 0xFF1F3B24);
            String[] dirs = {"S", "W", "N", "E"};
            for (int i = 0; i < 72; i++) {
                double a = Math.toRadians(i * 5 - this.shownYaw + 180);
                float len = i % 18 == 0 ? 7 : i % 2 == 0 ? 3.5f : 2;
                float x = cx + (float) Math.sin(a) * (r - 3 - len / 2), y = cy - (float) Math.cos(a) * (r - 3 - len / 2);
                g.rect(x - 0.6f, y - len / 2, 1.2f, len, i % 18 == 0 ? 0xFFFFFFFF : 0x88FFFFFF);
            }
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(i * 90 - this.shownYaw + 180);
                float x = cx + (float) Math.sin(a) * (r - 18), y = cy - (float) Math.cos(a) * (r - 18);
                g.textC(dirs[i], x, y - 3.5f, dirs[i].equals("N") ? 0xFFFF453A : 0xFFFFFFFF, 0.9f);
            }
            g.rect(cx - 1, cy - r - 6, 2, 10, 0xFFFFCC00);
            g.circle(cx, cy, 2.2f, 0xFFFFCC00);
            // the heading sits under the dial, so it never covers the letters
            g.textC(Math.round(yaw) + "° " + facing(yaw), cx, cy + r + 8, 0xFFFFFFFF, 0.8f);
            float y = 160;
            int bx = (int) Math.floor(pl.method_23317()), by = (int) Math.floor(pl.method_23318()), bz = (int) Math.floor(pl.method_23321());
            card(s, g, y, "Position", bx + " / " + by + " / " + bz);
            boolean nether = mc.field_1687.method_27983() == net.minecraft.class_1937.field_25180;
            card(s, g, y + 30, nether ? "Overworld" : "Nether", nether ? (bx * 8) + " / " + (bz * 8) : (bx / 8) + " / " + (bz / 8));
            String biome = "?";
            try {
                biome = mc.field_1687.method_23753(pl.method_24515()).method_40230().map(k -> k.method_29177().method_12832()).orElse("?").replace('_', ' ');
            } catch (Throwable ignored) {
            }
            card(s, g, y + 60, "Biome", biome.isEmpty() ? "?" : Character.toUpperCase(biome.charAt(0)) + biome.substring(1));
            long time = mc.field_1687.method_8532() % 24000L;
            int hh = (int) ((time / 1000 + 6) % 24), mm = (int) (time % 1000 * 60 / 1000);
            long day = mc.field_1687.method_8532() / 24000L;
            card(s, g, y + 90, "Day " + day, String.format("%02d:%02d", hh, mm) + (mc.field_1687.method_8419() ? "  rain" : ""));
            int light = mc.field_1687.method_22339(pl.method_24515());
            String moon = new String[]{"Full", "Waning gibbous", "Last quarter", "Waning crescent", "New", "Waxing crescent", "First quarter", "Waxing gibbous"}[(int) (day % 8)];
            card(s, g, y + 120, "Light " + light, moon + " moon");
        }

        private static String facing(float yaw) {
            String[] n = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
            return n[Math.round(yaw / 45f) & 7];
        }

        private static void card(PhoneScreen s, PhoneGfx g, float y, String label, String value) {
            g.round(10, y, PhoneGfx.W - 20, 26, 8, 0x33FFFFFF);
            g.text(label, 18, y + (26 - g.th(0.6f)) / 2 + 0.5f, 0xAAFFFFFF, 0.6f);
            // long values (big coordinates) get smaller instead of being cut off
            float room = PhoneGfx.W - 36 - g.tw(label, 0.6f) - 8, sz = 0.78f;
            while (sz > 0.5f && g.tw(value, sz) > room) sz -= 0.04f;
            g.textR(g.fit(value, room, sz), PhoneGfx.W - 18, y + (26 - g.th(sz)) / 2 + 0.5f, 0xFFFFFFFF, sz);
        }
    }
}
