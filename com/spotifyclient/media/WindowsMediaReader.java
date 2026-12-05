package com.spotifyclient.media;

import com.sun.jna.Function;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.Guid;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import com.sun.jna.ptr.PointerByReference;
import java.util.Locale;

/**
 * Reads what Windows is playing (the media overlay / System Media Transport Controls) through WinRT.
 * Spotify is preferred; when Spotify is not open, any other player that shows a song (browser tabs with
 * YouTube Music, Apple Music, Tidal, Deezer, ...) is used, the one that is playing first.
 */
public final class WindowsMediaReader {
    private static final Guid.GUID IID_MANAGER_STATICS = Guid.GUID.fromString("{2050c4ee-11a0-57de-aed7-c97c70338245}");
    private static final Guid.GUID IID_ASYNC_INFO = Guid.GUID.fromString("{00000036-0000-0000-C000-000000000046}");
    private static final String MANAGER_CLASS = "Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager";
    private static final int RELEASE = 2, QUERY_INTERFACE = 0;
    private static final int STATICS_REQUEST_ASYNC = 6, ASYNC_OP_GET_RESULTS = 8, ASYNC_INFO_GET_STATUS = 7;
    private static final int MANAGER_GET_SESSIONS = 7, VECTOR_GET_AT = 6, VECTOR_GET_SIZE = 7;
    private static final int SESSION_GET_APP_ID = 6, SESSION_GET_MEDIA_PROPERTIES_ASYNC = 7, SESSION_GET_TIMELINE = 8, SESSION_GET_PLAYBACK_INFO = 9;
    private static final int PROPS_GET_TITLE = 6, PROPS_GET_ARTIST = 9, PROPS_GET_ALBUM = 10;
    private static final int TIMELINE_GET_START = 6, TIMELINE_GET_END = 7, TIMELINE_GET_POSITION = 10, TIMELINE_GET_LAST_UPDATED = 11;
    private static final int PLAYBACK_GET_STATUS = 7, STATUS_PLAYING = 4;
    private static final long TICKS_PER_MS = 10_000L, FILETIME_EPOCH_OFFSET_MS = 11_644_473_600_000L;

    private static NativeLibrary combase;
    private Pointer manager;

    public record Snapshot(String title, String artist, String album, long positionMs, long durationMs, boolean playing, long sampledAt) {
        public long positionNow() {
            if (!this.playing) return this.positionMs;
            long now = this.positionMs + Math.max(0L, System.currentTimeMillis() - this.sampledAt);
            return this.durationMs > 0L ? Math.min(now, this.durationMs) : now;
        }
    }

