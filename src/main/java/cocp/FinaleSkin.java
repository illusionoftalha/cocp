package cocp;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

public final class FinaleSkin {
    public static final Color PAPER = new Color(239, 234, 221),
            TEXT = new Color(233, 232, 222),
            MUTED = new Color(166, 175, 174),
            INK = new Color(16, 23, 27),
            SURFACE = new Color(24, 34, 39),
            EDGE = new Color(65, 80, 83),
            ACCENT = new Color(177, 70, 63),
            LIVE = new Color(120, 194, 173);
    private static final Font UI = new Font(Font.SANS_SERIF, Font.PLAIN, 16);
    private static BufferedImage cover;

    private FinaleSkin() {}

    public static void text(Graphics2D g, String s, int x, int y, int size, Color c) {
        g.setFont(UI.deriveFont((float) size));
        g.setColor(c);
        g.drawString(s, x, y);
    }

    public static void label(Graphics2D g, String s, int x, int y, Color c) {
        g.setFont(UI.deriveFont(Font.BOLD, 11f));
        g.setColor(c);
        g.drawString(s, x, y);
    }

    public static void panel(Graphics2D g, int x, int y, int w, int h, Color c) {
        g.setColor(new Color(0, 0, 0, 75));
        g.fillRoundRect(x + 1, y + 4, w, h, 12, 12);
        g.setColor(c);
        g.fillRoundRect(x, y, w, h, 12, 12);
        g.setColor(EDGE);
        g.setStroke(new BasicStroke(1));
        g.drawRoundRect(x, y, w, h, 12, 12);
    }

    public static final Color PEN = new Color(35, 38, 34),
            PENCIL = new Color(76, 80, 71),
            RULE = new Color(191, 184, 163),
            OXBLOOD = new Color(132, 49, 39);

    public static void sheet(Graphics2D g, int x, int y, int w, int h) {
        Graphics2D q = (Graphics2D) g.create();
        q.setColor(new Color(0, 0, 0, 85));
        q.fillRect(x + 5, y + 7, w, h);
        q.setColor(new Color(163, 150, 126));
        q.fillRect(x + 2, y + 3, w, h);
        q.setColor(PAPER);
        q.fillRect(x, y, w, h);
        q.setColor(new Color(181, 136, 117));
        q.drawLine(x + 19, y + 7, x + 19, y + h - 7);
        q.setColor(new Color(108, 101, 83));
        q.drawRect(x, y, w - 1, h - 1);
        q.dispose();
    }

    public static void notebook(Graphics2D g, String title) {
        Graphics2D q = (Graphics2D) g.create();
        sheet(q, 28, 95, 1224, 662);
        q.setColor(new Color(41, 44, 37));
        q.fillRect(28, 95, 12, 662);
        q.setColor(new Color(108, 101, 81));
        q.drawLine(39, 96, 39, 754);
        q.setColor(PAPER);
        q.fillRect(60, 106, 1167, 89);
        q.setColor(PENCIL);
        q.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        q.drawString("Inspector Paul Grant  /  Willow Hall", 79, 133);
        q.setFont(new Font(Font.SERIF, Font.BOLD, 39));
        q.setColor(PEN);
        q.drawString(title, 77, 177);
        q.setStroke(new BasicStroke(1));
        q.setColor(PEN);
        q.drawLine(77, 191, 1228, 191);
        q.dispose();
    }

    public static void signal(Graphics2D g, int x, int y, Boolean on) {
        Color c = on == null ? MUTED : on ? LIVE : new Color(79, 91, 96);
        if (Boolean.TRUE.equals(on)) {
            g.setColor(new Color(120, 194, 173, 24));
            g.fillOval(x - 5, y - 5, 20, 20);
        }
        g.setColor(c);
        g.fillOval(x, y, 10, 10);
    }

