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
        if (args.length < 1 || args.length > 2 || args[0].isEmpty()) {
            System.err.println("Usage: RenderIcon <iconset-dir> [system-master.png]");
            System.exit(1);
        }
        File dir = new File(args[0]);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            System.err.println("RenderIcon: cannot create iconset directory: " + dir);
            System.exit(1);
        }
        try {
            java.awt.image.BufferedImage master = null;
            if (args.length == 2) {
                master = javax.imageio.ImageIO.read(new File(args[1]));
                if (master == null) {
                    throw new IOException("cannot read master " + args[1]);
                }
            }
            renderAll(dir, master);
        } catch (IOException | RuntimeException e) {
            System.err.println("RenderIcon: " + e);
            System.exit(1);
        }
    }

    private static void renderAll(File dir, java.awt.image.BufferedImage master) throws IOException {
        for (int i = 0; i < SIZES.length; i++) {
            int s = SIZES[i];
            File out = new File(dir, NAMES[i]);
            java.awt.image.BufferedImage image = master != null ? AppIconFactory.scaleMaster(master, s)
                    : AppIconFactory.createSystemIcon(s);
            if (!ImageIO.write(image, "png", out)) {
                throw new IOException("PNG writer not found for " + out);
            }
        }
    }
}
