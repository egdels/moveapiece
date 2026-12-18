/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ncnn;

import android.content.res.AssetManager;
import de.schliweb.moveapiece.engine.MaiaNetwork;
import java.io.IOException;

/** The Maia-3 network as the NCNN model in the app's assets (see MAIA_PROVENANCE.md). */
public final class NcnnMaiaNetwork implements MaiaNetwork {

    /** The model's two assets without their suffixes. */
    public static final String MODEL_ASSET = "maia/maia3-5m";

    private static final String[] OUTPUTS = {"out0", "out1"};

    private final NcnnNet net;

    private NcnnMaiaNetwork(NcnnNet net) {
        this.net = net;
    }

    public static NcnnMaiaNetwork fromAssets(AssetManager assets) throws IOException {
        // One pass is too short to gain from more threads, and Stockfish may be searching by the
        // clock at the same time.
        return new NcnnMaiaNetwork(NcnnNet.fromAssets(assets, MODEL_ASSET, 1));
    }

    @Override
    public Output evaluate(float[] tokens, float selfElo, float opponentElo) {
        NcnnNet.Input[] inputs = {
            NcnnNet.Input.matrix(tokens, SQUARES, TOKEN_SIZE),
            NcnnNet.Input.vector(new float[] {selfElo}),
            NcnnNet.Input.vector(new float[] {opponentElo})
        };
        float[][] out = net.run(inputs, OUTPUTS);
        if (out[0].length != POLICY_SIZE || out[1].length != 3) {
            throw new IllegalStateException(
                    "Maia model gave " + out[0].length + " and " + out[1].length + " values");
        }
        return new Output(out[0], out[1]);
    }

    @Override
    public void close() {
        net.close();
    }
}
