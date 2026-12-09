package hook.phone;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;

/** Photos: taking them (from the game view), listing them, sending them small, and saving received ones. */
final class PhoneMedia {
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private PhoneMedia() {
    }

    static List<Path> photos() {
        List<Path> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(PhoneData.photos())) {
            s.filter(p -> {
                String n = p.getFileName().toString().toLowerCase();
                return n.endsWith(".png") || n.endsWith(".jpg");
            }).forEach(out::add);
        } catch (Exception ignored) {
        }
        out.sort((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()));
        return out;
    }

    static Path newPhotoFile(String tag) {
        return PhoneData.photos().resolve(LocalDateTime.now().format(NAME) + (tag == null ? "" : "-" + tag) + ".png");
    }

    static byte[] jpeg(BufferedImage img, float quality) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (var out = ImageIO.createImageOutputStream(bytes)) {
            w.setOutput(out);
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(quality);
            w.write(null, new IIOImage(img, null, null), p);
        } finally {
            w.dispose();
        }
        return bytes.toByteArray();
    }

    /** A photo as a JPEG of at most 720 px and ~300 KB, to send. */
    static byte[] jpegForSending(Path file) throws Exception {
        BufferedImage src = ImageIO.read(file.toFile());
        if (src == null) throw new IllegalStateException("not an image");
        BufferedImage img = scaled(src, 720);
        float q = 0.82f;
        byte[] out = jpeg(img, q);
        while (out.length > 300_000 && q > 0.3f) {
            q -= 0.15f;
            out = jpeg(img, q);
        }
        if (out.length > 300_000) out = jpeg(scaled(src, 420), 0.6f);
        return out;
    }

    static BufferedImage scaled(BufferedImage src, int max) {
        int w = src.getWidth(), h = src.getHeight();
        double k = Math.min(1.0, max / (double) Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * k)), nh = Math.max(1, (int) Math.round(h * k));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    /** Saves a received photo (only real JPEG/PNG images up to 2048 px are accepted). Returns the file name. */
    static String saveReceived(byte[] data, String from) {
        try {
            if (data.length > 600_000) return null;
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
            if (img == null || img.getWidth() > 2048 || img.getHeight() > 2048) return null;
            String safe = from.replaceAll("[^A-Za-z0-9_]", "");
            Path f = PhoneData.photos().resolve(LocalDateTime.now().format(NAME) + "-from-" + safe + ".png");
            ImageIO.write(img, "png", f.toFile());
            return f.getFileName().toString();
        } catch (Exception e) {
            return null;
        }
    }
}
