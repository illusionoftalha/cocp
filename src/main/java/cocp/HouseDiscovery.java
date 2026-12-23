package cocp;

import java.util.*;

/** Optional discoveries and sightings; never writes evidence or circuit inputs. */
public final class HouseDiscovery {
    public final boolean[] visited = new boolean[12],
            notes = new boolean[8],
            witnessAsked = new boolean[15],
            links = new boolean[15];
    public final double[][] sightings = {{-1, -1}, {-1, -1}, {-1, -1}};

    public void reset() {
        Arrays.fill(visited, false);
        Arrays.fill(notes, false);
        Arrays.fill(witnessAsked, false);
        Arrays.fill(links, false);
        for (double[] p : sightings) Arrays.fill(p, -1);
    }

    public void visit(double x, double z) {
        int room = HouseLayout.room(x, z);
        if (room >= 0) visited[room] = true;
    }

    public void see(int id, double x, double z) {
        sightings[id][0] = x;
        sightings[id][1] = z;
    }

    public int count() {
        int n = 0;
        for (boolean b : visited) if (b) n++;
        return n;
    }

    private static String bits(boolean[] values) {
        StringBuilder s = new StringBuilder();
        for (boolean b : values) s.append(b ? '1' : '0');
        return s.toString();
    }

    public String save() {
        StringJoiner seen = new StringJoiner(",");
        for (double[] p : sightings) for (double n : p) seen.add(Double.toString(n));
        return bits(visited)
                + "|"
                + bits(notes)
                + "|"
                + seen
                + "|"
                + bits(witnessAsked)
                + "|"
                + bits(links);
    }

