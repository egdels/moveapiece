/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Filters {@link OpeningLine}s by their (already-localized) names. Takes the names from the caller
 * rather than resolving them itself, so this stays plain-JUnit testable without an Android {@code
 * Context}.
 *
 * <p>A query matches a name when each of its words is part of the name, whatever the case, accents,
 * apostrophes and other punctuation: "lopez" finds "Ruy López", "grunfeld" and "gruenfeld" find
 * "Grünfeld", "kings indian" finds "King's Indian Defense".
 */
public final class OpeningSearch {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern APOSTROPHES = Pattern.compile("['‘’ʼ`´]");
    private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{N}]+");

    private OpeningSearch() {}

    /** The lines whose display name, at the same index of {@code displayNames}, match the query. */
    public static List<OpeningLine> filter(
            List<OpeningLine> lines, List<String> displayNames, String query) {
        if (lines.size() != displayNames.size()) {
            throw new IllegalArgumentException("lines and displayNames must be parallel lists");
        }
        List<String> words = words(query);
        if (words.isEmpty()) {
            return new ArrayList<>(lines);
        }
        List<OpeningLine> result = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (matches(displayNames.get(i), words)) {
                result.add(lines.get(i));
            }
        }
        return result;
    }

    /**
     * The opening library's search: the openings of {@code openings} and their variations ({@link
     * OpeningVariations#library}) that match the query. A blank query gives the openings alone. An
     * opening is found by its own name; a variation by its name, alone or together with its
     * opening's ("italian evans"), but not by its opening's name alone - "italian" finds the
     * Italian Game, not each of its variations.
     *
     * @param names a line's names by its id - the name in the user's language first, then any
     *     others to search as well, such as the English one; for a variation its own name, without
     *     its opening's
     */
    public static List<OpeningLine> library(
            List<OpeningLine> openings, Function<String, List<String>> names, String query) {
        List<String> words = words(query);
        if (words.isEmpty()) {
            return new ArrayList<>(openings);
        }
        List<OpeningLine> result = new ArrayList<>();
        for (OpeningLine opening : openings) {
            List<String> openingNames = names.apply(opening.id());
            boolean openingMatches = anyMatches(openingNames, words);
            if (openingMatches) {
                result.add(opening);
            }
            for (OpeningLine line : OpeningVariations.library(opening)) {
                if (line == opening || openingMatches) {
                    continue;
                }
                List<String> combined = new ArrayList<>();
                for (String variationName : names.apply(line.id())) {
                    for (String openingName : openingNames) {
                        combined.add(openingName + " " + variationName);
                    }
                }
                if (anyMatches(combined, words)) {
                    result.add(line);
                }
            }
        }
        return result;
    }

    /**
     * A name or query as the search compares it: lower case, without accents and apostrophes, any
     * other punctuation a single space.
     */
    static String normalize(String text) {
        String folded = Normalizer.normalize(text, Normalizer.Form.NFD);
        folded = COMBINING_MARKS.matcher(folded).replaceAll("");
        folded = folded.toLowerCase(Locale.ROOT).replace("ß", "ss");
        folded = APOSTROPHES.matcher(folded).replaceAll("");
        return NOT_LETTER_OR_DIGIT.matcher(folded).replaceAll(" ").trim();
    }

    /**
     * The name in the German spelling without umlauts as well: "Grünfeld" can be typed "gruenfeld".
     */
    private static String transliterated(String name) {
        return normalize(
                name.replace("ä", "ae")
                        .replace("ö", "oe")
                        .replace("ü", "ue")
                        .replace("Ä", "Ae")
                        .replace("Ö", "Oe")
                        .replace("Ü", "Ue"));
    }

    private static List<String> words(String query) {
        if (query == null) {
            return Collections.emptyList();
        }
        String normalized = normalize(query);
        if (normalized.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> words = new ArrayList<>();
        Collections.addAll(words, normalized.split(" "));
        return words;
    }

    private static boolean anyMatches(List<String> names, List<String> words) {
        for (String name : names) {
            if (matches(name, words)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matches(String name, List<String> words) {
        return containsAll(normalize(name), words) || containsAll(transliterated(name), words);
    }

    private static boolean containsAll(String name, List<String> words) {
        for (String word : words) {
            if (!name.contains(word)) {
                return false;
            }
        }
        return true;
    }
}
