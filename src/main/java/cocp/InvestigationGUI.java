package cocp;

import circuit.ExpectedCircuit;

import game.GameEngine;

import model.Detective;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;

import javax.swing.*;

/**
 * First-person, non-graphic investigation. The live bridge reads real Arduino pins; derived outputs
 * are never substituted by the renderer. Uses original OBJ models and a CPU 3D triangle renderer.
 * Compile with GameVisuals, SceneRenderer and GameCircuitBridge using Java 17.
 */
public final class InvestigationGUI extends JPanel {
    private static final String[] SIGNALS = {"F", "W", "X", "Y", "R", "S"};
    private static final String[] TITLES = WillowCase.TITLES,
            REPORTS = WillowCase.REPORTS,
            CASE_BITS = WillowCase.BITS,
            NAMES = WillowCase.NAMES;
    private static final Color INK = new Color(12, 20, 27),
            CYAN = new Color(97, 223, 219),
            GOLD = new Color(240, 195, 115),
            RED = new Color(245, 115, 116);
    private final GameEngine engine =
            new GameEngine(new ExpectedCircuit(), new Detective("Inspector Paul Grant"));
    private final GameCircuitBridge bridge;
    private final boolean[] found = new boolean[6],
            recovered = new boolean[6],
            talked = new boolean[3];
    private final Set<Integer> keys = new HashSet<>();
    private final java.util.List<Thing> things = new ArrayList<>();
    private final javax.swing.Timer timer;
    private final GameVisuals visuals;
    private final MouseCapture mouse;
    private final InterviewSystem interviews = new InterviewSystem();
    private final AccusationShowdown showdown = new AccusationShowdown();
    private final EvidenceExamination examinations = new EvidenceExamination();
    private final NpcSystem npcs = new NpcSystem();
    private final HouseDiscovery house = new HouseDiscovery();
    private final Witnesses witnesses = new Witnesses(house);
    private long stairLinkCooldown;
    private long stairCutUntil;
    private final GameSound sound = new GameSound();
    private final java.util.concurrent.ExecutorService checkpointWriter =
            java.util.concurrent.Executors.newSingleThreadExecutor(
                    r -> new Thread(r, "willow-checkpoint"));
    private final Path checkpointFile =
            Path.of(
                    System.getProperty(
                            "coc.checkpointFile", "data/willow-hall-autosave.properties"));
    private volatile boolean checkpointReady = java.nio.file.Files.isRegularFile(checkpointFile);
    private volatile String checkpointStatus = "";
    private double stepDistance;
    private int footstep;
    private final Path saveFile = Path.of("data", "willow-hall-save.properties");
    private double caseSeconds;
    private int chatter;
    private Map<String, Boolean> actual = Map.of();
    private double x = 3.5, y = 10.5, angle = Math.atan2(5.1 - 10.5, 5 - 3.5), walk, pitch = -.06;
    private long last = System.nanoTime(), start = last;
    private boolean board, paused, started, solved, bodySeen, minimap = false, closed;
    private int held = -1, wrong, dragX, dragY, quality = 1, boardTab = 2;
    private boolean inspecting, resetPrompt;
    private String message = "", fault = "";
    private long messageUntil = Long.MAX_VALUE;

    private record Thing(double x, double y, int kind, int id, String label) {}

    public InvestigationGUI(GameCircuitBridge bridge) {
        this.bridge = Objects.requireNonNull(bridge);
        try {
            visuals =
                    new GameVisuals(
                            Path.of("assets"),
                            TITLES,
                            REPORTS,
                            NAMES,
                            interviews,
                            examinations,
                            showdown);
        } catch (java.io.IOException error) {
            throw new IllegalStateException(
                    "Missing 3D assets. Keep the assets folder with the game.", error);
        }
        visuals.house(house);
        visuals.witnesses(witnesses);
        mouse = new MouseCapture(new MouseCapture.NativePointer(this), this::look);
        setPreferredSize(new Dimension(1280, 800));
        setBackground(INK);
        setFocusable(true);
        for (int e = 0; e < 6; e++)
            things.add(
                    new Thing(
                            WillowCase.EVIDENCE[e][0], WillowCase.EVIDENCE[e][1], 0, e, TITLES[e]));
        things.add(
                new Thing(
                        WillowCase.BODY_X,
                        WillowCase.BODY_Z,
                        2,
                        0,
                        "Daniel Ward / examine seated body"));
        for (int i = 0; i < 3; i++) things.add(new Thing(11.5, 3.5 + i * 3, 1, i, NAMES[i]));

        for (int i = 0; i < HouseLayout.NOTES.length; i++)
            things.add(
                    new Thing(
                            HouseLayout.NOTES[i][0],
                            HouseLayout.NOTES[i][1],
                            7,
                            i,
                            "Read household observation"));
        things.add(new Thing(17.2, 10.6, 8, 5, "Conservatory / access record"));
        things.add(new Thing(43.2, 10.6, 8, 4, "Household archive / access record"));
        for (int i = 0; i < Witnesses.PEOPLE.length; i++) {
            Witnesses.Person p = Witnesses.PEOPLE[i];
            things.add(new Thing(p.x(), p.z(), 9, i, p.name() + " / " + p.role()));
        }
        addKeyListener(
                new KeyAdapter() {
                    public void keyPressed(KeyEvent e) {
                        int k = e.getKeyCode();
                        if (!keys.add(k)) return;
                        if (k == KeyEvent.VK_ESCAPE && visuals.epilogueOpen()) {
                            visuals.closeEpilogue();
                            repaint();
                            return;
                        }
                        if (k == KeyEvent.VK_F8) {
                            sound.mute();
                            repaint();
                            return;
                        }
                        if (k == KeyEvent.VK_H && playing()) {
                            say(CaseObjectives.next(bodySeen, recovered, found, talked, solved));
                            return;
                        }
                        if (k == KeyEvent.VK_F5) {
                            saveGame();
                            return;
                        }
                        if (k == KeyEvent.VK_F9) {
                            loadGame();
                            return;
                        }
                        if (!paused
                                && !resetPrompt
                                && (interviews.active() >= 0
                                        || showdown.active() >= 0
                                        || witnesses.active() >= 0
                                        || visuals.epilogueOpen())
                                && (k == KeyEvent.VK_SPACE || k == KeyEvent.VK_ENTER)) {
                            visuals.finishLine();
                            repaint();
                            return;
                        }
                        if (k == KeyEvent.VK_ENTER) {
                            if (resetPrompt) {
                                resetCase();
                                resetPrompt = false;
                            } else if (inspecting) inspecting = false;
                            else if (!started) {
                                started = true;
                                start = System.nanoTime();
                            }
                        }
                        if (k == KeyEvent.VK_ESCAPE) {
                            if (resetPrompt) resetPrompt = false;
                            else if (paused) paused = false;
                            else if (witnesses.active() >= 0) witnesses.close();
                            else if (showdown.active() >= 0) showdown.close();
                            else if (interviews.active() >= 0) interviews.close();
                            else if (inspecting) inspecting = false;
                            else if (board) board = false;
                            else paused = true;
                            keys.clear();
                        }
                        if (k == KeyEvent.VK_TAB) {
                            visuals.closeEpilogue();
                            witnesses.close();
                            interviews.close();
                            showdown.close();
                            board = !board;
                            inspecting = false;
                            keys.clear();
                        }
                        if (k == KeyEvent.VK_M) minimap = !minimap;
                        if (k == KeyEvent.VK_I
                                && held >= 0
                                && !board
                                && !paused
                                && !resetPrompt
                                && interviews.active() < 0
                                && showdown.active() < 0) inspecting = !inspecting;
                        if (k == KeyEvent.VK_G) quality = (quality + 1) % 3;
                        if (k == KeyEvent.VK_F11) {
                            Window window = SwingUtilities.getWindowAncestor(InvestigationGUI.this);
                            if (window instanceof JFrame f)
                                f.setExtendedState(
                                        f.getExtendedState() == JFrame.MAXIMIZED_BOTH
                                                ? JFrame.NORMAL
                                                : JFrame.MAXIMIZED_BOTH);
                        }
                        if (k == KeyEvent.VK_E) interact();
                        if (k == KeyEvent.VK_F) accuse();
                        if (k >= KeyEvent.VK_1
                                && k <= KeyEvent.VK_6
                                && recovered[k - KeyEvent.VK_1]) held = k - KeyEvent.VK_1;
                        if (k == KeyEvent.VK_R) {
                            keys.clear();
                            resetPrompt = true;
                        }
                        updateMouseCapture();
                    }

                    public void keyReleased(KeyEvent e) {
                        keys.remove(e.getKeyCode());
                    }
                });
        setFocusTraversalKeysEnabled(false);
        addFocusListener(
                new FocusAdapter() {
                    public void focusLost(FocusEvent e) {
                        keys.clear();
                        if (started && !solved) paused = true;
                        mouse.setCaptured(false);
                    }

                    public void focusGained(FocusEvent e) {
                        updateMouseCapture();
                    }
                });
        addMouseListener(
                new MouseAdapter() {
                    public void mousePressed(MouseEvent e) {
                        dragX = e.getX();
                        dragY = e.getY();
                        requestFocusInWindow();
                        if (mouse.isCaptured()) {
                            if (SwingUtilities.isLeftMouseButton(e)) interact();
                            else if (SwingUtilities.isRightMouseButton(e) && held >= 0)
                                inspecting = true;
                        } else {
                            String action =
                                    visuals.actionAt(logicalX(e.getX()), logicalY(e.getY()));
                            if (!action.isEmpty()) handleAction(action);
                        }
                        updateMouseCapture();
                    }
                });
        addMouseMotionListener(
                new MouseMotionAdapter() {
                    public void mouseDragged(MouseEvent e) {
                        if (mouse.isCaptured()) mouse.motion(e.getLocationOnScreen());
                        else if (inspecting) visuals.rotate((e.getX() - dragX) * .018);
                        dragX = e.getX();
                        dragY = e.getY();
                    }

                    public void mouseMoved(MouseEvent e) {
                        if (mouse.isCaptured()) {
                            mouse.motion(e.getLocationOnScreen());
                            return;
                        }
                        int xx = logicalX(e.getX()), yy = logicalY(e.getY());
                        visuals.hover(xx, yy);
                        setCursor(
                                Cursor.getPredefinedCursor(
                                        visuals.actionAt(xx, yy).isEmpty()
                                                ? Cursor.DEFAULT_CURSOR
                                                : Cursor.HAND_CURSOR));
                    }
                });
        sync();
        timer = new javax.swing.Timer(24, e -> tick());
        timer.start();
        sound.start();
    }

