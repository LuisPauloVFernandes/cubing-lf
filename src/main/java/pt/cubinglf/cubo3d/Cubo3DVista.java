package pt.cubinglf.cubo3d;


import pt.cubinglf.I18n;
import java.security.SecureRandom;
import java.util.List;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import pt.cubinglf.cronometro.CronometroVista;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.puzzle.Alg;
import pt.cubinglf.scramble.Scrambler;
import pt.cubinglf.ui.Puzzle3DPanel;
import pt.cubinglf.ui.View3D;

/**
 * Secção Cubo 3D: escolhe-se o puzzle, escreve-se (ou gera-se) uma sequência de
 * movimentos e vê-se o resultado em 3D, com animação a partir do puzzle resolvido.
 * Usa as vistas 3D da app antiga (todos os puzzles WCA e o FTO).
 */
public class Cubo3DVista extends BorderPane {

    private final ComboBox<Puzzle> puzzleBox = new ComboBox<>();
    private final TextArea moves = new TextArea();
    private final Label info = new Label();
    private final Puzzle3DPanel panel;
    private final Scrambler scrambler = new Scrambler(new SecureRandom());
    private int pedido;

    public Cubo3DVista() {
        getStyleClass().addAll("root", "cubo3d");
        getStylesheets().add(CronometroVista.stylesheet());
        setPadding(new Insets(20));

        panel = new Puzzle3DPanel(620, 520, true, CronometroVista.stylesheet());

        List<Puzzle> puzzles = Puzzle.cubeCategories().stream().filter(Puzzle3DPanel::supports).toList();
        puzzleBox.getItems().setAll(puzzles);
        puzzleBox.setValue(Puzzle.CUBE_3);
        puzzleBox.setOnAction(e -> {
            moves.clear();
            mostrar();
        });

        moves.setPromptText(I18n.t("Escreve movimentos (ex.: R U R' U') ou gera um scramble"));
        moves.setWrapText(true);
        moves.setPrefRowCount(4);
        moves.getStyleClass().add("scramble");
        moves.setStyle("-fx-font-size: 18px;");
        moves.textProperty().addListener((o, a, b) -> info.setText(""));

        Button gerar = botao(I18n.t("Scramble aleatório"), I18n.t("Gera um scramble oficial para este puzzle"), this::gerar);
        Button ver = botao(I18n.t("Mostrar"), I18n.t("Mostra o puzzle depois destes movimentos"), this::mostrar);
        Button inverter = botao(I18n.t("Inverter"), I18n.t("Troca pela sequência inversa (desfaz os movimentos)"), this::inverter);
        Button limpar = botao(I18n.t("Repor"), I18n.t("Volta ao puzzle resolvido"), () -> {
            moves.clear();
            mostrar();
        });

        Slider velocidade = new Slider(0.25, 3, 1);
        velocidade.setPrefWidth(160);
        velocidade.setTooltip(new Tooltip(I18n.t("Velocidade da animação")));
        velocidade.valueProperty().addListener((o, a, v) -> View3D.setSpeed(v.doubleValue()));

        Label titulo = new Label(I18n.t("Cubo 3D"));
        titulo.getStyleClass().add("section-title");
        titulo.setStyle("-fx-font-size: 24px;");

        Region espaco = new Region();
        HBox.setHgrow(espaco, Priority.ALWAYS);
        HBox topo = new HBox(12, titulo, espaco, new Label(I18n.t("Puzzle")), puzzleBox,
                new Label(I18n.t("Velocidade")), velocidade);
        topo.setAlignment(Pos.CENTER_LEFT);
        topo.setPadding(new Insets(0, 0, 14, 0));

        HBox botoes = new HBox(8, gerar, ver, inverter, limpar);
        botoes.setAlignment(Pos.CENTER_LEFT);

        Label dica = new Label(I18n.t("Arrasta o cubo para o rodar · duplo clique repõe a vista · ▶ anima a sequência · ⤢ abre maior"));
        dica.getStyleClass().add("hint");

        VBox baixo = new VBox(10, moves, botoes, info, dica);
        baixo.setPadding(new Insets(14, 0, 0, 0));

        StackPane centro = new StackPane(panel);
        centro.getStyleClass().add("panel");

        setTop(topo);
        setCenter(centro);
        setBottom(baixo);
        mostrar();
    }

    private static Button botao(String texto, String dica, Runnable acao) {
        Button b = new Button(texto);
        b.setTooltip(new Tooltip(dica));
        b.setOnAction(e -> acao.run());
        return b;
    }

    private void mostrar() {
        Puzzle p = puzzleBox.getValue();
        String texto = moves.getText().trim().replaceAll("\\s+", " ");
        try {
            panel.show(p, texto);
            if (!texto.isEmpty() && Alg.isValid(texto)) {
                info.setText(Alg.counts(Alg.parse(texto)));
            }
        } catch (RuntimeException e) {
            info.setText(I18n.t("Não percebi estes movimentos para o ") + p.label() + ".");
        }
    }

    private void gerar() {
        Puzzle p = puzzleBox.getValue();
        int meu = ++pedido;
        info.setText(I18n.t("A gerar…"));
        CronometroVista.noFioDosScrambles(() -> scrambler.generate(p))
                .whenComplete((s, erro) -> Platform.runLater(() -> {
                    if (meu != pedido || p != puzzleBox.getValue()) {
                        return; // entretanto mudou o puzzle ou pediu outro
                    }
                    if (erro != null) {
                        info.setText(I18n.t("Não foi possível gerar o scramble."));
                        return;
                    }
                    moves.setText(s);
                    mostrar();
                }));
    }

    private void inverter() {
        String texto = moves.getText().trim();
        if (texto.isEmpty()) {
            return;
        }
        if (!Alg.isValid(texto)) {
            info.setText(I18n.t("Só sei inverter sequências na notação de cubo (ex.: R U R' U')."));
            return;
        }
        moves.setText(Alg.toString(Alg.invert(Alg.parse(texto))));
        mostrar();
    }
}
