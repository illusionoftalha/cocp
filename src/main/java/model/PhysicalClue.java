package model;

import logic.*;

/** Gate readings used by the suspect module. */
public final class PhysicalClue extends Clue {
    public enum Kind {
        PHYSICAL_LINK,
        BROKEN_ALIBI,
        UNUSABLE_EVIDENCE,
        USABLE_EVIDENCE
    }

    private final Kind kind;

    public PhysicalClue(Kind kind) {
        super(symbol(kind), description(kind));
        this.kind = kind;
    }

    private static String symbol(Kind k) {
        return switch (k) {
            case PHYSICAL_LINK -> "P";
            case BROKEN_ALIBI -> "B";
            case UNUSABLE_EVIDENCE -> "K";
            case USABLE_EVIDENCE -> "T";
        };
    }

    private static String description(Kind k) {
        return switch (k) {
            case PHYSICAL_LINK -> "C AND G";
            case BROKEN_ALIBI -> "F AND M";
            case UNUSABLE_EVIDENCE -> "W XOR R";
            case USABLE_EVIDENCE -> "W AND (W XOR R)";
        };
    }

    @Override
    public boolean evaluate(Evidence e) {
        return switch (kind) {
            case PHYSICAL_LINK -> new AndGate().evaluate(e.getX(), e.getY());
            case BROKEN_ALIBI -> new AndGate().evaluate(e.getF(), e.getW());
            case UNUSABLE_EVIDENCE -> new XorGate().evaluate(e.getS(), e.getR());
            case USABLE_EVIDENCE ->
                    new AndGate().evaluate(e.getS(), new XorGate().evaluate(e.getS(), e.getR()));
        };
    }
}
