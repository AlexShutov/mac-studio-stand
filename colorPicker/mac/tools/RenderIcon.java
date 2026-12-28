import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

import ru.macstudio.colorpicker.presentation.view.AppIconFactory;

public final class RenderIcon {

    private static final String[] NAMES = {
        "icon_16x16.png",
        "icon_16x16@2x.png",
        "icon_32x32.png",
        "icon_32x32@2x.png",
        "icon_128x128.png",
        "icon_128x128@2x.png",
        "icon_256x256.png",
        "icon_256x256@2x.png",
        "icon_512x512.png",
        "icon_512x512@2x.png"
    };
    private static final int[] SIZES = {16, 32, 32, 64, 128, 256, 256, 512, 512, 1024};

    private RenderIcon() {
    }

    public static void main(String[] args) {
        if (args.length != 1 || args[0].isEmpty()) {
            System.err.println("Usage: RenderIcon <iconset-dir>");
            System.exit(1);
        }
        File dir = new File(args[0]);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            System.err.println("RenderIcon: cannot create iconset directory: " + dir);
            System.exit(1);
        }
        try {
            renderAll(dir);
        } catch (IOException | RuntimeException e) {
            System.err.println("RenderIcon: " + e);
            System.exit(1);
        }
    }

    private static void renderAll(File dir) throws IOException {
        for (int i = 0; i < SIZES.length; i++) {
            int s = SIZES[i];
            int tile = (int) Math.round(s * 824 / 1024.0);
            BufferedImage tileImg = AppIconFactory.createAppIcon(tile);
            BufferedImage canvas = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = canvas.createGraphics();
            try {
                g.drawImage(tileImg, (s - tile) / 2, (s - tile) / 2, null);
            } finally {
                g.dispose();
            }
            File out = new File(dir, NAMES[i]);
            if (!ImageIO.write(canvas, "png", out)) {
                throw new IOException("PNG writer not found for " + out);
            }
        }
    }
}
