/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.vision;

/**
 * The piece recogniser behind {@link BoardPhotoRecognizer}: the network that names the piece in a
 * window, whatever library computes it. {@link OnnxPieceClassifier} runs the ONNX file through ONNX
 * Runtime; the Android app brings its own implementation.
 */
public interface PieceClassifier extends AutoCloseable {

    /** Width and height of a window, in pixels. */
    int WINDOW_SIZE = PieceWindows.SIZE;

    /** Number of classes: empty and the twelve pieces. */
    int CLASSES = 13;

    /**
     * @param windows windows of {@link #WINDOW_SIZE} x {@link #WINDOW_SIZE}, one after the other,
     *     each as three planes (red, green, blue) of values from 0 to 1
     * @param count number of windows in {@code windows}
     * @return {@link #CLASSES} logits for each window
     */
    float[][] logits(float[] windows, int count) throws Exception;

    /** Frees the network; nothing can go wrong for the caller. */
    @Override
    void close();
}
