package hook.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.class_310;
import net.minecraft.class_437;
import net.minecraft.class_746;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.windows.User32;

/** Test only (-Dhook.carttest.only=stream): goes through everything a player does while Stream Proof is on and checks after every step that the mouse still works. */
public final class StreamProofTest {
    private record Step(String name, int ticks, Runnable run) {}
    private static final List<Step> STEPS = new ArrayList<>();
    private static int at = -1, wait = 100, bad, good, probe;
    private static boolean started, probed;
    private static final boolean PLAIN = Boolean.getBoolean("hook.stream.plain");
    private static final String PART = System.getProperty("hook.stream.part", "");
    private static int turn;
    private static String seen = "";
    private static String name = "";
    private static float yaw;
    private static double mx;
    private static long last, longest, sum, second;
    private static int frames, slow;

    /** Once per frame. */
    public static void frame() {
        long now = System.nanoTime();
        if (last != 0) {
            long d = now - last;
            longest = Math.max(longest, d);
            sum += d;
            frames++;
            if (d > 25_000_000L) slow++;
        }
        last = now;
        // by the clock, not by world ticks: a pause menu stops those
        class_310 mc = class_310.method_1551();
        if (started && mc.field_1724 != null && now - clock > 50_000_000L) {
            clock = Math.max(clock + 50_000_000L, now - 50_000_000L);
            tick(mc, mc.field_1724);
        }
    }
    private static long clock;

    private static String waiting(class_310 mc) {
        try {
            java.lang.reflect.Field x = net.minecraft.class_312.class.getDeclaredField("field_1789"), first = net.minecraft.class_312.class.getDeclaredField("field_1784");
            x.setAccessible(true); first.setAccessible(true);
            return x.get(mc.field_1729) + "/" + first.get(mc.field_1729) + "/" + mc.method_1569() + "/" + mc.field_1724.method_36454();
        } catch (Throwable e) { return "" + e; }
    }

    /** Which part of the way from the mouse to the view is missing? */
    private static void why(class_310 mc, class_746 p) {
        try {
            java.lang.reflect.Field x = net.minecraft.class_312.class.getDeclaredField("field_1789"), t = net.minecraft.class_312.class.getDeclaredField("field_47842");
            java.lang.reflect.Method turn = net.minecraft.class_312.class.getDeclaredMethod("method_1606", double.class);
            x.setAccessible(true); t.setAccessible(true); turn.setAccessible(true);
            java.lang.reflect.Method move = net.minecraft.class_312.class.getDeclaredMethod("method_1600", long.class, double.class, double.class);
            move.setAccessible(true);
            double at = mc.field_1729.method_1603();
            move.invoke(mc.field_1729, main(), at + 100, mc.field_1729.method_1604());
            float y0 = p.method_36454();
            String direct = "direct " + at + ">" + mc.field_1729.method_1603() + " waiting=" + x.get(mc.field_1729);
            mc.field_1729.method_55793();
            System.out.println("CARTTEST STREAM why: " + direct + " then yaw " + y0 + ">" + p.method_36454());
            String had = x.get(mc.field_1729) + " t=" + t.get(mc.field_1729) + " now=" + net.minecraft.class_3673.method_15974();
            float a = p.method_36454();
            x.set(mc.field_1729, 100.0);
            turn.invoke(mc.field_1729, 0.01);
            System.out.println("CARTTEST STREAM why: waiting=" + had + " turn " + a + ">" + p.method_36454() + " sens=" + mc.field_1690.method_42495().method_41753() + " camera=" + mc.method_1560());
        } catch (Throwable e) { System.out.println("CARTTEST STREAM why: " + e); }
    }

    static void start(class_310 mc, class_746 p) { if (!started) tick(mc, p); }

    private static long fn(String n) { return User32.getLibrary().getFunctionAddress(n); }
    private static long main() { return class_310.method_1551().method_22683().method_4490(); }
    private static long hwnd() { return GLFWNativeWin32.glfwGetWin32Window(main()); }

