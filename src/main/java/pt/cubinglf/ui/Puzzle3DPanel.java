package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.puzzle.Clock;
import pt.cubinglf.puzzle.PuzzleModels;
import pt.cubinglf.puzzle.Square1;
import pt.cubinglf.puzzle.StickerPuzzle;

/**
 * Vista 3D com botões: animar o scramble (a partir do puzzle resolvido) e abrir numa janela maior.
 * Arrastar com o rato roda o puzzle; duplo clique volta à posição inicial.
 */
public final class Puzzle3DPanel extends StackPane {

    /** Puzzles com vista 3D: todos (autocolantes, Square-1 e Clock). */
    public static boolean supports(Puzzle p) {
        return PuzzleModels.hasModel(p) || p == Puzzle.SQUARE_1 || p == Puzzle.CLOCK;
    }

    private final Views small;
    private final Button play = smallButton("▶", I18n.t("Animar o scramble a partir do puzzle resolvido"));
    private final StackPane holder = new StackPane();
    private final String stylesheet;
    private Puzzle puzzle;
    private String scramble = "";
    private Stage bigStage;
    private Views big;
    private StackPane bigHolder;

    /** As duas vistas (autocolantes e Square-1), criadas só quando são precisas. */
    private static final class Views {
        final double w;
        final double h;
        PuzzleView3D sticker;
        Square1View3D square1;
        ClockView3D clock;

        Views(double w, double h) {
            this.w = w;
            this.h = h;
        }

        View3D show(Puzzle p, String scramble) {
            if (p == Puzzle.CLOCK) {
                if (clock == null) {
                    clock = new ClockView3D(w, h);
                }
                clock.show(Clock.fromScramble(scramble));
                return clock;
            }
            if (p == Puzzle.SQUARE_1) {
                if (square1 == null) {
                    square1 = new Square1View3D(w, h);
                }
                square1.show(Square1.fromScramble(scramble));
                return square1;
            }
            if (sticker == null) {
                sticker = new PuzzleView3D(w, h);
            }
            StickerPuzzle m = PuzzleModels.get(p);
            sticker.show(m, m.applyScramble(StageMask.start(p, m), scramble));
            return sticker;
        }

        void animate(Puzzle p, String scramble, Runnable onDone) {
            animate(p, "", scramble, onDone);
        }

        /** Anima {@code moves} a partir do estado depois de {@code from}. */
        void animate(Puzzle p, String from, String moves, Runnable onDone) {
            show(p, from);
            if (p == Puzzle.CLOCK) {
                clock.animateFrom(Clock.fromScramble(from), moves, onDone);
            } else if (p == Puzzle.SQUARE_1) {
                square1.animateFrom(Square1.fromScramble(from), moves, onDone);
            } else {
                StickerPuzzle m = PuzzleModels.get(p);
                sticker.animateFrom(m, m.applyScramble(StageMask.start(p, m), from), moves, onDone);
            }
        }
    }

    public Puzzle3DPanel(double width, double height, boolean withExpand, String stylesheet) {
        this.stylesheet = stylesheet;
        small = new Views(width, height);
        Tooltip.install(holder, new Tooltip(I18n.t("Arraste para rodar · duplo clique repõe a vista")));
        holder.setPrefSize(width, height);
        play.setOnAction(e -> togglePlay());
        HBox buttons = new HBox(6, play);
        if (withExpand) {
            Button expand = smallButton("⤢", I18n.t("Abrir numa janela maior"));
            expand.setOnAction(e -> openBig());
            buttons.getChildren().add(expand);
        }
        buttons.setAlignment(Pos.BOTTOM_RIGHT);
        buttons.setPickOnBounds(false);
        buttons.setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        StackPane.setAlignment(buttons, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(buttons, new Insets(4));
        getChildren().addAll(holder, buttons);
        setMaxSize(width, height);
    }

    private static Button smallButton(String text, String tip) {
        Button b = new Button(text);
        b.setFocusTraversable(false);
        b.getStyleClass().add("small-button");
        b.setTooltip(new Tooltip(tip));
        return b;
    }

    /** Mostra o puzzle depois do scramble. */
    public void show(Puzzle p, String scr) {
        puzzle = p;
        scramble = scr;
        holder.getChildren().setAll(small.show(p, scr));
        play.setText("▶");
        if (bigStage != null && bigStage.isShowing()) {
            bigHolder.getChildren().setAll(big.show(p, scr));
        }
    }

    /**
     * Passo a passo: mostra o estado depois de {@code before} e, se {@code token} não for null, anima
     * esse movimento. O botão ▶ continua a animar o scramble completo {@code full}.
     */
    public void showStep(Puzzle p, String full, String before, String token) {
        puzzle = p;
        scramble = full;
        play.setText("▶");
        holder.getChildren().setAll(small.show(p, before));
        if (token != null) {
            small.animate(p, before, token, null);
        }
        if (bigStage != null && bigStage.isShowing()) {
            String after = token == null ? before : (before.isEmpty() ? token : before + " " + token);
            bigHolder.getChildren().setAll(big.show(p, after));
        }
    }

    public void clear() {
        puzzle = null;
        holder.getChildren().clear();
        play.setText("▶");
    }

    private View3D current() {
        return holder.getChildren().isEmpty() ? null : (View3D) holder.getChildren().get(0);
    }

    private void togglePlay() {
        View3D v = current();
        if (puzzle == null || v == null) {
            return;
        }
        if (v.isAnimating()) {
            small.show(puzzle, scramble);
            play.setText("▶");
        } else {
            play.setText("■");
            small.animate(puzzle, scramble, () -> play.setText("▶"));
        }
    }

    private void openBig() {
        if (puzzle == null) {
            return;
        }
        if (bigStage == null) {
            big = new Views(620, 560);
            bigHolder = new StackPane();
            bigHolder.setPrefSize(620, 560);
            Button animate = new Button(I18n.t("▶  Animar scramble"));
            animate.setFocusTraversable(false);
            Button reset = new Button(I18n.t("Repor vista"));
            reset.setFocusTraversable(false);
            Label tip = new Label(I18n.t("Arraste para rodar · duplo clique repõe a vista"));
            tip.getStyleClass().add("hint");
            animate.setOnAction(e -> {
                if (puzzle != null) {
                    bigHolder.getChildren().setAll(big.show(puzzle, scramble));
                    big.animate(puzzle, scramble, null);
                }
            });
            reset.setOnAction(e -> {
                if (!bigHolder.getChildren().isEmpty()) {
                    ((View3D) bigHolder.getChildren().get(0)).resetView();
                }
            });
            HBox bar = new HBox(10, animate, reset, tip);
            bar.setAlignment(Pos.CENTER_LEFT);
            bar.setPadding(new Insets(10));
            BorderPane root = new BorderPane(bigHolder);
            root.setBottom(bar);
            root.getStyleClass().add("root");
            Scene scene = new Scene(root);
            scene.getStylesheets().add(stylesheet);
            bigStage = new Stage();
            bigStage.setTitle(I18n.t("Puzzle em 3D"));
            bigStage.setScene(scene);
            Window owner = getScene() == null ? null : getScene().getWindow();
            if (owner != null) {
                bigStage.initOwner(owner);
            }
        }
        bigHolder.getChildren().setAll(big.show(puzzle, scramble));
        bigStage.show();
        bigStage.toFront();
    }
}
