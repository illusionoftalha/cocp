package cocp;

import circuit.ExpectedCircuit;

import model.Evidence;

/** Offline checks of the game-side reference equations. No hardware is opened. */
final class ProjectChecks {
    static void run() {
        ExpectedCircuit circuit = new ExpectedCircuit();
        int high = 0;
        for (int n = 0; n < 64; n++) {
            boolean f = (n & 32) != 0,
                    w = (n & 16) != 0,
                    x = (n & 8) != 0,
                    y = (n & 4) != 0,
                    r = (n & 2) != 0,
                    s = (n & 1) != 0;
            boolean expected = f && w && x && y && s && !r;
            boolean actual = circuit.evaluateSuspect(new Evidence(f, w, x, y, r, s)).isGuilty();
            if (actual != expected) throw new AssertionError("Evidence row " + n);
            if (actual) high++;
        }
        if (high != 1) throw new AssertionError("Unexpected HIGH count");
        for (int n = 0; n < 8; n++) {
            boolean actual = circuit.evaluateVerdict((n & 4) != 0, (n & 2) != 0, (n & 1) != 0);
            if (actual != (Integer.bitCount(n) == 1)) throw new AssertionError("Verdict row " + n);
        }
        System.out.println(
                "PASS: 64 evidence rows and 8 verdict rows. Arduino hardware was not tested.");
    }
}
