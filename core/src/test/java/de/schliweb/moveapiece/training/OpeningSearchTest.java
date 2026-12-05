/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class OpeningSearchTest {

    private static final OpeningLine ALPHA_ONE =
            new OpeningLine("alpha_one", Arrays.asList("e2e4"));
    private static final OpeningLine ALPHA_TWO =
            new OpeningLine("alpha_two", Arrays.asList("e2e4"));
    private static final OpeningLine BETA = new OpeningLine("beta", Arrays.asList("e2e4"));

    private static final List<OpeningLine> LINES = Arrays.asList(ALPHA_ONE, ALPHA_TWO, BETA);
    private static final List<String> NAMES = Arrays.asList("Alpha One", "Alpha Two", "Beta Three");

    @Test
    public void blankQuery_returnsAllInOriginalOrder() {
        assertEquals(LINES, OpeningSearch.filter(LINES, NAMES, ""));
        assertEquals(LINES, OpeningSearch.filter(LINES, NAMES, null));
        assertEquals(LINES, OpeningSearch.filter(LINES, NAMES, "   "));
    }

    @Test
    public void query_matchesCaseInsensitiveSubstring() {
        assertEquals(
                Collections.singletonList(ALPHA_ONE), OpeningSearch.filter(LINES, NAMES, "one"));
        assertEquals(
                Collections.singletonList(ALPHA_ONE), OpeningSearch.filter(LINES, NAMES, "ONE"));
        assertEquals(
                Arrays.asList(ALPHA_ONE, ALPHA_TWO), OpeningSearch.filter(LINES, NAMES, "alpha"));
    }

    @Test
    public void query_withNoMatch_returnsEmptyList() {
        assertTrue(OpeningSearch.filter(LINES, NAMES, "xyz").isEmpty());
    }

    @Test
    public void mismatchedListSizes_throws() {
        try {
            OpeningSearch.filter(LINES, Collections.singletonList("only one"), "a");
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void query_ignoresAccentsApostrophesAndPunctuation() {
        List<OpeningLine> lines = Arrays.asList(ALPHA_ONE, ALPHA_TWO, BETA);
        List<String> names =
                Arrays.asList(
                        "Apertura española (Ruy López)",
                        "Défense Grünfeld",
                        "King's Indian Defense");
        assertEquals(
                Collections.singletonList(ALPHA_ONE), OpeningSearch.filter(lines, names, "lopez"));
        assertEquals(
                Collections.singletonList(ALPHA_ONE),
                OpeningSearch.filter(lines, names, "Ruy-Lopez"));
        assertEquals(
                Collections.singletonList(ALPHA_TWO),
                OpeningSearch.filter(lines, names, "grunfeld"));
        assertEquals(
                Collections.singletonList(ALPHA_TWO),
                OpeningSearch.filter(lines, names, "GRUENFELD"));
        assertEquals(
                Collections.singletonList(ALPHA_TWO),
                OpeningSearch.filter(lines, names, "defense grunfeld"));
        assertEquals(
                Collections.singletonList(BETA), OpeningSearch.filter(lines, names, "kings ind"));
        assertEquals(Collections.singletonList(BETA), OpeningSearch.filter(lines, names, "king’s"));
        assertTrue(OpeningSearch.filter(lines, names, "lopez grunfeld").isEmpty());
    }

    @Test
    public void normalize_foldsWhatTheSixLanguagesWrite() {
        assertEquals(
                "opocensky variation 6 be2",
                OpeningSearch.normalize("Opočenský Variation (6.Be2)"));
        assertEquals("ataque ingles 6 e5", OpeningSearch.normalize("Ataque inglés, 6…e5"));
        assertEquals("schottisch gambit", OpeningSearch.normalize("Schottisch-Gambit"));
        assertEquals("grosse", OpeningSearch.normalize("Große"));
    }

    private static List<String> names(String id) {
        Map<String, List<String>> names = new HashMap<>();
        names.put("italian", Arrays.asList("Italienische Partie", "Italian Game"));
        names.put("italian:evans", Arrays.asList("Evans-Gambit", "Evans Gambit"));
        names.put("gruenfeld", Arrays.asList("Grünfeld-Indisch", "Grünfeld Defense"));
        List<String> found = names.get(id);
        // Every other line by a name no query below contains.
        return found != null ? found : Collections.singletonList("zz " + id.replace(':', ' '));
    }

    private static List<OpeningLine> library(String query) {
        return OpeningSearch.library(OpeningRepository.ALL, OpeningSearchTest::names, query);
    }

    @Test
    public void library_blankQuery_givesTheOpeningsAlone() {
        assertEquals(OpeningRepository.ALL, library(""));
        assertEquals(OpeningRepository.ALL, library(" ,  "));
        assertEquals(OpeningRepository.ALL, library(null));
    }

    @Test
    public void library_findsAVariationByItsName() {
        assertEquals(
                Collections.singletonList(OpeningRepository.byId("italian:evans")),
                library("evans"));
        assertEquals(
                Collections.singletonList(OpeningRepository.byId("italian:evans")),
                library("italienische evans"));
    }

    @Test
    public void library_findsAnOpeningByItsNameOnly_notEachOfItsVariations() {
        assertEquals(
                Collections.singletonList(OpeningRepository.byId("italian")), library("italian"));
        assertEquals(
                Collections.singletonList(OpeningRepository.byId("italian")),
                library("italienische"));
    }

    @Test
    public void library_searchesEveryNameGiven_andFoldsAccents() {
        assertEquals(
                Collections.singletonList(OpeningRepository.byId("gruenfeld")),
                library("grunfeld defense"));
        assertEquals(
                Collections.singletonList(OpeningRepository.byId("gruenfeld")),
                library("gruenfeld indisch"));
    }

    @Test
    public void library_listsOnlyLinesOfTheLibrary() {
        // A query that matches every variation's name finds each line of the library once.
        List<OpeningLine> found = library("zz");
        List<OpeningLine> expected = new ArrayList<>();
        for (OpeningLine opening : OpeningRepository.ALL) {
            List<OpeningLine> lines = OpeningVariations.library(opening);
            boolean openingNamedZz = names(opening.id()).get(0).startsWith("zz");
            for (OpeningLine line : lines) {
                boolean lineNamedZz = names(line.id()).get(0).startsWith("zz");
                if (line == opening ? openingNamedZz : !openingNamedZz && lineNamedZz) {
                    expected.add(line);
                }
            }
        }
        assertEquals(expected, found);
        assertFalse(found.contains(OpeningRepository.byId("sicilian_najdorf:e5")));
    }
}
