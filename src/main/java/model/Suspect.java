package model;

/** ENCAPSULATION: immutable suspect; updating evidence creates a replacement. */
public final class Suspect {
    private final String id, name;
    private final Evidence evidence;

    public Suspect(String id, String name, Evidence evidence) {
        this.id = id;
        this.name = name;
        this.evidence = java.util.Objects.requireNonNull(evidence);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Evidence getEvidence() {
        return evidence;
    }

    public Suspect withEvidence(Evidence value) {
        return new Suspect(id, name, value);
    }
}
