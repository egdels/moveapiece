/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningSearch;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Resolves an {@link OpeningLine}'s platform-agnostic {@link OpeningLine#id()} to a localized
 * display name via {@link Messages} (key {@code "opening_" + id}) - the desktop equivalent of the
 * Android app's {@code ui.OpeningNames}, which does the same lookup against Android string
 * resources instead.
 */
final class OpeningNames {

    private OpeningNames() {}

    /** The opening's name; for a variation the opening's name, a dash and the variation's. */
    static String displayName(OpeningLine line) {
        if (!line.isVariation()) {
            return Messages.get("opening_" + line.id());
        }
        return Messages.get("opening_" + line.openingId()) + " – " + variationName(line);
    }

    /**
     * What the line above the board calls the line being drilled: the opening's name, or - once the
     * variation has shown itself - the variation's alone, which the trainee chose the opening of
     * and which keeps that line from wrapping.
     */
    static String drillName(OpeningLine line) {
        return line.isVariation() ? variationName(line) : displayName(line);
    }

    /** A variation's own name without its opening's; "Main line" for an opening's main line. */
    static String variationName(OpeningLine line) {
        return line.isVariation()
                ? Messages.get("opening_" + line.id().replace(':', '_'))
                : Messages.get("opening_main_line");
    }

    /**
     * The names the library's search compares, by line id: the name in the app's language first,
     * then the English one - for an opening its name, for a variation its own name without its
     * opening's, as {@link OpeningSearch#library} takes them. So variations are found too.
     */
    static Map<String, List<String>> searchNames(List<OpeningLine> openings) {
        Map<String, List<String>> names = new HashMap<>();
        for (OpeningLine opening : openings) {
            for (OpeningLine line : OpeningVariations.library(opening)) {
                String key = "opening_" + line.id().replace(':', '_');
                List<String> both = new ArrayList<>();
                both.add(Messages.get(key));
                String english = Messages.english(key);
                if (!both.contains(english)) {
                    both.add(english);
                }
                names.put(line.id(), both);
            }
        }
        return names;
    }
}
