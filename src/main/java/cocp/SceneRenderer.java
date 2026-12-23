package cocp;

import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import javax.imageio.ImageIO;

/**
 * CPU triangle renderer: real OBJ geometry, near clipping, perspective UVs, depth buffer,
 * directional/point lighting and fog. No GPU/native dependencies.
 */
public final class SceneRenderer {
    private record Vec(double x, double y, double z, double u, double v) {}

    private static final class Material {
        int color = 0x7e9296, rampIndex = -1;
        int[] texture;
        int[][] mips;
        int size;
        boolean emissive, preserveColor, unlit;
    }

    private record Face(int a, int b, int c, Material mat) {}

    private record Mesh(Vec[] points, Face[] faces, double radius) {}

    private record Triangle(
            Vec a,
            Vec b,
            Vec c,
            Material mat,
            double nx,
            double ny,
            double nz,
            double cx,
            double cy,
            double cz) {}

    private record Placed(
            Triangle[] triangles,
            double x,
            double y,
            double z,
            double radius,
            int evidence,
            int level) {
        Placed(Triangle[] triangles, double x, double y, double z, double radius, int evidence) {
            this(triangles, x, y, z, radius, evidence, 0);
        }
    }

    private record View(double x, double y, double z, double u, double v) {}

    private record Screen(double x, double y, double iz, double uz, double vz) {}

    private final Map<String, Mesh> models = new HashMap<>();
    private final Map<String, Material> materials = new HashMap<>();
    private final java.util.List<Placed> world = new ArrayList<>();
    private final java.util.List<double[]> solids = new ArrayList<>();
    private final Mesh[] heldMeshes = new Mesh[6];

    private final Path assetRoot;
    private BufferedImage image;
    private int[] pixels;
    private float[] depth;
    private boolean[] lettering;
    private int[] staticPixels;
    private float[] staticDepth;
    private boolean[] staticLettering;
    private String staticKey = "";
    private byte[] vignette, grain;
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    private int width, height;
    private double focal, cameraX, cameraY, cameraZ, yaw, pitch, cy, sy, cp, sp;
    private int trianglesDrawn;
    private static final String[] SUSPECT_MODELS = {"amina", "bilal", "martha"};
    private static final double[][] LIGHTS = {
        {4.5, 2.8, 5.5, .8}, {3.5, 2.9, 8, .35}, {10, 2.9, 2.5, .40}, {10.6, 1.55, 10.35, .45}
    };
    private final String[] evidenceModels = {
        "fingerprint", "wrench", "statement", "recorder", "receipt", "sealed-bag"
    };

    public SceneRenderer(Path assets) throws IOException {
        assetRoot = assets;
        ImageIO.setUseCache(false);
        loadMaterials(assets.resolve("materials.mtl"));
        materials.get("porcelainBlue").preserveColor = true;
        materials.get("porcelainBlue").unlit = true;
        for (String name :
                new String[] {
                    "amina",
                    "bilal",
                    "martha",
                    "victim",
                    "fingerprint",
                    "wrench",
                    "recorder",
                    "statement",
                    "receipt",
                    "sealed-bag",
                    "workbench",
                    "monitor",
                    "locker",
                    "stool",
                    "plant",
                    "gloved-hand",
                    "revolver",
                    "rosa",
                    "peter",
                    "tom",
                    "lucy",
                    "nina"
                }) models.put(name, load(assets.resolve("models").resolve(name + ".obj")));
        for (int i = 0; i < 6; i++) heldMeshes[i] = tilt(models.get(evidenceModels[i]), -.60);

        materials.get("concrete").color = Palette.CREAM;
        materials.get("brick").color = Palette.TEAL;
        materials.get("wood").color = Palette.BURGUNDY;
        materials.get("dark").color = Palette.INK;
        materials.get("steel").color = Palette.SHADOW;
        materials.get("skin").color = Palette.SKIN;
        materials.get("skinDark").color = Palette.UMBER;
        roomMaterial("walnut", 0x604336);
        roomMaterial("brass", 0xc1945e);
        roomMaterial("shelfGreen", 0x51645d);
        roomMaterial("porcelain", 0xeee4cc);
        roomMaterial("linen", 0xddd0ae);
        models.put("victim", restingPose(models.get("victim")));
        buildRoom();
        buildHouse();
        dressHall();
        periodInteriors();
        for (Material material : materials.values())
            material.rampIndex = Palette.material(material.color);
    }

    private void dressHall() {
        // Shallow decoration preserves the existing walkable floor and evidence positions.
        for (int x = 7; x < 14; x++)
            for (int z = 1; z < 12; z++)
                box(x + .5, .002, z + .5, .97, .008, .97, (x + z) % 2 == 0 ? "paper" : "steel", 1);
        box(8.1, .014, 6.5, 1.1, .012, 10.8, "wood", 1);
        for (double x : new double[] {7.56, 8.64}) box(x, .023, 6.5, .025, .006, 10.8, "badge", 1);
        for (double z : new double[] {.425, 12.565}) {
            for (double x = 7; x < 14; x += 1.2) {
                box(x, .65, z, .025, 1.25, .025, "wood", 1);
                box(x + .57, .14, z, 1.15, .035, .025, "wood", 1);
                box(x + .57, 1.26, z, 1.15, .045, .025, "wood", 1);
            }
        }
        // Plaster coffers and a picture rail give the high hall a readable ceiling.
        box(7.5, 3.46, 6.5, 14.65, .12, 12.25, "plaster", 1);
        for (double z = 1.55; z < 12.5; z += 2.6) box(7.5, 3.35, z, 14.65, .12, .11, "wood", 1);
        for (double x = 2; x < 14.5; x += 3.5) box(x, 3.37, 6.5, .10, .10, 12.25, "wood", 1);
        for (double z : new double[] {.44, 12.55}) {
            box(7.5, 3.20, z, 14.65, .14, .09, "wood", 1);
            box(7.5, 3.10, z, 14.65, .025, .11, "badge", 1);
        }
        familyPicture("Daniel Ward", 7.2, .46, 0);
        familyPicture("Martha Ward", 12.7, .46, 0);
        familyPicture("Daniel Ward", 1.9, 5.23, 0);
        for (double x : new double[] {3.1, 6.7, 10.6, 13.7}) {
            box(x, 2.17, .46, .15, .42, .06, "wood", 1);
            box(x, 2.14, .57, .044, .045, .20, "badge", 1);
            box(x, 2.29, .65, .036, .28, .036, "badge", 1);
            box(x, 2.49, .65, .20, .22, .17, "chalk", 1);
            box(x, 2.38, .65, .22, .026, .18, "badge", 1);
        }
    }

    private void periodInteriors() {
        // The largest uninterrupted view from the entrance is the study partition.
        // An oak dado follows the two actual wall segments and stops at the doorway.
        for (double[] segment : new double[][] {{.44, 4.38}, {5.62, 6.47}}) {
            double span = segment[1] - segment[0], cx = (segment[0] + segment[1]) / 2;
            box(cx, .51, 5.214, span, 1.02, .022, "wood", 1);
            box(cx, 1.045, 5.24, span + .015, .070, .06, "jacketAmber", 1);
            box(cx, .12, 5.24, span, .115, .06, "dark", 1);
            for (double px = segment[0] + .14; px < segment[1] - .12; px += .76) {
                box(px, .56, 5.245, .042, .83, .04, "jacketAmber", 1);
            }
        }
        for (double z : new double[] {3.5, 10.65}) {
            // Existing wall x=14.8 has a doorway between 7.1 and 8.7.
            // These two inset prints sit on either side, face the room and stay off the floor.
            boolean river = z < 7;
            box(14.665, 1.91, z, .07, 1.53, 2.85, "wood", 1);
            box(14.618, 1.91, z, .021, 1.45, 2.76, "badge", 1);
            mountPrint(estateView(river), 14.601, 1.91, z, 2.69, 1.38, -Math.PI / 2, false);
        }
        // A pendulum clock, hung well away from the cane marks and the study door.
        box(3.48, 1.76, 5.253, .53, 1.27, .08, "wood", 1);
        box(3.48, 2.41, 5.25, .62, .09, .10, "jacketAmber", 1);
        box(3.48, 1.11, 5.25, .61, .08, .10, "jacketAmber", 1);
        mountPrint(clockFace(), 3.48, 1.76, 5.309, .48, 1.21, 0, false);
        // A small framed print above Daniel's reading desk.
        box(3.65, 2.26, .431, 1.77, 1.08, .045, "wood", 1);
        mountPrint(estateView(true), 3.65, 2.26, .464, 1.66, .975, 0, false);
        mountArt(rug(), 3.5, .016, 2.8, 4.55, 3.50, 0, false, true);
    }

