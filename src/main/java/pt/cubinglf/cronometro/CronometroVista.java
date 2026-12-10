package pt.cubinglf.cronometro;


import pt.cubinglf.I18n;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.prefs.Preferences;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuItem;
import javafx.scene.control.MenuButton;
import javafx.scene.control.Menu;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import pt.cubinglf.model.Penalty;
import pt.cubinglf.model.Puzzle;
import pt.cubinglf.model.Solve;
import pt.cubinglf.model.TimeFormat;
import pt.cubinglf.model.TrainingMode;
import pt.cubinglf.scramble.Scrambler;
import pt.cubinglf.stats.Stats;
import pt.cubinglf.storage.SolveStore;
import pt.cubinglf.timer.InspectionSounds;
import pt.cubinglf.timer.StackmatDecoder;
import pt.cubinglf.timer.StackmatInput;
import pt.cubinglf.timer.TimerEngine;
import pt.cubinglf.timer.TimerEngine.State;
import pt.cubinglf.ui.HistoryWindow;
import pt.cubinglf.ui.Buttons;
import pt.cubinglf.ui.EventDialogs;
import pt.cubinglf.ui.ReconstructionDialog;
import pt.cubinglf.ui.StageMask;
import pt.cubinglf.puzzle.FewestMoves;
import pt.cubinglf.ui.Puzzle3DPanel;
import pt.cubinglf.ui.ScrambleView;
import pt.cubinglf.ui.ScrambleText;

/**
 * Secção Cronómetro da Cubing LF (vem da app antiga «Cronómetro de Cubos»).
 * É um painel: as teclas só contam enquanto a secção está à vista.
 */
public class CronometroVista extends BorderPane {

