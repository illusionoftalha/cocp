package cocp;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.function.BiConsumer;

/**
 * Relative mouse look with no global hooks. Called only on Swing's EDT. The pointer is centered
 * after movement so looking never stops at a screen edge. A replaceable pointer lets tests verify
 * capture without moving a real cursor.
 */
public final class MouseCapture {
    public interface Pointer {
        Point center();

        void move(Point point);

        void hide();

        void show();
    }

    private final Pointer pointer;
    private final BiConsumer<Integer, Integer> look;
    private boolean captured, awaitingCenter;
    private Point anchor;

    public MouseCapture(Pointer pointer, BiConsumer<Integer, Integer> look) {
        this.pointer = pointer;
        this.look = look;
    }

    public boolean isCaptured() {
        return captured;
    }

    public void setCaptured(boolean enabled) {
        if (enabled == captured) return;
        if (!enabled) {
            captured = false;
            awaitingCenter = false;
            anchor = null;
            pointer.show();
            return;
        }
        try {
            anchor = pointer.center();
            captured = true;
            awaitingCenter = true;
            pointer.hide();
            pointer.move(anchor);
        } catch (RuntimeException error) {
            captured = false;
            awaitingCenter = false;
            anchor = null;
            pointer.show();
            throw error;
        }
    }

    public void motion(Point screen) {
        if (!captured) return;
        Point currentCenter = pointer.center();
        if (!currentCenter.equals(anchor)) {
            anchor = currentCenter;
            awaitingCenter = true;
            pointer.move(anchor);
            return;
        }
        if (screen.equals(anchor)) {
            awaitingCenter = false;
            return;
        } // Ignore Robot's own event.
        if (awaitingCenter) {
            awaitingCenter = false;
            pointer.move(anchor);
            return;
        } // Also handles an already-centered cursor (no warp event).
        look.accept(screen.x - anchor.x, screen.y - anchor.y);
        pointer.move(anchor);
    }

    public static final class NativePointer implements Pointer {
        private final Component component;
        private Robot robot;
        private GraphicsDevice device;
        private Cursor invisible;

        public NativePointer(Component component) {
            this.component = component;
        }

        public Point center() {
            Point p = component.getLocationOnScreen();
            p.translate(component.getWidth() / 2, component.getHeight() / 2);
            return p;
        }

        public void move(Point p) {
            robot.mouseMove(p.x, p.y);
        }

        public void hide() {
            try {
                GraphicsDevice active = component.getGraphicsConfiguration().getDevice();
                if (robot == null || device != active) {
                    robot = new Robot(active);
                    robot.setAutoDelay(0);
                    device = active;
                }
                if (invisible == null)
                    invisible =
                            Toolkit.getDefaultToolkit()
                                    .createCustomCursor(
                                            new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB),
                                            new Point(0, 0),
                                            "Captured mouse");
                component.setCursor(invisible);
            } catch (AWTException | SecurityException error) {
                throw new IllegalStateException("Mouse capture is unavailable", error);
            }
        }

        public void show() {
            component.setCursor(Cursor.getDefaultCursor());
        }
    }

    public static void selfTest() {
        class Fake implements Pointer {
            Point center = new Point(640, 400), last;
            boolean hidden;

            public Point center() {
                return new Point(center);
            }

            public void move(Point p) {
                last = new Point(p);
            }

            public void hide() {
                hidden = true;
            }

            public void show() {
                hidden = false;
            }
        }
        Fake p = new Fake();
        int[] total = {0, 0};
        MouseCapture m =
                new MouseCapture(
                        p,
                        (x, y) -> {
                            total[0] += x;
                            total[1] += y;
                        });
        m.setCaptured(true);
        check(p.hidden && p.last.equals(p.center), "hide and center on capture");
        m.motion(new Point(20, 20));
        check(total[0] == 0, "discard stale capture event");
        m.motion(p.center);
        m.motion(new Point(680, 380));
        check(total[0] == 40 && total[1] == -20, "free mouse movement without dragging");
        m.motion(p.center);
        check(total[0] == 40, "ignore synthetic center motion");
        for (int i = 0; i < 50; i++) {
            m.motion(new Point(650, 400));
            m.motion(p.center);
        }
        check(total[0] == 540, "unlimited turning through repeated recentering");
        p.center = new Point(900, 500);
        m.motion(new Point(650, 400));
        check(total[0] == 540 && p.last.equals(p.center), "resize/reposition cannot turn camera");
        m.setCaptured(false);
        m.motion(new Point(1, 1));
        check(
                !p.hidden && !m.isCaptured() && total[0] == 540,
                "release restores cursor and stops look");
        m.setCaptured(true);
        m.motion(p.center);
        m.motion(new Point(910, 510));
        check(p.hidden && total[0] == 550 && total[1] == -10, "resume captures with fresh anchor");
        m.setCaptured(false);
        System.out.println(
                "PASS: relative mouse capture, no-drag look, synthetic-event filtering, recentering, resize and release/resume");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