    private static Graphics2D printStudio(BufferedImage image, int designWidth, int designHeight) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(512.0 / designWidth, 512.0 / designHeight);
        return g;
    }

    private static void printShape(Graphics2D g, int rgb, int... points) {
        Polygon shape = new Polygon();
        for (int i = 0; i < points.length; i += 2) shape.addPoint(points[i], points[i + 1]);
        g.setColor(new Color(rgb));
        g.fill(shape);
    }

    private static BufferedImage estateView(boolean river) {
        BufferedImage image = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = printStudio(image, 512, 264);
        int paper = 0xe6d6af,
                sky = river ? 0xc4cfbd : 0xd8b99a,
                stone = 0x697d78,
                ink = 0x283c3e,
                umber = 0x946d55;
        g.setColor(new Color(paper));
        g.fillRect(0, 0, 512, 264);
        g.setClip(12, 12, 488, 240);
        g.setColor(new Color(sky));
        g.fillRect(12, 12, 488, 240);
        g.setColor(new Color(paper));
        g.fillOval(river ? 353 : 129, 28, 53, 53);
        printShape(
                g, 0x91a49c, 0, 154, 57, 104, 98, 114, 150, 83, 217, 112, 287, 65, 395, 113, 465,
                82, 512, 99, 512, 222, 0, 222);
        printShape(
                g, stone, 0, 140, 90, 118, 142, 133, 211, 105, 286, 120, 334, 101, 459, 140, 512,
                103, 512, 193, 0, 193);
        if (river) {
            printShape(
                    g, 0xb6bbaa, 0, 171, 137, 147, 246, 151, 356, 141, 512, 171, 512, 263, 0, 263);
            printShape(g, ink, 0, 203, 56, 180, 111, 177, 147, 185, 88, 199, 0, 237);
            // The arches are cut into a single bank of stone.
            java.awt.geom.Area bridge =
                    new java.awt.geom.Area(new java.awt.Rectangle(148, 124, 205, 32));
            for (int i = 0; i < 5; i++)
                bridge.subtract(
                        new java.awt.geom.Area(
                                new java.awt.geom.Ellipse2D.Double(156 + i * 39, 137, 29, 43)));
            g.setColor(new Color(umber));
            g.fill(bridge);
            g.setColor(new Color(ink));
            g.fillRect(144, 122, 215, 4);
            for (int i = 0; i < 20; i++) {
                int x = (i * 73) % 465, y = 176 + (i * 19) % 64;
                g.setColor(new Color(i % 3 == 0 ? stone : paper));
                g.fillRect(x, y, 19 + i % 26, 2);
            }
            printShape(g, ink, 327, 192, 371, 192, 359, 198, 338, 198);
            printShape(g, paper, 351, 163, 351, 188, 335, 188);
            g.setColor(new Color(ink));
            g.fillRect(351, 160, 2, 32);
        } else {
            printShape(
                    g, 0xb89a72, 0, 202, 129, 143, 278, 153, 364, 126, 512, 151, 512, 264, 0, 264);
            printShape(
                    g, paper, 126, 264, 170, 219, 220, 195, 241, 169, 256, 159, 248, 176, 236, 199,
                    197, 223, 179, 264);
            for (int i = 0; i < 4; i++) {
                int x = 272 + i * 24, y = 132 - i % 2 * 8;
                g.setColor(new Color(paper));
                g.fillRect(x, y, 23, 17);
                printShape(g, umber, x - 5, y, x + 10, y - 11, x + 27, y);
                g.setColor(new Color(ink));
                g.fillRect(x + 7, y + 8, 4, 9);
            }
        }
        int root = river ? 35 : 447;
        printShape(
                g, ink, root - 11, 245, root - 2, 128, root - 24, 81, root - 53, 58, root - 86, 41,
                root - 56, 46, root - 14, 71, root - 1, 90, root + 15, 66, root + 39, 42, root + 73,
                29, root + 44, 47, root + 19, 78, root + 6, 107, root + 10, 147, root + 11, 245);
        for (int i = 0; i < 26; i++) {
            int x = root - 72 + (i * 43) % 144;
            int y = 36 + (i * 37) % 47;
            g.setColor(new Color(i % 4 == 0 ? stone : ink));
            g.fillOval(x - 19, y - 10, 39, 20);
        }
        g.setClip(null);
        g.setColor(new Color(ink));
        g.drawRect(12, 12, 488, 240);
        g.dispose();
        return image;
    }

    private static BufferedImage clockFace() {
        BufferedImage image = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = printStudio(image, 160, 400);
        g.setColor(new Color(0x473b38));
        g.fillRect(0, 0, 160, 400);
        g.setColor(new Color(0x776355));
        g.fillRoundRect(22, 11, 116, 371, 14, 14);
        g.setColor(new Color(0x283b3e));
        g.fillRoundRect(36, 146, 88, 222, 24, 24);
        g.setColor(new Color(0xcab782));
        g.fillRect(77, 155, 5, 149);
        g.fillOval(56, 282, 48, 48);
        g.setColor(new Color(0x574836));
        g.drawOval(61, 287, 38, 38);
        g.setColor(new Color(0xdaceaa));
        g.fillOval(12, 13, 136, 136);
        g.setColor(new Color(0x343d3b));
        g.setStroke(new BasicStroke(2));
        for (int hour = 0; hour < 12; hour++) {
            double a = hour * Math.PI / 6;
            int sx = (int) (80 + 51 * Math.sin(a)), sy = (int) (81 - 51 * Math.cos(a));
            g.drawLine(sx, sy, (int) (80 + 60 * Math.sin(a)), (int) (81 - 60 * Math.cos(a)));
        }
        g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(80, 81, 46, 54);
        g.drawLine(80, 81, 37, 107);
        g.fillOval(74, 75, 12, 12);
        g.dispose();
        return image;
    }

    private static BufferedImage rug() {
        BufferedImage image = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = printStudio(image, 512, 398);
        int claret = 0x663e43, black = 0x38484a, red = 0x8d5350, biscuit = 0xc8a77e;
        g.setColor(new Color(black));
        g.fillRect(0, 0, 512, 398);
        g.setColor(new Color(claret));
        g.fillRect(13, 13, 486, 372);
        g.setColor(new Color(red));
        g.fillRect(35, 35, 442, 328);
        for (int i = 0; i < 13; i++) {
            int x = 28 + i * 38;
            for (int y : new int[] {22, 376})
                printShape(g, biscuit, x - 10, y, x, y - 5, x + 10, y, x, y + 5);
        }
        for (int i = 0; i < 8; i++) {
            int y = 61 + i * 39;
            for (int x : new int[] {20, 492})
                printShape(g, biscuit, x - 5, y, x, y - 11, x + 5, y, x, y + 11);
        }
        for (int x : new int[] {65, 447})
            for (int y : new int[] {66, 332})
                printShape(g, black, x - 22, y, x, y - 22, x + 22, y, x, y + 22);
        printShape(
                g, black, 104, 199, 165, 157, 191, 156, 256, 82, 319, 156, 347, 157, 408, 199, 347,
                239, 321, 240, 256, 316, 191, 241, 165, 241);
        printShape(
                g, biscuit, 153, 199, 204, 172, 256, 112, 307, 172, 359, 199, 307, 227, 256, 286,
                204, 227);
        printShape(
                g, claret, 171, 199, 217, 178, 256, 130, 296, 178, 341, 199, 296, 220, 256, 268,
                217, 220);
        g.dispose();
        return image;
    }

    private void familyPicture(String name, double x, double z, double turn) {
        double w = .86, h = 1.07;
        box(x, 2.10, z, w + .13, h + .13, .07, "wood", 1);
        box(x, 2.10, z + .044, w + .07, h + .07, .028, "badge", 1);
        BufferedImage art = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = art.createGraphics();
        g.drawImage(InkPortraits.familyPortrait(name, 416, 512), 0, 0, 512, 512, null);
        g.dispose();
        mountPrint(art, x, 2.10, z + .064, w, h, turn, false);
    }

    private static int channel(double v) {
        return Math.max(0, Math.min(255, (int) (v * 255)));
    }

    private void loadMaterials(Path path) throws IOException {
        Material current = null;
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            String[] a = line.strip().split("\\s+");
            if (a.length < 2) continue;
            if (a[0].equals("newmtl")) {
                current = new Material();
                materials.put(a[1], current);
                current.emissive = a[1].equals("screen") || a[1].equals("teal");
            } else if (a[0].equals("Kd") && current != null)
                current.color =
                        (channel(Double.parseDouble(a[1])) << 16)
                                | (channel(Double.parseDouble(a[2])) << 8)
                                | channel(Double.parseDouble(a[3]));
            else if (a[0].equals("map_Kd") && current != null) {
                BufferedImage texture = ImageIO.read(assetRoot.resolve(a[1]).toFile());
                if (texture == null
                        || texture.getWidth() != texture.getHeight()
                        || Integer.bitCount(texture.getWidth()) != 1)
                    throw new IOException("Texture must be square and power of two: " + a[1]);
                current.size = texture.getWidth();
                current.texture =
                        texture.getRGB(0, 0, current.size, current.size, null, 0, current.size);
                current.mips = new int[Integer.numberOfTrailingZeros(current.size) + 1][];
                current.mips[0] = current.texture;
                for (int level = 1; level < current.mips.length; level++) {
                    int previous = current.size >> (level - 1), size = previous / 2;
                    int[] source = current.mips[level - 1], dest = new int[size * size];
                    for (int y = 0; y < size; y++)
                        for (int x = 0; x < size; x++) {
                            int p = source[y * 2 * previous + x * 2],
                                    q = source[y * 2 * previous + x * 2 + 1],
                                    r = source[(y * 2 + 1) * previous + x * 2],
                                    s = source[(y * 2 + 1) * previous + x * 2 + 1];
                            int red =
                                    (((p >> 16) & 255)
                                                    + ((q >> 16) & 255)
                                                    + ((r >> 16) & 255)
                                                    + ((s >> 16) & 255))
                                            / 4;
                            int green =
                                    (((p >> 8) & 255)
                                                    + ((q >> 8) & 255)
                                                    + ((r >> 8) & 255)
                                                    + ((s >> 8) & 255))
                                            / 4;
                            int blue = ((p & 255) + (q & 255) + (r & 255) + (s & 255)) / 4;
                            dest[y * size + x] = (red << 16) | (green << 8) | blue;
                        }
                    current.mips[level] = dest;
                }
            }
        }
    }

    private Mesh load(Path path) throws IOException {
        ArrayList<double[]> positions = new ArrayList<>(), uvs = new ArrayList<>();
        ArrayList<Vec> points = new ArrayList<>();
        ArrayList<Face> faces = new ArrayList<>();
        Material material = materials.get("steel");
        double radius = 0;
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            String[] p = line.strip().split("\\s+");
            if (p.length < 2 || p[0].startsWith("#")) continue;
            switch (p[0]) {
                case "v" -> {
                    double x = Double.parseDouble(p[1]),
                            y = Double.parseDouble(p[2]),
                            z = Double.parseDouble(p[3]);
                    if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))
                        throw new IOException("Invalid vertex in " + path);
                    positions.add(new double[] {x, y, z});
                    radius = Math.max(radius, Math.sqrt(x * x + y * y + z * z));
                }
                case "vt" ->
                        uvs.add(new double[] {Double.parseDouble(p[1]), Double.parseDouble(p[2])});
                case "usemtl" -> {
                    material = materials.get(p[1]);
                    if (material == null) throw new IOException("Unknown material " + p[1]);
                }
                case "f" -> {
                    int start = points.size();
                    for (int i = 1; i < p.length; i++) {
                        String[] indices = p[i].split("/");
                        int index = Integer.parseInt(indices[0]);
                        index = index > 0 ? index - 1 : positions.size() + index;
                        double[] v = positions.get(index), uv = {0, 0};
                        if (indices.length > 1 && !indices[1].isEmpty()) {
                            int t = Integer.parseInt(indices[1]);
                            uv = uvs.get(t > 0 ? t - 1 : uvs.size() + t);
                        }
                        points.add(new Vec(v[0], v[1], v[2], uv[0], uv[1]));
                    }
                    for (int i = 1; i < p.length - 2; i++)
                        faces.add(new Face(start, start + i, start + i + 1, material));
                }
                default -> {} // Normals are derived from face winding; no external importer.
            }
        }
        if (faces.isEmpty()) throw new IOException("Empty model: " + path);
        return new Mesh(points.toArray(Vec[]::new), faces.toArray(Face[]::new), radius);
    }

    private Vec transform(Vec p, double x, double y, double z, double scale, double turn) {
        double c = Math.cos(turn), s = Math.sin(turn);

        return new Vec(
                x + (p.x * c + p.z * s) * scale,
                y + p.y * scale,
                z + (-p.x * s + p.z * c) * scale,
                p.u,
                p.v);
    }

    private Mesh tilt(Mesh source, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        Vec[] points = new Vec[source.points.length];
        for (int i = 0; i < points.length; i++) {
            Vec p = source.points[i];
            points[i] = new Vec(p.x, p.y * c - p.z * s, p.y * s + p.z * c, p.u, p.v);
        }
        return new Mesh(points, source.faces, source.radius);
    }

    private Placed place(
            Mesh m, double x, double y, double z, double scale, double turn, int evidence) {
        Triangle[] out = new Triangle[m.faces.length];
        int i = 0;
        for (Face f : m.faces) {
            Vec a = transform(m.points[f.a], x, y, z, scale, turn),
                    b = transform(m.points[f.b], x, y, z, scale, turn),
                    c = transform(m.points[f.c], x, y, z, scale, turn);
            double ux = b.x - a.x,
                    uy = b.y - a.y,
                    uz = b.z - a.z,
                    vx = c.x - a.x,
                    vy = c.y - a.y,
                    vz = c.z - a.z;
            double nx = uy * vz - uz * vy,
                    ny = uz * vx - ux * vz,
                    nz = ux * vy - uy * vx,
                    len = Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-10) len = 1;
            out[i++] =
                    new Triangle(
                            a,
                            b,
                            c,
                            f.mat,
                            nx / len,
                            ny / len,
                            nz / len,
                            (a.x + b.x + c.x) / 3,
                            (a.y + b.y + c.y) / 3,
                            (a.z + b.z + c.z) / 3);
        }
        return new Placed(
                out,
                HouseLayout.worldX(x),
                y,
                HouseLayout.worldZ(x, z),
                m.radius * scale,
                evidence,
                HouseLayout.floor(x));
    }

    private void model(
            String name, double x, double y, double z, double scale, double turn, int evidence) {
        world.add(place(models.get(name), x, y, z, scale, turn, evidence));
    }

    private Mesh boxMesh(double w, double h, double d, String material, double repeat) {
        double x = w / 2, y = h / 2, z = d / 2;
        ArrayList<Vec> p = new ArrayList<>();
        ArrayList<Face> f = new ArrayList<>();
        double[][][] quads = {
            {{-x, -y, z}, {x, -y, z}, {x, y, z}, {-x, y, z}},
            {{x, -y, -z}, {-x, -y, -z}, {-x, y, -z}, {x, y, -z}},
            {{-x, -y, -z}, {-x, -y, z}, {-x, y, z}, {-x, y, -z}},
            {{x, -y, z}, {x, -y, -z}, {x, y, -z}, {x, y, z}},
            {{-x, y, z}, {x, y, z}, {x, y, -z}, {-x, y, -z}},
            {{-x, -y, -z}, {x, -y, -z}, {x, -y, z}, {-x, -y, z}}
        };
        for (double[][] quad : quads) {
            int s = p.size();
            for (int i = 0; i < 4; i++)
                p.add(
                        new Vec(
                                quad[i][0],
                                quad[i][1],
                                quad[i][2],
                                (i == 1 || i == 2 ? 1 : 0) * repeat,
                                (i >= 2 ? 1 : 0) * repeat));
            f.add(new Face(s, s + 1, s + 2, materials.get(material)));
            f.add(new Face(s, s + 2, s + 3, materials.get(material)));
        }
        return new Mesh(
                p.toArray(Vec[]::new),
                f.toArray(Face[]::new),
                Math.sqrt(w * w + h * h + d * d) / 2);
    }

    private void box(
            double x, double y, double z, double w, double h, double d, String mat, double repeat) {
        world.add(place(boxMesh(w, h, d, mat, repeat), x, y, z, 1, 0, -1));
    }

    /** Physical sans-serif signs share the room's perspective and depth buffer. */
    private void sign(
            String title,
            String subtitle,
            double x,
            double y,
            double z,
            double w,
            double h,
            double turn) {

        BufferedImage art = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = art.createGraphics();
        // Lay type out in the plaque's actual aspect ratio. The square texture
        // is only storage: its mapping must not stretch the font on the mesh.
        double layoutHeight = 512 * h / w;
        g.scale(1, 512 / layoutHeight);
        g.setColor(new Color(232, 233, 221));
        g.fillRect(0, 0, 512, (int) Math.ceil(layoutHeight));
        g.setColor(new Color(16, 18, 20));
        g.setStroke(new BasicStroke(2));
        g.draw(new java.awt.geom.Rectangle2D.Double(6, 6, 500, layoutHeight - 12));
        boolean arrow = title.stripTrailing().endsWith(">");
        if (arrow) title = title.substring(0, title.lastIndexOf('>')).strip();
        int available = arrow ? 392 : 464;
        int size = (int) Math.min(160, layoutHeight * (subtitle.isEmpty() ? .57 : .35));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
        while (size > 8 && g.getFontMetrics().stringWidth(title) > available)
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, --size));
        g.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        float baseline =
                subtitle.isEmpty()
                        ? (float)
                                (layoutHeight / 2
                                        + (g.getFontMetrics().getAscent()
                                                        - g.getFontMetrics().getDescent())
                                                / 2.0)
                        : (float) (layoutHeight * .47);
        g.drawString(title, 24 + (available - g.getFontMetrics().stringWidth(title)) / 2, baseline);
        if (arrow) {
            float ay = baseline - size * .35f;
            g.setStroke(new BasicStroke(5, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
            g.draw(new java.awt.geom.Line2D.Float(443, ay, 480, ay));
            g.draw(new java.awt.geom.Line2D.Float(466, ay - 13, 480, ay));
            g.draw(new java.awt.geom.Line2D.Float(466, ay + 13, 480, ay));
        }
        int subSize = (int) Math.min(28, layoutHeight * .21);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, subSize));
        while (subSize > 8 && g.getFontMetrics().stringWidth(subtitle) > 464)
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, --subSize));
        g.drawString(
                subtitle,
                (512 - g.getFontMetrics().stringWidth(subtitle)) / 2,
                (float) (layoutHeight * .79));
        g.dispose();
        mountPrint(art, x, y, z, w, h, turn, true);
    }

    private void mountPrint(
            BufferedImage art,
            double x,
            double y,
            double z,
            double w,
            double h,
            double turn,
            boolean sign) {
        mountArt(art, x, y, z, w, h, turn, sign, false);
    }

    private void mountArt(
            BufferedImage art,
            double x,
            double y,
            double z,
            double w,
            double h,
            double turn,
            boolean sign,
            boolean floor) {
        Material mat = new Material();
        mat.size = 512;
        mat.texture = art.getRGB(0, 0, 512, 512, null, 0, 512);
        mat.emissive = sign;
        mat.preserveColor = !sign;
        mat.mips = new int[10][];
        mat.mips[0] = mat.texture;
        for (int level = 1; level < 10; level++) {
            int size2 = 512 >> level, prior = size2 * 2;
            int[] src = mat.mips[level - 1], dest = new int[size2 * size2];
            for (int yy = 0; yy < size2; yy++)
                for (int xx = 0; xx < size2; xx++) {
                    int p = src[yy * 2 * prior + xx * 2],
                            q = src[yy * 2 * prior + xx * 2 + 1],
                            r = src[(yy * 2 + 1) * prior + xx * 2],
                            s = src[(yy * 2 + 1) * prior + xx * 2 + 1];
                    int red =
                            (((p >> 16) & 255)
                                            + ((q >> 16) & 255)
                                            + ((r >> 16) & 255)
                                            + ((s >> 16) & 255))
                                    / 4;
                    int green =
                            (((p >> 8) & 255)
                                            + ((q >> 8) & 255)
                                            + ((r >> 8) & 255)
                                            + ((s >> 8) & 255))
                                    / 4;
                    int blue = ((p & 255) + (q & 255) + (r & 255) + (s & 255)) / 4;
                    dest[yy * size2 + xx] = (red << 16) | (green << 8) | blue;
                }
            mat.mips[level] = dest;
        }
        Vec[] points =
                floor
                        ? new Vec[] {
                            new Vec(-w / 2, 0, h / 2, 0, 1),
                            new Vec(w / 2, 0, h / 2, 1, 1),
                            new Vec(w / 2, 0, -h / 2, 1, 0),
                            new Vec(-w / 2, 0, -h / 2, 0, 0)
                        }
                        : new Vec[] {
                            new Vec(-w / 2, -h / 2, 0, 0, 1),
                            new Vec(w / 2, -h / 2, 0, 1, 1),
                            new Vec(w / 2, h / 2, 0, 1, 0),
                            new Vec(-w / 2, h / 2, 0, 0, 0)
                        };
        world.add(
                place(
                        new Mesh(
                                points,
                                new Face[] {new Face(0, 1, 2, mat), new Face(0, 2, 3, mat)},
                                Math.hypot(w, h) / 2),
                        x,
                        y,
                        z,
                        1,
                        turn,
                        -1));
    }

    private void cabinet(double x, double z, double w, double h, double d) {
        box(x, h / 2, z, w, h, d, "dark", 1);
        box(x, h - .05, z, w + .06, .10, d + .06, "wood", 1);
        for (int row = 0; row < 3; row++) {
            box(x, .20 + row * (h - .2) / 3, z + d / 2 + .012, w - .07, .022, .025, "steel", 1);
            box(x, .29 + row * (h - .2) / 3, z + d / 2 + .04, .22, .025, .035, "chalk", 1);
        }
        solids.add(new double[] {x, z, w / 2, d / 2});
    }

    private void files(double x, double y, double z, int count) {
        for (int n = 0; n < count; n++) {
            box(
                    x + (n % 2) * .03,
                    y + n * .045,
                    z,
                    .33,
                    .04,
                    .25,
                    n % 2 == 0 ? "paper" : "jacketAmber",
                    1);
            box(x + .10, y + n * .045 + .023, z + .125, .09, .005, .015, "chalk", 1);
        }
    }

    private void floorBay(double x, double z, double w, double d) {
        box(x, .006, z, w, .012, d, "dark", 1);
        for (double side : new double[] {-1, 1}) {
            box(x + side * w / 2, .016, z, .035, .012, d, "chalk", 1);
            box(x, .016, z + side * d / 2, w, .012, .035, "chalk", 1);
        }
    }

    public static String areaName(double x, double z) {
        if (x >= 29.8 && x <= 40.4) return "Portrait passage";
        int room = HouseLayout.room(x, z);
        return room < 0 ? "Willow Hall" : HouseLayout.ROOMS[room].name();
    }

    private void flatRing(double x, double z, double rx, double rz, String mat) {
        ArrayList<Vec> p = new ArrayList<>();
        ArrayList<Face> f = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI * 2 / 40, b = (i + 1) * Math.PI * 2 / 40;
            int n = p.size();
            p.add(new Vec(x + Math.cos(a) * rx, .014, z + Math.sin(a) * rz, 0, 0));
            p.add(new Vec(x + Math.cos(b) * rx, .014, z + Math.sin(b) * rz, 1, 0));
            p.add(
                    new Vec(
                            x + Math.cos(b) * (rx - .025),
                            .014,
                            z + Math.sin(b) * (rz - .025),
                            1,
                            1));
            p.add(
                    new Vec(
                            x + Math.cos(a) * (rx - .025),
                            .014,
                            z + Math.sin(a) * (rz - .025),
                            0,
                            1));
            f.add(new Face(n, n + 2, n + 1, materials.get(mat)));
            f.add(new Face(n, n + 3, n + 2, materials.get(mat)));
        }
        Placed ring =
                place(
                        new Mesh(p.toArray(Vec[]::new), f.toArray(Face[]::new), 0),
                        0,
                        0,
                        0,
                        1,
                        0,
                        -1);
        world.add(new Placed(ring.triangles, x, .014, z, rx + rz, -1));
    }

    private void buildRoom() {
        Material plaster = new Material();
        plaster.color = Palette.CREAM;
        materials.put("plaster", plaster);
        for (int z = 0; z < 13; z++)
            for (int x = 0; x < 15; x++) box(x + .5, -.065, z + .5, 1, .12, 1, "wood", 1);
        box(7.5, 1.7, .2, 15, 3.4, .4, "plaster", 1);
        box(7.5, 1.7, 12.8, 15, 3.4, .4, "plaster", 1);
        wallX(14.8, 0, 7.1);
        wallX(14.8, 8.7, 13);
        box(14.8, 2.98, 7.9, .4, .84, 1.6, "plaster", 1);
        // One curtained study window, one corridor window looking over the grounds.
        double cursor = 0;
        for (double[] opening : new double[][] {{2.35, 4.05}, {8.1, 11.1}}) {
            box(.2, 1.7, (cursor + opening[0]) / 2, .4, 3.4, opening[0] - cursor, "plaster", 1);
            double middle = (opening[0] + opening[1]) / 2, span = opening[1] - opening[0];
            box(.2, .745, middle, .4, 1.49, span, "wood", 1);
            box(.2, 3.085, middle, .4, .63, span, "plaster", 1);
            box(.43, 1.47, middle, .18, .08, span + .12, "wood", 1);
            box(.43, 2.8, middle, .09, .06, span + .12, "wood", 1);
            box(.43, 2.13, middle, .04, .025, span, "wood", 1);
            for (double zz : new double[] {opening[0], middle, opening[1]})
                box(.43, 2.13, zz, .05, 1.35, .035, "wood", 1);
            cursor = opening[1];
        }
        box(.2, 1.7, (cursor + 13) / 2, .4, 3.4, 13 - cursor, "plaster", 1);
        buildExterior();
        // Drawn curtains conceal the study glass; its latch is recorded in the scene file.
        for (int n = 0; n < 18; n++)
            box(.49 + (n % 2) * .025, 2.12, 2.36 + n * .095, .045, 1.37, .103, "coatNavy", 1);
        box(.50, 2.83, 3.2, .1, .09, 1.94, "wood", 1);
        // Study's east wall and single south door, ajar toward the hall.
        box(6.6, 1.7, 2.8, .2, 3.4, 4.8, "plaster", 1);
        box(2.4, 1.7, 5.1, 4, 3.4, .2, "plaster", 1);
        box(6.15, 1.7, 5.1, 1.1, 3.4, .2, "plaster", 1);
        box(5, 2.95, 5.1, 1.2, .9, .2, "plaster", 1);
        box(4.42, 1.23, 5.1, .07, 2.46, .24, "wood", 1);
        box(5.58, 1.23, 5.1, .07, 2.46, .24, "wood", 1);
        box(4.49, 1.18, 5.48, .065, 2.36, .8, "wood", 1); // visible edge of the ajar oak door
        for (double xx : new double[] {.45, 6.47}) box(xx, .50, 2.7, .045, 1, 4.5, "wood", 1);
        // Persian rug and walnut desk, green blotter, coffee stain and uncapped pen.
        box(3.5, .006, 2.8, 4.9, .016, 3.8, "jacketAmber", 1);
        floorBay(3.5, 2.8, 4.7, 3.6);
        model("workbench", 3.8, 0, 2.6, 1.15, 0, -1);
        solids.add(new double[] {3.8, 2.6, 1, .5});
        mountArt(deskBlotter(), 3.84, 1.032, 2.59, 1.43, .69, 0, false, true);
        box(4.43, 1.045, 2.46, .014, .014, .24, "boots", 1);
        turned(
                3.10,
                1.014,
                2.35,
                new double[][] {
                    {0, .12},
                    {.025, .15},
                    {.045, .12},
                    {.065, .07},
                    {.11, .034},
                    {.15, .049},
                    {.18, .026},
                    {.40, .018},
                    {.43, .056}
                },
                1,
                1,
                18,
                "brass");
        turned(
                3.10,
                1.434,
                2.35,
                new double[][] {
                    {0, .105}, {.02, .144}, {.075, .13}, {.245, .073}, {.26, .075}, {.26, .018}
                },
                1.40,
                1.03,
                12,
                "linen");
        turned(
                3.10,
                1.694,
                2.35,
                new double[][] {{0, .03}, {.014, .035}, {.045, .005}},
                1,
                1,
                10,
                "brass");
        // Blue-rimmed saucer stays upright; the absent cup is the clue.
        flatDish(4.12, 1.045, 2.76, .16, "paper");
        flatDish(4.12, 1.054, 2.76, .135, "porcelainBlue");
        flatDish(4.12, 1.059, 2.76, .12, "paper");
        model("victim", WillowCase.BODY_X, 0, WillowCase.BODY_Z, 1, 0, -1);
        box(3.8, .43, 3.43, .64, .12, .61, "dark", 1);
        box(3.8, .91, 3.15, .66, 1.03, .12, "dark", 1);
        for (double xx : new double[] {3.54, 4.06})
            for (double zz : new double[] {3.2, 3.65}) box(xx, .21, zz, .055, .42, .055, "wood", 1);
        solids.add(new double[] {3.8, 3.45, .38, .4});
        // Folded grey collar conceals the lethal wound until the report is read.
        box(3.8, 1.08, 3.57, .36, .13, .13, "coatNavy", 1);
        shelf(.72, 2.5, false);
        shelf(6.24, 2.5, true);
        // Dickens on the third east shelf, with one dark bullet impact.
        box(6.055, 1.51, 2.02, .018, .24, .17, "jacketAmber", 1);
        box(6.04, 1.53, 2.02, .015, .027, .027, "boots", 1);
        Material blood = new Material();
        blood.color = 0x4c1418;
        blood.preserveColor = true;
        materials.put("blood", blood);
        lapelStain();
        bloodPatch(3.4, 3.3, .24, .18, 17);
        bloodPatch(4.08, 3.27, .18, .12, 29);
        for (int i = 0; i < 9; i++)
            box(3.1 + i * .045, 1.037, 2.4 + i * .025, .023, .009, .017, "blood", 1);
        // Round cane-tip marks lead from INSIDE the study toward the landing.
        for (int i = 0; i < 13; i++)
            bloodPatch(4.65 + i * .035, 4.15 + i * .28, .018, .018, 70 + i);
        // The revolver remains a red herring on the rug, not a collectible weapon.
        model("revolver", 4.45, .025, 3.5, 1, .2, -1);
        tableEvidence(0, 2, 1.4);
        tableEvidence(2, 9.3, 2.5);
        tableEvidence(3, 10, 5.2);
        tableEvidence(4, 10, 10.4);
        tableEvidence(5, 3, 9);
        model(evidenceModels[1], 3.8, 1.025, 2.6, 1.1, .2, 1);
        sign("DANIEL WARD", "Study / scene secured", 4.9, 2.65, 5.23, 1.6, .38, 0);
        sign("WILLOW HALL", "East wing / Inspector Grant", 8.8, 2.5, .425, 3, .65, 0);
        sign("CASE RECORDS", "Statements and timeline", 10.4, 2.5, 12.565, 3, .6, Math.PI);
        for (int i = 0; i < 3; i++) model("stool", 12.4, 0, 3.8 + i * 3, 1, 0, -1);
        model("plant", 1.1, 0, 11.5, 1.3, 0, -1);
        model("plant", 13.5, 0, 1.5, 1.4, 0, -1);
        cabinet(1.2, 9, .8, 1.3, .5);
        files(1.2, 1.36, 9, 3);
        box(5.3, .10, 7.5, 2, .15, 1.1, "wood", 1);
        box(5.3, .24, 8.15, 2, .15, .5, "wood", 1);
        sign("LANDING", "9:46 / one shot", 5.4, 2.2, 12.55, 1.8, .4, Math.PI);
    }

    private final boolean[] access = new boolean[6];

    public void access(boolean[] verified) {
        System.arraycopy(verified, 0, access, 0, 6);
    }

    private void wallX(double x, double start, double end) {
        box(x, 1.7, (start + end) / 2, .2, 3.4, end - start, "plaster", 1);
    }

    private void doorWall(double x) {
        wallX(x, 0, 2);
        wallX(x, 3.2, 6);
        wallX(x, 7.2, 10);
        wallX(x, 11.2, 13);
        for (double z : new double[] {2.6, 6.6, 10.6}) {
            box(x, 2.98, z, .2, .84, 1.2, "plaster", 1);
            for (double edge : new double[] {z - .6, z + .6})
                box(x, 1.25, edge, .25, 2.5, .055, "wood", 1);
        }
    }

    private void sealedDoor(double x, int evidence) {
        world.add(place(boxMesh(.09, 2.45, 1.15, "wood", 1), x, 1.225, 10.6, 1, 0, 100 + evidence));
    }

    private void buildHouse() {
        for (int x = 15; x < 30; x++)
            for (int z = 0; z < 13; z++) box(x + .5, -.065, z + .5, 1, .12, 1, "wood", 1);
        for (int x = 40; x < 55; x++)
            for (int z = 0; z < 13; z++) box(x + .5, -.065, z + .5, 1, .12, 1, "wood", 1);
        for (double[] area : new double[][] {{15, 30}, {40, 55}}) {
            double center = (area[0] + area[1]) / 2;
            for (double z : new double[] {.2, 12.8}) box(center, 1.7, z, 15, 3.4, .4, "plaster", 1);
            if (area[0] == 15) {
                wallX(29.8, 0, 6);
                wallX(29.8, 7.4, 13);
                box(29.8, 2.98, 6.7, .2, .84, 1.4, "plaster", 1);
            } else box(area[1] - .2, 1.7, 6.5, .4, 3.4, 13, "plaster", 1);
        }
        wallX(40.2, 0, 6);
        wallX(40.2, 7.4, 13);
        box(40.2, 2.98, 6.7, .2, .84, 1.4, "plaster", 1);
        doorWall(17.2);
        doorWall(43.2);
        for (double x : new double[] {23.4, 48.9})
            for (double z : new double[] {4.5, 8.7}) box(x, 1.7, z, 12.4, 3.4, .2, "plaster", 1);
        wallX(24.1, 4.5, 6);
        wallX(24.1, 7.2, 8.7);
        box(24.1, 2.98, 6.6, .2, .84, 1.2, "plaster", 1);
        sealedDoor(17.2, 5);
        sealedDoor(43.2, 4);
        sign(
                "SERVICE WING",
                "Kitchen / pantry / witnesses",
                14.55,
                2.8,
                7.9,
                2.4,
                .35,
                -Math.PI / 2);
        sign("ROSA / PETER", "Witness interviews", 43.05, 2.8, 2.6, 1.8, .35, -Math.PI / 2);
        sign("TOM / LUCY", "Witness interviews", 43.05, 2.8, 6.6, 1.8, .35, -Math.PI / 2);
        sign("DR. NINA SHAW", "Medical examiner", 43.05, 2.4, 9.1, 1.8, .35, -Math.PI / 2);
        // Room dressing is hand-placed and shares the existing comic materials.
        shelf(28.95, 2.4, true);
        shelf(18.8, 1.9, false);
        model("stool", 23, 0, 2.7, 1, 0, -1);
        cabinet(26, 2, .9, 1.3, .5);
        cabinet(20, 6.4, 2.2, .9, .7);
        cabinet(23.2, 7.9, .8, 1.4, .5);
        kitchenDresser();
        cabinet(26.4, 6.4, 1.8, .95, .65);
        cabinet(26.6, 8.0, 3.5, 1.8, .6);
        for (int i = 0; i < 5; i++) box(25.8 + i * .25, 1.06, 6.4, .1, .22, .1, "hoodieTeal", 1);
        for (int i = 0; i < 6; i++)
            model("plant", 18.4 + i * 1.8, 0, 12, 1.15 + (i % 2) * .2, 0, -1);
        model("stool", 23, 0, 10.7, 1, 0, -1);
        cabinet(20, 10.7, 1.1, .8, .65);
        // Continuous, level passage: no coordinate transfer or hidden elevation.
        box(35, -.065, 6.7, 10.8, .12, 1.8, "wood", 1);
        box(35, 3.35, 6.7, 10.8, .12, 1.8, "plaster", 1);
        for (double edge : new double[] {5.8, 7.6}) {
            box(35, 1.7, edge, 10.8, 3.4, .16, "plaster", 1);
            box(35, .7, edge, 10.8, .06, .19, "wood", 1);
            box(35, .12, edge, 10.8, .22, .2, "wood", 1);
            for (double px : new double[] {31.5, 34, 36.5, 39}) {
                box(px, 1.95, edge == 5.8 ? 5.91 : 7.49, .65, .85, .05, "wood", 1);
                box(px, 1.95, edge == 5.8 ? 5.95 : 7.45, .51, .69, .02, "paper", 1);
            }
        }
        sign(
                "WITNESSES",
                "Guest room / linen room / gallery",
                29.65,
                2.5,
                6.7,
                1.35,
                .36,
                -Math.PI / 2);
        sign("WILLOW HALL", "Witness gallery", 41.5, 2.5, .43, 1.8, .36, 0);
        box(49, .38, 1.7, 2, .65, 1.4, "wood", 1);
        box(49, .75, 1.7, 1.95, .13, 1.38, "shirt", 1);
        box(49, .87, 1.25, 1, .15, .4, "chalk", 1);
        solids.add(new double[] {49, 1.7, 1.05, .75});
        cabinet(47, 2.2, 1, .8, .55);
        cabinet(53.2, 2, 1, 2, .6);
        for (int i = 0; i < 3; i++) {
            cabinet(47 + i * 2, 6.4, 1.4, 1.5, .6);
            files(47 + i * 2, 1.6, 6.4, 3);
        }
        cabinet(47, 10.7, 1.4, .9, .7);
        shelf(53.8, 10.6, true);
        files(47, 1.01, 10.7, 4);
        for (int i = 0; i < HouseLayout.NOTES.length; i++) {
            double[] p = HouseLayout.NOTES[i];
            if (i == 7) {
                cabinet(p[0], p[1], .7, .85, .4);
            }
            double height =
                    i == 0
                            ? .92
                            : i == 1
                                    ? .93
                                    : i == 2
                                            ? 1.0
                                            : i == 3
                                                    ? .83
                                                    : i == 4
                                                            ? .83
                                                            : i == 5 ? 1.55 : i == 6 ? .94 : .89;
            box(p[0], height, p[1], .32, .018, .24, "paper", 1);
        }
        for (int room = 3; room < HouseLayout.ROOMS.length; room++) {
            HouseLayout.Room r = HouseLayout.ROOMS[room];
            double x = (r.left() + r.right()) / 2;
            floorBay(
                    x,
                    (r.top() + r.bottom()) / 2,
                    Math.max(.4, r.right() - r.left() - 1),
                    Math.max(.4, r.bottom() - r.top() - 1));
            sign(
                    r.name().toUpperCase(Locale.ROOT),
                    "Willow Hall",
                    x,
                    2.55,
                    r.top() + .15,
                    Math.min(2.1, r.right() - r.left() - .3),
                    .38,
                    0);
        }
    }

    private void roomMaterial(String name, int color) {
        Material material = new Material();
        material.color = color;
        material.preserveColor = true;
        materials.put(name, material);
    }

    /**
     * A lathe profile given as height/radius pairs. Returning down the inside makes a hollow
     * vessel.
     */
    private void turned(
            double x,
            double y,
            double z,
            double[][] profile,
            double stretchX,
            double stretchZ,
            int sides,
            String finish) {
        ArrayList<Face> faces = new ArrayList<>();
        Vec[] vertices = new Vec[sides * profile.length];
        Material mat = materials.get(finish);
        double radius = 0;
        for (int ring = 0; ring < profile.length; ring++) {
            double h = profile[ring][0], r = profile[ring][1];
            radius = Math.max(radius, Math.hypot(h, r * Math.max(stretchX, stretchZ)));
            for (int i = 0; i < sides; i++) {
                double angle = 2 * Math.PI * i / sides;
                int a = ring * sides + i;
                vertices[a] =
                        new Vec(
                                r * Math.cos(angle) * stretchX,
                                h,
                                r * Math.sin(angle) * stretchZ,
                                0,
                                0);
                if (ring + 1 < profile.length) {
                    int b = ring * sides + (i + 1) % sides;
                    addQuad(faces, a, a + sides, b + sides, b, mat);
                }
            }
        }
        world.add(place(new Mesh(vertices, faces.toArray(Face[]::new), radius), x, y, z, 1, 0, -1));
    }

    private static void addQuad(
            ArrayList<Face> faces, int a, int b, int c, int d, Material material) {
        faces.add(new Face(a, b, c, material));
        faces.add(new Face(a, c, d, material));
    }

    private void cupHandle(double x, double y, double z) {
        int sides = 12;
        Vec[] vertices = new Vec[sides * 4];
        ArrayList<Face> faces = new ArrayList<>();
        Material glaze = materials.get("porcelain");
        for (int i = 0; i < sides; i++) {
            double angle = 2 * Math.PI * i / sides;
            for (int ring = 0; ring < 4; ring++) {
                boolean outside = ring < 2, front = ring % 2 == 0;
                double rx = outside ? .071 : .046, ry = outside ? .084 : .055;
                vertices[i + ring * sides] =
                        new Vec(
                                Math.cos(angle) * rx,
                                Math.sin(angle) * ry,
                                front ? .015 : -.015,
                                0,
                                0);
            }
            int j = (i + 1) % sides;
            addQuad(faces, i, j, j + 2 * sides, i + 2 * sides, glaze);
            addQuad(faces, i + sides, i + 3 * sides, j + 3 * sides, j + sides, glaze);
            addQuad(faces, i, i + sides, j + sides, j, glaze);
            addQuad(faces, i + 2 * sides, j + 2 * sides, j + 3 * sides, i + 3 * sides, glaze);
        }
        world.add(place(new Mesh(vertices, faces.toArray(Face[]::new), .115), x, y, z, 1, 0, -1));
    }

    private void kitchenDresser() {
        // This wall can be studied from the game side of the existing counter.
        cabinet(20.3, 5.18, 4.7, .90, .8);
        box(20.3, 1.56, 4.71, 4.64, 1.30, .15, "shelfGreen", 1);
        box(20.3, 2.23, 4.78, 4.82, .11, .36, "walnut", 1);
        box(20.3, 2.295, 4.78, 4.89, .031, .39, "brass", 1);
        box(20.3, 1.049, 4.79, 4.63, .055, .23, "walnut", 1);
        for (double side : new double[] {18.03, 22.57}) {
            box(side, 1.63, 4.81, .10, 1.17, .23, "walnut", 1);
            box(side, 1.60, 4.94, .044, 1.13, .035, "brass", 1);
        }
        for (int i = 0; i < 4; i++) {
            double center = 18.65 + 1.10 * i;
            box(center, .47, 5.594, 1.02, .68, .024, "shelfGreen", 1);
            box(center, .47, 5.610, .82, .51, .014, "walnut", 1);
            box(center, .47, 5.622, .75, .44, .012, "shelfGreen", 1);
            box(center + .32, .69, 5.655, .072, .035, .055, "brass", 1);
        }
        box(20.31, 1.85, 4.89, 4.31, .059, .10, "walnut", 1);
        double[][] cupProfile = {
            {0, .004},
            {0, .064},
            {.02, .070},
            {.049, .065},
            {.08, .084},
            {.15, .106},
            {.184, .11},
            {.184, .099},
            {.15, .095},
            {.061, .056},
            {.04, .005}
        };
        for (int i = 0; i < 8; i++) {
            double cx = 18.41 + i * .536, hook = cx + .135;
            box(hook, 1.815, 4.97, .024, .053, .13, "brass", 1);
            box(hook, 1.763, 5.035, .024, .104, .024, "brass", 1);
            box(hook, 1.715, 5.061, .024, .021, .075, "brass", 1);
            box(hook, 1.737, 5.094, .024, .053, .023, "brass", 1);
            if (i == 7) continue;
            double bottom = 1.519 + (i % 3) * .003;
            turned(cx, bottom, 5.065, cupProfile, 1, 1, 16, "porcelain");
            turned(
                    cx,
                    bottom + .157,
                    5.065,
                    new double[][] {{0, .109}, {.015, .111}},
                    1,
                    1,
                    16,
                    "porcelainBlue");
            cupHandle(cx + .12, bottom + .125, 5.065);
        }
        // A folded dry cloth on the worktop makes the missing setting legible from the doorway.
        box(22.09, .925, 5.32, .42, .029, .37, "linen", 1);
        for (double mark : new double[] {21.945, 21.969})
            box(mark, .943, 5.32, .011, .005, .369, "porcelainBlue", 1);
    }

    private BufferedImage deskBlotter() {
        BufferedImage art = new BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = printStudio(art, 480, 232);
        try {
            g.setColor(new Color(0x3d4439));
            g.fillRect(0, 0, 480, 232);
            g.setColor(new Color(0x637164));
            g.fillRoundRect(7, 7, 466, 218, 12, 12);
            g.setColor(new Color(0x354d46));
            g.fillRect(37, 12, 406, 208);
            for (int x : new int[] {0, 432}) {
                g.setColor(new Color(0x624737));
                g.fillRect(x, 0, 48, 232);
                g.setColor(new Color(0xb69164));
                g.drawRect(x + 4, 4, 39, 223);
            }
            java.awt.geom.Path2D spill = new java.awt.geom.Path2D.Double();
            spill.moveTo(57, 130);
            spill.curveTo(75, 94, 121, 115, 144, 91);
            spill.curveTo(151, 81, 194, 82, 214, 102);
            spill.curveTo(232, 123, 267, 128, 285, 129);
            spill.curveTo(260, 133, 237, 129, 213, 126);
            spill.curveTo(195, 160, 172, 144, 155, 156);
            spill.curveTo(130, 176, 77, 155, 61, 161);
            spill.quadTo(47, 154, 57, 130);
            g.setColor(new Color(0x23342d));
            g.fill(spill);
            g.setStroke(new BasicStroke(3));
            g.setColor(new Color(0x756044));
            g.drawArc(112, 81, 90, 64, 177, 226);
            g.setColor(new Color(0x253c35));
            g.fillOval(210, 151, 8, 4);
            g.fillOval(93, 171, 15, 7);
            // Unwritten paper, folded back to the left of a single addressed envelope.
            printShape(g, 0xaca692, 298, 37, 423, 45, 420, 116, 294, 108);
            printShape(g, 0xe6d9bd, 295, 32, 421, 40, 417, 110, 290, 102);
            g.setColor(new Color(0xa39378));
            g.drawLine(295, 34, 351, 72);
            g.drawLine(351, 72, 420, 42);
            g.setFont(new Font(Font.SERIF, Font.ITALIC, 13));
            g.setColor(new Color(0x534d3d));
            g.drawString("D. Ward", 339, 91);
        } finally {
            g.dispose();
        }
        return art;
    }

    private Mesh restingPose(Mesh source) {
        // Compress the lids, remove the bright pupils and let the head fall toward the raised
        // collar.
        boolean[] lids = new boolean[source.points.length];
        ArrayList<Face> faces = new ArrayList<>();
        for (Face face : source.faces) {
            if (face.mat == materials.get("boots") && source.points[face.a].y > 1.0) continue;
            if (face.mat == materials.get("eyeWhite")) {
                lids[face.a] = lids[face.b] = lids[face.c] = true;
                faces.add(new Face(face.a, face.b, face.c, materials.get("hair")));
            } else faces.add(face);
        }
        Vec[] points = source.points.clone();
        for (int i = 0; i < points.length; i++) {
            Vec p = points[i];
            if (p.y < 1.0) continue;
            double lift = lids[i] ? 1.22 + (p.y - 1.22) * .17 : p.y;
            double blend = Math.min(1, (p.y - 1.0) / .10);
            double angle = .22 * blend, down = .13 * blend;
            double y = (lift - 1) * Math.cos(angle) + p.x * Math.sin(angle);
            double x = p.x * Math.cos(angle) - (lift - 1) * Math.sin(angle);
            points[i] =
                    new Vec(
                            x,
                            1 + y * Math.cos(down) - p.z * Math.sin(down),
                            p.z * Math.cos(down) + y * Math.sin(down),
                            p.u,
                            p.v);
        }
        return new Mesh(points, faces.toArray(Face[]::new), source.radius);
    }

    private void lapelStain() {
        double[][] edge = {
            {-.13, .19},
            {-.052, .15},
            {-.021, .185},
            {.046, .135},
            {.091, .095},
            {.077, .014},
            {.104, -.039},
            {.065, -.02},
            {.032, -.165},
            {.019, -.098},
            {-.012, -.177},
            {-.025, -.07},
            {-.083, -.05},
            {-.099, .042}
        };
        Vec[] points = new Vec[edge.length + 1];
        points[0] = new Vec(0, 0, 0, 0, 0);
        ArrayList<Face> faces = new ArrayList<>();
        for (int i = 0; i < edge.length; i++) {
            points[i + 1] = new Vec(edge[i][0], edge[i][1], 0, 0, 0);
            faces.add(new Face(0, (i + 1) % edge.length + 1, i + 1, materials.get("blood")));
        }
        world.add(
                place(
                        new Mesh(points, faces.toArray(Face[]::new), .25),
                        3.8,
                        .84,
                        3.646,
                        1,
                        0,
                        -1));
    }

    private void tableEvidence(int id, double x, double z) {
        model("workbench", x, 0, z, 1, 0, -1);
        model(evidenceModels[id], x, .94, z, 1.3, .15, id);
        solids.add(new double[] {x, z, .8, .4});
        sign(
                new String[] {
                            "EXAMINATION",
                            "CUP",
                            "TIMELINE",
                            "POLICE CALL",
                            "WITNESSES",
                            "SCENE LOG"
                        }
                        [id],
                "Read and verify",
                x,
                .63,
                z + .405,
                1.08,
                .25,
                0);
    }

    private void flatDish(double x, double y, double z, double radius, String material) {
        Vec[] p = new Vec[25];
        Face[] f = new Face[24];
        p[0] = new Vec(0, 0, 0, 0, 0);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            p[i + 1] = new Vec(Math.cos(a) * radius, 0, Math.sin(a) * radius, 0, 0);
        }
        for (int i = 0; i < 24; i++)
            f[i] = new Face(0, (i + 1) % 24 + 1, i + 1, materials.get(material));
        world.add(place(new Mesh(p, f, radius), x, y, z, 1, 0, -1));
    }

    private void shelf(double x, double z, boolean east) {
        box(x, 1.25, z, .29, 2.5, 3.3, "wood", 1);
        for (int row = 0; row < 4; row++) {
            box(x + (east ? -.14 : .14), .28 + row * .56, z, .3, .055, 3.35, "wood", 1);
            for (int n = 0; n < 17; n++) {
                double height = .25 + (n % 3) * .065;
                box(
                        x + (east ? -.19 : .19),
                        .32 + row * .56 + height / 2,
                        z - 1.52 + n * .18,
                        .17,
                        height,
                        .12,
                        new String[] {"coatNavy", "jacketAmber", "hoodieTeal", "paper"}[n % 4],
                        1);
            }
        }
        solids.add(new double[] {x, z, .34, 1.72});
    }

    private Material outdoor(String name, int color) {
        Material m = new Material();
        m.color = color;
        m.preserveColor = true;
        m.unlit = true;
        materials.put(name, m);
        return m;
    }

    /** Original layered night landscape. All objects use the normal depth buffer. */
    private void buildExterior() {
        for (int band = 0; band < 18; band++) {
            double t = band / 17.0;
            int r = (int) (51 - 36 * t), g = (int) (65 - 43 * t), b = (int) (83 - 44 * t);
            String name = "sky" + band;
            Material m = outdoor(name, (r << 16) | (g << 8) | b);
            double low = -8 + band * 4;
            exteriorPanel(-60, low, low + 4, -90, 100, m);
        }
        Material moon = outdoor("moon", 0xe8e7d5);
        int segments = 48;
        Vec[] disk = new Vec[segments + 1];
        Face[] faces = new Face[segments];
        disk[0] = new Vec(0, 0, 0, 0, 0);
        for (int i = 0; i < segments; i++) {
            double a = i * Math.PI * 2 / segments;
            disk[i + 1] = new Vec(0, Math.cos(a) * 2.1, Math.sin(a) * 2.1, 0, 0);
        }
        for (int i = 0; i < segments; i++)
            faces[i] = new Face(0, i + 1, (i + 1) % segments + 1, moon);
        world.add(place(new Mesh(disk, faces, 2.2), -57, 14.5, 5.6, 1, 0, -1));
        Random rng = new Random(149);
        Material stars = outdoor("stars", 0xa9b6c4);
        for (int i = 0; i < 48; i++) {
            double y = 6 + rng.nextDouble() * 25, z = -45 + rng.nextDouble() * 100;
            exteriorPanel(-58, y, y + .045, z, z + .045, stars);
        }
        for (int layer = 0; layer < 3; layer++) {
            Material ridge =
                    outdoor("ridge" + layer, new int[] {0x344354, 0x293b47, 0x1d3039}[layer]);
            double xx = -49 + layer * 8, last = 4 + rng.nextDouble() * 5;
            for (int i = 0; i < 30; i++) {
                double z = -65 + i * 5, next = 2.4 + rng.nextDouble() * (7 - layer * 1.5);
                Vec[] p = {
                    new Vec(0, -2, 0, 0, 0),
                    new Vec(0, last, 0, 0, 0),
                    new Vec(0, next, 5, 0, 0),
                    new Vec(0, -2, 5, 0, 0)
                };
                world.add(
                        place(
                                new Mesh(
                                        p,
                                        new Face[] {
                                            new Face(0, 1, 2, ridge), new Face(0, 2, 3, ridge)
                                        },
                                        12),
                                xx,
                                0,
                                z,
                                1,
                                0,
                                -1));
                last = next;
            }
        }
        outdoor("lake", 0x263f4c);
        box(-16, -.10, 6, 29, .10, 110, "lake", 1);
        outdoor("reflection", 0x7f949c);
        outdoor("ripple", 0x3c5763);
        for (int i = 0; i < 42; i++) {
            double xx = -30 + i * .62, z = 5.6 + (rng.nextDouble() - .5) * (1 + i * .055);
            box(
                    xx,
                    -.041,
                    z,
                    .055,
                    .012,
                    .14 + rng.nextDouble() * .5,
                    i % 3 == 0 ? "reflection" : "ripple",
                    1);
        }
        outdoor("city", 0x182a34);
        outdoor("cityLight", 0xc5b18a);
        for (int n = 0; n < 17; n++) {
            double z = -24 + n * 3.6,
                    h = 2.2 + rng.nextDouble() * 3.8,
                    xx = -23 - rng.nextDouble() * 4;
            box(xx, h / 2, z, 1.7, h, 1.4 + rng.nextDouble(), "city", 1);
            for (int floor = 0; floor < (int) (h / .7); floor++)
                for (int col = 0; col < 3; col++)
                    if (rng.nextDouble() > .52)
                        box(
                                xx + .857,
                                .45 + floor * .7,
                                z - .49 + col * .43,
                                .018,
                                .16,
                                .13,
                                "cityLight",
                                1);
        }
        outdoor("bank", 0x1b3030);
        box(-2.1, -.04, 6, 4, .13, 85, "bank", 1);
        outdoor("bark", 0x19262b);
        outdoor("pine", 0x152d30);
        outdoor("pineLight", 0x203c3b);
        for (int i = 0; i < 14; i++) {
            double xx = -3 - rng.nextDouble() * 3,
                    z = -15 + i * 3.1,
                    h = 2.3 + rng.nextDouble() * 1.7;
            box(xx, h * .35, z, .12, h * .7, .12, "bark", 1);
            for (int crown = 0; crown < 3; crown++) {
                double radius = .62 - crown * .13,
                        base = h * .25 + crown * h * .19,
                        top = base + h * .58;
                Vec[] p = new Vec[11];
                Face[] f = new Face[10];
                p[0] = new Vec(0, top, 0, 0, 0);
                for (int side = 0; side < 10; side++) {
                    double a = side * Math.PI / 5;
                    p[side + 1] = new Vec(Math.cos(a) * radius, base, Math.sin(a) * radius, 0, 0);
                }
                for (int side = 0; side < 10; side++)
                    f[side] =
                            new Face(
                                    0,
                                    (side + 1) % 10 + 1,
                                    side + 1,
                                    materials.get(crown == 2 ? "pineLight" : "pine"));
                world.add(place(new Mesh(p, f, h + 1), xx, 0, z, 1, 0, -1));
            }
        }
    }

    private void exteriorPanel(
            double x, double bottom, double top, double left, double right, Material material) {
        double y = (bottom + top) / 2,
                z = (left + right) / 2,
                h = (top - bottom) / 2,
                w = (right - left) / 2;
        Vec[] p = {
            new Vec(0, -h, -w, 0, 0),
            new Vec(0, h, -w, 0, 0),
            new Vec(0, h, w, 0, 0),
            new Vec(0, -h, w, 0, 0)
        };
        world.add(
                place(
                        new Mesh(
                                p,
                                new Face[] {
                                    new Face(0, 1, 2, material), new Face(0, 2, 3, material)
                                },
                                Math.hypot(h, w)),
                        x,
                        y,
                        z,
                        1,
                        0,
                        -1));
    }

    private void bloodPatch(double x, double z, double rx, double rz, int seed) {
        Random rng = new Random(seed);
        int n = 22;
        Vec[] points = new Vec[n + 1];
        Face[] faces = new Face[n];
        points[0] = new Vec(0, 0, 0, 0, 0);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, r = .78 + rng.nextDouble() * .3;
            points[i + 1] = new Vec(Math.cos(a) * rx * r, 0, Math.sin(a) * rz * r, 0, 0);
        }
        for (int i = 0; i < n; i++)
            faces[i] = new Face(0, (i + 1) % n + 1, i + 1, materials.get("blood"));
        world.add(place(new Mesh(points, faces, Math.max(rx, rz)), x, .018, z, 1, 0, -1));
    }

    private int speakingWitness = -1;

    public void speakingWitness(int value) {
        speakingWitness = value;
    }

    private final int[] reactions = new int[3];

    public void reaction(int who, int value) {
        reactions[who] = Math.max(0, Math.min(2, value));
    }

    private NpcSystem.Pose[] actors = new NpcSystem().poses();

    public void actors(NpcSystem.Pose[] value) {
        actors = value.clone();
    }

    /** Distance-driven gait: feet and arms stop swinging when the actor stops. */
    private Mesh suspectPose(Mesh base, int who, double seconds, NpcSystem.Pose pose) {
        Vec[] points = new Vec[base.points.length];
        for (int i = 0; i < points.length; i++) {
            Vec p = base.points[i];
            double scale = who == 0 ? .94 : who == 1 ? 1.035 : .81;
            double xx = p.x, yy = p.y / scale, zz = p.z;
            if (yy < .78 && !(who == 2 && Math.abs(xx) > .27)) {
                double
                        a =
                                pose.walking()
                                        ? Math.sin(pose.stride() * Math.PI * 2 / .72)
                                                * .38
                                                * (xx < 0 ? -1 : 1)
                                        : 0,
                        dy = yy - .82;
                yy = .82 + dy * Math.cos(a) - zz * Math.sin(a);
                zz = dy * Math.sin(a) + zz * Math.cos(a);
            } else if (Math.abs(xx) > .26 && yy < 1.4) {
                double
                        a =
                                (pose.walking()
                                                ? -Math.sin(pose.stride() * Math.PI * 2 / .72) * .24
                                                : pose.talking()
                                                        ? Math.sin(seconds * 2.4 + who) * .18
                                                        : 0)
                                        * (xx < 0 ? -1 : 1),
                        dy = yy - 1.3;
                yy = 1.3 + dy * Math.cos(a) - zz * Math.sin(a);
                zz = dy * Math.sin(a) + zz * Math.cos(a);
            }
            if (pose.talking() && Math.abs(xx) < .045 && yy > 1.515 && yy < 1.542)
                yy -= .008 * (1 + Math.sin(seconds * 16));
            // Tiny, distinct performance accents. These never encode a guilt bit.
            double breath =
                    Math.sin(seconds * (who == 0 ? 2.2 : who == 1 ? 1.5 : 1.1) + who) * .004;
            if (yy > .85) zz += breath * (yy - .85);
            if (yy > 1.43) {
                double tilt = who == 0 ? Math.sin(seconds * .8) * .018 : who == 1 ? -.018 : .035;
                tilt += reactions[who] * .008;
                double dx = xx, dy = yy - 1.43;
                xx = dx * Math.cos(tilt) - dy * Math.sin(tilt);
                yy = 1.43 + dx * Math.sin(tilt) + dy * Math.cos(tilt);
            }
            if (!pose.walking() && Math.abs(xx) > .26 && yy < 1.35) {
                zz +=
                        who == 0
                                ? Math.sin(seconds * 3.1) * .009
                                : who == 1 ? Math.sin(seconds * .8) * .006 : 0;
            }
            // Coat hems lag the distance-driven stride; this is secondary animation,
            // deliberately not a claim of cloth simulation.
            if (pose.walking() && yy > .68 && yy < .88 && Math.abs(xx) > .16)
                zz += Math.sin(pose.stride() * Math.PI * 2 / .72 - .45) * .014;
            points[i] = new Vec(xx, yy * scale, zz, p.u, p.v);
        }
        return new Mesh(points, base.faces, base.radius + .08);
    }

    public boolean blocks(double x, double z) {
        for (double[] b : solids)
            if (Math.abs(x - b[0]) < b[2] && Math.abs(z - b[1]) < b[3]) return true;
        return false;
    }

    private void target(int w, int h) {
        if (image == null || width != w || height != h) {
            width = w;
            height = h;
            image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
            depth = new float[w * h];
            lettering = new boolean[w * h];
            grain = new byte[w * h];
            vignette = new byte[w * h];
            Random paper = new Random(71);
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    double dx = (x + .5) / w - .5, dy = (y + .5) / h - .5;
                    grain[i] = (byte) (paper.nextInt(3) - 1);
                    vignette[i] = (byte) Math.round(255 * (1 - .30 * (dx * dx + dy * dy)));
                }
            staticKey = "";
        }
        focal = w / (2 * Math.tan(Math.toRadians(RenderConfig.FOV) / 2));
        trianglesDrawn = 0;
    }

    private void clearTarget() {
        for (int y = 0; y < height; y++) {
            double t = (double) y / height;
            int rgb = (int) (18 + 16 * t) << 16 | (int) (16 + 13 * t) << 8 | (int) (14 + 10 * t);
            Arrays.fill(pixels, y * width, (y + 1) * width, rgb);
        }
        Arrays.fill(depth, 0);
        Arrays.fill(lettering, false);
    }

    private void camera(double x, double y, double z, double yaw, double pitch) {
        cameraX = x;
        cameraY = y;
        cameraZ = z;
        this.yaw = yaw;
        this.pitch = pitch;
        cy = Math.cos(yaw);
        sy = Math.sin(yaw);
        cp = Math.cos(pitch);
        sp = Math.sin(pitch);
    }

    private View view(Vec p) {
        double dx = p.x - cameraX, dy = p.y - cameraY, dz = p.z - cameraZ;
        double xx = -sy * dx + cy * dz, zz = cy * dx + sy * dz;
        return new View(xx, dy * cp - zz * sp, zz * cp + dy * sp, p.u, p.v);
    }

    private Screen project(View p) {
        double iz = 1 / p.z;
        return new Screen(
                width * .5 + p.x * focal * iz,
                height * .5 - p.y * focal * iz,
                iz,
                p.u * iz,
                p.v * iz);
    }

    private static View mix(View a, View b, double t) {
        return new View(
                a.x + (b.x - a.x) * t,
                a.y + (b.y - a.y) * t,
                a.z + (b.z - a.z) * t,
                a.u + (b.u - a.u) * t,
                a.v + (b.v - a.v) * t);
    }

    private View[] clip(View a, View b, View c) {
        final double near = .07;
        View[] in = {a, b, c}, out = new View[5];
        int n = 0;
        View previous = c;
        for (View current : in) {
            boolean p = previous.z >= near, q = current.z >= near;
            if (p != q)
                out[n++] = mix(previous, current, (near - previous.z) / (current.z - previous.z));
            if (q) out[n++] = current;
            previous = current;
        }
        return Arrays.copyOf(out, n);
    }

    private boolean visibleSphere(double x, double y, double z, double radius) {
        double dx = x - cameraX, dy = y - cameraY, dz = z - cameraZ;
        double horizontal = cy * dx + sy * dz, side = -sy * dx + cy * dz;
        double forward = cp * horizontal + sp * dy, vertical = cp * dy - sp * horizontal;
        double tanX = width / (2 * focal), tanY = height / (2 * focal);
        return forward + radius >= .07
                && Math.abs(side) <= forward * tanX + radius * Math.sqrt(1 + tanX * tanX)
                && Math.abs(vertical) <= forward * tanY + radius * Math.sqrt(1 + tanY * tanY);
    }

    private void draw(Placed placed, boolean held) {
        if (!held && !visibleSphere(placed.x, placed.y, placed.z, placed.radius)) return;
        for (Triangle t : placed.triangles) {
            double facing =
                    t.nx * (cameraX - t.cx) + t.ny * (cameraY - t.cy) + t.nz * (cameraZ - t.cz);
            if (facing < -.0001) continue;
            View a = view(t.a), b = view(t.b), c = view(t.c);
            if (a.z < .07 && b.z < .07 && c.z < .07) continue;

            double directional = Math.max(0, t.nx * -.40 + t.ny * .82 + t.nz * .41);
            double light = .34 + directional * .63;
            for (double[] source : LIGHTS) {
                double dx = source[0] - t.cx,
                        dy = source[1] - t.cy,
                        dz = source[2] - t.cz,
                        len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                light +=
                        Math.max(0, (t.nx * dx + t.ny * dy + t.nz * dz) / Math.max(.1, len))
                                * source[3]
                                / (1 + len * .22);
            }
            if (t.mat.emissive) light = 1.20;
            if (held) light = Math.max(.8, light);

            if (a.z >= .07 && b.z >= .07 && c.z >= .07)
                raster(project(a), project(b), project(c), t.mat, light);
            else {
                View[] clipped = clip(a, b, c);
                for (int i = 1; i < clipped.length - 1; i++)
                    raster(
                            project(clipped[0]),
                            project(clipped[i]),
                            project(clipped[i + 1]),
                            t.mat,
                            light);
            }
        }
    }

    private void raster(Screen a, Screen b, Screen c, Material mat, double light) {
        int minX = Math.max(0, (int) Math.floor(Math.min(a.x, Math.min(b.x, c.x)))),
                maxX = Math.min(width - 1, (int) Math.ceil(Math.max(a.x, Math.max(b.x, c.x))));
        int minY = Math.max(0, (int) Math.floor(Math.min(a.y, Math.min(b.y, c.y)))),
                maxY = Math.min(height - 1, (int) Math.ceil(Math.max(a.y, Math.max(b.y, c.y))));
        if (minX > maxX || minY > maxY) return;
        double denominator = (b.y - c.y) * (a.x - c.x) + (c.x - b.x) * (a.y - c.y);
        if (Math.abs(denominator) < .00001) return;
        double inv = 1 / denominator,
                waX = (b.y - c.y) * inv,
                waY = (c.x - b.x) * inv,
                wbX = (c.y - a.y) * inv,
                wbY = (a.x - c.x) * inv;
        double izA = a.iz - c.iz,
                izB = b.iz - c.iz,
                uA = a.uz - c.uz,
                uB = b.uz - c.uz,
                vA = a.vz - c.vz,
                vB = b.vz - c.vz;
        int paletteId = mat.rampIndex < 0 ? Palette.material(mat.color) : mat.rampIndex;
        int base = mat.color;
        int flat =
                mat.unlit
                        ? base
                        : mat.preserveColor
                                ? scaleColor(base, Math.min(265, (int) (light * 256)))
                                : 0;
        boolean exact = mat.unlit || mat.preserveColor;
        int[] ramp = Palette.RAMPS[paletteId];
        int flatShade = shadeCode(light);
        // Hoist the material transition out of the inner loop on flat faces.
        int flatLow = ramp[flatShade >>> 4],
                flatHigh = ramp[Math.min(3, (flatShade >>> 4) + 1)],
                threshold = flatShade & 15;
        int[] texture = mat.texture;
        int textureSize = mat.size;
        if (texture != null) {
            double uvAB = Math.hypot(a.uz / a.iz - b.uz / b.iz, a.vz / a.iz - b.vz / b.iz),
                    uvAC = Math.hypot(a.uz / a.iz - c.uz / c.iz, a.vz / a.iz - c.vz / c.iz);
            double ratio =
                    Math.max(
                            uvAB * mat.size / Math.max(1, Math.hypot(a.x - b.x, a.y - b.y)),
                            uvAC * mat.size / Math.max(1, Math.hypot(a.x - c.x, a.y - c.y)));
            int level =
                    Math.max(
                            0,
                            Math.min(
                                    mat.mips.length - 1,
                                    (int) (Math.log(Math.max(1, ratio)) / Math.log(2))
                                            - (mat.emissive ? 1 : 0)));
            texture = mat.mips[level];
            textureSize = mat.size >> level;
        }
        // A clipped face may project far outside the viewport. Only visit the horizontal span
        // intersected by the three edges on this scanline, keeping the depth test unchanged.
        for (int y = minY; y <= maxY; y++) {
            double sampleY = y + .5;
            double left = Double.POSITIVE_INFINITY, right = Double.NEGATIVE_INFINITY;
            if ((a.y > sampleY) != (b.y > sampleY)) {
                double e = a.x + (sampleY - a.y) * (b.x - a.x) / (b.y - a.y);
                left = e;
                right = e;
            }
            if ((b.y > sampleY) != (c.y > sampleY)) {
                double e = b.x + (sampleY - b.y) * (c.x - b.x) / (c.y - b.y);
                left = Math.min(left, e);
                right = Math.max(right, e);
            }
            if ((c.y > sampleY) != (a.y > sampleY)) {
                double e = c.x + (sampleY - c.y) * (a.x - c.x) / (a.y - c.y);
                left = Math.min(left, e);
                right = Math.max(right, e);
            }
            int start = Math.max(minX, (int) Math.ceil(left - .50001)),
                    end = Math.min(maxX, (int) Math.floor(right - .49999));
            if (end < start) continue;
            double wa = (b.y - c.y) * (start + .5 - c.x) * inv + waY * (y + .5 - c.y),
                    wb = (c.y - a.y) * (start + .5 - c.x) * inv + wbY * (y + .5 - c.y);
            int index = y * width + start;
            for (int x = start; x <= end; x++, index++, wa += waX, wb += wbX) {
                if (wa < -.00001 || wb < -.00001 || wa + wb > 1.00001) continue;
                double iz = c.iz + wa * izA + wb * izB;
                if (iz <= depth[index]) continue;
                depth[index] = (float) iz;
                lettering[index] = mat.emissive || mat.preserveColor;
                if (texture == null) {
                    pixels[index] =
                            exact
                                    ? flat
                                    : threshold > BAYER[(y & 3) * 4 + (x & 3)] ? flatHigh : flatLow;
                    continue;
                }
                int
                        tx =
                                ((int) ((c.uz + wa * uA + wb * uB) / iz * textureSize))
                                        & (textureSize - 1),
                        ty =
                                ((int) ((c.vz + wa * vA + wb * vB) / iz * textureSize))
                                        & (textureSize - 1);
                int sample = texture[ty * textureSize + tx];
                if (mat.preserveColor) {
                    pixels[index] = scaleColor(sample, 210);
                    continue;
                }
                if (mat.emissive) {
                    // Preserve antialiased strokes on the physical sign itself.
                    double u = (c.uz + wa * uA + wb * uB) / iz * textureSize - .5,
                            vv = (c.vz + wa * vA + wb * vB) / iz * textureSize - .5;
                    int ix = (int) Math.floor(u), iy = (int) Math.floor(vv);
                    double fx = u - ix, fy = vv - iy;
                    int x0 = Math.max(0, Math.min(textureSize - 1, ix)),
                            x1 = Math.max(0, Math.min(textureSize - 1, ix + 1));
                    int y0 = Math.max(0, Math.min(textureSize - 1, iy)),
                            y1 = Math.max(0, Math.min(textureSize - 1, iy + 1));
                    double top =
                            (texture[y0 * textureSize + x0] & 255) * (1 - fx)
                                    + (texture[y0 * textureSize + x1] & 255) * fx;
                    double bottom =
                            (texture[y1 * textureSize + x0] & 255) * (1 - fx)
                                    + (texture[y1 * textureSize + x1] & 255) * fx;
                    int gray = (int) Math.round(top * (1 - fy) + bottom * fy);
                    pixels[index] = (gray << 16) | (gray << 8) | gray;
                    continue;
                }

                double value = light * (.75 + .25 * ((sample >> 16) & 255) / 255.0);
                int code = shadeCode(value);
                int step = (code >>> 4) + ((code & 15) > BAYER[(y & 3) * 4 + (x & 3)] ? 1 : 0);
                pixels[index] = ramp[step];
            }
        }
        trianglesDrawn++;
    }

    public BufferedImage render(
            int w,
            int h,
            double x,
            double z,
            double direction,
            double look,
            long time,
            boolean[] found,
            int held) {
        target(w, h);
        camera(
                HouseLayout.worldX(x),
                1.64 + HouseLayout.elevation(x, z),
                HouseLayout.worldZ(x, z),
                direction,
                look);
        String key =
                w
                        + ":"
                        + h
                        + ":"
                        + x
                        + ":"
                        + z
                        + ":"
                        + direction
                        + ":"
                        + look
                        + ":"
                        + Arrays.toString(found)
                        + ":"
                        + Arrays.toString(access)
                        + ":"
                        + RenderConfig.FOV
                        + ":"
                        + RenderConfig.DITHER;
        if (!key.equals(staticKey)) {
            clearTarget();
            for (Placed p : world) {
                if (HouseLayout.floor(x) == 0 && x < 29 && p.level == 1) continue;
                boolean show =
                        p.evidence >= 100
                                ? !access[p.evidence - 100]
                                : p.evidence < 0 || !found[p.evidence];
                if (show) draw(p, false);
            }
            if (staticPixels == null || staticPixels.length != pixels.length) {
                staticPixels = new int[pixels.length];
                staticDepth = new float[depth.length];
                staticLettering = new boolean[lettering.length];
            }
            System.arraycopy(pixels, 0, staticPixels, 0, pixels.length);
            System.arraycopy(depth, 0, staticDepth, 0, depth.length);
            System.arraycopy(lettering, 0, staticLettering, 0, lettering.length);
            staticKey = key;
        } else {
            System.arraycopy(staticPixels, 0, pixels, 0, pixels.length);
            System.arraycopy(staticDepth, 0, depth, 0, depth.length);
            System.arraycopy(staticLettering, 0, lettering, 0, lettering.length);
        }
        double seconds = time / 1e9;
        for (int i = 0; i < 3; i++) {
            NpcSystem.Pose pose = actors[i];
            if (HouseLayout.floor(pose.x()) != HouseLayout.floor(x)) continue;
            double bob =
                    pose.walking()
                            ? Math.abs(Math.sin(pose.stride() * Math.PI * 2 / .72)) * .018
                            : 0;
            Mesh base = models.get(SUSPECT_MODELS[i]);
            if (!visibleSphere(pose.x(), bob + base.radius * .45, pose.z(), base.radius + .15)) continue;
            Mesh actor = suspectPose(base, i, seconds, pose);
            draw(place(actor, pose.x(), bob, pose.z(), 1, pose.turn(), -1), false);
        }
        for (int i = 0; i < Witnesses.PEOPLE.length; i++) {
            Witnesses.Person person = Witnesses.PEOPLE[i];
            Mesh base = models.get(person.model());
            if (!visibleSphere(person.x(), 0, person.z(), person.height() * (base.radius + .15)))
                continue;
            double facing = Math.atan2(x - person.x(), z - person.z());
            NpcSystem.Pose pose =
                    new NpcSystem.Pose(
                            person.x(), person.z(), facing, 0, false, i == speakingWitness);
            Mesh body = suspectPose(base, i % 3, seconds, pose);
            draw(
                    place(
                            body,
                            person.x(),
                            Math.sin(seconds * 1.3 + i) * .002,
                            person.z(),
                            person.height(),
                            facing,
                            -1),
                    false);
        }
        ink(false);
        lampGlow();

        if (held >= 0) {
            Arrays.fill(depth, 0);
            camera(0, 0, 0, Math.PI / 2, 0);
            Mesh m = heldMeshes[held];
            double scale = .22 / Math.max(.15, m.radius);
            double bob = Math.sin(time / 240_000_000.0) * .004;
            draw(place(models.get("gloved-hand"), -.51, -.47 + bob, 1.10, .85, .2, -1), true);
            draw(place(m, -.47, -.34 + bob, 1.08, scale, -.6, -1), true);
            ink(true);
        }
        return image;
    }

    public BufferedImage inspect(int id, int w, int h, double turn) {
        target(w, h);
        clearTarget();
        camera(0, .70, -1.0, Math.PI / 2, -.55);
        Mesh m = models.get(evidenceModels[id]);
        double scale = .39 / Math.max(.15, m.radius);
        draw(place(m, 0, .05, 0, scale, turn, -1), true);
        ink(false);
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return result;
    }

    public int modelCount() {
        return models.size();
    }

    public BufferedImage portrait(int suspect, int w, int h) {
        target(w, h);
        clearTarget();
        camera(0, 1.44, 1.15, -Math.PI / 2, 0);
        draw(
                place(
                        models.get(new String[] {"amina", "bilal", "cyrus"}[suspect]),
                        0,
                        0,
                        0,
                        1,
                        0,
                        -1),
                true);
        ink(false);
        BufferedImage copy = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = copy.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return copy;
    }

    /**
     * Graphic-novel treatment of actual geometry, not a full-screen color tint. Depth
     * discontinuities draw contours; discrete ink tones replace continuous shading. Foreground pass
     * touches only the held mesh.
     */
    private BufferedImage glow;

    private void lampGlow() {
        if (glow == null) {
            glow = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = glow.createGraphics();
            g.setPaint(
                    new RadialGradientPaint(
                            32,
                            32,
                            31,
                            new float[] {0, .25f, 1},
                            new Color[] {
                                new Color(255, 221, 160, 65),
                                new Color(255, 221, 160, 22),
                                new Color(255, 221, 160, 0)
                            }));
            g.fillRect(0, 0, 64, 64);
            g.dispose();
        }
        View v = view(new Vec(3.1, 1.52, 2.36, 0, 0));
        if (v.z < .1) return;
        Screen s = project(v);
        int x = (int) s.x, y = (int) s.y;
        if (x < 0 || y < 0 || x >= width || y >= height || depth[y * width + x] > s.iz * 1.12)
            return;
        int radius = (int) Math.max(3, Math.min(70, RenderConfig.LIGHT_RADIUS / v.z));
        Graphics2D g = image.createGraphics();
        g.drawImage(glow, x - radius, y - radius, radius * 2, radius * 2, null);
        g.dispose();
    }

    private static int scaleColor(int rgb, int factor) {
        int r = Math.min(255, ((rgb >> 16) & 255) * factor >> 8);
        int g = Math.min(255, ((rgb >> 8) & 255) * factor >> 8);
        int b = Math.min(255, (rgb & 255) * factor >> 8);
        return r << 16 | g << 8 | b;
    }

    private static int shadeCode(double light) {
        double value = Math.max(0, Math.min(3, (light - .20) * 3));
        int low = (int) value;
        double fraction = value - low, transition = Math.max(0, Math.min(.48, RenderConfig.DITHER));
        if (fraction <= .5 - transition) return low << 4;
        if (fraction >= .5 + transition) return Math.min(3, low + 1) << 4;
        return (low << 4)
                + Math.min(15, (int) (16 * (fraction - .5 + transition) / (transition * 2)));
    }

    private void ink(boolean foreground) {
        int line = Math.max(0, Math.min(2, RenderConfig.OUTLINE));
        boolean showGrain = RenderConfig.GRAIN;
        double fogDensity = 256 * RenderConfig.FOG;
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                float z = depth[i];
                if ((foreground && z == 0) || lettering[i]) continue;
                boolean edge = false;
                if (z > 0
                        && line > 0
                        && x >= line
                        && y >= line
                        && x < width - line
                        && y < height - line) {
                    float threshold = Math.max(.008f, z * .09f);
                    edge =
                            Math.abs(z - depth[i - line]) > threshold
                                    || Math.abs(z - depth[i - width * line]) > threshold;
                }
                int color = edge ? Palette.INK : pixels[i];
                int fog =
                        foreground || z <= 0 || z >= .2
                                ? 0
                                : (int) Math.min(72, Math.max(0, (1.0 / z - 5) * fogDensity));
                int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
                if (fog > 0) {
                    r += ((((Palette.CREAM >> 16) & 255) - r) * fog) >> 8;
                    g += ((((Palette.CREAM >> 8) & 255) - g) * fog) >> 8;
                    b += (((Palette.CREAM & 255) - b) * fog) >> 8;
                }
                int factor = (vignette[i] & 255) + 1, n = showGrain ? grain[i] : 0;
                r = Math.min(255, ((r * factor) >> 8) + 2 + n);
                g = Math.min(255, ((g * factor) >> 8) + 1 + n);
                b = Math.max(0, Math.min(255, ((b * factor) >> 8) + n));
                pixels[i] = r << 16 | g << 8 | b;
            }
    }

    public int worldTriangles() {
        return world.stream().mapToInt(p -> p.triangles.length).sum();
    }

    public int renderedTriangles() {
        return trianglesDrawn;
    }

    private static boolean structure(double x, double z) {
        return WillowCase.wall(x, z);
    }

    private boolean navigable(double x, double z) {
        for (double dx : new double[] {-.2, .2})
            for (double dz : new double[] {-.2, .2})
                if (structure(x + dx, z + dz) || blocks(x + dx, z + dz)) return false;
        return true;
    }

    private static boolean lineOfSight(double x, double z, double tx, double tz) {
        double d = Math.hypot(tx - x, tz - z);
        for (double t = .1; t < d; t += .08)
            if (structure(x + (tx - x) * t / d, z + (tz - z) * t / d)) return false;
        return true;
    }

    public void navigationCheck() {
        boolean[][] reached = new boolean[75][65];
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        todo.add(new int[] {17, 52});
        reached[17][52] = true;
        while (!todo.isEmpty()) {
            int[] p = todo.remove();
            for (int[] delta : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = p[0] + delta[0], z = p[1] + delta[1];
                if (x < 0
                        || x >= 75
                        || z < 0
                        || z >= 65
                        || reached[x][z]
                        || !navigable((x + .5) * .2, (z + .5) * .2)) continue;
                reached[x][z] = true;
                todo.add(new int[] {x, z});
            }
        }
        double[][] targets = {
            WillowCase.EVIDENCE[0],
            WillowCase.EVIDENCE[1],
            WillowCase.EVIDENCE[2],
            WillowCase.EVIDENCE[3],
            WillowCase.EVIDENCE[4],
            WillowCase.EVIDENCE[5],
            {3.8, 3.45},
            {11.5, 3.5},
            {11.5, 6.5},
            {11.5, 9.5}
        };
        for (double[] t : targets) {
            boolean accessible = false;
            for (int x = 0; x < 75 && !accessible; x++)
                for (int z = 0; z < 65 && !accessible; z++)
                    if (reached[x][z]) {
                        double px = (x + .5) * .2, pz = (z + .5) * .2;
                        accessible =
                                Math.hypot(px - t[0], pz - t[1]) < 1.65
                                        && lineOfSight(px, pz, t[0], t[1]);
                    }
            if (!accessible)
                throw new AssertionError("Unreachable investigation target " + Arrays.toString(t));
        }
        if (!blocks(3.8, 2.6) || !blocks(6.24, 2.5) || !navigable(5, 5.1))
            throw new AssertionError("Room collision / aisle");
        System.out.println(
                "PASS: collision-aware routes from entry to all six evidence items, victim and three suspects; partition aisle stays open");
    }

    public static void selfTest(Path assets) throws Exception {
        SceneRenderer r = new SceneRenderer(assets);
        if (r.modelCount() != 22 || r.worldTriangles() < 1000)
            throw new AssertionError("Missing 3D assets");
        r.navigationCheck();
        NpcSystem walkers = new NpcSystem();
        double[] minZ = {100, 100, 100}, maxZ = {-100, -100, -100};
        for (int step = 0; step < 500; step++) {
            walkers.tick(.05, 0, 2, 10, r::blocks);
            for (int who = 0; who < 3; who++) {
                NpcSystem.Pose p = walkers.pose(who);
                minZ[who] = Math.min(minZ[who], p.z());
                maxZ[who] = Math.max(maxZ[who], p.z());
                for (double dx : new double[] {-.23, .23})
                    for (double dz : new double[] {-.23, .23})
                        if (r.blocks(p.x() + dx, p.z() + dz))
                            throw new AssertionError("NPC route intersects room furniture");
            }
        }
        for (int who = 0; who < 3; who++)
            if (maxZ[who] - minZ[who] < .8)
                throw new AssertionError("NPC cannot complete its walking route: " + who);
        System.out.println(
                "PASS: all three NPC walking routes complete around actual room furniture");
        boolean[] found = new boolean[6];
        BufferedImage a = r.render(320, 200, 3.5, 10.5, -Math.PI / 2, 0, 0, found, -1);
        int[] pixelsA = a.getRGB(0, 0, 320, 200, null, 0, 320);
        long colored =
                Arrays.stream(pixelsA)
                        .filter(p -> Math.abs(((p >> 16) & 255) - (p & 255)) > 12)
                        .count();
        if (colored < 100) throw new AssertionError("Missing material colors");
        if (Arrays.stream(pixelsA).filter(p -> ((p >> 16) & 255) < 45).count() < 100)
            throw new AssertionError("Missing dark ink regions");
        BufferedImage b = r.render(320, 200, 3.5, 10.5, -Math.PI / 2, .3, 0, found, -1);
        int[] pixelsB = b.getRGB(0, 0, 320, 200, null, 0, 320);
        if (Arrays.equals(pixelsA, pixelsB))
            throw new AssertionError("Camera pitch must change perspective");
        for (int id = 0; id < 6; id++) {
            BufferedImage p = r.inspect(id, 200, 160, .7);
            long colors = Arrays.stream(p.getRGB(0, 0, 200, 160, null, 0, 200)).distinct().count();
            if (colors < 3) throw new AssertionError("Empty evidence model " + id);
        }
        r.render(320, 200, .45, 1.64, 0, .6, 0, found, -1); // Near-plane geometry must not crash.
        System.out.println(
                "PASS: comic ink palette, dark regions, 22 OBJ models, camera pitch, six inspections and near-plane clipping; "
                        + r.worldTriangles()
                        + " world triangles");
    }

    public static void main(String[] args) throws Exception {
        Path assets = Path.of(args.length > 0 ? args[0] : "assets"),
                out = Path.of(args.length > 1 ? args[1] : "reports/3d-previews");
        Files.createDirectories(out);
        selfTest(assets);
        SceneRenderer renderer = new SceneRenderer(assets);
        boolean[] found = new boolean[6];
        ImageIO.write(
                renderer.render(960, 600, 3.5, 10.5, -Math.PI / 2, -.08, 0, found, -1),
                "png",
                out.resolve("room-entry.png").toFile());
        ImageIO.write(
                renderer.render(960, 600, 8.7, 10.8, -1.2, -.02, 0, found, 2),
                "png",
                out.resolve("suspects-held-recorder.png").toFile());
        ImageIO.write(
                renderer.render(960, 600, 4.3, 7.4, -Math.PI / 2, -.35, 0, found, -1),
                "png",
                out.resolve("victim.png").toFile());
        ImageIO.write(
                renderer.render(960, 600, 10, 7.5, -Math.PI / 2, -.02, 0, found, -1),
                "png",
                out.resolve("security-station.png").toFile());
        ImageIO.write(
                renderer.render(960, 600, 8.4, 8.9, .65, -.03, 0, found, -1),
                "png",
                out.resolve("records-office.png").toFile());
        ImageIO.write(
                renderer.render(960, 600, 4.6, 9.4, 1.9, -.03, 0, found, -1),
                "png",
                out.resolve("exit-landmark.png").toFile());
        for (int i = 0; i < 6; i++)
            ImageIO.write(
                    renderer.inspect(i, 480, 360, .6),
                    "png",
                    out.resolve("evidence-" + i + ".png").toFile());
        long start = System.nanoTime();
        for (int i = 0; i < 24; i++)
            renderer.render(800, 500, 8.7, 10.8, -1.2 + i * .004, -.02, i * 10_000_000L, found, 2);
        System.out.printf(
                java.util.Locale.ROOT,
                "CPU renderer sample: %.1f ms/frame at 800x500 (24 frames, not a hardware guarantee)%n",
                (System.nanoTime() - start) / 24_000_000.0);
    }
}
