package logic;

/** AND supports two or more inputs, including our four-input guilt gate. */
public final class AndGate implements LogicGate {
    @Override
    public boolean evaluate(boolean... inputs) {
        if (inputs == null || inputs.length < 2)
            throw new IllegalArgumentException("AND needs at least two inputs");
        boolean result = true;
        for (boolean input : inputs) result &= input;
        return result;
    }
}
