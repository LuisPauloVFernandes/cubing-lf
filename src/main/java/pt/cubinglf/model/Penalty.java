package pt.cubinglf.model;

/** Penalização de um solve, segundo o regulamento WCA. */
public enum Penalty {
    NONE("OK"),
    PLUS_TWO("+2"),
    DNF("DNF");

    private final String label;

    Penalty(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