    private double viewScale() {
        return Math.min(getWidth() / 1280.0, getHeight() / 800.0);
    }

    private int logicalX(int x) {
        double scale = viewScale();
        return (int) Math.floor((x - (getWidth() - 1280 * scale) / 2) / scale);
    }

    private int logicalY(int y) {
        double scale = viewScale();
        return (int) Math.floor((y - (getHeight() - 800 * scale) / 2) / scale);
    }

    private boolean playing() {
        return started
                && !paused
                && !board
                && !solved
                && !inspecting
                && !resetPrompt
                && !closed
                && interviews.active() < 0
                && showdown.active() < 0
                && witnesses.active() < 0
                && System.nanoTime() >= stairCutUntil;
    }

    private void look(int dx, int dy) {
        angle += dx * .0035;
        pitch = Math.max(-1.05, Math.min(1.05, pitch - dy * .0035));
    }

    private void updateMouseCapture() {
        try {
            mouse.setCaptured(playing() && isShowing() && isFocusOwner());
        } catch (RuntimeException error) {
            paused = true;
            keys.clear();
            say("Mouse capture failed. " + error.getMessage() + ". Press Esc to retry.");
        }
    }

    private void sync() {
        try {
            actual = Map.copyOf(bridge.update(engine, visuals.selectedSuspect()));
            fault = "";
        } catch (Exception e) {
            actual = Map.of();
            fault = "CIRCUIT FAULT: " + e.getMessage();
            message = "Accusation disabled. Check the Arduino connection and restart the game.";
            messageUntil = Long.MAX_VALUE;
        }
    }

    private void resetCase() {
        engine.reset();
        Arrays.fill(found, false);
        Arrays.fill(recovered, false);
        Arrays.fill(talked, false);
        examinations.reset();
        caseSeconds = 0;
        chatter = 0;
        npcs.reset();
        house.reset();
        visuals.resetSightings();
        visuals.closeEpilogue();
        stepDistance = 0;
        stairCutUntil = 0;
        stairLinkCooldown = 0;
        witnesses.close();
        bodySeen = false;
        solved = false;
        held = -1;
        wrong = 0;
        interviews.reset();
        showdown.reset();
        boardTab = 2;
        visuals.resetJournal();
        x = 3.5;
        y = 10.5;
        angle = Math.atan2(5.1 - y, 5 - x);
        pitch = -.035;
        board = false;
        paused = false;
        inspecting = false;
        resetPrompt = false;
        keys.clear();
        start = System.nanoTime();
        sync();
        say("New case. Every circuit input has been reset.");
    }

    private void say(String s) {
        message = s;
        messageUntil = System.nanoTime() + 7_000_000_000L;
    }

    private static String bits(boolean[] values) {
        StringBuilder b = new StringBuilder();
        for (boolean v : values) b.append(v ? '1' : '0');
        return b.toString();
    }

    private static void copyBits(String value, boolean[] values) {
        for (int i = 0; i < values.length; i++) values[i] = value.charAt(i) == '1';
    }

    private CaseSave.Snapshot snapshot() {
        house.visit(x, y);
        return new CaseSave.Snapshot(
                bits(recovered),
                bits(found),
                examinations.savedRead(),
                interviews.savedQuestions(),
                interviews.savedPresentations(),
                bodySeen,
                solved,
                held,
                wrong,
                x,
                y,
                angle,
                pitch,
                caseSeconds,
                chatter,
                npcs.save(),
                house.save());
    }

    private void restore(CaseSave.Snapshot s) throws java.io.IOException {

        boolean[] savedFound = new boolean[6];
        copyBits(s.verified(), savedFound);
        HouseDiscovery checkedHouse = new HouseDiscovery();
        checkedHouse.restore(s.discoveries());
        if (HouseLayout.wall(s.x(), s.z())
                || !HouseLayout.allowed(HouseLayout.room(s.x(), s.z()), savedFound)
                || HouseLayout.sealed(s.x(), s.z(), savedFound)
                || visuals.blocks(s.x() - .2, s.z() - .2)
                || visuals.blocks(s.x() + .2, s.z() + .2))
            throw new java.io.IOException("Saved location is obstructed");
        resetCase();
        copyBits(s.recovered(), recovered);
        copyBits(s.verified(), found);
        examinations.restore(s.read(), found);
        interviews.restore(s.asked(), s.presented());
        for (int i = 0; i < 3; i++) talked[i] = interviews.complete(i);
        bodySeen = s.body();
        held = s.held();
        wrong = s.wrong();
        x = s.x();
        y = s.z();
        angle = s.yaw();
        pitch = s.pitch();
        caseSeconds = s.seconds();
        chatter = s.chatter();
        npcs.restore(s.npcRoutes());
        house.restore(s.discoveries());
        house.visit(x, y);
        started = true;
        paused = true;
        recordEvidence();
        solved =
                s.solved()
                        && fault.isEmpty()
                        && progress() == 10
                        && Boolean.TRUE.equals(actual.get("QC"))
                        && Boolean.TRUE.equals(actual.get("V"));
        keys.clear();
        mouse.setCaptured(false);
        say(
                fault.isEmpty()
                        ? "Case loaded. Evidence restored and checked through Arduino. Press Esc to continue."
                        : "Case loaded, but circuit readback failed. Accusations remain blocked.");
    }

