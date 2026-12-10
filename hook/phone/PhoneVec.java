package hook.phone;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.class_310;

/**
 * The phone's icons as vector drawings (a 24 x 24 box). Each one is rendered anti-aliased at exactly the pixel size it
 * is shown at and cached, so symbols stay perfectly clean at every phone size instead of being 8 x 8 pixel blocks.
 * Plain icons are white and get tinted when drawn; chess pieces and reactions bring their own colours.
 */
final class PhoneVec {
    private PhoneVec() {
    }

    private interface Art {
        void draw(Graphics2D g);
    }

    private static final Map<String, Art> ART = new HashMap<>();
    private static final Set<String> OWN_COLOURS = new HashSet<>();
    private static final LinkedHashMap<String, PhoneGfx.Tex> CACHE = new LinkedHashMap<>(64, 0.75f, true);
    private static int ids;

    static boolean has(String name) {
        return name != null && ART.containsKey(name);
    }

    /** The icon as a texture exactly {@code px} pixels square (a cached size while new ones are being made). */
    static PhoneGfx.Tex tex(String name, int px) {
        px = Math.max(2, Math.min(512, px));
        String key = name + "@" + px;
        synchronized (CACHE) {
            PhoneGfx.Tex t = CACHE.get(key);
            if (t != null) return t;
        }
        if (!PhoneGfx.spend()) {
            // too many new sizes at once (the phone is growing): the closest one that is there, scaled
            PhoneGfx.Tex best = null;
            synchronized (CACHE) {
                for (Map.Entry<String, PhoneGfx.Tex> e : CACHE.entrySet()) {
                    if (!e.getKey().startsWith(name + "@")) continue;
                    if (best == null || Math.abs(e.getValue().w() - px) < Math.abs(best.w() - px)) best = e.getValue();
                }
            }
            return best;
        }
        PhoneGfx.Tex t = PhoneGfx.upload("phone_vec/" + (ids++), render(name, px));
        synchronized (CACHE) {
            CACHE.put(key, t);
            while (CACHE.size() > 420) {
                String eldest = CACHE.keySet().iterator().next();
                PhoneGfx.Tex old = CACHE.remove(eldest);
                if (old != null) class_310.method_1551().method_1531().method_4615(old.id());
            }
        }
        return t;
    }

    static BufferedImage render(String name, int px) {
        BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Art a = ART.get(name);
        if (a == null) return img;
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
        g.scale(px / 24.0, px / 24.0);
        g.setColor(Color.WHITE);
        a.draw(g);
        g.dispose();
        return img;
    }

    // ------------------------------------------------------------------ helpers

    static BasicStroke stroke(float w) {
        return new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    static Shape rr(float x, float y, float w, float h, float r) {
        return new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2);
    }

