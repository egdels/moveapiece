/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.engine;

/**
 * The Maia-3 network behind {@link MaiaEngine}: one forward pass, whatever library computes it.
 * Each app brings an implementation on NCNN; {@link OnnxMaiaNetwork} runs the ONNX file through
 * ONNX Runtime, for tools.
 *
 * <p>An implementation is used from one thread at a time, the engine's.
 */
public interface MaiaNetwork extends AutoCloseable {

    /** Rows of the input: the squares of the board. */
    int SQUARES = MaiaPositionEncoder.SQUARES;

    /** Values in each row of the input. */
    int TOKEN_SIZE = MaiaPositionEncoder.TOKEN_SIZE;

    /** Number of values in {@link Output#policy}: 64 x 64 moves and 256 promotion slots. */
    int POLICY_SIZE = 4352;

    /** Opens a network; called once, on the engine's thread. */
    interface Loader {
        MaiaNetwork load() throws Exception;
    }

    /** What one forward pass gives, as the network's raw logits. */
    final class Output {
        /** {@link #POLICY_SIZE} values, indexed as {@link MaiaMoveIndexer} reads them. */
        public final float[] policy;

        /** Three values in the reference implementation's order: loss, draw, win. */
        public final float[] wdl;

        public Output(float[] policy, float[] wdl) {
            this.policy = policy;
            this.wdl = wdl;
        }
    }

    /**
     * @param tokens the position as {@link MaiaPositionEncoder#encode} writes it: {@link #SQUARES}
     *     rows of {@link #TOKEN_SIZE} values
     * @param selfElo rating of the side to move
     * @param opponentElo rating of the other side
     */
    Output evaluate(float[] tokens, float selfElo, float opponentElo) throws Exception;

    /** Frees the network; nothing can go wrong for the caller. */
    @Override
    void close();
}