    public static void gate(Graphics2D g, String name, int x, int y, int w, int h, boolean value) {
        Graphics2D q = (Graphics2D) g.create();
        q.setColor(value ? LIVE : MUTED);
        q.setStroke(new BasicStroke(1.7f));
        Path2D p = new Path2D.Double();
        boolean inv =
                name.equals("NAND")
                        || name.equals("NOR")
                        || name.equals("XNOR")
                        || name.equals("NOT");
        int right = x + w - (inv ? 7 : 0);
        if (name.equals("NOT")) {
            p.moveTo(x, y);
            p.lineTo(right, y + h / 2.0);
            p.lineTo(x, y + h);
            p.closePath();
        } else if (name.equals("AND") || name.equals("NAND")) {
            p.moveTo(x, y);
            p.lineTo(x + w * .45, y);
            p.curveTo(right + w * .12, y, right + w * .12, y + h, x + w * .45, y + h);
            p.lineTo(x, y + h);
            p.closePath();
        } else {
            p.moveTo(x, y);
            p.curveTo(x + w * .5, y, right - w * .16, y, right, y + h / 2.0);
            p.curveTo(right - w * .16, y + h, x + w * .5, y + h, x, y + h);
            p.quadTo(x + w * .28, y + h / 2.0, x, y);
            p.closePath();
            if (name.equals("XOR") || name.equals("XNOR")) {
                Path2D extra = new Path2D.Double();
                extra.moveTo(x - 5, y);
                extra.quadTo(x + w * .28 - 5, y + h / 2.0, x - 5, y + h);
                q.draw(extra);
            }
        }
        q.setColor(SURFACE);
        q.fill(p);
        q.setColor(value ? LIVE : MUTED);
        q.draw(p);
        if (inv) q.drawOval(right, y + h / 2 - 3, 6, 6);
        if (name.equals("NOT")) q.drawLine(x - 15, y + h / 2, x, y + h / 2);
        else {
            q.drawLine(x - 15, y + h / 3, x + 3, y + h / 3);
            q.drawLine(x - 15, y + h * 2 / 3, x + 3, y + h * 2 / 3);
        }
        q.drawLine(x + w, y + h / 2, x + w + 16, y + h / 2);
        q.dispose();
    }

    private static final Color NIGHT = new Color(17, 28, 33);
    private static final Color CUT = new Color(12, 23, 29);
    private static final Color SLATE = new Color(54, 83, 88);
    private static final Color COPPER = new Color(179, 104, 78);
    private static final Color MIST = new Color(154, 169, 153);
    private static final Color LAMP = new Color(246, 195, 123);

    private static Path2D polygon(double... pts) {
        Path2D p = new Path2D.Double();
        p.moveTo(pts[0], pts[1]);
        for (int n = 2; n < pts.length; n += 2) p.lineTo(pts[n], pts[n + 1]);
        p.closePath();
        return p;
    }

    private static void fill(Graphics2D g, Color color, double... points) {
        g.setColor(color);
        g.fill(polygon(points));
    }

    private static void stroke(Graphics2D g, Color color, float width, double... pts) {
        Path2D p = new Path2D.Double();
        p.moveTo(pts[0], pts[1]);
        for (int n = 2; n < pts.length; n += 2) p.lineTo(pts[n], pts[n + 1]);
        g.setColor(color);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
    }

