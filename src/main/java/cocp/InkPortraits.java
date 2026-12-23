package cocp;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Relief-print character plates. All paths are drawn in the same 220 by 268 coordinate space. */
public final class InkPortraits {
    private static final Color INK = new Color(0x19282D);
    private static final Color PAPER = new Color(0xF2E2C5);
    private static final Color SLATE = new Color(0x4D6467);
    private static final Color SILVER = new Color(0xD2CDAD);
    private static final Color RUST = new Color(0xAC6652);
    private static final Color NIGHT = new Color(0x283B43);
    private static final Map<String, Shape> PATHS = new HashMap<>();
    private static final Map<String, BufferedImage> IMAGES = new HashMap<>();

    private enum Cast {
        EMMA(0xD4A183, 0x9B5E52, 0x697F80, 0x834F53, .94, 1.00, -4),
        FRANK(0xB9846B, 0x7E5249, 0xB48B71, 0x384F59, 1.06, 1.05, 2),
        MARTHA(0xDBB59D, 0xA77C70, 0x688184, 0x675963, .99, .97, -6),
        ROSA(0xC89073, 0x956159, 0xA48372, 0x617779, 1.08, .95, 5),
        PETER(0xBA8C70, 0x896659, 0x829393, 0x716659, .97, 1.06, 1),
        TOM(0xD3A284, 0xA77668, 0x899E96, 0x735C52, .87, .94, -5),
        LUCY(0xA67560, 0x755253, 0xAD9982, 0x516670, .95, .98, 3),
        SHAW(0xB98468, 0x845947, 0x8FA29A, 0xB8BAA8, .91, 1.05, 0),
        GRANT(0xBF937D, 0x926554, 0xA3977F, 0x52666A, 1.03, 1.04, -4),
        DANIEL(0xC49D80, 0x987763, 0x798889, 0x675849, 1.02, 1.05, 2);
        final Color skin, shadow, background, cloth;
        final double sx, sy, tilt;

        Cast(int skin, int shadow, int backdrop, int cloth, double sx, double sy, double tilt) {
            this.skin = new Color(skin);
            this.shadow = new Color(shadow);
            this.background = new Color(backdrop);
            this.cloth = new Color(cloth);
            this.sx = sx;
            this.sy = sy;
            this.tilt = tilt;
        }

        static Cast from(String name) {
            String s = name.toLowerCase(Locale.ROOT);
            for (Cast c : values()) if (s.contains(c.name().toLowerCase(Locale.ROOT))) return c;
            return s.contains("nina") ? SHAW : GRANT;
        }

        boolean older() {
            return this == MARTHA || this == PETER || this == DANIEL || this == FRANK;
        }
    }

    private InkPortraits() {}

    public static synchronized BufferedImage portrait(String name, int width, int height) {
        if (width < 1 || height < 1)
            throw new IllegalArgumentException("Portrait dimensions must be positive");
        Cast person = Cast.from(name == null ? "Grant" : name);
        String key = person.name() + "/" + width + "/" + height;
        return IMAGES.computeIfAbsent(
                key,
                k ->
                        person == Cast.DANIEL
                                ? drawFamily(person, width, height)
                                : drawFamily(person, width, height));
    }

    public static synchronized BufferedImage familyPortrait(String name, int width, int height) {
        if (width < 1 || height < 1)
            throw new IllegalArgumentException("Portrait dimensions must be positive");
        Cast person = Cast.from(name == null ? "Daniel" : name);
        String key = "family/" + person.name() + "/" + width + "/" + height;
        return IMAGES.computeIfAbsent(key, k -> drawFamily(person, width, height));
    }

