/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ncnn;

import de.schliweb.moveapiece.engine.MaiaNetwork;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;

/**
 * The Maia-3 network as the NCNN model among the desktop app's resources (see MAIA_PROVENANCE.md):
 * the same two files the Android app has in its assets, which the build copies from there.
 */
public final class NcnnMaiaNetwork implements MaiaNetwork {

    /** The model's two resources without their suffixes, relative to this class. */
    private static final String MODEL_RESOURCE = "maia/maia3-5m";

    private static final String[] OUTPUTS = {"out0", "out1"};

    private final NcnnNet net;

    private NcnnMaiaNetwork(NcnnNet net) {
        this.net = net;
    }

    /**
     * Loads the bundled model. Reads 20 MB, so not for a thread that must stay responsive; {@code
     * MaiaEngine.startWith} calls it on the engine's own thread.
     *
     * @throws IOException if the model or the native library is missing
     */
    public static NcnnMaiaNetwork fromResources() throws IOException {
        return new NcnnMaiaNetwork(
                NcnnNet.fromBytes(
                        resource(MODEL_RESOURCE + ".ncnn.param"),
                        resource(MODEL_RESOURCE + ".ncnn.bin")));
    }

    private static byte[] resource(String name) throws IOException {
        try (InputStream in = NcnnMaiaNetwork.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new FileNotFoundException(name);
            }
            return in.readAllBytes();
        }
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