    /** Nó antigo das preferências, de onde se copiam na primeira vez. */
    private static final String PREFS_ANTIGAS = "pt/cubos/cronometro";
    private static final Path DATA_FILE =
            pt.cubinglf.Dados.ficheiro("tempos.tsv", ".cronometro-cubos/tempos.tsv");
    private static final int[] AVERAGES = {3, 5, 12, 100};
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private final TimerEngine engine = new TimerEngine(System::nanoTime);
    private final Scrambler scrambler = new Scrambler(new SecureRandom());
    private final Preferences prefs = pt.cubinglf.Dados.preferencias(CronometroVista.class, PREFS_ANTIGAS);
    private final SolveStore store = new SolveStore(DATA_FILE);
    private ComboBox<Puzzle> puzzleBox;
    private final ObservableList<Solve> listItems = FXCollections.observableArrayList();
    /** Um só fio para os scrambles e para preparar os solvers (no arranque e depois). */
    private static final ExecutorService scrambleExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "scrambles");
        t.setDaemon(true);
        return t;
    });
    /** Próximo scramble já preparado para cada puzzle, para não haver espera entre solves. */
    private final Map<String, CompletableFuture<String>> prepared = new java.util.HashMap<>();
    private final ScrambleView scrambleView = new ScrambleView(440, 250);
    private Puzzle3DPanel panel3d;
    private HBox scrambleBox;
    private String view = "ambos";
    private int scrambleRequest;
    private final InspectionSounds sounds = new InspectionSounds();
    private final ComboBox<Integer> sessionBox = new ComboBox<>();
    private HistoryWindow history;
    private pt.cubinglf.ui.HelpWindow help;
    private boolean lastInspecting;
    private boolean updatingSessions;

    private Stage stage;
    private Puzzle puzzle;
    private int session = 1;
    private TrainingMode mode = TrainingMode.OFFICIAL;
    private final ComboBox<TrainingMode> modeBox = new ComboBox<>();
    private boolean updatingModes;
    private StackmatInput stackmat;
    private String stackmatDevice = "";
    private StackmatDecoder.Packet stackmatPacket;
    private final MenuButton stackmatMenu = new MenuButton(I18n.t("Stackmat"));
    private String stackmatStatus = "";
    private String scramble;
    private List<Solve> current = List.of();
    private boolean spaceDown;
    private String timeStyle = "";
    private State lastState;

    private final Label timeLabel = new Label("0.00");
    private final ScrambleText scrambleText = new ScrambleText();
    private final Label stepLabel = new Label();
    private HBox stepBar;
    private int step;
    private final Label hintLabel = new Label();
    private final Label recordLabel = new Label();
    private final Label countLabel = new Label();
    private final Label meanLabel = new Label();
    private final Label singleCurrent = statValue();
    private final Label singleBest = statValue();
    private final Label[] avgName = new Label[AVERAGES.length];
    private final Label listTitle = new Label(I18n.t("Tempos"));
    private final Button addBtn = new Button(I18n.t("Adicionar tempo..."));
    private boolean inspectionPref;
    private boolean maskPref = true;
    /** Multi-cegas: número de cubos, qual dos scrambles se está a ver e a barra com os dois. */
    private final javafx.scene.control.Spinner<Integer> mbldCount = new javafx.scene.control.Spinner<>(2, 99, 2);
    private final ComboBox<Integer> mbldPick = new ComboBox<>();
    private boolean updatingPick;
    private HBox mbldBar;
    /** Scramble que está desenhado (no Multi-cegas, só o do cubo escolhido). */
    private String shown;
    private final Label[] avgCurrent = new Label[AVERAGES.length];
    private final Label[] avgBest = new Label[AVERAGES.length];
    private VBox topBox;
    private VBox sidePanel;
    private HBox penaltyBar;

    /**
     * Prepara, no fio dos scrambles, os solvers de que o puzzle escolhido precisa para o
     * primeiro scramble. O futuro acaba quando esses estão prontos; os outros ficam em fila
     * para depois (o fio faz uma coisa de cada vez). Chama-se durante o splash.
     */
    public static CompletableFuture<Void> preparar() {
        Preferences p = pt.cubinglf.Dados.preferencias(CronometroVista.class, PREFS_ANTIGAS);
        Puzzle first = Puzzle.fromName(p.get("puzzle", Puzzle.CUBE_3.name()));
        List<Scrambler.WarmUp> steps = Scrambler.warmUpSteps();
        List<Scrambler.WarmUp> needed = steps.stream().filter(w -> w.neededBy(first)).toList();
        List<Scrambler.WarmUp> later = steps.stream().filter(w -> !w.neededBy(first)).toList();
        CompletableFuture<Void> ready = CompletableFuture.runAsync(() -> {
            for (Scrambler.WarmUp w : needed) {
                w.task().run();
            }
        }, scrambleExecutor);
        for (Scrambler.WarmUp w : later) {
            scrambleExecutor.execute(w.task());
        }
        return ready;
    }

    /**
     * Corre uma tarefa no fio dos scrambles. As outras secções usam-no para não
     * prepararem os solvers ao mesmo tempo que o cronómetro.
     */
    public static <T> CompletableFuture<T> noFioDosScrambles(java.util.function.Supplier<T> tarefa) {
        return CompletableFuture.supplyAsync(tarefa, scrambleExecutor);
    }

    /** Cria a secção. A janela serve de dona aos diálogos. */
    public CronometroVista(Stage stage) {
        this.stage = stage;
        try {
            int skipped = store.load();
            if (skipped > 0) {
                alert(Alert.AlertType.WARNING, skipped + I18n.t(" linha(s) do ficheiro de tempos não foram lidas."));
            }
        } catch (IOException e) {
            alert(Alert.AlertType.ERROR, I18n.t("Não foi possível ler os tempos:\n") + e.getMessage());
        }

        puzzle = Puzzle.fromName(prefs.get("puzzle", Puzzle.CUBE_3.name()));
        inspectionPref = prefs.getBoolean("inspecao", true);
        maskPref = prefs.getBoolean("destaque", true);
        try {
            pt.cubinglf.puzzle.StickerPuzzles.setCubeScheme(
                    pt.cubinglf.puzzle.StickerPuzzles.CubeScheme.valueOf(prefs.get("cores", "WESTERN")));
        } catch (IllegalArgumentException e) {
            // valor antigo ou estragado: fica o ocidental
        }
        mbldCount.getValueFactory().setValue(Math.max(2, prefs.getInt("mbld.cubos", 2)));
        engine.setListener(this::onSolved);
        sounds.setEnabled(prefs.getBoolean("sons", true));
        view = prefs.get("vista", "ambos");
        mode = savedMode(puzzle);
        session = savedSession(puzzle);

        // O tema antigo (app.css) aplica-se só a esta secção; a classe "root" faz valer as suas variáveis.
        getStyleClass().addAll("root", "cronometro");
        getStylesheets().add(stylesheet());
        setTop(buildTop());
        setCenter(buildCenter());
        setRight(buildSide());
        setPadding(new Insets(16));

        // As teclas do cronómetro só contam enquanto a secção está na janela.
        javafx.event.EventHandler<KeyEvent> pressed = this::onKeyPressed;
        javafx.event.EventHandler<KeyEvent> released = this::onKeyReleased;
        sceneProperty().addListener((obs, old, scene) -> {
            if (old != null) {
                old.removeEventFilter(KeyEvent.KEY_PRESSED, pressed);
                old.removeEventFilter(KeyEvent.KEY_RELEASED, released);
                spaceDown = false;
                engine.abortHold();
            }
            if (scene != null) {
                scene.addEventFilter(KeyEvent.KEY_PRESSED, pressed);
                scene.addEventFilter(KeyEvent.KEY_RELEASED, released);
                Platform.runLater(this::requestFocus);
            }
        });

        stage.focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) {
                spaceDown = false;
                engine.abortHold();
            }
        });

        applyEvent();
        newScramble();
        refreshSolves();
        String savedStackmat = prefs.get("stackmat", "");
        if (!savedStackmat.isEmpty() && StackmatInput.devices().contains(savedStackmat)) {
            selectStackmat(savedStackmat);
        }

        new AnimationTimer() {
            @Override
            public void handle(long now) {
                refreshTimer();
            }
        }.start();
    }

    /** O tema do cronómetro, para esta secção e para as janelas e diálogos que abre. */
    public static String stylesheet() {
        return CronometroVista.class.getResource("app.css").toExternalForm();
    }

    // ---------------------------------------------------------------- layout

    private VBox buildTop() {
        puzzleBox = new ComboBox<>(FXCollections.observableArrayList(Puzzle.values()));
        puzzleBox.setValue(puzzle);
        puzzleBox.setFocusTraversable(false);
        puzzleBox.valueProperty().addListener((obs, old, p) -> {
            if (p != null) {
                engine.cancel();
                puzzle = p;
                prefs.put("puzzle", p.name());
                mode = savedMode(p);
                refreshModes();
                session = savedSession(p);
                recordLabel.setText("");
                applyEvent();
                newScramble();
                refreshSolves();
            }
        });

        CheckMenuItem inspectionItem = new CheckMenuItem(I18n.t("Inspeção de 15 s (nunca nas cegas nem no FMC)"));
        inspectionItem.setSelected(inspectionPref);
        inspectionItem.selectedProperty().addListener((obs, old, on) -> {
            engine.cancel();
            inspectionPref = on;
            applyEvent();
            prefs.putBoolean("inspecao", on);
            onStateChanged(engine.state());
        });
        CheckMenuItem soundItem = new CheckMenuItem(I18n.t("Sons na inspeção (8 s, 12 s, +2, DNF)"));
        soundItem.setSelected(sounds.isEnabled());
        soundItem.selectedProperty().addListener((obs, old, on) -> {
            sounds.setEnabled(on);
            prefs.putBoolean("sons", on);
        });
        ToggleGroup viewGroup = new ToggleGroup();
        Menu viewMenu = new Menu(I18n.t("Desenho do scramble"));
        for (String[] v : new String[][] {{"ambos", I18n.t("Planificação e 3D")}, {"2d", I18n.t("Só planificação")}, {"3d", I18n.t("Só 3D")}}) {
            RadioMenuItem item = new RadioMenuItem(v[1]);
            item.setToggleGroup(viewGroup);
            item.setSelected(v[0].equals(view));
            item.setOnAction(e -> {
                view = v[0];
                prefs.put("vista", view);
                applyView();
            });
            viewMenu.getItems().add(item);
        }
        MenuItem exportItem = new MenuItem(I18n.t("Exportar CSV..."));
        exportItem.setOnAction(e -> exportCsv());
        CheckMenuItem maskItem = new CheckMenuItem(I18n.t("Destacar a etapa nos treinos (peças fora da etapa a cinzento)"));
        maskItem.setSelected(maskPref);
        maskItem.selectedProperty().addListener((obs, old, on) -> {
            maskPref = on;
            prefs.putBoolean("destaque", on);
            if (shown != null) {
                StageMask.set(puzzle, mode, maskPref);
                goToStep(step); // redesenha no passo atual
            }
        });
        Menu speedMenu = new Menu(I18n.t("Velocidade da animação 3D"));
        ToggleGroup speedGroup = new ToggleGroup();
        double savedSpeed = prefs.getDouble("velocidade", 1);
        pt.cubinglf.ui.View3D.setSpeed(savedSpeed);
        for (double sp : new double[] {0.25, 0.5, 1, 2, 4}) {
            RadioMenuItem item = new RadioMenuItem((sp == Math.rint(sp) ? String.valueOf((int) sp) : String.valueOf(sp)) + "×");
            item.setToggleGroup(speedGroup);
            item.setSelected(sp == savedSpeed);
            item.setOnAction(e -> {
                pt.cubinglf.ui.View3D.setSpeed(sp);
                prefs.putDouble("velocidade", sp);
            });
            speedMenu.getItems().add(item);
        }
        Menu colourMenu = new Menu(I18n.t("Cores dos cubos"));
        ToggleGroup colourGroup = new ToggleGroup();
        for (var s : pt.cubinglf.puzzle.StickerPuzzles.CubeScheme.values()) {
            RadioMenuItem item = new RadioMenuItem(s.label());
            item.setToggleGroup(colourGroup);
            item.setSelected(s.name().equals(prefs.get("cores", "WESTERN")));
            item.setOnAction(e -> {
                prefs.put("cores", s.name());
                pt.cubinglf.puzzle.StickerPuzzles.setCubeScheme(s);
                pt.cubinglf.puzzle.PuzzleModels.clear();
                if (shown != null) {
                    goToStep(step); // redesenha com as cores novas
                }
            });
            colourMenu.getItems().add(item);
        }
        MenuItem imageItem = new MenuItem(I18n.t("Gravar imagem do scramble..."));
        imageItem.setOnAction(e -> saveImage());
        MenuButton optionsMenu = new MenuButton(I18n.t("Opções"), null, inspectionItem, soundItem, viewMenu, maskItem,
                speedMenu, colourMenu, new SeparatorMenuItem(), imageItem, exportItem);
        optionsMenu.setFocusTraversable(false);

        modeBox.setFocusTraversable(false);
        modeBox.setPrefWidth(200);
        modeBox.valueProperty().addListener((obs, old, m) -> {
            if (m != null && !updatingModes && m != mode) {
                engine.cancel();
                mode = m;
                prefs.put("modo." + puzzle.name(), m.code());
                modeBox.setTooltip(new Tooltip(m.description()));
                session = savedSession(puzzle);
                recordLabel.setText("");
                newScramble();
                refreshSolves();
            }
        });
        refreshModes();

        stackmatMenu.setFocusTraversable(false);
        stackmatMenu.setTooltip(new Tooltip(I18n.t("Usar um Stackmat ligado à entrada de áudio (microfone ou linha)")));
        stackmatMenu.setOnShowing(e -> buildStackmatMenu());
        buildStackmatMenu();

        Button newScrambleBtn = button(I18n.t("Novo scramble"), this::newScramble);
        addBtn.setOnAction(e -> addManualTime());
        addBtn.setFocusTraversable(false);
        addBtn.setMinWidth(Region.USE_PREF_SIZE);

        mbldCount.setPrefWidth(70);
        mbldCount.setFocusTraversable(false);
        mbldCount.setTooltip(new Tooltip(I18n.t("Número de cubos da tentativa (10 minutos por cubo, até 60 minutos)")));
        mbldCount.valueProperty().addListener((obs, old, n) -> {
            if (n != null && !n.equals(old)) {
                prefs.putInt("mbld.cubos", n);
                if (puzzle.isMultiBlind()) {
                    engine.cancel();
                    newScramble();
                }
            }
        });
        mbldPick.setFocusTraversable(false);
        mbldPick.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Integer n) {
                return n == null ? "" : I18n.t("Cubo ") + n + I18n.t(" de ") + mbldPick.getItems().size();
            }

            @Override
            public Integer fromString(String s) {
                return Integer.parseInt(s.replaceAll(" de .*", "").replaceAll("\\D", ""));
            }
        });
        mbldPick.valueProperty().addListener((obs, old, k) -> {
            if (k != null && !updatingPick && scramble != null) {
                display(puzzle, scramble.split("\n")[k - 1]);
            }
        });
        Button copyAll = smallButton("⧉", I18n.t("Copiar todos os scrambles (para imprimir)"), () -> {
            if (scramble != null) {
                String[] parts = scramble.split("\n");
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < parts.length; i++) {
                    sb.append(i + 1).append(". ").append(parts[i]).append(System.lineSeparator());
                }
                ClipboardContent c = new ClipboardContent();
                c.putString(sb.toString());
                Clipboard.getSystemClipboard().setContent(c);
            }
        });
        mbldBar = new HBox(8, fixedLabel(I18n.t("Cubos:")), mbldCount, mbldPick, copyAll);
        mbldBar.setAlignment(Pos.CENTER_LEFT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bar = new HBox(12, fixedLabel(I18n.t("Puzzle:")), puzzleBox, modeBox, mbldBar, spacer,
                newScrambleBtn, addBtn, stackmatMenu, optionsMenu, buildHelpMenu());
        bar.setAlignment(Pos.CENTER_LEFT);

        scrambleText.setOnSelect(k -> goToStep(k));
        stepLabel.getStyleClass().add("hint");
        Button first = smallButton("⏮", I18n.t("Início (puzzle resolvido) · tecla Home"), () -> goToStep(0));
        Button prev = smallButton("◀", I18n.t("Movimento anterior · tecla ←"), () -> goToStep(step - 1));
        Button next = smallButton("▶", I18n.t("Movimento seguinte · tecla →"), () -> goToStep(step + 1));
        Button last = smallButton("⏭", I18n.t("Fim (scramble completo) · tecla End"), () -> goToStep(Integer.MAX_VALUE));
        stepBar = new HBox(6, first, prev, stepLabel, next, last);
        stepBar.setAlignment(Pos.CENTER);
        stepLabel.setMinWidth(70);
        stepLabel.setAlignment(Pos.CENTER);

        topBox = new VBox(10, bar, scrambleText, stepBar);
        topBox.setPadding(new Insets(0, 0, 10, 0));
        return topBox;
    }

    private VBox buildCenter() {
        timeLabel.getStyleClass().add("time");
        hintLabel.getStyleClass().add("hint");
        recordLabel.getStyleClass().add("record");

        penaltyBar = new HBox(10,
                button("OK", () -> setLastPenalty(Penalty.NONE)),
                button("+2", () -> setLastPenalty(Penalty.PLUS_TWO)),
                button("DNF", () -> setLastPenalty(Penalty.DNF)),
                button(I18n.t("Apagar"), () -> {
                    if (!current.isEmpty()) {
                        deleteSolve(current.get(current.size() - 1));
                    }
                }));
        penaltyBar.setAlignment(Pos.CENTER);

        panel3d = new Puzzle3DPanel(280, 250, true, getClass().getResource("app.css").toExternalForm());
        scrambleBox = new HBox(12, scrambleView, panel3d);
        scrambleBox.setAlignment(Pos.CENTER);
        VBox center = new VBox(18, timeLabel, recordLabel, penaltyBar, hintLabel, scrambleBox);
        center.setAlignment(Pos.CENTER);
        return center;
    }

    private VBox buildSide() {
        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(6);
        grid.add(statHeader(""), 0, 0);
        grid.add(statHeader(I18n.t("Atual")), 1, 0);
        grid.add(statHeader(I18n.t("Melhor")), 2, 0);
        grid.add(statName("single"), 0, 1);
        grid.add(singleCurrent, 1, 1);
        grid.add(singleBest, 2, 1);
        for (int i = 0; i < AVERAGES.length; i++) {
            int n = AVERAGES[i];
            avgCurrent[i] = statValue();
            avgBest[i] = statValue();
            avgName[i] = statName(n == 3 ? "mo3" : "ao" + n);
            grid.add(avgName[i], 0, i + 2);
            grid.add(avgCurrent[i], 1, i + 2);
            grid.add(avgBest[i], 2, i + 2);
        }

        HBox summary = new HBox(18, countLabel, meanLabel);
        countLabel.getStyleClass().add("stat-header");
        meanLabel.getStyleClass().add("stat-header");

        ListView<Solve> list = new ListView<>(listItems);
        list.setFocusTraversable(false);
        list.setCellFactory(lv -> new SolveCell());
        VBox.setVgrow(list, Priority.ALWAYS);

        Label statsTitle = new Label(I18n.t("Estatísticas"));
        statsTitle.getStyleClass().add("section-title");
        listTitle.getStyleClass().add("section-title");

        sessionBox.setFocusTraversable(false);
        sessionBox.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Integer n) {
                return n == null ? "" : I18n.t("Sessão ") + n;
            }

            @Override
            public Integer fromString(String s) {
                return Integer.parseInt(s.replaceAll("\\D", ""));
            }
        });
        sessionBox.valueProperty().addListener((obs, old, n) -> {
            if (n != null && !updatingSessions && n != session) {
                engine.cancel();
                session = n;
                prefs.putInt(sessionKey(puzzle, mode), n);
                recordLabel.setText("");
                refreshSolves();
            }
        });
        Button newSessionBtn = button(I18n.t("Nova"), this::newSession);
        newSessionBtn.setTooltip(new Tooltip(I18n.t("Começar uma sessão nova (as anteriores ficam guardadas)")));
        Button historyBtn = button(I18n.t("Histórico"), this::showHistory);
        historyBtn.setTooltip(new Tooltip(I18n.t("Gráfico, histograma, estatísticas completas e resumo da sessão")));
        HBox sessionBar = new HBox(8, sessionBox, newSessionBtn, historyBtn);
        sessionBar.setAlignment(Pos.CENTER_LEFT);

        sidePanel = new VBox(10, sessionBar, statsTitle, grid, summary, listTitle, list);
        sidePanel.getStyleClass().add("panel");
        sidePanel.setPrefWidth(320);
        BorderPane.setMargin(sidePanel, new Insets(0, 0, 0, 16));
        return sidePanel;
    }

    // ---------------------------------------------------------------- teclado

    /** Menu Ajuda: manual, atalhos e "Sobre". */
    private MenuButton buildHelpMenu() {
        MenuItem manual = new MenuItem(I18n.t("Manual de funcionamento (F1)"));
        manual.setOnAction(e -> showHelp(null));
        MenuItem keys = new MenuItem(I18n.t("Atalhos de teclado"));
        keys.setOnAction(e -> showHelp(I18n.t("Atalhos de teclado")));
        MenuItem start = new MenuItem(I18n.t("Início rápido"));
        start.setOnAction(e -> showHelp(I18n.t("Início rápido")));
        MenuItem about = new MenuItem(I18n.t("Sobre a Cubing LF"));
        about.setOnAction(e -> {
            Alert a = new Alert(Alert.AlertType.INFORMATION);
            a.initOwner(stage);
            a.setTitle(I18n.t("Sobre"));
            a.setHeaderText(I18n.t("Cubing LF ") + pt.cubinglf.ui.SplashWindow.VERSION);
            a.setContentText(I18n.t("Cronómetro para as 17 modalidades oficiais da WCA e o FTO: scrambles oficiais, ")
                    + I18n.t("inspeção, sessões, estatísticas, histórico, modos de treino, reconstrução com TPS, ")
                    + I18n.t("3D de todos os puzzles.\n\n")
                    + I18n.t("Desenvolvido por LPF · 2026\n")
                    + I18n.t("Projeto de código aberto · Licença MIT\n\n")
                    + I18n.t("Java 21 + JavaFX 21.\nDados em %USERPROFILE%\\.cubing-lf"));
            a.getDialogPane().getStylesheets().add(getClass().getResource("app.css").toExternalForm());
            a.showAndWait();
        });
        MenuButton menu = new MenuButton(I18n.t("Ajuda"), null, manual, start, keys, new SeparatorMenuItem(), about);
        menu.setFocusTraversable(false);
        menu.setMinWidth(Region.USE_PREF_SIZE);
        return menu;
    }

    /** Abre o manual (no capítulo indicado, ou onde estava). */
    private void showHelp(String chapter) {
        if (help == null) {
            help = new pt.cubinglf.ui.HelpWindow(stage, getClass().getResource("app.css").toExternalForm());
        }
        help.show(chapter);
    }

    private void onKeyPressed(KeyEvent e) {
        State st = engine.state();
        if (e.getCode() == KeyCode.F1 && (st == State.IDLE || st == State.STOPPED)) {
            e.consume();
            showHelp(null);
            return;
        }
        if (handleStepKey(e, st)) {
            return;
        }
        if (stackmat != null) {
            onKeyStackmat(e, st, true);
            return;
        }
        if (st == State.RUNNING) {
            e.consume();
            if (!puzzle.isFewestMoves() || e.getCode() == KeyCode.ENTER) {
                engine.press(); // qualquer tecla pára (no FMC só o Enter, para não acabar sem querer)
            }
            return;
        }
        if (e.getCode() == KeyCode.SPACE) {
            e.consume();
            if (!spaceDown) { // ignora a repetição automática da tecla
                spaceDown = true;
                engine.press();
            }
        } else if (e.getCode() == KeyCode.ESCAPE) {
            engine.cancel();
            e.consume();
        }
    }

    private void onKeyReleased(KeyEvent e) {
        if (stackmat != null) {
            onKeyStackmat(e, engine.state(), false);
            return;
        }
        if (e.getCode() == KeyCode.SPACE) {
            e.consume();
            spaceDown = false;
            engine.release();
        } else if (engine.state() == State.STOPPED) {
            engine.release();
        }
    }

    // ---------------------------------------------------------------- atualização

    private void refreshTimer() {
        State st = engine.state();
        boolean inspecting = engine.isInspecting();
        if (inspecting && !lastInspecting) {
            sounds.reset();
        }
        lastInspecting = inspecting;
        if (inspecting) {
            sounds.update(engine.inspectionElapsedMillis());
        }
        String style;
        String text;
        switch (st) {
            case INSPECTION, HOLDING, READY -> {
                if (engine.isInspecting()) {
                    long el = engine.inspectionElapsedMillis();
                    text = el < 15_000 ? String.valueOf(15 - el / 1000) : el < 17_000 ? "+2" : "DNF";
                } else {
                    text = zeroText();
                }
                style = st == State.HOLDING ? "holding" : st == State.READY ? "ready" : "inspection";
            }
            case RUNNING -> {
                long el = engine.elapsedMillis();
                long limit = timeLimit();
                if (limit > 0 && el >= limit) {
                    engine.press(); // acabou o tempo (60 min no FMC; 10 min por cubo no Multi-cegas)
                }
                // O FMC mostra o tempo que falta.
                text = puzzle.isFewestMoves() ? TimeFormat.seconds(Math.max(0, limit - el) + 999) : TimeFormat.format(el);
                style = "";
            }
            default -> {
                text = current.isEmpty() ? zeroText() : TimeFormat.format(current.get(current.size() - 1));
                style = "";
            }
        }
        if (stackmat != null && st != State.RUNNING && stackmatPacket != null) {
            if (stackmatPacket.ready()) {
                style = "ready";
            } else if (stackmatPacket.handsOn()) {
                style = "holding";
            }
        }
        updateStackmatStatus();
        timeLabel.setText(text);
        if (!style.equals(timeStyle)) {
            timeLabel.getStyleClass().removeAll("holding", "ready", "inspection");
            if (!style.isEmpty()) {
                timeLabel.getStyleClass().add(style);
            }
            timeStyle = style;
        }
        if (st != lastState) {
            lastState = st;
            onStateChanged(st);
        }
    }

    private void onStateChanged(State st) {
        boolean busy = st != State.IDLE && st != State.STOPPED;
        if (busy) {
            recordLabel.setText("");
        }
        double dim = busy ? 0.12 : 1.0;
        topBox.getChildren().get(0).setOpacity(dim);
        sidePanel.setOpacity(dim);
        penaltyBar.setOpacity(busy ? 0 : 1);
        // No FMC o scramble fica à vista durante a hora toda.
        scrambleBox.setOpacity(st == State.RUNNING && !puzzle.isFewestMoves() ? 0 : 1);
        long limit = timeLimit();
        hintLabel.setText(stackmat != null ? stackmatHint(st) : switch (st) {
            case IDLE, STOPPED -> puzzle.isFewestMoves()
                    ? I18n.t("Mantenha o espaço premido e largue para começar os 60 minutos")
                    : engine.isInspectionEnabled()
                    ? I18n.t("Espaço para iniciar a inspeção  ·  Esc cancela")
                    : I18n.t("Mantenha o espaço premido e largue para começar");
            case INSPECTION -> I18n.t("Mantenha o espaço premido até ficar verde");
            case HOLDING -> I18n.t("Continue a segurar...");
            case READY -> I18n.t("Largue para começar!");
            case RUNNING -> puzzle.isFewestMoves() ? I18n.t("Enter termina e escreve a solução")
                    : limit > 0 ? I18n.t("Qualquer tecla pára  ·  limite ") + TimeFormat.seconds(limit)
                    : I18n.t("Qualquer tecla pára");
        });
    }

    // ---------------------------------------------------------------- Stackmat

    /** Com Stackmat, o teclado só inicia a inspeção (espaço) e cancela (Esc); quem conta é o Stackmat. */
    private void onKeyStackmat(KeyEvent e, State st, boolean pressed) {
        if (e.getCode() == KeyCode.ESCAPE) {
            if (pressed) {
                engine.cancel();
            }
            e.consume();
        } else if (e.getCode() == KeyCode.SPACE) {
            e.consume();
            boolean canInspect = engine.isInspectionEnabled() && (st == State.IDLE || st == State.STOPPED);
            if (pressed && !spaceDown) {
                spaceDown = true;
                if (canInspect) {
                    engine.press();
                }
            } else if (!pressed) {
                spaceDown = false;
                if (canInspect) {
                    engine.release();
                }
            }
        } else if (!pressed && st == State.STOPPED) {
            engine.release();
        }
    }

    private String stackmatHint(State st) {
        return switch (st) {
            case IDLE, STOPPED -> engine.isInspectionEnabled()
                    ? I18n.t("Espaço inicia a inspeção  ·  pouse as mãos no Stackmat para começar")
                    : I18n.t("Pouse as mãos no Stackmat e comece quando ficar verde");
            case INSPECTION, HOLDING, READY -> I18n.t("Pouse as mãos no Stackmat e comece quando estiver pronto  ·  Esc cancela");
            case RUNNING -> I18n.t("Pare o Stackmat com as duas mãos");
        };
    }

    /** Recebe um pacote do Stackmat (na thread de leitura) e trata-o na thread da interface. */
    private void onStackmatPacket(StackmatDecoder.Packet p) {
        Platform.runLater(() -> {
            if (stackmat == null) {
                return;
            }
            stackmatPacket = p;
            State st = engine.state();
            if (p.running()) {
                if (st == State.RUNNING) {
                    engine.externalSync(p.millis());
                } else if (p.millis() < 2_000) { // só se o arranque foi agora (não ao ligar a meio de um solve)
                    engine.externalStart(p.millis());
                }
            } else if (p.stopped()) {
                if (st == State.RUNNING) {
                    engine.externalStop(p.millis());
                }
            } else if (p.reset()) {
                engine.externalReset();
            }
        });
    }

    private void buildStackmatMenu() {
        ToggleGroup group = new ToggleGroup();
        RadioMenuItem off = new RadioMenuItem(I18n.t("Desligado (usar o teclado)"));
        off.setToggleGroup(group);
        off.setSelected(stackmat == null);
        off.setOnAction(e -> selectStackmat(""));
        stackmatMenu.getItems().setAll(off, new SeparatorMenuItem());
        List<String> devices = StackmatInput.devices();
        if (devices.isEmpty()) {
            MenuItem none = new MenuItem(I18n.t("Nenhuma entrada de áudio encontrada"));
            none.setDisable(true);
            stackmatMenu.getItems().add(none);
        }
        for (String d : devices) {
            RadioMenuItem item = new RadioMenuItem(d);
            item.setToggleGroup(group);
            item.setSelected(stackmat != null && d.equals(stackmatDevice));
            item.setOnAction(e -> selectStackmat(d));
            stackmatMenu.getItems().add(item);
        }
    }

    /** Liga o Stackmat na entrada indicada ("" desliga e volta ao teclado). */
    private void selectStackmat(String device) {
        if (stackmat != null) {
            stackmat.close();
            stackmat = null;
        }
        engine.cancel();
        stackmatPacket = null;
        stackmatDevice = device;
        prefs.put("stackmat", device);
        if (!device.isEmpty()) {
            try {
                stackmat = StackmatInput.open(device, this::onStackmatPacket);
            } catch (Exception ex) {
                prefs.put("stackmat", "");
                stackmatDevice = "";
                alert(Alert.AlertType.ERROR, I18n.t("Não foi possível abrir a entrada de áudio:\n") + ex.getMessage());
            }
        }
        onStateChanged(engine.state());
        updateStackmatStatus();
    }

    private void updateStackmatStatus() {
        String status = stackmat == null ? "off" : stackmat.hasSignal() ? "on" : "wait";
        if (status.equals(stackmatStatus)) {
            return;
        }
        stackmatStatus = status;
        stackmatMenu.getStyleClass().removeAll("stackmat-on", "stackmat-wait");
        switch (status) {
            case "on" -> {
                stackmatMenu.setText(I18n.t("Stackmat: ligado"));
                stackmatMenu.getStyleClass().add("stackmat-on");
            }
            case "wait" -> {
                stackmatMenu.setText(I18n.t("Stackmat: sem sinal"));
                stackmatMenu.getStyleClass().add("stackmat-wait");
            }
            default -> stackmatMenu.setText(I18n.t("Stackmat"));
        }
    }

    /** Fecha o que fica aberto (a entrada do Stackmat). Chama-se ao sair da app. */
    public void fechar() {
        if (stackmat != null) {
            stackmat.close();
        }
    }

    private void onSolved(long timeMillis, Penalty penalty) {
        String css = getClass().getResource("app.css").toExternalForm();
        String scr = scramble;
        if (puzzle.isFewestMoves()) {
            long used = Math.min(timeMillis, FewestMoves.TIME_LIMIT_MILLIS);
            // Fora do impulso da animação (o fim do tempo é detetado lá, e showAndWait não é permitido).
            Platform.runLater(() -> EventDialogs.fewestMoves(stage, scr, used, css)
                    .ifPresent(r -> addSolve(r.moves() * 1000L, r.penalty(), r.solution())));
        } else if (puzzle.isMultiBlind()) {
            long t = Math.min(timeMillis, timeLimit());
            int n = scr == null ? mbldCount.getValue() : scr.split("\n").length;
            Platform.runLater(() -> EventDialogs.multiBlind(stage, n, t, css)
                    .ifPresent(detail -> addSolve(t, penalty, detail)));
        } else {
            addSolve(timeMillis, penalty, "");
        }
    }

    /** Tempo máximo da tentativa (0 = sem limite): 60 min no FMC, 10 min por cubo no Multi-cegas. */
    /** O que o cronómetro mostra antes de começar: "60:00" no FMC (conta para trás), "0.00" nos outros. */
    private String zeroText() {
        return puzzle.isFewestMoves() ? TimeFormat.seconds(FewestMoves.TIME_LIMIT_MILLIS) : "0.00";
    }

    private long timeLimit() {
        if (puzzle.isFewestMoves()) {
            return FewestMoves.TIME_LIMIT_MILLIS;
        }
        if (puzzle.isMultiBlind()) {
            int n = scramble == null ? mbldCount.getValue() : scramble.split("\n").length;
            return Solve.MultiResult.timeLimitMillis(n);
        }
        return 0;
    }

    /** Acerta a janela à modalidade: inspeção, barra do Multi-cegas, +2 e títulos. */
    private void applyEvent() {
        engine.setInspectionEnabled(inspectionPref && !puzzle.isBlind() && !puzzle.isFewestMoves());
        boolean multi = puzzle.isMultiBlind();
        mbldBar.setVisible(multi);
        mbldBar.setManaged(multi);
        javafx.scene.Node plus2 = penaltyBar.getChildren().get(1);
        plus2.setVisible(!puzzle.isFewestMoves());
        plus2.setManaged(!puzzle.isFewestMoves());
        listTitle.setText(puzzle.isFewestMoves() || multi ? I18n.t("Resultados") : I18n.t("Tempos"));
        addBtn.setText(puzzle.isFewestMoves() || multi ? I18n.t("Adicionar resultado...") : I18n.t("Adicionar tempo..."));
        for (int i = 0; i < AVERAGES.length; i++) {
            for (Label l : new Label[] {avgName[i], avgCurrent[i], avgBest[i]}) {
                l.setVisible(!multi); // no Multi-cegas a WCA só conta o melhor resultado
                l.setManaged(!multi);
            }
        }
        meanLabel.setVisible(!multi);
        onStateChanged(engine.state());
    }

    private void addSolve(long timeMillis, Penalty penalty, String detail) {
        store.add(new Solve(puzzle, System.currentTimeMillis(), timeMillis, penalty, scramble, session, "", mode.code(),
                "", detail));
        persist();
        refreshSolves();
        int[] averages = puzzle.isMultiBlind() ? new int[0] : new int[] {3, 5, 12, 100};
        List<Stats.Record> records = Stats.newRecords(store.forMode(puzzle, mode), averages);
        recordLabel.setText(records.isEmpty() ? "" : I18n.t("Recorde pessoal! ") + String.join("  ·  ",
                records.stream().map(r -> r.name() + " " + TimeFormat.format(puzzle, r.value())).toList()));
        newScramble();
    }

    private static String sessionKey(Puzzle p, TrainingMode m) {
        return "sessao." + p.name() + (m == TrainingMode.OFFICIAL ? "" : "." + m.code());
    }

    /** Sessão escolhida da última vez para o puzzle (por omissão, a mais recente). */
    private int savedSession(Puzzle p) {
        return Math.max(1, prefs.getInt(sessionKey(p, mode), store.lastSession(p, mode)));
    }

    /** Modo de treino escolhido da última vez para o puzzle. */
    private TrainingMode savedMode(Puzzle p) {
        TrainingMode m = TrainingMode.fromCode(prefs.get("modo." + p.name(), ""));
        return m.appliesTo(p) ? m : TrainingMode.OFFICIAL;
    }

    /** Atualiza a lista de modos do puzzle atual (escondida se só houver o oficial). */
    private void refreshModes() {
        updatingModes = true;
        List<TrainingMode> modes = TrainingMode.forPuzzle(puzzle);
        modeBox.getItems().setAll(modes);
        modeBox.setValue(mode);
        boolean any = modes.size() > 1;
        modeBox.setVisible(any);
        modeBox.setManaged(any);
        modeBox.setTooltip(new Tooltip(mode.description()));
        updatingModes = false;
    }

    private CompletableFuture<String> generateAsync(Puzzle p, TrainingMode m, int cubes) {
        return CompletableFuture.supplyAsync(
                () -> p.isMultiBlind() ? scrambler.multiBlind(cubes) : scrambler.generate(p, m), scrambleExecutor);
    }

    /** Pede um scramble novo (gerado em segundo plano) e prepara já o seguinte. */
    private void newScramble() {
        int request = ++scrambleRequest;
        Puzzle p = puzzle;
        TrainingMode m = mode;
        int cubes = mbldCount.getValue();
        String key = p.name() + ":" + m.code() + (p.isMultiBlind() ? ":" + cubes : "");
        CompletableFuture<String> next = prepared.remove(key);
        if (next == null) {
            next = generateAsync(p, m, cubes);
        }
        prepared.put(key, generateAsync(p, m, cubes));
        if (!next.isDone()) {
            scramble = null;
            scrambleText.setMessage(I18n.t("A gerar scramble..."));
            stepBar.setVisible(false);
            scrambleView.clear();
            panel3d.clear();
        }
        next.whenComplete((s, error) -> Platform.runLater(() -> {
            if (request != scrambleRequest) {
                return; // entretanto foi pedido outro
            }
            if (error != null) {
                scrambleText.setMessage(I18n.t("Erro ao gerar scramble: ") + error.getMessage());
                return;
            }
            showScramble(p, s);
        }));
    }

    private void showScramble(Puzzle p, String s) {
        scramble = s;
        if (p.isMultiBlind()) {
            String[] parts = s.split("\n");
            updatingPick = true;
            mbldPick.getItems().setAll(java.util.stream.IntStream.rangeClosed(1, parts.length).boxed().toList());
            mbldPick.setValue(1);
            updatingPick = false;
            s = parts[0];
        }
        display(p, s);
    }

    /** Mostra um scramble (texto, planificação e 3D); no Multi-cegas, o do cubo escolhido. */
    private void display(Puzzle p, String s) {
        shown = s;
        StageMask.set(p, mode, maskPref);
        scrambleText.setScramble(s);
        step = scrambleText.tokens().size();
        updateStepLabel();
        stepBar.setVisible(true);
        scrambleView.show(p, s);
        if (Puzzle3DPanel.supports(p)) {
            try {
                panel3d.show(p, s);
            } catch (RuntimeException e) {
                panel3d.clear();
            }
        } else {
            panel3d.clear();
        }
        applyView();
    }

    // ---------------------------------------------------------------- passo a passo

    /**
     * Mostra o puzzle depois dos primeiros k movimentos do scramble. Ao avançar um movimento, o 3D
     * anima-o; nos outros casos salta diretamente.
     */
    private void goToStep(int k) {
        if (scramble == null) {
            return;
        }
        List<String> tokens = scrambleText.tokens();
        k = Math.max(0, Math.min(k, tokens.size()));
        boolean forward = k == step + 1;
        step = k;
        scrambleText.setStep(k);
        updateStepLabel();
        String state = ScrambleText.prefix(tokens, k);
        scrambleView.show(puzzle, state);
        if (Puzzle3DPanel.supports(puzzle)) {
            try {
                if (forward) {
                    panel3d.showStep(puzzle, shown, ScrambleText.prefix(tokens, k - 1), tokens.get(k - 1));
                } else {
                    panel3d.showStep(puzzle, shown, state, null);
                }
            } catch (RuntimeException e) {
                panel3d.clear();
            }
        }
    }

    private void updateStepLabel() {
        int n = scrambleText.tokens().size();
        stepLabel.setText(step + " / " + n);
    }

    /** Setas, Home e End percorrem o scramble (quando o cronómetro está parado). */
    private boolean handleStepKey(KeyEvent e, State st) {
        if (st != State.IDLE && st != State.STOPPED) {
            return false;
        }
        int target = switch (e.getCode()) {
            case RIGHT -> step + 1;
            case LEFT -> step - 1;
            case HOME -> 0;
            case END -> Integer.MAX_VALUE;
            default -> Integer.MIN_VALUE;
        };
        if (target == Integer.MIN_VALUE) {
            return false;
        }
        e.consume();
        goToStep(target);
        return true;
    }

    private static Button smallButton(String text, String tip, Runnable action) {
        Button b = button(text, action);
        b.getStyleClass().add("small-button");
        b.setTooltip(new Tooltip(tip));
        return b;
    }

    /** Mostra a planificação, o 3D ou os dois (o 3D só existe nos puzzles de autocolantes). */
    private void applyView() {
        boolean has3d = Puzzle3DPanel.supports(puzzle);
        boolean show2d = !view.equals("3d") || !has3d;
        boolean show3d = has3d && !view.equals("2d");
        scrambleView.setVisible(show2d);
        scrambleView.setManaged(show2d);
        panel3d.setVisible(show3d);
        panel3d.setManaged(show3d);
    }

    private void refreshSolves() {
        current = store.forSession(puzzle, mode, session);
        listItems.setAll(current.reversed());

        updatingSessions = true;
        int last = Math.max(store.lastSession(puzzle, mode), session);
        List<Integer> sessions = java.util.stream.IntStream.rangeClosed(1, last).boxed().toList().reversed();
        if (!sessionBox.getItems().equals(sessions)) {
            sessionBox.getItems().setAll(sessions);
        }
        sessionBox.setValue(session);
        updatingSessions = false;
        if (history != null && history.isShowing()) {
            history.show(historyTitle(), current);
        }

        singleCurrent.setText(current.isEmpty() ? "-" : TimeFormat.format(current.get(current.size() - 1)));
        if (puzzle.isMultiBlind()) { // o melhor mostra-se como "9/10 58:23"
            singleBest.setText(current.stream().filter(s -> !s.isDnf())
                    .min(java.util.Comparator.comparingLong(Solve::effectiveMillis))
                    .map(TimeFormat::format).orElse(current.isEmpty() ? "-" : "DNF"));
        } else {
            singleBest.setText(TimeFormat.format(puzzle, Stats.best(current)));
        }
        for (int i = 0; i < AVERAGES.length; i++) {
            avgCurrent[i].setText(TimeFormat.format(puzzle, Stats.current(current, AVERAGES[i])));
            avgBest[i].setText(TimeFormat.format(puzzle, Stats.bestOf(current, AVERAGES[i])));
        }
        long valid = current.stream().filter(s -> !s.isDnf()).count();
        countLabel.setText((puzzle.isFewestMoves() || puzzle.isMultiBlind() ? I18n.t("Tentativas: ") : I18n.t("Solves: "))
                + valid + "/" + current.size());
        meanLabel.setText(I18n.t("Média: ") + TimeFormat.format(puzzle, Stats.sessionMean(current)));
    }

    // ---------------------------------------------------------------- ações

    private void setLastPenalty(Penalty penalty) {
        if (!current.isEmpty()) {
            setPenalty(current.get(current.size() - 1), penalty);
        }
    }

    private void setPenalty(Solve solve, Penalty penalty) {
        if (solve.penalty() != penalty) {
            store.replace(solve, solve.withPenalty(penalty));
            persist();
            refreshSolves();
        }
    }

    private void deleteSolve(Solve solve) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                I18n.t("Apagar o tempo ") + TimeFormat.format(solve) + "?", Buttons.SIM, Buttons.NAO);
        confirm.setHeaderText(null);
        confirm.initOwner(stage);
        confirm.showAndWait().filter(b -> b == Buttons.SIM).ifPresent(b -> {
            store.remove(solve);
            persist();
            refreshSolves();
        });
    }

    private void newSession() {
        if (current.isEmpty()) {
            alert(Alert.AlertType.INFORMATION, I18n.t("A sessão ") + session + I18n.t(" ainda está vazia."));
            return;
        }
        engine.cancel();
        session = store.lastSession(puzzle, mode) + 1;
        prefs.putInt(sessionKey(puzzle, mode), session);
        recordLabel.setText("");
        refreshSolves();
    }

    private String historyTitle() {
        return puzzle.label() + (mode == TrainingMode.OFFICIAL ? "" : " (" + mode.label() + ")") + I18n.t(" — Sessão ") + session;
    }

    private void showHistory() {
        if (history == null) {
            history = new HistoryWindow(stage, getClass().getResource("app.css").toExternalForm());
        }
        history.show(historyTitle(), current);
    }

    /** Regista um tempo feito noutro cronómetro (por exemplo, num Stackmat). */
    private void addManualTime() {
        engine.cancel();
        TextInputDialog dialog = new TextInputDialog();
        Buttons.portuguese(dialog);
        dialog.initOwner(stage);
        dialog.setTitle(I18n.t("Adicionar tempo"));
        dialog.setHeaderText(I18n.t("Tempo para o scramble atual\n(ex.: 12.34, 1:02.34 ou 1234; acabar em + para +2, ou escrever DNF)"));
        dialog.setContentText(I18n.t("Tempo:"));
        if (puzzle.isFewestMoves()) {
            dialog.setTitle(I18n.t("Adicionar resultado"));
            dialog.setHeaderText(I18n.t("Número de movimentos, ou a solução (é verificada com o scramble atual), ou DNF"));
            dialog.setContentText(I18n.t("Resultado:"));
            dialog.showAndWait().ifPresent(this::addManualFewestMoves);
            return;
        }
        if (puzzle.isMultiBlind()) {
            dialog.setTitle(I18n.t("Adicionar resultado"));
            dialog.setHeaderText(I18n.t("Resolvidos/tentados e o tempo, ex.: 9/10 58:23 ou 2/2 9:41.50"));
            dialog.setContentText(I18n.t("Resultado:"));
            dialog.showAndWait().ifPresent(this::addManualMultiBlind);
            return;
        }
        dialog.showAndWait().ifPresent(text -> {
            String t = text.trim();
            Penalty penalty = Penalty.NONE;
            if (t.toUpperCase().startsWith("DNF")) {
                penalty = Penalty.DNF;
                t = t.substring(3).replaceAll("[()]", "").trim();
            } else if (t.endsWith("+")) {
                penalty = Penalty.PLUS_TWO;
                t = t.substring(0, t.length() - 1);
            }
            long ms = t.isEmpty() && penalty == Penalty.DNF ? 0 : TimeFormat.parse(t);
            if (ms == TimeFormat.NO_VALUE) {
                alert(Alert.AlertType.WARNING, I18n.t("Tempo inválido: ") + text);
                return;
            }
            if (penalty == Penalty.PLUS_TWO) {
                ms = Math.max(0, ms - 2000); // "14.34+" é o tempo já com o +2
            }
            addSolve(ms, penalty, "");
        });
    }

    /** FMC à mão: "28", "DNF" ou a solução escrita (verificada com o scramble atual). */
    private void addManualFewestMoves(String text) {
        String t = text.trim();
        if (t.equalsIgnoreCase("DNF")) {
            addSolve(0, Penalty.DNF, "");
        } else if (t.matches("\\d{1,2}")) {
            int moves = Integer.parseInt(t);
            if (moves < 1 || moves > FewestMoves.MAX_MOVES) {
                alert(Alert.AlertType.WARNING, I18n.t("O resultado tem de ser entre 1 e ") + FewestMoves.MAX_MOVES + I18n.t(" movimentos."));
                return;
            }
            addSolve(moves * 1000L, Penalty.NONE, "");
        } else if (scramble != null) {
            FewestMoves.Check c = FewestMoves.check(scramble, t);
            if (c.error() != null) {
                alert(Alert.AlertType.WARNING, c.error());
                return;
            }
            if (!c.valid()) {
                alert(Alert.AlertType.INFORMATION, c.solves()
                        ? I18n.t("A solução tem mais de ") + FewestMoves.MAX_MOVES + I18n.t(" movimentos: fica DNF.")
                        : I18n.t("A solução não resolve o cubo: fica DNF."));
            }
            addSolve(c.moves() * 1000L, c.valid() ? Penalty.NONE : Penalty.DNF, t);
        }
    }

    /** Multi-cegas à mão: "9/10 58:23" (o tempo também aceita horas: "1:00:00"). */
    private void addManualMultiBlind(String text) {
        var m = java.util.regex.Pattern.compile("\\s*(\\d+\\s*/\\s*\\d+)\\s+(\\S+)\\s*").matcher(text);
        Solve.MultiResult r = m.matches() ? Solve.MultiResult.parse(m.group(1)) : null;
        long ms = TimeFormat.NO_VALUE;
        if (r != null) {
            var h = java.util.regex.Pattern.compile("(\\d+):(\\d{2}):(\\d{2})").matcher(m.group(2));
            ms = h.matches() ? (Long.parseLong(h.group(1)) * 3600 + Long.parseLong(h.group(2)) * 60
                    + Long.parseLong(h.group(3))) * 1000 : TimeFormat.parse(m.group(2));
        }
        if (r == null || ms <= 0) {
            alert(Alert.AlertType.WARNING, I18n.t("Resultado inválido: ") + text + I18n.t("\nExemplo: 9/10 58:23"));
            return;
        }
        if (ms > Solve.MultiResult.timeLimitMillis(r.attempted())) {
            alert(Alert.AlertType.WARNING, I18n.t("O tempo passa do limite de ") + TimeFormat.seconds(
                    Solve.MultiResult.timeLimitMillis(r.attempted())) + I18n.t(" para ") + r.attempted() + I18n.t(" cubos."));
            return;
        }
        addSolve(ms, Penalty.NONE, r.solved() + "/" + r.attempted());
    }

    /** Reconstrução: em todos os puzzles com modelo de autocolantes, menos FMC e Multi-cegas. */
    private static boolean canReconstruct(Solve solve) {
        Puzzle p = solve.puzzle();
        return pt.cubinglf.puzzle.Reconstruction.supports(p) && !p.isFewestMoves() && !p.isMultiBlind()
                && !solve.scramble().isBlank();
    }

    private void editReconstruction(Solve solve) {
        ReconstructionDialog.show(stage, solve, getClass().getResource("app.css").toExternalForm()).ifPresent(text -> {
            if (!text.equals(solve.detail())) {
                store.replace(solve, solve.withDetail(text));
                persist();
                refreshSolves();
            }
        });
    }

    private void editComment(Solve solve) {
        TextInputDialog dialog = new TextInputDialog(solve.comment());
        Buttons.portuguese(dialog);
        dialog.initOwner(stage);
        dialog.setTitle(I18n.t("Comentário"));
        dialog.setHeaderText(TimeFormat.format(solve));
        dialog.setContentText(I18n.t("Comentário:"));
        dialog.showAndWait().ifPresent(text -> {
            store.replace(solve, solve.withComment(text.trim()));
            persist();
            refreshSolves();
        });
    }

    private void exportCsv() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.t("Exportar tempos"));
        chooser.setInitialFileName("tempos-" + puzzle.label().replace(' ', '_') + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File f = chooser.showSaveDialog(stage);
        if (f != null) {
            try {
                SolveStore.exportCsv(f.toPath(), current);
            } catch (IOException e) {
                alert(Alert.AlertType.ERROR, I18n.t("Erro ao exportar:\n") + e.getMessage());
            }
        }
    }

    /** Grava em PNG o desenho do scramble (planificação e/ou 3D, como estão no ecrã). */
    private void saveImage() {
        if (shown == null) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(I18n.t("Gravar imagem do scramble"));
        chooser.setInitialFileName("scramble-" + puzzle.label().replace(' ', '_') + ".png");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(I18n.t("Imagem PNG"), "*.png"));
        File f = chooser.showSaveDialog(stage);
        if (f == null) {
            return;
        }
        javafx.scene.SnapshotParameters sp = new javafx.scene.SnapshotParameters();
        sp.setFill(javafx.scene.paint.Color.web("#1e1f24"));
        javafx.scene.image.WritableImage img = scrambleBox.snapshot(sp, null);
        int w = (int) img.getWidth();
        int h = (int) img.getHeight();
        java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        javafx.scene.image.PixelReader pr = img.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                out.setRGB(x, y, pr.getArgb(x, y));
            }
        }
        try {
            javax.imageio.ImageIO.write(out, "png", f);
        } catch (IOException ex) {
            alert(Alert.AlertType.ERROR, I18n.t("Não foi possível gravar a imagem:\n") + ex.getMessage());
        }
    }

    private void persist() {
        try {
            store.save();
        } catch (IOException e) {
            alert(Alert.AlertType.ERROR, I18n.t("Não foi possível gravar os tempos:\n") + e.getMessage());
        }
    }

    // ---------------------------------------------------------------- utilitários

    private void alert(Alert.AlertType type, String msg) {
        Alert a = new Alert(type, msg);
        a.setHeaderText(null);
        if (stage != null && stage.isShowing()) {
            a.initOwner(stage);
        }
        a.showAndWait();
    }

    private static Button button(String text, Runnable action) {
        Button b = new Button(text);
        b.setFocusTraversable(false);
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> action.run());
        return b;
    }

    /** Rótulo que nunca encolhe (não fica "Puzz..." quando a barra está cheia). */
    private static Label fixedLabel(String text) {
        Label l = new Label(text);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    private static Label statValue() {
        Label l = new Label("-");
        l.getStyleClass().add("stat-value");
        return l;
    }

    private static Label statHeader(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("stat-header");
        return l;
    }

    private static Label statName(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("stat-name");
        return l;
    }

    /** Linha da lista de tempos, com menu de contexto para penalizações. */
    private final class SolveCell extends ListCell<Solve> {
        @Override
        protected void updateItem(Solve solve, boolean empty) {
            super.updateItem(solve, empty);
            if (empty || solve == null) {
                setText(null);
                setTooltip(null);
                setContextMenu(null);
                return;
            }
            int number = current.size() - getIndex();
            setText(String.format("%3d.  %-9s%s", number, TimeFormat.format(solve),
                    (solve.comment().isEmpty() ? "" : " ✎") + (solve.reconstruction().isEmpty() ? "" : " ↻")));
            setTooltip(new Tooltip(DATE_FMT.format(Instant.ofEpochMilli(solve.timestamp())) + "\n" + solve.scramble()
                    + (solve.puzzle().isFewestMoves() && !solve.detail().isEmpty() ? I18n.t("\nSolução: ") + solve.detail() : "")
                    + (solve.reconstruction().isEmpty() ? "" : I18n.t("\nReconstrução: ") + pt.cubinglf.puzzle.Reconstruction
                            .summary(solve.puzzle(), solve.scramble(), solve.reconstruction(), solve.timeMillis()))
                    + (solve.puzzle().isMultiBlind() && solve.multiResult() != null
                            ? I18n.t("\nPontos: ") + solve.multiResult().points() : "")
                    + (solve.comment().isEmpty() ? "" : "\n\n" + solve.comment())));

            MenuItem ok = new MenuItem("OK");
            ok.setOnAction(e -> setPenalty(solve, Penalty.NONE));
            MenuItem plus2 = new MenuItem("+2");
            plus2.setOnAction(e -> setPenalty(solve, Penalty.PLUS_TWO));
            MenuItem dnf = new MenuItem("DNF");
            dnf.setOnAction(e -> setPenalty(solve, Penalty.DNF));
            MenuItem copy = new MenuItem(I18n.t("Copiar scramble"));
            copy.setOnAction(e -> {
                ClipboardContent c = new ClipboardContent();
                c.putString(solve.scramble());
                Clipboard.getSystemClipboard().setContent(c);
            });
            MenuItem comment = new MenuItem(I18n.t("Comentário..."));
            comment.setOnAction(e -> editComment(solve));
            MenuItem delete = new MenuItem(I18n.t("Apagar..."));
            delete.setOnAction(e -> deleteSolve(solve));
            ContextMenu menu = new ContextMenu(ok, plus2, dnf, new SeparatorMenuItem(), copy, comment, delete);
            if (canReconstruct(solve)) {
                MenuItem rec = new MenuItem(solve.reconstruction().isEmpty() ? I18n.t("Reconstrução...") : I18n.t("Ver reconstrução..."));
                rec.setOnAction(e -> editReconstruction(solve));
                menu.getItems().add(menu.getItems().indexOf(comment), rec);
            }
            if (solve.puzzle().isFewestMoves()) {
                menu.getItems().remove(plus2);
                if (!solve.detail().isEmpty()) {
                    MenuItem copySolution = new MenuItem(I18n.t("Copiar solução"));
                    copySolution.setOnAction(e -> {
                        ClipboardContent c = new ClipboardContent();
                        c.putString(solve.detail());
                        Clipboard.getSystemClipboard().setContent(c);
                    });
                    menu.getItems().add(menu.getItems().indexOf(copy) + 1, copySolution);
                }
            }
            setContextMenu(menu);
        }
    }
}
