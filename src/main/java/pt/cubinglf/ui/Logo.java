package pt.cubinglf.ui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javafx.geometry.Bounds;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.SVGPath;

/**
 * O logo, lido dos SVG nos recursos ({@code logo-horizontal.svg}: ícone à esquerda e
 * texto à direita; {@code logo.svg}: ícone por cima do texto). Cada {@code <path>} passa a um
 * {@link SVGPath} do JavaFX com a sua cor, por isso o logo fica nítido em qualquer tamanho.
 */
public final class Logo {

    private static final Pattern PATH = Pattern.compile("<path[^>]*?\\sd=\"([^\"]+)\"[^>]*?fill=\"(#[0-9a-fA-F]{6})\"([^>]*)>");

    private Logo() {
    }

    /** Azul-escuro do logo original (passa a outra cor nos fundos escuros). */
    private static final String NAVY = "#142033";

    /** Logo horizontal com a largura indicada (em píxeis), nas cores originais. */
    public static Group horizontal(double width) {
        return load("logo-horizontal.svg", width, null);
    }

    /** Logo horizontal com o azul-escuro trocado por outra cor (ex.: branco num fundo escuro). */
    public static Group horizontal(double width, Color instead) {
        return load("logo-horizontal.svg", width, instead);
    }

    /** Logo com o ícone por cima do texto, com a largura indicada. */
    public static Group stacked(double width) {
        return load("logo.svg", width, null);
    }

    /** Número de caminhos do símbolo (os 7 quadrados); o caminho seguinte é o texto do logo. */
    private static final int SIMBOLO = 7;

    /**
     * Só o símbolo dos quadrados (sem o texto desenhado, que diz «Cubing LPF»),
     * para pôr ao lado do nome «Cubing LF» escrito como texto.
     */
    public static Group simbolo(double width, Color instead) {
        return load("logo-horizontal.svg", width, instead, SIMBOLO);
    }

    static Group load(String resource, double width, Color instead) {
        return load(resource, width, instead, Integer.MAX_VALUE);
    }

    static Group load(String resource, double width, Color instead, int maxPaths) {
        Group g = new Group();
        try (InputStream in = Logo.class.getResourceAsStream("/pt/cubinglf/" + resource)) {
            if (in == null) {
                return g;
            }
            Matcher m = PATH.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            while (m.find() && g.getChildren().size() < maxPaths) {
                SVGPath p = new SVGPath();
                p.setContent(m.group(1));
                boolean navy = m.group(2).equalsIgnoreCase(NAVY);
                p.setFill(navy && instead != null ? instead : Color.web(m.group(2))); // o vermelho fica sempre
                if (m.group(3).contains("evenodd")) {
                    p.setFillRule(FillRule.EVEN_ODD);
                }
                g.getChildren().add(p);
            }
        } catch (IOException e) {
            return g;
        }
        Bounds b = g.getBoundsInLocal();
        if (b.getWidth() > 0) {
            double s = width / b.getWidth();
            // Escala à volta da origem e volta a pôr o canto do logo em (0, 0).
            g.getTransforms().add(new javafx.scene.transform.Scale(s, s, 0, 0));
            g.getTransforms().add(0, new javafx.scene.transform.Translate(-b.getMinX() * s, -b.getMinY() * s));
        }
        // Dentro de outro grupo, para o tamanho que os painéis veem já incluir a escala.
        return new Group(g);
    }
}
