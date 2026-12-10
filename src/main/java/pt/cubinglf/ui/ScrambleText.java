package pt.cubinglf.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javafx.scene.Cursor;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;

/**
 * Texto do scramble movimento a movimento: os movimentos já feitos ficam claros, o último feito
 * destacado e os que faltam a cinzento. Clicar num movimento salta para o estado depois dele.
 */
public final class ScrambleText extends TextFlow {

    private static final Color DONE = Color.web("#f2f3f5");
    private static final Color CURRENT = Color.web("#ffb340");
    private static final Color PENDING = Color.web("#5d626c");
    private static final Pattern TOKEN = Pattern.compile("\\S+");

    private final List<Text> moves = new ArrayList<>();
    private final List<String> tokens = new ArrayList<>();
    private IntConsumer onSelect = k -> { };
    private double fontSize = 24;

    public ScrambleText() {
        setTextAlignment(TextAlignment.CENTER);
        setMaxWidth(Double.MAX_VALUE);
        setLineSpacing(2);
    }

    /** Chamado com o número de movimentos feitos depois de clicar no movimento (1 = o primeiro). */
    public void setOnSelect(IntConsumer onSelect) {
        this.onSelect = onSelect;
    }

    /** Movimentos de um scramble (separados por espaços ou linhas). */
    public static List<String> tokens(String scramble) {
        List<String> out = new ArrayList<>();
        Matcher m = TOKEN.matcher(scramble);
        while (m.find()) {
            out.add(m.group());
        }
        return out;
    }

    /** Os primeiros k movimentos, separados por espaços. */
    public static String prefix(List<String> tokens, int k) {
        return String.join(" ", tokens.subList(0, Math.max(0, Math.min(k, tokens.size()))));
    }

    /** Mostra um scramble (todos os movimentos como feitos). Mantém as mudanças de linha (Megaminx). */
    public void setScramble(String scramble) {
        getChildren().clear();
        moves.clear();
        tokens.clear();
        fontSize = scramble.length() > 250 ? 15 : scramble.length() > 120 ? 18 : 24;
        Font font = Font.font("Consolas", FontWeight.NORMAL, fontSize);
        Matcher m = TOKEN.matcher(scramble);
        int last = 0;
        while (m.find()) {
            String gap = scramble.substring(last, m.start());
            if (!moves.isEmpty()) {
                Text sep = new Text(gap.contains("\n") ? "\n" : "  ");
                sep.setFont(font);
                getChildren().add(sep);
            }
            int index = moves.size();
            Text t = new Text(m.group());
            t.setFont(font);
            t.setCursor(Cursor.HAND);
            t.setOnMouseClicked(e -> onSelect.accept(index + 1));
            moves.add(t);
            tokens.add(m.group());
            getChildren().add(t);
            last = m.end();
        }
        setStep(moves.size());
    }

    /** Mostra uma mensagem em vez do scramble (ex.: "A gerar scramble..."). */
    public void setMessage(String text) {
        getChildren().clear();
        moves.clear();
        tokens.clear();
        Text t = new Text(text);
        t.setFont(Font.font("Segoe UI", 18));
        t.setFill(Color.web("#8a8f99"));
        getChildren().add(t);
    }

    public List<String> tokens() {
        return tokens;
    }

    /** Pinta os k primeiros movimentos como feitos (o k-ésimo destacado). */
    public void setStep(int k) {
        for (int i = 0; i < moves.size(); i++) {
            Text t = moves.get(i);
            boolean full = k >= moves.size();
            t.setFill(i < k ? (i == k - 1 && !full ? CURRENT : DONE) : PENDING);
            t.setFont(Font.font("Consolas", i == k - 1 && !full ? FontWeight.BOLD : FontWeight.NORMAL, fontSize));
        }
    }
}
