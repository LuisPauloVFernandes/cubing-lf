package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.StringConverter;
import pt.cubinglf.model.Solve;
import pt.cubinglf.model.TimeFormat;
import pt.cubinglf.stats.Stats;

/** Janela de histórico: gráfico da evolução, histograma, estatísticas completas e resumo em texto. */
public final class HistoryWindow {

    private static final int[] AVERAGES = {3, 5, 12, 50, 100, 1000};
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private final Stage stage = new Stage();
    private final TabPane tabs = new TabPane();

    public HistoryWindow(Window owner, String stylesheet) {
        stage.initOwner(owner);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        BorderPane root = new BorderPane(tabs);
        root.setPadding(new Insets(10));
        Scene scene = new Scene(root, 900, 600);
        scene.getStylesheets().add(stylesheet);
        stage.setScene(scene);
    }

    /** Mostra (ou atualiza, se já estiver aberta) a janela com os solves indicados. */
    public void show(String title, List<Solve> solves) {
        stage.setTitle(I18n.t("Histórico — ") + title);
        int selected = Math.max(0, tabs.getSelectionModel().getSelectedIndex());
        tabs.getTabs().setAll(
                new Tab(I18n.t("Gráfico"), graph(solves)),
                new Tab(I18n.t("Histograma"), histogram(solves)),
                new Tab(I18n.t("Estatísticas"), statistics(solves)),
                new Tab(I18n.t("Resumo"), summary(title, solves)));
        tabs.getSelectionModel().select(selected);
        stage.show();
        stage.toFront();
    }

    public boolean isShowing() {
        return stage.isShowing();
    }

    // ---------------------------------------------------------------- gráfico

    /** Modalidade dos solves (null se a lista estiver vazia). */
    private static pt.cubinglf.model.Puzzle puzzleOf(List<Solve> solves) {
        return solves.isEmpty() ? null : solves.get(0).puzzle();
    }

    private static boolean isMulti(List<Solve> solves) {
        return puzzleOf(solves) != null && puzzleOf(solves).isMultiBlind();
    }

    private static boolean isFmc(List<Solve> solves) {
        return puzzleOf(solves) != null && puzzleOf(solves).isFewestMoves();
    }

    /** Nome do eixo dos valores: tempo, movimentos (FMC) ou pontos (Multi-cegas). */
    private static String valueLabel(List<Solve> solves) {
        return isMulti(solves) ? I18n.t("Pontos") : isFmc(solves) ? I18n.t("Movimentos") : I18n.t("Tempo (s)");
    }

    /** Valores a desenhar (× 1000): no Multi-cegas, os pontos; nos outros, o valor do solve. */
    private static long[] plotValues(List<Solve> solves) {
        return solves.stream().mapToLong(s -> {
            Solve.MultiResult r = s.multiResult();
            return r == null ? s.effectiveMillis() : s.isDnf() ? Solve.DNF_VALUE : r.points() * 1000L;
        }).toArray();
    }

    private static LineChart<Number, Number> graph(List<Solve> solves) {
        NumberAxis x = new NumberAxis();
        x.setLabel(I18n.t("Solve"));
        x.setForceZeroInRange(false);
        x.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number n) {
                return n.doubleValue() == Math.rint(n.doubleValue()) ? String.valueOf(n.intValue()) : "";
            }

