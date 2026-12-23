package logic;

import circuit.SuspectResult;

import model.*;

import java.util.*;

/** Eight-input diagram, with game evidence mapped to the diagram signals. */
public final class ExpectedLogic {
    private final List<Clue> clues =
            List.of(
                    new PhysicalClue(PhysicalClue.Kind.PHYSICAL_LINK),
                    new WitnessClue(WitnessClue.Kind.OPPORTUNITY),
                    new PhysicalClue(PhysicalClue.Kind.BROKEN_ALIBI),
                    new WitnessClue(WitnessClue.Kind.CONFLICT),
                    new WitnessClue(WitnessClue.Kind.AGREEMENT),
                    new WitnessClue(WitnessClue.Kind.NO_WITNESS),
                    new PhysicalClue(PhysicalClue.Kind.UNUSABLE_EVIDENCE),
                    new PhysicalClue(PhysicalClue.Kind.USABLE_EVIDENCE));

    public List<Clue> getClues() {
        return clues;
    }

    public SuspectResult evaluateSuspect(Evidence e) {
        Map<String, Boolean> v = new LinkedHashMap<>();
        for (Clue clue : clues) v.put(clue.getSymbol(), clue.evaluate(e));
        // C=X, G=Y, F=F, M=W, U=X, S=Y, W=S, R=R.
        boolean q = v.get("P") && v.get("B") && v.get("G") && !v.get("N") && v.get("T");
        return new SuspectResult(v, q);
    }

    public boolean evaluateVerdict(boolean a, boolean b, boolean c) {
        return (a && !b && !c) || (!a && b && !c) || (!a && !b && c);
    }
}
