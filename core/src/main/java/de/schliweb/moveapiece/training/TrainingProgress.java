/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import com.github.bhlangonijr.chesslib.Side;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;

/**
 * What the trainee has learnt in the opening trainer: for every line and colour drilled so far, how
 * many drills in a row were played to the end without a mistake and without move hints. After
 * {@link #RUNS_TO_SIT} such drills the line is {@link Status#SOLID}; a mistake starts the count
 * again. Nothing else is kept - no dates, no moves, no count of drills.
 *
 * <p>Immutable; {@link #toKey()} and {@link #fromKey} are the persisted form, kept by both apps
 * next to their settings like the puzzle rating.
 */
public final class TrainingProgress {

    /** Clean drills in a row after which a line is solid. */
    public static final int RUNS_TO_SIT = 3;

    /** How well a line, or an opening as a whole, is known. */
    public enum Status {
        /** Never drilled. */
        NEW,
        /** Drilled, but not yet {@link #RUNS_TO_SIT} times in a row without a mistake. */
        SHAKY,
        SOLID
    }

    /**
     * An opening's lines for one colour.
     *
     * @param solid how many of them are solid
     * @param tried how many have been drilled at all; at least one if the opening was drilled in
     *     another way than the one summed up
     * @param total how many there are
     */
    public record Summary(int solid, int tried, int total) {

        /** New while nothing was drilled, solid once every line is, shaky in between. */
        public Status status() {
            if (tried == 0) {
                return Status.NEW;
            }
            return solid == total ? Status.SOLID : Status.SHAKY;
        }

        /**
         * Whether some of the lines are solid and some are not: then "2 of 4" says more than the
         * status alone.
         */
        public boolean isPartlySolid() {
            return solid > 0 && solid < total;
        }
    }

    /** Nothing drilled yet. */
    public static final TrainingProgress EMPTY = new TrainingProgress(Collections.emptyMap());

    /** Clean drills in a row, 0 to {@link #RUNS_TO_SIT}, by line id, a slash and w or b. */
    private final Map<String, Integer> cleanRuns;

    private TrainingProgress(Map<String, Integer> cleanRuns) {
        this.cleanRuns = cleanRuns;
    }

    public Status status(OpeningLine line, Side trainee) {
        Integer runs = cleanRuns.get(key(line, trainee));
        if (runs == null) {
            return Status.NEW;
        }
        return runs >= RUNS_TO_SIT ? Status.SOLID : Status.SHAKY;
    }

    /** Clean drills in a row so far, 0 for a line never drilled. */
    public int cleanRuns(OpeningLine line, Side trainee) {
        Integer runs = cleanRuns.get(key(line, trainee));
        return runs == null ? 0 : runs;
    }

    /** After a drill played to the end without a mistake and without move hints. */
    public TrainingProgress afterCleanRun(OpeningLine line, Side trainee) {
        return with(line, trainee, Math.min(RUNS_TO_SIT, cleanRuns(line, trainee) + 1));
    }

    /** After a mistake in a drill without move hints: the count starts again. */
    public TrainingProgress afterMistake(OpeningLine line, Side trainee) {
        return with(line, trainee, 0);
    }

    /**
     * After a drill with move hints: the line counts as drilled, which makes a new one shaky, and
     * nothing else changes.
     */
    public TrainingProgress afterPractice(OpeningLine line, Side trainee) {
        return cleanRuns.containsKey(key(line, trainee)) ? this : with(line, trainee, 0);
    }

    /**
     * The lines of {@code opening} a trainee with {@code trainee} drills, and how many of them are
     * solid: with {@code variations} the opening's lines for that colour, without them its main
     * line alone - which in some openings is not one of the variations. So every opening can be
     * solid whichever way the trainee drills.
     *
     * <p>An opening drilled the other way only is not new: it then counts as tried, so that it
     * shows as shaky rather than as never played.
     */
    public Summary summary(OpeningLine opening, Side trainee, boolean variations) {
        Set<OpeningLine> lines = new LinkedHashSet<>();
        if (variations) {
            lines.addAll(OpeningVariations.of(opening, trainee));
        } else {
            lines.add(opening);
        }
        int solid = 0;
        int tried = 0;
        for (OpeningLine line : lines) {
            Status status = status(line, trainee);
            solid += status == Status.SOLID ? 1 : 0;
            tried += status == Status.NEW ? 0 : 1;
        }
        if (tried == 0 && isTriedAtAll(opening, trainee)) {
            tried = 1;
        }
        return new Summary(solid, tried, lines.size());
    }

    /** Whether the main line or any variation of {@code opening} was drilled with that colour. */
    private boolean isTriedAtAll(OpeningLine opening, Side trainee) {
        if (status(opening, trainee) != Status.NEW) {
            return true;
        }
        for (OpeningLine line : OpeningVariations.of(opening, trainee)) {
            if (status(line, trainee) != Status.NEW) {
                return true;
            }
        }
        return false;
    }

    public boolean isEmpty() {
        return cleanRuns.isEmpty();
    }

    /** The persisted form: entries {@code line/colour=runs}, space-separated. */
    public String toKey() {
        StringJoiner key = new StringJoiner(" ");
        for (Map.Entry<String, Integer> entry : cleanRuns.entrySet()) {
            key.add(entry.getKey() + "=" + entry.getValue());
        }
        return key.toString();
    }

    /**
     * The progress persisted as {@code key}. Forgiving: null or anything that does not parse, and
     * lines that no longer exist, are left out.
     */
    public static TrainingProgress fromKey(String key) {
        Map<String, Integer> cleanRuns = new TreeMap<>();
        if (key != null) {
            for (String entry : key.trim().split("\\s+")) {
                int equals = entry.lastIndexOf('=');
                int slash = entry.lastIndexOf('/', equals);
                if (slash <= 0 || equals != slash + 2 || equals == entry.length() - 1) {
                    continue;
                }
                char colour = entry.charAt(slash + 1);
                if ((colour != 'w' && colour != 'b')
                        || OpeningRepository.byId(entry.substring(0, slash)) == null) {
                    continue;
                }
                try {
                    int runs = Integer.parseInt(entry.substring(equals + 1));
                    cleanRuns.put(
                            entry.substring(0, equals), Math.max(0, Math.min(RUNS_TO_SIT, runs)));
                } catch (NumberFormatException e) {
                    // Left out, like every other entry that does not parse.
                }
            }
        }
        return cleanRuns.isEmpty() ? EMPTY : new TrainingProgress(cleanRuns);
    }

    private TrainingProgress with(OpeningLine line, Side trainee, int runs) {
        Map<String, Integer> changed = new TreeMap<>(cleanRuns);
        changed.put(key(line, trainee), runs);
        return new TrainingProgress(changed);
    }

    private static String key(OpeningLine line, Side trainee) {
        return line.id() + "/" + (trainee == Side.WHITE ? "w" : "b");
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof TrainingProgress progress && cleanRuns.equals(progress.cleanRuns);
    }

    @Override
    public int hashCode() {
        return cleanRuns.hashCode();
    }

    @Override
    public String toString() {
        return toKey();
    }
}
