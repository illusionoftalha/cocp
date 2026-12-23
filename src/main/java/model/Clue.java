package model;

/** ABSTRACTION: a clue has an identity and an evidence-evaluation contract. */
public abstract class Clue {
    private final String symbol, description;

    protected Clue(String symbol, String description) {
        this.symbol = symbol;
        this.description = description;
    }

    public final String getSymbol() {
        return symbol;
    }

    public final String getDescription() {
        return description;
    }

    public abstract boolean evaluate(Evidence evidence);
}
