package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import java.util.EnumMap;
import java.util.Map;

import javafx.application.HostServices;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import pt.cubinglf.cronometro.CronometroVista;
import pt.cubinglf.cubo3d.Cubo3DVista;

/** Janela principal: menu lateral à esquerda e a secção escolhida ao centro. */
public class JanelaPrincipal extends BorderPane {

    private final Stage stage;
    private final HostServices host;
    private final Map<Seccao, Node> vistas = new EnumMap<>(Seccao.class);
    private final ToggleGroup grupo = new ToggleGroup();

    public JanelaPrincipal(Stage stage, HostServices host) {
        this.stage = stage;
        this.host = host;
        getStyleClass().add("janela");
        setLeft(criarMenu());
        mostrar(Seccao.CRONOMETRO);
    }

    private VBox criarMenu() {
        Label nome = new Label(I18n.t("Cubing LF"));
        nome.getStyleClass().add("logo");
        javafx.scene.layout.HBox logo = new javafx.scene.layout.HBox(10,
                Logo.simbolo(30, javafx.scene.paint.Color.WHITE), nome);
        logo.setAlignment(Pos.CENTER_LEFT);
        logo.setPadding(new Insets(0, 0, 18, 8));

        VBox menu = new VBox(6, logo);
        menu.getStyleClass().add("menu-lateral");
        menu.setPadding(new Insets(20, 12, 16, 12));

        for (Seccao s : Seccao.values()) {
            ToggleButton botao = new ToggleButton(s.icone() + "  " + s.nome());
            botao.getStyleClass().add("botao-menu");
            botao.setMaxWidth(Double.MAX_VALUE);
            botao.setAlignment(Pos.CENTER_LEFT);
            botao.setFocusTraversable(false); // a barra de espaços é do cronómetro
            botao.setToggleGroup(grupo);
            botao.setUserData(s);
            botao.setOnAction(e -> {
                if (!botao.isSelected()) {
                    botao.setSelected(true); // há sempre uma secção escolhida
                }
                mostrar(s);
            });
            menu.getChildren().add(botao);
        }

        Region espaco = new Region();
        VBox.setVgrow(espaco, Priority.ALWAYS);
        Label creditos = new Label(I18n.t("Desenvolvido por LPF · 2026"));
        creditos.getStyleClass().add("creditos");
        menu.getChildren().addAll(espaco, criarIdioma(), creditos);
        return menu;
    }

    /** PT · EN: guarda o idioma; muda da próxima vez que a aplicação abrir. */
    private javafx.scene.layout.HBox criarIdioma() {
        Label titulo = new Label(I18n.t("Idioma"));
        titulo.getStyleClass().add("idioma-titulo");
        ToggleGroup linguas = new ToggleGroup();
        javafx.scene.layout.HBox caixa = new javafx.scene.layout.HBox(6, titulo);
        caixa.setAlignment(Pos.CENTER_LEFT);
        caixa.setPadding(new Insets(0, 0, 8, 8));
        for (I18n.Lingua l : I18n.Lingua.values()) {
            ToggleButton b = new ToggleButton(l.name());
            b.getStyleClass().add("botao-idioma");
            b.setFocusTraversable(false);
            b.setToggleGroup(linguas);
            b.setSelected(I18n.guardada() == l);
            b.setTooltip(new javafx.scene.control.Tooltip(l.nome()));
            b.setOnAction(e -> {
                b.setSelected(true);
                if (I18n.guardada() == l) {
                    return;
                }
                I18n.guardar(l);
                if (l != I18n.lingua()) {
                    javafx.scene.control.Alert a = new javafx.scene.control.Alert(
                            javafx.scene.control.Alert.AlertType.CONFIRMATION,
                            I18n.t("O idioma muda da próxima vez que abrir a Cubing LF.") + "\n\n"
                                    + I18n.t("Fechar a Cubing LF agora?"),
                            Buttons.SIM, Buttons.NAO);
                    a.setHeaderText(null);
                    a.setTitle(l.nome());
                    a.initOwner(stage);
                    a.showAndWait().filter(r -> r == Buttons.SIM).ifPresent(r -> javafx.application.Platform.exit());
                }
            });
            caixa.getChildren().add(b);
        }
        return caixa;
    }

    /** Cria a secção na primeira vez que é aberta. */
    private Node criar(Seccao s) {
        return switch (s) {
            case CRONOMETRO -> new CronometroVista(stage);
            case CUBO_3D -> new Cubo3DVista();
            default -> new VistaPorFazer(s);
        };
    }

    /** Mostra a secção pedida e marca o botão correspondente. */
    public final void mostrar(Seccao s) {
        grupo.getToggles().stream()
                .filter(t -> t.getUserData() == s)
                .findFirst()
                .ifPresent(t -> t.setSelected(true));
        setCenter(vistas.computeIfAbsent(s, this::criar));
    }

    /** Ao sair: fecha o que as secções deixaram aberto. */
    public void fechar() {
        if (vistas.get(Seccao.CRONOMETRO) instanceof CronometroVista c) {
            c.fechar();
        }
    }
}
