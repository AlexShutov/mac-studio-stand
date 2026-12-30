import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Генератор мастера иконки из кадра постера подставки: скругляет углы квадратного кадра
 * (прозрачные углы как у иконки приложения) с суперсэмплингом края.
 */
public final class RenderIconMaster {
    private static final double DEFAULT_RADIUS_RATIO = 0.22;
    private static final int SAMPLES = 4;

    private RenderIconMaster() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 2 || args.length > 3) {
            System.err.println("Usage: RenderIconMaster <poster.png> <master.png> [corner-radius-ratio]");
            System.exit(2);
        }
        double ratio = args.length == 3 ? Double.parseDouble(args[2]) : DEFAULT_RADIUS_RATIO;
        BufferedImage source = ImageIO.read(new File(args[0]));
        if (source == null) {
            System.err.println("RenderIconMaster: cannot read " + args[0]);
            System.exit(1);
        }
        BufferedImage master = roundedSquare(source, ratio);
        File out = new File(args[1]);
        if (out.getParentFile() != null) {
            out.getParentFile().mkdirs();
        }
        if (!ImageIO.write(master, "png", out)) {
            throw new IOException("PNG writer not found for " + out);
        }
        System.out.println("Master written: " + out.getAbsolutePath() + " (" + master.getWidth() + "x"
                + master.getHeight() + ", radius " + ratio + ")");
    }

    private static BufferedImage roundedSquare(BufferedImage source, double radiusRatio) {
        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        double radius = Math.min(w, h) * radiusRatio;
        double halfW = w / 2.0;
        double halfH = h / 2.0;
        double innerW = halfW - radius;
        double innerH = halfH - radius;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double coverage = 0;
                int n = 0;
                for (int sy = 0; sy < SAMPLES; sy++) {
                    double py = y + (sy + 0.5) / SAMPLES;
                    for (int sx = 0; sx < SAMPLES; sx++) {
                        double px = x + (sx + 0.5) / SAMPLES;
                        double dx = Math.max(Math.abs(px - halfW) - innerW, 0);
                        double dy = Math.max(Math.abs(py - halfH) - innerH, 0);
                        if (dx * dx + dy * dy <= radius * radius) {
                            coverage += 1;
                        }
                        n++;
                    }
                }
                int argb = source.getRGB(x, y);
                int srcAlpha = (argb >>> 24) & 0xFF;
                int alpha = (int) Math.round(srcAlpha * coverage / n);
                out.setRGB(x, y, (alpha << 24) | (argb & 0x00FFFFFF));
            }
        }
        return out;
    }
}
