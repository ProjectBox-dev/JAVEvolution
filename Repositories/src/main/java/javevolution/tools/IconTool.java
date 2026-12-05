package javevolution.tools;

import javevolution.brand.Logo;
import javevolution.ui.PaintUtil;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Generates the brand icon variants, a preview sheet and the final Windows .ico.
 * Run: java -cp build/classes javevolution.tools.IconTool [--style a|b|c]
 */
public final class IconTool {
    private static final int[] ICO_SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};

    private IconTool() {
    }

    public static void main(String[] args) throws Exception {
        Path assets = locateAssets();
        Path preview = assets.resolve("preview");
        Files.createDirectories(preview);

        Logo.Style chosen = Logo.Style.CREATURE;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("--style") && i + 1 < args.length) {
                chosen = switch (args[i + 1].toLowerCase(Locale.ROOT)) {
                    case "b", "neural" -> Logo.Style.NEURAL;
                    case "c", "monogram" -> Logo.Style.MONOGRAM;
                    default -> Logo.Style.CREATURE;
                };
            }
        }

        for (Logo.Style style : Logo.Style.values()) {
            BufferedImage big = Logo.render(512, style);
            ImageIO.write(big, "png", preview.resolve("variant-" + style.letter.toLowerCase(Locale.ROOT) + ".png").toFile());
        }

        BufferedImage sheet = renderSheet();
        ImageIO.write(sheet, "png", preview.resolve("variants.png").toFile());

        Map<Integer, BufferedImage> images = new LinkedHashMap<>();
        for (int size : ICO_SIZES) {
            images.put(size, Logo.render(size, chosen));
        }
        byte[] ico = IcoWriter.build(images);
        Files.write(assets.resolve("JAVEvolution.ico"), ico);

        BufferedImage master = Logo.render(1024, chosen);
        ImageIO.write(master, "png", assets.resolve("icon-1024.png").toFile());
        ImageIO.write(Logo.render(256, chosen), "png", assets.resolve("icon-256.png").toFile());

        System.out.println("Icon style: " + chosen.name());
        System.out.println("Preview sheet: " + preview.resolve("variants.png"));
        System.out.println("ICO: " + assets.resolve("JAVEvolution.ico") + " (" + ico.length + " bytes)");
    }

    private static Path locateAssets() {
        try {
            Path loc = Paths.get(IconTool.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                    .toAbsolutePath();
            Path dir = Files.isDirectory(loc) ? loc : loc.getParent();
            for (Path p = dir; p != null; p = p.getParent()) {
                Path n = p.getFileName();
                if (n != null && n.toString().equals("Repositories")) {
                    return p.resolve("assets").resolve("icon");
                }
                if (n != null && n.toString().equals("build") && p.getParent() != null) {
                    return p.getParent().resolve("assets").resolve("icon");
                }
            }
        } catch (Exception ignored) {
        }
        return Paths.get("assets", "icon").toAbsolutePath();
    }

    private static BufferedImage renderSheet() {
        int w = 1200;
        int h = 660;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            PaintUtil.setup(g);
            g.setPaint(new GradientPaint(0, 0, new Color(0x121722), 0, h, new Color(0x090C12)));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(255, 255, 255, 8));
            for (int x = 0; x < w; x += 40) {
                g.drawLine(x, 0, x, h);
            }
            for (int y = 0; y < h; y += 40) {
                g.drawLine(0, y, w, y);
            }

            Font title = new Font("Segoe UI", Font.BOLD, 26);
            Font sub = new Font("Segoe UI", Font.PLAIN, 14);
            Font label = new Font("Segoe UI", Font.BOLD, 15);
            Font small = new Font("Segoe UI", Font.PLAIN, 11);

            PaintUtil.text(g, "JAVEvolution · варианты иконки", 48, 58, title, new Color(0xE9EFF8));
            PaintUtil.text(g, "Выберите A, B или C — выбранный вариант будет вшит в JAVEvolution.exe",
                    48, 84, sub, new Color(0x93A0B5));

            Logo.Style[] styles = Logo.Style.values();
            for (int i = 0; i < styles.length; i++) {
                Logo.Style style = styles[i];
                int x = 48 + i * 372;
                int y = 118;
                int cw = 340;
                int ch = 490;
                PaintUtil.shadow(g, x, y, cw, ch, 20, 1.0);
                PaintUtil.fillRoundGradient(g, x, y, cw, ch, 20, new Color(0x18202D), new Color(0x11161F));
                PaintUtil.strokeRound(g, x, y, cw, ch, 20, new Color(255, 255, 255, 26), 1);

                PaintUtil.fillRound(g, x + (cw - 256) / 2, y + 28, 256, 256, 0, new Color(0x0C0F15));
                g.drawImage(Logo.render(256, style), x + (cw - 256) / 2, y + 28, null);

                PaintUtil.text(g, "ВАРИАНТ " + style.letter, x + 24, y + 322, label, new Color(0x3DDC97));
                PaintUtil.text(g, style.ru, x + 24, y + 352, new Font("Segoe UI", Font.BOLD, 19),
                        new Color(0xE9EFF8));
                PaintUtil.text(g, style.en, x + 24, y + 374, sub, new Color(0x93A0B5));

                int sx = x + 24;
                int[] sizes = {48, 32, 24, 16};
                for (int size : sizes) {
                    g.drawImage(Logo.render(size, style), sx, y + 404, null);
                    PaintUtil.text(g, size + "px", sx, y + 404 + size + 16, small, new Color(0x5E6B80));
                    sx += Math.max(size, 56) + 10;
                }
            }
            PaintUtil.text(g, "assets/icon/preview/variants.png", 48, h - 26, small, new Color(0x5E6B80));
        } finally {
            g.dispose();
        }
        return img;
    }
}
