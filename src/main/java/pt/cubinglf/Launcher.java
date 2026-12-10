package pt.cubinglf;

/**
 * Ponto de entrada do jar: arranca a aplicação JavaFX sem exigir
 * que o JavaFX esteja no module path.
 */
public final class Launcher {
    private Launcher() {
    }

    public static void main(String[] args) {
        CubingApp.main(args);
    }
}
