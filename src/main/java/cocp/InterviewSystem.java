package cocp;

import java.util.Arrays;

/** Fixed-case interview state. Statements never replace verified circuit inputs. */
public final class InterviewSystem {
    public static final String[] QUESTIONS = {
        "Where were you before the shot?",
        "Tell me about Daniel and the cup.",
        "What are you keeping from me?"
    };
    private static final String[][] ANSWERS = {
        {
            "In the library. I heard the shot and went to help. I picked up the revolver. I shouldn't have touched it.",
            "Nine years sorting his letters and accounts. Tonight he wanted me to answer for them. I didn't bring his coffee.",
            "The money. Eighty thousand dollars. I burned ledger pages because I was frightened. That doesn't mean I killed him."
        },
        {
            "I left his study at twenty to ten. Rosa heard the door. Ask Peter too. I was at the far end when the shot came.",
            "I offered to carry his coffee. A peace offering. Then my lawyer called. Daniel had taken everything. After that... I remember shouting. Not the cup.",
            "Four hundred thousand dollars. Twenty years together. Yes, I threatened him. The revolver was mine, lent after the burglary. I'd been at the range that afternoon."
        },
        {
            "On the landing, dear. Counting the steps as I always do. Then the shot. Such a terrible sound.",
            "Every night at half past nine, for forty years. Frank offered to take it this once. Some habits are how I say I love him.",
            "He was tired. He worked too late. This house was my father's. You cannot understand what it is to know every board with your hands."
        }
    };
    private static final String[][] REPLIES = {
        {
            "A piece of the cup? Then the gun didn't kill him? I found him like that. I tried to help.",
            "I didn't carry his coffee. Rosa would know who did.",
            "All right. Lucy saw me in the corridor at 9:40. I went to the little office. I was burning the pages. I lied about the library.",
            "Martha said that? I thought he'd been shot in the chest. His collar was up.",
            "Peter couldn't have seen through those curtains. And Tom... there was one shot. One.",
            "I touched the revolver before Rosa sealed the room. Make sure your record says that."
        },
        {
            "You have my cufflink and residue. But you're telling me the wound was porcelain? Then test the thing that actually killed him.",
            "Rosa gave me the cup. Martha was beside me on the stairs. The phone rang. It rattled in my hand. After that, I can't swear where it went.",
            "Four minutes before the attack. That's what I've been telling you. I didn't go back.",
            "I didn't know where the wound was. Why would she say his neck?",
            "Rosa and Peter heard me leave. The cufflink could have fallen when I was there earlier. Test my story, not my temper.",
            "Keep the gun in your record. Just stop calling it the murder weapon."
        },
        {
            "A cane can leave a mark anywhere in this house. I have walked these corridors all my life.",
            "Frank was shaking. He might have spilled it. I... I cannot remember everything about that dreadful evening.",
            "I know the way to his study. That is not the same as going inside that night.",
            "I must have heard someone say it. No? Nobody? ... You have listened very carefully, Inspector.",
            "Emma was in the corridor. I knew her step. Frank's temper was known to the whole house.",
            "Rosa is a good girl. She did what she thought was right."
        }
    };
    private final boolean[][] asked = new boolean[3][3], presented = new boolean[3][6];
    private int active = -1;
    private String response = "Choose a question.", note = "";

    public void open(int suspect) {
        if (suspect < 0 || suspect > 2) throw new IllegalArgumentException("Suspect");
        active = suspect;
        response =
                new String[] {
                            "Please. I was trying to help him.",
                            "Ask your questions, Inspector.",
                            "Has someone brought you coffee, dear?"
                        }
                        [suspect];
        if (complete(suspect))
            response =
                    new String[] {
                                "You have my account, Inspector. What else do you need?",
                                "I remember your questions. Check my answers against the time.",
                                "You have been very patient, Inspector. What would you like to ask now?"
                            }
                            [suspect];
        note = "";
    }

    public void close() {
        active = -1;
    }

    public String savedQuestions() {
        StringBuilder s = new StringBuilder();
        for (boolean[] row : asked) for (boolean b : row) s.append(b ? '1' : '0');
        return s.toString();
    }

    public String savedPresentations() {
        StringBuilder s = new StringBuilder();
        for (boolean[] row : presented) for (boolean b : row) s.append(b ? '1' : '0');
        return s.toString();
    }

    public void restore(String questions, String presentations) {
        if (!questions.matches("[01]{9}") || !presentations.matches("[01]{18}"))
            throw new IllegalArgumentException("Interview save");
        reset();
        for (int i = 0; i < 3; i++) {
            for (int q = 0; q < 3; q++) asked[i][q] = questions.charAt(i * 3 + q) == '1';
            for (int e = 0; e < 6; e++) presented[i][e] = presentations.charAt(i * 6 + e) == '1';
        }
    }

