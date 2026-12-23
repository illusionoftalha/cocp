package cocp;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

import javax.sound.sampled.*;

/** Original local PCM cues. Audio failures are optional and never block the game thread. */
public final class GameSound implements AutoCloseable {
    private final ExecutorService worker =
            Executors.newSingleThreadExecutor(
                    r -> {
                        Thread t = new Thread(r, "willow-audio");
                        t.setDaemon(true);
                        return t;
                    });
    private final Map<String, Clip> clips = new HashMap<>();
    private volatile boolean muted, closed;
    private final boolean test = Boolean.getBoolean("coc.selfTest");

    public boolean muted() {
        return muted;
    }

    public void mute() {
        muted = !muted;
        if (test || closed) return;
        worker.execute(
                () -> {
                    for (Clip clip : clips.values()) clip.stop();
                    if (!muted) {
                        loop("willow-theme", -29);
                        loop("rain", -32);
                    }
                });
    }

    public void start() {
        if (test || closed) return;
        worker.execute(
                () -> {
                    if (!muted) {
                        loop("willow-theme", -29);
                        loop("rain", -32);
                    }
                });
    }

    private Clip get(String name) throws Exception {
        if (clips.containsKey(name)) return clips.get(name);
        try (AudioInputStream pcm =
                AudioSystem.getAudioInputStream(
                        Path.of("assets", "audio", name + ".wav").toFile())) {
            Clip clip = AudioSystem.getClip();
            clip.open(pcm);
            clips.put(name, clip);
            return clip;
        }
    }

    private void gain(Clip clip, float db) {
        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl control = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            control.setValue(Math.max(control.getMinimum(), Math.min(control.getMaximum(), db)));
        }
    }

    private void loop(String name, float db) {
        try {
            Clip clip = get(name);
            gain(clip, db);
            if (!clip.isRunning()) {
                clip.setFramePosition(0);
                clip.loop(Clip.LOOP_CONTINUOUSLY);
            }
        } catch (Exception ignored) {
        }
    }

    public void cue(String name) {
        if (test || muted || closed) return;
        worker.execute(
                () -> {
                    if (muted || closed) return;
                    try {
                        Clip clip = get(name);
                        clip.stop();
                        clip.setFramePosition(0);
                        gain(clip, name.equals("finding") ? -15 : -20);
                        clip.start();
                    } catch (Exception ignored) {
                    }
                });
    }

    public void close() {
        if (closed) return;
        closed = true;
        if (!worker.isShutdown())
            worker.execute(
                    () -> {
                        for (Clip clip : clips.values()) {
                            clip.stop();
                            clip.close();
                        }
                        clips.clear();
                    });
        worker.shutdown();
    }
}
