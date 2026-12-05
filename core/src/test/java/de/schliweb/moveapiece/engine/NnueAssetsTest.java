/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Installing the NNUE net, also by two runs at the same time. */
public class NnueAssetsTest {

    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private static byte[] netBytes() {
        byte[] bytes = new byte[300 * 1024];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (i * 31);
        }
        return bytes;
    }

    @Test
    public void twoRunsAtOnce_bothInstallTheCompleteNet() throws Exception {
        File dir = folder.newFolder();
        byte[] net = netBytes();
        CountDownLatch bothOpened = new CountDownLatch(2);
        NnueAssets.NetSource source =
                path -> {
                    bothOpened.countDown();
                    try {
                        bothOpened.await();
                    } catch (InterruptedException e) {
                        throw new IOException(e);
                    }
                    return new ByteArrayInputStream(net);
                };
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> runs = new ArrayList<>();
            Callable<String> run = () -> NnueAssets.extractIfNeeded(source, dir);
            runs.add(pool.submit(run));
            runs.add(pool.submit(run));
            for (Future<String> f : runs) {
                String path = f.get();
                assertArrayEquals(net, Files.readAllBytes(new File(path).toPath()));
            }
        } finally {
            pool.shutdownNow();
        }
        String[] left = dir.list();
        assertEquals(1, left.length);
        assertEquals(NnueAssets.NET, left[0]);
    }

    @Test
    public void staleNetsGo_aCopyBeingWrittenStays() throws Exception {
        File dir = folder.newFolder();
        File oldNet = new File(dir, "nn-000000000000.nnue");
        File oldTmp = new File(dir, "nn-000000000000.nnue.tmp");
        File running = new File(dir, NnueAssets.NET + ".123.tmp");
        File abandoned = new File(dir, NnueAssets.NET + ".456.tmp");
        for (File f : new File[] {oldNet, oldTmp, running, abandoned}) {
            assertTrue(f.createNewFile());
        }
        assertTrue(abandoned.setLastModified(System.currentTimeMillis() - 2 * 60 * 60 * 1000L));

        NnueAssets.extractIfNeeded(path -> new ByteArrayInputStream(netBytes()), dir);

        assertFalse(oldNet.exists());
        assertFalse(oldTmp.exists());
        assertFalse(abandoned.exists());
        assertTrue(running.exists());
        assertTrue(new File(dir, NnueAssets.NET).length() > 0);
    }
}
