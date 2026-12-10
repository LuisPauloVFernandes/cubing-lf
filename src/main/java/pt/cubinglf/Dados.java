package pt.cubinglf;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Onde a Cubing LF guarda os dados (~/.cubing-lf) e as preferências.
 * Na primeira vez, copia os dados e as preferências das apps antigas
 * (Cronómetro de Cubos), sem mexer nos originais.
 */
public final class Dados {

    private Dados() {
    }

    /** Pasta de dados da Cubing LF. */
    public static Path pasta() {
        return Path.of(System.getProperty("user.home"), ".cubing-lf");
    }

    /**
     * Caminho de um ficheiro de dados. Se ainda não existe e existe o da app antiga,
     * copia-o primeiro (a app antiga continua a funcionar com o seu).
     */
    public static Path ficheiro(String relativo, String antigoNaHome) {
        Path novo = pasta().resolve(relativo);
        if (!Files.exists(novo) && antigoNaHome != null) {
            Path antigo = Path.of(System.getProperty("user.home")).resolve(antigoNaHome);
            if (Files.isRegularFile(antigo)) {
                try {
                    Files.createDirectories(novo.getParent());
                    Files.copy(antigo, novo, StandardCopyOption.COPY_ATTRIBUTES);
                } catch (IOException e) {
                    // sem cópia: começa vazio
                }
            }
        }
        return novo;
    }

    /**
     * Preferências da classe. Se estiverem vazias, copia as do nó antigo
     * (ex.: "pt/cubos/cronometro"), para manter o puzzle, as cores, etc.
     */
    public static Preferences preferencias(Class<?> classe, String noAntigo) {
        Preferences nova = Preferences.userNodeForPackage(classe);
        try {
            if (nova.keys().length == 0 && noAntigo != null
                    && Preferences.userRoot().nodeExists(noAntigo)) {
                Preferences antiga = Preferences.userRoot().node(noAntigo);
                for (String k : antiga.keys()) {
                    String v = antiga.get(k, null);
                    if (v != null) {
                        nova.put(k, v);
                    }
                }
                nova.flush();
            }
        } catch (BackingStoreException | IllegalStateException e) {
            // fica com as predefinições
        }
        return nova;
    }
}
