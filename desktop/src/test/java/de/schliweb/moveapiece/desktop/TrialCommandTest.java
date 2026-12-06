/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/** The trial's command lines and key specifications, taken apart without a screen. */
public class TrialCommandTest {

    @Test
    public void verbAndArgument_areSplitAtTheFirstSpace() {
        TrialCommand command = TrialCommand.parse("  MENU  More > Progress  ");
        assertEquals("menu", command.verb());
        assertEquals("More > Progress", command.argument());
        assertEquals(List.of("More", "Progress"), command.menuPath());
    }

    @Test
    public void emptyLinesAndComments_carryNoCommand() {
        assertNull(TrialCommand.parse(""));
        assertNull(TrialCommand.parse("   "));
        assertNull(TrialCommand.parse("# a comment"));
    }

    @Test
    public void aVerbAlone_hasAnEmptyArgument() {
        TrialCommand command = TrialCommand.parse("quit");
        assertEquals("quit", command.verb());
        assertEquals("", command.argument());
        assertEquals(List.of(), command.words());
    }

    @Test
    public void addressed_takesTheWindowOnlyWhenThereIsAPartMore() {
        TrialCommand.Addressed noWindow = TrialCommand.parse("click Undo").addressed(1);
        assertNull(noWindow.window());
        assertEquals("Undo", noWindow.field(0));

        TrialCommand.Addressed withWindow =
                TrialCommand.parse("click New game | Start").addressed(1);
        assertEquals("New game", withWindow.window());
        assertEquals("Start", withWindow.field(0));

        TrialCommand.Addressed set = TrialCommand.parse("set Slider:0|1800").addressed(2);
        assertNull(set.window());
        assertEquals(List.of("Slider:0", "1800"), set.fields());

        TrialCommand.Addressed setInWindow =
                TrialCommand.parse("set main|Slider:0|1800").addressed(2);
        assertEquals("main", setInWindow.window());
        assertEquals("1800", setInWindow.field(1));
    }

    @Test
    public void addressed_givesTheLastFieldTheRestAndFillsMissingFields() {
        TrialCommand.Addressed text = TrialCommand.parse("set Setup|TextField:0|a|b").addressed(2);
        assertEquals("Setup", text.window());
        assertEquals("a|b", text.field(1));

        TrialCommand.Addressed missing = TrialCommand.parse("set Slider:0").addressed(2);
        assertNull(missing.window());
        assertEquals("", missing.field(1));

        TrialCommand.Addressed emptyWindow = TrialCommand.parse("click |Undo").addressed(1);
        assertNull(emptyWindow.window());
    }

    @Test
    public void moves_inEveryWayOfWritingThem() {
        assertEquals(
                new TrialCommand.BoardMove("e2", "e4", (char) 0), TrialCommand.parseMove("e2e4"));
        assertEquals(
                new TrialCommand.BoardMove("e2", "e4", (char) 0), TrialCommand.parseMove("E2-E4"));
        assertEquals(
                new TrialCommand.BoardMove("g1", "f3", (char) 0), TrialCommand.parseMove("g1 f3"));
        assertEquals(new TrialCommand.BoardMove("e7", "e8", 'n'), TrialCommand.parseMove("e7e8n"));
        assertNull(TrialCommand.parseMove("e2e9"));
        assertNull(TrialCommand.parseMove("e7e8k"));
        assertNull(TrialCommand.parseMove("Nf3"));
    }

    @Test
    public void squares() {
        assertTrue(TrialCommand.isSquare("a1"));
        assertTrue(TrialCommand.isSquare(" H8 "));
        assertFalse(TrialCommand.isSquare("i1"));
        assertFalse(TrialCommand.isSquare("a0"));
    }

