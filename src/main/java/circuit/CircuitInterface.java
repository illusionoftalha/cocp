package circuit;

import model.Evidence;

public interface CircuitInterface {
    SuspectResult evaluateSuspect(Evidence evidence);

    boolean evaluateVerdict(boolean a, boolean b, boolean c);
}
