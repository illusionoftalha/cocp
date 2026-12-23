package cocp;

import game.GameEngine;

import java.util.*;

/** Reads the single physical breadboard for each suspect in sequence. */
final class GameCircuitBridge implements AutoCloseable {
    private final ArduinoLink arduino;

    private GameCircuitBridge(ArduinoLink arduino) {
        this.arduino = arduino;
    }

    static GameCircuitBridge connect() throws Exception {
        return new GameCircuitBridge(ArduinoLink.open());
    }

    Map<String, Boolean> update(GameEngine engine) {
        return update(engine, 0);
    }

    Map<String, Boolean> update(GameEngine engine, int selected) {
        var expected = engine.evaluateBoard();
        var actual = new LinkedHashMap<String, Boolean>();
        // Leave the selected suspect's physical output on the LED last.
        for (int step = 1; step <= 3; step++) {
            int index = (selected + step) % 3;
            var suspect = engine.getSuspects().get(index);
            boolean result = arduino.evaluate(suspect.getEvidence().getBits());
            if (result != expected.get(suspect.getId()).isGuilty())
                throw new IllegalStateException(
                        "Breadboard output differs for suspect "
                                + suspect.getId()
                                + ". Check D2-D10 and the circuit power.");
            actual.put("Q" + suspect.getId(), result);
        }
        actual.put("V", actual.values().stream().filter(Boolean::booleanValue).count() == 1);
        return actual;
    }

    @Override
    public void close() {
        arduino.close();
    }
}