    // A single copperplate illustration. The left margin is deliberately left as the title gutter.
    public static void cover(Graphics2D g) {
        if (cover == null) {
            cover = new BufferedImage(1280, 800, BufferedImage.TYPE_INT_RGB);
            Graphics2D page = cover.createGraphics();
            page.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            page.setColor(NIGHT);
            page.fillRect(0, 0, 1280, 800);
            fill(page, new Color(20, 33, 37), 0, 603, 564, 324, 556, 349, 0, 628);
            fill(page, new Color(19, 31, 35), 0, 633, 552, 356, 536, 459, 0, 732);
            Path2D plate = polygon(599, 38, 1262, 25, 1232, 650, 523, 670);
            page.setColor(CUT);
            page.fill(plate);
            Shape saved = page.getClip();
            page.clip(plate);
            Graphics2D art = (Graphics2D) page.create();
            art.translate(534, 30);
            try {
                BufferedImage frontispiece =
                        javax.imageio.ImageIO.read(
                                java.nio.file.Path.of("assets", "story", "willow-hall-at-night.png")
                                        .toFile());
                if (frontispiece == null) throw new java.io.IOException("Unreadable frontispiece");
                art.setRenderingHint(
                        RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                art.drawImage(frontispiece, -12, -43, 744, 744, null);
            } catch (java.io.IOException e) {
                paintNight(art);
            }
            art.dispose();
            page.setClip(saved);
            page.setStroke(new BasicStroke(3));
            page.setColor(new Color(148, 164, 153));
            page.draw(plate);
            stroke(page, COPPER, 2, 599, 33, 823, 29);
            stroke(page, SLATE, 1, 523, 678, 947, 665);
            page.dispose();
        }
        g.drawImage(cover, 0, 0, null);
    }

    private static void paintNight(Graphics2D a) {
        a.setPaint(
                new GradientPaint(0, 0, new Color(47, 73, 81), 700, 515, new Color(119, 143, 135)));
        a.fillRect(-20, -20, 800, 720);
        // A partly obscured moon, drawn with long dry-brush cuts.
        a.setColor(new Color(204, 198, 166));
        a.fillOval(262, 31, 161, 161);
        java.util.Random random = new java.util.Random(91);
        for (int row = 0; row < 15; row++) {
            int x = 176 + random.nextInt(172), y = 48 + row * 10;
            fill(
                    a,
                    row % 3 == 0 ? new Color(82, 110, 110) : new Color(108, 130, 123),
                    x - 70,
                    y + 3,
                    x + 80,
                    y - 4,
                    x + 170,
                    y - 3,
                    x + 118,
                    y + 1,
                    x + 30,
                    y + 5);
        }
        for (int x = 65; x < 760; x += 16) {
            int y = random.nextInt(125);
            stroke(a, new Color(168, 185, 172, 120), 1, x, y, x - 13, y + 28);
        }
        fill(
                a,
                new Color(59, 85, 87),
                0,
                358,
                60,
                293,
                112,
                289,
                171,
                236,
                203,
                248,
                237,
                215,
                303,
                261,
                390,
                217,
                512,
                275,
                603,
                199,
                697,
                241,
                760,
                232,
                760,
                460,
                0,
                460);
        // Brick chimneys, slate mansard, the study wing and the corner tower.
        Graphics2D house = (Graphics2D) a.create();
        house.translate(133, 141);
        house.shear(0, -.115);
        facade(house);
        house.dispose();
        fill(a, new Color(66, 85, 84), -10, 534, 333, 498, 747, 468, 767, 665, -20, 680);
        fill(
                a,
                new Color(96, 112, 103),
                180,
                665,
                317,
                566,
                410,
                532,
                312,
                587,
                278,
                624,
                403,
                573,
                356,
                610,
                285,
                665);
        fill(
                a,
                new Color(175, 150, 107),
                340,
                563,
                405,
                531,
                375,
                551,
                372,
                556,
                357,
                558,
                343,
                570,
                329,
                573);
        fill(
                a,
                new Color(131, 134, 109),
                298,
                603,
                332,
                577,
                322,
                590,
                355,
                578,
                341,
                588,
                302,
                608);
        for (int i = 0; i < 91; i++) {
            int y = 484 + random.nextInt(181), x = random.nextInt(750), w = 1 + random.nextInt(32);
            stroke(a, new Color(29, 51, 56, 110), i % 4 == 0 ? 2f : 1f, x, y, x + w, y - 2);
        }
        // Perspective railing, with an open break along the drive.
        for (int x = 390; x < 750; x += 20) {
            int y = 533 - (x - 390) / 8, height = 48 + (x - 390) / 17;
            fill(
                    a,
                    CUT,
                    x - 2,
                    y,
                    x - 1,
                    y - height,
                    x - 4,
                    y - height - 2,
                    x,
                    y - height - 11,
                    x + 4,
                    y - height - 3,
                    x + 2,
                    y - height,
                    x + 3,
                    y);
        }
        stroke(a, CUT, 4, 388, 499, 750, 449);
        stroke(a, CUT, 3, 390, 522, 750, 473);
        foreground(a);
        // Fine diagonal rain picks up points of window light against the silhouette.
        for (int n = 0; n < 190; n++) {
            int x = random.nextInt(770), y = random.nextInt(680);
            if (x > 124 && x < 560 && y > 180 && y < 485 && n % 4 != 0) continue;
            int len = 7 + random.nextInt(31);
            stroke(
                    a,
                    new Color(211, 219, 195, n % 6 == 0 ? 105 : 32),
                    1,
                    x,
                    y,
                    x - len * .42,
                    y + len);
        }
    }

    private static void facade(Graphics2D a) {
        Color stone = new Color(131, 143, 131),
                stoneShade = new Color(75, 99, 99),
                trim = new Color(173, 176, 151);
        // Rear gable is seen past the main wing.
        fill(a, stoneShade, 312, 162, 421, 108, 500, 158, 500, 335, 309, 348);
        fill(a, CUT, 306, 164, 416, 94, 503, 149, 503, 166, 416, 122, 327, 171);
        stroke(a, MIST, 3, 326, 155, 417, 102, 498, 150);
        window(a, 427, 181, 27, 59, false);
        window(a, 466, 182, 23, 58, false);
        // Chimney caps each have an exposed light edge and a deep soot shadow.
        for (int x : new int[] {87, 226}) {
            fill(a, CUT, x, 59, x, -8, x + 19, -8, x + 19, 60);
            fill(a, stoneShade, x + 1, -8, x + 8, -8, x + 8, 59, x + 1, 59);
            fill(a, trim, x - 3, -12, x + 20, -12, x + 22, -7, x - 2, -6);
            stroke(a, CUT, 2, x + 3, 4, x + 15, 4);
        }
        fill(a, stone, 10, 131, 311, 130, 311, 359, 10, 359);
        fill(a, stoneShade, 311, 130, 356, 158, 356, 365, 311, 359);
        fill(a, CUT, 0, 132, 27, 58, 51, 36, 281, 36, 300, 59, 324, 132);
        fill(a, SLATE, 14, 123, 38, 60, 55, 42, 276, 42, 291, 60, 308, 123);
        // Hatching follows the slope and is cropped at each flashing.
        for (int i = 0; i < 28; i++) {
            int x = 40 + i * 9;
            stroke(a, new Color(32, 54, 61), 1, x, 63, x - 12, 114);
        }
        stroke(a, MIST, 2, 54, 42, 276, 42, 287, 53);
        for (int x : new int[] {83, 187}) {
            fill(a, CUT, x - 18, 104, x - 18, 76, x, 55, x + 20, 76, x + 19, 106);
            fill(a, trim, x - 13, 103, x - 13, 78, x, 65, x + 14, 78, x + 13, 103);
            a.setColor(SLATE);
            a.fillRect(x - 8, 78, 17, 23);
            stroke(a, CUT, 2, x, 77, x, 103);
            stroke(a, MIST, 2, x - 20, 75, x, 55, x + 20, 75);
        }
        fill(a, CUT, 2, 124, 319, 124, 322, 137, 10, 141);
        stroke(a, trim, 3, 6, 125, 313, 125);
        // Lower masonry courses fade into the broad shadow of the portico.
        for (int y = 151; y < 353; y += 15) {
            stroke(a, new Color(81, 101, 98), 1, 13, y, 312, y);
            for (int x = 20 + ((y / 15) % 2) * 18; x < 310; x += 38)
                stroke(a, stoneShade, 1, x, y, x, y + 9);
        }
        for (int x : new int[] {31, 110, 204, 267}) {
            window(a, x, 156, x == 267 ? 27 : 35, 58, false);
        }
        fill(a, CUT, 6, 226, 314, 226, 315, 232, 11, 235);
        stroke(a, trim, 3, 11, 225, 313, 225);
        window(a, 28, 244, 44, 71, false);
        window(a, 222, 242, 43, 73, true);
        // Columned entrance with neoclassical broken pediment.
        fill(a, CUT, 74, 255, 142, 208, 210, 253, 202, 267, 78, 267);
        fill(a, trim, 80, 250, 142, 212, 201, 251, 193, 250, 142, 221, 89, 254);
        stroke(a, stoneShade, 3, 91, 251, 141, 226, 188, 250);
        a.setColor(CUT);
        a.fillRect(95, 266, 91, 91);
        for (int x : new int[] {86, 174}) {
            fill(a, trim, x, 267, x + 15, 267, x + 12, 344, x + 2, 345);
            fill(a, stoneShade, x + 8, 269, x + 15, 267, x + 12, 344, x + 8, 345);
            a.setColor(stone);
            a.fillRect(x - 2, 260, 20, 7);
            a.fillRect(x - 2, 345, 20, 8);
            stroke(a, CUT, 1, x + 4, 273, x + 4, 341);
        }
        window(a, 116, 273, 45, 78, true);
        for (int i = 0; i < 5; i++) {
            int y = 351 + i * 5;
            fill(
                    a,
                    i % 2 == 0 ? trim : stoneShade,
                    78 - i * 6,
                    y,
                    194 + i * 6,
                    y,
                    198 + i * 6,
                    y + 5,
                    73 - i * 6,
                    y + 5);
        }
        // A tapered bay tower cuts the roofline; facets face different portions of the sky.
        fill(a, CUT, 271, 130, 286, 42, 306, 0, 310, -21, 314, 0, 336, 42, 353, 130);
        fill(a, SLATE, 276, 126, 290, 43, 308, 4, 300, 122);
        fill(a, stoneShade, 301, 122, 310, 8, 316, 47, 327, 123);
        stroke(a, trim, 2, 274, 125, 290, 42, 306, 2);
        a.setColor(CUT);
        a.fillRect(307, -26, 3, 14);
        a.fillOval(305, -29, 7, 7);
        fill(a, stone, 274, 127, 303, 124, 303, 359, 275, 354);
        fill(a, stoneShade, 303, 124, 349, 130, 347, 355, 303, 359);
        stroke(a, trim, 4, 272, 127, 302, 123, 350, 129);
        for (int y : new int[] {152, 242}) {
            window(a, 280, y, 16, 48, false);
            window(a, 312, y + 2, 22, 47, false);
        }
        stroke(a, CUT, 4, 272, 226, 302, 223, 350, 229);
    }

    private static void window(Graphics2D a, int x, int y, int w, int h, boolean lit) {
        Graphics2D g = (Graphics2D) a.create();
        g.translate(x, y);
        Shape window = new RoundRectangle2D.Double(0, 0, w, h, w, w * .85);
        g.setColor(CUT);
        g.fill(window);
        g.fillRect(0, h / 2, w, h - h / 2);
        g.setColor(lit ? LAMP : SLATE);
        g.fillArc(4, 5, w - 8, w - 8, 0, 180);
        g.fillRect(4, 5 + (w - 8) / 2, w - 8, h - 9 - (w - 8) / 2);
        fill(g, lit ? COPPER : CUT, 4, 9, w * .43, 8, w * .26, h * .63, 4, h - 4);
        fill(g, lit ? COPPER : CUT, w - 4, 9, w * .63, 8, w * .78, h * .61, w - 4, h - 4);
        stroke(g, CUT, 2, w / 2, 5, w / 2, h);
        stroke(g, CUT, 2, 2, h * .43, w - 2, h * .43);
        stroke(g, MIST, 2, -3, h + 1, w + 3, h + 1);
        stroke(g, new Color(211, 204, 166), 1, 0, h * .47, 0, w * .5, 2, w * .26, 7, 4);
        g.dispose();
    }

    private static void foreground(Graphics2D a) {
        // Willow limbs. Shape, rather than repeated strokes, gives them weight.
        fill(
                a, CUT, 743, -20, 691, -20, 686, 36, 663, 83, 619, 109, 574, 125, 541, 155, 590,
                131, 631, 122, 667, 110, 643, 146, 634, 175, 672, 134, 699, 88, 720, 67, 735, 51);
        fill(
                a, CUT, 708, -12, 667, -12, 626, 25, 576, 39, 549, 70, 579, 50, 630, 41, 663, 20,
                646, 52, 602, 84, 644, 68, 681, 41);
        for (int i = 0; i < 14; i++) {
            int x = 573 + (i * 17) % 108, y = 110 - (x - 574) / 3;
            stroke(a, CUT, 1.8f, x, y, x - 8, y + 18, x - 12, y + 43 + (i * 11) % 35);
        }
        // Grant in profile, shoulders turned towards the study. Reserve a thin rim light.
        fill(
                a, CUT, -12, 671, 0, 485, 64, 445, 110, 426, 120, 415, 119, 395, 107, 381, 101, 363,
                77, 361, 67, 356, 73, 349, 103, 337, 111, 308, 117, 297, 131, 291, 153, 295, 169,
                292, 178, 297, 190, 325, 208, 330, 218, 337, 215, 343, 183, 350, 178, 365, 186, 380,
                178, 386, 176, 402, 168, 408, 177, 422, 190, 425, 201, 440, 215, 449, 228, 477, 245,
                557, 258, 607, 275, 675);
        fill(
                a,
                new Color(41, 62, 66),
                77,
                350,
                107,
                339,
                117,
                315,
                122,
                301,
                135,
                298,
                154,
                302,
                168,
                298,
                174,
                301,
                181,
                324,
                165,
                316,
                150,
                319,
                136,
                315,
                122,
                330,
                117,
                340);
        fill(
                a,
                new Color(81, 100, 96),
                72,
                353,
                113,
                343,
                160,
                334,
                187,
                330,
                211,
                336,
                191,
                337,
                143,
                341,
                105,
                352);
        fill(a, SLATE, 174, 350, 181, 350, 177, 366, 183, 380, 177, 379, 170, 368);
        fill(a, SLATE, 99, 438, 122, 413, 153, 410, 177, 421, 136, 427, 99, 457, 84, 466);
        fill(
                a,
                new Color(36, 54, 60),
                93,
                449,
                133,
                431,
                160,
                426,
                130,
                449,
                152,
                448,
                123,
                468,
                106,
                512,
                106,
                469,
                57,
                506);
        fill(
                a,
                new Color(45, 64, 67),
                183,
                430,
                198,
                442,
                215,
                460,
                238,
                547,
                211,
                490,
                196,
                473,
                190,
                445);
        for (int n = 0; n < 9; n++)
            stroke(
                    a,
                    new Color(89, 104, 99),
                    1,
                    128 + n * 3,
                    420 - n / 2,
                    113 + n * 2,
                    432 - n / 2);
        for (int n = 0; n < 10; n++)
            stroke(a, new Color(57, 77, 79), 1, 204 + n, 465 + n * 3, 218 + n, 510 + n * 3);
        fill(
                a, CUT, 592, 650, 610, 579, 629, 543, 619, 593, 645, 544, 639, 587, 668, 553, 657,
                589, 691, 545, 684, 578, 708, 532, 699, 596, 729, 563, 750, 554, 780, 675);
    }

    public static void cup(Graphics2D g, int x, int y, int size) {
        Graphics2D q = (Graphics2D) g.create();
        q.translate(x, y);
        q.scale(size / 120.0, size / 120.0);
        q.rotate(-.1, 60, 64);
        q.setColor(new Color(6, 13, 17));
        q.fillOval(1, 78, 118, 15);
        q.setColor(new Color(145, 155, 143));
        q.fillOval(2, 70, 111, 18);
        q.setColor(CUT);
        q.setStroke(new BasicStroke(2));
        q.drawOval(10, 73, 94, 10);
        Path2D handle = new Path2D.Double();
        handle.moveTo(82, 41);
        handle.curveTo(111, 21, 115, 66, 84, 66);
        q.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        q.setColor(PAPER);
        q.draw(handle);
        Path2D china = new Path2D.Double();
        china.moveTo(15, 33);
        china.curveTo(18, 57, 27, 72, 46, 76);
        china.quadTo(57, 81, 71, 74);
        china.curveTo(83, 66, 90, 49, 93, 32);
        china.closePath();
        q.fill(china);
        Shape prior = q.getClip();
        q.clip(china);
        fill(q, MIST, 12, 40, 31, 45, 35, 63, 45, 73, 59, 76, 53, 83, 5, 81);
        for (int i = 0; i < 5; i++)
            stroke(q, SLATE, 1, 20 + i * 3, 47 + i * 3, 31 + i * 3, 64 + i * 2);
        q.setClip(prior);
        q.setColor(SLATE);
        q.setStroke(new BasicStroke(2));
        q.drawArc(15, 23, 78, 21, 181, 178);
        q.setColor(PAPER);
        q.fillOval(15, 23, 78, 17);
        q.setColor(new Color(85, 65, 57));
        q.fillOval(20, 26, 68, 11);
        stroke(q, COPPER, 1, 62, 40, 56, 52, 59, 56, 50, 70);
        q.dispose();
    }
}
