/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ncnn;

import java.io.IOException;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * One network loaded into NCNN (see THIRD-PARTY-NOTICES.md), the desktop app's counterpart of the
 * Android app's class of the same name; both talk to the same bridge, {@code
 * app/src/main/cpp/ncnn-bridge/ncnn_jni.cpp}. A model is two files: {@code <name>.ncnn.param}
 * describes the layers, {@code <name>.ncnn.bin} holds the weights. The converter names the inputs
 * {@code in0}, {@code in1}, ... and the outputs {@code out0}, {@code out1}, ... in the order the
 * original model declared them.
 *
 * <p>Any number of threads may run one network at the same time; each run computes on the thread
 * that calls it. All arithmetic is single precision, on the CPU.
 */
public final class NcnnNet implements AutoCloseable {

    /** One input tensor: its values, channel by channel and row by row, and its shape. */
    public static final class Input {
        final float[] values;
        final int channels;
        final int height;
        final int width;

        private Input(float[] values, int channels, int height, int width) {
            int expected = Math.max(1, channels) * Math.max(1, height) * width;
            if (width <= 0 || values.length != expected) {
                throw new IllegalArgumentException(
                        "input has " + values.length + " values, expected " + expected);
            }
            this.values = values;
            this.channels = channels;
            this.height = height;
            this.width = width;
        }

        /** A vector. */
        public static Input vector(float[] values) {
            return new Input(values, 0, 0, values.length);
        }

        /** A matrix of {@code rows} rows, row by row. */
        public static Input matrix(float[] values, int rows, int columns) {
            return new Input(values, 0, rows, columns);
        }
    }

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private long handle;

    private NcnnNet(long handle) {
        this.handle = handle;
    }

    /**
     * Loads a model from the contents of its two files.
     *
     * @param param contents of the {@code .ncnn.param} file
     * @param bin contents of the {@code .ncnn.bin} file
     * @throws IOException if the native library cannot be found, or the two do not make a model
     * @throws UnsatisfiedLinkError if the system refuses to load the native library
     */
    public static NcnnNet fromBytes(byte[] param, byte[] bin) throws IOException {
        NcnnLibrary.loadIfNeeded();
        long handle = nativeLoadMemory(param, bin, 1);
        if (handle == 0) {
            throw new IOException("Not a valid NCNN model");
        }
        return new NcnnNet(handle);
    }

    /**
     * Runs the network once.
     *
     * @param inputs the inputs in the model's order
     * @param outputNames names of the outputs to fetch
     * @return the values of each requested output, flattened channel by channel and row by row
     * @throws IllegalStateException if the network is closed or lacks an input or output
     */
    public float[][] run(Input[] inputs, String[] outputNames) {
        float[][] values = new float[inputs.length][];
        int[] dims = new int[inputs.length * 3];
        for (int i = 0; i < inputs.length; i++) {
            values[i] = inputs[i].values;
            dims[i * 3] = inputs[i].channels;
            dims[i * 3 + 1] = inputs[i].height;
            dims[i * 3 + 2] = inputs[i].width;
        }
        float[][] out;
        lock.readLock().lock();
        try {
            if (handle == 0) {
                throw new IllegalStateException("NcnnNet is closed");
            }
            out = nativeRun(handle, values, dims, outputNames);
        } finally {
            lock.readLock().unlock();
        }
        if (out == null) {
            throw new IllegalStateException("NCNN returned no result");
        }
        return out;
    }

    /** Frees the native network. Waits for runs in flight; calling it twice is harmless. */
    @Override
    public void close() {
        lock.writeLock().lock();
        try {
            if (handle != 0) {
                nativeDestroy(handle);
                handle = 0;
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    private static native long nativeLoadMemory(byte[] param, byte[] bin, int threads);

    private static native void nativeDestroy(long handle);

    private static native float[][] nativeRun(
            long handle, float[][] inputs, int[] inputDims, String[] outputNames);
}
