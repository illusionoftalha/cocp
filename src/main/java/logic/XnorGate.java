package logic;

public final class XnorGate implements LogicGate {
    @Override
    public boolean evaluate(boolean... inputs) {
        LogicGate.require(inputs, 2);
        return inputs[0] == inputs[1];
    }
}