    private void autoCheckpoint() {
        if (Boolean.getBoolean("coc.selfTest") && !Boolean.getBoolean("coc.testCheckpoint")
                || !started
                || closed
                || !fault.isEmpty()) return;
        CaseSave.Snapshot checkpoint = snapshot();
        checkpointStatus = "Saving checkpoint...";
        checkpointWriter.execute(
                () -> {
                    try {
                        CaseSave.save(checkpointFile, checkpoint);
                        checkpointReady = true;
                        checkpointStatus = "Checkpoint saved / manual save stays separate";
                    } catch (Exception error) {
                        checkpointStatus = "Checkpoint unavailable / use F5 to save manually";
                    }
                });
    }

    private void loadCheckpoint() {
        if (closed || resetPrompt) return;
        keys.clear();
        mouse.setCaptured(false);
        try {
            restore(CaseSave.load(checkpointFile));
            say("Checkpoint restored. Press Esc to continue.");
        } catch (Exception error) {
            paused = started;
            say("Checkpoint could not be loaded; current case kept. " + error.getMessage());
        }
    }

    private void saveGame() {
        if (!started || resetPrompt || closed) return;
        keys.clear();
        mouse.setCaptured(false);
        paused = true;
        try {
            CaseSave.save(saveFile, snapshot());
            say("Case saved. F9 loads your saved case.");
        } catch (Exception e) {
            say("Save failed: " + e.getMessage());
        }
    }

    private void loadGame() {
        if (resetPrompt || closed) return;
        keys.clear();
        mouse.setCaptured(false);
        try {
            restore(CaseSave.load(saveFile));
        } catch (Exception e) {
            paused = started;
            say("Load failed; current investigation kept: " + e.getMessage());
        }
    }

    private int progress() {
        int n = bodySeen ? 1 : 0;
        for (boolean b : found) if (b) n++;
        for (boolean b : talked) if (b) n++;
        return n;
    }

    private boolean wall(double px, double py) {
        return WillowCase.wall(px, py) || HouseLayout.sealed(px, py, found);
    }

    private boolean clear(double px, double py) {
        double d = Math.hypot(px - x, py - y);
        for (double t = .1; t < d; t += .08)
            if (wall(x + (px - x) * t / d, y + (py - y) * t / d)) return false;
        return true;
    }

    private static double wrap(double a) {
        return Math.atan2(Math.sin(a), Math.cos(a));
    }

    private Thing target() {
        Thing result = null;
        double best = 1.7;
        for (Thing t : things) {
            if (t.kind == 0 && recovered[t.id]) continue;
            if (t.kind == 1)
                t = new Thing(npcs.pose(t.id).x(), npcs.pose(t.id).z(), t.kind, t.id, t.label);
            double d = Math.hypot(t.x - x, t.y - y);
            if (d < best
                    && Math.abs(wrap(Math.atan2(t.y - y, t.x - x) - angle)) < .55
                    && (t.kind == 8 ? clear(t.x + (x < t.x ? -.3 : .3), t.y) : clear(t.x, t.y))) {
                result = t;
                best = d;
            }
        }
        return result;
    }

    private void interact() {
        if (!playing()) return;
        Thing t = target();
        if (t == null) {
            say("Move closer and face an object or suspect.");
            return;
        }

        if (t.kind == 9) {
            sound.cue("paper");
            witnesses.open(t.id);
            keys.clear();
            mouse.setCaptured(false);
            return;
        }
        if (t.kind == 7) {
            boolean fresh = !house.notes[t.id];
            house.notes[t.id] = true;
            sound.cue("paper");
            if (fresh) autoCheckpoint();
            say(HouseLayout.NOTE_TEXT[t.id]);
            messageUntil = System.nanoTime() + 16_000_000_000L;
            return;
        }
        if (t.kind == 8) {
            say(
                    found[t.id]
                            ? "The access seal has been cleared. You may enter."
                            : t.id == 5
                                    ? "The conservatory is sealed until you verify the scene log."
                                    : "The archive is sealed until you verify the witness file.");
            return;
        }
        if (t.kind == 2) {
            boolean fresh = !bodySeen;
            bodySeen = true;
            if (fresh) autoCheckpoint();
            sound.cue("paper");
            say(
                    "Daniel Ward: seated, collar raised, blood on cardigan. A shot was heard, but cause of death needs Dr. Shaw's report. The cup is missing.");
        } else if (t.kind == 1) {
            sound.cue("paper");
            interviews.open(t.id);
            visuals.evidenceChoices(false);
            keys.clear();
            mouse.setCaptured(false);
        } else {
            if (!fault.isEmpty()) {
                say("Resolve the circuit fault before collecting more evidence.");
                return;
            }
            recovered[t.id] = true;
            held = t.id;
            recordEvidence();
            autoCheckpoint();
            sound.cue("paper");
            inspecting = true;
            keys.clear();
            mouse.setCaptured(false);
        }
    }

    private void recordEvidence() {
        for (int i = 0; i < 3; i++) {
            StringBuilder bits = new StringBuilder();
            for (int j = 0; j < 6; j++) bits.append(recovered[j] ? CASE_BITS[i].charAt(j) : '0');
            try {
                engine.setEvidence("" + (char) ('A' + i), bits.toString());
            } catch (game.InvalidEvidenceException ex) {
                throw new IllegalStateException(ex);
            }
        }
        // Show a unique active guilt output on the one physical LED.
        var results = engine.evaluateBoard();
        int active = -1, count = 0;
        for (int i = 0; i < 3; i++)
            if (results.get("" + (char) ('A' + i)).isGuilty()) {
                active = i;
                count++;
            }
        if (count == 1) visuals.selectSuspect(active);
        sync();
        if (fault.isEmpty() && held >= 0 && found[held]) say(REPORTS[held]);
    }

    private void accuse() {
        if (!playing()) return;
        if (!fault.isEmpty()) {
            say("Circuit feedback is unavailable. Accusation blocked.");
            return;
        }
        Thing t = target();
        if (t == null || t.kind != 1) {
            say("Stand near a suspect and face them, then press F.");
            return;
        }
        if (progress() != 10) {
            say("Finish all six evidence reports, examine the victim and interview everyone.");
            return;
        }
        beginShowdown(t.id);
    }

    private void beginShowdown(int suspect) {
        if (progress() != 10 || solved) return;
        visuals.selectSuspect(suspect);
        sync();
        if (!fault.isEmpty()) return;
        interviews.close();
        showdown.open(suspect, engine.getSuspects().get(suspect).getEvidence().getBits());
        keys.clear();
        mouse.setCaptured(false);
    }

    private void submitCase() {
        if (showdown.active() < 0
                || showdown.step() != 6
                || showdown.result() != AccusationShowdown.Result.PENDING) return;
        sync();
        if (!fault.isEmpty()) return;
        var outcome = showdown.finish(actual);
        if (outcome == AccusationShowdown.Result.ACCEPTED) {
            solved = true;
            keys.clear();
        } else wrong++;
        autoCheckpoint();
        if (solved) sound.cue("finding");
    }