    /** The window Windows would give the mouse to at the middle of the game. */
    private static long under() {
        int[] x = new int[1], y = new int[1], w = new int[1], h = new int[1];
        GLFW.glfwGetWindowPos(main(), x, y);
        GLFW.glfwGetWindowSize(main(), w, h);
        return JNI.callPP(((long) (y[0] + h[0] / 2) << 32) | ((x[0] + w[0] / 2) & 0xFFFFFFFFL), fn("WindowFromPoint"));
    }

    private static void mouse(int x, int y) {
        int[] wx = new int[1], wy = new int[1];
        GLFW.glfwGetWindowPos(main(), wx, wy);
        place(wx[0] + x, wy[0] + y);
        JNI.callPPPI(under(), 0x0200, 0L, ((long) y << 16) | (x & 0xFFFF), fn("PostMessageW")); }

    private static long cell;
    /** The test must never touch the real mouse: the calls that limit, move or change it do nothing in this process, they are only written down. */
    static void leaveRealMouseAlone() {
        if (cell != 0L) return;
        cell = MemoryUtil.nmemCalloc(1, 64);
        stub("ClipCursor", cell);
        place(800, 450);
        stub("SetCursorPos", cell + 8);
        stub("SetPhysicalCursorPos", cell + 16);
        stub("SetCursor", cell + 24);
        stub("SetCapture", cell + 32);
        stub("SendInput", cell + 48);
        stub("mouse_event", cell + 48);
        System.out.println("CARTTEST STREAM the real mouse is out of reach");
    }

    private static void stub(String name, long store) {
        write(name, new byte[]{0x48, (byte) 0xB8, 0, 0, 0, 0, 0, 0, 0, 0, 0x48, (byte) 0x89, 0x08, (byte) 0xB8, 1, 0, 0, 0, (byte) 0xC3}, store);
    }

    /** code starts with mov rax, store. */
    private static void write(String name, byte[] code, long store) {
        long at = fn(name);
        if (at == 0L) throw new IllegalStateException(name);
        for (int i = 0; i < 8; i++) code[2 + i] = (byte) (store >>> (8 * i));
        long old = MemoryUtil.nmemCalloc(1, 8);
        try (org.lwjgl.system.SharedLibrary k = org.lwjgl.system.Library.loadNative(StreamProofTest.class, "", "kernel32")) {
            if (JNI.callPPPI(at, (long) code.length, 0x40, old, k.getFunctionAddress("VirtualProtect")) == 0) throw new IllegalStateException("protect " + name);
        }
        for (int i = 0; i < code.length; i++) MemoryUtil.memPutByte(at + i, code[i]);
        MemoryUtil.nmemFree(old);
    }

    /** GetCursorPos of this process answers with the place the test wants. */
    private static void place(int x, int y) {
        if (MemoryUtil.memGetLong(cell + 56) == 0L) {
            write("GetCursorPos", new byte[]{0x48, (byte) 0xB8, 0, 0, 0, 0, 0, 0, 0, 0, 0x48, (byte) 0x8B, 0x00, 0x48, (byte) 0x89, 0x01, (byte) 0xB8, 1, 0, 0, 0, (byte) 0xC3}, cell + 40);
        }
        MemoryUtil.memPutLong(cell + 56, 1L);
        MemoryUtil.memPutLong(cell + 40, (long) y << 32 | x & 0xFFFFFFFFL);
    }

    /** Something (another mod) grabs the mouse and closes the menu in the middle of the viewers' picture. */
    private static volatile boolean poke;
    public static void inClean(class_310 mc) {
        if (!poke) return;
        poke = false;
        mc.field_1729.method_1612();
        mc.method_20539(false);
    }

    /** Is the pointer kept inside the game, as it has to be while playing? */
    private static boolean clipped() { return MemoryUtil.memGetLong(cell) != 0L; }

    private static void focus(long w) {
        JNI.callPI(w, fn("SetForegroundWindow"));
        JNI.callPP(w, fn("SetFocus"));
    }

    private static void step(String n, int ticks, Runnable r) { STEPS.add(new Step(n, ticks, r)); }
    private static void on(boolean on) { if (!PLAIN) AntiScreenshareModule.instance.toggle(on); }
    private static void screen(class_437 s) { class_310.method_1551().method_1507(s); }