            @Override
            public Number fromString(String s) {
                return Integer.parseInt(s);
            }
        });
        NumberAxis y = new NumberAxis();
        y.setLabel(valueLabel(solves));
        y.setForceZeroInRange(false);
        LineChart<Number, Number> chart = new LineChart<>(x, y);
        chart.setAnimated(false);
        chart.setCreateSymbols(solves.size() <= 150);
        chart.getData().add(series(isMulti(solves) || isFmc(solves) ? I18n.t("Resultados") : I18n.t("Tempos"), plotValues(solves)));
        if (isMulti(solves)) {
            return chart; // no Multi-cegas não há médias
        }
        if (solves.size() >= 5) {
            chart.getData().add(series("ao5", Stats.rolling(solves, 5)));
        }
        if (solves.size() >= 12) {
            chart.getData().add(series("ao12", Stats.rolling(solves, 12)));
        }
        if (solves.size() >= 100) {
            chart.getData().add(series("ao100", Stats.rolling(solves, 100)));
        }
        return chart;
    }

    /** Série de pontos; DNFs e posições sem valor ficam de fora (a linha salta-os). */
    private static XYChart.Series<Number, Number> series(String name, long[] values) {
        XYChart.Series<Number, Number> s = new XYChart.Series<>();
        s.setName(name);
        for (int i = 0; i < values.length; i++) {
            long v = values[i];
            if (v != TimeFormat.NO_VALUE && v != Solve.DNF_VALUE) {
                s.getData().add(new XYChart.Data<>(i + 1, v / 1000.0));
            }
        }
        return s;
    }

    // ---------------------------------------------------------------- histograma

    private static final double[] BIN_WIDTHS = {0.1, 0.2, 0.25, 0.5, 1, 2, 5, 10, 15, 30, 60, 120, 300};

    private static BarChart<String, Number> histogram(List<Solve> solves) {
        CategoryAxis x = new CategoryAxis();
        x.setLabel(valueLabel(solves));
        NumberAxis y = new NumberAxis();
        y.setLabel(I18n.t("Solves"));
        y.setMinorTickVisible(false);
        y.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number n) {
                return n.doubleValue() == Math.rint(n.doubleValue()) ? String.valueOf(n.intValue()) : "";
            }

            @Override
            public Number fromString(String s) {
                return Integer.parseInt(s);
            }
        });
        BarChart<String, Number> chart = new BarChart<>(x, y);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setCategoryGap(2);
        double[] v = java.util.Arrays.stream(plotValues(solves)).filter(x2 -> x2 != Solve.DNF_VALUE)
                .mapToDouble(x2 -> x2 / 1000.0).toArray();
        boolean whole = isMulti(solves) || isFmc(solves); // movimentos e pontos são inteiros
        if (v.length == 0) {
            return chart;
        }
        double min = java.util.Arrays.stream(v).min().getAsDouble();
        double max = java.util.Arrays.stream(v).max().getAsDouble();
        double width = BIN_WIDTHS[BIN_WIDTHS.length - 1];
        for (double w : BIN_WIDTHS) {
            if (whole && w < 1) {
                continue;
            }
            if ((Math.floor(max / w) - Math.floor(min / w)) + 1 <= 20) {
                width = w;
                break;
            }
        }
        long first = (long) Math.floor(min / width);
        long last = (long) Math.floor(max / width);
        int[] counts = new int[(int) (last - first + 1)];
        for (double t : v) {
            counts[(int) ((long) Math.floor(t / width) - first)]++;
        }
        XYChart.Series<String, Number> s = new XYChart.Series<>();
        for (int i = 0; i < counts.length; i++) {
            double from = (first + i) * width;
            s.getData().add(new XYChart.Data<>(binLabel(from, width), counts[i]));
        }
        chart.getData().add(s);
        return chart;
    }

    private static String binLabel(double from, double width) {
        String a = TimeFormat.format(Math.round(from * 1000));
        if (width >= 1) {
            a = a.replaceAll("\\.00$", "");
        }
        return a + "+";
    }

    // ---------------------------------------------------------------- estatísticas

    private static VBox statistics(List<Solve> solves) {
        GridPane general = new GridPane();
        general.setHgap(24);
        general.setVgap(6);
        long dnfs = solves.stream().filter(Solve::isDnf).count();
        long plus2 = solves.stream().filter(s -> s.penalty() == pt.cubinglf.model.Penalty.PLUS_TWO).count();
        pt.cubinglf.model.Puzzle p = puzzleOf(solves);
        String[][] rows = isMulti(solves) ? new String[][] {
                {I18n.t("Tentativas"), String.valueOf(solves.size())},
                {"DNF", String.valueOf(dnfs)},
                {I18n.t("Melhor"), bestMulti(solves)},
                {I18n.t("Cubos resolvidos"), String.valueOf(solves.stream().map(Solve::multiResult)
                        .filter(java.util.Objects::nonNull).mapToInt(Solve.MultiResult::solved).sum())},
                {I18n.t("Cubos tentados"), String.valueOf(solves.stream().map(Solve::multiResult)
                        .filter(java.util.Objects::nonNull).mapToInt(Solve.MultiResult::attempted).sum())},
        } : new String[][] {
                {I18n.t("Solves"), String.valueOf(solves.size())},
                {I18n.t("DNF / +2"), dnfs + " / " + plus2},
                {I18n.t("Melhor"), TimeFormat.format(p, Stats.best(solves))},
                {I18n.t("Pior"), TimeFormat.format(p, Stats.worst(solves))},
                {I18n.t("Média (sem DNF)"), TimeFormat.format(p, Stats.sessionMean(solves))},
                {I18n.t("Mediana"), TimeFormat.format(p, Stats.median(solves))},
                {I18n.t("Desvio padrão"), TimeFormat.format(p, Stats.standardDeviation(solves))},
        };
        for (int i = 0; i < rows.length; i++) {
            general.add(name(rows[i][0]), 0, i);
            general.add(value(rows[i][1]), 1, i);
        }
        // Solves com reconstrução: movimentos e TPS médios.
        List<pt.cubinglf.puzzle.Reconstruction.Result> recs = new java.util.ArrayList<>();
        double tpsSum = 0;
        for (Solve s : solves) {
            if (!s.reconstruction().isEmpty() && !s.isDnf()) {
                var r = pt.cubinglf.puzzle.Reconstruction.check(s.puzzle(), s.scramble(), s.reconstruction());
                if (r.error() == null) {
                    recs.add(r);
                    tpsSum += r.tps(s.timeMillis());
                }
            }
        }
        if (!recs.isEmpty()) {
            int row = rows.length;
            double moves = recs.stream().mapToInt(pt.cubinglf.puzzle.Reconstruction.Result::count).average().orElse(0);
            general.add(name(I18n.t("Reconstruções")), 0, row);
            general.add(value(String.valueOf(recs.size())), 1, row);
            general.add(name(I18n.t("Movimentos (média)")), 0, row + 1);
            general.add(value(String.format(java.util.Locale.ROOT, "%.1f", moves)), 1, row + 1);
            general.add(name(I18n.t("TPS (média)")), 0, row + 2);
            general.add(value(String.format(java.util.Locale.ROOT, "%.2f", tpsSum / recs.size())), 1, row + 2);
        }

        GridPane avgs = new GridPane();
        avgs.setHgap(24);
        avgs.setVgap(6);
        avgs.add(header(""), 0, 0);
        avgs.add(header(I18n.t("Atual")), 1, 0);
        avgs.add(header(I18n.t("Melhor")), 2, 0);
        int row = 1;
        for (int n : AVERAGES) {
            if (isMulti(solves) || solves.size() < n && n > 12) {
                continue;
            }
            avgs.add(name(n == 3 ? "mo3" : "ao" + n), 0, row);
            avgs.add(value(TimeFormat.format(p, Stats.current(solves, n))), 1, row);
            avgs.add(value(TimeFormat.format(p, Stats.bestOf(solves, n))), 2, row);
            row++;
        }

        Label t1 = new Label(I18n.t("Geral"));
        t1.getStyleClass().add("section-title");
        Label t2 = new Label(I18n.t("Médias"));
        t2.getStyleClass().add("section-title");
        HBox cols = new HBox(60, new VBox(10, t1, general), new VBox(10, t2, avgs));
        VBox box = new VBox(cols);
        box.setPadding(new Insets(20));
        return box;
    }

    // ---------------------------------------------------------------- resumo

    private static VBox summary(String title, List<Solve> solves) {
        TextArea text = new TextArea(summaryText(title, solves));
        text.setEditable(false);
        text.getStyleClass().add("summary");
        VBox.setVgrow(text, javafx.scene.layout.Priority.ALWAYS);
        Button copy = new Button(I18n.t("Copiar para a área de transferência"));
        copy.setOnAction(e -> {
            ClipboardContent c = new ClipboardContent();
            c.putString(text.getText());
            Clipboard.getSystemClipboard().setContent(c);
            copy.setText(I18n.t("Copiado!"));
        });
        HBox bar = new HBox(copy);
        bar.setAlignment(Pos.CENTER_RIGHT);
        VBox box = new VBox(10, text, bar);
        box.setPadding(new Insets(10));
        return box;
    }

    /** Texto do resumo: estatísticas principais e a lista de tempos com os scrambles. */
    public static String summaryText(String title, List<Solve> solves) {
        StringBuilder sb = new StringBuilder();
        sb.append(title).append('\n');
        if (!solves.isEmpty()) {
            sb.append(DATE_FMT.format(Instant.ofEpochMilli(solves.get(0).timestamp()))).append(" — ")
                    .append(DATE_FMT.format(Instant.ofEpochMilli(solves.get(solves.size() - 1).timestamp())))
                    .append('\n');
        }
        sb.append('\n');
        pt.cubinglf.model.Puzzle p = puzzleOf(solves);
        boolean multi = isMulti(solves);
        sb.append(multi || isFmc(solves) ? I18n.t("Tentativas: ") : I18n.t("Solves: ")).append(solves.size()).append('\n');
        sb.append(I18n.t("Melhor: ")).append(multi ? bestMulti(solves) : TimeFormat.format(p, Stats.best(solves))).append('\n');
        if (!multi) {
            sb.append(I18n.t("Média: ")).append(TimeFormat.format(p, Stats.sessionMean(solves))).append('\n');
        }
        if (isFmc(solves) && solves.size() >= 3) {
            sb.append(I18n.t("Melhor média de 3: ")).append(TimeFormat.format(p, Stats.bestOf(solves, 3))).append('\n');
        }
        for (int n : new int[] {5, 12, 100}) {
            if (!multi && solves.size() >= n) {
                sb.append(I18n.t("Melhor ao")).append(n).append(": ").append(TimeFormat.format(p, Stats.bestOf(solves, n)))
                        .append(I18n.t("   (atual ")).append(TimeFormat.format(p, Stats.current(solves, n))).append(")\n");
            }
        }
        sb.append('\n');
        int i = 1;
        for (Solve s : solves) {
            sb.append(String.format("%3d. %-11s %s", i++, TimeFormat.format(s), s.scramble().replace("\n", " / ")));
            if (s.puzzle().isFewestMoves() && !s.detail().isEmpty()) {
                sb.append(I18n.t("   Solução: ")).append(s.detail().replace('\n', ' '));
            }
            if (!s.reconstruction().isEmpty()) {
                sb.append(I18n.t("\n      Reconstrução (")).append(pt.cubinglf.puzzle.Reconstruction.summary(
                        s.puzzle(), s.scramble(), s.reconstruction(), s.timeMillis())).append("):\n      ")
                        .append(s.reconstruction().replace("\n", "\n      "));
            }
            if (!s.comment().isEmpty()) {
                sb.append("   [").append(s.comment().replace('\n', ' ')).append(']');
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    /** Melhor resultado de Multi-cegas, como "9/10 58:23". */
    private static String bestMulti(List<Solve> solves) {
        return solves.stream().filter(s -> !s.isDnf()).min(java.util.Comparator.comparingLong(Solve::effectiveMillis))
                .map(TimeFormat::format).orElse(solves.isEmpty() ? "-" : "DNF");
    }

    private static Label name(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("stat-name");
        return l;
    }

    private static Label value(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("stat-value");
        return l;
    }

    private static Label header(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("stat-header");
        return l;
    }
}
