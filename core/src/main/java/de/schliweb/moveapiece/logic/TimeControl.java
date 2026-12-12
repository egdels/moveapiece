/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import java.util.List;

/**
 * How much time a side has for a game: minutes at the start and seconds added after each of its
 * moves.
 */
public record TimeControl(int minutes, int increment) {

    public TimeControl {
        if (minutes <= 0 || increment < 0) {
            throw new IllegalArgumentException("no time control: " + minutes + "+" + increment);
        }
    }

    /** The ones to choose from, the same as in the Mac app. */
    public static final List<TimeControl> PRESETS =
            List.of(
                    new TimeControl(5, 0),
                    new TimeControl(10, 0),
                    new TimeControl(15, 10),
                    new TimeControl(30, 0));

    /**
     * Where {@code control} stands in a list of the choices that starts with "No clock": 0 for none
     * (null) or one that is not a preset, otherwise 1 + its place in {@link #PRESETS}.
     */
    public static int choiceIndex(TimeControl control) {
        return control == null ? 0 : PRESETS.indexOf(control) + 1;
    }

    /** The time control at {@code index} of such a list; null for "No clock" or out of range. */
    public static TimeControl ofChoice(int index) {
        return index >= 1 && index <= PRESETS.size() ? PRESETS.get(index - 1) : null;
    }

    /** The form it is kept in: "15+10". */
    public String key() {
        return minutes + "+" + increment;
    }

    /** More minutes or seconds a move than this are no time control the app ever wrote. */
    private static final int MAX_KEPT = 600;

    /** The time control kept as {@link #key()}; null for none or anything unreadable. */
    public static TimeControl fromKey(String key) {
        if (key == null) {
            return null;
        }
        String[] parts = key.split("\\+", -1);
        if (parts.length != 2) {
            return null;
        }
        try {
            int minutes = Integer.parseInt(parts[0]);
            int increment = Integer.parseInt(parts[1]);
            boolean plausible =
                    minutes > 0 && minutes <= MAX_KEPT && increment >= 0 && increment <= MAX_KEPT;
            return plausible ? new TimeControl(minutes, increment) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** The PGN TimeControl tag: seconds plus increment, "900+10". */
    public String pgnTag() {
        return minutes * 60 + "+" + increment;
    }
}
