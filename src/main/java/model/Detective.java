package model;

/** A domain object identifying the person conducting this game session. */
public final class Detective {
    private final String name;

    public Detective(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
