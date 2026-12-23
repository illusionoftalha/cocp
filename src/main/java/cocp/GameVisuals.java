package cocp;


import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

/** Presentation only. Evidence and actual circuit state are supplied by the engine. */
public final class GameVisuals {
    public record State(
            double x,
            double z,
            double yaw,
            double pitch,
            long time,
            boolean[] found,
            boolean[] recovered,
            boolean[] talked,
            boolean started,
            boolean paused,
            boolean solved,
            boolean board,
            boolean inspect,
            boolean minimap,
            boolean resetPrompt,
            int held,
            int wrong,
            int progress,
            int quality,
            int boardTab,
            String target,
            int targetKind,
            String message,
            String fault,
            Map<String, Boolean> actual) {}

    private record Button(String id, int x, int y, int w, int h) {}

    private java.awt.image.VolatileImage displaySurface;
    private final SceneRenderer world, viewer;
    private final InterviewSystem interviews;
    private final EvidenceExamination examinations;
    private final AccusationShowdown showdown;
    private final BufferedImage[] thumbnails = new BufferedImage[6];
    private final String[] titles, reports, names;
    private final java.util.List<Button> buttons = new ArrayList<>();
    private int mouseX = -1, mouseY = -1;
    private double specimenTurn = .65;
    private boolean evidenceChoices, lineFull, skipNextLine;
    private String dialogueKey = "";
    private long lineStarted;
    private HouseDiscovery house = new HouseDiscovery();
    private Witnesses witnesses = new Witnesses(house);

    public void witnesses(Witnesses value) {
        witnesses = value;
    }

    private double[][] lastSeen = house.sightings;
    private long stairCutUntil;

    public void house(HouseDiscovery value) {
        house = value;
        lastSeen = house.sightings;
    }

    public void stairCut(long until) {
        stairCutUntil = until;
    }

    public void resetSightings() {
        for (double[] seen : lastSeen) Arrays.fill(seen, -1);
    }

    private BufferedImage previousPanel;
    private boolean captureMode;

    public void captureMode(boolean value) {
        captureMode = value;
    }

    private String panelMode = "";
    private long panelChanged;

    public void evidenceChoices(boolean on) {
        evidenceChoices = on;
    }

    public void finishLine() {
        skipNextLine = true;
    }

    private int epilogue = -1;
    private static final String[][] LAST_WORDS = {
        {"Inspector Grant", "You brought him coffee every night."},
        {"Martha Ward", "Forty years. He was going to sell the house. Send me to Seaside Care."},
        {"Inspector Grant", "You took the cup back from Frank before he went into the study."},
        {"Martha Ward", "I did love him. Do write that down."}
    };

    public boolean epilogueOpen() {
        return epilogue >= 0;
    }

    public void openEpilogue() {
        epilogue = 0;
        skipNextLine = false;
        dialogueKey = "";
    }

    public void closeEpilogue() {
        epilogue = -1;
    }

    public void nextEpilogue() {
        if (epilogue >= 0) {
            if (++epilogue >= LAST_WORDS.length) epilogue = -1;
        }
    }

    private boolean checkpointReady, audioMuted;
    private String checkpointStatus = "";

    public void checkpoint(boolean ready, String status) {
        checkpointReady = ready;
        checkpointStatus = status;
    }

    public void audioMuted(boolean value) {
        audioMuted = value;
    }

    private int selectedSuspect;
    private int journalPage;

    public void journalPage(int delta) {
        journalPage = Math.max(0, Math.min(WillowCase.JOURNAL.length - 1, journalPage + delta));
    }

    public void resetJournal() {
        journalPage = 0;
    }

    public void reconstruction() {
        journalPage = 4;
    }

    private int detailHeld = -1;
    private boolean detailOpen;

    public void showEvidenceDetail(int id) {
        detailHeld = id;
        detailOpen = true;
    }

    public void toggleEvidenceDetail(int id) {
        detailHeld = id;
        detailOpen = !detailOpen;
    }

    public void selectSuspect(int id) {
        if (id < 0 || id >= 3) throw new IllegalArgumentException("Suspect index");
        selectedSuspect = id;
    }

    public int selectedSuspect() {
        return selectedSuspect;
    }

    // Comic noir: neutral paper, charcoal panels and restrained red evidence accents.
    private final Color white = FinaleSkin.TEXT,
            muted = FinaleSkin.MUTED,
            teal = FinaleSkin.LIVE,
            gold = FinaleSkin.PAPER,
            red = FinaleSkin.ACCENT,
            panel = FinaleSkin.SURFACE,
            line = FinaleSkin.EDGE;
    private BufferedImage scene;
    private String sceneKey = "";

    public GameVisuals(
            Path assets,
            String[] titles,
            String[] reports,
            String[] names,
            InterviewSystem interviews,
            EvidenceExamination examinations,
            AccusationShowdown showdown)
            throws IOException {
        this.interviews = interviews;
        this.examinations = examinations;
        this.showdown = showdown;
        this.titles = titles.clone();
        this.reports = reports.clone();
        this.names = names.clone();
        world = new SceneRenderer(assets);
        viewer = new SceneRenderer(assets);
        for (int i = 0; i < 6; i++) thumbnails[i] = viewer.inspect(i, 180, 116, .7);
    }

    public boolean blocks(double x, double z) {
        return world.blocks(x, z);
    }

    public void hover(int x, int y) {
        mouseX = x;
        mouseY = y;
    }

    private BufferedImage lastSpecimen;
    private int specimenId = -1;
    private double lastTurn;
    private double animationSeconds;

    public void animationSeconds(double value) {
        animationSeconds = value;
    }

    private NpcSystem.Pose[] actors = new NpcSystem().poses();
    private String nearbyDialogue = "";

    public void actors(NpcSystem.Pose[] value) {
        actors = value.clone();
        world.actors(actors);
    }

    public void nearbyDialogue(String value) {
        nearbyDialogue = value;
    }

    public void rotate(double delta) {
        specimenTurn += delta;
    }

