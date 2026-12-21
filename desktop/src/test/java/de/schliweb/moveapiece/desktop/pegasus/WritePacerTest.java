/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop.pegasus;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.Test;

public class WritePacerTest {

    private final List<String> sent = new ArrayList<>();
    private final List<Runnable> later = new ArrayList<>();
    private final List<Long> delays = new ArrayList<>();

    private WritePacer pacer(long pauseMs) {
        return new WritePacer(
                pauseMs,
                (task, delayMs) -> {
                    later.add(task);
                    delays.add(delayMs);
                    return new CompletableFuture<Void>();
                },
                data -> sent.add(new String(data, US_ASCII)));
    }

    private void tick() {
        later.remove(0).run();
    }

    @Test
    public void withoutPauseEveryWriteGoesAtOnce() {
        WritePacer pacer = pacer(0);
        pacer.write("a".getBytes(US_ASCII));
        pacer.write("b".getBytes(US_ASCII));
        assertEquals(List.of("a", "b"), sent);
        assertEquals(0, later.size());
    }

    @Test
    public void withPauseTheNextWaitsInItsOrder() {
        WritePacer pacer = pacer(100);
        pacer.write("a".getBytes(US_ASCII));
        pacer.write("b".getBytes(US_ASCII));
        pacer.write("c".getBytes(US_ASCII));
        assertEquals(List.of("a"), sent);
        tick();
        assertEquals(List.of("a", "b"), sent);
        tick();
        assertEquals(List.of("a", "b", "c"), sent);
        tick();
        assertEquals(0, later.size());
        assertEquals(List.of(100L, 100L, 100L), delays);
        // After the last pause the next goes at once again.
        pacer.write("d".getBytes(US_ASCII));
        assertEquals(List.of("a", "b", "c", "d"), sent);
    }

    @Test
    public void clearingForgetsWhatWaits() {
        WritePacer pacer = pacer(100);
        pacer.write("a".getBytes(US_ASCII));
        pacer.write("b".getBytes(US_ASCII));
        pacer.clear();
        pacer.write("c".getBytes(US_ASCII));
        assertEquals(List.of("a", "c"), sent);
    }
}
