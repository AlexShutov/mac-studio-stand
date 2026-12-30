import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import ru.macstudio.colorpicker.presentation.view.AppIconFactory;

/** Генератор многоразмерного Windows-иконки assets/app_icon.ico из прозрачного 3D-мастера со стороны угла ∞/∯. */
public final class RenderIconIco {
    private static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256};

    private RenderIconIco() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1 || args.length > 2) {
            System.err.println("Usage: RenderIconIco <out.ico> [system-master.png]");
            System.exit(2);
        }
        BufferedImage master = null;
        if (args.length == 2) {
            master = ImageIO.read(new java.io.File(args[1]));
            if (master == null) {
                System.err.println("RenderIconIco: cannot read " + args[1]);
                System.exit(1);
            }
        }
        List<byte[]> frames = new ArrayList<>();
        for (int size : SIZES) {
            BufferedImage image = master != null ? AppIconFactory.scaleMaster(master, size)
                    : AppIconFactory.createSystemIcon(size);
            frames.add(size >= 256 ? encodePng(image) : encodeDib(image));
        }
        Path out = Path.of(args[0]);
        if (out.getParent() != null) {
            Files.createDirectories(out.getParent());
        }
        Files.write(out, buildIco(frames));
        System.out.println("ICO written: " + out.toAbsolutePath() + " (" + SIZES.length + " sizes: 16..256)");
    }

    private static byte[] encodePng(BufferedImage image) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        return png.toByteArray();
    }

    private static byte[] encodeDib(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int row = w * 4;
        int maskRow = ((w + 31) / 32) * 4;
        ByteBuffer buf = ByteBuffer.allocate(40 + row * h + maskRow * h).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(40);
        buf.putInt(w);
        buf.putInt(h * 2);
        buf.putShort((short) 1);
        buf.putShort((short) 32);
        buf.putInt(0);
        buf.putInt(row * h);
        buf.putInt(0);
        buf.putInt(0);
        buf.putInt(0);
        buf.putInt(0);
        for (int y = h - 1; y >= 0; y--) {
            for (int x = 0; x < w; x++) {
                int argb = image.getRGB(x, y);
                buf.put((byte) argb);
                buf.put((byte) (argb >> 8));
                buf.put((byte) (argb >> 16));
                buf.put((byte) (argb >>> 24));
            }
        }
        byte[] mask = new byte[maskRow * h];
        int index = 0;
        for (int y = h - 1; y >= 0; y--) {
            for (int byteX = 0; byteX < maskRow; byteX++) {
                int bits = 0;
                int baseX = byteX * 8;
                for (int bit = 0; bit < 8; bit++) {
                    int x = baseX + bit;
                    if (x < w && ((image.getRGB(x, y) >>> 24) == 0)) {
                        bits |= 0x80 >> bit;
                    }
                }
                mask[index++] = (byte) bits;
            }
        }
        buf.put(mask);
        return buf.array();
    }

    private static byte[] buildIco(List<byte[]> frames) {
        int headerSize = 6 + 16 * frames.size();
        ByteBuffer head = ByteBuffer.allocate(headerSize).order(ByteOrder.LITTLE_ENDIAN);
        head.putShort((short) 0);
        head.putShort((short) 1);
        head.putShort((short) frames.size());
        int offset = headerSize;
        for (int i = 0; i < frames.size(); i++) {
            int size = SIZES[i];
            head.put((byte) (size >= 256 ? 0 : size));
            head.put((byte) (size >= 256 ? 0 : size));
            head.put((byte) 0);
            head.put((byte) 0);
            head.putShort((short) 1);
            head.putShort((short) 32);
            head.putInt(frames.get(i).length);
            head.putInt(offset);
            offset += frames.get(i).length;
        }
        ByteBuffer out = ByteBuffer.allocate(offset).order(ByteOrder.LITTLE_ENDIAN);
        out.put(head.array());
        for (byte[] frame : frames) {
            out.put(frame);
        }
        return out.array();
    }
}
