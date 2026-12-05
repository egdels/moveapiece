/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.training;

import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.move.Move;
import com.github.bhlangonijr.chesslib.move.MoveList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * The variations of the trainer's openings: for each opening of {@link OpeningRepository} and each
 * colour the trainee can have, the lines one of which is drilled when that opening is started.
 *
 * <p>The lines of one opening and colour part from each other only on a move of the book side. The
 * trainee therefore has exactly one right move in every position, whichever line the book side
 * turns out to play, and a drill is a plain {@link OpeningLine} from its first move to its last -
 * {@link TrainingFlow} and the boards need to know nothing of variations. That is also why the
 * lines differ by colour: with White the trainee meets Black's choices, with Black White's.
 *
 * <p>A variation's id is the opening's id, a colon and its own key ({@code "italian:two_knights"});
 * its {@link OpeningLine#definingPlies()} reach up to the move that sets it apart from the other
 * lines. Where an opening's main line is itself one of the lines, it is the very object of {@link
 * OpeningRepository#ALL}. Every line starts with the opening's defining moves.
 *
 * <p>The lines are an own selection; OPENINGS_PROVENANCE.md records how each was checked.
 */
public final class OpeningVariations {

    /** Stands for the opening's main line in {@link #lines}. */
    private static final String MAIN = "";

    private static final Map<String, Map<Side, List<OpeningLine>>> BY_OPENING = new HashMap<>();
    private static final Map<String, OpeningLine> BY_ID = new LinkedHashMap<>();

    /**
     * Plies after which a line differs from every other line of its opening and colour, by the
     * variation's id - or, for a main line that is one of the lines, by its id, a slash and the
     * trainee's colour.
     */
    private static final Map<String, Integer> REVEAL_PLY = new HashMap<>();

    static {
        // Each entry: key, moves. MAIN takes no moves. Trainee's colour first.

        lines(
                "ruy_lopez",
                Side.WHITE,
                MAIN,
                "berlin",
                "1. e4 e5 2. Nf3 Nc6 3. Bb5 Nf6 4. O-O Nxe4 5. d4 Nd6 6. Bxc6 dxc6 7. dxe5 Nf5",
                "open",
                "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Nxe4 6. d4 b5 7. Bb3 d5"
                        + " 8. dxe5 Be6",
                "steinitz",
                "1. e4 e5 2. Nf3 Nc6 3. Bb5 d6 4. d4 Bd7 5. Nc3 Nf6 6. O-O Be7");
        lines(
                "ruy_lopez",
                Side.BLACK,
                MAIN,
                "exchange",
                "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Bxc6 dxc6 5. O-O f6 6. d4 exd4 7. Nxd4 c5",
                "d3",
                "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. d3 d6 6. c3 Be7 7. O-O O-O");

        lines(
                "italian",
                Side.WHITE,
                MAIN,
                "two_knights",
                "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. d3 Be7 5. O-O O-O 6. Re1 d6",
                "d6",
                "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3 d6 6. O-O a6 7. a4 Ba7");
        lines(
                "italian",
                Side.BLACK,
                MAIN,
                "evans",
                "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. b4 Bxb4 5. c3 Ba5 6. d4 d6 7. Qb3 Qd7",
                "center",
                "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d4 exd4 6. cxd4 Bb4+ 7. Bd2 Bxd2+"
                        + " 8. Nbxd2 d5");

        String najdorf = "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6 ";
        lines(
                "sicilian_najdorf",
                Side.WHITE,
                "e5",
                najdorf + "6. Be3 e5 7. Nb3 Be6",
                "e6",
                najdorf + "6. Be3 e6 7. f3 b5",
                "ng4",
                najdorf + "6. Be3 Ng4 7. Bg5 h6");
        lines(
                "sicilian_najdorf",
                Side.BLACK,
                "english_attack",
                najdorf + "6. Be3 e5 7. Nb3 Be6 8. f3 Be7",
                "bg5",
                najdorf + "6. Bg5 e6 7. f4 Be7",
                "be2",
                najdorf + "6. Be2 e5 7. Nb3 Be7");

        lines(
                "queens_gambit_declined",
                Side.WHITE,
                MAIN,
                "tarrasch",
                "1. d4 d5 2. c4 e6 3. Nc3 c5 4. cxd5 exd5 5. Nf3 Nc6 6. g3 Nf6 7. Bg2 Be7",
                "cambridge_springs",
                "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Nbd7 5. e3 c6 6. Nf3 Qa5 7. Nd2 Bb4");
        lines(
                "queens_gambit_declined",
                Side.BLACK,
                MAIN,
                "exchange",
                "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. cxd5 exd5 5. Bg5 Be7 6. e3 O-O 7. Bd3 Nbd7",
                "bf4",
                "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Nf3 Be7 5. Bf4 O-O 6. e3 c5 7. dxc5 Bxc5");

        String kingsIndian = "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2 ";
        lines(
                "kings_indian",
                Side.WHITE,
                "mar_del_plata",
                kingsIndian + "e5 7. O-O Nc6 8. d5 Ne7",
                "na6",
                kingsIndian + "e5 7. O-O Na6 8. Be3 Ng4",
                "nbd7",
                kingsIndian + "e5 7. O-O Nbd7 8. Re1 c6");
        lines(
                "kings_indian",
                Side.BLACK,
                "classical",
                kingsIndian + "e5 7. O-O Nc6",
                "saemisch",
                "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. f3 O-O 6. Be3 e5 7. Nge2 c6",
                "fianchetto",
                "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. Nf3 O-O 5. g3 d6 6. Bg2 Nbd7 7. O-O e5");

        lines(
                "french",
                Side.WHITE,
                MAIN,
                "winawer",
                "1. e4 e6 2. d4 d5 3. Nc3 Bb4 4. e5 c5 5. a3 Bxc3+ 6. bxc3 Ne7",
                "rubinstein",
                "1. e4 e6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Nd7 5. Nf3 Ngf6 6. Nxf6+ Nxf6");
        lines(
                "french",
                Side.BLACK,
                MAIN,
                "advance",
                "1. e4 e6 2. d4 d5 3. e5 c5 4. c3 Nc6 5. Nf3 Qb6 6. Be2 cxd4 7. cxd4 Nh6",
                "tarrasch",
                "1. e4 e6 2. d4 d5 3. Nd2 Nf6 4. e5 Nfd7 5. Bd3 c5 6. c3 Nc6 7. Ne2 cxd4"
                        + " 8. cxd4 f6",
                "exchange",
                "1. e4 e6 2. d4 d5 3. exd5 exd5 4. Bd3 Bd6 5. Nf3 Ne7 6. O-O O-O");

        lines(
                "caro_kann",
                Side.WHITE,
                MAIN,
                "karpov",
                "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Nd7 5. Nf3 Ngf6 6. Ng3 e6 7. Bd3 c5",
                "tartakower",
                "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Nf6 5. Nxf6+ exf6 6. c3 Bd6 7. Bd3 O-O");
        lines(
                "caro_kann",
                Side.BLACK,
                MAIN,
                "advance",
                "1. e4 c6 2. d4 d5 3. e5 Bf5 4. Nf3 e6 5. Be2 Nd7 6. O-O Ne7",
                "panov",
                "1. e4 c6 2. d4 d5 3. exd5 cxd5 4. c4 Nf6 5. Nc3 e6 6. Nf3 Be7");

        lines(
                "english",
                Side.WHITE,
                MAIN,
                "symmetrical",
                "1. c4 c5 2. Nf3 Nf6 3. Nc3 Nc6 4. g3 g6 5. Bg2 Bg7",
                "bb4",
                "1. c4 e5 2. Nc3 Nf6 3. Nf3 Nc6 4. g3 Bb4 5. Bg2 O-O 6. O-O e4");
        lines(
                "english",
                Side.BLACK,
                MAIN,
                "e3",
                "1. c4 e5 2. Nc3 Nf6 3. Nf3 Nc6 4. e3 Bb4 5. Qc2 O-O 6. Nd5 Re8",
                "g3",
                "1. c4 e5 2. g3 Nf6 3. Bg2 d5 4. cxd5 Nxd5 5. Nc3 Nb6");

        lines(
                "scandinavian",
                Side.WHITE,
                MAIN,
                "qd6",
                "1. e4 d5 2. exd5 Qxd5 3. Nc3 Qd6 4. d4 Nf6 5. Nf3 c6 6. Ne5 Nbd7",
                "modern",
                "1. e4 d5 2. exd5 Nf6 3. d4 Nxd5 4. Nf3 g6 5. Be2 Bg7 6. O-O O-O");
        lines(
                "scandinavian",
                Side.BLACK,
                MAIN,
                "nf3",
                "1. e4 d5 2. exd5 Qxd5 3. Nf3 Bg4 4. Be2 Nc6 5. d4 O-O-O",
                "bc4",
                "1. e4 d5 2. exd5 Qxd5 3. Nc3 Qa5 4. Bc4 Nf6 5. d3 c6 6. Bd2 Qc7");

        lines(
                "slav",
                Side.WHITE,
                MAIN,
                "semi_slav",
                "1. d4 d5 2. c4 c6 3. Nf3 Nf6 4. Nc3 e6 5. e3 Nbd7 6. Bd3 dxc4 7. Bxc4 b5",
                "chebanenko",
                "1. d4 d5 2. c4 c6 3. Nf3 Nf6 4. Nc3 a6 5. e3 b5 6. b3 Bg4");
        lines(
                "slav",
                Side.BLACK,
                MAIN,
                "exchange",
                "1. d4 d5 2. c4 c6 3. cxd5 cxd5 4. Nc3 Nf6 5. Nf3 Nc6 6. Bf4 Bf5",
                "quiet",
                "1. d4 d5 2. c4 c6 3. Nf3 Nf6 4. e3 Bf5 5. Nc3 e6 6. Nh4 Bg6");

        lines(
                "nimzo_indian",
                Side.WHITE,
                MAIN,
                "huebner",
                "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. e3 c5 5. Bd3 Nc6 6. Nf3 Bxc3+ 7. bxc3 d6",
                "b6",
                "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. e3 b6 5. Bd3 Bb7 6. Nf3 O-O 7. O-O d5");
        lines(
                "nimzo_indian",
                Side.BLACK,
                MAIN,
                "classical",
                "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. Qc2 O-O 5. a3 Bxc3+ 6. Qxc3 b6 7. Bg5 Bb7",
                "saemisch",
                "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. a3 Bxc3+ 5. bxc3 c5 6. e3 Nc6 7. Bd3 O-O");

        String gruenfeld = "1. d4 Nf6 2. c4 g6 3. Nc3 d5 4. cxd5 Nxd5 5. e4 Nxc3 6. bxc3 Bg7 ";
        lines(
                "gruenfeld",
                Side.WHITE,
                "rb1_cxd4",
                gruenfeld + "7. Nf3 c5 8. Rb1 O-O 9. Be2 cxd4 10. cxd4 Qa5+",
                "rb1_nc6",
                gruenfeld + "7. Nf3 c5 8. Rb1 O-O 9. Be2 Nc6 10. d5 Ne5");
        lines(
                "gruenfeld",
                Side.BLACK,
                "exchange",
                gruenfeld + "7. Bc4 c5 8. Ne2 Nc6",
                "russian",
                "1. d4 Nf6 2. c4 g6 3. Nc3 d5 4. Nf3 Bg7 5. Qb3 dxc4 6. Qxc4 O-O 7. e4 a6",
                "bf4",
                "1. d4 Nf6 2. c4 g6 3. Nc3 d5 4. Bf4 Bg7 5. e3 c5 6. dxc5 Qa5 7. Rc1 dxc4");

        lines(
                "scotch",
                Side.WHITE,
                MAIN,
                "classical",
                "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Nxd4 Bc5 5. Be3 Qf6 6. c3 Nge7 7. Bc4 O-O");
        lines(
                "scotch",
                Side.BLACK,
                MAIN,
                "mieses",
                "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Nxd4 Nf6 5. Nxc6 bxc6 6. e5 Qe7 7. Qe2 Nd5",
                "gambit",
                "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Bc4 Nf6 5. e5 d5 6. Bb5 Ne4 7. Nxd4 Bd7");

        lines(
                "pirc",
                Side.WHITE,
                MAIN,
                "c5",
                "1. e4 d6 2. d4 Nf6 3. Nc3 g6 4. f4 Bg7 5. Nf3 c5 6. Bb5+ Bd7 7. e5 Ng4");
        lines(
                "pirc",
                Side.BLACK,
                MAIN,
                "classical",
                "1. e4 d6 2. d4 Nf6 3. Nc3 g6 4. Nf3 Bg7 5. Be2 O-O 6. O-O c6",
                "be3",
                "1. e4 d6 2. d4 Nf6 3. Nc3 g6 4. Be3 Bg7 5. Qd2 c6 6. f3 b5");

        lines(
                "london",
                Side.WHITE,
                MAIN,
                "c5",
                "1. d4 d5 2. Bf4 Nf6 3. e3 c5 4. c3 Nc6 5. Nd2 e6 6. Ngf3 Bd6 7. Bg3 O-O",
                "g6",
                "1. d4 d5 2. Bf4 Nf6 3. e3 g6 4. Nf3 Bg7 5. Be2 O-O 6. O-O c5");
        lines(
                "london",
                Side.BLACK,
                MAIN,
                "nd2",
                "1. d4 d5 2. Bf4 Nf6 3. e3 e6 4. Nd2 Bd6 5. Bg3 O-O 6. Bd3 c5 7. c3 Nc6",
                "bxd6",
                "1. d4 d5 2. Bf4 Nf6 3. e3 e6 4. Nf3 Bd6 5. Bxd6 Qxd6 6. c4 O-O 7. Nc3 c6");

        lines(
                "vienna",
                Side.WHITE,
                MAIN,
                "be7",
                "1. e4 e5 2. Nc3 Nf6 3. f4 d5 4. fxe5 Nxe4 5. Nf3 Be7 6. Qe2 Nxc3 7. dxc3 c5",
                "nc6",
                "1. e4 e5 2. Nc3 Nc6 3. Bc4 Nf6 4. d3 Na5 5. Nge2 Nxc4 6. dxc4 Bc5");
        lines(
                "vienna",
                Side.BLACK,
                MAIN,
                "bc4",
                "1. e4 e5 2. Nc3 Nf6 3. Bc4 Nc6 4. d3 Na5 5. Nge2 Nxc4 6. dxc4 Bc5",
                "g3",
                "1. e4 e5 2. Nc3 Nf6 3. g3 d5 4. exd5 Nxd5 5. Bg2 Nxc3 6. bxc3 Bd6");

        lines(
                "kings_gambit",
                Side.WHITE,
                MAIN,
                "declined",
                "1. e4 e5 2. f4 Bc5 3. Nf3 d6 4. Nc3 Nf6 5. Bc4 Nc6 6. d3 Bg4",
                "falkbeer",
                "1. e4 e5 2. f4 d5 3. exd5 e4 4. d3 Nf6 5. dxe4 Nxe4 6. Nf3 Bc5",
                "modern",
                "1. e4 e5 2. f4 exf4 3. Nf3 d5 4. exd5 Nf6 5. Bc4 Nxd5 6. O-O Be7");
        lines(
                "kings_gambit",
                Side.BLACK,
                MAIN,
                "bishops",
                "1. e4 e5 2. f4 exf4 3. Bc4 Nf6 4. Nc3 c6 5. Bb3 d5 6. exd5 cxd5",
                "hanstein",
                "1. e4 e5 2. f4 exf4 3. Nf3 g5 4. Bc4 Bg7 5. O-O d6 6. d4 h6");

        String benoni = "1. d4 Nf6 2. c4 c5 3. d5 e6 4. Nc3 exd5 5. cxd5 d6 ";
        lines(
                "benoni",
                Side.WHITE,
                "re8",
                benoni + "6. e4 g6 7. Nf3 Bg7 8. Be2 O-O 9. O-O Re8 10. Nd2 Na6",
                "a6",
                benoni + "6. e4 g6 7. Nf3 Bg7 8. Be2 O-O 9. O-O a6 10. a4 Bg4");
        lines(
                "benoni",
                Side.BLACK,
                "classical",
                benoni + "6. e4 g6 7. Nf3 Bg7 8. Be2 O-O",
                "fianchetto",
                benoni + "6. Nf3 g6 7. g3 Bg7 8. Bg2 O-O",
                "taimanov",
                benoni + "6. e4 g6 7. f4 Bg7 8. Bb5+ Nfd7");

        String catalan = "1. d4 Nf6 2. c4 e6 3. g3 d5 4. Bg2 Be7 5. Nf3 O-O 6. O-O dxc4 ";
        lines(
                "catalan",
                Side.WHITE,
                MAIN,
                "open",
                "1. d4 Nf6 2. c4 e6 3. g3 d5 4. Bg2 dxc4 5. Nf3 Be7 6. O-O O-O 7. Qc2 a6",
                "bb4",
                "1. d4 Nf6 2. c4 e6 3. g3 Bb4+ 4. Bd2 Be7 5. Bg2 d5 6. Nf3 O-O");
        lines(
                "catalan",
                Side.BLACK,
                "qc2",
                catalan + "7. Qc2 a6 8. a4 Bd7",
                "ne5",
                catalan + "7. Ne5 Nc6 8. Bxc6 bxc6");

        lines(
                "trompowsky",
                Side.WHITE,
                MAIN,
                "e6",
                "1. d4 Nf6 2. Bg5 e6 3. e4 h6 4. Bxf6 Qxf6 5. Nf3 d6 6. Nc3 Nd7",
                "d5",
                "1. d4 Nf6 2. Bg5 d5 3. Bxf6 exf6 4. e3 Bd6 5. c4 dxc4 6. Bxc4 O-O");
        lines(
                "trompowsky",
                Side.BLACK,
                MAIN,
                "bh4",
                "1. d4 Nf6 2. Bg5 Ne4 3. Bh4 c5 4. f3 g5 5. fxe4 gxh4 6. e3 Bh6",
                "d5_advance",
                "1. d4 Nf6 2. Bg5 Ne4 3. Bf4 c5 4. d5 Qb6 5. Bc1 e6 6. f3 Nf6");
    }

    private OpeningVariations() {}

    /**
     * The lines of {@code opening} for a trainee playing {@code trainee}, never empty: one of them
     * is drilled. {@code opening} is a line of {@link OpeningRepository#ALL}; any other line is its
     * own and only variation.
     */
    public static List<OpeningLine> of(OpeningLine opening, Side trainee) {
        Map<Side, List<OpeningLine>> bySide = BY_OPENING.get(opening.id());
        if (bySide == null
                || OpeningRepository.byId(opening.id()) != opening
                || !bySide.containsKey(trainee)) {
            return Collections.singletonList(opening);
        }
        return bySide.get(trainee);
    }

    /** A variation by its id, or null. */
    static OpeningLine byId(String id) {
        return BY_ID.get(id);
    }

    /**
     * The opening a line belongs to: for a variation the main line of {@link
     * OpeningRepository#ALL}, for any other line that line itself.
     */
    public static OpeningLine openingOf(OpeningLine line) {
        if (!line.isVariation() || BY_ID.get(line.id()) != line) {
            return line;
        }
        return OpeningRepository.byId(line.openingId());
    }

    /**
     * How many plies have to be played before {@code line} can be told from the other lines of its
     * opening and colour: until then a drill shows the opening's name only. 0 for a line that is
     * not a variation.
     */
    public static int revealPly(OpeningLine line) {
        Integer ply = BY_ID.get(line.id()) == line ? REVEAL_PLY.get(line.id()) : null;
        return ply == null ? 0 : ply;
    }

    /**
     * How many plies have to be played before a trainee with {@code trainee} can tell {@code line}
     * from the other lines of its opening: until then a drill does not show how long the line is,
     * which would give it away. Unlike {@link #revealPly(OpeningLine)} this also counts for a main
     * line that is drilled next to variations. 0 for a line that is drilled alone.
     */
    public static int revealPly(OpeningLine line, Side trainee) {
        if (line.isVariation()) {
            return revealPly(line);
        }
        Integer ply =
                OpeningRepository.byId(line.id()) == line
                        ? REVEAL_PLY.get(line.id() + "/" + trainee)
                        : null;
        return ply == null ? 0 : ply;
    }

    /**
     * Every line of {@code opening} for the opening library, the main line first, then the
     * variations met with White and those met with Black. A variation that is only the beginning of
     * another one - the two colours often drill the same line to different lengths - is left out in
     * favour of the longer.
     */
    public static List<OpeningLine> library(OpeningLine opening) {
        List<OpeningLine> variations = new ArrayList<>();
        for (Side side : new Side[] {Side.WHITE, Side.BLACK}) {
            for (OpeningLine line : of(opening, side)) {
                if (line != opening) {
                    variations.add(line);
                }
            }
        }
        List<OpeningLine> all = new ArrayList<>();
        all.add(opening);
        for (OpeningLine line : variations) {
            boolean beginsAnother = false;
            for (OpeningLine other : variations) {
                beginsAnother |=
                        other != line
                                && other.uciMoves().size() > line.uciMoves().size()
                                && firstDifference(line, other) == line.uciMoves().size();
            }
            // Two variations with the very same moves: the first one stands for both.
            boolean listed = false;
            for (OpeningLine shown : all) {
                listed |= shown.uciMoves().equals(line.uciMoves());
            }
            if (!beginsAnother && !listed) {
                all.add(line);
            }
        }
        return all;
    }

    /**
     * The colours whose trainee drills {@code line}, one of the lines {@link #library} gives for
     * {@code opening}: the colours that have it among their lines, or a line it is the beginning
     * of. The opening's main line counts only where it is a line of its own, so for an opening
     * whose main line only leads up to the variations - the Najdorf's ends at 5...a6 - the set is
     * empty. An opening without variations is drilled with both colours.
     */
    public static Set<Side> librarySides(OpeningLine opening, OpeningLine line) {
        Set<Side> sides = EnumSet.noneOf(Side.class);
        for (Side side : new Side[] {Side.WHITE, Side.BLACK}) {
            for (OpeningLine drilled : of(opening, side)) {
                boolean same = drilled == line;
                boolean beginning =
                        line != opening
                                && drilled != opening
                                && drilled.uciMoves().size() < line.uciMoves().size()
                                && firstDifference(drilled, line) == drilled.uciMoves().size();
                if (same || beginning) {
                    sides.add(side);
                }
            }
        }
        return sides;
    }

    /**
     * One of {@code lines} for the next drill, each equally likely - but not the line whose id is
     * {@code lastId} if there is another, so that two drills in a row differ.
     */
    public static OpeningLine pick(List<OpeningLine> lines, String lastId, Random random) {
        return pick(lines, lastId, random, line -> 1);
    }

    /**
     * {@link #pick(List, String, Random)} with the lines weighted: a line of weight 3 is picked
     * three times as often as one of weight 1. Weights are at least 1.
     */
    public static OpeningLine pick(
            List<OpeningLine> lines,
            String lastId,
            Random random,
            ToIntFunction<OpeningLine> weight) {
        List<OpeningLine> candidates = new ArrayList<>();
        for (OpeningLine line : lines) {
            if (!line.id().equals(lastId)) {
                candidates.add(line);
            }
        }
        if (candidates.isEmpty()) {
            candidates = lines;
        }
        int total = 0;
        for (OpeningLine line : candidates) {
            total += Math.max(1, weight.applyAsInt(line));
        }
        int drawn = random.nextInt(total);
        for (OpeningLine line : candidates) {
            drawn -= Math.max(1, weight.applyAsInt(line));
            if (drawn < 0) {
                return line;
            }
        }
        return candidates.get(candidates.size() - 1);
    }

    /** Index of the first ply at which two lines differ, or the shorter one's length. */
    public static int firstDifference(OpeningLine a, OpeningLine b) {
        int shared = Math.min(a.uciMoves().size(), b.uciMoves().size());
        for (int i = 0; i < shared; i++) {
            if (!a.uciMoves().get(i).equals(b.uciMoves().get(i))) {
                return i;
            }
        }
        return shared;
    }

    private static void lines(String openingId, Side trainee, String... keysAndMoves) {
        OpeningLine opening = OpeningRepository.byId(openingId);
        if (opening == null) {
            throw new IllegalStateException("no opening " + openingId);
        }
        List<String> ids = new ArrayList<>();
        List<List<String>> moves = new ArrayList<>();
        for (int i = 0; i < keysAndMoves.length; i++) {
            if (keysAndMoves[i].equals(MAIN)) {
                ids.add(openingId);
                moves.add(opening.uciMoves());
            } else {
                ids.add(openingId + ":" + keysAndMoves[i]);
                moves.add(uci(keysAndMoves[++i]));
            }
        }
        List<OpeningLine> lines = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            // The plies up to the move that sets this line apart from each of the others.
            int reveal = 0;
            for (int j = 0; j < ids.size(); j++) {
                if (j != i) {
                    reveal = Math.max(reveal, firstDifference(moves.get(i), moves.get(j)) + 1);
                }
            }
            reveal = Math.min(reveal, moves.get(i).size());
            if (ids.get(i).equals(openingId)) {
                REVEAL_PLY.put(openingId + "/" + trainee, reveal);
                lines.add(opening);
                continue;
            }
            OpeningLine line =
                    new OpeningLine(
                            ids.get(i),
                            moves.get(i),
                            Math.max(
                                    Math.min(opening.definingPlies(), moves.get(i).size()),
                                    reveal));
            if (BY_ID.put(line.id(), line) != null) {
                throw new IllegalStateException("duplicate variation " + line.id());
            }
            REVEAL_PLY.put(line.id(), reveal);
            lines.add(line);
        }
        BY_OPENING
                .computeIfAbsent(openingId, id -> new EnumMap<>(Side.class))
                .put(trainee, Collections.unmodifiableList(lines));
    }

    private static int firstDifference(List<String> a, List<String> b) {
        int shared = Math.min(a.size(), b.size());
        for (int i = 0; i < shared; i++) {
            if (!a.get(i).equals(b.get(i))) {
                return i;
            }
        }
        return shared;
    }

    private static List<String> uci(String san) {
        MoveList moves = new MoveList();
        try {
            moves.loadFromSan(san);
        } catch (RuntimeException e) {
            throw new IllegalStateException("not a legal line: " + san, e);
        }
        List<String> uci = new ArrayList<>();
        for (Move move : moves) {
            uci.add(move.toString());
        }
        return uci;
    }
}
