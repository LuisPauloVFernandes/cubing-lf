package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import java.util.Locale;
import java.util.Optional;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.Solve;
import pt.cubinglf.model.TimeFormat;
import pt.cubinglf.puzzle.Alg;
import pt.cubinglf.puzzle.PuzzleModels;
import pt.cubinglf.puzzle.Reconstruction;
import pt.cubinglf.puzzle.StickerPuzzle;

/**
 * Escrever e rever a reconstrução de um solve: a solução feita, verificada com o scramble, com a
 * contagem de movimentos (HTM, QTM, STM, ETM), o TPS e o 3D a reproduzi-la a partir do cubo baralhado.
 */
public final class ReconstructionDialog {

    private static final ButtonType GUARDAR = new ButtonType(I18n.t("Guardar"), ButtonBar.ButtonData.OK_DONE);
    private static final ButtonType APAGAR = new ButtonType(I18n.t("Apagar reconstrução"), ButtonBar.ButtonData.LEFT);

    private ReconstructionDialog() {
    }

    /**
     * Mostra o diálogo. Devolve o texto novo da reconstrução ("" para apagar), ou vazio se cancelar.
     */
    public static Optional<String> show(Window owner, Solve solve, String css) {
        Puzzle p = solve.puzzle();
        boolean cube = Reconstruction.isCube(p);
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(owner);
        d.setTitle(I18n.t("Reconstrução"));
        d.setHeaderText(p.label() + "  ·  " + TimeFormat.format(solve)
                + I18n.t("\nEscreva a solução que fez (pode pôr comentários com //")
                + (cube ? I18n.t(", comutadores [R, U], conjugados [R: U] e repetições (R U)3") : "") + ").");

        Label scr = new Label(I18n.t("Scramble: ") + solve.scramble());
        scr.setWrapText(true);
        scr.setMaxWidth(560);
        TextArea area = new TextArea(solve.reconstruction());
        area.setWrapText(true);
        area.setPrefRowCount(8);
        area.setPrefWidth(400);
        area.setPromptText(cube ? I18n.t("ex.:\ny' R' D2 F // cruz\nU R U' R' // 1.º par\n...") : I18n.t("movimentos separados por espaços"));
        Label status = new Label();
        status.setWrapText(true);
        status.setMaxWidth(560);
        status.getStyleClass().add("hint");

        StickerPuzzle model = PuzzleModels.get(p);
        int[] scrambled = model.applyScramble(model.solvedState(), solve.scramble());
        PuzzleView3D view = new PuzzleView3D(240, 220);
        view.show(model, scrambled);

        long millis = solve.timeMillis();
        Runnable update = () -> {
            String text = area.getText();
            if (text.isBlank()) {
                status.setText(I18n.t("Ainda sem reconstrução."));
                view.stopAnimation();
                view.show(model, scrambled);
                return;
            }
            Reconstruction.Result r = Reconstruction.check(p, solve.scramble(), text);
            if (r.error() != null) {
                status.setText("✗ " + r.error());
                return;
            }
            status.setText(r.counts() + String.format(Locale.ROOT, I18n.t("  ·  %.2f TPS"), r.tps(millis))
                    + (r.solves() ? I18n.t("  ·  ✓ resolve o cubo") : I18n.t("  ·  ✗ ainda não resolve o cubo")));
            if (!view.isAnimating()) {
                view.show(model, model.applyScramble(scrambled, r.moves()));
            }
        };
        area.textProperty().addListener((o, a, b) -> update.run());
        update.run();

        Button play = new Button(I18n.t("▶ Ver"));
        play.setTooltip(new Tooltip(I18n.t("Reproduz a solução no 3D a partir do cubo baralhado")));
        play.setOnAction(e -> {
            Reconstruction.Result r = Reconstruction.check(p, solve.scramble(), area.getText());
            if (r.error() == null && !r.moves().isEmpty()) {
                view.stopAnimation();
                view.animateFrom(model, scrambled, r.moves(), null);
            }
        });
        HBox tools = new HBox(8, play);
        if (cube) {
            Button simplify = new Button(I18n.t("Simplificar"));
            simplify.setTooltip(new Tooltip(I18n.t("Junta movimentos seguidos da mesma camada (R R → R2, R R' → nada); tira os comentários")));
            simplify.setOnAction(e -> {
                try {
                    area.setText(Alg.toString(Alg.simplify(Alg.parse(area.getText()))));
                } catch (IllegalArgumentException ex) {
                    status.setText("✗ " + ex.getMessage());
                }
            });
            tools.getChildren().add(simplify);
        }
        tools.setAlignment(Pos.CENTER_LEFT);

        VBox left = new VBox(8, area, tools);
        HBox.setHgrow(left, Priority.ALWAYS);
        VBox.setVgrow(area, Priority.ALWAYS);
        HBox middle = new HBox(12, left, view);
        VBox box = new VBox(10, scr, middle, status);
        box.setPadding(new Insets(10));
        d.getDialogPane().setContent(box);
        d.getDialogPane().getButtonTypes().setAll(GUARDAR, Buttons.CANCELAR);
        if (!solve.reconstruction().isEmpty()) {
            d.getDialogPane().getButtonTypes().add(0, APAGAR);
        }
        if (css != null) {
            d.getDialogPane().getStylesheets().add(css);
        }
        d.getDialogPane().lookupButton(GUARDAR).addEventFilter(ActionEvent.ACTION, e -> {
            if (!area.getText().isBlank() && Reconstruction.check(p, solve.scramble(), area.getText()).error() != null) {
                e.consume(); // não guarda com movimentos inválidos
            }
        });
        javafx.application.Platform.runLater(area::requestFocus);
        Optional<ButtonType> b = d.showAndWait();
        view.stopAnimation();
        if (b.isEmpty() || b.get() == Buttons.CANCELAR) {
            return Optional.empty();
        }
        return Optional.of(b.get() == APAGAR ? "" : area.getText().trim());
    }
}
