/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.pegasus.core.transport;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Minimal serialized queue for GATT operations.
 *
 * <p>Android BLE only allows one outstanding GATT operation at a time (discover, descriptor write,
 * characteristic write, ...). This queue guarantees exactly one active operation; the next one
 * starts only after {@link #operationCompleted()} is called or the timeout fires.
 *
 * <p>Intentionally small; no generic BLE framework (see phase 1 scope).
 */
public final class GattOperationQueue {

    /** A single GATT operation. {@code start()} triggers the async call. */
    public interface Operation {
        String name();

        /**
         * @return false if starting failed synchronously (operation is skipped).
         */
        boolean start();

        /** Called when the operation did not complete within the timeout. */
        void onTimeout();
    }

    public static final long DEFAULT_TIMEOUT_MS = 5000;

    private final ScheduledExecutorService scheduler;
    private final long timeoutMs;
    private final long pauseMs;
    private final Deque<Operation> pending = new ArrayDeque<>();
    private Operation active;
    private ScheduledFuture<?> timeoutFuture;

    /** Runs while the pause after an operation lasts; nothing starts before it is over. */
    private ScheduledFuture<?> pauseFuture;

    public GattOperationQueue(ScheduledExecutorService scheduler) {
        this(scheduler, DEFAULT_TIMEOUT_MS);
    }

    public GattOperationQueue(ScheduledExecutorService scheduler, long timeoutMs) {
        this(scheduler, timeoutMs, 0);
    }

    /**
     * @param pauseMs how long to wait after an operation has finished before the next one starts,
     *     for a device that cannot take them back to back; 0 for no pause.
     */
    public GattOperationQueue(ScheduledExecutorService scheduler, long timeoutMs, long pauseMs) {
        this.scheduler = scheduler;
        this.timeoutMs = timeoutMs;
        this.pauseMs = pauseMs;
    }

    public synchronized void enqueue(Operation operation) {
        pending.addLast(operation);
        if (active == null) {
            startNext();
        }
    }

    /** Must be called from the GATT callback when the active operation finished. */
    public synchronized void operationCompleted() {
        cancelTimeout();
        if (active != null) {
            active = null;
            startPause();
        }
        startNext();
    }

    public synchronized void clear() {
        cancelTimeout();
        active = null;
        pending.clear();
        if (pauseFuture != null) {
            pauseFuture.cancel(false);
            pauseFuture = null;
        }
    }

    public synchronized boolean isIdle() {
        return active == null && pending.isEmpty();
    }

    private void startNext() {
        while (active == null && pauseFuture == null && !pending.isEmpty()) {
            Operation next = pending.removeFirst();
            if (next.start()) {
                active = next;
                timeoutFuture =
                        scheduler.schedule(
                                () -> handleTimeout(next), timeoutMs, TimeUnit.MILLISECONDS);
            }
            // start() == false: skip and try the next operation
        }
    }

    private synchronized void handleTimeout(Operation operation) {
        if (active == operation) {
            active = null;
            timeoutFuture = null;
            startPause();
            operation.onTimeout();
            startNext();
        }
    }

    private void startPause() {
        if (pauseMs <= 0) {
            return;
        }
        ScheduledFuture<?>[] self = new ScheduledFuture<?>[1];
        self[0] = scheduler.schedule(() -> pauseOver(self), pauseMs, TimeUnit.MILLISECONDS);
        pauseFuture = self[0];
    }

    private synchronized void pauseOver(ScheduledFuture<?>[] self) {
        // A pause cancelled too late must not end the one after it.
        if (pauseFuture == self[0]) {
            pauseFuture = null;
            startNext();
        }
    }

    private void cancelTimeout() {
        if (timeoutFuture != null) {
            timeoutFuture.cancel(false);
            timeoutFuture = null;
        }
    }
}
