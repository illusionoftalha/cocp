package game;

import circuit.*;

import model.*;

import java.util.*;

public final class GameEngine {
    private final CircuitInterface circuit;
    private final Detective detective;
    private final List<Suspect> suspects = new ArrayList<>();

    // DEPENDENCY INJECTION: callers choose the implementation of the interface.
    public GameEngine(CircuitInterface circuit, Detective detective) {
        this.circuit = Objects.requireNonNull(circuit);
        this.detective = Objects.requireNonNull(detective);
        reset();
    }

    public void reset() {
        suspects.clear();
        Evidence none = new Evidence(false, false, false, false, false, false);
        suspects.add(new Suspect("A", "Emma Clarke", none));
        suspects.add(new Suspect("B", "Frank Miller", none));
        suspects.add(new Suspect("C", "Martha Ward", none));
    }

    public void setEvidence(String id, String bits) throws InvalidEvidenceException {
        if (bits == null || !bits.matches("[01]{6}"))
            throw new InvalidEvidenceException(
                    "Use exactly six bits in F W X Y R S order, e.g. 111001");
        int index = -1;
        for (int i = 0; i < suspects.size(); i++)
            if (suspects.get(i).getId().equalsIgnoreCase(id)) index = i;
        if (index < 0) throw new InvalidEvidenceException("Suspect must be A, B, or C");
        Evidence e =
                new Evidence(
                        bits.charAt(0) == '1',
                        bits.charAt(1) == '1',
                        bits.charAt(2) == '1',
                        bits.charAt(3) == '1',
                        bits.charAt(4) == '1',
                        bits.charAt(5) == '1');
        suspects.set(index, suspects.get(index).withEvidence(e));
    }

    public List<Suspect> getSuspects() {
        return List.copyOf(suspects);
    }

    public Detective getDetective() {
        return detective;
    }

    public Map<String, SuspectResult> evaluateBoard() {
        Map<String, SuspectResult> results = new LinkedHashMap<>();
        for (Suspect s : suspects) results.put(s.getId(), circuit.evaluateSuspect(s.getEvidence()));
        return Collections.unmodifiableMap(results);
    }

    public boolean verdict(Map<String, SuspectResult> board) {
        return circuit.evaluateVerdict(
                board.get("A").isGuilty(), board.get("B").isGuilty(), board.get("C").isGuilty());
    }

    public GameState state(Map<String, SuspectResult> board) {
        long count = board.values().stream().filter(SuspectResult::isGuilty).count();
        return count == 0
                ? GameState.INVESTIGATING
                : count == 1 ? GameState.UNIQUE_SUSPECT : GameState.CONFLICTING_EVIDENCE;
    }
}
