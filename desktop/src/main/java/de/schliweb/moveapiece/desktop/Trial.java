/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.io.File;
import java.nio.file.Path;
import java.util.prefs.Preferences;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * A trial run: the app driven from a folder instead of by hand, so that it can be checked without a
 * person in front of the screen (see desktop/TRIAL.md). Started with the system property {@code
 * -Dmoveapiece.trial=<folder>}; without it nothing here does anything and the app is what it always
 * is.
 *
 * <p>In a trial the app keeps what it remembers in {@code <folder>/preferences.properties} instead
 * of the player's preferences, makes no sound, opens no file chooser (the {@code nextfile} command
 * says what it would have returned) and logs to {@code <folder>/log}. {@code
 * -Dmoveapiece.trial.background=true} keeps its windows behind the others and the app from becoming
 * the active one.
 */
final class Trial {

    static final String FOLDER_PROPERTY = "moveapiece.trial";
    static final String BACKGROUND_PROPERTY = "moveapiece.trial.background";

    private static final Path FOLDER = folderFromProperty();

    private Trial() {}

    private static Path folderFromProperty() {
        String folder = System.getProperty(FOLDER_PROPERTY);
        return folder == null || folder.isBlank() ? null : Path.of(folder).toAbsolutePath();
    }

    /** Whether this run is a trial. */
    static boolean isActive() {
        return FOLDER != null;
    }

    /** The trial's folder; null outside a trial. */
    static Path folder() {
        return FOLDER;
    }

    /** Whether the trial's windows stay in the background. */
    static boolean isBackground() {
        return isActive() && Boolean.getBoolean(BACKGROUND_PROPERTY);
    }

    /**
     * Called before JavaFX starts: in a background trial the app runs as an accessory on macOS (no
     * Dock icon, no menu bar, and it does not make itself the active app on launch).
     */
    static void configureToolkit() {
        if (isBackground()) {
            System.setProperty("glass.taskbarApplication", "false");
        }
    }

    /**
     * The preferences node for {@code type}'s package: the player's own outside a trial, the trial
     * folder's file in one.
     */
    static synchronized Preferences preferences(Class<?> type) {
        if (!isActive()) {
            return Preferences.userNodeForPackage(type);
        }
        if (preferencesRoot == null) {
            preferencesRoot = FilePreferences.root(FOLDER.resolve(PREFERENCES_FILE));
        }
        return preferencesRoot.node("/" + type.getPackageName().replace('.', '/'));
    }

    static final String PREFERENCES_FILE = "preferences.properties";

    /** One tree for the whole run, so that every node writes the same file. */
    private static Preferences preferencesRoot;

    // ---- File choosers ----------------------------------------------------------------------

    /** What the next file chooser returns in a trial, set by {@code nextfile}/{@code nofile}. */
    private static File nextFile;

    /** The last file chooser a trial answered, for the state file. */
    private static String lastFileChooser = "-";

    static void setNextFile(File file) {
        nextFile = file;
    }

    static String lastFileChooser() {
        return lastFileChooser;
    }

    /** {@link FileChooser#showOpenDialog}, or in a trial the file set with {@code nextfile}. */
    static File showOpenDialog(FileChooser chooser, Window owner) {
        if (!isActive()) {
            return chooser.showOpenDialog(owner);
        }
        return answer(chooser, "open");
    }

    /** {@link FileChooser#showSaveDialog}, or in a trial the file set with {@code nextfile}. */
    static File showSaveDialog(FileChooser chooser, Window owner) {
        if (!isActive()) {
            return chooser.showSaveDialog(owner);
        }
        return answer(chooser, "save");
    }

    private static File answer(FileChooser chooser, String kind) {
        File file = nextFile;
        nextFile = null;
        lastFileChooser =
                kind
                        + " \""
                        + chooser.getTitle()
                        + "\" -> "
                        + (file == null ? "cancelled (no nextfile)" : file.getPath());
        return file;
    }
}