    static Shape circ(float cx, float cy, float r) {
        return new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2);
    }

    static Path2D.Float poly(float... p) {
        Path2D.Float path = new Path2D.Float();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i + 1 < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        return path;
    }

    static Path2D.Float closed(float... p) {
        Path2D.Float path = poly(p);
        path.closePath();
        return path;
    }

    static void line(Graphics2D g, float w, float... p) {
        g.setStroke(stroke(w));
        g.draw(poly(p));
    }

    /** Head and shoulders of a person: a circle and the top half of an ellipse. */
    static Area person(float cx, float headY, float headR, float bodyW, float bodyTop, float bodyH) {
        Area a = new Area(circ(cx, headY, headR));
        Area body = new Area(new Ellipse2D.Float(cx - bodyW / 2, bodyTop, bodyW, bodyH * 2));
        body.intersect(new Area(new Rectangle2D.Float(cx - bodyW / 2, bodyTop, bodyW, bodyH)));
        a.add(body);
        return a;
    }

    private static final Pattern TOKEN = Pattern.compile("[MmLlHhVvCcSsQqZz]|[+-]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][+-]?\\d+)?");

    /** A small SVG path reader (M L H V C S Q Z, absolute and relative). */
    static Path2D.Float svg(String d) {
        Path2D.Float p = new Path2D.Float(Path2D.WIND_NON_ZERO);
        Matcher m = TOKEN.matcher(d);
        java.util.List<String> t = new java.util.ArrayList<>();
        while (m.find()) t.add(m.group());
        int i = 0;
        char cmd = 'M';
        float x = 0, y = 0, sx = 0, sy = 0, lcx = 0, lcy = 0;
        char last = ' ';
        while (i < t.size()) {
            String s = t.get(i);
            if (Character.isLetter(s.charAt(0))) {
                cmd = s.charAt(0);
                i++;
                if (cmd == 'Z' || cmd == 'z') {
                    p.closePath();
                    x = sx;
                    y = sy;
                    last = cmd;
                    continue;
                }
            }
            boolean rel = Character.isLowerCase(cmd);
            float ox = rel ? x : 0, oy = rel ? y : 0;
            switch (Character.toUpperCase(cmd)) {
                case 'M' -> {
                    x = ox + Float.parseFloat(t.get(i++));
                    y = oy + Float.parseFloat(t.get(i++));
                    p.moveTo(x, y);
                    sx = x;
                    sy = y;
                    cmd = rel ? 'l' : 'L';
                }
                case 'L' -> {
                    x = ox + Float.parseFloat(t.get(i++));
                    y = oy + Float.parseFloat(t.get(i++));
                    p.lineTo(x, y);
                }
                case 'H' -> {
                    x = ox + Float.parseFloat(t.get(i++));
                    p.lineTo(x, y);
                }
                case 'V' -> {
                    y = oy + Float.parseFloat(t.get(i++));
                    p.lineTo(x, y);
                }
                case 'C' -> {
                    float x1 = ox + Float.parseFloat(t.get(i++)), y1 = oy + Float.parseFloat(t.get(i++));
                    float x2 = ox + Float.parseFloat(t.get(i++)), y2 = oy + Float.parseFloat(t.get(i++));
                    x = ox + Float.parseFloat(t.get(i++));
                    y = oy + Float.parseFloat(t.get(i++));
                    p.curveTo(x1, y1, x2, y2, x, y);
                    lcx = x2;
                    lcy = y2;
                }
                case 'S' -> {
                    boolean prevC = "CcSs".indexOf(last) >= 0;
                    float x1 = prevC ? 2 * x - lcx : x, y1 = prevC ? 2 * y - lcy : y;
                    float x2 = ox + Float.parseFloat(t.get(i++)), y2 = oy + Float.parseFloat(t.get(i++));
                    x = ox + Float.parseFloat(t.get(i++));
                    y = oy + Float.parseFloat(t.get(i++));
                    p.curveTo(x1, y1, x2, y2, x, y);
                    lcx = x2;
                    lcy = y2;
                }
                case 'Q' -> {
                    float x1 = ox + Float.parseFloat(t.get(i++)), y1 = oy + Float.parseFloat(t.get(i++));
                    x = ox + Float.parseFloat(t.get(i++));
                    y = oy + Float.parseFloat(t.get(i++));
                    p.quadTo(x1, y1, x, y);
                }
                default -> i++;
            }
            last = cmd;
        }
        return p;
    }

    private static final String CALL = "M6.62 10.79c1.44 2.83 3.76 5.14 6.59 6.59l2.2-2.2c.27-.27.67-.36 1.02-.24 1.12.37 2.33.57 3.57.57.55 0 1 .45 1 1V20c0 .55-.45 1-1 1-9.39 0-17-7.61-17-17 0-.55.45-1 1-1h3.5c.55 0 1 .45 1 1 0 1.25.2 2.45.57 3.57.11.35.03.74-.25 1.02l-2.2 2.2z";
    private static final String HEART = "M12 20.6C6.2 16.2 2.6 12.9 2.6 8.8 2.6 6 4.8 3.8 7.5 3.8c1.8 0 3.4 1 4.5 2.5 1.1-1.5 2.7-2.5 4.5-2.5 2.7 0 4.9 2.2 4.9 5 0 4.1-3.6 7.4-9.4 11.8z";

    static Shape heart() {
        return svg(HEART);
    }

    static Area mic() {
        Area a = new Area(rr(8.6f, 2.6f, 6.8f, 11.6f, 3.4f));
        a.add(new Area(stroke(2f).createStrokedShape(new Arc2D.Float(5.4f, 4.6f, 13.2f, 13.2f, 180, 180, Arc2D.OPEN))));
        a.add(new Area(stroke(2f).createStrokedShape(new Line2D.Float(12, 18, 12, 21))));
        a.add(new Area(stroke(2f).createStrokedShape(new Line2D.Float(8.8f, 21, 15.2f, 21))));
        return a;
    }

    static Area speakerBody() {
        return new Area(closed(3.2f, 9.2f, 7.4f, 9.2f, 12.6f, 4.8f, 12.6f, 19.2f, 7.4f, 14.8f, 3.2f, 14.8f));
    }

    static Area gear(float teeth, float rOut, float rBody, float rHole) {
        Area a = new Area(circ(12, 12, rBody));
        for (int i = 0; i < teeth; i++) {
            Shape tooth = rr(10.4f, 12 - rOut, 3.2f, 4.2f, 0.9f);
            a.add(new Area(AffineTransform.getRotateInstance(Math.PI * 2 * i / teeth, 12, 12).createTransformedShape(tooth)));
        }
        a.subtract(new Area(circ(12, 12, rHole)));
        return a;
    }

    // ------------------------------------------------------------------ the icons

    static {
        ART.put("back", g -> line(g, 2.7f, 15.2f, 4.6f, 7.8f, 12, 15.2f, 19.4f));
        ART.put("next", g -> line(g, 2.7f, 8.8f, 4.6f, 16.2f, 12, 8.8f, 19.4f));
        ART.put("down", g -> line(g, 2.7f, 4.8f, 8.8f, 12, 16.2f, 19.2f, 8.8f));
        ART.put("up", g -> line(g, 2.7f, 4.8f, 15.2f, 12, 7.8f, 19.2f, 15.2f));
        ART.put("plus", g -> {
            line(g, 2.6f, 12, 4.6f, 12, 19.4f);
            line(g, 2.6f, 4.6f, 12, 19.4f, 12);
        });
        ART.put("minus", g -> line(g, 2.6f, 4.6f, 12, 19.4f, 12));
        ART.put("send", g -> {
            line(g, 2.7f, 12, 19.6f, 12, 5.2f);
            line(g, 2.7f, 5.8f, 11.2f, 12, 5, 18.2f, 11.2f);
        });
        ART.put("check", g -> line(g, 2.8f, 4.6f, 12.6f, 9.6f, 17.6f, 19.6f, 6.6f));
        ART.put("x", g -> {
            line(g, 2.6f, 6, 6, 18, 18);
            line(g, 2.6f, 18, 6, 6, 18);
        });
        ART.put("phone", g -> g.fill(AffineTransform.getTranslateInstance(0.2, 0).createTransformedShape(svg(CALL))));
        ART.put("end", g -> {
            AffineTransform t = AffineTransform.getRotateInstance(Math.toRadians(135), 12, 12);
            t.translate(12, 12);
            t.scale(0.98, 0.98);
            t.translate(-12, -12);
            g.fill(t.createTransformedShape(svg(CALL)));
        });
        ART.put("video", g -> {
            g.fill(rr(2.2f, 6, 13.8f, 12, 2.6f));
            g.fill(closed(17.2f, 10.4f, 21.8f, 7.2f, 21.8f, 16.8f, 17.2f, 13.6f));
        });
        ART.put("photo", g -> {
            Area a = new Area(rr(2.2f, 6.4f, 19.6f, 14, 3.2f));
            a.add(new Area(rr(7.8f, 3.8f, 8.4f, 4.6f, 1.6f)));
            a.subtract(new Area(circ(12, 13.2f, 5)));
            a.add(new Area(circ(12, 13.2f, 3)));
            g.fill(a);
        });
        ART.put("mic", g -> g.fill(mic()));
        ART.put("micoff", g -> {
            Area a = mic();
            a.subtract(new Area(new BasicStroke(4.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(new Line2D.Float(4, 3.4f, 20, 20.6f))));
            a.add(new Area(stroke(2.1f).createStrokedShape(new Line2D.Float(4, 3.4f, 20, 20.6f))));
            g.fill(a);
        });
        ART.put("trash", g -> {
            line(g, 2f, 4.2f, 6.6f, 19.8f, 6.6f);
            g.setStroke(stroke(2f));
            g.draw(closed(9.2f, 6.4f, 9.2f, 3.6f, 14.8f, 3.6f, 14.8f, 6.4f));
            g.draw(closed(6.2f, 7, 7.2f, 20.4f, 16.8f, 20.4f, 17.8f, 7));
            line(g, 1.8f, 10.2f, 10.6f, 10.2f, 16.6f);
            line(g, 1.8f, 13.8f, 10.6f, 13.8f, 16.6f);
        });
        Art people = g -> {
            Area front = person(9.2f, 8.2f, 3.7f, 13, 13.6f, 8.4f);
            Area back = person(16.6f, 8.8f, 3.1f, 10.4f, 14.4f, 7.2f);
            back.subtract(new Area(new BasicStroke(3f).createStrokedShape(front)));
            back.subtract(front);
            g.fill(back);
            g.fill(front);
        };
        ART.put("people", people);
        ART.put("group", people);
        ART.put("person", g -> g.fill(person(12, 8, 4.4f, 16, 14.2f, 8.6f)));
        ART.put("flip", g -> {
            g.setStroke(stroke(2.1f));
            g.draw(new Arc2D.Float(4.6f, 4.6f, 14.8f, 14.8f, 32, 126, Arc2D.OPEN));
            g.draw(new Arc2D.Float(4.6f, 4.6f, 14.8f, 14.8f, 212, 126, Arc2D.OPEN));
            g.fill(closed(15.4f, 8.4f, 21, 8.4f, 18.2f, 12));
            g.fill(closed(3, 15.6f, 8.6f, 15.6f, 5.8f, 12));
        });
        ART.put("mute", g -> {
            g.fill(speakerBody());
            line(g, 2f, 15.6f, 9.4f, 20.6f, 14.6f);
            line(g, 2f, 20.6f, 9.4f, 15.6f, 14.6f);
        });
        ART.put("speaker", g -> {
            g.fill(speakerBody());
            g.setStroke(stroke(2f));
            g.draw(new Arc2D.Float(10.2f, 8, 8, 8, -48, 96, Arc2D.OPEN));
            g.draw(new Arc2D.Float(7.4f, 4.2f, 15.6f, 15.6f, -50, 100, Arc2D.OPEN));
        });
        ART.put("lock", g -> {
            g.setStroke(stroke(2.2f));
            g.draw(new Arc2D.Float(8, 3.2f, 8, 9, 0, 180, Arc2D.OPEN));
            line(g, 2.2f, 8, 7.7f, 8, 11.4f);
            line(g, 2.2f, 16, 7.7f, 16, 11.4f);
            Area body = new Area(rr(4.8f, 10.6f, 14.4f, 10.6f, 2.6f));
            body.subtract(new Area(circ(12, 15.2f, 1.5f)));
            body.subtract(new Area(rr(11.3f, 15.4f, 1.4f, 3, 0.6f)));
            g.fill(body);
        });
        ART.put("grid", g -> {
            for (int i = 0; i < 9; i++) g.fill(rr(3.8f + (i % 3) * 6.2f, 3.8f + (i / 3) * 6.2f, 4.2f, 4.2f, 1.2f));
        });
        ART.put("heart", g -> g.fill(heart()));
        ART.put("star", g -> {
            Path2D.Float p = new Path2D.Float();
            for (int i = 0; i < 10; i++) {
                double a = -Math.PI / 2 + i * Math.PI / 5;
                float r = i % 2 == 0 ? 9.6f : 4.2f;
                float px = (float) (12 + Math.cos(a) * r), py = (float) (12.8 + Math.sin(a) * r);
                if (i == 0) p.moveTo(px, py);
                else p.lineTo(px, py);
            }
            p.closePath();
            g.setStroke(stroke(1.4f));
            g.fill(p);
            g.draw(p);
        });
        ART.put("gear", g -> g.fill(gear(8, 10.2f, 7.4f, 3.1f)));
        ART.put("bell", g -> {
            g.fill(svg("M12 2.8c-3.6 0-5.8 2.7-5.8 6.4v4.3l-1.9 3.1c-.4.6.1 1.3.8 1.3h13.8c.7 0 1.2-.7.8-1.3l-1.9-3.1V9.2c0-3.7-2.2-6.4-5.8-6.4z"));
            g.fill(new Arc2D.Float(9.6f, 16.6f, 4.8f, 4.8f, 180, 180, Arc2D.CHORD));
        });
        ART.put("moon", g -> {
            Area a = new Area(circ(11.6f, 12.4f, 8.6f));
            a.subtract(new Area(circ(16.4f, 8.2f, 7.2f)));
            g.fill(a);
        });
        ART.put("sun", g -> {
            g.fill(circ(12, 12, 4.3f));
            g.setStroke(stroke(2f));
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                g.draw(new Line2D.Double(12 + Math.cos(a) * 6.9, 12 + Math.sin(a) * 6.9, 12 + Math.cos(a) * 9.4, 12 + Math.sin(a) * 9.4));
            }
        });
        ART.put("info", g -> {
            g.setStroke(stroke(2f));
            g.draw(circ(12, 12, 9.2f));
            g.fill(circ(12, 7.7f, 1.35f));
            line(g, 2.3f, 12, 11.2f, 12, 16.8f);
        });
        ART.put("hand", g -> {
            Area a = new Area(rr(6.4f, 10.4f, 12, 11, 4.2f));
            a.add(new Area(rr(6.6f, 5.4f, 2.7f, 9, 1.35f)));
            a.add(new Area(rr(9.7f, 3.2f, 2.7f, 10, 1.35f)));
            a.add(new Area(rr(12.8f, 3.8f, 2.7f, 10, 1.35f)));
            a.add(new Area(rr(15.9f, 5.6f, 2.6f, 9, 1.3f)));
            a.add(new Area(AffineTransform.getRotateInstance(Math.toRadians(-38), 5.2, 13.4).createTransformedShape(rr(3.9f, 9.6f, 2.7f, 7.4f, 1.35f))));
            g.fill(a);
        });
        ART.put("font", g -> {
            line(g, 2.2f, 2.8f, 19.4f, 7.8f, 4.8f, 12.8f, 19.4f);
            line(g, 2f, 4.8f, 14.4f, 10.8f, 14.4f);
            g.setStroke(stroke(2f));
            g.draw(circ(17.6f, 15.8f, 3));
            line(g, 2f, 20.6f, 12.4f, 20.6f, 19.4f);
        });
        ART.put("pin", g -> {
            Area a = new Area(svg("M12 21.6c-.4 0-7.2-7-7.2-12.2 0-4 3.2-7.2 7.2-7.2s7.2 3.2 7.2 7.2c0 5.2-6.8 12.2-7.2 12.2z"));
            a.subtract(new Area(circ(12, 9.4f, 2.7f)));
            g.fill(a);
        });
        ART.put("target", g -> {
            g.setStroke(stroke(2f));
            g.draw(circ(12, 12, 6.6f));
            g.fill(circ(12, 12, 2.6f));
            line(g, 2f, 12, 2.2f, 12, 5.2f);
            line(g, 2f, 12, 18.8f, 12, 21.8f);
            line(g, 2f, 2.2f, 12, 5.2f, 12);
            line(g, 2f, 18.8f, 12, 21.8f, 12);
        });
        ART.put("list", g -> {
            for (int i = 0; i < 3; i++) {
                g.fill(circ(5, 6 + i * 6, 1.5f));
                line(g, 2.2f, 9.2f, 6 + i * 6, 20, 6 + i * 6);
            }
        });
        ART.put("share", g -> {
            line(g, 2f, 8.4f, 9.6f, 6.4f, 9.6f, 6.4f, 20.6f, 17.6f, 20.6f, 17.6f, 9.6f, 15.6f, 9.6f);
            line(g, 2.1f, 12, 3.4f, 12, 14.2f);
            line(g, 2.1f, 8.4f, 6.8f, 12, 3.2f, 15.6f, 6.8f);
        });
        ART.put("search", g -> {
            g.setStroke(stroke(2.4f));
            g.draw(circ(10.4f, 10.4f, 6.2f));
            line(g, 2.8f, 15.1f, 15.1f, 20.2f, 20.2f);
        });
        ART.put("keys", g -> {
            g.setStroke(stroke(1.8f));
            g.draw(rr(2.4f, 5.8f, 19.2f, 12.6f, 2.6f));
            for (int r = 0; r < 2; r++) for (int c = 0; c < 5; c++) g.fill(rr(5 + c * 3.2f, 8.6f + r * 3, 1.9f, 1.9f, 0.5f));
            g.fill(rr(8.2f, 14.8f, 7.6f, 1.6f, 0.8f));
        });
        ART.put("play", g -> {
            Path2D.Float p = closed(8, 5, 19.6f, 12, 8, 19);
            g.setStroke(stroke(1.6f));
            g.fill(p);
            g.draw(p);
        });
        ART.put("pause", g -> {
            g.fill(rr(6.2f, 4.8f, 4.2f, 14.4f, 1.3f));
            g.fill(rr(13.6f, 4.8f, 4.2f, 14.4f, 1.3f));
        });
        ART.put("stop", g -> g.fill(rr(5.8f, 5.8f, 12.4f, 12.4f, 2.4f)));
        ART.put("reply", g -> g.fill(svg("M10 4.8 3.2 11.2 10 17.6v-3.9c4.8 0 8.4 1.5 10.8 5.1-.6-5.3-3.9-9.6-10.8-10.3z")));
        ART.put("smile", g -> {
            g.setStroke(stroke(1.9f));
            g.draw(circ(12, 12, 9.2f));
            g.fill(circ(8.9f, 9.8f, 1.35f));
            g.fill(circ(15.1f, 9.8f, 1.35f));
            g.draw(new Arc2D.Float(7.6f, 8.6f, 8.8f, 8, 200, 140, Arc2D.OPEN));
        });
        ART.put("edit", g -> {
            g.fill(closed(4, 20, 4.7f, 16.2f, 15.3f, 5.6f, 18.4f, 8.7f, 7.8f, 19.3f));
            g.fill(AffineTransform.getRotateInstance(Math.toRadians(45), 18.2, 5.8).createTransformedShape(rr(16.4f, 3.6f, 3.6f, 4.4f, 1)));
        });
        ART.put("wave", g -> {
            float[] h = {4, 9, 14, 7, 12, 5, 10, 6};
            for (int i = 0; i < h.length; i++) g.fill(rr(2.8f + i * 2.5f, 12 - h[i] / 2, 1.6f, h[i], 0.8f));
        });
        ART.put("leave", g -> {
            line(g, 2f, 10, 4, 5, 4, 5, 20, 10, 20);
            line(g, 2.2f, 9.6f, 12, 20, 12);
            line(g, 2.2f, 16.2f, 8.2f, 20, 12, 16.2f, 15.8f);
        });

        // ---------------------------------------------------------- reactions (own colours)
        reaction("r_heart", g -> {
            g.setPaint(new GradientPaint(0, 3, new Color(0xFF5A7A), 0, 21, new Color(0xF0183D)));
            g.fill(heart());
        });
        reaction("r_like", g -> {
            g.setPaint(new GradientPaint(0, 2, new Color(0x4C9BFF), 0, 22, new Color(0x1765E8)));
            g.fill(circ(12, 12, 10.6f));
            g.setColor(Color.WHITE);
            g.fill(rr(6.2f, 11, 2.8f, 7.4f, 0.8f));
            g.fill(svg("M10.2 11.2l2.3-4.9c.4-.9 1.9-.6 1.9.5V10h2.8c.9 0 1.5.8 1.3 1.6l-1.2 5.3c-.2.8-.8 1.3-1.6 1.3h-5.5z"));
        });
        reaction("r_haha", g -> {
            face(g);
            g.setColor(new Color(0x5A3A06));
            line(g, 1.5f, 7, 10.2f, 8.8f, 8.4f, 10.6f, 10.2f);
            line(g, 1.5f, 13.4f, 10.2f, 15.2f, 8.4f, 17, 10.2f);
            g.fill(svg("M6.6 12.8h10.8c0 3.5-2.4 5.8-5.4 5.8s-5.4-2.3-5.4-5.8z"));
            g.setColor(new Color(0xFF6B6B));
            g.fill(new Arc2D.Float(9.4f, 14.6f, 5.2f, 5, 200, 140, Arc2D.CHORD));
        });
        reaction("r_wow", g -> {
            face(g);
            g.setColor(new Color(0x5A3A06));
            g.fill(new Ellipse2D.Float(7.4f, 7.4f, 2.6f, 3.6f));
            g.fill(new Ellipse2D.Float(14, 7.4f, 2.6f, 3.6f));
            g.fill(new Ellipse2D.Float(9.6f, 12.6f, 4.8f, 6));
        });
        reaction("r_sad", g -> {
            face(g);
            g.setColor(new Color(0x5A3A06));
            g.fill(circ(8.6f, 10.4f, 1.4f));
            g.fill(circ(15.4f, 10.4f, 1.4f));
            line(g, 1.3f, 6.4f, 7.6f, 9.6f, 6.6f);
            line(g, 1.3f, 17.6f, 7.6f, 14.4f, 6.6f);
            g.setStroke(stroke(1.6f));
            g.draw(svg("M8.4 17c1.1-1.6 2.3-2.2 3.6-2.2s2.5.6 3.6 2.2"));
            g.setColor(new Color(0x4FB3FF));
            g.fill(svg("M17.4 11.6c.8 1.4 1.6 2.4 1.6 3.3 0 .9-.7 1.6-1.6 1.6s-1.6-.7-1.6-1.6c0-.9.8-1.9 1.6-3.3z"));
        });
        reaction("r_fire", g -> {
            g.setPaint(new GradientPaint(0, 3, new Color(0xFFA51F), 0, 21, new Color(0xFF3D17)));
            g.fill(svg("M12 2.6c1.2 3.4 5.8 5.6 5.8 11 0 3.9-2.7 7-5.8 7s-5.8-2.7-5.8-6.2c0-2.9 1.7-4.3 2.7-5.9.4 1.8 1.2 2.6 2 3-.2-3.2.2-6.2 1.1-8.9z"));
            g.setPaint(new GradientPaint(0, 11, new Color(0xFFE873), 0, 20, new Color(0xFFB21F)));
            g.fill(svg("M12 11.2c1 1.8 2.9 2.8 2.9 5.2 0 1.8-1.3 3.1-2.9 3.1s-2.8-1.2-2.8-2.8c0-1.6 1.2-2.4 1.8-3.6.4.8.8 1.2 1.2 1.4-.2-1-.4-2.2-.2-3.3z"));
        });

        // ---------------------------------------------------------- chess pieces (own colours, white > 0, black < 0)
        for (int pc = 1; pc <= 6; pc++) {
            final int k = pc;
            reaction("pc" + pc, g -> piece(g, k, true));
            reaction("pc-" + pc, g -> piece(g, k, false));
        }
    }

    private static void reaction(String name, Art a) {
        ART.put(name, a);
        OWN_COLOURS.add(name);
    }

    static boolean ownColours(String name) {
        return OWN_COLOURS.contains(name);
    }

    private static void face(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 2, new Color(0xFFE25C), 0, 22, new Color(0xFFB423)));
        g.fill(circ(12, 12, 10.4f));
    }

    // ------------------------------------------------------------------ chess pieces

    private static void piece(Graphics2D g, int type, boolean white) {
        Area body = new Area();
        java.util.List<Shape> details = new java.util.ArrayList<>();
        Shape base = rr(5, 18.3f, 14, 3.1f, 1.3f);
        switch (type) {
            case 1 -> { // pawn
                body.add(new Area(circ(12, 7.2f, 3.4f)));
                body.add(new Area(rr(8.4f, 10.6f, 7.2f, 1.9f, 0.95f)));
                body.add(new Area(svg("M9.5 12.2c.2 2.7-1.1 4.5-2.5 6.3h10c-1.4-1.8-2.7-3.6-2.5-6.3z")));
            }
            case 2 -> { // knight
                body.add(new Area(svg("M7.8 18.5c.1-2.9 1.4-4.7 3.4-6.2-1.5.2-2.9 1-4 2.1-1.3-.2-2.1-1.2-1.7-2.5 1-2.5 2.9-4.6 4.6-6.1L9.9 3.4l2.2 1.6c3.8 0 6.6 3.3 6.6 7.8 0 2.4-.6 4.1-1.4 5.7z")));
                details.add(circ(11.4f, 8.6f, 0.85f));
                details.add(new Line2D.Float(14.2f, 6.6f, 16.6f, 10.6f));
            }
            case 3 -> { // bishop
                body.add(new Area(circ(12, 3.5f, 1.4f)));
                body.add(new Area(svg("M12 4.6c3.3 2.4 4.2 5.1 3.1 7.3-.6 1.2-1.7 1.8-3.1 1.8s-2.5-.6-3.1-1.8c-1.1-2.2-.2-4.9 3.1-7.3z")));
                body.add(new Area(rr(8.8f, 13.1f, 6.4f, 1.8f, 0.9f)));
                body.add(new Area(svg("M10 14.7c0 1.6-1 2.8-2.4 3.8h8.8c-1.4-1-2.4-2.2-2.4-3.8z")));
                details.add(new Line2D.Float(13.4f, 6.8f, 11.4f, 9.4f));
            }
            case 4 -> { // rook
                body.add(new Area(svg("M6.9 3.8h2.5v1.9H11V3.8h2v1.9h1.6V3.8h2.5v4.5l-1.5 1.4v6.1l1.6 2.7H6.8l1.6-2.7V9.7L6.9 8.3z")));
                details.add(new Line2D.Float(8.6f, 9.7f, 15.4f, 9.7f));
                details.add(new Line2D.Float(8.6f, 15.8f, 15.4f, 15.8f));
            }
            case 5 -> { // queen
                body.add(new Area(closed(5.6f, 7.8f, 8.6f, 13.6f, 9.4f, 6.6f, 12, 13, 14.6f, 6.6f, 15.4f, 13.6f, 18.4f, 7.8f, 16.6f, 15.6f, 7.4f, 15.6f)));
                float[][] balls = {{5.6f, 7.1f}, {9.4f, 5.8f}, {12, 4.7f}, {14.6f, 5.8f}, {18.4f, 7.1f}};
                for (float[] b : balls) body.add(new Area(circ(b[0], b[1], 1.45f)));
                body.add(new Area(closed(7.4f, 15.4f, 16.6f, 15.4f, 17.3f, 18.6f, 6.7f, 18.6f)));
                details.add(new Line2D.Float(7.6f, 15.6f, 16.4f, 15.6f));
            }
            default -> { // king
                body.add(new Area(rr(11.1f, 1.8f, 1.8f, 5.6f, 0.5f)));
                body.add(new Area(rr(9.4f, 3.3f, 5.2f, 1.8f, 0.5f)));
                body.add(new Area(svg("M12 7.1c2.6 0 4.6.9 5.2 2.4l-1.5 6.1H8.3L6.8 9.5c.6-1.5 2.6-2.4 5.2-2.4z")));
                body.add(new Area(closed(8.3f, 15.4f, 15.7f, 15.4f, 16.9f, 18.6f, 7.1f, 18.6f)));
                details.add(new Line2D.Float(8.4f, 15.6f, 15.6f, 15.6f));
            }
        }
        body.add(new Area(base));
        Color fill = white ? new Color(0xF8F5EE) : new Color(0x34363E);
        Color fillLow = white ? new Color(0xDCD6CA) : new Color(0x1E1F24);
        Color line = white ? new Color(0x2A2B31) : new Color(0x0B0C0F);
        Color detail = white ? new Color(0x2A2B31) : new Color(0x8A8D98);
        g.setPaint(new GradientPaint(0, 3, fill, 0, 21, fillLow));
        g.fill(body);
        g.setColor(line);
        g.setStroke(stroke(1.25f));
        g.draw(body);
        g.setColor(detail);
        g.setStroke(stroke(1.05f));
        for (Shape d : details) {
            if (d instanceof Ellipse2D) g.fill(d);
            else g.draw(d);
        }
    }
}
