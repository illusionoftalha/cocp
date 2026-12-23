package cocp;

import java.util.Arrays;

/** Six fixed-case observations. An item must be read before interpreting it. */
public final class EvidenceExamination {
    public record Task(
            String action,
            String heading,
            String[] lines,
            String question,
            String[] choices,
            int correct) {}

    private static final Task[] TASKS = {
        new Task(
                "Read medical and trace report",
                "Dr. Nina Shaw / lethal traces",
                new String[] {
                    "No bullet wound. Blue-rimmed porcelain in the neck wound.",
                    "Short blood void: about 5 ft. Martha: about 4 ft 11.",
                    "Cane-tip blood dots begin INSIDE the study.",
                    "Gun prints do not identify the porcelain attacker."
                },
                "Which suspect matches the combined lethal-trace report?",
                new String[] {
                    "Emma, because she held the gun",
                    "Frank, because he owns the gun",
                    "Martha: height and cane trail"
                },
                2),
        new Task(
                "Compare the cup record",
                "The missing eighth cup",
                new String[] {
                    "Blue-rimmed saucer upright. No cup in the study.",
                    "Rosa: 7 cups on hooks from a set of 8.",
                    "Martha's nightly cup was handed to Frank.",
                    "The handoff establishes access, not the final holder."
                },
                "Who had established access to the missing cup?",
                new String[] {"Emma only", "Frank and Martha", "Frank only"},
                1),
        new Task(
                "Reconstruct the timeline",
                "Shot and attack are different events",
                new String[] {
                    "9:40: Rosa and Peter hear Frank leave.",
                    "9:46: one shot. Attack roughly 90 seconds earlier.",
                    "Cane trail runs from inside the study to the landing.",
                    "This route supports Martha; the shot was not fatal."
                },
                "Which route links a suspect to the earlier attack interval?",
                new String[] {
                    "Martha's inside-to-landing cane trail",
                    "Frank's later arrival after Lucy",
                    "Tom's unsupported second shot"
                },
                0),
        new Task(
                "Read the 9:52 call",
                "Police recording / concealed detail",
                new String[] {
                    "Martha: 'He's bleeding from the neck.'",
                    "The raised cardigan collar concealed the neck wound.",
                    "The first accounts assumed a chest shooting.",
                    "Martha claimed she stayed outside and was not told."
                },
                "Who disclosed the concealed wound location?",
                new String[] {"Lucy", "Martha", "Frank"},
                1),
        new Task(
                "Cross-check the statements",
                "Witness reliability / timing",
                new String[] {
                    "Rosa and Peter corroborate Frank leaving at 9:40.",
                    "Peter's window claim fails: curtains drawn, sheer drop.",
                    "Tom's two shots unsupported. Lucy describes arrivals.",
                    "No verified return puts Frank in the attack interval."
                },
                "Whose departure supports the case's timing exclusion?",
                new String[] {
                    "Emma, because she claimed library",
                    "Martha, because she was blind",
                    "Frank: corroborated earlier departure"
                },
                2),
        new Task(
                "Read scene and sample log",
                "Rosa's secured-scene register",
                new String[] {
                    "Rosa sealed the study after discovery; Grant arrived 10:40.",
                    "Porcelain, traces, statements and call logged by team.",
                    "Emma's prior handling of the gun is disclosed.",
                    "The verified case records cover all three suspects."
                },
                "Which suspects have verified evidence records in this case?",
                new String[] {"Only Emma", "Only Martha", "All three"},
                2)
    };
    private final boolean[] read = new boolean[6];
    private final String[] feedback = new String[6];

    public Task task(int id) {
        return TASKS[id];
    }

    public boolean read(int id) {
        return read[id];
    }

    public String feedback(int id) {
        return feedback[id] == null ? "" : feedback[id];
    }

    public void examine(int id) {
        read[id] = true;
        feedback[id] = "Read the detail, then choose what it establishes.";
    }

    public boolean answer(int id, int option) {
        if (!read[id]) {
            feedback[id] = "Examine the detail first.";
            return false;
        }
        if (option < 0 || option >= 3) throw new IllegalArgumentException("Interpretation choice");
        if (option != TASKS[id].correct) {
            feedback[id] = "That doesn't match this record. Check the names and try again.";
            return false;
        }
        feedback[id] = "Finding verified. The recorded evidence has been sent to Arduino.";
        return true;
    }

    public void reset() {
        Arrays.fill(read, false);
        Arrays.fill(feedback, null);
    }

    public String savedRead() {
        StringBuilder s = new StringBuilder();
        for (boolean b : read) s.append(b ? '1' : '0');
        return s.toString();
    }

    public void restore(String value, boolean[] verified) {
        if (!value.matches("[01]{6}")) throw new IllegalArgumentException("Examination save");
        reset();
        for (int i = 0; i < 6; i++) {
            read[i] = value.charAt(i) == '1';
            if (verified[i])
                feedback[i] = "Finding verified. Restored evidence has been sent to Arduino.";
        }
    }

    public static void selfTest() {
        EvidenceExamination e = new EvidenceExamination();
        for (int i = 0; i < 6; i++) {
            int correct = e.task(i).correct;
            if (e.answer(i, correct)) throw new AssertionError("Unread record accepted");
            e.examine(i);
            if (e.answer(i, (correct + 1) % 3))
                throw new AssertionError("Wrong interpretation accepted");
            if (!e.answer(i, correct) || !e.read(i))
                throw new AssertionError("Correct interpretation rejected");
        }
        e.reset();
        for (int i = 0; i < 6; i++)
            if (e.read(i) || !e.feedback(i).isEmpty())
                throw new AssertionError("Examination reset");
        System.out.println(
                "PASS: six evidence tasks, unread/wrong-answer guards, valid interpretations and examination reset");
    }
}
