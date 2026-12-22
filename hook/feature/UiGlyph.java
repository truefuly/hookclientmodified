package hook.feature;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HookVisuals' own pictures for settings, bots and markers: a clear line drawing over a soft area, both in the colour of
 * the theme. Drawn on a 24 x 24 grid: M L Q Z as in SVG, O circle, R rounded box, D dot. "body" parts are the soft area.
 */
public final class UiGlyph {
    private static final Map<String, UiGlyph> ALL = new LinkedHashMap<>();
    private final String name, body, line;
    private final Map<Integer, UiTextureData> soft = new HashMap<>(), sharp = new HashMap<>();

    private UiGlyph(String name, String body, String line) {
        this.name = name;
        this.body = body;
        this.line = line;
    }

    /** The first shape is the body, the rest are details. */
    private static void add(String name, String body, String details) {
        ALL.put(name, new UiGlyph(name, body, body + " " + details));
    }

    /** Null for an unknown name. */
    public static UiGlyph of(String name) {
        return name == null ? null : ALL.get(name);
    }

    UiTextureData body(int size) { return this.tex(size, true); }

    UiTextureData line(int size) { return this.tex(size, false); }

    private UiTextureData tex(int want, boolean area) {
        int size = Math.max(8, Math.min(256, want));
        return (area ? this.soft : this.sharp).computeIfAbsent(size, k -> {
            BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            this.paint(img, area);
            int[] px = img.getRGB(0, 0, size, size, null, 0, size);
            for (int i = 0; i < px.length; i++) px[i] = px[i] & 0xFF000000 | 0xFFFFFF;
            return new UiTextureData("glyph_" + this.name + (area ? "_a_" : "_l_") + size, size, size, px);
        });
    }

