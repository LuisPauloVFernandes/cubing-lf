package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Ecrã provisório de uma secção que ainda não foi feita. */
public class VistaPorFazer extends VBox {

    public VistaPorFazer(Seccao s) {
        super(12);
        getStyleClass().add("vista");
        setAlignment(Pos.CENTER);

        Label icone = new Label(s.icone());
        icone.getStyleClass().add("vista-icone");
        Label titulo = new Label(s.nome());
        titulo.getStyleClass().add("vista-titulo");
        Label descricao = new Label(s.descricao());
        descricao.getStyleClass().add("vista-descricao");
        Label estado = new Label(I18n.t("Em construção"));
        estado.getStyleClass().add("vista-estado");

        getChildren().addAll(icone, titulo, descricao, estado);
    }
}
