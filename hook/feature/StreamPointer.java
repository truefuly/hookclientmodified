package hook.feature;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinGDI;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.PointerByReference;

/**
 * The mouse pointer you see while Stream Proof hides the real one from viewers. It is a tiny window of its own, left out
 * of recordings, moved by its own thread: it follows the mouse even while the game stutters or loads.
 */
final class StreamPointer {
    // the usual Windows arrow: X = black, o = white
    static final String[] ARROW = {
        "X", "XX", "XoX", "XooX", "XoooX", "XooooX", "XoooooX", "XooooooX", "XoooooooX", "XooooooooX", "XoooooooooX", "XooooooXXXXX",
        "XoooXooX", "XooX XooX", "XoX  XooX", "XX    XooX", "X     XooX", "       XX"};
    private static final int EXCLUDE = 0x11;
    private static final Object LOCK = new Object();
    private static volatile boolean want, broken, ready;
    private static volatile long game, cover;
    private static volatile float scale = 1.0f;
    private static Thread thread;
    /** Test only: how often the pointer was moved, and whether it is on screen. */
    static volatile long moves;
    static volatile boolean shown;

    private StreamPointer() {}

    /** Shows the pointer while the mouse is over the game. False: it does not work here (yet), the caller has to draw one. */
    static boolean show(long gameHwnd, long coverHwnd, float contentScale) {
        if (broken) return false;
        game = gameHwnd;
        cover = coverHwnd;
        scale = Math.max(1.0f, contentScale);
        if (!want || thread == null) {
            synchronized (LOCK) {
                want = true;
                if (thread == null) {
                    thread = new Thread(StreamPointer::run, "Hook pointer");
                    thread.setDaemon(true);
                    thread.setPriority(Thread.MAX_PRIORITY);
                    thread.start();
                }
                LOCK.notifyAll();
            }
        }
        return ready;
    }

    static void hide() {
        want = false;
    }

    private static void run() {
        WinDef.HWND window = null;
        try {
            User32 u = User32.INSTANCE;
            // layered + transparent: clicks go through; no activate + tool window: no focus, no taskbar button; topmost
            window = u.CreateWindowEx(0x80000 | 0x20 | 0x8000000 | 0x80 | 0x8, "STATIC", null, 0x80000000, 0, 0, 1, 1, null, null, null, null);
            if (window == null) throw new IllegalStateException("no window");
            float drawn = 0.0f;
            long checked = 0L;
            WinUser.MSG msg = new WinUser.MSG();
            WinDef.POINT p = new WinDef.POINT();
            WinDef.HWND top = new WinDef.HWND(new Pointer(-1L));
            int lastX = Integer.MIN_VALUE, lastY = Integer.MIN_VALUE;
            while (true) {
                while (u.PeekMessage(msg, null, 0, 0, 1)) u.DispatchMessage(msg);
                if (!want) {
                    if (shown) { u.ShowWindow(window, 0); shown = false; }
                    synchronized (LOCK) { if (!want) LOCK.wait(250L); }
                    continue;
                }
                if (drawn != scale) { drawn = scale; paint(window, drawn); lastX = Integer.MIN_VALUE; }
                long now = System.nanoTime();
                if (now - checked > 1_000_000_000L) {
                    checked = now;
                    if (!setAffinity(window)) throw new IllegalStateException("not hidden from recordings");
                }
                ready = true;
                boolean over = u.GetCursorPos(p) && overGame(p);
                if (over && (!shown || p.x != lastX || p.y != lastY)) {
                    lastX = p.x;
                    lastY = p.y;
                    // no size, no activate, show
                    u.SetWindowPos(window, top, p.x, p.y, 0, 0, 0x0001 | 0x0010 | 0x0040);
                    shown = true;
                    moves++;
                } else if (!over && shown) {
                    u.ShowWindow(window, 0);
                    shown = false;
                }
                Thread.sleep(2L);
            }
        } catch (Throwable t) {
            // the old way (drawn into the game picture) takes over
            broken = true;
            System.err.println("[Stream Proof] pointer: " + t);
        } finally {
            ready = false;
            shown = false;
            if (window != null) try { User32.INSTANCE.DestroyWindow(window); } catch (Throwable ignored) {}
        }
    }

