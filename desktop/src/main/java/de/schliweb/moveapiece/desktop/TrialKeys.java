/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The key presses of a trial's {@code keys} command (see {@link TrialDriver}): plain characters are
 * typed as they are, a name in braces is one special key, with modifiers before it joined by {@code
 * -}: {@code e4{return}}, {@code {esc}}, {@code {shortcut-z}}, {@code {cmd-shift-z}}, {@code
 * {ctrl-a}}. Pure parsing: keys are named by their {@code javafx.scene.input.KeyCode} constant, so
 * this is unit-tested without JavaFX.
 */
final class TrialKeys {

    private TrialKeys() {}

    /**
     * One key press: the key (a {@code KeyCode} constant's name), the text it types (empty for keys
     * that type nothing) and the modifiers held. {@code meta} is the Command key on macOS.
     */
    record Stroke(
            String code, String text, boolean shift, boolean control, boolean alt, boolean meta) {}

    private static final Map<String, String> NAMED =
            Map.ofEntries(
                    Map.entry("esc", "ESCAPE"),
                    Map.entry("escape", "ESCAPE"),
                    Map.entry("bs", "BACK_SPACE"),
                    Map.entry("backspace", "BACK_SPACE"),
                    Map.entry("del", "DELETE"),
                    Map.entry("delete", "DELETE"),
                    Map.entry("return", "ENTER"),
                    Map.entry("enter", "ENTER"),
                    Map.entry("tab", "TAB"),
                    Map.entry("left", "LEFT"),
                    Map.entry("right", "RIGHT"),
                    Map.entry("up", "UP"),
                    Map.entry("down", "DOWN"),
                    Map.entry("home", "HOME"),
                    Map.entry("end", "END"),
                    Map.entry("pgup", "PAGE_UP"),
                    Map.entry("pgdn", "PAGE_DOWN"));

    /** The characters some names stand for, as they cannot be written plainly. */
    private static final Map<String, String> LITERAL =
            Map.of("bar", "|", "lbrace", "{", "rbrace", "}", "space", " ");

    /**
     * The strokes of {@code spec}; {@code mac} decides whether {@code shortcut} means Command or
     * Control. Throws {@link IllegalArgumentException} for an unknown key name or an unclosed
     * brace.
     */
    static List<Stroke> parse(String spec, boolean mac) {
        List<Stroke> strokes = new ArrayList<>();
        int i = 0;
        while (i < spec.length()) {
            char c = spec.charAt(i);
            if (c == '{') {
                int close = spec.indexOf('}', i + 1);
                if (close < 0) {
                    throw new IllegalArgumentException("unclosed { in " + spec);
                }
                strokes.add(named(spec.substring(i + 1, close), mac));
                i = close + 1;
            } else {
                strokes.add(character(c));
                i++;
            }
        }
        return strokes;
    }

    private static Stroke named(String name, boolean mac) {
        String[] parts = name.toLowerCase(Locale.ROOT).split("-");
        boolean shift = false;
        boolean control = false;
        boolean alt = false;
        boolean meta = false;
        for (int p = 0; p < parts.length - 1; p++) {
            switch (parts[p]) {
                case "shift" -> shift = true;
                case "ctrl", "control" -> control = true;
                case "alt", "option", "opt" -> alt = true;
                case "cmd", "command", "meta" -> meta = true;
                case "shortcut" -> {
                    if (mac) {
                        meta = true;
                    } else {
                        control = true;
                    }
                }
                default -> throw new IllegalArgumentException("unknown modifier " + parts[p]);
            }
        }
        String key = parts[parts.length - 1];
        boolean modified = control || alt || meta;
        if (LITERAL.containsKey(key)) {
            Stroke plain = character(LITERAL.get(key).charAt(0));
            return new Stroke(
                    plain.code(), modified ? "" : plain.text(), shift, control, alt, meta);
        }
        String code = NAMED.get(key);
        if (code != null) {
            return new Stroke(code, "", shift, control, alt, meta);
        }
        if (key.matches("f([1-9]|1[0-2])")) {
            return new Stroke(key.toUpperCase(Locale.ROOT), "", shift, control, alt, meta);
        }
        if (key.length() == 1) {
            Stroke plain = character(key.charAt(0));
            // A letter with Command or Control types nothing; with Shift alone it is upper case.
            String text =
                    modified ? "" : shift ? plain.text().toUpperCase(Locale.ROOT) : plain.text();
            return new Stroke(plain.code(), text, shift || plain.shift(), control, alt, meta);
        }
        throw new IllegalArgumentException("unknown key {" + name + "}");
    }

    /** A plain character: its key where there is one, upper case letters with Shift. */
    private static Stroke character(char c) {
        String text = String.valueOf(c);
        if (c >= 'a' && c <= 'z') {
            return new Stroke(text.toUpperCase(Locale.ROOT), text, false, false, false, false);
        }
        if (c >= 'A' && c <= 'Z') {
            return new Stroke(text, text, true, false, false, false);
        }
        if (c >= '0' && c <= '9') {
            return new Stroke("DIGIT" + c, text, false, false, false, false);
        }
        String code =
                switch (c) {
                    case ' ' -> "SPACE";
                    case '-' -> "MINUS";
                    case '+' -> "PLUS";
                    case '=' -> "EQUALS";
                    case '.' -> "PERIOD";
                    case ',' -> "COMMA";
                    case '/' -> "SLASH";
                    case '#' -> "NUMBER_SIGN";
                    default -> "UNDEFINED";
                };
        return new Stroke(code, text, false, false, false, false);
    }
}
