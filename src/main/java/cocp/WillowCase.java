package cocp;

/**
 * Authored adaptation of the user's The Last Cup at Willow Hall. A zero means not established, not
 * a finding of innocence. Outputs are game rules.
 */
public final class WillowCase {
    public static final String TITLE = "The Last Cup at Willow Hall";
    public static final String[] NAMES = {"Emma Clarke", "Frank Miller", "Martha Ward"};
    // F lethal-trace compatibility; W cup access; X route evidence; Y hidden
    // wound knowledge; R corroborated timing exclusion; S secured evidence.
    public static final String[] BITS = {"000001", "010011", "111101"};
    public static final String[] TITLES = {
        "Dr. Shaw's examination",
        "The missing blue-rimmed cup",
        "The 9:46 timeline",
        "Martha's police call",
        "Witness cross-checks",
        "Rosa's scene register"
    };
    public static final String[] REPORTS = {
        "No bullet wound: a blue-rimmed porcelain fragment caused the neck injury. The short blood-pattern void and cane-tip trail support Martha, not a match to the revolver's prints.",
        "Seven cups remain from a set of eight. Rosa saw Martha hand the eighth to Frank. Both had access; the handoff does not establish who held it at the attack.",
        "The shot was at 9:46; the medical estimate puts the attack roughly ninety seconds earlier. Frank left at 9:40. The inside-to-landing cane trail supports Martha's route.",
        "At 9:52 Martha said, 'He's bleeding from the neck.' The raised collar concealed that wound; the witnesses had assumed a chest shooting. Her unexplained knowledge is the decisive contradiction.",
        "Rosa and Peter corroborate Frank's 9:40 departure. Peter's window story is impossible with drawn curtains; Tom's second shot is unsupported. Lucy describes the arrivals, not the stabbing.",
        "Rosa sealed the study after discovery. Grant's team logged the samples, call and statements. Emma's earlier handling of the revolver remains disclosed; it is not the lethal weapon."
    };
    public static final double[][] EVIDENCE = {
        {2, 1.4}, {3.8, 2.6}, {9.3, 2.5}, {10, 5.2}, {10, 10.4}, {3, 9}
    };
    public static final double BODY_X = 3.8, BODY_Z = 3.45;

    public static boolean wall(double x, double z) {
        return HouseLayout.wall(x, z);
    }

    public static final String[][] JOURNAL = {
        {
            "Willow Hall / case brief",
            "Inspector Paul Grant. A rainy Thursday in November. Daniel Ward, 55, publisher and owner of Willow Hall, is dead. One shot was heard at 9:46 p.m.; Grant arrived at 10:40. The playable investigation combines the secured scene with the reports returned at dawn.",
            "Emma Clarke, 29: secretary for nine years. Missing accounts, a burnt ledger and Daniel's unfinished accusation give her a powerful reason to fear him. Frank Miller, 52: partner for twenty years; $400,000 in debt, a violent argument and ownership of the Webley make him look guilty.",
            "Martha Ward, 76: Daniel's blind aunt, who raised him. Her nightly 9:30 coffee ritual has continued for forty years. Rosa cooks; Peter tends the garden; Lucy is the maid; Tom, 17, is Daniel's grandnephew. Their evidence is in the witness file.",
            "Inspect the seated body, verify all six records and question all three suspects. Tab opens evidence and circuit notes. The study is a compact adaptation of its 15-by-20-foot plan, with a south door, one latched window behind drawn curtains, a rug and bookcases."
        },
        {
            "Witnesses / the loudest story",
            "Rosa: Martha carried coffee every night without spilling it. That evening Frank offered to take it as a peace offering. Rosa saw Martha hand it over. The kitchen hooks held seven cups from a set of eight.",
            "Peter: he claimed to see a woman's shape through the study window. The sheer drop, brambles and drawn curtains make that account impossible. He was stealing pantry brandy. His separate account of Frank's departure is corroborated by Rosa.",
            "Tom: he wanted to matter, so claimed two shots and a scream. Only one shot and one fired chamber are established. Lucy: Emma was inside when she arrived; Frank followed; Martha was on the landing tapping her cane, already crying.",
            "Emma's prints and blood explain handling the revolver and helping Daniel, not a lethal stabbing. Frank's residue may predate the crime; his cufflink may come from the earlier visit. Motive is not a weapon match."
        },
        {
            "Re-read the room",
            "Daniel sat in his leather chair, rolled back from the walnut desk, facing the south door. His collar was folded high around his jaw. The green blotter was wet with spilled coffee. A blue-rimmed saucer remained upright. No cup was in the room.",
            "Dr. Nina Shaw found no bullet wound. A curved blue-rimmed porcelain sliver was lodged in the neck wound. The gunshot was Daniel's last act, not the cause of death. The bullet lodged in Dickens on the east shelf.",
            "The attack is placed approximately at 9:44-9:44:30 by the story's roughly ninety-second estimate before the 9:46 shot. These are approximate story times, not a precise forensic clock. Frank's 9:40 departure precedes that interval.",
            "The blood-pattern void is about five feet high; Emma is five-eight, Frank six-one, Martha about four-eleven. This is supporting case evidence, not a standalone identification. Cane-tip-sized blood dots run from inside the study to the landing."
        },
        {
            "The words on the recording",
            "Martha's 9:52 call: 'Please hurry. Emma was shouting at him all night. She's in there with him. Oh, my boy, he's bleeding from the neck.'",
            "The collar hid the neck wound. The first accounts described a chest shooting. Martha claimed to have stayed outside and was not told about the hidden wound. Challenge how she knew its location; blindness itself is neither guilt nor an exclusion.",
            "F = lethal-trace compatibility. W = access to the missing cup. X = route evidence for the attack interval. Y = unexplained concealed-wound knowledge. R = corroborated timing exclusion. S = evidence record verified.",
            "New board formula: D=((C AND G) OR NOT F OR NOT M) AND (U XNOR (U OR S)) AND M AND (W XOR R); V=NOT A. The GUI game adapter evaluates the formula per suspect, mapping C=e.X, G=e.Y, F=e.F, M=e.W, U=e.X, S=e.Y, W=e.S, R=e.R, and holding A low. A zero remains not established; one-hot V still requires exactly one suspect output."
        },
        {
            "Reconstruction / the last cup",
            "Frank accepted the coffee, then his lawyer called: Daniel had taken the business assets and Willow Hall. Martha heard Frank's breath change and the cup rattle. She took it back so he would not spill it. Frank went into the study empty-handed, argued, and left at 9:40.",
            "Martha waited, then carried the cup in. Daniel told her he would sell Willow Hall and send her to Seaside Care. She found the cup's rim and broke it on the desk. From his left she used the porcelain fragment, then pocketed the larger pieces.",
            "She left by the familiar doorway, her cane tracing blood toward the landing. Daniel fired after her and struck the east bookcase. The shot shocked her; her grief was real. Emma then picked up the revolver, helping to frame the scene as a shooting.",
            "Martha used Emma's fear and Frank's temper to offer the household the villains it expected. Grant's case rests on the concealed-wound knowledge supported by porcelain, timing, blood pattern and cane marks. Martha holds out her wrists: 'I did love him. Do write that down.'"
        }
    };

    public static boolean pageUnlocked(int page, boolean[] found, boolean solved) {
        return switch (page) {
            case 0 -> true;
            case 1 -> found[4];
            case 2 -> found[0] && found[2];
            case 3 -> found[3] && found[0];
            default -> solved;
        };
    }
}
