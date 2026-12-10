package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import javafx.application.Platform;
import javafx.scene.image.Image;

/**
 * Grava o ícone da aplicação ({@link AppIcon}) nos ficheiros usados pelos instaladores:
 * {@code icon.ico} (Windows, com vários tamanhos) e {@code icon.png} (Linux, 256 px).
 * Uso: {@code java ... pt.cubinglf.ui.IconExport packaging}
 */
public final class IconExport {

    private static final int[] ICO_SIZES = {16, 24, 32, 48, 64, 128, 256};

    private IconExport() {
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args.length > 0 ? args[0] : "packaging");
        Files.createDirectories(dir);
        CountDownLatch done = new CountDownLatch(1);
        Exception[] error = new Exception[1];
        Platform.startup(() -> {
            try {
                List<byte[]> pngs = new ArrayList<>();
                for (int s : ICO_SIZES) {
                    pngs.add(png(AppIcon.draw(s)));
                }
                Files.write(dir.resolve("icon.png"), pngs.get(pngs.size() - 1));
                Files.write(dir.resolve("icon.ico"), ico(pngs));
            } catch (Exception e) {
                error[0] = e;
            }
            done.countDown();
        });
        done.await();
        Platform.exit();
        if (error[0] != null) {
            throw error[0];
        }
        System.out.println(I18n.t("Ícones gravados em ") + dir.toAbsolutePath());
    }

    static byte[] png(Image img) throws IOException {
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        java.awt.image.BufferedImage b = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                b.setRGB(x, y, img.getPixelReader().getArgb(x, y));
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        javax.imageio.ImageIO.write(b, "png", out);
        return out.toByteArray();
    }

    /** Ficheiro .ico com as imagens em PNG (formato aceite desde o Windows Vista). */
    static byte[] ico(List<byte[]> pngs) {
        int header = 6 + 16 * pngs.size();
        int total = header + pngs.stream().mapToInt(p -> p.length).sum();
        ByteBuffer bb = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        bb.putShort((short) 0).putShort((short) 1).putShort((short) pngs.size());
        int offset = header;
        for (int i = 0; i < pngs.size(); i++) {
            int s = ICO_SIZES[i];
            bb.put((byte) (s >= 256 ? 0 : s)).put((byte) (s >= 256 ? 0 : s)); // 0 = 256
            bb.put((byte) 0).put((byte) 0); // sem paleta, reservado
            bb.putShort((short) 1).putShort((short) 32); // planos, bits por píxel
            bb.putInt(pngs.get(i).length).putInt(offset);
            offset += pngs.get(i).length;
        }
        for (byte[] p : pngs) {
            bb.put(p);
        }
        return bb.array();
    }
}
