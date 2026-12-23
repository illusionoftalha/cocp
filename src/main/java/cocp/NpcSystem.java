package cocp;

import java.util.*;
import java.util.function.BiPredicate;

/** Three authored patrols with walking, waiting, conversation and personal-space states. */
public final class NpcSystem {
    public record Pose(
            double x, double z, double turn, double stride, boolean walking, boolean talking) {}

    private record Route(double x, double z, double turn, double distance, boolean walking) {}

    private final double[] phases = new double[3], turns = new double[3];
    private final Pose[] poses = new Pose[3];
    private static final String[] LINES = {
        "Frank: You were holding my revolver, Emma. What was I supposed to think?",
        "Emma: I picked it up. Daniel was bleeding. Why won't anyone listen?",
        "Martha: Hush, both of you. Rosa, is there any coffee left?",
        "Emma: Your argument shook the corridor. Lucy heard you, Frank.",
        "Frank: I left at twenty to ten. Ask Rosa. Ask Peter. Check the time.",
        "Martha: I have known every step in this house since I was a child."
    };
    private static final int[] SPEAKERS = {1, 0, 2, 0, 1, 2}, LISTENERS = {0, 1, 0, 1, 0, 1};

    public NpcSystem() {
        reset();
    }

    public void reset() {
        for (int i = 0; i < 3; i++) {
            phases[i] = i * .6;
            Route r = route(i, phases[i]);
            turns[i] = r.turn;
            poses[i] = new Pose(r.x, r.z, r.turn, r.distance, false, false);
        }
    }

    private static Route route(int who, double phase) {
        double z = who == 0 ? 3.4 : who == 1 ? 6.4 : 8.8;
        double[][] p = {{11.35, z}, {10.8, z}, {10.8, z + .95}, {11.35, z + .95}};
        double speed = who == 2 ? .28 : .55;
        double cycle = 4 * 1.2 + 3 / speed,
                t = phase % cycle,
                distance = Math.floor(phase / cycle) * 3;
        for (int i = 0; i < 4; i++) {
            double[] a = p[i], b = p[(i + 1) % 4];
            double dx = b[0] - a[0],
                    dz = b[1] - a[1],
                    length = Math.hypot(dx, dz),
                    duration = length / speed;
            if (t < 1.2 + duration) {
                double fraction = Math.min(1, Math.max(0, (t - 1.2) / duration));
                double travel = length * fraction * fraction * (3 - 2 * fraction);
                return new Route(
                        a[0] + dx * travel / length,
                        a[1] + dz * travel / length,
                        Math.atan2(dx, dz),
                        distance + travel,
                        t >= 1.2);
            }
            t -= 1.2 + duration;
            distance += length;
        }
        return new Route(p[0][0], p[0][1], -Math.PI / 2, distance, false);
    }

    private static int line(double seconds) {
        double t = (seconds - 4) % 65;
        if (seconds < 4 || t >= 51) return -1;
        int n = (int) (t / 8.5);
        return t % 8.5 < 7.5 ? n : -1;
    }

    public int speaker(double seconds) {
        int n = line(seconds);
        return n < 0 ? -1 : SPEAKERS[n];
    }

    public Pose pose(int who) {
        return poses[who];
    }

    public Pose[] poses() {
        return poses.clone();
    }

    public void tick(
            double dt,
            double seconds,
            double playerX,
            double playerZ,
            BiPredicate<Double, Double> blocked) {
        int n = line(seconds),
                speaker = n < 0 ? -1 : SPEAKERS[n],
                listener = n < 0 ? -1 : LISTENERS[n];
        for (int i = 0; i < 3; i++) {
            Pose old = poses[i];
            boolean near = Math.hypot(old.x - playerX, old.z - playerZ) < 1.15;
            Route next = route(i, phases[i] + dt);
            boolean obstructed = false;
            for (double dx : new double[] {-.23, .23})
                for (double dz : new double[] {-.23, .23})
                    obstructed |= blocked.test(next.x + dx, next.z + dz);
            boolean hold = near || i == speaker || i == listener || obstructed;
            if (!hold) phases[i] += dt;
            Route r = route(i, phases[i]);
            double target = r.turn;
            if (near && i != 2) target = Math.atan2(playerX - r.x, playerZ - r.z);
            else if (i == speaker || i == listener) {
                Pose other = poses[i == speaker ? listener : speaker];
                target = Math.atan2(other.x - r.x, other.z - r.z);
            }
            double delta = Math.atan2(Math.sin(target - turns[i]), Math.cos(target - turns[i]));
            turns[i] += Math.max(-dt * 3, Math.min(dt * 3, delta));
            poses[i] = new Pose(r.x, r.z, turns[i], r.distance, !hold && r.walking, i == speaker);
        }
    }

