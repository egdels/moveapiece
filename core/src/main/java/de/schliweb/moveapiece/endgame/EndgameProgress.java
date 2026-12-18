/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.endgame;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.StringJoiner;

/** The endgames the trainee has done at least once. */
public final class EndgameProgress {
    private final EnumSet<Endgame> mastered = EnumSet.noneOf(Endgame.class);

    public EndgameProgress() {}

    /**
     * Reads the form of {@link #key()}; what is not an endgame's key is left out, and null is an
     * empty progress.
     */
    public static EndgameProgress fromKey(String key) {
        EndgameProgress progress = new EndgameProgress();
        if (key != null) {
            for (String part : key.trim().split("\\s+")) {
                Endgame endgame = Endgame.fromKey(part);
                if (endgame != null) {
                    progress.mastered.add(endgame);
                }
            }
        }
        return progress;
    }

    /** Notes {@code endgame} as done; false if it was mastered already. */
    public boolean add(Endgame endgame) {
        return mastered.add(endgame);
    }

    public boolean isMastered(Endgame endgame) {
        return mastered.contains(endgame);
    }

    public Set<Endgame> mastered() {
        return Collections.unmodifiableSet(mastered);
    }

    public int count() {
        return mastered.size();
    }

    public boolean isEmpty() {
        return mastered.isEmpty();
    }

    /** The form it is kept in: the endgames' keys in the catalogue's order, separated by spaces. */
    public String key() {
        StringJoiner joiner = new StringJoiner(" ");
        for (Endgame endgame : mastered) {
            joiner.add(endgame.key());
        }
        return joiner.toString();
    }
}
