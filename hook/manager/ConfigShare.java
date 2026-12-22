package hook.manager;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Short config codes: the long config code waits sealed on free public relays and players share a short code like
 * "HV-7KX2QM" instead (short enough to type in chat). Only who has the short code can find and open it.
 */
public final class ConfigShare {
    /** "HV-7KX2QM" (also found inside a longer text, e.g. a chat line someone copied). */
    private static final Pattern SHORT = Pattern.compile("(?i)\\bHV-([A-Z2-7]{6})\\b");

    private ConfigShare() {
    }

    /** The short code inside this text ("HV-XXXXXX"), or null. */
    public static String findShort(String text) {
        if (text == null || text.length() > 4000) return null;
        Matcher m = SHORT.matcher(text);
        return m.find() ? "HV-" + m.group(1).toUpperCase(java.util.Locale.ROOT) : null;
    }

    /** Shares a long config code and returns its short code. Blocking: call it off the render thread. */
    public static String upload(String longCode) throws Exception {
        return "HV-" + hook.phone.PhoneLink.shareConfig(longCode);
    }

    /** Fetches the long config code behind a short code. Blocking: call it off the render thread. */
    public static String download(String shortCode) throws Exception {
        String id = shortCode.trim().toUpperCase(java.util.Locale.ROOT).replaceFirst("^HV-", "");
        if (!id.matches("[A-Z2-7]{6}")) throw new IllegalArgumentException("That is not a share code.");
        return hook.phone.PhoneLink.loadConfig(id);
    }
}