    public String subtitle(
            double seconds, double x, double z, BiPredicate<Double, Double> visible) {
        int n = line(seconds);
        if (n < 0) return "";
        Pose p = poses[SPEAKERS[n]];
        return Math.hypot(p.x - x, p.z - z) <= 4.3 && visible.test(p.x, p.z) ? LINES[n] : "";
    }

    public boolean blocks(double x, double z) {
        for (Pose p : poses) if (Math.hypot(p.x - x, p.z - z) < .29) return true;
        return false;
    }

    public Pose[] interview(int who, double playerX, double playerZ) {
        Pose[] result = poses();
        Pose p = result[who];
        result[who] =
                new Pose(p.x, p.z, Math.atan2(playerX - p.x, playerZ - p.z), p.stride, false, true);
        return result;
    }

    public String save() {
        return phases[0] + "," + phases[1] + "," + phases[2];
    }

    public void restore(String value) {
        String[] s = value.split(",");
        if (s.length != 3) throw new IllegalArgumentException("NPC save");
        double[] read = new double[3];
        for (int i = 0; i < 3; i++) {
            read[i] = Double.parseDouble(s[i]);
            if (!Double.isFinite(read[i]) || read[i] < 0 || read[i] > 1e9)
                throw new IllegalArgumentException("NPC route time");
        }
        for (int i = 0; i < 3; i++) {
            phases[i] = read[i];
            Route r = route(i, phases[i]);
            turns[i] = r.turn;
            poses[i] = new Pose(r.x, r.z, r.turn, r.distance, false, false);
        }
    }

    public static void selfTest() {
        Route early = route(0, 1.21), middle = route(0, 1.7), later = route(0, 1.71);
        if (Math.hypot(early.x - 11.35, early.z - 3.4)
                >= Math.hypot(later.x - middle.x, later.z - middle.z))
            throw new AssertionError("Walking must ease into motion");
        NpcSystem a = new NpcSystem();
        Pose start = a.pose(0);
        for (int i = 0; i < 90; i++) a.tick(.05, 0, 2, 10, (x, z) -> false);
        if (Math.hypot(a.pose(0).x - start.x, a.pose(0).z - start.z) < .7)
            throw new AssertionError("Actual walking route");
        Pose p = a.pose(0);
        a.tick(.05, 0, p.x + .6, p.z, (x, z) -> false);
        if (a.pose(0).walking || a.pose(0).x != p.x || a.pose(0).z != p.z)
            throw new AssertionError("Personal-space stop");
        String saved = a.save();
        NpcSystem b = new NpcSystem();
        b.restore(saved);
        if (!b.save().equals(saved) || b.pose(0).x != p.x)
            throw new AssertionError("Route restore");
        Pose speaker = a.pose(1);
        if (a.subtitle(5, speaker.x - 1, speaker.z, (x, z) -> true).isEmpty()
                || !a.subtitle(5, 1, 1, (x, z) -> true).isEmpty()
                || !a.subtitle(5, speaker.x - 1, speaker.z, (x, z) -> false).isEmpty())
            throw new AssertionError("Subtitle range and wall guards");
        double phase = a.phases[0];
        a.tick(.05, 0, 2, 10, (x, z) -> true);
        if (a.phases[0] != phase) throw new AssertionError("Obstruction stop");
        System.out.println(
                "PASS: NPC walking routes, personal space, obstacle stops, range/wall subtitle guards and route save/load");
    }
}
