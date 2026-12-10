package pt.cubinglf.ui;


import pt.cubinglf.I18n;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;

/** Botões dos diálogos em português (os do JavaFX seguem a língua do sistema). */
public final class Buttons {

    public static final ButtonType SIM = new ButtonType(I18n.t("Sim"), ButtonBar.ButtonData.YES);
    public static final ButtonType NAO = new ButtonType(I18n.t("Não"), ButtonBar.ButtonData.NO);
    public static final ButtonType CANCELAR = new ButtonType(I18n.t("Cancelar"), ButtonBar.ButtonData.CANCEL_CLOSE);

    private Buttons() {
    }

    /** Troca o "Cancel" de um diálogo pelo "Cancelar". */
    public static void portuguese(Dialog<?> d) {
        var types = d.getDialogPane().getButtonTypes();
        int i = types.indexOf(ButtonType.CANCEL);
        if (i >= 0) {
            types.set(i, CANCELAR);
        }
    }
}