    @Test
    public void targets_mayPickTheNthMatch() {
        assertEquals(new TrialCommand.Target("e4", 1), TrialCommand.parseTarget("e4"));
        assertEquals(new TrialCommand.Target("e4", 2), TrialCommand.parseTarget("e4 @2"));
        assertEquals(new TrialCommand.Target("#start", 3), TrialCommand.parseTarget("#start@3"));
        assertEquals(
                new TrialCommand.Target("@menu_help", 1), TrialCommand.parseTarget("@menu_help"));
    }

    @Test
    public void namesAndSizes() {
        TrialCommand.NameAndSize size = TrialCommand.parseNameAndSize("Opening library 800 600");
        assertEquals("Opening library", size.name());
        assertEquals(800, size.width(), 0);
        assertEquals(600, size.height(), 0);
        assertNull(TrialCommand.parseNameAndSize("main 800"));
        assertNull(TrialCommand.parseNameAndSize("main wide 600"));
    }

    @Test
    public void namesAndFiles_withSpacesAfterABar() {
        assertEquals(
                new TrialCommand.NameAndFile("main", "/tmp/a.png"),
                TrialCommand.parseNameAndFile("main /tmp/a.png"));
        assertEquals(
                new TrialCommand.NameAndFile("Opening library", "my shot.png"),
                TrialCommand.parseNameAndFile("Opening library | my shot.png"));
        assertNull(TrialCommand.parseNameAndFile("main"));
        assertNull(TrialCommand.parseNameAndFile("main|"));
    }

    @Test
    public void keys_plainCharactersAreTyped() {
        List<TrialKeys.Stroke> strokes = TrialKeys.parse("e4N", false);
        assertEquals(3, strokes.size());
        assertEquals(new TrialKeys.Stroke("E", "e", false, false, false, false), strokes.get(0));
        assertEquals(
                new TrialKeys.Stroke("DIGIT4", "4", false, false, false, false), strokes.get(1));
        assertEquals(new TrialKeys.Stroke("N", "N", true, false, false, false), strokes.get(2));
    }

    @Test
    public void keys_namedKeysTypeNothing() {
        List<TrialKeys.Stroke> strokes = TrialKeys.parse("{esc}{BS}{return}{left}{f5}", false);
        assertEquals("ESCAPE", strokes.get(0).code());
        assertEquals("BACK_SPACE", strokes.get(1).code());
        assertEquals("ENTER", strokes.get(2).code());
        assertEquals("LEFT", strokes.get(3).code());
        assertEquals("F5", strokes.get(4).code());
        for (TrialKeys.Stroke stroke : strokes) {
            assertEquals("", stroke.text());
        }
    }

    @Test
    public void keys_shortcutIsCommandOnMacAndControlElsewhere() {
        assertEquals(
                new TrialKeys.Stroke("Z", "", false, false, false, true),
                TrialKeys.parse("{shortcut-z}", true).get(0));
        assertEquals(
                new TrialKeys.Stroke("Z", "", false, true, false, false),
                TrialKeys.parse("{shortcut-z}", false).get(0));
        assertEquals(
                new TrialKeys.Stroke("Z", "", true, false, false, true),
                TrialKeys.parse("{cmd-shift-z}", false).get(0));
        assertEquals(
                new TrialKeys.Stroke("TAB", "", true, false, false, false),
                TrialKeys.parse("{shift-tab}", false).get(0));
    }

    @Test
    public void keys_literalsForCharactersWithAMeaning() {
        List<TrialKeys.Stroke> strokes = TrialKeys.parse("{bar}{lbrace}{rbrace}{space}", false);
        assertEquals("|", strokes.get(0).text());
        assertEquals("{", strokes.get(1).text());
        assertEquals("}", strokes.get(2).text());
        assertEquals(" ", strokes.get(3).text());
        assertEquals("SPACE", strokes.get(3).code());
    }

    @Test
    public void keys_unknownNamesAndUnclosedBracesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> TrialKeys.parse("{nope}", false));
        assertThrows(IllegalArgumentException.class, () -> TrialKeys.parse("{hyper-a}", false));
        assertThrows(IllegalArgumentException.class, () -> TrialKeys.parse("{esc", false));
    }
}
