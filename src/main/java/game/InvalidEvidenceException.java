package game;

/** CUSTOM EXCEPTION: invalid CLI evidence is recoverable, not a game crash. */
public final class InvalidEvidenceException extends Exception {
    public InvalidEvidenceException(String message) {
        super(message);
    }
}
