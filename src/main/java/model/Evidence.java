package model;

/** Immutable snapshot of the six game evidence inputs. */
public final class Evidence {
    private final boolean f, w, x, y, r, s;

    public Evidence(boolean f, boolean w, boolean x, boolean y, boolean r, boolean s) {
        this.f = f;
        this.w = w;
        this.x = x;
        this.y = y;
        this.r = r;
        this.s = s;
    }

    public boolean getF() {
        return f;
    }

    public boolean getW() {
        return w;
    }

    public boolean getX() {
        return x;
    }

    public boolean getY() {
        return y;
    }

    public boolean getR() {
        return r;
    }

    public boolean getS() {
        return s;
    }

    public String getBits() {
        return "" + bit(f) + bit(w) + bit(x) + bit(y) + bit(r) + bit(s);
    }

    private static int bit(boolean v) {
        return v ? 1 : 0;
    }
}
