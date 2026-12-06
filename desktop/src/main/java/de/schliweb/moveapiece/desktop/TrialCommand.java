/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One line of a trial's command file (see {@link TrialDriver}), taken apart: the first word is the
 * verb, the rest its argument. Arguments that name a window and something in it separate the two
 * with {@code |}; a window may be left out where the command says so. Pure parsing, without JavaFX,
 * so it is unit-tested on its own.
 */
record TrialCommand(String verb, String argument) {

    /**
     * The command on {@code line}, or null for a line that carries none: an empty one or a comment
     * starting with {@code #}.
     */
    static TrialCommand parse(String line) {
        String trimmed = line.strip();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return null;
        }
        int space = trimmed.indexOf(' ');
        if (space < 0) {
            return new TrialCommand(trimmed.toLowerCase(Locale.ROOT), "");
        }
        return new TrialCommand(
                trimmed.substring(0, space).toLowerCase(Locale.ROOT),
                trimmed.substring(space + 1).strip());
    }

    /** The argument split at {@code |}, each part stripped; one empty part for no argument. */
    List<String> parts() {
        List<String> parts = new ArrayList<>();
        for (String part : argument.split("\\|", -1)) {
            parts.add(part.strip());
        }
        return parts;
    }

    /**
     * The argument as an optional window followed by {@code fields} fields: with one part more than
     * {@code fields} the first part is the window, otherwise the window is null (the trial picks
     * the topmost one). With more parts still, the last field takes the rest, {@code |} included.
     */
    Addressed addressed(int fields) {
        List<String> parts = parts();
        String window = null;
        if (parts.size() > fields) {
            window = parts.remove(0);
            if (window.isEmpty()) {
                window = null;
            }
        }
        while (parts.size() > fields) {
            String last = parts.remove(parts.size() - 1);
            parts.set(parts.size() - 1, parts.get(parts.size() - 1) + "|" + last);
        }
        while (parts.size() < fields) {
            parts.add("");
        }
        return new Addressed(window, List.copyOf(parts));
    }

    /** A window (null for the topmost one) and the fields that follow it. */
    record Addressed(String window, List<String> fields) {
        String field(int index) {
            return fields.get(index);
        }
    }

    /** The argument split at spaces, no empty words. */
    List<String> words() {
        List<String> words = new ArrayList<>();
        for (String word : argument.split("\\s+")) {
            if (!word.isEmpty()) {
                words.add(word);
            }
        }
        return words;
    }

    /** A menu path: the argument split at {@code >}, each segment stripped, none empty. */
    List<String> menuPath() {
        List<String> path = new ArrayList<>();
        for (String segment : argument.split(">")) {
            String stripped = segment.strip();
            if (!stripped.isEmpty()) {
                path.add(stripped);
            }
        }
        return path;
    }

    private static final Pattern SQUARE = Pattern.compile("[a-h][1-8]");
    private static final Pattern MOVE =
            Pattern.compile("([a-h][1-8])\\s*-?\\s*([a-h][1-8])([qrbn])?");

    /** A move on the board as from and to square, with the promotion piece or 0. */
    record BoardMove(String from, String to, char promotion) {}

    /** {@code e2e4}, {@code e2-e4}, {@code e2 e4} or {@code e7e8q}; null for anything else. */
    static BoardMove parseMove(String text) {
        Matcher matcher = MOVE.matcher(text.strip().toLowerCase(Locale.ROOT));
        if (!matcher.matches()) {
            return null;
        }
        String promotion = matcher.group(3);
        return new BoardMove(
                matcher.group(1), matcher.group(2), promotion == null ? 0 : promotion.charAt(0));
    }

    /** Whether {@code text} names a square such as {@code e4}. */
    static boolean isSquare(String text) {
        return SQUARE.matcher(text.strip().toLowerCase(Locale.ROOT)).matches();
    }

    /**
     * Something to find in a window: a text, an {@code #id}, a {@code Type:n} (the n-th node of
     * that class, from 0) or an {@code @key} (the text of that message key in the language the app
     * runs in), optionally followed by {@code @n} for the n-th match, from 1.
     */
    record Target(String name, int index) {}

    private static final Pattern INDEXED = Pattern.compile("(.*\\S)\\s*@(\\d+)");

    static Target parseTarget(String text) {
        String stripped = text.strip();
        Matcher matcher = INDEXED.matcher(stripped);
        if (matcher.matches()) {
            return new Target(matcher.group(1), Math.max(1, Integer.parseInt(matcher.group(2))));
        }
        return new Target(stripped, 1);
    }

    /**
     * Two numbers at the end of the argument, the rest before them a name: {@code resize Help 800
     * 600}. Null when the argument does not end in two numbers.
     */
    record NameAndSize(String name, double width, double height) {}

    static NameAndSize parseNameAndSize(String argument) {
        String[] words = argument.strip().split("\\s+");
        if (words.length < 3) {
            return null;
        }
        try {
            double width = Double.parseDouble(words[words.length - 2]);
            double height = Double.parseDouble(words[words.length - 1]);
            String name =
                    String.join(" ", java.util.Arrays.copyOf(words, words.length - 2)).strip();
            return new NameAndSize(name, width, height);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * A name followed by a file: {@code shot main /tmp/a.png} (the file is the last word) or {@code
     * shot Opening library|/tmp/my shot.png} (a file with spaces after a {@code |}). Null without a
     * file.
     */
    record NameAndFile(String name, String file) {}

    static NameAndFile parseNameAndFile(String argument) {
        String stripped = argument.strip();
        int bar = stripped.lastIndexOf('|');
        if (bar >= 0) {
            String file = stripped.substring(bar + 1).strip();
            return file.isEmpty()
                    ? null
                    : new NameAndFile(stripped.substring(0, bar).strip(), file);
        }
        int space = stripped.lastIndexOf(' ');
        if (space < 0) {
            return null;
        }
        return new NameAndFile(
                stripped.substring(0, space).strip(), stripped.substring(space + 1).strip());
    }
}
