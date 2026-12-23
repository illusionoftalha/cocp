package circuit;

import logic.ExpectedLogic;

import model.Evidence;

/** Game-side reference equations used to check the physical output. */
public final class ExpectedCircuit implements CircuitInterface {
    private final ExpectedLogic simulator = new ExpectedLogic();

    @Override
    public SuspectResult evaluateSuspect(Evidence evidence) {
        return simulator.evaluateSuspect(evidence);
    }

    @Override
    public boolean evaluateVerdict(boolean a, boolean b, boolean c) {
        return simulator.evaluateVerdict(a, b, c);
    }
}