    private void paint(BufferedImage img, boolean area) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.scale(img.getWidth() / 24.0, img.getHeight() / 24.0);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(Math.max(1.6f, 28f / img.getWidth()), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([MLQZORD])([^MLQZORD]*)").matcher(area ? this.body : this.line);
        Path2D.Double path = new Path2D.Double();
        while (m.find()) {
            String[] t = m.group(2).trim().split("\\s+");
            double[] v = new double[t[0].isEmpty() ? 0 : t.length];
            for (int i = 0; i < v.length; i++) v[i] = Double.parseDouble(t[i]);
            switch (m.group(1).charAt(0)) {
                case 'M' -> {
                    path.moveTo(v[0], v[1]);
                    for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
                }
                case 'L' -> { for (int i = 0; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]); }
                case 'Q' -> { for (int i = 0; i < v.length; i += 4) path.quadTo(v[i], v[i + 1], v[i + 2], v[i + 3]); }
                case 'Z' -> path.closePath();
                case 'O' -> path.append(new Ellipse2D.Double(v[0] - v[2], v[1] - v[2], v[2] * 2, v[2] * 2), false);
                case 'R' -> path.append(new RoundRectangle2D.Double(v[0], v[1], v[2], v[3], v[4] * 2, v[4] * 2), false);
                default -> g.fill(new Ellipse2D.Double(v[0] - v[2], v[1] - v[2], v[2] * 2, v[2] * 2));
            }
        }
        if (area) g.fill(path);
        else g.draw(path);
        g.dispose();
    }

    static {
        add("chest", "R 3 5 18 14.5 3", "M 3 11 9.5 11 M 14.5 11 21 11 R 9.5 9 5 4.5 1.2");
        add("enderchest", "R 3 5 18 14.5 3", "M 3 10 21 10 M 8.5 14.8 Q 12 11.6 15.5 14.8 Q 12 18 8.5 14.8 D 12 14.8 1.1");
        add("shulker", "M 4 11 Q 4 3.5 12 3.5 Q 20 3.5 20 11 L 20 13 4 13 Z", "M 4.5 16 L 4.5 18.5 Q 4.5 20.5 6.5 20.5 L 17.5 20.5 Q 19.5 20.5 19.5 18.5 L 19.5 16 M 12 7 12 9.5");
        add("barrel", "M 7 3.5 L 17 3.5 Q 21 12 17 20.5 L 7 20.5 Q 3 12 7 3.5 Z", "M 5.2 8.5 18.8 8.5 M 5.2 15.5 18.8 15.5");
        add("hopper", "M 3.5 4 L 20.5 4 20.5 9 14.8 14 14.8 17.5 9.2 20.5 9.2 14 3.5 9 Z", "M 3.5 8 20.5 8");
        add("furnace", "R 4 3 16 18 3", "M 8 7 16 7 M 12 10.5 Q 16 14 14.6 16.8 Q 12 19 9.4 16.8 Q 8.4 14 12 10.5 Z");
        add("cage", "R 3.5 3.5 17 17 3", "M 9.2 3.5 9.2 20.5 M 14.8 3.5 14.8 20.5 M 3.5 9.2 20.5 9.2 M 3.5 14.8 20.5 14.8");
        add("shield", "M 12 2.8 L 20 5.8 20 12 Q 19.5 18 12 21.2 Q 4.5 18 4 12 L 4 5.8 Z", "M 8.5 11.8 11 14.3 15.6 9.5");
        add("totem", "M 8.5 12 L 15.5 12 14.5 19 12 21.2 9.5 19 Z", "O 12 7 3.8 M 8.5 13 3.5 10.5 M 15.5 13 20.5 10.5 D 10.6 7 0.9 D 13.4 7 0.9");
        add("anvil", "M 3.5 5 L 20.5 5 Q 20 10 14.5 11 L 14.5 14.5 18 19.5 6 19.5 9.5 14.5 9.5 11 Q 4 10 3.5 5 Z", "");
        add("spark", "M 12 2.5 Q 13.2 10.8 21.5 12 Q 13.2 13.2 12 21.5 Q 10.8 13.2 2.5 12 Q 10.8 10.8 12 2.5 Z", "");
        add("crystal", "M 12 2.5 L 19 9 12 21.5 5 9 Z", "M 5 9 19 9 M 12 2.5 9 9 12 21.5 M 12 2.5 15 9 12 21.5");
        add("anchor", "R 3.5 3.5 17 17 3.5", "O 12 12 4.3 D 12 12 1.4 M 7 7 7.1 7 M 17 7 17.1 7 M 7 17 7.1 17 M 17 17 17.1 17");
        add("cube", "M 12 2.8 L 20 7.3 20 16.7 12 21.2 4 16.7 4 7.3 Z", "M 4 7.3 12 12 20 7.3 M 12 12 12 21.2");
        add("pearl", "O 12 12 8.8", "M 7.6 13.4 Q 12 9 16.4 13.4 Q 12 17.6 7.6 13.4 Z D 12 13.4 1.2 M 8 7.8 Q 9.6 6.3 11.6 6.1");
        add("wind", "", "M 3 9 L 14 9 Q 18 8.8 17.6 6 Q 16.6 3.4 14.2 4.8 M 3 13 L 18.5 13 Q 21.8 13.4 21 16.2 Q 19.4 18.2 17.4 16.6 M 5 17 L 11 17 Q 14 17.2 13.5 19.6 Q 12.4 21.2 10.8 20.2");
        add("mace", "R 11.5 3 9.5 9.5 3", "M 11.8 12.2 3.5 20.5 M 14.5 7.7 18 7.7 M 16.2 6 16.2 9.5");
        add("trident", "", "M 12 21.5 12 3 M 5.5 4.5 L 5.5 9 Q 6 13.5 12 13.5 Q 18 13.5 18.5 9 L 18.5 4.5 M 10 5 12 2.8 14 5");
        add("spear", "M 12.5 7.5 L 21 3 16.5 11.5 Z", "M 14.3 9.7 3.5 20.5");
        add("axe", "M 10.5 6 Q 14.5 2 19.5 4.5 Q 22 9.5 18 13.5 Q 15.5 9 10.5 6 Z", "M 14.8 9.2 4 20.5");
        add("sword", "M 9 15 L 18.5 5.5 20.5 3.5 20.5 5.5 20 7 11 17 Z", "M 6 12.5 11.5 18 M 8.6 15.4 4 20 M 3 19 5 21");
        add("bow", "M 6 3.5 Q 20.5 3.5 20.5 18 Z", "M 6 3.5 20.5 18 M 3.5 20.5 16 8 M 3.5 16.5 L 3.5 20.5 7.5 20.5");
        add("crossbow", "M 3.5 9.5 Q 12 1.5 20.5 9.5 L 12 14 Z", "M 12 4 12 21.5 M 9.5 18 14.5 18");
        add("head", "R 4.5 4 15 16 4", "D 9 11 1.25 D 15 11 1.25 M 9.3 15.4 Q 12 17.4 14.7 15.4");
        add("friend", "O 9 8 3.8", "M 2.5 20 Q 3 14 9 14 Q 15 14 15.5 20 M 15 4.6 Q 18.4 5.2 18.4 8 Q 18.4 10.6 15.4 11.4 M 18 14.6 Q 21.2 16 21.5 20");
        add("person", "O 12 7.8 4", "M 4.5 20.5 Q 5 14.3 12 14.3 Q 19 14.3 19.5 20.5");
        add("apple", "M 12 7.2 Q 6.5 4.4 4.6 9.8 Q 3.8 15 8.6 20.2 Q 12 21.8 15.4 20.2 Q 20.2 15 19.4 9.8 Q 17.5 4.4 12 7.2 Z", "M 12 7 Q 12 4 14.6 2.6");
        add("potion", "M 10 3 L 14 3 14 8 18.8 16 Q 19.8 21 15 21 L 9 21 Q 4.2 21 5.2 16 L 10 8 Z", "M 8.5 3 15.5 3 M 6.4 14.5 17.6 14.5");
        add("heart", "M 12 20.5 Q 2.8 14.5 2.8 9 Q 3.3 4.3 7.5 4.3 Q 10.4 4.3 12 7.4 Q 13.6 4.3 16.5 4.3 Q 20.7 4.3 21.2 9 Q 21.2 14.5 12 20.5 Z", "");
        add("coin", "O 12 12 9", "M 15 9 Q 12.2 6.6 9.5 8.8 Q 8.8 11.3 12 12 Q 15.4 12.8 14.6 15.2 Q 12 17.5 9 15 M 12 5.6 12 7.2 M 12 16.8 12 18.4");
        add("skull", "M 4.8 11 Q 4.8 3.3 12 3.3 Q 19.2 3.3 19.2 11 Q 19.2 14.6 16.6 16 L 16.6 20.5 7.4 20.5 7.4 16 Q 4.8 14.6 4.8 11 Z", "D 9 11.4 1.7 D 15 11.4 1.7 M 10.6 20.5 10.6 18 M 13.4 20.5 13.4 18");
        add("paw", "M 12 12.3 Q 16.6 13.4 16.8 17.4 Q 16 20.8 12 19.6 Q 8 20.8 7.2 17.4 Q 7.4 13.4 12 12.3 Z", "O 5 11.2 1.8 O 9 6.4 2 O 15 6.4 2 O 19 11.2 1.8");
        add("bone", "M 8.2 13.2 Q 5 11.8 3.8 14.4 Q 3.4 16.8 5.8 17.6 Q 6.4 20.6 9 20.2 Q 11.4 19.2 10.6 15.8 L 15.8 10.6 Q 19.2 11.4 20.2 9 Q 20.6 6.4 17.6 5.8 Q 16.8 3.4 14.4 3.8 Q 11.8 5 13.2 8.2 Z", "");
        add("tag", "M 3 12.8 L 12 3.8 20.2 3.8 20.2 12 11.2 21 Z", "O 16 8 1.4");
        add("frame", "R 3.5 3.5 17 17 3", "R 7.6 7.6 8.8 8.8 1.2");
        add("stand", "O 12 5 2.2", "M 12 7.2 12 18 M 6 10 18 10 M 7 20.8 17 20.8 M 12 18 7 20.8 M 12 18 17 20.8");
        add("armor", "M 8 3.5 Q 12 7.2 16 3.5 L 21.2 6.5 19 11.4 17 10.8 17 20.5 7 20.5 7 10.8 5 11.4 2.8 6.5 Z", "");
        add("wings", "M 12 5.5 Q 7 2 3.8 6.8 Q 2.4 14 6.4 20.8 Q 10.8 17 12 9.5 Q 13.2 17 17.6 20.8 Q 21.6 14 20.2 6.8 Q 17 2 12 5.5 Z", "M 12 5.5 12 9.5 M 7 8.5 8.2 14.5 M 17 8.5 15.8 14.5");
        add("rocket", "M 12 2.3 Q 17 7 16 15.5 L 8 15.5 Q 7 7 12 2.3 Z", "M 7.7 11.5 L 4.8 14.8 4.8 18.5 8 15.5 M 16.3 11.5 L 19.2 14.8 19.2 18.5 16 15.5 O 12 9 1.7 M 12 18.5 12 21.8");
        add("flame", "M 12.2 2.3 Q 13.2 7 16.6 9.8 Q 20.4 14.6 17 18.9 Q 12 23 7 18.9 Q 4.2 15 7.4 10.8 Q 8.8 12.6 10.2 12.4 Q 9.4 7 12.2 2.3 Z", "M 12.2 15 Q 14.6 17.4 12.2 19 Q 9.8 17.4 12.2 15 Z");
        add("drop", "M 12 2.8 Q 19 11 19 15 Q 18.6 21.2 12 21.2 Q 5.4 21.2 5 15 Q 5 11 12 2.8 Z", "M 8.8 15.4 Q 9.2 17.8 11.8 18");
        add("rod", "", "M 3.5 20.5 15.5 3.5 M 15.5 3.5 Q 20 7 20 14 M 20 14 L 20 16.4 Q 19.6 18.8 17.6 18.4 Q 16 17.6 16.8 15.8 M 6.5 13.5 9.5 15.6");
        add("bulb", "M 8.8 16.2 Q 5.2 13.8 5.2 9.8 Q 5.8 3.4 12 3 Q 18.2 3.4 18.8 9.8 Q 18.8 13.8 15.2 16.2 Z", "M 9.4 19 14.6 19 M 10.6 21.5 13.4 21.5");
        add("chip", "R 6 6 12 12 2.5", "R 10 10 4 4 1 M 9.2 6 9.2 3 M 14.8 6 14.8 3 M 9.2 21 9.2 18 M 14.8 21 14.8 18 M 3 9.2 6 9.2 M 3 14.8 6 14.8 M 18 9.2 21 9.2 M 18 14.8 21 14.8");
        add("piston", "R 4 13 16 8 2", "R 4 3 16 4.5 1.5 M 10.2 7.5 10.2 13 M 13.8 7.5 13.8 13");
        add("food", "M 9.4 14.6 Q 5.6 9.6 9.4 5.6 Q 14 1.8 18.6 5.4 Q 22.2 10 18.4 14.6 Q 14.4 18.4 9.4 14.6 Z", "M 9.2 14.8 6.2 17.8 O 4.8 19.2 1.8 M 13 6.4 Q 15.4 5.8 17 7.4");
        add("leaf", "M 5.6 17.6 Q 1.8 6.6 20.2 3.8 Q 21.2 20.2 9.4 19.4 Q 6.8 19.2 5.6 17.6 Z", "M 3.8 21.2 Q 7.4 13.4 14.2 9.8");
        add("tree", "M 12 2.8 L 17.4 9.6 15 9.6 19 16.4 5 16.4 9 9.6 6.6 9.6 Z", "M 12 16.4 12 21.5");
        add("ore", "M 5 7.5 L 10.5 3.2 18.4 5 21.2 12.4 17 20.4 8 20.6 2.8 15 Z", "M 12 8.2 L 15.4 12 12 15.8 8.6 12 Z");
        add("pickaxe", "M 6.8 4.6 Q 15 2.4 18.8 5.2 Q 21.6 9 19.4 17.2 Q 17.8 11.6 15.2 8.8 Q 12.4 6.2 6.8 4.6 Z", "M 14.4 9.6 3.8 20.2");
        add("ladder", "", "M 7.5 3 7.5 21 M 16.5 3 16.5 21 M 7.5 7 16.5 7 M 7.5 12 16.5 12 M 7.5 17 16.5 17");
        add("gem", "M 7 4 L 17 4 21.4 9.5 12 20.5 2.6 9.5 Z", "M 2.6 9.5 21.4 9.5 M 9.4 4 8.6 9.5 12 20.5 M 14.6 4 15.4 9.5 12 20.5");
        add("portal", "R 5 2.8 14 18.4 3.5", "M 12 17 Q 7.8 15.6 8.6 11 Q 10 7 13.6 7.8 Q 16.4 9.6 15 13 Q 12.4 14.8 11.4 12.2");
        add("bed", "M 9.5 10 L 18.5 10 Q 21.2 10.2 21.2 13 L 21.2 15.5 2.8 15.5 9.5 15.5 Z", "M 2.8 5 2.8 19.5 M 2.8 15.5 21.2 15.5 21.2 19.5 O 6 12 1.7");
        add("beam", "M 10.4 3 L 13.6 3 16.4 18 7.6 18 Z", "M 4.5 21 19.5 21 M 3.8 8 6.4 9.4 M 20.2 8 17.6 9.4");
        add("line", "O 5.2 18.8 2.4", "O 18.8 5.2 2.4 M 7 17 17 7");
        add("note", "O 7 17.6 2.9", "O 17 15.6 2.9 M 9.9 17.6 9.9 6 19.9 4 19.9 15.6 M 9.9 9.8 19.9 7.8");
        add("bell", "M 6 10 Q 6.4 3.6 12 3.6 Q 17.6 3.6 18 10 Q 18 14.4 20.2 17 L 3.8 17 Q 6 14.4 6 10 Z", "M 9.8 20 Q 12 21.9 14.2 20");
        add("compass", "O 12 12 9", "M 15.8 8.2 L 13.6 13.6 8.2 15.8 10.4 10.4 Z");
        add("map", "M 3.2 6.4 L 9 3.8 15 6.4 20.8 3.8 20.8 17.6 15 20.2 9 17.6 3.2 20.2 Z", "M 9 3.8 9 17.6 M 15 6.4 15 20.2");
        add("range", "O 12 12 4.6", "O 12 12 9.2 D 12 12 1.4");
        add("radar", "O 12 12 9.2", "M 12 12 18.4 5.4 O 12 12 4.6 D 7.6 16.4 1.3");
        add("clock", "O 12 12 9", "M 12 6.8 L 12 12 15.6 14.2");
        add("eye", "M 2 12 Q 6 5 12 5 Q 18 5 22 12 Q 18 19 12 19 Q 6 19 2 12 Z", "O 12 12 3.1");
        add("hidden", "M 2 12 Q 6 5 12 5 Q 18 5 22 12 Q 18 19 12 19 Q 6 19 2 12 Z", "O 12 12 3.1 M 4 20 20 4");
        add("cloud", "M 7 19 Q 2.8 18.6 2.8 15 Q 3.2 11.4 7 11.4 Q 8 5.6 13 5.6 Q 18 6.2 18.2 11 Q 21.4 11.6 21.2 15 Q 20.6 19 17 19 Z", "");
        add("snow", "", "M 12 2.8 12 21.2 M 4 7.4 20 16.6 M 20 7.4 4 16.6 M 9.6 4.6 12 7 14.4 4.6 M 9.6 19.4 12 17 14.4 19.4");
        add("hand", "M 8 13.5 L 8 6.6 Q 8.2 5 9.5 5 Q 10.8 5 11 6.6 L 11 4.4 Q 11.2 2.9 12.5 2.9 Q 13.8 2.9 14 4.4 L 14 6.4 Q 14.2 5 15.5 5 Q 16.8 5 17 6.6 L 17 15 Q 16.6 21.2 11.6 21.2 Q 8 21.2 6 17.6 L 3.8 13.6 Q 3.6 11.8 5.4 11.6 Z", "M 11 6.6 11 11 M 14 6.4 14 11");
        add("bag", "M 5.5 9 L 18.5 9 20 20.8 4 20.8 Z", "M 8.8 12 L 8.8 7 Q 9 3 12 3 Q 15 3 15.2 7 L 15.2 12");
        add("door", "R 6 3 12 18 2", "D 14.8 12 1.2 M 3.5 21 20.5 21");
        add("web", "M 12 7.2 L 15.4 8.6 16.8 12 15.4 15.4 12 16.8 8.6 15.4 7.2 12 8.6 8.6 Z", "M 12 2.8 12 21.2 M 2.8 12 21.2 12 M 5.5 5.5 18.5 18.5 M 18.5 5.5 5.5 18.5");
        add("boot", "M 7 3.2 L 13.4 3.2 13.4 10.8 Q 14.4 13.8 18 14.4 Q 20.8 15.4 20.4 19.8 L 7 19.8 Z", "M 7 16.4 20 16.4 M 10.4 7 13.4 7");
        add("exit", "M 13.5 3.8 L 7 3.8 Q 4.8 3.8 4.8 6 L 4.8 18 Q 4.8 20.2 7 20.2 L 13.5 20.2 Z", "M 10 12 21 12 M 17.4 8.4 21 12 17.4 15.6");
        add("stop", "O 12 12 9", "M 5.8 5.8 18.2 18.2");
        add("bricks", "R 3 5 18 14 2", "M 3 12 21 12 M 12 5 12 12 M 8 12 8 19 M 16 12 16 19");
        add("palette", "M 12 3 Q 21 3.4 21 11 Q 20.6 15 16.6 14.6 Q 13.4 14.4 14 17.6 Q 14.6 21 12 21 Q 3 20.2 3 12 Q 3.4 3.4 12 3 Z", "D 7.8 10.4 1.3 D 12 7.4 1.3 D 16.4 9.6 1.3");
        add("key", "O 7.8 16 4.3", "M 11 13 20.5 3.5 M 16 8 19 11");
        add("switch", "R 2.8 6.8 18.4 10.4 5.2", "O 16 12 2.5");
        add("dice", "R 3.8 3.8 16.4 16.4 3.8", "D 8.3 8.3 1.3 D 15.7 15.7 1.3 D 12 12 1.3 D 15.7 8.3 1.3 D 8.3 15.7 1.3");
        add("aim", "O 12 12 6.6", "M 12 2.4 12 7.6 M 12 16.4 12 21.6 M 2.4 12 7.6 12 M 16.4 12 21.6 12");
        add("info", "O 12 12 9", "M 12 11.2 12 16.4 D 12 7.8 1.2");
        add("filter", "M 3.8 4.8 L 20.2 4.8 14 12.4 14 19.4 10 17.2 10 12.4 Z", "");
        add("mouse", "R 6.2 2.8 11.6 18.4 5.8", "M 12 6.8 12 10.4");
        add("villager", "M 5.8 10 Q 5.8 3.2 12 3.2 Q 18.2 3.2 18.2 10 L 18.2 15 Q 17.4 20.8 12 20.8 Q 6.6 20.8 5.8 15 Z", "R 10.4 10.8 3.2 6.4 1.4 M 7.6 8.8 16.4 8.8 D 8.4 11.8 1.05 D 15.6 11.8 1.05");
        add("flip", "O 12 12 3", "M 4.5 7 19 7 M 15.8 3.8 19 7 15.8 10.2 M 19.5 17 5 17 M 8.2 13.8 5 17 8.2 20.2");
        add("call", "O 8.6 8 3.8", "M 2.5 20 Q 3 14 8.6 14 Q 14.2 14 14.7 20 M 21.5 9 15.4 9 M 18 6.4 15.4 9 18 11.6");
        add("plane", "M 3 11.4 L 21 3 12.6 21 10.6 13.4 Z", "M 10.6 13.4 21 3");
        add("ship", "M 3 14 L 21 14 Q 19.4 20.4 15 20.4 L 9 20.4 Q 4.6 20.4 3 14 Z", "M 11 14 11 3 18 10.6 11 10.6");
        add("server", "R 3.5 3.8 17 7 2.2", "R 3.5 13.2 17 7 2.2 D 7.4 7.3 1.1 D 7.4 16.7 1.1 M 11.5 7.3 16.5 7.3 M 11.5 16.7 16.5 16.7");
        add("home", "M 3.6 11.2 L 12 3.6 20.4 11.2 18.4 11.2 18.4 20.4 5.6 20.4 5.6 11.2 Z", "M 9.8 20.4 L 9.8 14.6 14.2 14.6 14.2 20.4");
        add("plan", "R 3.5 3.5 17 17 2.5", "M 3.5 9 11 9 11 14 M 11 20.5 11 17.6 M 15.4 3.5 15.4 11.4 20.5 11.4");
        add("bolt", "M 13 2.4 L 4.4 13.4 11.2 13.4 10.6 21.6 19.6 10.4 12.6 10.4 Z", "");
        add("search", "O 10.6 10.6 7", "M 15.8 15.8 20.8 20.8");
        add("reset", "", "M 4.4 11.2 Q 5.4 4.4 12 4 Q 17.2 4 19.6 9 M 20.2 4 20.2 9.4 14.8 9.4 M 19.6 12.8 Q 18.6 19.6 12 20 Q 6.8 20 4.4 15 M 3.8 20 3.8 14.6 9.2 14.6");
    }

    /** What a setting is about, first match wins. */
    private static final String[][] ABOUT = {
        {"^server|playing on|command", "server"}, {"^open ", "exit"}, {"fast|quick", "bolt"}, {"remove", "pickaxe"}, {"log ?off|log ?out|disconnect", "exit"}, {"auction", "coin"}, {"^boss|dragon", "skull"}, {"^mob kills", "sword"}, {"ender chest", "enderchest"}, {"shulker", "shulker"}, {"chest|stash|container|storage", "chest"}, {"barrel", "barrel"}, {"hopper", "hopper"}, {"furnace|smelt", "furnace"},
        {"spawner", "cage"}, {"shield", "shield"}, {"totem", "totem"}, {"workstation|anvil", "anvil"}, {"glow", "spark"}, {"crystal", "crystal"}, {"anchor", "anchor"}, {"obsidian", "cube"}, {"pearl", "pearl"}, {"wind", "wind"},
        {"mace|smash", "mace"}, {"trident", "trident"}, {"spear", "spear"}, {"\\baxes?\\b", "axe"}, {"sword|weapon|crit", "sword"}, {"crossbow|xbow", "crossbow"}, {"\\bbow\\b|arrow", "bow"},
        {"golden head|heads|skull", "head"}, {"golden apple|gapple", "apple"}, {"health|heal|heart|death", "heart"}, {"potion|effect", "potion"}, {"friend", "friend"}, {"villager", "villager"}, {"trade|emerald|price|sell|buy|spend|profit|money", "coin"},
        {"monster|hostile|\\bmobs?\\b", "skull"}, {"animal|passive|\\bpens?\\b|breed", "paw"}, {"tame|pets?\\b", "bone"}, {"named|name ?tag|\\btags?\\b", "tag"}, {"item frame|frames", "frame"}, {"armor stand|stands", "stand"},
        {"armou?r|helmet|chestplate", "armor"}, {"player|people|enem|target|staff", "person"}, {"invisible", "hidden"}, {"elytra|fly|flight", "wings"}, {"rocket|firework", "rocket"},
        {"lava|fire|burn", "flame"}, {"liquid|water|swim", "drop"}, {"fishing|rod\\b", "rod"}, {"torch|lamp|light|bright", "bulb"}, {"redstone|machine|tech", "chip"}, {"piston", "piston"},
        {"eat|food|hunger", "food"}, {"sapling|plant|bone meal|kelp|berr", "leaf"}, {"wood|tree|log\\b|logs", "tree"}, {"ore\\b|ores|deepslate", "ore"}, {"tunnel|mine|mining|dig|break|building|tool|drill", "pickaxe"}, {"shaft|ladder", "ladder"},
        {"amethyst|geode", "gem"}, {"portal|nether|teleport", "portal"}, {"\\bbeds?\\b", "bed"}, {"beam", "beam"}, {"tracer|lines?\\b|path|route", "line"}, {"sound|music|volume|song", "note"}, {"chat|message|alert|notif|tell", "bell"},
        {"coordinate|position|direction", "compass"}, {"map|chunk", "map"}, {"range|distance|reach|zoom", "range"}, {"time|delay|cooldown|duration|wait", "clock"}, {"fps|ping|tps|speed|fast|sprint", "bolt"}, {"glass|transparent|opacity|fog|sky|cloud", "cloud"},
        {"rain|snow|weather", "snow"}, {"hand|swing", "hand"}, {"skin|cape|head|face", "head"}, {"inventory|hotbar|slot|restock|refill|^other", "bag"}, {"door|gate", "door"}, {"\\bholes?\\b|web|cobweb", "web"}, {"walk|run|step|jump|strafe|sneak|crouch|legit|land", "boot"},
        {"leave|disconnect|reconnect|log ?off|log ?out", "exit"}, {"stop|pause|off", "stop"}, {"wall|block|place|scaffold", "bricks"}, {"hidden|hide|skip|ignore", "hidden"}, {"color|colour|rainbow", "palette"}, {"key|bind", "key"}, {"box|outline|frame", "frame"}, {"switch|swap|toggle", "switch"},
        {"randomi|human|random", "dice"}, {"damage|hit|attack|knock|aim|combo", "aim"}, {"drop|collect|pickup|loot|deposit|withdraw|take", "bag"}, {"view|look|see|preview", "eye"}, {"status|info|reason|show|card", "info"}, {"only|require|filter", "filter"}, {"click|mouse", "mouse"},
        {"scan|search|find", "search"}, {"reset|clear|forget", "reset"}, {"home|house", "home"}, {"cost|budget|tax", "coin"}, {"sweep|throw|items?\\b|stacks", "bag"}, {"learn", "spark"}, {"repair|mend|xp", "anvil"}, {"corner|area", "plan"}};
    private static final Map<String, UiGlyph> PICKED = new HashMap<>();
    private static java.util.regex.Pattern[] patterns;

    /** The picture for a setting or topic with this name, null when none fits. */
    public static UiGlyph about(String text) {
        String n = text.toLowerCase(java.util.Locale.ROOT);
        if (PICKED.containsKey(n)) return PICKED.get(n);
        if (patterns == null) {
            patterns = new java.util.regex.Pattern[ABOUT.length];
            for (int i = 0; i < ABOUT.length; i++) patterns[i] = java.util.regex.Pattern.compile(ABOUT[i][0]);
        }
        UiGlyph found = null;
        for (int i = 0; i < ABOUT.length && found == null; i++) if (patterns[i].matcher(n).find()) found = of(ABOUT[i][1]);
        PICKED.put(n, found);
        return found;
    }
}
