package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

/**
 * Janela de abertura (como a do pCubes), nas cores escuras da aplicação: o logo em branco
 * (só o quadrado vermelho mantém a cor), o nome e a versão, e os créditos. Fica alguns segundos à vista
 * enquanto se prepara o solver do puzzle escolhido.
 */
public final class SplashWindow {

    public static final String VERSION = "0.1.0";

    /** Tempo mínimo à vista (milissegundos). */
    public static final long MIN_MILLIS = 3000;

    private static final double W = 560;
    private static final double H = 300;
    private static final String RED = "#ff3535";

    private final Stage stage = new Stage(StageStyle.TRANSPARENT);

    public SplashWindow() {
        // Símbolo dos quadrados (do logo) e o nome escrito ao lado.
        Group logo = Logo.simbolo(78, Color.WHITE);
        Label nome = new Label(I18n.t("Cubing LF"));
        nome.setStyle("-fx-text-fill: white; -fx-font-family: 'Segoe UI'; -fx-font-size: 66px; -fx-font-weight: bold;");
        javafx.scene.layout.HBox logoBox = new javafx.scene.layout.HBox(24, logo, nome);
        logoBox.setAlignment(Pos.CENTER);
        logoBox.setPadding(new Insets(0, 0, 0, 0));

        Rectangle line = new Rectangle(400, 3, Color.web(RED));
        line.setArcWidth(3);
        line.setArcHeight(3);

        Label subtitle = new Label(I18n.t("Cronómetro · Cubo 3D · Solver · Aprender  ·  versão ") + VERSION);
        subtitle.setStyle("-fx-text-fill: #aeb4be; -fx-font-family: 'Segoe UI'; -fx-font-size: 14px;");

        Label credits = new Label(I18n.t("Desenvolvido por LPF  ·  2026"));
        credits.setStyle("-fx-text-fill: #c8ccd4; -fx-font-family: 'Segoe UI'; -fx-font-size: 13px;");
        Label openSource = new Label(I18n.t("Projeto de código aberto"));
        openSource.setStyle("-fx-text-fill: #8a8f99; -fx-font-family: 'Segoe UI'; -fx-font-size: 11px;");

        Region gap = new Region();
        VBox.setVgrow(gap, Priority.ALWAYS);
        VBox content = new VBox(12, logoBox, line, subtitle, gap, credits, openSource);
        content.setAlignment(Pos.TOP_CENTER);
        content.setPadding(new Insets(34, 40, 22, 40));
        VBox.setMargin(openSource, new Insets(-6, 0, 0, 0));

        // Fundo: as cores da janela principal (#1d1f24) com um aro discreto.
        Rectangle card = new Rectangle(W, H, Color.web("#1d1f24"));
        card.setArcWidth(22);
        card.setArcHeight(22);
        card.setStroke(Color.web("#343741"));
        card.setStrokeWidth(1);
        card.setEffect(new DropShadow(18, Color.rgb(0, 0, 0, 0.55)));
        StackPane root = new StackPane(card, content);
        root.setPadding(new Insets(20)); // espaço para a sombra
        root.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(root, W + 40, H + 40);
        scene.setFill(Color.TRANSPARENT);
        stage.setScene(scene);
        stage.setTitle(I18n.t("Cubing LF"));
        stage.centerOnScreen();
    }

    /** Mostra a janela, a aparecer devagar. */
    public void show() {
        stage.getScene().getRoot().setOpacity(0);
        stage.show();
        FadeTransition fade = new FadeTransition(Duration.millis(400), stage.getScene().getRoot());
        fade.setToValue(1);
        fade.play();
    }

    /** Fecha com um esvanecer. */
    public void close() {
        FadeTransition fade = new FadeTransition(Duration.millis(400), stage.getScene().getRoot());
        fade.setToValue(0);
        fade.setOnFinished(e -> stage.close());
        fade.play();
    }
}