    private static void build(class_310 mc) {
        AntiScreenshareModule m = AntiScreenshareModule.instance;
        Runnable gui = () -> screen(hook.Hook.INSTANCE.GUI), close = () -> screen(null);
        step("plain game, off", 20, () -> {});
        for (String part : new String[]{"window", "fullscreen"}) {
            if (!PART.isEmpty() && !PART.equals(part)) continue;
            for (AntiScreenshareModule.Mode mode : AntiScreenshareModule.Mode.values()) {
                String p = part + " " + mode + ": ";
                if (part.equals("fullscreen")) step(p + "fullscreen while off", 30, () -> { if (!mc.method_22683().method_4498()) mc.method_22683().method_4500(); });
                step(p + "turned on in the menu", 20, () -> { gui.run(); m.mode.setMode(mode); on(true); });
                step(p + "menu closed", 20, close);
                step(p + "inventory", 20, () -> screen(new net.minecraft.class_490(mc.field_1724)));
                step(p + "inventory closed", 20, close);
                step(p + "chat", 20, () -> screen(new net.minecraft.class_408("", false)));
                step(p + "client menu straight from chat", 20, gui);
                step(p + "pause menu straight from client menu", 20, () -> screen(new net.minecraft.class_433(true)));
                step(p + "client menu again", 20, gui);
                step(p + "client menu while something grabs the mouse", 20, () -> poke = true);
                step(p + "client menu while the game hangs", 20, () -> {
                    long before = StreamPointer.moves;
                    Thread hand = new Thread(() -> { for (int i = 0; i < 100; i++) { place(400 + i * 3, 400); try { Thread.sleep(5); } catch (InterruptedException e) { return; } } });
                    hand.start();
                    try { hand.join(); } catch (InterruptedException ignored) {}
                    System.out.println("CARTTEST STREAM pointer moved " + (StreamPointer.moves - before) + " times while the game hung for half a second, own window=" + StreamPointer.shown);
                });
                step(p + "playing", 20, close);
                step(p + "tabbed out while playing", 25, () -> other(true));
                step(p + "back", 20, () -> other(false));
                step(p + "client menu before tabbing out", 10, gui);
                step(p + "tabbed out in the client menu", 25, () -> other(true));
                step(p + "back in the client menu", 20, () -> other(false));
                step(p + "playing after that", 20, close);
                step(p + "minimised", 20, () -> GLFW.glfwIconifyWindow(main()));
                step(p + "restored", 30, () -> { GLFW.glfwRestoreWindow(main()); focus(hwnd()); });
                step(p + "F11", 30, () -> mc.method_22683().method_4500());
                step(p + "F11 again", 30, () -> mc.method_22683().method_4500());
                step(p + "off", 20, () -> on(false));
                step(p + "on while playing", 20, () -> on(true));
                for (int i = 0; i < 6; i++) {
                    boolean on = i % 2 == 1;
                    step(p + (on ? "quick on" : "quick off"), 3, () -> on(on));
                }
                step(p + "after quick switching", 20, () -> {});
                step(p + "other mode while on", 20, () -> m.mode.setMode(mode == AntiScreenshareModule.Mode.Overlay ? AntiScreenshareModule.Mode.Window : AntiScreenshareModule.Mode.Overlay));
                step(p + "mode back", 20, () -> m.mode.setMode(mode));
                step(p + "client menu, then off", 20, () -> { gui.run(); on(false); });
                step(p + "closed", 20, close);
            }
        }
    }