    public int active() {
        return active;
    }

    public String response() {
        return response;
    }

    public String note() {
        return note;
    }

    public boolean asked(int q) {
        return active >= 0 && asked[active][q];
    }

    public boolean presented(int evidence) {
        return active >= 0 && presented[active][evidence];
    }

    /** Presentation state is derived solely from questions/exhibits the player has earned. */
    public int reaction(int suspect) {
        int discussed = 0;
        for (boolean value : presented[suspect]) if (value) discussed++;
        return discussed > 0 ? 2 : asked[suspect][2] ? 1 : 0;
    }

    public boolean complete(int suspect) {
        return asked[suspect][0] && asked[suspect][1] && asked[suspect][2];
    }

    public void ask(int question) {
        if (active < 0 || question < 0 || question >= 3)
            throw new IllegalStateException("No valid interview question");
        boolean repeated = asked[active][question];
        asked[active][question] = true;
        response =
                (repeated
                                ? new String[] {
                                            "My account has not changed. ",
                                            "I remember. Let me be precise. ",
                                            "Yes, dear. I remember you asking. "
                                        }
                                        [active]
                                : "")
                        + ANSWERS[active][question];
        note = "";
    }

    public boolean present(int evidence, boolean[] found) {
        if (active < 0 || evidence < 0 || evidence >= 6)
            throw new IllegalStateException("No valid interview evidence");
        if (!found[evidence]) {
            note = "Collect that evidence before presenting it.";
            return false;
        }
        if (!asked[active][0]) {
            note = "Ask where they were before comparing their account with evidence.";
            return false;
        }
        presented[active][evidence] = true;
        response = REPLIES[active][evidence];
        note =
                active == 0 && evidence == 2
                        ? "Account challenged: Emma admits the corridor and burning the ledger. That establishes concealment, not the stabbing."
                        : active == 2 && evidence == 3
                                ? "Account challenged: Martha named a neck wound hidden by the collar before anyone had disclosed it."
                                : "";
        return true;
    }

    public void reset() {
        for (boolean[] a : asked) Arrays.fill(a, false);
        for (boolean[] a : presented) Arrays.fill(a, false);
        active = -1;
        response = "Choose a question.";
        note = "";
    }

    public static void selfTest() {
        InterviewSystem i = new InterviewSystem();
        boolean[] found = new boolean[6];
        i.open(0);
        if (i.complete(0)) throw new AssertionError("Opening is not an interview");
        if (i.present(2, found) || i.presented(2))
            throw new AssertionError("Cannot invent evidence");
        found[2] = true;
        if (i.present(2, found)) throw new AssertionError("Need an account first");
        i.ask(0);
        i.ask(0);
        if (i.complete(0)) throw new AssertionError("Repeat question cannot complete interview");
        if (!i.present(2, found) || !i.note.contains("Account challenged"))
            throw new AssertionError("Missing witness challenge");
        for (int s = 0; s < 3; s++) {
            i.open(s);
            i.ask(2);
            i.ask(0);
            if (i.complete(s)) throw new AssertionError("Missing access question");
            i.ask(1);
            if (!i.complete(s)) throw new AssertionError("Interview must finish");
        }
        Arrays.fill(found, true);
        for (int s = 0; s < 3; s++) {
            i.open(s);
            for (int e = 0; e < 6; e++)
                if (!i.present(e, found) || !i.presented(e))
                    throw new AssertionError("Missing evidence response");
        }
        InterviewSystem restored = new InterviewSystem();
        restored.restore(i.savedQuestions(), i.savedPresentations());
        restored.open(0);
        if (!restored.response().contains("account") || restored.reaction(0) != 2)
            throw new AssertionError("Earned interview memory survives restore");
        restored.ask(0);
        if (!restored.response().startsWith("My account has not changed."))
            throw new AssertionError("Repeat question response");
        InterviewSystem fresh = new InterviewSystem();
        for (int s = 0; s < 3; s++)
            if (fresh.reaction(s) != 0)
                throw new AssertionError("No hidden-guilt reaction at start");
        i.reset();
        for (int s = 0; s < 3; s++) if (i.complete(s)) throw new AssertionError("Reset interview");
        if (i.active() != -1) throw new AssertionError("Reset closes conversation");
        System.out.println(
                "PASS: question progression, repeat protection, evidence guards, witness challenge, 18 evidence responses and interview reset");
    }
}
