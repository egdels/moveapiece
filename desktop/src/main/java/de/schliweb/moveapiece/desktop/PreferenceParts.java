/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.util.prefs.Preferences;

/** Values longer than one preference value may be, kept in parts (see {@link Settings}). */
final class PreferenceParts {

    private PreferenceParts() {}

    /** The suffix of the key that holds how many parts a long value was kept in. */
    private static final String PARTS = ".parts";

    /**
     * Keeps {@code value} under {@code key}, also when it is longer than a preference value may be:
     * then in parts, under {@code key.0}, {@code key.1} and so on, their number under {@code
     * key.parts}. The thousands of moves of a very long game come to more than one value can hold.
     */
    static void put(Preferences node, String key, String value) {
        remove(node, key);
        int max = Preferences.MAX_VALUE_LENGTH;
        if (value.length() <= max) {
            node.put(key, value);
            return;
        }
        int parts = (value.length() + max - 1) / max;
        for (int i = 0; i < parts; i++) {
            node.put(
                    key + "." + i,
                    value.substring(i * max, Math.min(value.length(), (i + 1) * max)));
        }
        node.putInt(key + PARTS, parts);
    }

    /** What {@link #put} kept under {@code key}, or null; null too if a part is missing. */
    static String get(Preferences node, String key) {
        int parts = node.getInt(key + PARTS, 0);
        if (parts <= 0) {
            return node.get(key, null);
        }
        StringBuilder value = new StringBuilder();
        for (int i = 0; i < parts; i++) {
            String part = node.get(key + "." + i, null);
            if (part == null) {
                return null;
            }
            value.append(part);
        }
        return value.toString();
    }

    static void remove(Preferences node, String key) {
        int parts = node.getInt(key + PARTS, 0);
        for (int i = 0; i < parts; i++) {
            node.remove(key + "." + i);
        }
        node.remove(key + PARTS);
        node.remove(key);
    }
}
