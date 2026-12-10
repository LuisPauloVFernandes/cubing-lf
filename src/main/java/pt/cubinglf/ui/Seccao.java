package pt.cubinglf.ui;


import pt.cubinglf.I18n;
/** As secções da aplicação, pela ordem do menu lateral. */
public enum Seccao {
    CRONOMETRO(I18n.t("Cronómetro"), "⏱",
            I18n.t("Scrambles WCA, inspeção, estatísticas e sessões.")),
    CUBO_3D(I18n.t("Cubo 3D"), "▦",
            I18n.t("Cubo virtual com notação, animação e atalhos de teclado.")),
    SOLVER(I18n.t("Solver"), "⚙",
            I18n.t("Introduz as cores do cubo e recebe a solução passo a passo.")),
    APRENDER(I18n.t("Aprender"), "✎",
            I18n.t("Tutoriais, manuais em PDF e vídeos do canal."));

    private final String nome;
    private final String icone;
    private final String descricao;

    Seccao(String nome, String icone, String descricao) {
        this.nome = nome;
        this.icone = icone;
        this.descricao = descricao;
    }

    public String nome() {
        return nome;
    }

    public String icone() {
        return icone;
    }

    public String descricao() {
        return descricao;
    }
}
