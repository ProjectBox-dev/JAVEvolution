package javevolution.tools;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Writes a multi-resolution Windows .ico file (32-bit BMP entries + PNG for 256px). */
public final class IcoWriter {
    private IcoWriter() {
    }

    public static byte[] build(Map<Integer, BufferedImage> images) throws IOException {
        List<Integer> sizes = new ArrayList<>(images.keySet());
        sizes.sort(Comparator.naturalOrder());

        List<byte[]> payloads = new ArrayList<>();
        for (int size : sizes) {
            BufferedImage img = images.get(size);
            payloads.add(size >= 256 ? png(img) : bmp(img));
        }

        int count = sizes.size();
        int headerSize = 6 + count * 16;
        int offset = headerSize;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeShort(out, 0);
        writeShort(out, 1);
        writeShort(out, count);
        for (int i = 0; i < count; i++) {
            int size = sizes.get(i);
            byte[] payload = payloads.get(i);
            out.write(size >= 256 ? 0 : size);
            out.write(size >= 256 ? 0 : size);
            out.write(0);
            out.write(0);
            writeShort(out, 1);
            writeShort(out, 32);
            writeInt(out, payload.length);
            writeInt(out, offset);
            offset += payload.length;
        }
        for (byte[] payload : payloads) {
            out.write(payload);
        }
        return out.toByteArray();
    }

    private static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    private static byte[] bmp(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int maskRow = ((w + 31) / 32) * 4;
        int xorSize = w * h * 4;
        int andSize = maskRow * h;
        int total = 40 + xorSize + andSize;

        ByteArrayOutputStream out = new ByteArrayOutputStream(total);
        writeInt(out, 40);
        writeInt(out, w);
        writeInt(out, h * 2);
        writeShort(out, 1);
        writeShort(out, 32);
        writeInt(out, 0);
        writeInt(out, xorSize);
        writeInt(out, 0);
        writeInt(out, 0);
        writeInt(out, 0);
        writeInt(out, 0);

        for (int y = h - 1; y >= 0; y--) {
            for (int x = 0; x < w; x++) {
                int argb = src.getRGB(x, y);
                out.write(argb & 0xFF);
                out.write((argb >> 8) & 0xFF);
                out.write((argb >> 16) & 0xFF);
                out.write((argb >>> 24) & 0xFF);
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < maskRow; x++) {
                out.write(0);
            }
        }
        return out.toByteArray();
    }

    private static void writeShort(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
    }

    private static void writeInt(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
        out.write((v >> 16) & 0xFF);
        out.write((v >>> 24) & 0xFF);
    }
}
