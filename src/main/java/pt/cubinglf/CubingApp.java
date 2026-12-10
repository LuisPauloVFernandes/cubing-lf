package pt.cubinglf;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import pt.cubinglf.cronometro.CronometroVista;
import pt.cubinglf.ui.AppIcon;
import pt.cubinglf.ui.JanelaPrincipal;
import pt.cubinglf.ui.SplashWindow;

/** Aplicação Cubing LF. */
public class CubingApp extends Application {

    public static final String TITULO = I18n.t("Cubing LF");

    private JanelaPrincipal janela;

    @Override
    public void start(Stage palco) {
        AppIcon.installEverywhere(); // ícone em todas as janelas e diálogos

        // Janela de abertura: enquanto está à vista, preparam-se os solvers do primeiro scramble.
        SplashWindow splash = new SplashWindow();
        splash.show();
        long inicio = System.nanoTime();
        CronometroVista.preparar()
                .exceptionally(e -> null)
                .thenCompose(v -> {
                    long passou = (System.nanoTime() - inicio) / 1_000_000;
                    long falta = Math.max(0, SplashWindow.MIN_MILLIS - passou);
                    return CompletableFuture.runAsync(() -> { },
                            CompletableFuture.delayedExecutor(falta, TimeUnit.MILLISECONDS));
                })
                .whenComplete((v, e) -> Platform.runLater(() -> {
                    abrir(palco);
                    splash.close();
                }));
    }

    private void abrir(Stage palco) {
        janela = new JanelaPrincipal(palco, getHostServices());
        Scene cena = new Scene(janela, 1400, 860);
        cena.getStylesheets().add(
                CubingApp.class.getResource("estilo.css").toExternalForm());
        palco.setTitle(TITULO);
        palco.setMinWidth(1100);
        palco.setMinHeight(640);
        palco.setScene(cena);
        palco.show();
    }

    @Override
    public void stop() {
        if (janela != null) {
            janela.fechar();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
