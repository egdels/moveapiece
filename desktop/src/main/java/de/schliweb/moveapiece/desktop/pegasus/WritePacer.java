/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop.pegasus;

import java.util.ArrayDeque;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/**
 * Hands writes on in their order, with a pause after each one, for a device that wants time between
 * two writes ({@link de.schliweb.pegasus.core.transport.BleProfile#pauseMs()}). With no pause a
 * write goes out at once. All calls, and so all writes, on the JavaFX thread.
 */
final class WritePacer {

    /** Runs a task after a delay, on the JavaFX thread. */
    interface Later {
        Future<?> run(Runnable task, long delayMs);
    }

    private final long pauseMs;
    private final Later later;
    private final Consumer<byte[]> sink;
    private final ArrayDeque<byte[]> waiting = new ArrayDeque<>();
    private boolean pausing;
    private Future<?> pause;

    WritePacer(long pauseMs, Later later, Consumer<byte[]> sink) {
        this.pauseMs = pauseMs;
        this.later = later;
        this.sink = sink;
    }

    void write(byte[] data) {
        if (pauseMs <= 0) {
            sink.accept(data);
            return;
        }
        waiting.add(data);
        if (!pausing) {
            next();
        }
    }

    /** Forgets what still waits, as on a disconnect. */
    void clear() {
        waiting.clear();
        if (pause != null) {
            pause.cancel(false);
            pause = null;
        }
        pausing = false;
    }

    private void next() {
        byte[] data = waiting.poll();
        if (data == null) {
            pausing = false;
            return;
        }
        pausing = true;
        sink.accept(data);
        pause = later.run(this::next, pauseMs);
    }
}
