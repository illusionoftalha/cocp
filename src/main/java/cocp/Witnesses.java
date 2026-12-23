package cocp;

/** Authored witness interviews. These statements do not award verified circuit evidence. */
public final class Witnesses {
    public record Person(
            String name, String role, double x, double z, String model, double height) {}

    public static final Person[] PEOPLE = {
        new Person("Rosa", "Cook", 45.5, 3.2, "rosa", .93),
                new Person("Peter", "Gardener", 51.5, 3.3, "peter", 1.0),
        new Person("Tom", "Grandnephew", 45.5, 7.7, "tom", .91),
                new Person("Lucy", "Maid", 50, 7.7, "lucy", .92),
        new Person("Dr. Nina Shaw", "Medical examiner", 41.5, 9.1, "nina", .96)
    };
    public static final String[][] QUESTIONS = {
        {
            "Who carried Daniel's coffee?",
            "How many cups were on the hooks?",
            "When did Frank leave?"
        },
        {
            "What did you see through the window?",
            "Why were you in the pantry?",
            "Did you hear Frank leave?"
        },
        {
            "How many shots did you hear?",
            "Did you see another bullet?",
            "Why did you mention a scream?"
        },
        {"Who reached the study first?", "Where was Martha?", "Where did you see Emma earlier?"},
        {
            "Was Daniel shot?",
            "What can the timing establish?",
            "What can the blood pattern establish?"
        }
    };
    public static final String[][] ANSWERS = {
        {
            "Martha brought his coffee every night at half past nine. Tonight Frank offered to take it. I saw Martha put the cup and saucer into his hands at the kitchen door.",
            "Seven cups. There should have been eight. I counted again after we found him. Read the signed witness file before treating my recollection as verified evidence.",
            "Twenty to ten. I heard the door slam and his boots go away. Peter heard him too. The shot came later."
        },
        {
            "A woman's shape, I said. But the curtains were drawn. I couldn't have seen through them. That part of my account was a lie.",
            "The brandy. I was taking Rosa's pantry brandy. I invented the shape so you wouldn't ask why I was there. I should have told you at the start.",
            "I heard Frank leave at 9:40. Rosa heard him too. That part is true. I did not see him go back."
        },
        {
            "Two, I thought. Maybe the door was the first noise. Everyone wanted an answer and I wanted to be useful. I should have said I wasn't certain.",
            "No. I did not see another bullet. You found one fired chamber and one bullet. I sent everyone searching for something I never saw.",
            "I was downstairs and came running after the shot. I wanted to sound certain. Lucy remembered what she actually heard. I should have done that."
        },
        {
            "I reached the study first. Emma was already inside, kneeling with the revolver in her hands. Frank came after me.",
            "On the landing, tapping her cane. She was already crying before I told her what we had found. I hadn't seen her go into the study.",
            "The east corridor, at 9:40. She told you she'd been in the library. I am sorry, but that isn't where I saw her."
        },
        {
            "There is no bullet wound. The lethal injury was to the neck. A curved blue-rimmed porcelain fragment was lodged there. Read my signed examination and compare the saucer.",
            "The story's estimate is roughly ninety seconds between injury and the 9:46 shot. That places the attack around 9:44 to 9:44:30. It is an estimate, not an exact forensic clock.",
            "The short void and cane-tip trail support a reconstruction, but neither identifies a person alone. Compare the porcelain, call and timeline. Preserve the complete record."
        }
    };
    private final HouseDiscovery memory;
    private int active = -1;
    private String response = "";

    public Witnesses(HouseDiscovery memory) {
        this.memory = memory;
    }

    public int active() {
        return active;
    }

    public String response() {
        return response;
    }

    public void close() {
        active = -1;
    }

    public void open(int id) {
        if (id < 0 || id >= 5) throw new IllegalArgumentException("Witness");
        active = id;
        response =
                new String[] {
                            "I can tell you what I heard, Inspector.",
                            "I owe you an honest account.",
                            "Please let me explain what I actually heard.",
                            "I remember who arrived. Ask me about that.",
                            "Ask me about the findings. Keep them separate from assumptions."
                        }
                        [id];
    }

    public boolean asked(int question) {
        return active >= 0 && memory.witnessAsked[active * 3 + question];
    }

    public void ask(int question) {
        if (active < 0 || question < 0 || question >= 3)
            throw new IllegalStateException("Witness question");
        boolean repeat = asked(question);
        memory.witnessAsked[active * 3 + question] = true;
        response = (repeat ? "As I told you, Inspector: " : "") + ANSWERS[active][question];
    }
}
