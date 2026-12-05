package com.deihs.mms.util;

import javafx.stage.Stage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.DoubleAdder;

/**
 * Moves the floating settings panel by a screen-space delta.
 *
 * <p>Windows, macOS and X11 honour {@link Stage#setX(double)}, so the panel can
 * be moved directly. Wayland has no protocol for a client to position its own
 * toplevel, and compositors such as niri ignore those requests. Under a niri
 * session the same movement is forwarded to {@code niri msg action
 * move-floating-window}, which moves the focused floating window. The niri
 * bridge is guarded by an environment check, so every other platform keeps the
 * plain JavaFX behaviour.</p>
 */
public final class FloatingWindow {

    /** True only when the process runs inside a niri session with IPC available. */
    private static final boolean NIRI =
            System.getenv("NIRI_SOCKET") != null
                    && System.getenv("WAYLAND_DISPLAY") != null;

    private static final DoubleAdder PENDING_X = new DoubleAdder();
    private static final DoubleAdder PENDING_Y = new DoubleAdder();
    private static final java.util.concurrent.atomic.AtomicBoolean QUEUED =
            new java.util.concurrent.atomic.AtomicBoolean();

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "floating-window-mover");
        t.setDaemon(true);
        return t;
    });

    private FloatingWindow() {
    }

    /** The compositor owns window placement, so JavaFX positioning is ignored. */
    public static boolean usesCompositorMove() {
        return NIRI;
    }

    /**
     * Moves the stage by a screen-space delta. On niri the delta is queued for
     * the IPC action; elsewhere the stage position is updated directly.
     */
    public static void moveBy(Stage stage, double dx, double dy) {
        if (stage == null || (dx == 0 && dy == 0)) {
            return;
        }
        if (!NIRI) {
            stage.setX(stage.getX() + dx);
            stage.setY(stage.getY() + dy);
            return;
        }
        PENDING_X.add(dx);
        PENDING_Y.add(dy);
        schedule();
    }

    /** Sends any drag delta still waiting in the queue (call on release). */
    public static void flush() {
        if (NIRI) {
            schedule();
        }
    }

    private static void schedule() {
        if (QUEUED.compareAndSet(false, true)) {
            WORKER.execute(FloatingWindow::runPending);
        }
    }

    private static void runPending() {
        QUEUED.set(false);
        int dx = (int) Math.round(PENDING_X.sumThenReset());
        int dy = (int) Math.round(PENDING_Y.sumThenReset());
        if (dx == 0 && dy == 0) {
            return;
        }
        try {
            Process process = new ProcessBuilder(
                    "niri", "msg", "action", "move-floating-window",
                    "-x", Integer.toString(dx),
                    "-y", Integer.toString(dy))
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            process.waitFor(500, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {
            // The niri CLI is not on PATH; direct positioning is unavailable
            // on Wayland, so the panel simply stays where the compositor put it.
        }
    }
}
