package logic;

/** INTERFACE + POLYMORPHISM: every gate offers the same operation. */
public interface LogicGate {
    boolean evaluate(boolean... inputs);

    static void require(boolean[] inputs, int count) {
        if (inputs == null || inputs.length != count) {
            throw new IllegalArgumentException("Gate requires " + count + " input(s)");
        }
    }
}
