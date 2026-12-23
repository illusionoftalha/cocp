package logic;

public final class NorGate implements LogicGate {
    @Override
    public boolean evaluate(boolean... inputs) {
        LogicGate.require(inputs, 2);
        return !(inputs[0] || inputs[1]);
    }
}
