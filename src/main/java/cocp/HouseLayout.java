package cocp;

import java.util.*;

/** Spatial floor plans. Every room belongs to one continuous ground floor. */
public final class HouseLayout {
    public record Room(
            String name, double left, double right, double top, double bottom, String detail) {
        public boolean contains(double x, double z) {
            return x >= left && x <= right && z >= top && z <= bottom;
        }
    }

    public static final Room[] ROOMS = {
        new Room("Daniel's study", .4, 6.5, .4, 5, "The secured crime scene."),
        new Room(
                "Main hall",
                .4,
                6.7,
                5.2,
                12.6,
                "Rain against the glass. Footsteps carry from the study."),
        new Room(
                "East hall",
                6.7,
                14.6,
                .4,
                12.6,
                "The case records remain where Grant's team logged them."),
        new Room(
                "Service gallery",
                14.6,
                17.3,
                .4,
                12.6,
                "A narrow runner leads to the back rooms and witness gallery."),
        new Room(
                "Library",
                17.3,
                29.6,
                .4,
                4.4,
                "Shelves, a reading chair, and the quiet of a room mentioned in an alibi."),
        new Room(
                "Kitchen",
                17.3,
                24,
                4.6,
                8.6,
                "Seven intact cups hang above the worktop. The eighth hook is empty."),
        new Room(
                "Pantry",
                24.2,
                29.6,
                4.6,
                8.6,
                "Preserves and household stores. A bottle is out of its row."),
        new Room(
                "Conservatory",
                17.3,
                29.6,
                8.8,
                12.6,
                "Rain on glass, crowded leaves, and empty chairs."),
        new Room(
                "Witness gallery",
                40.4,
                43.3,
                .4,
                12.6,
                "Quiet interviews beyond the household passage."),
        new Room(
                "Guest room",
                43.3,
                54.6,
                .4,
                4.4,
                "A made bed. An untouched water jug. Nobody has unpacked."),
        new Room(
                "Linen room",
                43.3,
                54.6,
                4.6,
                8.6,
                "Folded sheets and the smell of furniture polish."),
        new Room(
                "Household archive",
                43.3,
                54.6,
                8.8,
                12.6,
                "Old household inventories; the history of ordinary days, not a hidden solution.")
    };
    public static final double[][] NOTES = {
        {20, 2.2},
        {20, 6.4},
        {26.4, 6.4},
        {20, 10.7},
        {47, 2.2},
        {47, 6.4},
        {47, 10.7},
        {41.5, 11.8}
    };
    public static final String[] NOTE_TEXT = {
        "A reading place worn smooth. This room's appearance cannot verify anybody's alibi. Compare the witness record.",
        "Seven blue-rimmed cups remain on eight hooks. Rosa's signed account is the evidence to compare; looking at the hooks alone does not verify a report.",
        "One bottle stands outside the dust marks of its neighbours. Peter's account, not an assumption about the bottle, belongs in the case file.",
        "Rain runs down the glass. These windows do not provide a view through the study's drawn curtains.",
        "Fresh linen, a closed wardrobe, and a chair turned toward the window. A guest room waiting for someone who has not arrived.",
        "The household repair list records ordinary work: a sticking drawer, a frayed runner, a hinge that needs oil.",
        "The inventory counts cups, blankets and books. A house can hold a lifetime without explaining a single terrible minute.",
        "From here the study door is out of sight. Being in the gallery does not establish where anyone stood during the attack."
    };

    public static int floor(double x) {
        return 0;
    }

    public static double worldX(double x) {
        return x;
    }

    public static double worldZ(double x, double z) {
        return z;
    }

    public static double elevation(double x, double z) {
        return 0;
    }

    public static int room(double x, double z) {
        if (x >= 29.6 && x <= 40.4 && z >= 5.8 && z <= 7.6) return 3;
        for (int i = 0; i < ROOMS.length; i++) if (ROOMS[i].contains(x, z)) return i;
        return -1;
    }

    private static boolean near(double n, double center) {
        return Math.abs(n - center) <= .11;
    }

    private static boolean openings(double z) {
        return z > 2 && z < 3.2 || z > 6 && z < 7.2 || z > 10 && z < 11.2;
    }

    public static boolean wall(double x, double z) {
        if (z < .4 || z > 12.6) return true;
        if (x >= 40.25 && x <= 54.6) {
            return near(x, 43.2) && !openings(z) || (near(z, 4.5) || near(z, 8.7)) && x >= 43.1;
        }
        if (x >= 29.6 && x <= 40.4 && z >= 6 && z <= 7.4) return false;
        if (x < .4 || x > 29.6) return true;
        if (near(x, 14.8) && !(z > 7.1 && z < 8.7)) return true;
        if (x < 14.6)
            return x >= 6.5 && x <= 6.7 && z <= 5.2
                    || z >= 5 && z <= 5.2 && x <= 6.7 && (x < 4.4 || x > 5.6);
        return near(x, 17.2) && !openings(z)
                || (near(z, 4.5) || near(z, 8.7)) && x >= 17.1
                || near(x, 24.1) && z >= 4.5 && z <= 8.7 && !(z > 6 && z < 7.2);
    }

    public static boolean sealed(double x, double z, boolean[] found) {
        return near(x, 17.2) && z >= 10 && z <= 11.2 && !found[5]
                || near(x, 43.2) && z >= 10 && z <= 11.2 && !found[4];
    }

    public static boolean allowed(int room, boolean[] found) {
        return room != 7 && room != 11 || room == 7 && found[5] || room == 11 && found[4];
    }
}
