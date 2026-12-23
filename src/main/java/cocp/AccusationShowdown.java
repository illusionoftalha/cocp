package cocp;

import java.util.*;

/** Present a reasoned case; only a fresh actual circuit readback decides it. */
public final class AccusationShowdown {
    public enum Result {
        PENDING,
        ACCEPTED,
        REJECTED
    }

    private int active = -1, step;
    private String bits = "", response = "", note = "";
    private Result result = Result.PENDING;
    private static final String[] PROMPTS = {
        "Show the lethal-trace link.",
        "Trace access to the missing cup.",
        "Establish the route or concealed knowledge.",
        "Check the attack interval.",
        "Establish the evidence chain.",
        "Answer the defence.",
        "Submit your case to the circuit."
    };

    public int active() {
        return active;
    }

    public int step() {
        return step;
    }

    public String response() {
        return response;
    }

    public String note() {
        return note;
    }

    public String prompt() {
        return PROMPTS[Math.min(step, 6)];
    }

    public Result result() {
        return result;
    }

    public void open(int suspect, String evidence) {
        if (suspect < 0 || suspect > 2 || !evidence.matches("[01]{6}"))
            throw new IllegalArgumentException("Accusation data");
        active = suspect;
        bits = evidence;
        step = 0;
        result = Result.PENDING;
        note = "";
        response = "You're accusing me? Then show me what you've got.";
    }

    public void close() {
        active = -1;
    }

    public void reset() {
        close();
        step = 0;
        bits = "";
        response = "";
        note = "";
        result = Result.PENDING;
    }

    public boolean present(int evidence, boolean[] verified) {
        if (active < 0 || step >= 5 || result != Result.PENDING) return false;
        if (evidence < 0 || evidence >= 6 || !verified[evidence]) {
            note = "Only verified evidence can be presented.";
            return false;
        }
        boolean relevant =
                switch (step) {
                    case 0 -> evidence == 0;
                    case 1 -> evidence == 1;
                    case 2 -> evidence == 2 || evidence == 3;
                    case 3 -> evidence == 4;
                    default -> evidence == 5;
                };
        if (!relevant) {
            response = "That record doesn't establish the point you're making.";
            note = "Choose evidence that addresses the current question.";
            return false;
        }
        boolean flag = bits.charAt(evidence) == '1';
        response =
                switch (step) {
                    case 0 ->
                            flag
                                    ? "The short void and cane marks fit me. That is what your report says."
                                    : "The lethal-trace report does not match me. The gun is a different matter.";
                    case 1 ->
                            flag
                                    ? "I had access to the cup. That handoff still needs explaining."
                                    : "You have not established that I handled the cup.";
                    case 2 ->
                            flag
                                    ? "You have linked me through the route or through what I knew."
                                    : "That channel does not establish my part in the attack.";
                    case 3 ->
                            flag
                                    ? "My earlier departure is corroborated. Your case has to account for the attack time."
                                    : "The timing does not independently exclude me. That alone is not a confession.";
                    default ->
                            flag
                                    ? "Your record is verified. But have you distinguished the shot from the lethal wound?"
                                    : "A broken evidence chain matters. You cannot just ignore it.";
                };
        step++;
        note =
                step == 5
                        ? "The suspect challenges your reasoning. Answer before submitting the case."
                        : "Record presented. Continue building the case.";
        return true;
    }

    public boolean defend(int answer) {
        if (active < 0 || step != 5 || result != Result.PENDING) return false;
        if (answer != 1) {
            response = "You're asking one detail to prove everything. That isn't enough.";
            note =
                    "The lethal trace, cup access, route or knowledge, timing and record integrity must be considered together.";
            return false;
        }
        step = 6;
        response = "Then check the complete record. Let the circuit show whether your case holds.";
        note = "Ready for fresh QA, QB, QC and V readbacks. No evidence input has been changed.";
        return true;
    }

    public Result finish(Map<String, Boolean> actual) {
        if (active < 0 || step != 6)
            throw new IllegalStateException("Complete the presentation and defence first");
        if (result != Result.PENDING) return result;
        for (String key : List.of("QA", "QB", "QC", "V"))
            if (actual.get(key) == null)
                throw new IllegalStateException("Missing actual readback " + key);
        long count = List.of("QA", "QB", "QC").stream().filter(actual::get).count();
        if (actual.get("V") != (count == 1))
            throw new IllegalStateException("Inconsistent actual verdict readback");
        boolean accepted = actual.get("V") && count == 1 && actual.get("Q" + (char) ('A' + active));
        result = accepted ? Result.ACCEPTED : Result.REJECTED;
        response =
                accepted
                        ? (active == 2
                                ? "I did love him. Do write that down."
                                : "The circuit supports the presented case.")
                        : "The circuit doesn't support your accusation. Check the evidence you presented.";
        note =
                accepted
                        ? "Actual circuit: exactly one suspect output is on, and it belongs to the accused."
                        : "Accusation rejected. Compare the lethal trace, cup access, timing, hidden knowledge and secured record.";
        return result;
    }

    public static void selfTest() {
        boolean[] v = new boolean[6];
        AccusationShowdown a = new AccusationShowdown();
        a.open(0, "111001");
        if (a.present(0, v) || a.step != 0)
            throw new AssertionError("Unverified evidence accepted");
        Arrays.fill(v, true);
        if (a.present(4, v) || a.step != 0)
            throw new AssertionError("Irrelevant evidence advances presentation");
        try {
            a.finish(Map.of());
            throw new AssertionError("Premature verdict");
        } catch (IllegalStateException expected) {
        }
        for (int e : new int[] {0, 1, 2, 4, 5})
            if (!a.present(e, v)) throw new AssertionError("Relevant evidence rejected");
        if (a.defend(0) || a.step != 5 || !a.defend(1)) throw new AssertionError("Defence guard");
        try {
            a.finish(Map.of());
            throw new AssertionError("Missing readback");
        } catch (IllegalStateException expected) {
        }
        Map<String, Boolean> actual = Map.of("QA", true, "QB", false, "QC", false, "V", true);
        if (a.finish(actual) != Result.ACCEPTED)
            throw new AssertionError("Actual guilty suspect rejected");
        for (int s : new int[] {1, 2}) {
            a.open(s, s == 1 ? "110011" : "011111");
            for (int e : new int[] {0, 1, 3, 4, 5}) a.present(e, v);
            a.defend(1);
            if (a.finish(actual) != Result.REJECTED)
                throw new AssertionError("Wrong suspect accepted");
        }
        a.reset();
        if (a.active != -1 || a.step != 0 || a.result != Result.PENDING)
            throw new AssertionError("Showdown reset");
        System.out.println(
                "PASS: accusation evidence relevance, verified guards, defence, fresh readback requirements, wrong suspects and reset");
    }
}
