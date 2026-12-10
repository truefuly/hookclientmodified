package hook.phone;

import java.util.List;

/**
 * Keys for the video apps (YouTube, TikTok) that work while you play, with the phone at the side: play / pause,
 * skip, next video, mute, turn sideways. Set in the phone's Settings > Keybinds.
 */
final class PhoneKeys {
    record Action(String id, String label, String hint) {}

    static final List<Action> ACTIONS = List.of(
        new Action("playpause", "Play / Pause", "Press once to pause, again to continue"),
        new Action("forward", "Forward 10 s", "Skips 10 seconds ahead"),
        new Action("back", "Back 10 s", "Goes 10 seconds back"),
        new Action("next", "Next video", "YouTube: next video, TikTok: next clip"),
        new Action("mute", "Mute / Unmute", "Sound off and back on"),
        new Action("rotate", "Turn sideways", "YouTube: full screen sideways and back"));

    private static float mutedFrom = -1f;

    private PhoneKeys() {
    }

    static int key(String id) {
        Integer k = PhoneData.get().settings.keys.get(id);
        return k == null ? -1 : k;
    }

    static void set(String id, int code) {
        PhoneData d = PhoneData.get();
        // one key, one job: the key is taken away from any other action first
        if (code >= 0) d.settings.keys.replaceAll((k, v) -> v != null && v == code ? -1 : v);
        d.settings.keys.put(id, code);
        d.changed();
    }

    /** The action bound to this key, or null. */
    static String actionFor(int code) {
        if (code < 0) return null;
        for (Action a : ACTIONS) if (key(a.id()) == code) return a.id();
        return null;
    }

    /** The video under the finger: the one most in view. */
    private static final String VIDEO = "(()=>{const vs=[...document.querySelectorAll('video')];let best=null,bv=0;"
        + "for(const v of vs){const r=v.getBoundingClientRect();const h=Math.max(0,Math.min(r.bottom,innerHeight)-Math.max(r.top,0));if(h>bv){bv=h;best=v}}return best})()";

    /** Runs the action on the open video app. Returns false when no video app is open. */
    static boolean run(PhoneScreen s, String id) {
        if (s == null || id == null) return false;
        boolean yt = s.app instanceof PhoneApps.YouTube, tt = s.app instanceof PhoneApps.TikTok;
        if (s.app instanceof PhoneApps.Netflix) {
            switch (id) {
                case "playpause" -> PhoneNetflix.playPause();
                case "forward" -> PhoneNetflix.seek(true);
                case "back" -> PhoneNetflix.seek(false);
                case "mute" -> {
                    PhoneData d = PhoneData.get();
                    if (d.settings.volume > 0.001f) {
                        mutedFrom = d.settings.volume;
                        d.settings.volume = 0f;
                    } else {
                        d.settings.volume = mutedFrom > 0.001f ? mutedFrom : 0.8f;
                        mutedFrom = -1f;
                    }
                    d.changed();
                    PhoneNetflix.volume(d.settings.volume);
                }
                default -> {
                }
            }
            return true;
        }
        if (!yt && !tt) return false;
        String js = switch (id) {
            case "playpause" -> "(()=>{const v=" + VIDEO + ";if(!v)return;if(v.paused)v.play();else v.pause()})()";
            case "forward" -> "(()=>{const v=" + VIDEO + ";if(v&&isFinite(v.duration))v.currentTime=Math.min(v.duration-0.3,v.currentTime+10)})()";
            case "back" -> "(()=>{const v=" + VIDEO + ";if(v)v.currentTime=Math.max(0,v.currentTime-10)})()";
            case "next" -> yt ? "(()=>{const b=document.querySelector('button[aria-label*=\"ext\" i],button[aria-label*=\"Nächstes\"],.player-controls-middle-core-buttons button:last-child');"
                + "if(b&&b.offsetParent!==null){b.click();return}const id=new URLSearchParams(location.search).get('v');"
                + "const a=[...document.querySelectorAll('a[href*=\"/watch?v=\"]')].find(x=>!x.href.includes('v='+id));if(a)a.click()})()" : null;
            default -> null;
        };
        switch (id) {
            case "next" -> {
                if (tt) PhoneTikTok.flick(true);
            }
            case "mute" -> {
                PhoneData d = PhoneData.get();
                if (d.settings.volume > 0.001f) {
                    mutedFrom = d.settings.volume;
                    d.settings.volume = 0f;
                } else {
                    d.settings.volume = mutedFrom > 0.001f ? mutedFrom : 0.8f;
                    mutedFrom = -1f;
                }
                d.changed();
                PhoneTikTok.volume(d.settings.volume);
                PhoneYouTube.volume(d.settings.volume);
            }
            case "rotate" -> {
                if (yt) PhoneYouTube.rotate();
            }
            default -> {
            }
        }
        if (js != null) {
            if (yt) PhoneYouTube.run(js);
            else PhoneTikTok.run(js);
        }
        return true;
    }

    /** A readable name for a key code. */
    static String name(int code) {
        if (code < 0) return "None";
        return PhoneHud.keyName(code, "Key " + code);
    }
}