    public String actionAt(int x, int y) {
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Button b = buttons.get(i);
            if (x >= b.x && x < b.x + b.w && y >= b.y && y < b.y + b.h) return b.id;
        }
        return "";
    }

    private void text(Graphics2D g, String t, int x, int y, int size, Color c) {
        g.setFont(new Font("Segoe UI", Font.PLAIN, size));
        g.setColor(c);
        g.drawString(t, x, y);
    }

    private void bold(Graphics2D g, String t, int x, int y, int size, Color c) {
        g.setFont(new Font("Segoe UI", Font.BOLD, size));
        g.setColor(c);
        g.drawString(t, x, y);
    }

    private void small(Graphics2D g, String t, int x, int y, Color c) {
        text(g, t, x, y, 14, c);
    }

    private void box(Graphics2D g, int x, int y, int w, int h, int radius, Color color) {
        g.setColor(color);
        if (radius > 0) g.fillRoundRect(x, y, w, h, radius, radius);
        else g.fillRect(x, y, w, h);
    }

    private void border(Graphics2D g, int x, int y, int w, int h, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1));
        g.drawRect(x, y, w, h);
    }

    private void wrap(Graphics2D g, String text, int x, int y, int width, int font, Color color) {
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, font));
        StringBuilder line = new StringBuilder();
        int row = 0;
        for (String word : text.split(" ")) {
            String candidate = line + word + " ";
            if (g.getFontMetrics().stringWidth(candidate) > width && !line.isEmpty()) {
                text(g, line.toString(), x, y + row * 25, font, color);
                row++;
                line.setLength(0);
            }
            line.append(word).append(' ');
        }
        text(g, line.toString(), x, y + row * 25, font, color);
    }

    private void button(
            Graphics2D g, String id, String title, int x, int y, int w, int h, boolean primary) {
        boolean hot = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        String label =
                switch (id) {
                    case "resume" -> "Continue";
                    case "close" -> "Close   [Tab]";
                    case "board" -> title.startsWith("TAB") ? "Notes   [Tab]" : "Review evidence";
                    case "inspect" -> "Put away   [I]";
                    case "reset" -> "Start again";
                    case "restart" -> "Restart";
                    case "cancel-reset" -> "Keep investigating";
                    case "quit" -> "Quit";
                    default -> title;
                };
        boolean tab = id.startsWith("tab");
        if (hot) {
            g.setColor(new Color(216, 205, 178));
            g.fillRect(x, y, w, h);
        }
        boolean marked = primary && !tab;
        if (marked) {
            g.setColor(hot ? FinaleSkin.PEN : FinaleSkin.OXBLOOD);
            g.fillRect(x, y, w, h);
        }
        int size = tab ? 17 : h >= 44 ? 18 : 16;
        do {
            g.setFont(new Font(Font.SANS_SERIF, primary ? Font.BOLD : Font.PLAIN, size));
            if (g.getFontMetrics().stringWidth(label) <= w - 22) break;
            size--;
        } while (size >= 12);
        g.setColor(
                marked
                        ? new Color(252, 246, 223)
                        : primary || hot ? FinaleSkin.OXBLOOD : FinaleSkin.PEN);
        g.drawString(
                label,
                x + 10,
                y + (h + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2);
        if (!marked) {
            g.setColor(primary || hot ? FinaleSkin.OXBLOOD : FinaleSkin.RULE);
            g.fillRect(x, y + h - (primary ? 3 : 1), w, primary ? 3 : 1);
        }
        buttons.add(new Button(id, x, y, w, h));
    }

    /** Comic marks live outside lettering; no random jitter or spoiler-driven styling. */
    private void paperPanel(
            Graphics2D g, int x, int y, int w, int h, boolean whisper, boolean shout) {
        FinaleSkin.panel(g, x, y, w, h, FinaleSkin.PAPER);
        g.setColor(FinaleSkin.ACCENT);
        g.fillRect(x + 1, y + 14, 3, h - 28);
    }

    private void caption(Graphics2D g, String words, int x, int y, int width) {
        paperPanel(g, x, y, width, 94, false, false);
        wrap(g, words, x + 28, y + 29, width - 45, 15, new Color(25, 25, 25));
    }

    private void scenePanel(Graphics2D g, State s, int speaking) {
        Graphics2D frame = (Graphics2D) g.create();
        // A slight dutch angle belongs to the accusation, never normal navigation.

        frame.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (!GraphicsEnvironment.isHeadless()) {
            GraphicsConfiguration config = frame.getDeviceConfiguration();
            if (displaySurface == null
                    || displaySurface.getWidth() != scene.getWidth()
                    || displaySurface.getHeight() != scene.getHeight()) {
                if (displaySurface != null) displaySurface.flush();
                displaySurface =
                        config.createCompatibleVolatileImage(scene.getWidth(), scene.getHeight());
            }
            int attempts = 0;
            do {
                if (displaySurface.validate(config)
                        == java.awt.image.VolatileImage.IMAGE_INCOMPATIBLE) {
                    displaySurface.flush();
                    displaySurface =
                            config.createCompatibleVolatileImage(
                                    scene.getWidth(), scene.getHeight());
                }
                Graphics2D upload = displaySurface.createGraphics();
                upload.drawImage(scene, 0, 0, null);
                upload.dispose();
                frame.drawImage(displaySurface, 0, 0, 1280, 800, null);
            } while (displaySurface.contentsLost() && ++attempts < 3);
            if (displaySurface.contentsLost()) frame.drawImage(scene, 0, 0, 1280, 800, null);
        } else frame.drawImage(scene, 0, 0, 1280, 800, null);
        frame.dispose();
        double elapsed = (s.time - panelChanged) / 1e9;
        if (previousPanel != null && elapsed >= 0 && elapsed < .16) {
            Graphics2D fade = (Graphics2D) g.create();
            fade.setComposite(AlphaComposite.SrcOver.derive((float) (1 - elapsed / .16)));
            fade.drawImage(previousPanel, 0, 0, 1280, 800, null);
            fade.dispose();
        } else previousPanel = null;
        if (speaking >= 0) {
            box(g, 34, 27, 240, 36, 7, FinaleSkin.INK);
            FinaleSkin.label(
                    g,
                    showdown.active() >= 0 ? "THE ACCUSATION" : "WILLOW HALL / CONVERSATION",
                    46,
                    50,
                    FinaleSkin.MUTED);
        }
    }

    private void dim(Graphics2D g, int alpha) {
        g.setColor(new Color(12, 10, 9, alpha));
        g.fillRect(0, 0, 1280, 800);
    }

    public void paint(Graphics2D g, State s) {
        buttons.clear();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(
                RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (!s.started) {
            intro(g, s);
            return;
        }
        if (!s.paused && !s.resetPrompt) {
            if (s.solved && epilogue >= 0) {
                if (dialogueLine(g, s, LAST_WORDS[epilogue][0], LAST_WORDS[epilogue][1], ""))
                    choice(
                            g,
                            "lastwords-next",
                            epilogue == LAST_WORDS.length - 1 ? "Close the file." : "Continue",
                            0,
                            true);
                return;
            }
            if (witnesses.active() >= 0) {
                witnessInterview(g, s);
                return;
            }
            if (showdown.active() >= 0) {
                showdown(g, s);
                return;
            }
            if (interviews.active() >= 0) {
                interview(g, s);
                return;
            }
        }
        int[] ws = {640, 800, 960}, hs = {400, 500, 600};
        world.access(s.found);
        world.speakingWitness(witnesses.active());
        for (int who = 0; who < 3; who++) world.reaction(who, interviews.reaction(who));
        int speaking =
                s.solved && epilogue >= 0
                        ? 2
                        : witnesses.active() >= 0
                                ? witnesses.active() + 3
                                : showdown.active() >= 0 ? showdown.active() : interviews.active();
        boolean modal =
                !s.started
                        || s.paused
                        || s.board
                        || s.inspect
                        || s.solved
                        || s.resetPrompt
                        || speaking >= 0;
        if (s.started && !s.paused && !s.board && !s.inspect && !s.solved) {
            for (int who = 0; who < 3; who++) {
                NpcSystem.Pose person = actors[who];
                double dx = person.x() - s.x, dz = person.z() - s.z;
                boolean visible = Math.hypot(dx, dz) < 4.3;
                // Do not locate people through partitions or solid furniture.
                for (int step = 1; visible && step < 20; step++)
                    visible = !world.blocks(s.x + dx * step / 20, s.z + dz * step / 20);
                if (visible) {
                    lastSeen[who][0] = person.x();
                    lastSeen[who][1] = person.z();
                }
            }
        }
        String nextPanel =
                speaking >= 0
                        ? (showdown.active() >= 0 ? "accusation" : "interview") + speaking
                        : s.inspect ? "inspection" : s.board ? "notes" : "room";
        if (!nextPanel.equals(panelMode)) {
            if (scene != null) {
                previousPanel =
                        new BufferedImage(
                                scene.getWidth(), scene.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D capture = previousPanel.createGraphics();
                capture.drawImage(scene, 0, 0, null);
                capture.dispose();
            }
            panelChanged = s.time;
            panelMode = nextPanel;
        }
        String key =
                s.x
                        + ":"
                        + s.z
                        + ":"
                        + s.yaw
                        + ":"
                        + s.pitch
                        + ":"
                        + s.held
                        + ":"
                        + s.quality
                        + ":"
                        + speaking
                        + ":"
                        + Arrays.toString(s.recovered)
                        + Arrays.toString(s.found);
        if (scene == null || !modal || speaking >= 0 || !key.equals(sceneKey)) {
            if (speaking >= 0) {
                double
                        px =
                                speaking < 3
                                        ? actors[speaking].x()
                                        : Witnesses.PEOPLE[speaking - 3].x(),
                        pz =
                                speaking < 3
                                        ? actors[speaking].z()
                                        : Witnesses.PEOPLE[speaking - 3].z();
                double dx = s.x - px, dz = s.z - pz, length = Math.max(.01, Math.hypot(dx, dz));
                double distance = speaking < 3 ? 1.65 : Math.min(1.5, Math.max(.75, length));
                double cx = px + dx / length * distance, cz = pz + dz / length * distance;
                scene =
                        world.render(
                                ws[s.quality],
                                hs[s.quality],
                                cx,
                                cz,
                                Math.atan2(pz - cz, px - cx) + (speaking >= 3 ? .18 : 0),
                                -.13,
                                s.time,
                                s.recovered,
                                -1);
            } else
                scene =
                        world.render(
                                ws[s.quality],
                                hs[s.quality],
                                s.x,
                                s.z,
                                s.yaw,
                                s.pitch,
                                (long) (animationSeconds * 1e9),
                                s.recovered,
                                s.started ? s.held : -1);
            sceneKey = key;
        }
        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        if (captureMode) previousPanel = null;
        scenePanel(g, s, speaking);

        g.setPaint(
                new RadialGradientPaint(
                        new Point2D.Float(640, 410),
                        800,
                        new float[] {0, .62f, 1},
                        new Color[] {
                            new Color(0, 0, 0, 0), new Color(0, 0, 0, 0), new Color(0, 0, 0, 75)
                        }));
        g.fillRect(0, 0, 1280, 800);
        if (s.time < stairCutUntil) {
            int alpha =
                    (int)
                            Math.max(
                                    0,
                                    Math.min(255, (stairCutUntil - s.time) / 450_000_000.0 * 255));
            g.setColor(new Color(0, 0, 0, alpha));
            g.fillRect(0, 0, 1280, 800);
        }
        hud(g, s);
        if (modal) buttons.clear(); // Hidden gameplay controls must not receive modal clicks.
        if (s.paused) pause(g, s);
        else if (interviews.active() >= 0) interview(g, s);
        else if (s.board) board(g, s);
        else if (s.inspect && s.held >= 0) inspect(g, s);
        else if (s.solved) solved(g, s);
        if (s.resetPrompt) {
            buttons.clear();
            confirmReset(g);
        }
    }

    private void intro(Graphics2D g, State s) {
        FinaleSkin.cover(g);
        Color paper = new Color(238, 226, 198);
        Color ink = new Color(38, 34, 30);
        Color oxblood = new Color(135, 49, 37);
        Graphics2D page = (Graphics2D) g.create();
        try {
            // The left page follows the slope of the engraved frontispiece.
            Path2D margin = new Path2D.Double();
            margin.moveTo(0, 0);
            margin.lineTo(583, 0);
            margin.lineTo(494, 800);
            margin.lineTo(0, 800);
            margin.closePath();
            page.setColor(paper);
            page.fill(margin);

            page.setColor(ink);
            page.fillRect(62, 51, 430, 2);
            page.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            page.drawString("CRIME OF CIRCUIT", 62, 81);

            // Large, close-set lettering is the cover illustration's visual counterweight.
            page.setFont(new Font(Font.SERIF, Font.PLAIN, 78));
            page.drawString("The Last", 59, 168);
            page.setFont(new Font(Font.SERIF, Font.BOLD | Font.ITALIC, 124));
            page.drawString("Cup", 53, 260);
            page.setColor(oxblood);
            page.setFont(new Font(Font.SANS_SERIF, Font.BOLD | Font.ITALIC, 39));
            page.drawString("at Willow Hall", 64, 325);
            page.setColor(ink);
            page.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 20));
            page.drawString("A shot at 9:46. A saucer on the desk.", 66, 381);
            page.drawString("Someone took Daniel’s cup.", 66, 410);

            Button start = new Button("start", 61, 446, 397, 54);
            boolean startHover =
                    start.x <= mouseX
                            && mouseX < start.x + start.w
                            && start.y <= mouseY
                            && mouseY < start.y + start.h;
            page.setColor(startHover ? ink : oxblood);
            page.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 25));
            page.drawString("Open the case", 66, 481);
            page.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            page.drawString("Enter", 410, 479);
            page.drawLine(66, 495, 453, 495);
            buttons.add(start);

            // Margin commands use their printed text as the click target.
            String[] actions = {"quit", "load", "checkpoint"};
            String[] labels = {"Quit", "Load saved case", "Resume checkpoint"};
            int[] left = {65, 65, 65};
            int[] top = {515, 567, 623};
            int[] width = {112, 340, 340};
            for (int i = 0; i < (checkpointReady ? 3 : 2); i++) {
                Button item = new Button(actions[i], left[i], top[i], width[i], 41);
                boolean hover =
                        item.x <= mouseX
                                && mouseX < item.x + item.w
                                && item.y <= mouseY
                                && mouseY < item.y + item.h;
                page.setColor(hover ? oxblood : ink);
                page.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 19));
                int baseline = top[i] + 26;
                page.drawString(labels[i], left[i] + 1, baseline);
                if (hover)
                    page.drawLine(
                            left[i] + 1,
                            baseline + 4,
                            left[i] + page.getFontMetrics().stringWidth(labels[i]),
                            baseline + 4);
                buttons.add(item);
            }
            if (!s.fault.isEmpty()
                    || s.message.startsWith("Load failed")
                    || s.message.startsWith("Checkpoint could not")) {
                String problem = s.fault.isEmpty() ? s.message : "Circuit unavailable. " + s.fault;
                wrap(page, problem, 65, 702, 400, 15, oxblood);
            } else {
                page.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
                page.setColor(ink);
                page.drawString("WASD   Walk       Mouse   Look       E   Examine", 65, 746);
            }
            FinaleSkin.cup(page, 1045, 663, 126);
            page.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 18));
            page.setColor(FinaleSkin.PAPER);
            page.drawString("Willow Hall, 10:40 p.m.", 582, 730);
        } finally {
            page.dispose();
        }
    }

    /** Dialogue reveals at the existing rate; presentation does not grant evidence. */
    private boolean dialogueLine(Graphics2D g, State s, String speaker, String words, String note) {
        String key = speaker + "|" + words;
        if (!key.equals(dialogueKey)) {
            dialogueKey = key;
            lineStarted = s.time;
            lineFull = false;
        }
        if (skipNextLine) {
            lineFull = true;
            skipNextLine = false;
        }
        int visible =
                lineFull
                        ? words.length()
                        : (int)
                                Math.min(
                                        words.length(),
                                        Math.max(0, (s.time - lineStarted) / 22_000_000L));
        boolean complete = visible == words.length();
        Color paper = new Color(240, 232, 211), ink = FinaleSkin.PEN, pencil = FinaleSkin.PENCIL;
        g.setColor(ink);
        g.fillRect(0, 0, 1280, 800);
        g.setColor(paper);
        g.fillRect(13, 13, 1254, 774);

        // Masthead and the interview portrait share a single printing plate.
        String context =
                epilogue >= 0
                        ? "After the verdict"
                        : showdown.active() >= 0 ? "The accusation" : "In conversation";
        g.setFont(new Font(Font.SERIF, Font.ITALIC, 24));
        g.setColor(FinaleSkin.OXBLOOD);
        g.drawString(context, 49, 65);
        g.setColor(ink);
        g.setStroke(new BasicStroke(1));
        g.drawLine(242, 58, 721, 58);
        Shape panel = new Rectangle2D.Double(49, 88, 674, 505);
        Graphics2D plate = (Graphics2D) g.create();
        try {
            plate.clip(panel);
            BufferedImage portrait = InkPortraits.portrait(speaker, 674, 674);
            // Keep the crown and eyes high in the frame. The balloon overlaps the shoulders.
            plate.drawImage(portrait, 49, 73, null);
        } finally {
            plate.dispose();
        }
        g.setColor(ink);
        g.setStroke(new BasicStroke(3));
        g.draw(panel);
        g.setStroke(new BasicStroke(1));
        g.setColor(new Color(180, 166, 139));
        g.drawLine(748, 42, 748, 549);

        g.setColor(pencil);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
        g.drawString(epilogue >= 0 ? "From Grant’s closing notes" : "Statement of", 779, 72);
        g.setFont(new Font(Font.SERIF, Font.BOLD, 40));
        g.setColor(ink);
        g.drawString(speaker, 775, 129);
        g.setColor(FinaleSkin.OXBLOOD);
        g.fillRect(778, 145, 57, 3);
        if (!complete) {
            g.setFont(new Font(Font.SERIF, Font.ITALIC, 21));
            g.setColor(pencil);
            g.drawString("Taking the statement…", 778, 225);
        }

        // The inset balloon has its own contour and lettering. Its tip points into the portrait.
        Path2D balloon = new Path2D.Double();
        balloon.moveTo(66, 570);
        balloon.quadTo(52, 570, 52, 587);
        balloon.lineTo(52, 734);
        balloon.quadTo(52, 752, 74, 752);
        balloon.lineTo(1200, 752);
        balloon.quadTo(1225, 752, 1225, 730);
        balloon.lineTo(1225, 593);
        balloon.quadTo(1225, 572, 1203, 572);
        balloon.lineTo(322, 572);
        balloon.quadTo(282, 564, 256, 527);
        balloon.quadTo(264, 551, 275, 570);
        balloon.closePath();
        g.setColor(new Color(252, 248, 233));
        g.fill(balloon);
        g.setColor(ink);
        g.setStroke(new BasicStroke(2.6f));
        g.draw(balloon);
        g.setStroke(new BasicStroke(1));
        g.setColor(ink);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 23));
        drawRevealed(g, words, visible, 82, 618, 1111, 31);
        if (complete && !note.isEmpty()) {
            g.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 15));
            g.setColor(pencil);
            drawRevealed(g, note, note.length(), 83, 716, 1110, 19);
        }
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        g.setColor(pencil);
        String cue =
                !complete
                        ? "Space or click to finish the line"
                        : epilogue >= 0
                                ? "Choose Continue to turn the page"
                                : "Esc   Leave conversation";
        g.drawString(cue, 1222 - g.getFontMetrics().stringWidth(cue), 776);
        if (!complete) buttons.add(new Button("dialogue-skip", 35, 579, 1210, 188));
        return complete;
    }

    private void drawRevealed(
            Graphics2D g, String words, int visible, int x, int y, int width, int leading) {
        FontMetrics fm = g.getFontMetrics();
        int start = 0;
        while (start < visible) {
            int end = start;
            do {
                int next = words.indexOf(' ', end + 1);
                if (next < 0) next = words.length();
                if (end > start && fm.stringWidth(words.substring(start, next)) > width) break;
                end = next;
            } while (end < words.length());
            g.drawString(words.substring(start, Math.min(visible, end)), x, y);
            start = end + 1;
            y += leading;
        }
    }

    private void questionHeading(Graphics2D g, String title) {
        g.setColor(FinaleSkin.PENCIL);
        g.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 17));
        g.drawString(title, 779, 189);
        g.setColor(FinaleSkin.RULE);
        g.drawLine(778, 200, 1224, 200);
    }

    private void choice(Graphics2D g, String action, String label, int row, boolean enabled) {
        int x = 776, y = 211 + row * 43, w = 448, h = 37;
        boolean hot = enabled && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        if (hot) {
            g.setColor(new Color(222, 210, 182));
            g.fillRect(x, y, w, h);
        }
        if (!enabled) {
            g.setColor(FinaleSkin.PENCIL);
            g.setStroke(new BasicStroke(1.1f));
            g.drawLine(x + 5, y + 19, x + 17, y + 19);
        } else {
            g.setColor(hot ? FinaleSkin.OXBLOOD : FinaleSkin.PENCIL);
            g.setFont(new Font(Font.SERIF, Font.ITALIC, 17));
            g.drawString(Integer.toString(row + 1), x + 4, y + 24);
        }
        int size = 17;
        do {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, size));
            if (g.getFontMetrics().stringWidth(label) <= w - 37) break;
            size--;
        } while (size >= 13);
        g.setColor(enabled ? FinaleSkin.PEN : FinaleSkin.PENCIL);
        g.drawString(label, x + 30, y + 25);
        g.setColor(FinaleSkin.RULE);
        g.drawLine(x, y + h + 2, x + w, y + h + 2);
        if (enabled) buttons.add(new Button(action, x, y, w, h));
    }

    private void witnessInterview(Graphics2D g, State s) {
        int id = witnesses.active();
        Witnesses.Person person = Witnesses.PEOPLE[id];
        if (!dialogueLine(
                g,
                s,
                person.name(),
                witnesses.response(),
                "Grant’s note — "
                        + person.role()
                        + ". Check this account against the signed records.")) return;
        questionHeading(g, "Questions for " + person.name());
        for (int q = 0; q < 3; q++)
            choice(
                    g,
                    "wq" + q,
                    Witnesses.QUESTIONS[id][q] + (witnesses.asked(q) ? "  / asked" : ""),
                    q,
                    true);
        choice(g, "wleave", "That is all for now.", 3, true);
    }

    private void interview(Graphics2D g, State s) {
        int who = interviews.active();
        if (!dialogueLine(g, s, names[who], interviews.response(), interviews.note())) return;
        questionHeading(g, evidenceChoices ? "From the evidence file" : "Grant’s questions");
        if (evidenceChoices) {
            for (int e = 0; e < 6; e++) {
                boolean available = s.found[e] && interviews.asked(0);
                String suffix =
                        !s.found[e]
                                ? " (verify first)"
                                : !interviews.asked(0)
                                        ? " (ask whereabouts first)"
                                        : interviews.presented(e) ? " (discussed)" : "";
                choice(g, "present" + e, titles[e] + suffix, e, available);
            }
            choice(g, "dialogue-questions", "Back to questions", 6, true);
        } else {
            for (int q = 0; q < 3; q++) choice(g, "ask" + q, InterviewSystem.QUESTIONS[q], q, true);
            choice(g, "dialogue-evidence", "I'd like to show you something.", 3, true);
            choice(g, "end-interview", "That's all for now.", 4, true);
            if (s.progress == 10)
                choice(g, "accuse-dialogue", "I'm ready to make my accusation.", 5, true);
        }
        // Escape can always leave, including while the line is being revealed.
    }

    private void showdown(Graphics2D g, State s) {
        int who = showdown.active();
        if (!dialogueLine(g, s, names[who], showdown.response(), showdown.note())) return;
        questionHeading(
                g,
                showdown.result() == AccusationShowdown.Result.PENDING
                        ? showdown.prompt()
                        : "Case decision");
        if (showdown.result() != AccusationShowdown.Result.PENDING) {
            boolean accepted = showdown.result() == AccusationShowdown.Result.ACCEPTED;
            choice(
                    g,
                    "case-exit",
                    accepted ? "Close the case." : "Return to the investigation.",
                    0,
                    true);
            choice(g, "case-review", "Review case notes.", 1, true);
        } else if (showdown.step() < 5) {
            for (int e = 0; e < 6; e++) choice(g, "case-e" + e, titles[e], e, s.found[e]);
            choice(g, "case-exit", "Withdraw for now.", 6, true);
        } else if (showdown.step() == 5) {
            choice(g, "case-defend0", "The gun alone identifies the killer.", 0, true);
            choice(g, "case-defend1", "The whole chain must support the case.", 1, true);
            choice(g, "case-defend2", "Her blindness rules her out.", 2, true);
            choice(g, "case-exit", "I need to reconsider.", 3, true);
        } else {
            choice(
                    g,
                    "case-submit",
                    s.fault.isEmpty()
                            ? "Present the case."
                            : "Retry case review.",
                    0,
                    true);
            choice(g, "case-exit", "Withdraw for now.", 1, true);
        }
    }

    private void hud(Graphics2D g, State s) {
        boolean exploring = !s.board && !s.inspect && !s.paused && !s.solved && !s.resetPrompt;
        if (!exploring) return;
        Color print = new Color(33, 33, 30);
        Color stock = new Color(238, 226, 198);
        Color wash = new Color(28, 30, 29, 232);
        Graphics2D ink = (Graphics2D) g.create();
        try {
            String room = SceneRenderer.areaName(s.x, s.z);
            ink.setFont(new Font(Font.SANS_SERIF, Font.BOLD | Font.ITALIC, 19));
            int labelWidth = ink.getFontMetrics().stringWidth(room) + 30;
            ink.setColor(print);
            ink.fillRect(29, 23, labelWidth, 35);
            ink.setColor(stock);
            ink.fillRect(26, 20, labelWidth, 35);
            ink.setColor(print);
            ink.drawRect(26, 20, labelWidth, 35);
            ink.drawString(room, 41, 44);

            // An unobtrusive bookmark is enough for the frequently used casebook.
            boolean hover = mouseX >= 1099 && mouseX < 1252 && mouseY >= 18 && mouseY < 59;
            ink.setColor(wash);
            ink.fillRect(1099, 18, 153, 38);
            ink.setColor(hover ? Color.WHITE : stock);
            ink.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
            ink.drawString("Casebook", 1110, 43);
            ink.drawLine(1194, 27, 1194, 47);
            ink.drawString("Tab", 1206, 43);
            buttons.add(new Button("board", 1099, 18, 153, 41));

            ink.setColor(new Color(0, 0, 0, 150));
            ink.fillOval(637, 397, 6, 6);
            ink.setColor(stock);
            ink.fillOval(639, 399, 2, 2);
            if (!s.target.isEmpty()) {
                String prompt = "E   " + s.target + (s.targetKind == 1 ? "      F   Accuse" : "");
                ink.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
                int width = ink.getFontMetrics().stringWidth(prompt) + 32;
                int x = (1280 - width) / 2;
                ink.setColor(wash);
                ink.fillRect(x, 484, width, 36);
                ink.setColor(stock);
                ink.drawString(prompt, x + 16, 508);
            }
            if (!s.message.isEmpty()) caption(ink, s.message, 26, 72, 512);
            if (!nearbyDialogue.isEmpty()) {
                ink.setColor(wash);
                ink.fillRect(171, 576, 938, 72);
                wrap(ink, nearbyDialogue, 191, 604, 895, 18, stock);
            }
            if (s.minimap) map(ink, s);
            boolean any = false;
            for (int i = 0; i < 6; i++) {
                if (!s.recovered[i]) continue;
                any = true;
                int x = 34 + i * 74;
                boolean selected = s.held == i;
                ink.setColor(selected ? stock : wash);
                ink.fillRect(x, 676, 66, 78);
                ink.drawImage(thumbnails[i], x + 3, 679, 60, 40, null);
                ink.setColor(selected ? print : stock);
                ink.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
                ink.drawString("" + (i + 1) + (s.found[i] ? "" : " ?"), x + 6, 742);
                buttons.add(new Button("hold" + i, x, 676, 66, 80));
            }
            if (any && s.held >= 0) {
                String name = titles[s.held] + "    [I]";
                ink.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
                int w = ink.getFontMetrics().stringWidth(name) + 28;
                ink.setColor(wash);
                ink.fillRect(1248 - w, 711, w, 36);
                ink.setColor(stock);
                ink.drawString(name, 1262 - w, 735);
            }
            ink.setColor(wash);
            ink.fillRect(0, 765, 1280, 35);
            ink.setColor(stock);
            ink.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            ink.drawString("H   Next step      M   Map      Esc   Pause", 34, 788);
            if (!s.fault.isEmpty() || s.actual.isEmpty())
                ink.drawString("Circuit unavailable", 1102, 788);
        } finally {
            ink.dispose();
        }
    }

    private void map(Graphics2D g, State s) {
        int x = 814, y = 119, floor = HouseLayout.floor(s.x), scale = 7;
        double offset = floor == 0 ? 0 : 40;
        box(g, x - 18, y - 53, 443, 473, 0, new Color(12, 12, 12, 248));
        border(g, x - 18, y - 53, 443, 473, Color.WHITE);
        bold(g, floor == 0 ? "GROUND FLOOR" : "UPPER FLOOR", x, y - 22, 19, Color.WHITE);
        small(
                g,
                "Rooms " + house.count() + " / " + HouseLayout.ROOMS.length + "   M / close",
                x + 178,
                y - 22,
                muted);
        for (int row = 0; row < 13; row++)
            for (int col = 0; col < 55; col++) {
                double wx = offset + col + .5, wz = row + .5;
                int room = HouseLayout.room(wx, wz);
                boolean visited = room >= 0 && house.visited[room], wall = HouseLayout.wall(wx, wz);
                g.setColor(
                        wall
                                ? new Color(110, 110, 110)
                                : visited ? new Color(64, 64, 64) : new Color(25, 25, 25));
                g.fillRect(x + col * scale, y + row * scale, scale, scale);
            }
        for (int id = 0; id < Witnesses.PEOPLE.length; id++) {
            Witnesses.Person person = Witnesses.PEOPLE[id];
            int room = HouseLayout.room(person.x(), person.z());
            if (room >= 0 && house.visited[room]) {
                int wx = x + (int) (person.x() * scale), wz = y + (int) (person.z() * scale);
                g.setColor(Color.WHITE);
                g.fillOval(wx - 3, wz - 3, 6, 6);
            }
        }
        for (int id = 0; id < HouseLayout.ROOMS.length; id++) {
            HouseLayout.Room room = HouseLayout.ROOMS[id];
            if (HouseLayout.floor(room.left()) != floor) continue;
            int rx = x + (int) ((room.left() - offset) * scale) + 3,
                    rz = y + (int) ((room.top() + room.bottom()) * .5 * scale);
            if (house.visited[id]) bold(g, "" + (id + 1), rx, rz, 11, Color.WHITE);
            if (!HouseLayout.allowed(id, s.found)) {
                g.setColor(Color.WHITE);
                g.drawRect(rx + 11, rz - 8, 7, 7);
                g.drawArc(rx + 12, rz - 13, 5, 7, 0, 180);
            }
        }
        for (int i = 0; i < 3; i++)
            if (lastSeen[i][0] >= 0 && HouseLayout.floor(lastSeen[i][0]) == floor) {
                int sx = x + (int) ((lastSeen[i][0] - offset) * scale),
                        sz = y + (int) (lastSeen[i][1] * scale);
                g.setColor(Color.WHITE);
                g.drawOval(sx - 4, sz - 4, 8, 8);
                bold(g, new String[] {"E", "F", "M"}[i], sx + 6, sz + 4, 10, Color.WHITE);
            }
        int px = x + (int) ((s.x - offset) * scale), pz = y + (int) (s.z * scale);
        g.setColor(Color.WHITE);
        g.fillOval(px - 3, pz - 3, 6, 6);
        g.drawLine(px, pz, px + (int) (Math.cos(s.yaw) * 11), pz + (int) (Math.sin(s.yaw) * 11));
        int lineY = y + 113;
        for (int id = 0; id < HouseLayout.ROOMS.length; id++)
            if (HouseLayout.floor(HouseLayout.ROOMS[id].left()) == floor) {
                String name = house.visited[id] ? HouseLayout.ROOMS[id].name() : "Unexplored room";
                small(
                        g,
                        (id + 1)
                                + "  "
                                + name
                                + (!HouseLayout.allowed(id, s.found) ? " / sealed" : ""),
                        x,
                        lineY,
                        house.visited[id] ? Color.WHITE : muted);
                lineY += 22;
            }
        small(g, "E / F / M: suspects. Dots: witnesses.", x, y + 387, muted);
        small(g, "Exploration and sightings are saved with your case.", x, y + 407, muted);
    }

    private void board(Graphics2D g, State s) {
        if (s.boardTab == 3) houseNotes(g, s);
        else journal(g, s);
    }

    private void caseTabs(Graphics2D g, boolean houseSelected) {
        button(g, "tab2", "Case notes", 79, 204, 200, 35, !houseSelected);
        button(g, "tab3", "House notes", 300, 204, 190, 35, houseSelected);
        button(g, "close", "", 1054, 132, 174, 43, false);
    }

    private void journal(Graphics2D g, State s) {
        dim(g, 225);
        FinaleSkin.notebook(g, "Casebook");
        caseTabs(g, false);
        Color ink = FinaleSkin.PEN,
                pencil = FinaleSkin.PENCIL,
                rule = FinaleSkin.RULE,
                mark = FinaleSkin.OXBLOOD;
        String[] page = WillowCase.JOURNAL[journalPage];
        bold(g, page[0], 79, 292, 25, ink);
        if (!WillowCase.pageUnlocked(journalPage, s.found, s.solved))
            wrap(
                    g,
                    journalPage == 4
                            ? "The reconstruction unlocks after a correct accusation. Follow the evidence before reading the ending."
                            : "Verify the relevant case records to unlock these notes.",
                    79,
                    345,
                    980,
                    18,
                    pencil);
        else {
            int y = 334;
            for (int p = 1; p < page.length; p++) {
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 17));
                String row = "";
                for (String word : page[p].split(" ")) {
                    String next = row + word + " ";
                    if (g.getFontMetrics().stringWidth(next) > 1090 && !row.isEmpty()) {
                        text(g, row, 79, y, 17, ink);
                        y += 23;
                        row = "";
                    }
                    row += word + " ";
                }
                if (!row.isEmpty()) {
                    text(g, row, 79, y, 17, ink);
                    y += 23;
                }
                y += 15;
            }
        }
        button(g, "journal-prev", "Previous", 79, 684, 200, 42, false);
        small(g, (journalPage + 1) + " / " + WillowCase.JOURNAL.length, 600, 711, pencil);
        button(g, "journal-next", "Next", 1040, 684, 170, 42, false);
    }

    private void houseNotes(Graphics2D g, State s) {
        dim(g, 225);
        FinaleSkin.notebook(g, "Casebook");
        caseTabs(g, true);
        for (int i = 0; i < HouseLayout.NOTES.length; i++) {
            int x = 79 + (i % 2) * 571, y = 281 + (i / 2) * 112;
            double[] at = HouseLayout.NOTES[i];
            int room = HouseLayout.room(at[0], at[1]);
            String name = room < 0 ? "Household passage" : HouseLayout.ROOMS[room].name();
            bold(g, name, x, y, 18, FinaleSkin.PEN);
            if (house.notes[i])
                wrap(g, HouseLayout.NOTE_TEXT[i], x, y + 26, 512, 15, FinaleSkin.PEN);
            else small(g, "No entry yet.", x, y + 25, FinaleSkin.PENCIL);
        }
        small(
                g,
                "Read objects in the house with E to enter an observation here.",
                79,
                737,
                FinaleSkin.PENCIL);
    }

    private void inspect(Graphics2D g, State s) {
        int id = s.held;
        var task = examinations.task(id);
        if (detailHeld != id) {
            detailHeld = id;
            detailOpen = false;
        }
        dim(g, 200);
        FinaleSkin.sheet(g, 77, 124, 1126, 601);
        Color white = FinaleSkin.PEN, muted = FinaleSkin.PENCIL, red = FinaleSkin.OXBLOOD;
        g.setColor(FinaleSkin.RULE);
        g.drawLine(601, 246, 601, 676);
        small(
                g,
                "Evidence "
                        + String.format(Locale.ROOT, "%02d", id + 1)
                        + (s.found[id] ? " / verified" : " / awaiting examination"),
                108,
                164,
                muted);
        bold(g, titles[id], 106, 210, 29, white);
        if (detailOpen && examinations.read(id)) {
            box(g, 109, 253, 470, 332, 0, new Color(249, 245, 230));
            border(g, 109, 253, 470, 332, FinaleSkin.RULE);
            Color ink = new Color(30, 32, 31);
            bold(g, task.heading(), 130, 291, 21, ink);
            for (int row = 0; row < task.lines().length; row++)
                wrap(g, task.lines()[row], 130, 338 + row * 51, 423, 16, ink);
        } else {
            if (lastSpecimen == null || specimenId != id || lastTurn != specimenTurn) {
                lastSpecimen = viewer.inspect(id, 470, 330, specimenTurn);
                specimenId = id;
                lastTurn = specimenTurn;
            }
            BufferedImage specimen = lastSpecimen;
            g.drawImage(specimen, 109, 253, 470, 330, null);
            border(g, 109, 253, 470, 330, FinaleSkin.PEN);
            small(g, "Drag to rotate the object", 129, 611, muted);
        }
        button(
                g,
                examinations.read(id) ? "toggle-detail" : "examine-detail",
                examinations.read(id)
                        ? (detailOpen ? "View object" : "Read detail again")
                        : task.action(),
                109,
                632,
                470,
                42,
                false);
        if (s.found[id]) {
            text(g, "Verified finding", 630, 282, 18, white);
            wrap(g, reports[id], 630, 321, 500, 18, white);
            small(g, "Finding recorded in the case file.", 630, 611, muted);
        } else if (examinations.read(id)) {
            wrap(g, task.question(), 630, 281, 500, 20, white);
            for (int a = 0; a < 3; a++)
                button(g, "interpret" + a, task.choices()[a], 618, 350 + a * 66, 507, 51, false);
            wrap(
                    g,
                    s.fault.isEmpty()
                            ? examinations.feedback(id)
                            : "Circuit unavailable. Reset to retry.",
                    630,
                    586,
                    501,
                    16,
                    s.fault.isEmpty() ? muted : red);
        } else {
            text(g, "Take a closer look", 630, 286, 22, white);
            wrap(
                    g,
                    "Rotate the object, then open its detail record. Read what it establishes before recording a finding.",
                    630,
                    328,
                    500,
                    18,
                    muted);
        }
        button(g, "inspect", "", 837, 666, 288, 43, true);
    }

    private void pause(Graphics2D g, State s) {
        Color white = FinaleSkin.PEN, muted = FinaleSkin.PENCIL, gold = FinaleSkin.OXBLOOD;
        dim(g, 195);
        FinaleSkin.sheet(g, 401, 198, 478, 533);
        small(g, "Willow Hall", 438, 239, gold);
        bold(g, "Paused", 438, 279, 27, white);
        button(g, "resume", "RESUME INVESTIGATION", 439, 314, 402, 49, true);
        button(
                g,
                "quality",
                "Graphics: " + new String[] {"Low", "Medium", "High"}[s.quality] + "  [G]",
                439,
                377,
                402,
                45,
                false);
        button(g, "reset", "RESTART CASE", 439, 435, 194, 45, false);
        button(g, "quit", "QUIT", 647, 435, 194, 45, false);
        button(g, "save", "Save case  [F5]", 439, 484, 194, 40, false);
        button(g, "load", "Load case  [F9]", 647, 484, 194, 40, false);
        button(
                g,
                "sound",
                audioMuted ? "Sound off  [F8]" : "Sound on  [F8]",
                439,
                534,
                194,
                40,
                false);
        button(g, "guidance", "Next step  [H]", 647, 534, 194, 40, false);
        if (checkpointReady) button(g, "checkpoint", "Resume checkpoint", 439, 580, 402, 38, false);
        if (!checkpointStatus.isEmpty()) small(g, checkpointStatus, 439, 303, muted);
        wrap(
                g,
                s.message.isEmpty()
                        ? "F5 saves your place. Automatic checkpoints are kept separately."
                        : s.message,
                439,
                652,
                390,
                14,
                muted);
    }

    private void solved(Graphics2D g, State s) {
        Color white = FinaleSkin.PEN, gold = FinaleSkin.OXBLOOD, teal = FinaleSkin.PENCIL;
        dim(g, 195);
        FinaleSkin.sheet(g, 337, 197, 606, 482);
        small(g, "Willow Hall / Final entry", 377, 239, teal);
        bold(g, "Case closed", 375, 294, 42, white);
        wrap(
                g,
                "The case points to Martha. The shot was Daniel's last act; the blue-rimmed cup was the lethal weapon. Read the reconstruction in Case notes.",
                378,
                344,
                510,
                20,
                white);
        button(g, "reconstruction", "Read the reconstruction", 378, 562, 410, 40, false);
        button(g, "lastwords", "Hear Martha's last words", 378, 615, 410, 40, false);
        small(g, "Incorrect accusations   " + s.wrong, 379, 469, gold);
        button(g, "board", "REVIEW CASE NOTES", 378, 510, 252, 49, true);
        button(g, "reset", "NEW CASE", 646, 510, 251, 49, false);
    }

    private void confirmReset(Graphics2D g) {
        Color white = FinaleSkin.PEN, muted = FinaleSkin.PENCIL;
        dim(g, 210);
        FinaleSkin.sheet(g, 357, 273, 566, 248);
        bold(g, "Start again?", 394, 324, 30, white);
        wrap(
                g,
                "Your evidence and interviews will be cleared, and the circuit will reset.",
                395,
                364,
                482,
                18,
                muted);
        button(g, "restart", "RESTART", 395, 436, 228, 48, true);
        button(g, "cancel-reset", "KEEP INVESTIGATING", 641, 436, 244, 48, false);
    }
}
