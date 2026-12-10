package pt.cubinglf.ui;

import java.util.ArrayList;
import java.util.List;

import javafx.collections.ListChangeListener;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Ícone da aplicação: um cronómetro (corpo redondo, coroa e botão em cima, ponteiro laranja), desenhado
 * em vários tamanhos para ficar nítido no título das janelas e na barra de tarefas.
 */
public final class AppIcon {

    private static final int[] SIZES = {16, 24, 32, 48, 64, 128, 256};
    private static List<Image> images;

    private AppIcon() {
    }

    /** As imagens do ícone (criadas na primeira chamada; tem de ser no fio do JavaFX). */
    public static List<Image> images() {
        if (images == null) {
            images = new ArrayList<>();
            for (int s : SIZES) {
                images.add(asPng(draw(s)));
            }
        }
        return images;
    }

    /**
     * Põe o ícone em todas as janelas da aplicação: nas que já existem e em todas as que forem abertas
     * depois (histórico, coleção, ajuda, 3D grande, diálogos e avisos).
     */
    public static void installEverywhere() {
        List<Image> icons = images();
        for (Window w : Window.getWindows()) {
            apply(w, icons);
        }
        Window.getWindows().addListener((ListChangeListener<Window>) change -> {
            while (change.next()) {
                for (Window w : change.getAddedSubList()) {
                    apply(w, icons);
                }
            }
        });
    }

    /**
     * Volta a carregar a imagem a partir de um PNG em memória: a imagem de um snapshot do Canvas
     * (WritableImage) não chega a aparecer como ícone da janela no Windows.
     */
    static Image asPng(Image img) {
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        java.awt.image.BufferedImage b = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                b.setRGB(x, y, img.getPixelReader().getArgb(x, y));
            }
        }
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(b, "png", out);
            return new Image(new java.io.ByteArrayInputStream(out.toByteArray()));
        } catch (java.io.IOException e) {
            return img;
        }
    }

    private static void apply(Window w, List<Image> icons) {
        if (w instanceof Stage s && s.getIcons().isEmpty()) {
            s.getIcons().setAll(icons);
        }
    }

    /** Desenha o cronómetro num quadrado de {@code size} píxeis, com fundo transparente. */
    static Image draw(int size) {
        Canvas c = new Canvas(size, size);
        GraphicsContext g = c.getGraphicsContext2D();
        double s = size / 64.0; // desenhado numa grelha de 64 × 64
        double cx = 32 * s;
        double cy = 36 * s;
        double r = 24 * s;

        Color ring = Color.web("#4a7bd0");
        Color accent = Color.web("#ffb340");
        Color face = Color.web("#f2f3f5");
        Color dark = Color.web("#1d1f24");

        // Coroa (botão de cima) e haste.
        g.setFill(ring);
        g.fillRoundRect(cx - 4 * s, cy - r - 9 * s, 8 * s, 4.5 * s, 2 * s, 2 * s);
        g.fillRect(cx - 2 * s, cy - r - 5 * s, 4 * s, 4 * s);
        // Botão lateral, inclinado a 45°.
        g.save();
        g.translate(cx, cy);
        g.rotate(45);
        g.fillRoundRect(-2.5 * s, -r - 6 * s, 5 * s, 5 * s, 1.5 * s, 1.5 * s);
        g.restore();

        // Corpo: aro azul e mostrador claro.
        g.setFill(ring);
        g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
        double inner = r - 4.5 * s;
        g.setFill(face);
        g.fillOval(cx - inner, cy - inner, 2 * inner, 2 * inner);

        // Setor do tempo decorrido (do 12 até ao ponteiro), em laranja translúcido.
        g.setFill(accent.deriveColor(0, 1, 1, 0.35));
        g.fillArc(cx - inner, cy - inner, 2 * inner, 2 * inner, 90, -120, ArcType.ROUND);

        // Marcas dos minutos (só nos tamanhos maiores, para não borrar nos pequenos).
        g.setStroke(dark);
        g.setLineCap(StrokeLineCap.ROUND);
        int ticks = size >= 48 ? 12 : size >= 24 ? 4 : 0;
        for (int i = 0; i < ticks; i++) {
            double a = Math.toRadians(i * 360.0 / ticks);
            boolean major = i % (ticks / 4) == 0;
            double r1 = inner - (major ? 5 : 3) * s;
            double r2 = inner - 1.2 * s;
            g.setLineWidth((major ? 2.2 : 1.4) * s);
            g.strokeLine(cx + r1 * Math.sin(a), cy - r1 * Math.cos(a), cx + r2 * Math.sin(a), cy - r2 * Math.cos(a));
        }

        // Ponteiro (às "4 horas", o fim do setor) e o centro.
        double a = Math.toRadians(120);
        double len = inner - 3 * s;
        g.setStroke(Color.web("#e8890c"));
        g.setLineWidth(Math.max(1.5, 3 * s));
        g.strokeLine(cx, cy, cx + len * Math.sin(a), cy - len * Math.cos(a));
        g.setFill(dark);
        double dot = Math.max(1.5, 3.2 * s);
        g.fillOval(cx - dot, cy - dot, 2 * dot, 2 * dot);

        SnapshotParameters p = new SnapshotParameters();
        p.setFill(Color.TRANSPARENT);
        return c.snapshot(p, null);
    }
}