    private void tick() {
        updateMouseCapture();
        long now = System.nanoTime();
        double dt = Math.min(.05, (now - last) / 1e9);
        last = now;
        if (playing()) {
            int previousRoom = HouseLayout.room(x, y);
            house.visit(x, y);
            double lastWorldX = HouseLayout.worldX(x), lastWorldZ = HouseLayout.worldZ(x, y);
            caseSeconds += dt;
            npcs.tick(dt, caseSeconds, x, y, (px, pz) -> wall(px, pz) || visuals.blocks(px, pz));
            double turn =
                    (keys.contains(KeyEvent.VK_RIGHT) ? 1 : 0)
                            - (keys.contains(KeyEvent.VK_LEFT) ? 1 : 0);
            angle += turn * dt * 1.9;
            pitch =
                    Math.max(
                            -1.05,
                            Math.min(
                                    1.05,
                                    pitch
                                            + dt
                                                    * ((keys.contains(KeyEvent.VK_UP) ? 1 : 0)
                                                            - (keys.contains(KeyEvent.VK_DOWN)
                                                                    ? 1
                                                                    : 0))));
            double f =
                    (keys.contains(KeyEvent.VK_W) ? 1 : 0) - (keys.contains(KeyEvent.VK_S) ? 1 : 0);
            double s =
                    (keys.contains(KeyEvent.VK_D) ? 1 : 0) - (keys.contains(KeyEvent.VK_A) ? 1 : 0);
            double length = Math.hypot(f, s);
            if (length > 0) {
                double speed = (keys.contains(KeyEvent.VK_SHIFT) ? 3.3 : 2.2) * dt / length;
                double nx = x + (Math.cos(angle) * f - Math.sin(angle) * s) * speed;
                double ny = y + (Math.sin(angle) * f + Math.cos(angle) * s) * speed;
                if (!blocked(nx - .2, y - .2)
                        && !blocked(nx + .2, y - .2)
                        && !blocked(nx - .2, y + .2)
                        && !blocked(nx + .2, y + .2)) x = nx;
                if (!blocked(x - .2, ny - .2)
                        && !blocked(x + .2, ny - .2)
                        && !blocked(x - .2, ny + .2)
                        && !blocked(x + .2, ny + .2)) y = ny;
                walk += dt * 9;
            }

            int room = HouseLayout.room(x, y);
            if (room >= 0 && room != previousRoom && !house.visited[room])
                say(HouseLayout.ROOMS[room].detail());
            house.visit(x, y);
            stepDistance +=
                    Math.hypot(
                            HouseLayout.worldX(x) - lastWorldX,
                            HouseLayout.worldZ(x, y) - lastWorldZ);
            if (stepDistance > .67) {
                stepDistance %= .67;
                sound.cue("step" + (footstep++ % 4));
            }
        }
        repaint();
    }

    private boolean blocked(double x, double z) {
        if (wall(x, z) || visuals.blocks(x, z) || npcs.blocks(x, z)) return true;
        for (Witnesses.Person p : Witnesses.PEOPLE)
            if (Math.hypot(x - p.x(), z - p.z()) < .29) return true;
        return false;
    }

