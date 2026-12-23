package circuit;

import java.util.*;

/** Immutable output snapshot in the same order as the Arduino output pins. */
public final class SuspectResult {
    private final Map<String, Boolean> clues;
    private final boolean guilty;

    public SuspectResult(Map<String, Boolean> clues, boolean guilty) {
        this.clues = Collections.unmodifiableMap(new LinkedHashMap<>(clues));
        this.guilty = guilty;
    }

    public Map<String, Boolean> getClues() {
        return clues;
    }

    public boolean isGuilty() {
        return guilty;
    }
}
