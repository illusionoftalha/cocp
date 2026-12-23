package cocp;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Versioned, bounded save format. Never serializes simulator outputs or Java objects. */
public final class CaseSave {
    public record Snapshot(
            String recovered,
            String verified,
            String read,
            String asked,
            String presented,
            boolean body,
            boolean solved,
            int held,
            int wrong,
            double x,
            double z,
            double yaw,
            double pitch,
            double seconds,
            int chatter,
            String npcRoutes,
            String discoveries) {
        public Snapshot(
                String recovered,
                String verified,
                String read,
                String asked,
                String presented,
                boolean body,
                boolean solved,
                int held,
                int wrong,
                double x,
                double z,
                double yaw,
                double pitch,
                double seconds,
                int chatter,
                String npcRoutes) {
            this(
                    recovered,
                    verified,
                    read,
                    asked,
                    presented,
                    body,
                    solved,
                    held,
                    wrong,
                    x,
                    z,
                    yaw,
                    pitch,
                    seconds,
                    chatter,
                    npcRoutes,
                    HouseDiscovery.empty());
        }
    }

    public static void write(Path file, Properties p) throws IOException {
        Path absolute = file.toAbsolutePath();
        Files.createDirectories(absolute.getParent());
        Path tmp = Files.createTempFile(absolute.getParent(), "coc-", ".tmp");
        try {
            try (var out = Files.newOutputStream(tmp)) {
                p.store(out, "Crime of Circuit / local data");
            }
            try {
                Files.move(
                        tmp,
                        absolute,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public static void save(Path file, Snapshot s) throws IOException {
        Properties p = new Properties();
        p.setProperty("version", "1");
        p.setProperty("case", "willow-hall-01");
        String[] names = {
            "recovered",
            "verified",
            "read",
            "asked",
            "presented",
            "body",
            "solved",
            "held",
            "wrong",
            "x",
            "z",
            "yaw",
            "pitch",
            "seconds",
            "chatter",
            "npcRoutes",
            "discoveries"
        };
        Object[] values = {
            s.recovered,
            s.verified,
            s.read,
            s.asked,
            s.presented,
            s.body,
            s.solved,
            s.held,
            s.wrong,
            s.x,
            s.z,
            s.yaw,
            s.pitch,
            s.seconds,
            s.chatter,
            s.npcRoutes,
            s.discoveries
        };
        for (int i = 0; i < names.length; i++) p.setProperty(names[i], "" + values[i]);
        validate(p);
        write(file, p);
    }

    public static Snapshot load(Path file) throws IOException {
        if (Files.size(file) > 32000) throw new IOException("Save file too large");
        Properties p = new Properties();
        try (var in = Files.newInputStream(file)) {
            p.load(in);
        }
        return validate(p);
    }

    private static String bits(Properties p, String key, int n) {
        String s = p.getProperty(key, "");
        if (!s.matches("[01]{" + n + "}")) throw new IllegalArgumentException("Invalid " + key);
        return s;
    }

    private static boolean bool(Properties p, String key) {
        String s = p.getProperty(key, "");
        if (!s.equals("true") && !s.equals("false"))
            throw new IllegalArgumentException("Invalid " + key);
        return Boolean.parseBoolean(s);
    }

    private static double number(Properties p, String key, double min, double max) {
        double n = Double.parseDouble(p.getProperty(key));
        if (!Double.isFinite(n) || n < min || n > max)
            throw new IllegalArgumentException("Invalid " + key);
        return n;
    }

    private static int integer(Properties p, String key, int min, int max) {
        int n = Integer.parseInt(p.getProperty(key));
        if (n < min || n > max) throw new IllegalArgumentException("Invalid " + key);
        return n;
    }

    private static Snapshot validate(Properties p) throws IOException {
        try {
            if (!"1".equals(p.getProperty("version"))
                    || !"willow-hall-01".equals(p.getProperty("case")))
                throw new IllegalArgumentException("Unknown save version or case");
            String recovered = bits(p, "recovered", 6),
                    verified = bits(p, "verified", 6),
                    read = bits(p, "read", 6),
                    asked = bits(p, "asked", 9),
                    presented = bits(p, "presented", 18);
            for (int i = 0; i < 6; i++)
                if ((verified.charAt(i) == '1'
                                && (read.charAt(i) != '1' || recovered.charAt(i) != '1'))
                        || (read.charAt(i) == '1' && recovered.charAt(i) != '1'))
                    throw new IllegalArgumentException("Inconsistent evidence");
            for (int s = 0; s < 3; s++)
                for (int e = 0; e < 6; e++)
                    if (presented.charAt(s * 6 + e) == '1'
                            && (verified.charAt(e) != '1' || asked.charAt(s * 3) != '1'))
                        throw new IllegalArgumentException("Inconsistent interview");
            int held = integer(p, "held", -1, 5);
            if (held >= 0 && recovered.charAt(held) != '1')
                throw new IllegalArgumentException("Uncollected held item");
            boolean body = bool(p, "body"), solved = bool(p, "solved");
            if (solved && (!body || !verified.equals("111111") || !asked.equals("111111111")))
                throw new IllegalArgumentException("Incomplete solved case");
            String routes = p.getProperty("npcRoutes", "0.0,0.6,1.2");
            new NpcSystem().restore(routes);
            String discoveries = p.getProperty("discoveries", HouseDiscovery.empty());
            HouseDiscovery discovery = new HouseDiscovery();
            discovery.restore(discoveries);
            discovery.validateEvidence(verified);
            return new Snapshot(
                    recovered,
                    verified,
                    read,
                    asked,
                    presented,
                    body,
                    solved,
                    held,
                    integer(p, "wrong", 0, 1000000),
                    number(p, "x", .6, 54.4),
                    number(p, "z", .6, 12.4),
                    number(p, "yaw", -1e9, 1e9),
                    number(p, "pitch", -1.05, 1.05),
                    number(p, "seconds", 0, 1e9),
                    integer(p, "chatter", 0, 1000000),
                    routes,
                    discoveries);
        } catch (RuntimeException e) {
            throw new IOException("Invalid save: " + e.getMessage(), e);
        }
    }

    public static void selfTest(Path dir) throws Exception {
        Path file = dir.resolve("test-save.properties");
        Snapshot s =
                new Snapshot(
                        "100000",
                        "100000",
                        "100000",
                        "100000000",
                        "000000000000000000",
                        true,
                        false,
                        0,
                        2,
                        3.5,
                        10.5,
                        -1,
                        0,
                        24,
                        1,
                        "0.0,0.6,1.2");
        save(file, s);
        if (!s.equals(load(file))) throw new AssertionError("Save round trip");
        Properties bad = new Properties();
        bad.setProperty("version", "999");
        write(file, bad);
        try {
            load(file);
            throw new AssertionError("Corrupt save accepted");
        } catch (IOException expected) {
        }
        System.out.println("PASS: atomic save round trip and malformed/version guards");
    }
}
