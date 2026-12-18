/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ncnn;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.security.CodeSource;
import java.util.Properties;

/**
 * Finds and loads the native NCNN library of the desktop app, built by {@code desktop/ncnn.gradle}.
 *
 * <p>Two possible locations, tried in order, as for the Stockfish binary ({@code
 * StockfishLocator}):
 *
 * <ol>
 *   <li>Next to this class's own jar, in a {@code native/} sibling directory - how a packaged app
 *       ships it, see {@code desktop/packaging.gradle}.
 *   <li>The build's output directory, which the {@code writeNcnnHomeProperties} task records in the
 *       generated {@code ncnnHome.properties} classpath resource - for running unpackaged ({@code
 *       :desktop:run}, tests).
 * </ol>
 */
final class NcnnLibrary {

    private static final String LIBRARY = System.mapLibraryName("moveapiece_ncnn");

    private static boolean loaded;

    private NcnnLibrary() {}

    /**
     * Loads the library once.
     *
     * @throws IOException if it is in neither place
     * @throws UnsatisfiedLinkError if the system refuses to load it
     */
    static synchronized void loadIfNeeded() throws IOException {
        if (loaded) {
            return;
        }
        File library = bundledLocation();
        if (library == null) {
            library = propertiesLocation();
        }
        System.load(library.getAbsolutePath());
        loaded = true;
    }

    private static File bundledLocation() {
        CodeSource codeSource = NcnnLibrary.class.getProtectionDomain().getCodeSource();
        if (codeSource == null) {
            return null;
        }
        File location;
        try {
            location = new File(codeSource.getLocation().toURI());
        } catch (URISyntaxException | IllegalArgumentException e) {
            return null;
        }
        if (!location.isFile()) {
            return null; // not run from a jar
        }
        File library = new File(new File(location.getParentFile(), "native"), LIBRARY);
        return library.exists() ? library : null;
    }

    private static File propertiesLocation() throws IOException {
        Properties props = new Properties();
        try (InputStream in = NcnnLibrary.class.getResourceAsStream("/ncnnHome.properties")) {
            if (in == null) {
                throw new FileNotFoundException(
                        "ncnnHome.properties not found on the classpath - "
                                + "run the :desktop:buildNcnnHost Gradle task first");
            }
            props.load(in);
        }
        File library = new File(props.getProperty("ncnn.home"), props.getProperty("ncnn.lib"));
        if (!library.exists()) {
            throw new FileNotFoundException(
                    library + " not found - run the :desktop:buildNcnnHost Gradle task first");
        }
        return library;
    }
}
