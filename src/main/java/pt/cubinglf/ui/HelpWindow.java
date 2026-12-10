package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Manual de funcionamento (menu Ajuda / tecla F1). O texto está em {@code manual.txt}, com uma marcação
 * simples: {@code # capítulo}, {@code ## secção}, {@code - item}, {@code 1. passo} e {@code **negrito**}.
 * À esquerda os capítulos (com procura), à direita o capítulo escolhido.
 */
public final class HelpWindow {

    private static final Color TEXT = Color.web("#e4e6eb");
    private static final Color STRONG = Color.web("#ffffff");
    private static final Color TITLE = Color.web("#ffb340");
    private static final Color SUBTITLE = Color.web("#8fb4f0");

    /** Capítulo do manual: título e linhas. */
    record Chapter(String title, List<String> lines) {

        boolean matches(String query) {
            String q = query.toLowerCase(Locale.ROOT);
            return title.toLowerCase(Locale.ROOT).contains(q)
                    || lines.stream().anyMatch(l -> l.toLowerCase(Locale.ROOT).replace("**", "").contains(q));
        }

        @Override
        public String toString() {
            return title;
        }
    }

    private final Stage stage = new Stage();
    private final List<Chapter> chapters;
    private final ListView<Chapter> list = new ListView<>();
    private final VBox page = new VBox(8);
    private final ScrollPane scroll = new ScrollPane(page);

    public HelpWindow(Window owner, String stylesheet) {
        chapters = load();
        stage.initOwner(owner);
        stage.setTitle(I18n.t("Ajuda — Manual de funcionamento"));

        TextField search = new TextField();
        search.setPromptText(I18n.t("Procurar no manual..."));
        search.textProperty().addListener((o, a, q) -> filter(q));
        list.getItems().setAll(chapters);
        list.setPrefWidth(250);
        list.getStyleClass().add("help-list"); // letra normal, não a fixa da lista de tempos
        list.getSelectionModel().selectedItemProperty().addListener((o, a, c) -> {
            if (c != null) {
                showChapter(c, search.getText());
            }
        });
        VBox.setVgrow(list, Priority.ALWAYS);
        VBox left = new VBox(8, search, list);

        page.setPadding(new Insets(6, 18, 18, 18));
        scroll.setFitToWidth(true);
        page.prefWidthProperty().bind(scroll.widthProperty().subtract(24));

        Button prev = new Button(I18n.t("◀ Anterior"));
        prev.setOnAction(e -> move(-1));
        Button next = new Button(I18n.t("Seguinte ▶"));
        next.setOnAction(e -> move(1));
        Button close = new Button(I18n.t("Fechar"));
        close.setOnAction(e -> stage.close());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox bottom = new HBox(8, prev, next, spacer, close);
        bottom.setPadding(new Insets(10, 0, 0, 0));

        BorderPane root = new BorderPane(scroll);
        root.setLeft(left);
        root.setBottom(bottom);
        BorderPane.setMargin(left, new Insets(0, 12, 0, 0));
        root.setPadding(new Insets(12));
        Scene scene = new Scene(root, 940, 640);
        scene.getStylesheets().add(stylesheet);
        stage.setScene(scene);
        list.getSelectionModel().selectFirst();
    }

    /** Abre a janela no capítulo com este título (ou no primeiro, se for null). */
    public void show(String chapter) {
        if (chapter != null) {
            chapters.stream().filter(c -> c.title().equals(chapter)).findFirst()
                    .ifPresent(c -> list.getSelectionModel().select(c));
        }
        stage.show();
        stage.toFront();
    }

    private void move(int delta) {
        int i = list.getSelectionModel().getSelectedIndex() + delta;
        if (i >= 0 && i < list.getItems().size()) {
            list.getSelectionModel().select(i);
            list.scrollTo(i);
        }
    }

    private void filter(String q) {
        Chapter selected = list.getSelectionModel().getSelectedItem();
        List<Chapter> shown = q == null || q.isBlank() ? chapters
                : chapters.stream().filter(c -> c.matches(q.trim())).toList();
        list.getItems().setAll(shown);
        if (selected != null && shown.contains(selected)) {
            list.getSelectionModel().select(selected);
            showChapter(selected, q);
        } else if (!shown.isEmpty()) {
            list.getSelectionModel().selectFirst();
        } else {
            page.getChildren().setAll(text(I18n.t("Nada encontrado para «") + q + "».", TEXT, 14, false));
        }
    }

    // ------------------------------------------------------------------ texto

    /** Lê o manual: capítulos começados por "# ". */
    static List<Chapter> load() {
        List<Chapter> out = new ArrayList<>();
        try (InputStream in = HelpWindow.class.getResourceAsStream(I18n.ingles() ? "/pt/cubinglf/manual_en.txt" : "/pt/cubinglf/manual.txt")) {
            if (in == null) {
                return List.of(new Chapter(I18n.t("Manual"), List.of(I18n.t("O manual não foi encontrado."))));
            }
            String title = null;
            List<String> lines = new ArrayList<>();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (line.startsWith("# ")) {
                    if (title != null) {
                        out.add(new Chapter(title, lines));
                    }
                    title = line.substring(2).trim();
                    lines = new ArrayList<>();
                } else if (title != null) {
                    lines.add(line);
                }
            }
            if (title != null) {
                out.add(new Chapter(title, lines));
            }
        } catch (IOException e) {
            return List.of(new Chapter(I18n.t("Manual"), List.of(I18n.t("Não foi possível ler o manual: ") + e.getMessage())));
        }
        return out;
    }

    private void showChapter(Chapter c, String query) {
        page.getChildren().clear();
        Text title = text(c.title(), TITLE, 22, true);
        page.getChildren().add(new TextFlow(title));
        for (String line : c.lines()) {
            if (line.isBlank()) {
                continue;
            }
            if (line.startsWith("## ")) {
                TextFlow h = new TextFlow(text(line.substring(3), SUBTITLE, 16, true));
                h.setPadding(new Insets(8, 0, 0, 0));
                page.getChildren().add(h);
            } else if (line.startsWith("- ")) {
                page.getChildren().add(paragraph("•  ", line.substring(2), 14));
            } else if (line.matches("\\d+\\. .*")) {
                int dot = line.indexOf(". ");
                page.getChildren().add(paragraph(line.substring(0, dot + 2), line.substring(dot + 2), 14));
            } else {
                page.getChildren().add(paragraph("", line, 0));
            }
        }
        if (query != null && !query.isBlank()) {
            Label hint = new Label(I18n.t("Procura: «") + query.trim() + "»");
            hint.getStyleClass().add("hint");
            page.getChildren().add(1, hint);
        }
        scroll.setVvalue(0);
    }

    /** Parágrafo com marcador e **negritos**. */
    private static TextFlow paragraph(String bullet, String body, double indent) {
        TextFlow f = new TextFlow();
        if (!bullet.isEmpty()) {
            f.getChildren().add(text(bullet, TITLE, 14, true));
        }
        String[] parts = body.split("\\*\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                f.getChildren().add(text(parts[i], i % 2 == 1 ? STRONG : TEXT, 14, i % 2 == 1));
            }
        }
        f.setPadding(new Insets(0, 0, 0, indent));
        f.setLineSpacing(2);
        return f;
    }

    private static Text text(String s, Color colour, double size, boolean bold) {
        Text t = new Text(s);
        t.setFill(colour);
        t.setFont(Font.font("Segoe UI", bold ? FontWeight.BOLD : FontWeight.NORMAL, size));
        return t;
    }
}