    public void restore(String value) {
        String[] parts = value.split("\\|", -1);
        if ((parts.length < 3 || parts.length > 5)
                || !parts[0].matches("[01]{12}")
                || !parts[1].matches("[01]{8}"))
            throw new IllegalArgumentException("Invalid discoveries");
        String questions = parts.length >= 4 ? parts[3] : "000000000000000";
        if (!questions.matches("[01]{15}"))
            throw new IllegalArgumentException("Invalid witness memory");
        String connections = parts.length == 5 ? parts[4] : "000000000000000";
        if (!connections.matches("[01]{15}"))
            throw new IllegalArgumentException("Invalid connections");
        String[] seen = parts[2].split(",", -1);
        if (seen.length != 6) throw new IllegalArgumentException("Invalid sightings");
        double[][] read = new double[3][2];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 2; j++) {
                read[i][j] = Double.parseDouble(seen[i * 2 + j]);
                if (!Double.isFinite(read[i][j]))
                    throw new IllegalArgumentException("Invalid sighting coordinate");
            }
            if (!(read[i][0] == -1 && read[i][1] == -1)
                    && (read[i][0] < .4
                            || read[i][0] > 14.6
                            || read[i][1] < .4
                            || read[i][1] > 12.6))
                throw new IllegalArgumentException("Sighting outside suspect floor plan");
        }
        for (int i = 0; i < 15; i++) links[i] = connections.charAt(i) == '1';
        for (int i = 0; i < 15; i++) witnessAsked[i] = questions.charAt(i) == '1';
        for (int i = 0; i < 12; i++) visited[i] = parts[0].charAt(i) == '1';
        for (int i = 0; i < 8; i++) notes[i] = parts[1].charAt(i) == '1';
        for (int i = 0; i < 3; i++) System.arraycopy(read[i], 0, sightings[i], 0, 2);
    }

    public static int pair(int a, int b) {
        if (a < 0 || b < 0 || a >= 6 || b >= 6 || a == b)
            throw new IllegalArgumentException("Evidence pair");
        if (a > b) {
            int swap = a;
            a = b;
            b = swap;
        }
        int index = 0;
        for (int i = 0; i < a; i++) index += 5 - i;
        return index + b - a - 1;
    }

    public boolean connect(int a, int b, boolean[] verified) {
        if (a == b || a < 0 || b < 0 || a >= 6 || b >= 6 || !verified[a] || !verified[b])
            return false;
        int index = pair(a, b);
        links[index] = !links[index];
        return true;
    }

    public void validateEvidence(String verified) {
        for (int a = 0; a < 6; a++)
            for (int b = a + 1; b < 6; b++)
                if (links[pair(a, b)] && (verified.charAt(a) != '1' || verified.charAt(b) != '1'))
                    throw new IllegalArgumentException("Connection references unverified evidence");
    }

    public static String empty() {
        return new HouseDiscovery().save();
    }

    public static void selfTest(SceneRenderer renderer, java.nio.file.Path dir) throws Exception {
        boolean[] verified = {true, true, true, true, true, true};
        for (double[] origin : new double[][] {{3.5, 10.5}}) {
            boolean[][] reached = new boolean[275][65];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            int sx = (int) (origin[0] * 5), sz = (int) (origin[1] * 5);
            queue.add(new int[] {sx, sz});
            reached[sx][sz] = true;
            while (!queue.isEmpty()) {
                int[] cell = queue.remove();
                for (int[] step : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int nx = cell[0] + step[0], nz = cell[1] + step[1];
                    if (nx < 0 || nz < 0 || nx >= 275 || nz >= 65 || reached[nx][nz]) continue;
                    double x = (nx + .5) / 5.0, z = (nz + .5) / 5.0;
                    boolean blocked = false;
                    for (double dx : new double[] {-.2, .2})
                        for (double dz : new double[] {-.2, .2})
                            blocked |=
                                    HouseLayout.wall(x + dx, z + dz)
                                            || renderer.blocks(x + dx, z + dz);
                    if (!blocked) {
                        reached[nx][nz] = true;
                        queue.add(new int[] {nx, nz});
                    }
                }
            }
            int floor = HouseLayout.floor(origin[0]);
            for (int id = 0; id < HouseLayout.ROOMS.length; id++)
                if (HouseLayout.floor(HouseLayout.ROOMS[id].left()) == floor) {
                    boolean reachable = false;
                    for (int x = 0; x < 275 && !reachable; x++)
                        for (int z = 0; z < 65 && !reachable; z++)
                            reachable =
                                    reached[x][z]
                                            && HouseLayout.room((x + .5) / 5.0, (z + .5) / 5.0)
                                                    == id;
                    if (!reachable)
                        throw new AssertionError(
                                "Room unreachable: " + HouseLayout.ROOMS[id].name());
                }
            for (int id = 0; id < HouseLayout.NOTES.length; id++)
                if (HouseLayout.floor(HouseLayout.NOTES[id][0]) == floor) {
                    double[] target = HouseLayout.NOTES[id];
                    boolean reachable = false;
                    for (int x = 0; x < 275 && !reachable; x++)
                        for (int z = 0; z < 65 && !reachable; z++) {
                            double px = (x + .5) / 5.0, pz = (z + .5) / 5.0;
                            if (!reached[x][z] || Math.hypot(px - target[0], pz - target[1]) >= 1.6)
                                continue;
                            boolean clear = true;
                            for (double t = .1; t < .95; t += .05)
                                clear &=
                                        !HouseLayout.wall(
                                                px + (target[0] - px) * t,
                                                pz + (target[1] - pz) * t);
                            reachable = clear;
                        }
                    if (!reachable) throw new AssertionError("Observation unreachable: " + id);
                }
        }
        for (double x = .4; x < 54.6; x += .1)
            if (HouseLayout.elevation(x, 6.7) != 0
                    || HouseLayout.floor(x) != 0
                    || HouseLayout.worldX(x) != x
                    || HouseLayout.worldZ(x, 6.7) != 6.7)
                throw new AssertionError("All rooms must share the ground plane");
        if (!HouseLayout.sealed(17.2, 10.6, new boolean[6])
                || HouseLayout.sealed(17.2, 10.6, verified)
                || !HouseLayout.sealed(43.2, 10.6, new boolean[6])
                || HouseLayout.sealed(43.2, 10.6, verified))
            throw new AssertionError("Access seals");
        HouseDiscovery a = new HouseDiscovery();
        a.visit(20, 2);
        a.visit(47, 6.5);
        a.notes[4] = true;
        a.see(0, 11.3, 3.4);
        HouseDiscovery b = new HouseDiscovery();
        b.restore(a.save());
        if (!a.save().equals(b.save())) throw new AssertionError("Discovery round trip");
        for (String bad :
                new String[] {
                    "bad", a.save().replace("11.3", "NaN"), a.save().replace("11.3", "1000")
                }) {
            try {
                b.restore(bad);
                throw new AssertionError("Malformed discovery accepted");
            } catch (IllegalArgumentException expected) {
            }
        }
        System.out.println(
                "PASS: single ground floor, all twelve areas and eight observations reachable with player-sized collisions; access seals and discovery validation");
    }
}
