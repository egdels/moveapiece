/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The trial's preferences file: the Preferences API, kept in one file. */
public class FilePreferencesTest {

    @Rule public final TemporaryFolder temporary = new TemporaryFolder();

    private static final String NODE = "/de/schliweb/moveapiece/desktop";

    private Path file(String name) {
        return temporary.getRoot().toPath().resolve(name);
    }

    @Test
    public void values_areThereAgainFromTheFile() {
        Path file = file("preferences.properties");
        Preferences node = FilePreferences.root(file).node(NODE);
        node.putInt("engineElo", 1800);
        node.putBoolean("evaluationEnabled", true);
        node.put("lastOpening", "sicilian");
        node.node("savedGame").put("mode", "HUMAN_VS_STOCKFISH");
        assertTrue(Files.isRegularFile(file));

        Preferences again = FilePreferences.root(file).node(NODE);
        assertEquals(1800, again.getInt("engineElo", 0));
        assertTrue(again.getBoolean("evaluationEnabled", false));
        assertEquals("sicilian", again.get("lastOpening", null));
        assertEquals("HUMAN_VS_STOCKFISH", again.node("savedGame").get("mode", null));
        assertEquals(2200, again.getInt("unknown", 2200));
    }

    @Test
    public void removedValues_stayRemoved() throws BackingStoreException {
        Path file = file("p.properties");
        Preferences node = FilePreferences.root(file).node(NODE);
        node.put("a", "1");
        node.put("b", "2");
        node.remove("a");
        Preferences again = FilePreferences.root(file).node(NODE);
        assertNull(again.get("a", null));
        assertEquals("2", again.get("b", null));
        assertArrayEquals(new String[] {"b"}, again.keys());
    }

    @Test
    public void clearAndKeys_workPerNode() throws BackingStoreException {
        Path file = file("p.properties");
        Preferences root = FilePreferences.root(file);
        Preferences tags = root.node(NODE + "/savedGame/pgnTags");
        tags.put("White", "Anna");
        tags.put("Black", "Ben");
        root.node(NODE + "/savedGame").put("mode", "x");
        assertArrayEquals(new String[] {"Black", "White"}, tags.keys());
        tags.clear();
        Preferences again = FilePreferences.root(file);
        assertEquals(0, again.node(NODE + "/savedGame/pgnTags").keys().length);
        assertEquals("x", again.node(NODE + "/savedGame").get("mode", null));
    }

    @Test
    public void childrenAndRemovedNodes() throws BackingStoreException {
        Path file = file("p.properties");
        Preferences root = FilePreferences.root(file);
        root.node(NODE).put("k", "v");
        root.node(NODE + "/savedGame").put("mode", "m");
        root.node(NODE + "/savedGame/pgnTags").put("Event", "e");

        Preferences again = FilePreferences.root(file);
        assertArrayEquals(new String[] {"de"}, again.childrenNames());
        assertArrayEquals(new String[] {"savedGame"}, again.node(NODE).childrenNames());
        assertTrue(again.nodeExists(NODE + "/savedGame/pgnTags"));

        again.node(NODE + "/savedGame").removeNode();
        Preferences after = FilePreferences.root(file);
        assertFalse(after.nodeExists(NODE + "/savedGame"));
        assertEquals("v", after.node(NODE).get("k", null));
    }

    @Test
    public void valuesWithSpecialCharacters_comeBackUnchanged() {
        Path file = file("p.properties");
        String text = "Grünfeld = \"1. d4 Nf6\"\nline two\ttab #comment";
        FilePreferences.root(file).node(NODE).put("key with = and :", text);
        assertEquals(text, FilePreferences.root(file).node(NODE).get("key with = and :", null));
    }

    @Test
    public void aMissingFile_isAnEmptyTree() throws BackingStoreException {
        Path file = file("missing/p.properties");
        Preferences root = FilePreferences.root(file);
        assertEquals(0, root.childrenNames().length);
        assertNull(root.node(NODE).get("anything", null));
        assertFalse(Files.exists(file));
        root.node(NODE).put("x", "y");
        assertTrue(Files.exists(file));
    }

    @Test
    public void anUnreadableFile_isMovedAsideAndTheTrialStartsAfresh() throws Exception {
        Path file = file("preferences.properties");
        Files.writeString(file, "bad\\uZZZZ=1\n");

        Preferences node = FilePreferences.root(file).node(NODE);

        assertNull(node.get("bad", null));
        assertTrue(Files.isRegularFile(file("preferences.properties.unreadable")));
        node.put("a", "1");
        assertEquals("1", FilePreferences.root(file).node(NODE).get("a", null));
    }

    @Test
    public void aFolderInPlaceOfTheFile_keepsTheValuesInMemoryAndLeavesNoTemporaryFile()
            throws Exception {
        Path file = file("preferences.properties");
        Files.createDirectories(file);

        Preferences node = FilePreferences.root(file).node(NODE);
        node.put("a", "1");

        assertEquals("1", node.get("a", null));
        try (var files = Files.list(temporary.getRoot().toPath())) {
            assertEquals(1, files.count());
        }
    }

    @Test
    public void aValueLongerThanAPreferenceMayBe_isKeptInParts() {
        Path file = file("long.properties");
        Preferences node = FilePreferences.root(file).node(NODE);
        String moves = "e2e4 e7e5 ".repeat(2000);

        PreferenceParts.put(node, "uciMoves", moves);
        assertEquals(moves, PreferenceParts.get(FilePreferences.root(file).node(NODE), "uciMoves"));

        PreferenceParts.put(node, "uciMoves", "d2d4");
        assertEquals("d2d4", PreferenceParts.get(node, "uciMoves"));
        assertNull(node.get("uciMoves.0", null));
    }
}
