/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import java.util.Collections;
import java.util.List;

/**
 * A single named opening line as a fixed sequence of UCI moves from the start position. {@link
 * #id()} doubles as the lookup key each platform uses to resolve a localized display name from its
 * own resource system (Android string resources, a desktop {@code ResourceBundle}, ...) - this
 * module has no UI/localization dependency of its own.
 *
 * <p>{@link #definingPlies()} is how many of the line's first moves make the opening what its name
 * says (1.d4 d5 2.c4 e6 for the Queen's Gambit Declined). An opponent that may leave the line (see
 * {@code TrainingFlow}) still plays these.
 */
public class OpeningLine {

    private final String id;
    private final List<String> uciMoves;
    private final int definingPlies;

    /** A line that is its opening from the first move to the last. */
    public OpeningLine(String id, List<String> uciMoves) {
        this(id, uciMoves, uciMoves.size());
    }

    public OpeningLine(String id, List<String> uciMoves, int definingPlies) {
        if (definingPlies < 0 || definingPlies > uciMoves.size()) {
            throw new IllegalArgumentException("definingPlies outside the line: " + definingPlies);
        }
        this.id = id;
        this.uciMoves = Collections.unmodifiableList(uciMoves);
        this.definingPlies = definingPlies;
    }

    public String id() {
        return id;
    }

    public List<String> uciMoves() {
        return uciMoves;
    }

    /**
     * The id of the opening this line belongs to: the id itself, or for a variation ({@code
     * "italian:two_knights"}) the part before the colon. See {@link OpeningVariations}.
     */
    public String openingId() {
        int colon = id.indexOf(':');
        return colon < 0 ? id : id.substring(0, colon);
    }

    /** Whether this is a variation of an opening rather than its main line. */
    public boolean isVariation() {
        return id.indexOf(':') >= 0;
    }

    /** The number of moves from the start that define the opening. */
    public int definingPlies() {
        return definingPlies;
    }
}