    private static boolean overGame(WinDef.POINT p) {
        WinDef.HWND front = User32.INSTANCE.GetForegroundWindow();
        long f = front == null ? 0L : Pointer.nativeValue(front.getPointer());
        if (f != game && !(AntiScreenshareModule.TEST && f == 0L)) return false;
        long fn = org.lwjgl.system.windows.User32.getLibrary().getFunctionAddress("WindowFromPoint");
        long hit = org.lwjgl.system.JNI.callPP((long) p.y << 32 | p.x & 0xFFFFFFFFL, fn);
        if (hit != game && hit != cover) return false;
        // not over the title bar: Windows shows the real pointer there
        WinDef.RECT r = new WinDef.RECT();
        User32.INSTANCE.GetClientRect(new WinDef.HWND(new Pointer(game)), r);
        java.nio.IntBuffer at = java.nio.ByteBuffer.allocateDirect(8).order(java.nio.ByteOrder.nativeOrder()).asIntBuffer();
        long toScreen = org.lwjgl.system.windows.User32.getLibrary().getFunctionAddress("ClientToScreen");
        if (org.lwjgl.system.JNI.callPPI(game, org.lwjgl.system.MemoryUtil.memAddress(at), toScreen) == 0) return false;
        return p.x >= at.get(0) && p.y >= at.get(1) && p.x < at.get(0) + r.right && p.y < at.get(1) + r.bottom;
    }

    private static boolean setAffinity(WinDef.HWND window) {
        long fn = org.lwjgl.system.windows.User32.getLibrary().getFunctionAddress("SetWindowDisplayAffinity");
        return fn != 0L && org.lwjgl.system.JNI.callPI(Pointer.nativeValue(window.getPointer()), EXCLUDE, fn) != 0;
    }

    /** Puts the arrow into the window, as big as the monitor's scaling asks for. */
    private static void paint(WinDef.HWND window, float s) {
        int cols = 12, w = Math.round(cols * s), h = Math.round(ARROW.length * s);
        WinGDI.BITMAPINFO info = new WinGDI.BITMAPINFO();
        info.bmiHeader.biWidth = w;
        info.bmiHeader.biHeight = -h;
        info.bmiHeader.biPlanes = 1;
        info.bmiHeader.biBitCount = 32;
        WinDef.HDC screen = User32.INSTANCE.GetDC(null), dc = GDI32.INSTANCE.CreateCompatibleDC(screen);
        PointerByReference bits = new PointerByReference();
        WinDef.HBITMAP bmp = GDI32.INSTANCE.CreateDIBSection(dc, info, 0, bits, null, 0);
        try {
            if (bmp == null) throw new IllegalStateException("no picture");
            int[] px = new int[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                String row = ARROW[Math.min(ARROW.length - 1, (int) (y / s))];
                int c = (int) (x / s);
                char ch = c < row.length() ? row.charAt(c) : ' ';
                px[y * w + x] = ch == 'X' ? 0xFF000000 : ch == 'o' ? 0xFFFFFFFF : 0;
            }
            bits.getValue().write(0L, px, 0, px.length);
            WinNT.HANDLE old = GDI32.INSTANCE.SelectObject(dc, bmp);
            WinUser.BLENDFUNCTION blend = new WinUser.BLENDFUNCTION();
            blend.SourceConstantAlpha = (byte) 255;
            blend.AlphaFormat = 1;
            boolean ok = User32.INSTANCE.UpdateLayeredWindow(window, screen, null, new WinUser.SIZE(w, h), dc, new WinDef.POINT(0, 0), 0, blend, 2);
            GDI32.INSTANCE.SelectObject(dc, old);
            if (!ok) throw new IllegalStateException("picture refused");
        } finally {
            if (bmp != null) GDI32.INSTANCE.DeleteObject(bmp);
            GDI32.INSTANCE.DeleteDC(dc);
            User32.INSTANCE.ReleaseDC(null, screen);
        }
    }
}