    private void handleAction(String action) {
        keys.clear();
        if (action.equals("lastwords") || action.equals("lastwords-next")) {
            if (solved
                    && Boolean.TRUE.equals(actual.get("QC"))
                    && Boolean.TRUE.equals(actual.get("V"))) {
                if (action.equals("lastwords")) visuals.openEpilogue();
                else visuals.nextEpilogue();
                sound.cue("paper");
            }
            return;
        }
        if (action.equals("sound")) {
            sound.mute();
            repaint();
            return;
        }
        if (action.equals("guidance")) {
            say(CaseObjectives.next(bodySeen, recovered, found, talked, solved));
            return;
        }
        if (action.equals("checkpoint")) {
            loadCheckpoint();
            return;
        }
        if (action.equals("wleave")) {
            witnesses.close();
            updateMouseCapture();
            return;
        }
        if (action.startsWith("wq")) {
            if (witnesses.active() >= 0 && !paused && !resetPrompt) {
                int q = Integer.parseInt(action.substring(2));
                boolean fresh = !witnesses.asked(q);
                witnesses.ask(q);
                sound.cue("paper");
                if (fresh) autoCheckpoint();
            }
            return;
        }
        if (action.equals("dialogue-skip")) {
            visuals.finishLine();
            repaint();
            return;
        }
        if (action.equals("dialogue-evidence") || action.equals("dialogue-questions")) {
            if (interviews.active() >= 0 && !paused && !resetPrompt)
                visuals.evidenceChoices(action.equals("dialogue-evidence"));
            repaint();
            return;
        }
        if (action.equals("accuse-dialogue")) {
            if (interviews.active() >= 0 && !paused && !resetPrompt)
                beginShowdown(interviews.active());
            return;
        }
        if (action.equals("case-exit") || action.equals("case-review")) {
            showdown.close();
            if (action.equals("case-review")) {
                boardTab = 2;
                board = true;
            }
            updateMouseCapture();
            return;
        }
        if (action.startsWith("case-")) {
            if (showdown.active() < 0 || paused || resetPrompt || solved) return;
            if (action.startsWith("case-e"))
                showdown.present(Integer.parseInt(action.substring(6)), found);
            else if (action.startsWith("case-defend"))
                showdown.defend(Integer.parseInt(action.substring(11)));
            else if (action.equals("case-submit")) submitCase();
            repaint();
            return;
        }
        if (action.equals("toggle-detail")) {
            if (inspecting && held >= 0 && !paused && !resetPrompt)
                visuals.toggleEvidenceDetail(held);
            return;
        }
        if (action.equals("examine-detail") || action.startsWith("interpret")) {
            if (!inspecting
                    || paused
                    || resetPrompt
                    || solved
                    || held < 0
                    || !recovered[held]
                    || found[held]) return;
            if (action.equals("examine-detail")) {
                examinations.examine(held);
                visuals.showEvidenceDetail(held);
            } else if (fault.isEmpty()
                    && examinations.answer(held, Integer.parseInt(action.substring(9)))) {
                found[held] = true;
                recordEvidence();
                autoCheckpoint();
                if (fault.isEmpty()) sound.cue("finding");
            }
            repaint();
            return;
        }
        if (action.equals("end-interview")) {
            interviews.close();
            updateMouseCapture();
            return;
        }
        if (action.startsWith("ask") || action.startsWith("present")) {
            if (interviews.active() < 0 || paused || resetPrompt || solved) return;
            int suspect = interviews.active();
            boolean completeBefore = talked[suspect];
            if (action.startsWith("ask")) interviews.ask(Integer.parseInt(action.substring(3)));
            else if (interviews.present(Integer.parseInt(action.substring(7)), found))
                autoCheckpoint();
            talked[suspect] = interviews.complete(suspect);
            sound.cue("paper");
            if (!completeBefore && talked[suspect]) autoCheckpoint();
            repaint();
            return;
        }
        if (action.startsWith("hold")) {
            int id = Integer.parseInt(action.substring(4));
            if (recovered[id]) held = id;
            return;
        }
        switch (action) {
            case "tab2" -> {
                boardTab = 2;
            }
            case "tab3" -> {
                boardTab = 3;
            }
            case "journal-prev" -> visuals.journalPage(-1);
            case "journal-next" -> visuals.journalPage(1);
            case "reconstruction" -> {
                board = true;
                boardTab = 2;
                visuals.reconstruction();
            }
            case "save" -> saveGame();
            case "load" -> loadGame();
            case "start" -> {
                started = true;
                paused = false;
                start = System.nanoTime();
            }
            case "resume" -> paused = false;
            case "board" -> {
                board = true;
                inspecting = false;
            }
            case "close" -> board = false;
            case "inspect" -> {
                if (held >= 0) inspecting = !inspecting;
            }
            case "quality" -> quality = (quality + 1) % 3;
            case "reset" -> resetPrompt = true;
            case "restart" -> {
                resetCase();
                resetPrompt = false;
            }
            case "cancel-reset" -> resetPrompt = false;
            case "quit" -> {
                Window window = SwingUtilities.getWindowAncestor(this);
                if (window != null)
                    window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING));
            }
            default -> {}
        }
        repaint();
    }

    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        double scale = viewScale();
        g.translate((getWidth() - 1280 * scale) / 2, (getHeight() - 800 * scale) / 2);
        g.scale(scale, scale);
        g.clipRect(0, 0, 1280, 800);
        Thing t = target();
        visuals.checkpoint(checkpointReady, checkpointStatus);
        visuals.audioMuted(sound.muted());
        visuals.animationSeconds(caseSeconds);
        int speaking = showdown.active() >= 0 ? showdown.active() : interviews.active();
        visuals.actors(speaking >= 0 ? npcs.interview(speaking, x, y) : npcs.poses());
        visuals.nearbyDialogue(playing() ? npcs.subtitle(caseSeconds, x, y, this::clear) : "");
        GameVisuals.State state =
                new GameVisuals.State(
                        x,
                        y,
                        angle,
                        pitch,
                        System.nanoTime(),
                        found,
                        recovered,
                        talked,
                        started,
                        paused,
                        solved,
                        board,
                        inspecting,
                        minimap,
                        resetPrompt,
                        held,
                        wrong,
                        progress(),
                        quality,
                        boardTab,
                        t == null ? "" : t.label,
                        t == null ? -1 : t.kind,
                        System.nanoTime() < messageUntil ? message : "",
                        fault,
                        actual);
        visuals.paint(g, state);
        g.dispose();
    }

    public BufferedImage preview() {
        setSize(1280, 800);
        BufferedImage img = new BufferedImage(1280, 800, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        paint(g);
        g.dispose();
        return img;
    }

    public void selfTest() {
        try {
            for (int pattern = 0; pattern < 8; pattern++) {
                for (int i = 0; i < 3; i++)
                    engine.setEvidence(
                            "" + (char) ('A' + i), (pattern & (4 >> i)) != 0 ? "111101" : "111111");
                var values = bridge.update(engine);
                if (values.get("V") != (Integer.bitCount(pattern) == 1))
                    throw new AssertionError("verdict " + pattern);
            }
            for (String id : java.util.List.of("A", "B", "C"))
                for (int mask = 0; mask < 64; mask++) {
                    engine.reset();
                    engine.setEvidence(
                            id,
                            String.format("%6s", Integer.toBinaryString(mask)).replace(' ', '0'));
                    bridge.update(engine);
                }
            resetCase();
            for (int i = 0; i < 3; i++) {
                engine.setEvidence("" + (char) ('A' + i), CASE_BITS[i]);
                if (!Boolean.TRUE.equals(bridge.update(engine).get("QC")) && i == 2)
                    throw new AssertionError("Willow Hall solution");
            }
            if (!Boolean.TRUE.equals(bridge.update(engine).get("V")))
                throw new AssertionError("Case verdict");
            resetCase();
            for (Thing t : things)
                if (t.kind != 8 && wall(t.x, t.y)) throw new AssertionError("Object inside wall");
            if (progress() != 0 || held != -1 || Boolean.TRUE.equals(actual.get("V")))
                throw new AssertionError("Reset");
            preview();
            System.out.println(
                    "PASS: 200 actual Arduino vectors, case solution, reset, object placement, rendering");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Test the real gameplay handlers against the actual simulator. */
    public void gameplayChecks(Path output) throws Exception {
        java.nio.file.Files.createDirectories(output);
        javax.imageio.ImageIO.setUseCache(false);
        timer.stop();
        resetCase();
        started = false;
        require(
                !WillowCase.pageUnlocked(4, found, false),
                "reconstruction stays locked before the accusation");
        savePreview(output, "01-start.png");
        require(
                visuals.actionAt(150, 475).equals("start")
                        && visuals.actionAt(150, 540).equals("quit"),
                "game menu hit targets match visible controls");
        started = true;
        x = 10.7;
        y = 3.5;
        angle = 0;
        require(playing(), "ordinary gameplay requests mouse capture");
        double yawBefore = angle, pitchBefore = pitch;
        look(40, -20);
        require(
                angle > yawBefore && pitch > pitchBefore,
                "mouse delta turns and looks up without dragging");
        look(0, 100_000);
        require(pitch == -1.05, "mouse pitch is clamped");
        pitch = pitchBefore;
        angle = yawBefore;
        paused = true;
        require(!playing(), "pause releases mouse capture");
        paused = false;
        board = true;
        require(!playing(), "evidence screen releases mouse capture");
        board = false;
        inspecting = true;
        require(!playing(), "inspection releases mouse capture");
        inspecting = false;
        resetPrompt = true;
        require(!playing(), "restart dialog releases mouse capture");
        resetPrompt = false;
        accuse();
        require(!solved && wrong == 0, "uninvestigated accusation blocked");
        for (Thing t : things) {
            if (t.kind >= 6) continue; // Expansion handlers have their own end-to-end checks.
            Map<String, Boolean> beforePickup = Map.copyOf(actual);
            int beforeProgress = progress();
            x = (t.kind == 1 ? npcs.pose(t.id).x() : t.x) - .8;
            y = t.kind == 1 ? npcs.pose(t.id).z() : t.y;
            angle = 0;
            interact();
            if (t.kind == 0) {
                require(
                        recovered[t.id] && !found[t.id] && inspecting && !playing(),
                        "pickup opens inspection without verifying evidence");
                require(
                        actual.equals(bridge.update(engine, visuals.selectedSuspect()))
                                && progress() == beforeProgress,
                        "pickup updates the circuit without verifying the lead");
                beforePickup = Map.copyOf(actual);
                if (t.id == 0) {
                    handleAction("inspect");
                    require(
                            playing() && recovered[0] && !found[0],
                            "unchecked item can be put away without awarding a clue");
                    handleAction("hold0");
                    handleAction("inspect");
                }
                int answer = examinations.task(t.id).correct();
                handleAction("interpret" + answer);
                require(!found[t.id], "unread evidence cannot be recorded");
                if (t.id == 0) {
                    savePreview(output, "13-evidence-before-reading.png");
                    require(
                            visuals.actionAt(130, 650).equals("examine-detail"),
                            "detail control matches its visible hit target");
                }
                handleAction("examine-detail");
                handleAction("interpret" + ((answer + 1) % 3));
                require(
                        !found[t.id] && actual.equals(beforePickup) && progress() == beforeProgress,
                        "wrong interpretation does not change circuit or progress");
                if (t.id == 0) {
                    savePreview(output, "14-print-interpretation.png");
                    require(
                            visuals.actionAt(700, 375).equals("interpret0"),
                            "interpretation control matches its visible hit target");
                }
                handleAction("interpret" + answer);
                require(
                        found[t.id] && progress() == beforeProgress + 1,
                        "correct interpretation verifies exactly one evidence lead");
                handleAction("inspect");
            }
            if (t.kind == 1) {
                require(
                        interviews.active() == t.id && !talked[t.id] && !playing(),
                        "opening a suspect conversation releases capture without awarding a lead");
                String routeBefore = npcs.save();
                last = System.nanoTime() - 50_000_000L;
                tick();
                require(npcs.save().equals(routeBefore), "interview pauses NPC walking routes");
                handleAction("ask0");
                handleAction("ask1");
                require(!talked[t.id], "two questions do not complete the interview");
                handleAction("ask2");
                require(talked[t.id], "three questions record the interview");
                if (t.id == 0) {
                    Map<String, Boolean> beforeInterview = Map.copyOf(actual);
                    handleAction("present2");
                    require(
                            interviews.note().contains("Account challenged"),
                            "timeline confronts Emma's library lie");
                    require(
                            actual.equals(beforeInterview),
                            "conversation does not overwrite actual circuit outputs");
                    savePreview(output, "19-dialogue-revealing.png");
                    require(
                            visuals.actionAt(1000, 400).isEmpty()
                                    && visuals.actionAt(1000, 670).equals("dialogue-skip"),
                            "choices wait for the spoken line and the textbox offers reveal");
                    visuals.finishLine();
                    savePreview(output, "12-emma-questioning.png");
                    require(
                            visuals.actionAt(1000, 400).equals("end-interview"),
                            "visual novel conversation choices match visible hit targets");
                }
                if (t.id == 2) {
                    Map<String, Boolean> beforeCall = Map.copyOf(actual);
                    handleAction("present3");
                    require(
                            interviews.note().contains("Account challenged")
                                    && actual.equals(beforeCall),
                            "Martha's concealed-neck knowledge is confronted without rewriting the evidence");
                    visuals.finishLine();
                    savePreview(output, "28-martha-call-confrontation.png");
                }
                handleAction("end-interview");
                require(
                        interviews.active() < 0 && playing(),
                        "leaving conversation returns to gameplay");
            }
        }
        require(progress() == 10, "six reports, victim and three interviews");
        require(
                actual.equals(Map.of("QA", false, "QB", false, "QC", true, "V", true)),
                "Willow Hall evidence produces actual QA0 QB0 QC1 V1");
        require(
                engine.getSuspects().get(0).getEvidence().getBits().equals("000001")
                        && engine.getSuspects().get(1).getEvidence().getBits().equals("010011")
                        && engine.getSuspects().get(2).getEvidence().getBits().equals("111101"),
                "all eighteen collected input values reach the game engine");
        x = 8.5;
        y = 10.5;
        angle = -1;
        held = 0;
        messageUntil = 0;
        savePreview(output, "02-scene-held-evidence.png");
        board = true;
        require(visuals.actionAt(180, 219).equals("tab2")
                        && visuals.actionAt(390, 219).equals("tab3")
                        && visuals.actionAt(1130, 150).equals("close"),
                "casebook exposes only notes and close controls");
        board = false;
        handleAction("hold2");
        require(held == 2, "inventory selects a collected 3D object");
        handleAction("inspect");
        require(inspecting, "3D inspection opens");
        savePreview(output, "07-model-inspection.png");
        handleAction("inspect");
        require(!inspecting, "3D inspection closes");
        board = true;
        boardTab = 2;
        int oldQuality = quality;
        handleAction("quality");
        require(quality == (oldQuality + 1) % 3, "render quality cycles");
        quality = oldQuality;
        handleAction("reset");
        handleAction("cancel-reset");
        require(!resetPrompt && progress() == 10, "cancelled restart preserves investigation");
        paused = true;
        savePreview(output, "09-pause.png");
        paused = false;
        resetPrompt = true;
        savePreview(output, "10-restart.png");
        resetPrompt = false;
        x = 4.9;
        y = 4.5;
        angle = Math.atan2(WillowCase.BODY_Z - y, WillowCase.BODY_X - x);
        savePreview(output, "04-victim.png");
        x = 10.7;
        y = 6.5;
        angle = 0;
        accuse();
        require(
                showdown.active() == 1 && !solved && !playing(),
                "accusation opens staged dialogue and releases capture");
        handleAction("case-submit");
        require(!solved && wrong == 0, "premature showdown submission is blocked");
        for (int e : new int[] {0, 1, 2, 4, 5}) handleAction("case-e" + e);
        handleAction("case-defend1");
        handleAction("case-submit");
        require(!solved && wrong == 1, "wrong suspect rejected without closing case");
        visuals.finishLine();
        savePreview(output, "17-showdown-rejected.png");
        handleAction("case-submit");
        require(wrong == 1, "repeated final read does not count a second accusation");
        handleAction("case-exit");
        x = npcs.pose(0).x() - .8;
        y = npcs.pose(0).z();
        angle = 0;
        accuse();
        for (int e : new int[] {0, 1, 2, 4, 5}) handleAction("case-e" + e);
        handleAction("case-defend1");
        handleAction("case-submit");
        require(
                !solved && wrong == 2,
                "Emma's gun prints and concealment do not pass the lethal-porcelain case");
        handleAction("case-exit");
        x = npcs.pose(2).x() - .8;
        y = npcs.pose(2).z();
        angle = 0;
        accuse();
        Map<String, Boolean> beforeShowdown = Map.copyOf(actual);
        handleAction("case-e4");
        require(showdown.step() == 0, "unrelated exhibit does not advance the case");
        handleAction("case-e0");
        handleAction("case-e1");
        visuals.finishLine();
        savePreview(output, "15-showdown-evidence.png");
        for (int e : new int[] {2, 4, 5}) handleAction("case-e" + e);
        handleAction("case-defend0");
        require(showdown.step() == 5, "one-witness defence answer does not submit the case");
        visuals.finishLine();
        savePreview(output, "16-showdown-defence.png");
        handleAction("case-defend1");
        handleAction("case-submit");
        require(solved, "correct accusation accepted with real verdict");
        require(
                actual.equals(beforeShowdown),
                "showdown presents evidence without rewriting circuit pins");
        visuals.finishLine();
        savePreview(output, "18-showdown-accepted.png");
        require(!playing(), "solved case releases mouse capture");
        handleAction("case-exit");
        handleAction("reconstruction");
        require(
                boardTab == 2 && WillowCase.pageUnlocked(4, found, solved),
                "correct Martha accusation unlocks the authored reconstruction");
        savePreview(output, "29-final-reconstruction.png");
        board = false;
        boardTab = 2;
        savePreview(output, "05-case-closed.png");
        int previous = held;
        interact();
        require(held == previous, "investigation frozen after solving");
        board = true;
        savePreview(output, "06-solved-board-review.png");
        board = false;
        x = 3.5;
        y = 10.5;
        caseSeconds = 71;
        chatter = 4;
        CaseSave.Snapshot completed = snapshot();
        Path saved = output.resolve("roundtrip-save.properties");
        CaseSave.save(saved, completed);
        resetCase();
        restore(CaseSave.load(saved));
        require(
                snapshot().equals(completed)
                        && progress() == 10
                        && Boolean.TRUE.equals(actual.get("V")),
                "saved completed case restores interviews, evidence, timer and actual Arduino readback");
        paused = false;
        solved = false;
        resetCase();
        started = true;
        recovered[0] = true;
        held = 0;
        examinations.examine(0);
        interviews.open(0);
        interviews.ask(0);
        interviews.close();
        CaseSave.Snapshot partial = snapshot();
        CaseSave.save(saved, partial);
        resetCase();
        restore(CaseSave.load(saved));
        require(
                snapshot().equals(partial)
                        && !found[0]
                        && examinations.read(0)
                        && !talked[0]
                        && !Boolean.TRUE.equals(actual.get("V")),
                "partial save preserves unverified item and unfinished interview without awarding clues");
        x = 4.9;
        y = 4.5;
        angle = Math.atan2(WillowCase.BODY_Z - y, WillowCase.BODY_X - x);
        pitch = -.3;
        paused = false;
        savePreview(output, "20-blood-scene.png");

        x = 8.5;
        y = 6.5;
        angle = 0;
        pitch = -.06;
        caseSeconds = 0;
        savePreview(output, "22-suspects-before.png");
        for (int step = 0; step < 80; step++) {
            caseSeconds += .05;
            npcs.tick(.05, caseSeconds, x, y, (px, pz) -> wall(px, pz) || visuals.blocks(px, pz));
        }
        savePreview(output, "23-suspects-moving.png");
        caseSeconds = 5;
        message = "";
        messageUntil = 0;
        savePreview(output, "24-nearby-subtitles.png");
        require(
                !npcs.subtitle(caseSeconds, x, y, this::clear).isEmpty(),
                "nearby suspect speech appears independently of the interview menu");
        require(
                things.stream().noneMatch(t -> t.kind == 3),
                "forensic teammate removed from the scene and interactions");
        board = true;
        boardTab = 2;
        visuals.resetJournal();
        savePreview(output, "30-case-notes.png");
        visuals.journalPage(3);
        savePreview(output, "31-locked-case-notes.png");
        board = false;
        boardTab = 2;
        message = "";
        caseSeconds = 0;
        held = -1;
        x = 2.3;
        y = 6.3;
        angle = Math.PI;
        pitch = .08;
        savePreview(output, "25-window-scenery.png");
        x = 4.4;
        y = 8.6;
        pitch = .04;
        savePreview(output, "26-workshop-windows.png");
        x = 5.1;
        y = 7.48;
        angle = 0;
        pitch = 0;
        savePreview(output, "27-records-sign.png");
        resetCase();
        require(
                progress() == 0 && held == -1 && !solved && wrong == 0,
                "reset clears gameplay state");
        require(
                interviews.active() < 0
                        && !interviews.complete(0)
                        && !interviews.complete(1)
                        && !interviews.complete(2),
                "reset clears interview questions and evidence discussions");
        require(
                showdown.active() < 0 && showdown.step() == 0,
                "reset clears accusation presentation");
        boolean examinationReset = true;
        for (int i = 0; i < 6; i++)
            examinationReset &= !recovered[i] && !found[i] && !examinations.read(i);
        require(examinationReset, "reset clears every recovered item and examination state");
        require(
                actual.equals(Map.of("QA", false, "QB", false, "QC", false, "V", false)),
                "reset clears real guilt and verdict outputs");
        handleAction("hold2");
        require(held == -1, "uncollected objects cannot be held");
        x = 1.25;
        y = 1.5;
        angle = Math.PI;
        keys.add(KeyEvent.VK_W);
        double before = x;
        last = System.nanoTime() - 100_000_000L;
        tick();
        keys.clear();
        require(x == before, "movement cannot cross a wall");
        x = 6;
        y = 3.5;
        require(!clear(8.5, 3.5), "wall blocks interaction visibility");
        keys.add(KeyEvent.VK_W);
        for (FocusListener listener : getFocusListeners())
            listener.focusLost(new FocusEvent(this, FocusEvent.FOCUS_LOST));
        require(keys.isEmpty(), "focus loss clears movement keys");
        require(paused && !mouse.isCaptured(), "focus loss pauses and releases the cursor");
        resetCase();
        started = false;
        message = "";
        messageUntil = Long.MAX_VALUE;
        timer.stop();
        System.out.println(
                "PASS: examinations, interviews, actual circuit, save/load, NPC routes and proximity subtitles");
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        System.out.println("PASS: " + description);
    }

    private void savePreview(Path directory, String name) throws Exception {
        if (System.getProperty("coc.previewDir") == null)
            directory.resolve(name).toFile().deleteOnExit();
        visuals.captureMode(true);
        try {
            if (!javax.imageio.ImageIO.write(preview(), "png", directory.resolve(name).toFile()))
                throw new IllegalStateException("PNG writer missing");
        } finally {
            visuals.captureMode(false);
        }
    }

    public static JFrame launch(GameCircuitBridge bridge) throws Exception {
        if (!SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("Launch on EDT");
        InvestigationGUI panel = new InvestigationGUI(bridge);
        JFrame frame = new JFrame("Crime of Circuit / The Last Cup at Willow Hall");
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.setContentPane(panel);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.addWindowListener(
                new WindowAdapter() {
                    public void windowClosing(WindowEvent e) {
                        if (panel.closed) return;
                        panel.closed = true;
                        panel.timer.stop();
                        panel.mouse.setCaptured(false);
                        panel.sound.close();
                        panel.checkpointWriter.shutdown();
                        bridge.close();
                        frame.dispose();
                    }
                });
        frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        frame.setVisible(true);
        panel.requestFocusInWindow();
        System.out.println("GUI created. Run InvestigationGUI in NetBeans to play.");
        return frame;
    }

    private void houseChecks(Path output) throws Exception {
        resetCase();
        started = true;
        paused = false;
        house.visit(x, y);
        Map<String, Boolean> baseline = Map.copyOf(actual);
        x = 20;
        y = 7.6;
        angle = -Math.PI / 2;
        interact();
        require(
                house.notes[1] && actual.equals(baseline) && progress() == 0,
                "house observations never award evidence or alter actual circuit inputs");
        house.visit(x, y);
        minimap = true;
        savePreview(output, "32-kitchen-discovery.png");
        board = true;
        handleAction("tab3");
        savePreview(output, "36-house-notes.png");
        require(
                visuals.actionAt(780, 219).equals("tab3"),
                "house observations are accessible from the saved notes interface");
        board = false;
        x = 41.5;
        y = 6.7;
        minimap = true;
        savePreview(output, "33-ground-gallery-map.png");
        x = 47;
        y = 3.5;
        angle = -Math.PI / 2;
        house.visit(x, y);
        interact();
        require(house.notes[4], "ground guest-room observation can be read");
        savePreview(output, "34-guest-room.png");
        CaseSave.Snapshot upstairs = snapshot();
        Path file = output.resolve("upstairs-case.properties");
        CaseSave.save(file, upstairs);
        resetCase();
        restore(CaseSave.load(file));
        require(
                HouseLayout.floor(x) == 0 && house.notes[1] && house.notes[4] && house.visited[9],
                "ground-floor location, observations and visited rooms survive atomic case save/load");
        // Legacy version-one files have no optional discoveries property.
        java.util.Properties legacy = new java.util.Properties();
        try (var in = java.nio.file.Files.newInputStream(file)) {
            legacy.load(in);
        }
        legacy.remove("discoveries");
        CaseSave.write(output.resolve("legacy-case.properties"), legacy);
        require(
                CaseSave.load(output.resolve("legacy-case.properties"))
                        .discoveries()
                        .equals(HouseDiscovery.empty()),
                "legacy saves load with an empty discovery map");
        x = 16;
        y = 8;
        angle = 0;
        minimap = true;
        house.visit(x, y);
        savePreview(output, "35-ground-floor.png");
        resetCase();
        started = true;
        paused = false;
        Map<String, Boolean> beforeWitnesses = Map.copyOf(actual);
        for (int id = 0; id < Witnesses.PEOPLE.length; id++) {
            Witnesses.Person person = Witnesses.PEOPLE[id];
            x = person.x();
            y = person.z() + (id == 2 || id == 3 ? -.85 : .85);
            angle = id == 2 || id == 3 ? Math.PI / 2 : -Math.PI / 2;
            require(
                    !blocked(x - .2, y - .2) && !blocked(x + .2, y + .2),
                    "witness speaking position has player-sized clearance");
            interact();
            require(
                    witnesses.active() == id && !playing(),
                    "ground-floor witness " + person.name() + " can be approached and interviewed");
            for (int question = 0; question < 3; question++) handleAction("wq" + question);
            require(
                    witnesses.asked(0)
                            && witnesses.asked(1)
                            && witnesses.asked(2)
                            && actual.equals(beforeWitnesses)
                            && progress() == 0,
                    "witness questions are remembered without granting circuit evidence");
            visuals.finishLine();
            savePreview(output, "37-witness-" + id + ".png");
            require(
                    visuals.actionAt(1000, 365).equals("wleave"),
                    "witness notebook controls match visible choices");
            handleAction("wleave");
            require(
                    witnesses.active() < 0 && playing(),
                    "witness conversation releases back to gameplay");
        }
        CaseSave.save(output.resolve("witness-memory.properties"), snapshot());
        resetCase();
        restore(CaseSave.load(output.resolve("witness-memory.properties")));
        for (boolean asked : house.witnessAsked)
            require(asked, "witness interview memory survives case save/load");
        paused = false;
        x = 29.2;
        y = 6.7;
        angle = 0;
        pitch = 0;
        keys.add(KeyEvent.VK_W);
        double previousX = x;
        for (int frame = 0; frame < 200 && x < 41.5; frame++) {
            last = System.nanoTime() - 50_000_000L;
            tick();
            require(
                    x >= previousX && x - previousX < .14 && HouseLayout.elevation(x, y) == 0,
                    "continuous ground passage, no teleport or height jump");
            previousX = x;
        }
        keys.clear();
        require(x >= 41.5, "WASD reaches witnesses through ground passage");
        angle = Math.PI;
        keys.add(KeyEvent.VK_W);
        for (int frame = 0; frame < 200 && x > 29.2; frame++) {
            last = System.nanoTime() - 50_000_000L;
            tick();
        }
        keys.clear();
        require(x <= 29.2, "WASD returns through ground passage");
        x = 31.8;
        y = 6.7;
        angle = 0;
        pitch = 0;
        messageUntil = 0;
        minimap = false;
        savePreview(output, "38-ground-passage.png");
        resetCase();
        require(house.count() == 0, "new case clears optional house discoveries");
    }

    private void polishChecks(Path output) throws Exception {
        resetCase();
        started = true;
        paused = false;
        board = true;
        boardTab = 2;
        require(!visuals.actionAt(300, 219).equals("tab1")
                        && !visuals.actionAt(970, 219).equals("tab4"),
                "removed casebook tabs have no active controls");
        CaseSave.Snapshot beforeHint = snapshot();
        Map<String, Boolean> circuitBeforeHint = Map.copyOf(actual);
        handleAction("guidance");
        require(
                snapshot().equals(beforeHint) && actual.equals(circuitBeforeHint),
                "optional guidance never awards evidence or changes the circuit");
        String first =
                CaseObjectives.next(false, new boolean[6], new boolean[6], new boolean[3], false)
                        .toLowerCase(Locale.ROOT);
        require(
                !first.contains("martha")
                        && !first.contains("porcelain")
                        && !first.contains("neck")
                        && !first.contains("killer"),
                "opening guidance does not disclose the solution");
        System.setProperty("coc.testCheckpoint", "true");
        try {
            autoCheckpoint();
            checkpointWriter.submit(() -> {}).get(5, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            System.clearProperty("coc.testCheckpoint");
        }
        require(
                checkpointReady
                        && java.nio.file.Files.isRegularFile(checkpointFile)
                        && !checkpointFile.toAbsolutePath().equals(saveFile.toAbsolutePath()),
                "background checkpoint writes an independent atomic save");
        resetCase();
        handleAction("checkpoint");
        require(
                progress() == 6
                        && house.links[HouseDiscovery.pair(0, 3)]
                        && Boolean.TRUE.equals(actual.get("V")),
                "checkpoint recovery restores hypotheses and rechecks actual Arduino outputs");
        boolean beforeMute = sound.muted();
        handleAction("sound");
        require(sound.muted() != beforeMute, "sound toggle responds without blocking gameplay");
        savePreview(output, "40-checkpoint-and-settings.png");
        require(
                visuals.actionAt(720, 552).equals("guidance"),
                "pause guidance control matches its visible target");
        handleAction("sound");
        for (String name :
                new String[] {
                    "willow-theme", "rain", "paper", "finding", "step0", "step1", "step2", "step3"
                }) {
            try (var pcm =
                    javax.sound.sampled.AudioSystem.getAudioInputStream(
                            Path.of("assets", "audio", name + ".wav").toFile())) {
                if (pcm.getFrameLength() <= 0
                        || pcm.getFormat().getChannels() != 1
                        || pcm.getFormat().getSampleSizeInBits() != 16)
                    throw new AssertionError("Invalid original sound asset " + name);
            }
        }
        require(
                true,
                "eight original PCM audio assets decode; no third-party sound service required");
        paused = false;
        handleAction("lastwords");
        require(
                !visuals.epilogueOpen(),
                "ending dialogue is unavailable before an accepted verdict");
        bodySeen = true;
        for (int suspect = 0; suspect < 3; suspect++) {
            interviews.open(suspect);
            for (int q = 0; q < 3; q++) interviews.ask(q);
            talked[suspect] = true;
        }
        interviews.close();
        beginShowdown(2);
        for (int id : new int[] {0, 1, 3, 4, 5}) handleAction("case-e" + id);
        handleAction("case-defend1");
        handleAction("case-submit");
        handleAction("case-exit");
        require(solved, "epilogue test earns an accepted accusation through the real circuit");
        handleAction("lastwords");
        require(visuals.epilogueOpen(), "accepted verdict unlocks the authored final conversation");
        for (int page = 0; page < 4; page++) {
            visuals.finishLine();
            savePreview(output, "41-last-words-" + page + ".png");
            require(
                    visuals.actionAt(1000, 230).equals("lastwords-next"),
                    "ending panel has a usable continue control");
            handleAction("lastwords-next");
        }
        require(!visuals.epilogueOpen(), "the final line returns to the completed case file");
        resetCase();
        started = false;
    }

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--self-test")) {
            ProjectChecks.run();
            return;
        }
        for (Object key : java.util.Collections.list(UIManager.getDefaults().keys()))
            if (UIManager.get(key) instanceof Font)
                UIManager.put(
                        key, new javax.swing.plaf.FontUIResource(Font.SANS_SERIF, Font.PLAIN, 14));
        for (String key :
                new String[] {"OptionPane.background", "Panel.background", "Button.background"})
            UIManager.put(key, Color.BLACK);
        for (String key :
                new String[] {
                    "OptionPane.messageForeground", "Label.foreground", "Button.foreground"
                }) UIManager.put(key, Color.WHITE);
        GameCircuitBridge bridge;
        try {
            bridge = GameCircuitBridge.connect();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    null, e.getMessage(), "Arduino connection", JOptionPane.ERROR_MESSAGE);
            return;
        }
        SwingUtilities.invokeLater(
                () -> {
                    try {
                        launch(bridge);
                    } catch (Throwable e) {
                        bridge.close();
                        JOptionPane.showMessageDialog(
                                null, e.toString(), "Cannot start game", JOptionPane.ERROR_MESSAGE);
                    }
                });
    }
}