    private static BufferedImage drawFamily(Cast c, int w, int h) {
        BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = im.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(c.background);
            g.fillRect(0, 0, w, h);
            double scale = Math.min(w / 182., h / 248.);
            g.translate(w * .5 - 110 * scale, h * .5 - 132 * scale);
            g.scale(scale, scale);
            fill(g, new Color(255, 241, 205, 28), "M -900 -400 L 195 -400 L 34 670 L -900 670 Z");
            g.setColor(new Color(27, 39, 41, 25));
            g.setStroke(new BasicStroke(.75f));
            for (int i = 0; i <= 180; i += 4) g.draw(new Line2D.Double(168 + i, -100, 76 + i, 320));
            shoulders(g, c);
            g.rotate(Math.toRadians(c.tilt), 110, 163);
            g.translate(112, 143);
            g.scale(c.sx, c.sy);
            g.translate(-112, -143);
            head(g, c);
            face(g, c);
            hair(g, c);
            detail(g, c);
        } finally {
            g.dispose();
        }
        return im;
    }

    private static void shoulders(Graphics2D g, Cast c) {
        String coat =
                "M -18 311 Q -9 236 18 221 Q 41 211 76 196 L 92 182 L 132 181 L 149 195 Q 178 204 196 216 Q 218 228 242 309 Z";
        plate(g, c.cloth, coat, 2.5f);
        fill(
                g,
                INK,
                "M -18 311 Q -2 241 22 222 L 50 212 Q 27 246 27 278 L 42 254 L 33 310 Z M 179 209 Q 210 215 221 253 L 239 310 L 203 310 L 203 272 L 192 233 Z");
        plate(
                g,
                c.skin,
                "M 86 154 L 131 155 Q 122 184 135 198 L 122 225 L 86 208 L 78 199 Q 93 188 86 154 Z",
                1.6f);
        fill(g, c.shadow, "M 86 157 L 129 158 L 128 182 Q 117 199 88 199 Z");
        switch (c) {
            case FRANK, GRANT, DANIEL -> {
                plate(
                        g,
                        PAPER,
                        "M 85 190 L 106 205 L 130 185 L 142 197 L 114 258 L 78 206 Z",
                        1.8f);
                fill(
                        g,
                        INK,
                        "M 101 207 L 111 203 L 118 208 L 113 218 L 120 247 L 111 265 L 101 239 L 106 219 Z");
                plate(
                        g,
                        c.cloth.brighter(),
                        "M 76 192 L 88 184 L 111 260 L 65 231 L 77 219 L 62 217 Z M 132 185 L 151 195 L 164 218 L 144 219 L 153 227 L 112 262 Z",
                        1.8f);
                line(g, INK, 1.1f, "M 159 244 L 183 238 M 62 267 L 51 282");
                if (c == Cast.GRANT) plate(g, SLATE, "M 36 216 L 65 203 L 67 211 L 38 223 Z", 1);
            }
            case MARTHA -> {
                plate(
                        g,
                        NIGHT,
                        "M 77 185 Q 93 210 116 209 L 134 183 L 151 197 Q 132 223 108 234 Q 87 224 62 207 Z",
                        2);
                for (int i = 0; i < 14; i++) {
                    double u = i / 13.;
                    double x = 71 + 69 * u, y = 201 + 19 * Math.sin(u * Math.PI);
                    g.setColor(SILVER);
                    g.fill(new Ellipse2D.Double(x, y, 3.8, 4.2));
                }
                plate(g, SILVER, "M 110 224 L 119 231 L 111 242 L 103 233 Z", 1.5f);
                fill(g, SLATE, "M 110 227 L 115 231 L 111 237 L 106 233 Z");
            }
            case ROSA, LUCY -> {
                plate(
                        g,
                        PAPER,
                        "M 65 200 L 76 193 L 87 220 Q 109 229 137 218 L 148 193 L 159 201 L 149 238 L 150 295 L 74 295 L 75 238 Z",
                        1.7f);
                line(g, SLATE, 1.3f, "M 86 238 Q 109 245 138 235 M 89 243 Q 109 249 136 241");
                if (c == Cast.LUCY) {
                    plate(
                            g,
                            SILVER,
                            "M 82 190 L 107 208 L 95 222 L 75 197 Z M 135 187 L 144 197 L 121 220 L 111 206 Z",
                            1.4f);
                }
            }
            case TOM -> {
                plate(
                        g,
                        PAPER,
                        "M 77 190 L 107 207 L 134 188 L 147 201 L 113 241 L 70 201 Z",
                        1.4f);
                plate(g, RUST, "M 68 198 L 111 238 L 146 198 L 152 201 L 113 250 L 61 202 Z", 1.6f);
                line(g, INK, 1, "M 39 238 L 49 253 M 166 235 L 158 247");
            }
            case SHAW, EMMA, PETER -> {
                plate(
                        g,
                        c == Cast.SHAW ? NIGHT : PAPER,
                        "M 78 191 L 108 206 L 132 187 L 149 198 L 110 250 L 71 205 Z",
                        1.8f);
                plate(
                        g,
                        c.cloth.brighter(),
                        "M 78 187 L 108 247 L 61 219 L 68 209 L 58 207 Z M 137 185 L 157 203 L 146 213 L 151 221 L 110 249 Z",
                        1.8f);
                if (c == Cast.EMMA) {
                    fill(
                            g,
                            INK,
                            "M 104 206 L 114 204 L 121 214 L 114 219 L 119 237 L 109 230 L 104 220 L 89 221 L 91 209 Z");
                }
                if (c == Cast.SHAW) {
                    line(g, INK, 2, "M 152 231 L 171 227 M 160 229 L 158 210");
                }
            }
        }
    }

    private static void head(Graphics2D g, Cast c) {
        if (c == Cast.EMMA || c == Cast.LUCY)
            plate(
                    g,
                    INK,
                    "M 48 136 Q 37 89 59 52 Q 83 19 126 32 Q 166 37 170 81 Q 168 140 177 170 L 152 166 L 155 181 L 137 173 L 111 183 L 64 172 L 44 151 Z",
                    2);
        if (c == Cast.MARTHA || c == Cast.SHAW || c == Cast.ROSA)
            plate(
                    g,
                    c == Cast.MARTHA ? SILVER : INK,
                    "M 67 67 Q 37 55 31 87 Q 21 117 48 126 Q 67 136 78 110 Z",
                    2.4f);
        String outline =
                "M 61 107 Q 54 72 74 54 Q 95 33 126 43 Q 159 48 161 74 Q 163 89 155 103 Q 154 122 149 140 L 143 157 Q 134 174 119 181 Q 111 185 100 179 Q 84 172 73 157 L 63 140 Q 53 144 48 131 Q 42 117 45 109 Q 48 100 61 107 Z";
        plate(g, c.skin, outline, 2.3f);
        fill(
                g,
                c.shadow,
                "M 63 86 Q 67 79 79 73 Q 73 93 79 111 L 88 132 L 82 145 Q 89 164 109 177 Q 98 177 87 168 Q 74 158 64 138 Q 57 143 51 132 Q 42 116 48 110 Q 54 105 62 113 Z");
        fill(
                g,
                c.shadow,
                "M 125 89 Q 141 82 153 90 L 151 101 Q 146 97 137 100 L 132 104 Z M 85 94 Q 97 87 111 92 L 114 104 L 107 102 Q 95 101 88 109 Z");
        fill(
                g,
                new Color(255, 237, 202, 70),
                "M 102 74 Q 117 62 137 66 L 140 80 Q 128 78 110 86 Z M 131 114 L 146 109 Q 146 118 136 125 L 130 127 Z");
        line(
                g,
                INK,
                1.4f,
                "M 50 114 Q 56 109 62 118 L 61 130 M 53 120 Q 57 119 58 125 M 53 132 Q 58 137 61 134");
    }

    private static void face(Graphics2D g, Cast c) {
        boolean tender = c == Cast.MARTHA || c == Cast.ROSA;
        fill(
                g,
                INK,
                tender
                        ? "M 84 96 Q 94 88 108 93 L 111 96 Q 97 93 86 99 Z M 131 92 Q 144 85 152 89 L 151 93 Q 143 90 132 95 Z"
                        : "M 83 94 Q 96 87 109 93 L 112 99 Q 99 93 85 98 Z M 131 94 Q 141 86 153 88 L 151 93 L 133 97 Z");
        if (c == Cast.MARTHA) {
            line(g, INK, 1.9f, "M 88 107 Q 99 102 109 106 M 133 102 Q 143 98 150 102");
        } else {
            plate(
                    g,
                    PAPER,
                    "M 87 107 Q 97 99 109 106 Q 101 113 92 110 Z M 132 103 Q 140 96 150 101 Q 145 108 136 107 Z",
                    1.4f);
            g.setColor(INK);
            g.fillOval(98, 102, 5, 8);
            g.fillOval(141, 98, 5, 8);
            line(g, INK, .9f, "M 88 104 Q 96 98 106 101 M 134 99 Q 141 94 147 97");
        }
        fill(
                g,
                c.shadow,
                "M 116 103 Q 119 118 111 129 Q 111 135 120 137 L 130 132 L 127 128 L 117 129 Z");
        line(
                g,
                INK,
                1.6f,
                "M 121 101 Q 121 114 127 124 Q 132 130 126 132 M 122 134 Q 118 132 116 134 M 112 132 Q 109 131 111 128");
        line(g, c.shadow.darker(), .9f, "M 131 139 Q 138 143 138 147 M 118 137 L 118 142");
        if (c == Cast.FRANK || c == Cast.GRANT) {
            fill(
                    g,
                    INK,
                    "M 102 149 Q 111 143 119 145 Q 125 140 133 144 L 138 148 L 128 148 L 120 150 L 108 151 L 99 154 Z");
            line(g, INK, 1.3f, "M 106 156 Q 118 157 129 152");
        } else {
            fill(
                    g,
                    c.shadow.darker(),
                    tender
                            ? "M 101 151 Q 109 149 117 149 Q 123 146 129 147 L 138 148 Q 131 151 123 152 Q 113 156 104 154 Z"
                            : "M 101 151 Q 109 145 117 146 Q 121 143 127 145 L 137 146 Q 129 150 122 151 Q 110 156 101 151 Z");
            line(g, INK, 1.2f, "M 101 152 Q 112 152 119 149 L 126 149 L 136 146");
        }
        line(g, c.shadow.darker(), 1.3f, "M 110 161 Q 116 163 125 160");
        if (c.older()) {
            line(
                    g,
                    c.shadow.darker(),
                    1.15f,
                    "M 88 114 Q 101 119 109 111 M 135 110 Q 140 113 147 108 M 105 134 Q 97 140 96 150 M 133 134 Q 140 139 141 146 M 78 130 L 81 138 M 115 173 L 123 170");
            if (c == Cast.MARTHA || c == Cast.PETER)
                line(
                        g,
                        c.shadow.darker(),
                        1,
                        "M 85 84 Q 99 78 112 81 M 100 75 Q 113 72 125 73 M 88 119 L 97 122 M 90 123 L 96 125 M 96 153 L 100 162 M 137 149 L 132 155");
        }
    }

    private static void hair(Graphics2D g, Cast c) {
        switch (c) {
            case EMMA -> {
                plate(
                        g,
                        INK,
                        "M 57 119 Q 43 108 49 81 Q 48 57 69 42 Q 89 27 111 32 Q 132 28 148 45 Q 171 59 162 87 Q 153 77 146 64 Q 124 86 96 87 L 109 77 Q 92 90 76 90 L 65 119 L 61 108 Z",
                        2);
                line(
                        g,
                        SLATE,
                        2.2f,
                        "M 55 85 Q 63 56 87 46 M 66 80 Q 79 62 99 54 M 92 72 Q 122 58 134 45 M 148 55 Q 159 65 159 78");
            }
            case FRANK, DANIEL -> {
                plate(
                        g,
                        INK,
                        "M 60 119 Q 47 112 49 87 L 50 71 Q 46 56 62 44 Q 75 31 94 32 Q 112 23 134 32 Q 159 38 164 55 Q 169 64 157 81 Q 149 72 142 58 Q 119 67 103 62 Q 87 59 77 70 L 71 86 L 66 89 L 66 117 Z",
                        2);
                plate(
                        g,
                        c == Cast.DANIEL ? SILVER : SLATE,
                        "M 52 70 Q 59 51 77 46 Q 69 62 65 89 L 61 106 L 58 90 Z",
                        1);
                line(
                        g,
                        SLATE,
                        1.7f,
                        "M 76 49 Q 98 32 120 36 M 84 54 Q 113 36 137 42 M 101 55 Q 128 45 147 50");
            }
            case MARTHA -> {
                plate(
                        g,
                        SILVER,
                        "M 57 117 Q 42 113 40 91 Q 34 77 46 63 Q 43 48 64 42 Q 69 29 89 28 Q 108 17 125 29 Q 146 28 151 40 Q 169 44 163 60 Q 165 73 152 78 Q 144 65 135 60 Q 122 74 109 77 L 113 68 Q 93 84 78 85 Q 76 102 63 114 L 63 102 Z",
                        2.4f);
                line(
                        g,
                        SLATE,
                        1.65f,
                        "M 47 89 Q 45 73 62 66 Q 49 81 53 97 M 65 67 Q 71 49 97 40 M 78 73 Q 93 64 105 50 M 100 66 Q 119 55 127 40 M 139 44 Q 155 48 155 62");
                g.setColor(PAPER);
                g.fillOval(59, 139, 6, 8);
            }
            case ROSA -> {
                plate(
                        g,
                        INK,
                        "M 57 114 Q 44 107 42 88 Q 37 66 54 50 Q 72 32 94 33 Q 129 26 148 44 Q 163 56 161 78 Q 145 66 136 57 Q 112 75 84 82 L 69 106 L 65 112 Z",
                        2);
                plate(
                        g,
                        PAPER,
                        "M 40 88 Q 33 68 43 47 Q 67 29 105 26 Q 127 25 148 41 L 154 52 Q 132 44 111 47 Q 76 50 47 77 Z",
                        2);
                line(
                        g,
                        SLATE,
                        1.3f,
                        "M 48 54 Q 65 38 87 38 M 57 57 Q 82 38 110 37 M 129 36 L 141 41");
            }
            case TOM -> {
                plate(
                        g,
                        INK,
                        "M 59 117 L 44 98 L 49 88 L 36 82 L 53 70 L 45 64 L 63 55 L 59 45 L 78 46 L 83 31 L 100 36 L 111 25 L 124 34 L 138 30 L 147 42 Q 169 49 162 73 L 151 68 L 153 81 L 138 75 L 140 86 L 123 77 L 108 85 L 111 70 L 89 90 L 86 79 L 75 98 L 71 90 L 64 114 Z",
                        2);
                line(
                        g,
                        SLATE,
                        1.8f,
                        "M 59 74 L 83 55 M 77 69 L 98 49 M 110 62 L 122 49 M 133 54 L 144 60");
            }
            case LUCY, SHAW -> {
                plate(
                        g,
                        INK,
                        "M 60 117 Q 45 107 48 86 Q 40 61 61 44 Q 78 24 103 30 Q 137 21 155 46 Q 167 58 161 81 L 147 62 Q 124 68 106 53 Q 96 76 76 86 L 68 107 L 66 116 Z",
                        2.4f);
                line(
                        g,
                        SLATE,
                        1.8f,
                        "M 56 83 Q 62 63 80 47 M 67 81 Q 85 64 97 44 M 111 40 Q 127 54 148 54");
                if (c == Cast.LUCY) {
                    plate(g, PAPER, "M 49 66 L 48 52 L 71 32 L 101 24 L 117 30 L 83 38 Z", 1.7f);
                }
            }
            case PETER, GRANT -> {
                fill(g, INK, "M 49 75 L 72 74 L 66 114 L 60 116 L 57 105 L 47 108 Z");
                if (c == Cast.PETER) {
                    plate(
                            g,
                            SLATE,
                            "M 37 73 Q 43 46 78 35 Q 112 24 148 38 Q 161 46 165 58 L 153 73 L 84 86 L 58 93 L 40 88 Z",
                            2.4f);
                    plate(
                            g,
                            INK,
                            "M 52 85 Q 105 62 165 57 Q 178 56 184 64 Q 169 74 146 76 L 78 84 L 60 94 Z",
                            1.6f);
                    line(g, SILVER, 1.25f, "M 49 69 Q 70 47 100 40 M 78 59 Q 100 44 122 43");
                } else {
                    plate(
                            g,
                            c.cloth,
                            "M 49 73 L 61 39 Q 64 28 78 30 L 98 36 L 125 25 Q 141 22 147 38 L 158 69 Z",
                            2.5f);
                    fill(g, INK, "M 53 62 Q 108 72 151 54 L 154 66 Q 99 82 49 72 Z");
                    plate(
                            g,
                            c.cloth,
                            "M 25 64 Q 70 78 113 67 Q 145 64 169 55 L 188 56 Q 179 68 135 78 Q 76 96 29 78 Q 22 74 25 64 Z",
                            2.2f);
                }
            }
        }
    }

    private static void detail(Graphics2D g, Cast c) {
        if (c == Cast.SHAW || c == Cast.DANIEL) {
            line(
                    g,
                    INK,
                    2.8f,
                    "M 64 100 L 84 102 Q 93 97 110 100 L 113 104 Q 110 117 98 118 Q 84 119 83 106 L 82 103 M 113 103 Q 122 96 130 99 M 130 99 Q 140 95 154 96 Q 156 107 146 111 Q 132 114 130 104 Z");
        }
        if (c == Cast.PETER) {
            for (int i = 0; i < 12; i++) {
                int x = 80 + i * 4, y = 149 + (int) (14 * Math.sin(Math.PI * (i + 1) / 14));
                g.setColor(c.shadow.darker());
                g.drawLine(x, y, x - 1, y + 3);
            }
        }
        if (c == Cast.TOM || c == Cast.LUCY) {
            g.setColor(c.shadow.darker());
            for (int i = 0; i < 7; i++) {
                int x = 88 + i * 3, y = 116 + (i * 7) % 5;
                g.fillOval(x, y, 1, 1);
            }
        }
    }

    private static void plate(Graphics2D g, Color fill, String data, float width) {
        fill(g, fill, data);
        line(g, INK, width, data);
    }

    private static void fill(Graphics2D g, Color color, String data) {
        g.setColor(color);
        g.fill(shape(data));
    }

    private static void line(Graphics2D g, Color color, float width, String data) {
        g.setColor(color);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape(data));
    }

    private static Shape shape(String path) {
        return PATHS.computeIfAbsent(path, InkPortraits::parse);
    }

    private static Shape parse(String data) {
        Path2D.Double p = new Path2D.Double();
        String[] parts = data.split(" ");
        int i = 0;
        while (i < parts.length) {
            String op = parts[i++];
            switch (op) {
                case "M" -> {
                    p.moveTo(number(parts, i), number(parts, i + 1));
                    i += 2;
                }
                case "L" -> {
                    p.lineTo(number(parts, i), number(parts, i + 1));
                    i += 2;
                }
                case "Q" -> {
                    p.quadTo(
                            number(parts, i),
                            number(parts, i + 1),
                            number(parts, i + 2),
                            number(parts, i + 3));
                    i += 4;
                }
                case "Z" -> p.closePath();
                default -> throw new IllegalArgumentException("Unexpected drawing command " + op);
            }
        }
        return p;
    }

    private static double number(String[] parts, int index) {
        return Double.parseDouble(parts[index]);
    }
}