    /** Another program in front of the game, on the test desktop only. */
    private static void other(boolean front) {
        if (front) {
            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_NO_API);
            second = GLFW.glfwCreateWindow(300, 200, "Other", 0L, 0L);
            GLFW.glfwDefaultWindowHints();
            focus(GLFWNativeWin32.glfwGetWin32Window(second));
        } else {
            if (second != 0L) GLFW.glfwDestroyWindow(second);
            second = 0L;
            if (GLFW.glfwGetWindowAttrib(main(), GLFW.GLFW_ICONIFIED) == 1) GLFW.glfwRestoreWindow(main());
            focus(hwnd());
        }
    }

    private static String state(class_310 mc) {
        int mode = GLFW.glfwGetInputMode(main(), 0x33001);
        long under = under(), front = JNI.callP(fn("GetForegroundWindow"));
        return String.format(Locale.ROOT, "pointer=%s inside=%b locked=%b focus=%b/%b front=%s under=%s screen=%s status=%s full=%b size=%dx%d fps=%.0f longest=%.0fms slow=%d",
            mode == 0x34001 ? "normal" : mode == 0x34002 ? "hidden" : "caught", clipped(), mc.field_1729.method_1613(), mc.method_1569(),
            GLFW.glfwGetWindowAttrib(main(), GLFW.GLFW_FOCUSED) == 1, front == hwnd() ? "game" : "" + front,
            under == hwnd() ? "game" : under == AntiScreenshareModule.window2() ? "OVERLAY" : "" + under,
            mc.field_1755 == null ? "-" : mc.field_1755.getClass().getSimpleName(), AntiScreenshareModule.status, mc.method_22683().method_4498(),
            mc.method_22683().method_4480(), mc.method_22683().method_4507(), frames * 1.0e9 / Math.max(1, sum), longest / 1.0e6, slow);
    }

    static void tick(class_310 mc, class_746 p) {
        if (!started) {
            started = true;
            GLFW.glfwShowWindow(main());
            focus(hwnd());
            build(mc);
            float before = p.method_36454();
            p.method_5872(100.0, 0.0);
            System.out.println("CARTTEST STREAM turning by hand " + before + ">" + p.method_36454());
            for (hook.module.Module m : hook.Hook.INSTANCE.getModuleManager().c()) if ((m instanceof FreecamModule || m instanceof FreelookModule) && m.isEnabled()) { m.toggle(false); System.out.println("CARTTEST STREAM off: " + m.getName()); }
            org.lwjgl.glfw.GLFWCursorPosCallbackI[] old = new org.lwjgl.glfw.GLFWCursorPosCallbackI[1];
            old[0] = GLFW.glfwSetCursorPosCallback(main(), (w, x, y) -> {
                seen += " " + (int) x + "," + (int) y;
                if (old[0] != null) old[0].invoke(w, x, y);
                seen += ":" + waiting(mc);
            });
        }
        if (probe > 0) {
            if (--probe > 0) { mouse(500 + turn * 40, 300 + turn * 10); return; }
            boolean out = name.contains("tabbed out") || name.contains("minimised"), play = mc.field_1755 == null;
            boolean moved = play ? seen.length() > 0 && Math.abs(mc.field_1729.method_1603() - mx) > 1 : Math.abs(mc.field_1729.method_1603() - mx) > 1;
            int mode = GLFW.glfwGetInputMode(main(), 0x33001);
            boolean pointer = play ? mode == 0x34003 && mc.field_1729.method_1613() : mode == 0x34001 || mode == 0x34002 && AntiScreenshareModule.drawsPointer();
            boolean ok = out || moved && pointer;
            if (ok) good++; else bad++;
            System.out.println("CARTTEST STREAM " + (ok ? "ok   " : "FAIL ") + name + " | moved=" + moved + (play ? " seen=[" + seen + "] raw=" + GLFW.glfwGetInputMode(main(), 0x33005) + " x " + mx + ">" + mc.field_1729.method_1603() + " yaw " + yaw + ">" + p.method_36454() : "") + " " + state(mc));
            if (name.startsWith("plain")) why(mc, p);
            frames = slow = 0;
            longest = sum = 0;
        }
        if (--wait > 0) return;
        if (at >= 0 && !probed && !name.contains("quick o")) {
            probed = true;
            yaw = p.method_36454();
            mx = mc.field_1729.method_1603();
            turn = (turn + 1) % 5;
            seen = "";
            mouse(300, 200);
            probe = 3;
            wait = 1;
            return;
        }
        probed = false;
        next();
    }

    private static void next() {
        at++;
        if (at >= STEPS.size()) {
            System.out.println("CARTTEST STREAM good=" + good + " bad=" + bad);
            System.out.println("CARTTEST DONE stream");
            class_310.method_1551().method_1592();
            return;
        }
        Step s = STEPS.get(at);
        name = s.name();
        wait = s.ticks();
        try {
            s.run().run();
        } catch (Throwable t) {
            System.out.println("CARTTEST STREAM FAIL " + name + " " + t);
            bad++;
        }
    }
}
