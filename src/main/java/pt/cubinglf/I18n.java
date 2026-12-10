package pt.cubinglf;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.Preferences;

/**
 * Idioma da interface: português (o texto do código) ou inglês. O texto português é a chave; as
 * traduções estão em {@code en.tsv} (português, tabulação, inglês; \n e \t escritos assim). O
 * idioma escolhe-se no menu lateral e vale a partir da próxima vez que a aplicação abre.
 */
public final class I18n {

    public enum Lingua {
        PT("Português"), EN("English");

        private final String nome;

        Lingua(String nome) {
            this.nome = nome;
        }

        public String nome() {
            return nome;
        }
    }

    private static final Preferences PREFS = Preferences.userRoot().node("pt/cubinglf/app");
    private static Lingua atual = ler();
    private static Map<String, String> ingles;

    private I18n() {
    }

    private static Lingua ler() {
        try {
            return Lingua.valueOf(PREFS.get("idioma", "PT"));
        } catch (IllegalArgumentException e) {
            return Lingua.PT;
        }
    }

    /** Idioma em uso nesta sessão. */
    public static Lingua lingua() {
        return atual;
    }

    public static boolean ingles() {
        return atual == Lingua.EN;
    }

    /** Idioma guardado para a próxima vez que a aplicação abrir. */
    public static Lingua guardada() {
        return ler();
    }

    public static void guardar(Lingua l) {
        PREFS.put("idioma", l.name());
    }

    /** Só para testes. */
    static void usar(Lingua l) {
        atual = l;
    }

    /** Texto no idioma em uso (sem tradução, fica o português). */
    public static String t(String pt) {
        if (atual == Lingua.PT || pt == null) {
            return pt;
        }
        return traducoes().getOrDefault(pt, pt);
    }

    /** Como {@link #t}, com {@link String#format}. */
    public static String f(String pt, Object... args) {
        return String.format(t(pt), args);
    }

    static synchronized Map<String, String> traducoes() {
        if (ingles == null) {
            ingles = carregar(I18n.class.getResourceAsStream("en.tsv"));
        }
        return ingles;
    }

    static Map<String, String> carregar(InputStream in) {
        Map<String, String> m = new HashMap<>();
        if (in == null) {
            return m;
        }
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                int tab = line.indexOf('\t');
                if (tab > 0) {
                    m.put(unescape(line.substring(0, tab)), unescape(line.substring(tab + 1)));
                }
            }
        } catch (IOException e) {
            // sem traduções: fica em português
        }
        return m;
    }

    static String unescape(String s) {
        return s.replace("\\n", "\n").replace("\\t", "\t");
    }

    static String escape(String s) {
        return s.replace("\n", "\\n").replace("\t", "\\t");
    }
}