    public static boolean isSupported() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) return false;
        try {
            if (combase == null) combase = NativeLibrary.getInstance("combase");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean open() {
        close();
        if (!isSupported()) return false;
        try {
            // 1 = multithreaded; S_FALSE / RPC_E_CHANGED_MODE are fine too
            combase.getFunction("RoInitialize").invokeInt(new Object[]{1});
            PointerByReference name = new PointerByReference();
            check(combase.getFunction("WindowsCreateString").invokeInt(new Object[]{new WString(MANAGER_CLASS), MANAGER_CLASS.length(), name}), "WindowsCreateString");
            PointerByReference statics = new PointerByReference();
            try {
                check(combase.getFunction("RoGetActivationFactory").invokeInt(new Object[]{name.getValue(), IID_MANAGER_STATICS.getPointer(), statics}), "RoGetActivationFactory");
            } finally {
                combase.getFunction("WindowsDeleteString").invokeInt(new Object[]{name.getValue()});
            }
            PointerByReference op = new PointerByReference();
            try {
                check(call(statics.getValue(), STATICS_REQUEST_ASYNC, op), "RequestAsync");
            } finally {
                release(statics.getValue());
            }
            this.manager = awaitResult(op.getValue());
            return this.manager != null;
        } catch (Throwable t) {
            this.manager = null;
            return false;
        }
    }

    public Snapshot read() {
        if (this.manager == null) return null;
        Pointer session = findSession();
        if (session == null) return null;
        try {
            return readSession(session);
        } finally {
            release(session);
        }
    }

    private Snapshot readSession(Pointer session) {
        PointerByReference op = new PointerByReference();
        check(call(session, SESSION_GET_MEDIA_PROPERTIES_ASYNC, op), "TryGetMediaPropertiesAsync");
        Pointer props = awaitResult(op.getValue());
        if (props == null) return null;
        String title, artist, album;
        try {
            title = getString(props, PROPS_GET_TITLE);
            artist = getString(props, PROPS_GET_ARTIST);
            album = getString(props, PROPS_GET_ALBUM);
        } finally {
            release(props);
        }
        if (title.isEmpty()) return null;
        // browsers often put "Artist - Title" in the title and leave the artist empty
        if (artist.isEmpty()) {
            int dash = title.indexOf(" - ");
            if (dash > 0) {
                artist = title.substring(0, dash).trim();
                title = title.substring(dash + 3).trim();
            }
        }
        long start = 0L, end = 0L, position = 0L, updated = 0L;
        PointerByReference timeline = new PointerByReference();
        if (call(session, SESSION_GET_TIMELINE, timeline) >= 0 && timeline.getValue() != null) {
            try {
                start = getLong(timeline.getValue(), TIMELINE_GET_START);
                end = getLong(timeline.getValue(), TIMELINE_GET_END);
                position = getLong(timeline.getValue(), TIMELINE_GET_POSITION);
                updated = getLong(timeline.getValue(), TIMELINE_GET_LAST_UPDATED);
            } catch (RuntimeException ignored) {
                // no timeline: lyrics still show, just unsynced
            } finally {
                release(timeline.getValue());
            }
        }
        boolean playing = status(session) == STATUS_PLAYING;
        long now = System.currentTimeMillis();
        long sampledAt = updated > 0L ? Math.min(now, updated / TICKS_PER_MS - FILETIME_EPOCH_OFFSET_MS) : now;
        return new Snapshot(title, artist, album, Math.max(0L, (position - start) / TICKS_PER_MS), Math.max(0L, (end - start) / TICKS_PER_MS), playing, sampledAt);
    }

    private static int status(Pointer session) {
        PointerByReference info = new PointerByReference();
        if (call(session, SESSION_GET_PLAYBACK_INFO, info) < 0 || info.getValue() == null) return -1;
        try {
            IntByReference status = new IntByReference();
            return call(info.getValue(), PLAYBACK_GET_STATUS, status) < 0 ? -1 : status.getValue();
        } finally {
            release(info.getValue());
        }
    }

    public void close() {
        if (this.manager != null) release(this.manager);
        this.manager = null;
    }

    /** Spotify first; otherwise the playing session, otherwise the first one. */
    private Pointer findSession() {
        PointerByReference listRef = new PointerByReference();
        if (call(this.manager, MANAGER_GET_SESSIONS, listRef) < 0 || listRef.getValue() == null) return null;
        Pointer list = listRef.getValue();
        Pointer best = null;
        int bestScore = -1;
        try {
            IntByReference size = new IntByReference();
            if (call(list, VECTOR_GET_SIZE, size) < 0) return null;
            for (int i = 0; i < size.getValue(); i++) {
                PointerByReference ref = new PointerByReference();
                if (call(list, VECTOR_GET_AT, i, ref) < 0 || ref.getValue() == null) continue;
                Pointer s = ref.getValue();
                int score;
                try {
                    String app = getString(s, SESSION_GET_APP_ID).toLowerCase(Locale.ROOT);
                    boolean spotify = app.contains("spotify");
                    boolean playing = status(s) == STATUS_PLAYING;
                    score = (playing ? 2 : 0) + (spotify ? 4 : 0) + 1;
                } catch (RuntimeException e) {
                    score = -1;
                }
                if (score > bestScore) {
                    if (best != null) release(best);
                    best = s;
                    bestScore = score;
                } else {
                    release(s);
                }
            }
            return best;
        } finally {
            release(list);
        }
    }

    private static Pointer awaitResult(Pointer op) {
        if (op == null) return null;
        try {
            PointerByReference infoRef = new PointerByReference();
            check(call(op, QUERY_INTERFACE, IID_ASYNC_INFO.getPointer(), infoRef), "QueryInterface(IAsyncInfo)");
            Pointer info = infoRef.getValue();
            try {
                long deadline = System.currentTimeMillis() + 2000L;
                IntByReference status = new IntByReference();
                while (true) {
                    check(call(info, ASYNC_INFO_GET_STATUS, status), "get_Status");
                    if (status.getValue() == 1) break; // completed
                    if (status.getValue() != 0 || System.currentTimeMillis() > deadline) return null; // error / cancelled / timed out
                    Thread.sleep(5L);
                }
            } finally {
                release(info);
            }
            PointerByReference result = new PointerByReference();
            check(call(op, ASYNC_OP_GET_RESULTS, result), "GetResults");
            return result.getValue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } finally {
            release(op);
        }
    }

    private static String getString(Pointer obj, int slot) {
        PointerByReference h = new PointerByReference();
        check(call(obj, slot, h), "get string " + slot);
        if (h.getValue() == null) return "";
        try {
            IntByReference len = new IntByReference();
            Pointer chars = (Pointer) combase.getFunction("WindowsGetStringRawBuffer").invoke(Pointer.class, new Object[]{h.getValue(), len});
            return chars == null || len.getValue() <= 0 ? "" : new String(chars.getCharArray(0L, len.getValue())).trim();
        } finally {
            combase.getFunction("WindowsDeleteString").invokeInt(new Object[]{h.getValue()});
        }
    }

    private static long getLong(Pointer obj, int slot) {
        LongByReference v = new LongByReference();
        check(call(obj, slot, v), "get long " + slot);
        return v.getValue();
    }

    private static int call(Pointer obj, int slot, Object... args) {
        Pointer vtable = obj.getPointer(0L);
        Function method = Function.getFunction(vtable.getPointer((long) slot * Native.POINTER_SIZE));
        Object[] full = new Object[args.length + 1];
        full[0] = obj;
        System.arraycopy(args, 0, full, 1, args.length);
        return method.invokeInt(full);
    }

    private static void check(int hresult, String what) {
        if (hresult < 0) throw new IllegalStateException(what + " failed: 0x" + Integer.toHexString(hresult));
    }

    private static void release(Pointer obj) {
        if (obj == null) return;
        try {
            call(obj, RELEASE);
        } catch (Throwable ignored) {
        }
    }
}
