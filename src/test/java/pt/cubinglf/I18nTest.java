package pt.cubinglf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Versão inglesa: todos os textos marcados com I18n.t têm tradução, e o manual existe. */
class I18nTest {

    private static final Pattern LITERAL = Pattern.compile("I18n\\.[tf]\\(\"((?:\\\\.|[^\"\\\\])*)\"");

    @AfterEach
    void voltarAoPortugues() {
        I18n.usar(I18n.Lingua.PT);
    }

    private static String javaUnescape(String s) {
        return s.replace("\\n", "\n").replace("\\t", "\t").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    @Test
    void todosOsTextosTemTraducao() throws IOException {
        Map<String, String> en = I18n.traducoes();
        List<String> faltam = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(f, StandardCharsets.UTF_8));
                while (m.find()) {
                    String pt = javaUnescape(m.group(1));
                    if (!en.containsKey(pt)) {
                        faltam.add(f.getFileName() + ": " + pt);
                    }
                }
            }
        }
        assertTrue(faltam.isEmpty(), "sem tradução: " + faltam);
    }

    @Test
    void escolheOIdioma() {
        I18n.usar(I18n.Lingua.PT);
        assertEquals("Opções", I18n.t("Opções"));
        I18n.usar(I18n.Lingua.EN);
        assertEquals("Options", I18n.t("Opções"));
        assertEquals("Cube 3 of 10", I18n.t("Cubo ") + 3 + I18n.t(" de ") + 10);
        assertEquals("texto sem tradução", I18n.t("texto sem tradução"));
    }

    @Test
    void manualInglesTemOsCapitulosDoMenu() throws IOException {
        String manual = new String(I18n.class.getResourceAsStream("/pt/cubinglf/manual_en.txt").readAllBytes(),
                StandardCharsets.UTF_8);
        for (String c : new String[] {"# " + I18n.traducoes().get("Início rápido"),
                "# " + I18n.traducoes().get("Atalhos de teclado")}) {
            assertTrue(manual.contains(c + "\n") || manual.contains(c + "\r\n"), "falta " + c);
        }
    }
}
