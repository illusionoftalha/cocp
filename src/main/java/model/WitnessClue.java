package model;

import logic.*;

/** Intermediate readings for the U and S inputs and the inverted F/M inputs. */
public final class WitnessClue extends Clue {
    public enum Kind {
        OPPORTUNITY,
        CONFLICT,
        AGREEMENT,
        NO_WITNESS
    }

    private final Kind kind;

    public WitnessClue(Kind kind) {
        super(symbol(kind), description(kind));
        this.kind = kind;
    }

    private static String symbol(Kind k) {
        return switch (k) {
            case OPPORTUNITY -> "O";
            case CONFLICT -> "C";
            case AGREEMENT -> "G";
            case NO_WITNESS -> "N";
        };
    }

    private static String description(Kind k) {
        return switch (k) {
            case OPPORTUNITY -> "NOT F OR NOT M";
            case CONFLICT -> "U XOR S";
            case AGREEMENT -> "U XNOR S";
            case NO_WITNESS -> "U NOR S";
        };
    }

    @Override
    public boolean evaluate(Evidence e) {
        return switch (kind) {
            case OPPORTUNITY -> !e.getF() || !e.getW();
            case CONFLICT -> new XorGate().evaluate(e.getX(), e.getY());
            case AGREEMENT -> new XnorGate().evaluate(e.getX(), e.getY());
            case NO_WITNESS -> new NorGate().evaluate(e.getX(), e.getY());
        };
    }
}
