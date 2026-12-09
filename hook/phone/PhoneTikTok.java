package hook.phone;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * TikTok on the Hook Phone: opens the real tiktok.com in a phone-sized app window of the browser installed on this PC
 * (Edge / Chrome / Brave). The sign-in happens on tiktok.com itself inside that browser, so HookVisuals never sees
 * passwords, cookies or the feed; there is no remote-debugging port and no script injection. The window uses its own
 * browser profile under %LOCALAPPDATA%\HookVisuals so the login is kept but separate from everything else.
 */
final class PhoneTikTok {
    static volatile String problem;
    private static Process process;

    private PhoneTikTok() {
    }

    static synchronized boolean isOpen() {
        return process != null && process.isAlive();
    }

    static synchronized void open() {
        if (isOpen()) return;
        problem = null;
        String browser = hook.utils.BrowserWindow.browserPath();
        if (browser == null) {
            problem = "Needs Microsoft Edge, Chrome or Brave installed";
            return;
        }
        try {
            String base = System.getenv("LOCALAPPDATA");
            Path profile = base == null ? Path.of(System.getProperty("user.home"), ".hookvisuals", "tiktok-window") : Path.of(base, "HookVisuals", "tiktok-window");
            Files.createDirectories(profile);
            List<String> cmd = new ArrayList<>();
            cmd.add(browser);
            cmd.add("--app=https://www.tiktok.com/foryou");
            cmd.add("--new-window");
            cmd.add("--window-size=440,860");
            cmd.add("--user-data-dir=" + profile.toAbsolutePath());
            cmd.add("--no-first-run");
            cmd.add("--no-default-browser-check");
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            process = pb.start();
        } catch (Exception e) {
            problem = "Could not open the browser window";
        }
    }

    static synchronized void close() {
        Process p = process;
        process = null;
        if (p == null) return;
        try {
            p.descendants().forEach(ProcessHandle::destroy);
        } catch (Throwable ignored) {
        }
        try {
            p.destroy();
        } catch (Throwable ignored) {
        }
    }
}
