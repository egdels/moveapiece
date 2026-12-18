/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Rank;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.game.VariationType;
import com.github.bhlangonijr.chesslib.move.Move;
import com.github.bhlangonijr.chesslib.move.MoveConversionException;
import com.github.bhlangonijr.chesslib.move.MoveList;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wraps a chesslib {@link Board} with the subset of operations the UI and the engine bridge need:
 * applying moves by square (with promotion choice), applying engine moves given as raw UCI strings,
 * undo/redo, and game-end state.
 *
 * <p>Undo/redo is a plain two-stack model: {@link #undoLastMove()} moves the last played move onto
 * a redo stack, {@link #redoMove()} moves it back. Playing any new move (by either {@link
 * #applyMove} or {@link #applyUciMove}) discards the redo stack, same as in any editor - once a
 * different move branches off from an earlier point, the old "future" is no longer reachable. The
 * move that already follows in the known line is no such branch: playing it is a redo, and the rest
 * of the line stays.
 */
public class ChessGame {

    private static final String START_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private final Board board = new Board();
    private final List<Move> moveHistory = new ArrayList<>();
    private final List<Move> redoHistory = new ArrayList<>();
    private String startFen = START_FEN;

    /**
     * Tag pairs of an imported PGN game, kept for its export (see {@link #pgnTags()}); empty for a
     * game that was not imported.
     */
    private Map<String, String> pgnTags = Map.of();

    /** The tags {@link #pgnTags()} keeps of an imported game. */
    private static final List<String> KEPT_TAGS =
            List.of("Event", "Site", "Date", "Round", "White", "Black", "Result");

    /** The Event tag of an exported game without one of its own: the same in every language. */
    public static final String DEFAULT_EVENT = "MoveAPiece";

    /** Why a game is drawn, see {@link #drawReason()}. */
    public enum DrawReason {
        STALEMATE,
        REPETITION,
        FIFTY_MOVES,
        INSUFFICIENT_MATERIAL
    }

    public Piece pieceAt(Square square) {
        return board.getPiece(square);
    }

    public Side sideToMove() {
        return board.getSideToMove();
    }

    /**
     * Squares the piece on {@code from} can move to. In Chess960 a castle move is the king moving
     * onto its own rook; its final square (g- or c-file) is listed as well, since that is where
     * players expect to put the king - see {@link #applyMove}.
     */
    public List<Square> legalDestinationsFrom(Square from) {
        List<Square> result = new ArrayList<>();
        for (Move m : board.legalMoves()) {
            if (m.getFrom() == from && !result.contains(m.getTo())) {
                result.add(m.getTo());
            }
            Square castleTarget = chess960KingTarget(m);
            // Not when the king already stands there: clicking the king again deselects it, and
            // that castle is still the king put onto its rook.
            if (m.getFrom() == from
                    && castleTarget != null
                    && castleTarget != from
                    && !result.contains(castleTarget)) {
                result.add(castleTarget);
            }
        }
        return result;
    }

    public boolean isPromotion(Square from, Square to) {
        for (Move m : board.legalMoves()) {
            if (m.getFrom() == from && m.getTo() == to && m.getPromotion() != Piece.NONE) {
                return true;
            }
        }
        return false;
    }

    /**
     * Applies a move chosen by square, resolving to the matching legal move.
     *
     * @param promotion desired promotion piece, or {@code null} if the move is not a promotion
     * @return true if a matching legal move was found and applied
     */
    public boolean applyMove(Square from, Square to, Piece promotion) {
        Piece wantedPromotion = promotion == null ? Piece.NONE : promotion;
        List<Move> legalMoves = board.legalMoves();
        for (Move m : legalMoves) {
            if (m.getFrom() == from && m.getTo() == to && m.getPromotion() == wantedPromotion) {
                return play(m);
            }
        }
        // Chess960: the king put on its castling square castles, unless a plain king move goes
        // there - that one keeps the square, castling is then the king put onto its rook.
        for (Move m : legalMoves) {
            if (m.getFrom() == from && to != from && chess960KingTarget(m) == to) {
                return play(m);
            }
        }
        return false;
    }

    /**
     * Plays a legal move. The move that already follows in the known line is played as a redo, so
     * that the rest of the line stays; any other move discards it.
     */
    private boolean play(Move move) {
        if (!redoHistory.isEmpty() && move.equals(redoHistory.get(redoHistory.size() - 1))) {
            return redoMove();
        }
        if (!board.doMove(move)) {
            return false;
        }
        moveHistory.add(move);
        redoHistory.clear();
        return true;
    }

    /**
     * For a Chess960 castle move (the king moving onto its own rook), the square the king ends up
     * on; null for any other move.
     */
    private Square chess960KingTarget(Move move) {
        if (!isChess960() || !board.getContext().isCastleMove(move)) {
            return null;
        }
        Piece target = board.getPiece(move.getTo());
        Piece king = board.getPiece(move.getFrom());
        if (king.getPieceType() != PieceType.KING
                || target.getPieceType() != PieceType.ROOK
                || target.getPieceSide() != king.getPieceSide()) {
            return null;
        }
        boolean kingSide = board.getContext().isKingSideCastle(move);
        if (king.getPieceSide() == Side.WHITE) {
            return kingSide ? Square.G1 : Square.C1;
        }
        return kingSide ? Square.G8 : Square.C8;
    }

    /**
     * Whether the move from {@code from} to {@code to} in the current position captures, for
     * choosing its sound. A Chess960 castle, the king moving onto its own rook, captures nothing;
     * an en passant capture does, although its destination is empty.
     */
    public boolean isCapture(Square from, Square to) {
        Piece moving = board.getPiece(from);
        Piece target = board.getPiece(to);
        if (target != Piece.NONE) {
            return target.getPieceSide() != moving.getPieceSide();
        }
        return moving.getPieceType() == PieceType.PAWN && from.getFile() != to.getFile();
    }

    /**
     * An engine move in the current position as the player would make it, for showing it: a
     * Chess960 castle, which the engine writes as the king moving onto its own rook ("b1a1"),
     * becomes the king's move to its castling square ("b1c1"). It stays as it is when the king
     * already stands there, or when a plain king move goes there, which {@link #applyMove} would
     * play instead. Any other move is returned unchanged.
     */
    public String playerUci(String uciMove) {
        if (!isChess960() || uciMove == null || uciMove.length() < 4) {
            return uciMove;
        }
        Move move = new Move(uciMove, board.getSideToMove());
        Square target = chess960KingTarget(move);
        if (target == null || target == move.getFrom()) {
            return uciMove;
        }
        for (Move m : board.legalMoves()) {
            if (m.getFrom() == move.getFrom() && m.getTo() == target) {
                return uciMove;
            }
        }
        return uciMove.substring(0, 2) + target.value().toLowerCase(Locale.ROOT);
    }

    /**
     * Applies a move given in UCI notation (e.g. "e2e4", "e7e8q"), as returned by the engine. In
     * Chess960, castling is the king moving onto its own rook ("b1a1"), as with Stockfish's
     * UCI_Chess960. Only a legal move of the position is played: chesslib's own validation of a
     * move does not check how the piece moves (a pawn from e2 to e5 would pass), so the move is
     * looked up among the legal moves - which also covers an origin square without a piece, e.g. a
     * physical-board move confirmed against a position the board has since drifted from.
     *
     * @return false, with nothing changed, for anything that is not a legal move here
     */
    public boolean applyUciMove(String uciMove) {
        Move move = legalMoveOf(uciMove);
        return move != null && play(move);
    }

    /**
     * Whether {@code uciMove} is a legal move in the position on the board, written in UCI
     * notation; false for anything else, also for text that is no move at all ("z9z9"), as an
     * engine that went wrong may send.
     */
    public boolean isLegalUci(String uciMove) {
        return legalMoveOf(uciMove) != null;
    }

    private Move legalMoveOf(String uciMove) {
        if (uciMove == null || uciMove.length() < 4 || uciMove.length() > 5) {
            return null;
        }
        Move move;
        try {
            move = new Move(uciMove, board.getSideToMove());
        } catch (RuntimeException notAMove) {
            return null;
        }
        return board.legalMoves().contains(move) ? move : null;
    }

    /**
     * Undoes the last move, e.g. moving it to the redo stack; false if there is nothing to undo.
     */
    public boolean undoLastMove() {
        if (moveHistory.isEmpty()) {
            return false;
        }
        board.undoMove();
        redoHistory.add(moveHistory.remove(moveHistory.size() - 1));
        return true;
    }

    /** Reapplies the most recently undone move; false if there is nothing to redo. */
    public boolean redoMove() {
        if (redoHistory.isEmpty()) {
            return false;
        }
        Move move = redoHistory.remove(redoHistory.size() - 1);
        board.doMove(move);
        moveHistory.add(move);
        return true;
    }

    /**
     * {@link #undoLastMove()} for a game against an opponent that moves by itself: if that leaves
     * {@code autoSide} to move, its move is taken back too, so the player lands on their own turn
     * rather than watching the opponent move again at once.
     *
     * @param autoSide the side that is not played by hand, or {@code null} if both are
     * @return false if there was nothing to undo
     */
    public boolean undoLastMove(Side autoSide) {
        if (!undoLastMove()) {
            return false;
        }
        if (autoSide != null && moveCount() > 0 && sideToMove() == autoSide) {
            undoLastMove();
        }
        return true;
    }

    /**
     * Mirrors {@link #undoLastMove(Side)}: reapplies the player's move and, if that leaves {@code
     * autoSide} to move and its reply was undone as well, that reply too.
     *
     * @return false if there was nothing to redo
     */
    public boolean redoMove(Side autoSide) {
        if (!redoMove()) {
            return false;
        }
        if (autoSide != null && canRedo() && sideToMove() == autoSide) {
            redoMove();
        }
        return true;
    }

    /**
     * Forgets the moves that could still be redone: the line ends with the position on the board.
     * For a game in which a move played again must not bring the old reply back.
     */
    public void discardRedoLine() {
        redoHistory.clear();
    }

    /** Whether {@link #redoMove()} has a move to reapply. */
    public boolean canRedo() {
        return !redoHistory.isEmpty();
    }

    /**
     * Jumps to the position right after {@code targetPly} moves from the start (0 = starting
     * position), via repeated {@link #undoLastMove()}/{@link #redoMove()} - same two stacks, no
     * rebuild from scratch, so this is exactly what clicking a move in the history and landing on
     * it does. Clamped to what undo/redo can actually reach (negative or beyond the redo stack).
     *
     * @return the ply actually reached, i.e. the new {@link #moveCount()}
     */
    public int jumpToPly(int targetPly) {
        while (moveCount() > targetPly && undoLastMove()) {
            // continue
        }
        while (moveCount() < targetPly && redoMove()) {
            // continue
        }
        return moveCount();
    }

    /**
     * The move {@link #redoMove()} would reapply, in UCI notation, or null if there is none - the
     * next move of the known line when the position on the board is an earlier one.
     */
    public String redoMoveUci() {
        return redoHistory.isEmpty() ? null : redoHistory.get(redoHistory.size() - 1).toString();
    }

    /** The move that led to the current position in UCI notation, or null at the start. */
    public String lastMoveUci() {
        return moveHistory.isEmpty() ? null : moveHistory.get(moveHistory.size() - 1).toString();
    }

    /** The square of the king that is in check, or null if the side to move is not in check. */
    public Square checkedKingSquare() {
        if (!isCheck()) {
            return null;
        }
        Piece king = sideToMove() == Side.WHITE ? Piece.WHITE_KING : Piece.BLACK_KING;
        for (Square square : Square.values()) {
            if (square != Square.NONE && pieceAt(square) == king) {
                return square;
            }
        }
        return null;
    }

    /** Whether {@code square} holds a piece of the side to move. */
    public boolean hasSideToMovePieceOn(Square square) {
        Piece piece = pieceAt(square);
        return piece != Piece.NONE && piece.getPieceSide() == sideToMove();
    }

    public boolean isCheckmate() {
        return board.isMated();
    }

    public boolean isStalemate() {
        return board.isStaleMate();
    }

    /**
     * Whether the game is drawn by the rules: stalemate, threefold repetition, the fifty-move rule
     * or a dead position (see {@link #drawReason()}).
     */
    public boolean isDraw() {
        return drawReason() != null;
    }

    /**
     * Whether {@code side} cannot checkmate by any series of legal moves in this position (FIDE
     * 6.9: a flag fall is then a draw). Only the clear cases: a bare king; a single knight, unless
     * the other side has something but queens to block its own king with; bishops all on squares of
     * one colour, unless the other side has a knight, a pawn or a bishop on the other colour.
     */
    public boolean cannotMate(Side side) {
        int knights = 0;
        int bishopColours = 0; // bit 0: a bishop on a dark square, bit 1: on a light one
        List<Integer> theirs = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            Piece piece = board.getPiece(Square.squareAt(i));
            if (piece == Piece.NONE || piece.getPieceType() == PieceType.KING) {
                continue;
            }
            if (piece.getPieceSide() != side) {
                theirs.add(i);
                continue;
            }
            if (piece.getPieceType() == PieceType.KNIGHT) {
                knights++;
            } else if (piece.getPieceType() == PieceType.BISHOP) {
                bishopColours |= 1 << squareColour(i);
            } else {
                return false;
            }
        }
        if (knights == 0 && bishopColours == 0) {
            return true;
        }
        if (knights == 1 && bishopColours == 0) {
            for (int i : theirs) {
                if (board.getPiece(Square.squareAt(i)).getPieceType() != PieceType.QUEEN) {
                    return false;
                }
            }
            return true;
        }
        if (knights == 0 && Integer.bitCount(bishopColours) == 1) {
            for (int i : theirs) {
                PieceType type = board.getPiece(Square.squareAt(i)).getPieceType();
                if (type == PieceType.KNIGHT
                        || type == PieceType.PAWN
                        || (type == PieceType.BISHOP
                                && (bishopColours & (1 << squareColour(i))) == 0)) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    /** 0 for a dark square (a1), 1 for a light one; squares are indexed a1 = 0 .. h8 = 63. */
    private static int squareColour(int index) {
        return ((index & 7) + (index >> 3)) & 1;
    }

    /** Why the game is drawn, or null if it is not; stalemate first, then the material. */
    public DrawReason drawReason() {
        return drawReason(board);
    }

    private static DrawReason drawReason(Board board) {
        if (board.isStaleMate()) {
            return DrawReason.STALEMATE;
        }
        if (isInsufficientMaterial(board)) {
            return DrawReason.INSUFFICIENT_MATERIAL;
        }
        if (board.isRepetition()) {
            return DrawReason.REPETITION;
        }
        if (board.getHalfMoveCounter() >= 100) {
            return DrawReason.FIFTY_MOVES;
        }
        return null;
    }

    /**
     * Whether neither side can mate any more, by any series of legal moves: kings alone, a single
     * knight or bishop, or only bishops that all stand on squares of one colour. Not chesslib's own
     * test, which also ends K+N against K+N or K+B against K+N, where a mate is still possible.
     */
    static boolean isInsufficientMaterial(Board board) {
        long heavyOrPawns =
                board.getBitboard(Piece.WHITE_QUEEN)
                        | board.getBitboard(Piece.BLACK_QUEEN)
                        | board.getBitboard(Piece.WHITE_ROOK)
                        | board.getBitboard(Piece.BLACK_ROOK)
                        | board.getBitboard(Piece.WHITE_PAWN)
                        | board.getBitboard(Piece.BLACK_PAWN);
        if (heavyOrPawns != 0L) {
            return false;
        }
        long knights =
                board.getBitboard(Piece.WHITE_KNIGHT) | board.getBitboard(Piece.BLACK_KNIGHT);
        long bishops =
                board.getBitboard(Piece.WHITE_BISHOP) | board.getBitboard(Piece.BLACK_BISHOP);
        if (Long.bitCount(knights | bishops) <= 1) {
            return true;
        }
        if (knights != 0L) {
            return false;
        }
        boolean light = false;
        boolean dark = false;
        for (Square square : Square.values()) {
            if (square != Square.NONE && (bishops & square.getBitboard()) != 0L) {
                if (square.isLightSquare()) {
                    light = true;
                } else {
                    dark = true;
                }
            }
        }
        return !(light && dark);
    }

    public boolean isCheck() {
        return board.isKingAttacked();
    }

    public boolean isGameOver() {
        return isCheckmate() || isStalemate() || isDraw();
    }

    /** Space-separated UCI moves from the start position, for "position startpos moves ...". */
    public String toUciMoveList() {
        return uciOf(moveHistory);
    }

    /**
     * Like {@link #toUciMoveList()}, but includes still-redoable future moves too - see {@link
     * #toFullSan()}.
     */
    public String toFullUciMoveList() {
        return uciOf(fullMoveList());
    }

    private String uciOf(List<Move> moves) {
        StringBuilder sb = new StringBuilder();
        for (Move m : moves) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(m.toString());
        }
        return sb.toString();
    }

    public void reset() {
        loadFen(START_FEN);
    }

    /** Starts a Chess960 game from starting position {@code number} (see {@link Chess960}). */
    public void resetChess960(int number) {
        loadFen(Chess960.startFen(number), true);
    }

    /**
     * Whether this game is played under Chess960 castling rules: the king castles onto its own
     * rook, wherever king and rooks started.
     */
    public boolean isChess960() {
        return board.getContext().getVariationType() == VariationType.CHESS960;
    }

    /**
     * The Chess960 starting position number of {@link #startFen()}, or -1 if this is no Chess960
     * game or did not start from one of the 960 starting positions (e.g. an imported game in
     * progress).
     */
    public int chess960Number() {
        if (!isChess960()) {
            return -1;
        }
        String[] ranks = startFen.trim().split("\\s+")[0].split("/");
        if (ranks.length != 8
                || !"pppppppp".equals(ranks[1])
                || !"PPPPPPPP".equals(ranks[6])
                || !ranks[0].equals(ranks[7].toLowerCase(Locale.ROOT))) {
            return -1;
        }
        return Chess960.numberOf(ranks[7]);
    }

    /**
     * FEN the current move history starts from; {@link #START_FEN} unless {@link #loadFen} was
     * used.
     */
    public String startFen() {
        return startFen;
    }

    /** Whether the move history starts from the standard starting position. */
    public boolean startsFromStandardPosition() {
        return START_FEN.equals(startFen);
    }

    /**
     * How many half-moves lie between White's move 1 and this game's first move, per {@link
     * #startFen()}: 0 for a game from the initial position, 1 when it starts with Black to move at
     * move 1. Even means White moves first.
     */
    public int startPly() {
        String[] fields = startFen.trim().split("\\s+");
        int fullMove = 1;
        if (fields.length > 5) {
            try {
                fullMove = Math.max(1, Integer.parseInt(fields[5]));
            } catch (NumberFormatException ignored) {
                // No usable move number in the FEN: count from move 1.
            }
        }
        boolean blackFirst = fields.length > 1 && "b".equals(fields[1]);
        return (fullMove - 1) * 2 + (blackFirst ? 1 : 0);
    }

    /**
     * Sets up an arbitrary position, clearing move history.
     *
     * @throws IllegalArgumentException if the FEN cannot be read or the position cannot be played
     *     from (see {@link #isPlayable}); the game is then left as it was
     */
    public void loadFen(String fen) {
        loadFen(fen, false);
    }

    /**
     * Like {@link #loadFen(String)}; {@code chess960} forces Chess960 castling rules, which
     * chesslib otherwise only infers from the FEN (Shredder castling rights or a king off the
     * e-file). The start FEN is then kept in chesslib's Shredder form, so that it names the
     * castling rooks unambiguously and is read back as Chess960 wherever it is used.
     *
     * <p>Castling rights for which the king or the rook is not on its square are dropped (the FEN
     * kept as {@link #startFen()} then has them dropped too): no castle is offered with a piece
     * that is not there.
     *
     * <p>An en-passant square no pawn can have passed (no pawn of the side that moved last in front
     * of it, or a piece on it or behind it) is dropped as well.
     *
     * <p>The move counters are held in the range Stockfish accepts ({@link #withCountersInRange}):
     * a FEN with a huge or negative counter loads, with the counter at its limit.
     *
     * @throws IllegalArgumentException if the FEN cannot be read or the position cannot be played
     *     from (see {@link #isPlayable}); the game is then left as it was
     */
    public void loadFen(String fen, boolean chess960) {
        Board probe = new Board();
        String usable;
        try {
            usable = usableFen(fen, chess960);
            probe.loadFromFen(usable, chess960);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Unreadable FEN: " + fen, e);
        }
        String problem = unplayableReason(probe);
        if (problem != null) {
            throw new IllegalArgumentException(
                    "Not a position to play from (" + problem + "): " + fen);
        }
        board.loadFromFen(usable, chess960);
        startFen = chess960 ? board.getFen() : usable;
        moveHistory.clear();
        redoHistory.clear();
        pgnTags = Map.of();
        readInPart = false;
    }

    /**
     * Whether a game can be played on from {@code fen}: it can be read, each side has exactly one
     * king, no pawn stands on the first or last rank, the side that is not to move is not in check
     * (its king could be taken), each side has no more pieces than a game can bring about (at most
     * eight pawns, and no more promoted pieces than pawns it lacks), and the side to move is not in
     * a check no move can give.
     */
    public static boolean isPlayable(String fen) {
        return isPlayable(fen, false);
    }

    /** {@link #isPlayable(String)} under Chess960 castling rules if {@code chess960}. */
    public static boolean isPlayable(String fen, boolean chess960) {
        try {
            Board probe = new Board();
            probe.loadFromFen(usableFen(fen, chess960), chess960);
            return unplayableReason(probe) == null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String unplayableReason(Board board) {
        if (Long.bitCount(board.getBitboard(Piece.WHITE_KING)) != 1
                || Long.bitCount(board.getBitboard(Piece.BLACK_KING)) != 1) {
            return "kings";
        }
        long pawns = board.getBitboard(Piece.WHITE_PAWN) | board.getBitboard(Piece.BLACK_PAWN);
        for (Square square : Square.values()) {
            if (square != Square.NONE
                    && (pawns & square.getBitboard()) != 0L
                    && (square.getRank() == Rank.RANK_1 || square.getRank() == Rank.RANK_8)) {
                return "pawn on the first or last rank";
            }
        }
        Side toMove = board.getSideToMove();
        if (board.squareAttackedBy(board.getKingSquare(toMove.flip()), toMove) != 0L) {
            return "the side not to move is in check";
        }
        for (Side side : Side.values()) {
            if (!hasPossibleMaterial(board, side)) {
                return "more pieces than a game can bring about";
            }
        }
        if (!isPossibleCheck(board)) {
            return "a check no move can give";
        }
        return null;
    }

    /**
     * {@code fen} as it is loaded: counters in range, castling rights and an en-passant square only
     * where the pieces allow them.
     */
    static String usableFen(String fen, boolean chess960) {
        return withPossibleEnPassant(
                withPossibleCastlingRights(withCountersInRange(fen), chess960));
    }

    /**
     * Whether {@code fen} reads as a FEN at all: eight ranks of eight squares with known piece
     * letters, and the side to move as "w" or "b". Says nothing about whether the position can be
     * played from ({@link #isPlayable}); a text that fails here is no position, not an impossible
     * one.
     */
    public static boolean isReadableFen(String fen) {
        if (fen == null) {
            return false;
        }
        String[] fields = fen.trim().split("\\s+");
        if (fields.length < 2 || !(fields[1].equals("w") || fields[1].equals("b"))) {
            return false;
        }
        String[] ranks = fields[0].split("/", -1);
        if (ranks.length != 8) {
            return false;
        }
        for (String rank : ranks) {
            int files = 0;
            for (int k = 0; k < rank.length(); k++) {
                char c = rank.charAt(k);
                if (c >= '1' && c <= '8') {
                    files += c - '0';
                } else if ("pnbrqkPNBRQK".indexOf(c) >= 0) {
                    files++;
                } else {
                    return false;
                }
            }
            if (files != 8) {
                return false;
            }
        }
        return true;
    }

    /**
     * {@code fen} without an en-passant square that no double step can have left: with White to
     * move it must be on the sixth rank, empty, with the square behind it empty and a black pawn in
     * front of it (and mirrored for Black). Returned unchanged when the square holds or none is
     * given.
     */
    static String withPossibleEnPassant(String fen) {
        if (fen == null) {
            return null;
        }
        String[] fields = fen.trim().split("\\s+");
        if (fields.length < 4 || fields[3].equals("-")) {
            return fen;
        }
        if (enPassantHolds(fields)) {
            return fen;
        }
        fields[3] = "-";
        return String.join(" ", fields);
    }

    private static boolean enPassantHolds(String[] fields) {
        String square = fields[3];
        if (square.length() != 2) {
            return false;
        }
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '1';
        boolean whiteToMove = fields[1].equals("w");
        if (file < 0 || file > 7 || rank != (whiteToMove ? 5 : 2)) {
            return false;
        }
        Piece[][] squares;
        try {
            squares = placement(fields[0]);
        } catch (RuntimeException e) {
            return true; // left for the FEN reader to refuse
        }
        int step = whiteToMove ? -1 : 1; // from the square towards the pawn that passed it
        Piece passed = whiteToMove ? Piece.BLACK_PAWN : Piece.WHITE_PAWN;
        return squares[rank][file] == Piece.NONE
                && squares[rank - step][file] == Piece.NONE
                && squares[rank + step][file] == passed;
    }

    /** Light squares of the board (h1 is light), for telling bishops apart. */
    private static final long LIGHT_SQUARES = 0x55AA55AA55AA55AAL;

    /**
     * Whether {@code side}'s pieces can stand on the board after a game: at most eight pawns, and
     * no more pieces beyond the starting set - a second queen, a third rook or knight, a second
     * bishop on squares of one colour - than pawns it lacks, since each came from a promotion.
     */
    static boolean hasPossibleMaterial(Board board, Side side) {
        boolean white = side == Side.WHITE;
        int pawns = Long.bitCount(board.getBitboard(white ? Piece.WHITE_PAWN : Piece.BLACK_PAWN));
        if (pawns > 8) {
            return false;
        }
        int queens =
                Long.bitCount(board.getBitboard(white ? Piece.WHITE_QUEEN : Piece.BLACK_QUEEN));
        int rooks = Long.bitCount(board.getBitboard(white ? Piece.WHITE_ROOK : Piece.BLACK_ROOK));
        int knights =
                Long.bitCount(board.getBitboard(white ? Piece.WHITE_KNIGHT : Piece.BLACK_KNIGHT));
        long bishops = board.getBitboard(white ? Piece.WHITE_BISHOP : Piece.BLACK_BISHOP);
        int lightBishops = Long.bitCount(bishops & LIGHT_SQUARES);
        int darkBishops = Long.bitCount(bishops & ~LIGHT_SQUARES);
        int promoted =
                Math.max(0, queens - 1)
                        + Math.max(0, rooks - 2)
                        + Math.max(0, knights - 2)
                        + Math.max(0, lightBishops - 1)
                        + Math.max(0, darkBishops - 1);
        return promoted <= 8 - pawns;
    }

    /**
     * Whether the check the side to move is in, if any, can have come from a move: never by three
     * pieces or more, and a double check always involves a bishop, rook or queen whose line the
     * moving piece opened - so not by two pieces of which neither is one, nor by two bishops.
     */
    static boolean isPossibleCheck(Board board) {
        Side toMove = board.getSideToMove();
        long checkers = board.squareAttackedBy(board.getKingSquare(toMove), toMove.flip());
        int count = Long.bitCount(checkers);
        if (count <= 1) {
            return true;
        }
        if (count > 2) {
            return false;
        }
        boolean white = toMove.flip() == Side.WHITE;
        long sliders =
                board.getBitboard(white ? Piece.WHITE_BISHOP : Piece.BLACK_BISHOP)
                        | board.getBitboard(white ? Piece.WHITE_ROOK : Piece.BLACK_ROOK)
                        | board.getBitboard(white ? Piece.WHITE_QUEEN : Piece.BLACK_QUEEN);
        if ((checkers & sliders) == 0L) {
            return false;
        }
        long bishops = board.getBitboard(white ? Piece.WHITE_BISHOP : Piece.BLACK_BISHOP);
        return Long.bitCount(checkers & bishops) < 2;
    }

    /** The largest full-move number Stockfish accepts in a FEN; above it, it quits. */
    static final long MAX_FULLMOVE_NUMBER = 100_000;

    /** The largest halfmove clock kept from a FEN: far beyond the fifty-move rule. */
    static final long MAX_HALFMOVE_CLOCK = 30_000;

    /**
     * {@code fen} with its move counters in range: a halfmove clock from 0 to {@link
     * #MAX_HALFMOVE_CLOCK}, a full-move number from 1 to {@link #MAX_FULLMOVE_NUMBER} - any number
     * of digits is read, a negative one counts as the lowest value. Counters that are no number at
     * all are left for the FEN reader to refuse. Returned unchanged when both are in range.
     */
    static String withCountersInRange(String fen) {
        if (fen == null) {
            return null;
        }
        String[] fields = fen.trim().split("\\s+");
        if (fields.length < 6) {
            return fen;
        }
        String halfmove = counterInRange(fields[4], 0, MAX_HALFMOVE_CLOCK);
        String fullmove = counterInRange(fields[5], 1, MAX_FULLMOVE_NUMBER);
        if (halfmove.equals(fields[4]) && fullmove.equals(fields[5])) {
            return fen;
        }
        fields[4] = halfmove;
        fields[5] = fullmove;
        return String.join(" ", fields);
    }

    private static String counterInRange(String counter, long min, long max) {
        if (!counter.matches("[+-]?\\d+")) {
            return counter;
        }
        if (counter.startsWith("-")) {
            return Long.toString(min);
        }
        String digits = counter.replaceFirst("^\\+?0*", "");
        if (digits.isEmpty()) {
            return Long.toString(min);
        }
        if (digits.length() > 18) {
            return Long.toString(max);
        }
        long value = Long.parseLong(digits);
        long kept = Math.max(min, Math.min(max, value));
        return kept == value && digits.equals(counter) ? counter : Long.toString(kept);
    }

    /**
     * Whether chesslib reads {@code fen} as Chess960 by itself: castling rights given as rook files
     * (Shredder-FEN), or rights for a king off the e-file.
     */
    private static boolean impliesChess960(String[] fields, Piece[][] squares) {
        String rights = fields[2];
        for (int i = 0; i < rights.length(); i++) {
            char c = rights.charAt(i);
            if ((c >= 'A' && c <= 'H') || (c >= 'a' && c <= 'h')) {
                return true;
            }
        }
        boolean white = rights.indexOf('K') >= 0 || rights.indexOf('Q') >= 0;
        boolean black = rights.indexOf('k') >= 0 || rights.indexOf('q') >= 0;
        return (white && kingFile(squares, Side.WHITE) >= 0 && kingFile(squares, Side.WHITE) != 4)
                || (black
                        && kingFile(squares, Side.BLACK) >= 0
                        && kingFile(squares, Side.BLACK) != 4);
    }

    /**
     * {@code fen} without the castling rights that the pieces do not allow: a right needs the king
     * on its first rank and a rook of its colour on the side it castles to - in standard chess on
     * the corner square with the king on the e-file, in Chess960 anywhere beyond the king (a
     * Shredder letter names the rook's file). Returned unchanged when every right holds.
     */
    static String withPossibleCastlingRights(String fen, boolean chess960) {
        String[] fields = fen.trim().split("\\s+");
        if (fields.length < 3 || fields[2].equals("-")) {
            return fen;
        }
        Piece[][] squares = placement(fields[0]);
        boolean as960 = chess960 || impliesChess960(fields, squares);
        StringBuilder kept = new StringBuilder();
        for (int i = 0; i < fields[2].length(); i++) {
            char c = fields[2].charAt(i);
            if (castlingRightHolds(squares, c, as960)) {
                kept.append(c);
            }
        }
        String rights = kept.length() == 0 ? "-" : kept.toString();
        if (rights.equals(fields[2])) {
            return fen;
        }
        fields[2] = rights;
        return String.join(" ", fields);
    }

    private static int kingFile(Piece[][] squares, Side side) {
        int rank = side == Side.WHITE ? 0 : 7;
        Piece king = side == Side.WHITE ? Piece.WHITE_KING : Piece.BLACK_KING;
        for (int file = 0; file < 8; file++) {
            if (squares[rank][file] == king) {
                return file;
            }
        }
        return -1;
    }

    private static boolean castlingRightHolds(Piece[][] squares, char right, boolean chess960) {
        Side side = Character.isUpperCase(right) ? Side.WHITE : Side.BLACK;
        int rank = side == Side.WHITE ? 0 : 7;
        Piece rook = side == Side.WHITE ? Piece.WHITE_ROOK : Piece.BLACK_ROOK;
        int kingFile = kingFile(squares, side);
        if (kingFile < 0) {
            return false;
        }
        char lower = Character.toLowerCase(right);
        if (lower >= 'a' && lower <= 'h') {
            int rookFile = lower - 'a';
            return rookFile != kingFile && squares[rank][rookFile] == rook;
        }
        if (lower != 'k' && lower != 'q') {
            return false;
        }
        boolean kingSide = lower == 'k';
        if (!chess960) {
            return kingFile == 4 && squares[rank][kingSide ? 7 : 0] == rook;
        }
        int step = kingSide ? 1 : -1;
        for (int file = kingFile + step; file >= 0 && file < 8; file += step) {
            if (squares[rank][file] == rook) {
                return true;
            }
        }
        return false;
    }

    /** The pieces of a FEN's placement field, [rank][file] from a1; unreadable parts stay empty. */
    private static Piece[][] placement(String field) {
        Piece[][] squares = new Piece[8][8];
        for (Piece[] rank : squares) {
            Arrays.fill(rank, Piece.NONE);
        }
        String[] ranks = field.split("/");
        for (int r = 0; r < ranks.length && r < 8; r++) {
            int file = 0;
            for (int k = 0; k < ranks[r].length(); k++) {
                char c = ranks[r].charAt(k);
                if (Character.isDigit(c)) {
                    file += c - '0';
                } else {
                    if (file >= 0 && file < 8) {
                        squares[7 - r][file] = Piece.fromFenSymbol(String.valueOf(c));
                    }
                    file++;
                }
            }
        }
        return squares;
    }

    /**
     * Everything needed to rebuild a game exactly, undo/redo cursor included: the start position,
     * every move of the known line in UCI notation ({@link #toFullUciMoveList()}, so moves taken
     * back stay redoable) and how many of them are played. Plain values, so an app can keep it
     * across a restart of its screen, see {@link #restore}.
     */
    public record Snapshot(
            String startFen,
            boolean chess960,
            String uciMoves,
            int ply,
            Map<String, String> pgnTags) {

        public Snapshot {
            pgnTags = pgnTags == null ? Map.of() : Map.copyOf(pgnTags);
        }

        /** A snapshot of a game without PGN tags of its own. */
        public Snapshot(String startFen, boolean chess960, String uciMoves, int ply) {
            this(startFen, chess960, uciMoves, ply, Map.of());
        }
    }

    /** The game as {@link Snapshot}, an imported game's PGN tags included. */
    public Snapshot snapshot() {
        return new Snapshot(startFen, isChess960(), toFullUciMoveList(), moveCount(), pgnTags);
    }

    /**
     * Rebuilds the game {@link #snapshot()} described. If the snapshot does not fit together (an
     * illegal move, a ply outside the line), the game is left at the standard starting position and
     * false is returned.
     */
    public boolean restore(Snapshot snapshot) {
        boolean restored;
        try {
            restored = replay(snapshot);
        } catch (RuntimeException e) {
            // chesslib throws rather than returning false for text that is no move at all.
            restored = false;
        }
        if (!restored) {
            reset();
        }
        return restored;
    }

    private boolean replay(Snapshot snapshot) {
        loadFen(snapshot.startFen(), snapshot.chess960());
        setPgnTags(snapshot.pgnTags());
        String moves = snapshot.uciMoves().trim();
        if (!moves.isEmpty()) {
            for (String uci : moves.split("\\s+")) {
                if (!applyUciMove(uci)) {
                    return false;
                }
            }
        }
        return snapshot.ply() >= 0 && jumpToPly(snapshot.ply()) == snapshot.ply();
    }

    /**
     * The game at the end of its known line: this game if no move was taken back, otherwise a copy
     * with the moves still to be redone played.
     */
    ChessGame lineEnd() {
        if (!canRedo()) {
            return this;
        }
        ChessGame end = new ChessGame();
        Snapshot line =
                new Snapshot(startFen, isChess960(), toFullUciMoveList(), totalPlyCount(), pgnTags);
        return end.restore(line) ? end : this;
    }

    public int moveCount() {
        return moveHistory.size();
    }

    /**
     * Total plies in the currently known line: played ({@link #moveCount()}) plus still-redoable.
     * Unlike {@link #moveCount()}, this doesn't shrink when {@link #undoLastMove()} is called - see
     * {@link #toFullSan()}.
     */
    public int totalPlyCount() {
        return moveHistory.size() + redoHistory.size();
    }

    /**
     * Every move in the currently known line, played plus still-redoable, in chronological order -
     * independent of the undo/redo cursor position. {@code redoHistory} itself is LIFO (most
     * recently undone move last), so it's walked back-to-front to restore chronological order.
     */
    private List<Move> fullMoveList() {
        List<Move> all = new ArrayList<>(moveHistory);
        for (int i = redoHistory.size() - 1; i >= 0; i--) {
            all.add(redoHistory.get(i));
        }
        return all;
    }

    /** Current position as a FEN string (full 6-field form). */
    public String toFen() {
        return board.getFen();
    }

    /** Move history in Short Algebraic Notation with move numbers, e.g. "1. e4 e5 2. Nf3". */
    public String toSan() {
        return sanOf(moveHistory);
    }

    /**
     * Like {@link #toSan()}, but includes still-redoable future moves too (see {@link
     * #fullMoveList()}) - for a move-list UI that lets the user navigate the whole known line
     * (including plies that {@link #undoLastMove()} stepped back past) without moves disappearing
     * as soon as they step back once.
     */
    public String toFullSan() {
        return sanOf(fullMoveList());
    }

    /**
     * Numbered movetext with the numbering counted from {@link #startPly()}: a game Black opens
     * reads "1... c6 2. Nf3 d6", not chesslib's "1. c6 Nf3 2. d6" (its numbering assumes White
     * moved first). Tokens are separated by single spaces; a move number is {@code N.} before a
     * White move and {@code N...} before a Black move that follows no White move (only ever the
     * first token).
     */
    private String sanOf(List<Move> moves) {
        if (moves.isEmpty()) {
            return "";
        }
        MoveList moveList = new MoveList(startFen);
        moveList.addAll(moves);
        String[] sans;
        try {
            sans = moveList.toSanArray();
        } catch (MoveConversionException e) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int ply = startPly();
        for (String san : sans) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            if (ply % 2 == 0) {
                sb.append(ply / 2 + 1).append(". ");
            } else if (ply == startPly()) {
                sb.append(ply / 2 + 1).append("... ");
            }
            sb.append(san);
            ply++;
        }
        return sb.toString();
    }

    /** Regex for a move-number token of {@link #toSan()} ("12." or "12..."). */
    public static final String MOVE_NUMBER_TOKEN = "\\d+\\.(\\.\\.)?";

    /**
     * Full PGN text (Seven Tag Roster header + movetext) for the game up to the position on the
     * board, with {@code SetUp} and {@code FEN} tags when the game did not start from the initial
     * position (a position taken over from the board) - {@link #loadPgn} reads them back. {@code
     * whiteName}/{@code blackName} are supplied by the caller, since this class has no notion of
     * game mode or opponent strength; an imported game's own tags take precedence (see {@link
     * #pgnTags()}). For the whole known line, wherever the board stands, see {@link #toFullPgn}.
     */
    public String toPgn(String whiteName, String blackName) {
        return pgnOf(moveHistory, null, whiteName, blackName, null, null, null);
    }

    /**
     * The whole known game as PGN: every move of the line, those still to be redone after Undo or a
     * click on an earlier move included, and the result of its last position - what an export
     * should contain wherever the board stands. Event {@link #DEFAULT_EVENT}, today's date, unless
     * the game was imported with its own tags.
     */
    public String toFullPgn(String whiteName, String blackName) {
        return toFullPgn(null, whiteName, blackName, null);
    }

    /**
     * {@link #toFullPgn(String, String)} with the Event and Date tags given: {@code event} null for
     * {@link #DEFAULT_EVENT}, {@code date} null for today. An imported game's own tags take
     * precedence over all four values (see {@link #pgnTags()}).
     */
    public String toFullPgn(String event, String whiteName, String blackName, LocalDate date) {
        return pgnOf(fullMoveList(), event, whiteName, blackName, date, null, null);
    }

    /**
     * {@link #toFullPgn(String, String)} of a game played with a clock: its {@code TimeControl}
     * tag, and - when a side ran out of time before the moves decided the game - {@code
     * forfeitResult} as its result, with {@code [Termination "time forfeit"]}. {@code
     * forfeitResult} is null while no side is out of time.
     */
    public String toFullPgn(
            String whiteName, String blackName, TimeControl control, String forfeitResult) {
        return pgnOf(fullMoveList(), null, whiteName, blackName, null, control, forfeitResult);
    }

    /**
     * The Seven Tag Roster values of the PGN game this one was imported from (Event, Site, Date,
     * Round, White, Black, Result, where given and known), which {@link #toPgn} and {@link
     * #toFullPgn} write instead of their defaults. The Result is written only while the line is
     * still the imported one, and only where the final position does not decide it itself. Empty
     * for a game that was not imported; {@link #loadFen} and {@link #reset} clear it, a {@link
     * Snapshot} carries it.
     */
    public Map<String, String> pgnTags() {
        return pgnTags;
    }

    /** Replaces {@link #pgnTags()}, e.g. with those of a game imported into another instance. */
    public void setPgnTags(Map<String, String> tags) {
        Map<String, String> kept = new LinkedHashMap<>();
        if (tags != null) {
            for (String name : KEPT_TAGS) {
                String value = tags.get(name);
                if (value != null && !value.isBlank() && !value.trim().equals("?")) {
                    kept.put(name, value.trim());
                }
            }
            String line = tags.get(IMPORTED_LINE);
            if (line != null) {
                kept.put(IMPORTED_LINE, line);
            }
        }
        pgnTags = kept.isEmpty() ? Map.of() : java.util.Collections.unmodifiableMap(kept);
    }

    /** Key in {@link #pgnTags()}: the UCI line the game was imported with, for the Result. */
    private static final String IMPORTED_LINE = "MoveAPieceImportedLine";

    private String pgnOf(
            List<Move> moves,
            String event,
            String whiteName,
            String blackName,
            LocalDate date,
            TimeControl control,
            String forfeitResult) {
        String day =
                (date != null ? date : LocalDate.now(ZoneId.systemDefault()))
                        .format(DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.ROOT));
        String result = resultAfter(moves);
        if ("*".equals(result)
                && pgnTags.containsKey("Result")
                && uciOf(moves).equals(pgnTags.get(IMPORTED_LINE))) {
            result = pgnTags.get("Result");
        }
        boolean forfeit = forfeitResult != null && "*".equals(result);
        if (forfeit) {
            result = forfeitResult;
        }
        StringBuilder sb = new StringBuilder();
        appendTag(
                sb, "Event", pgnTags.getOrDefault("Event", event != null ? event : DEFAULT_EVENT));
        appendTag(sb, "Site", pgnTags.getOrDefault("Site", "?"));
        // An imported game without a date keeps it unknown rather than taking the export's day.
        appendTag(
                sb,
                "Date",
                pgnTags.getOrDefault(
                        "Date", pgnTags.containsKey(IMPORTED_LINE) ? "????.??.??" : day));
        appendTag(sb, "Round", pgnTags.getOrDefault("Round", "?"));
        appendTag(sb, "White", pgnTags.getOrDefault("White", whiteName));
        appendTag(sb, "Black", pgnTags.getOrDefault("Black", blackName));
        appendTag(sb, "Result", result);
        if (control != null) {
            appendTag(sb, "TimeControl", control.pgnTag());
        }
        if (forfeit) {
            appendTag(sb, "Termination", "time forfeit");
        }
        if (isChess960()) {
            sb.append("[Variant \"Chess960\"]\n");
        }
        if (!START_FEN.equals(startFen)) {
            sb.append("[SetUp \"1\"]\n");
            appendTag(sb, "FEN", startFen);
        }
        sb.append('\n');
        String movetext = sanOf(moves);
        sb.append(movetext.isEmpty() ? result : movetext + " " + result);
        sb.append('\n');
        return sb.toString();
    }

    private static void appendTag(StringBuilder sb, String name, String value) {
        String escaped = value == null ? "?" : value.replace("\\", "\\\\").replace("\"", "\\\"");
        sb.append('[').append(name).append(" \"").append(escaped).append("\"]\n");
    }

    /** The PGN result of the position {@code moves} lead to from the start position. */
    private String resultAfter(List<Move> moves) {
        Board end;
        if (moves.size() == moveHistory.size()) {
            end = board;
        } else {
            end = new Board();
            end.loadFromFen(startFen, isChess960());
            for (Move move : moves) {
                end.doMove(move);
            }
        }
        if (end.isMated()) {
            return end.getSideToMove() == Side.BLACK ? "1-0" : "0-1";
        }
        return drawReason(end) != null ? "1/2-1/2" : "*";
    }

    /**
     * Replaces the current game with the first game found in {@code pgnText}. Read leniently, as
     * valid PGN may be written and as other programs write it: text and '%' escape lines before the
     * first tag, no result token at the end, castling written with zeros, long algebraic notation
     * ("e2-e4", "Ng1f3"), "e8Q" and "exd6 e.p.", annotations, comments after a semicolon, Windows
     * or classic Mac line ends; a game without moves (only a position, or only tags) loads too.
     * Only the main line is read ({@link PgnMovetext}), in one pass that no nesting or stray
     * bracket can hold up. Only the first game's own text is parsed - where it ends, see {@link
     * PgnGames#splitGames} - so a broken game after it does not matter. The game's tags are kept
     * for its export ({@link #pgnTags()}); a missing or invalid Result tag is taken from the
     * movetext's result token.
     *
     * <p>A comment or variation left open ends the reading: the moves before it load, and {@link
     * #pgnReadInPart()} says so.
     *
     * <p>On any failure (no game found, text without any tag that yields no move, a start position
     * that cannot be played from (see {@link #isPlayable}), or a move that is not legal or cannot
     * be read) this is left at the start position, as if {@link #reset()} had been called, and
     * {@code false} is returned - never a half-imported game.
     */
    public boolean loadPgn(String pgnText) {
        String gameText = PgnText.normalizeLineEnds(PgnGames.splitGames(pgnText).get(0));
        Map<String, String> tags = new LinkedHashMap<>();
        String movetext = headerAndMovetext(gameText, tags);
        PgnMovetext.Read read = PgnMovetext.read(movetext);
        // A game without moves is fine as a position (or an empty game) with its tags; text
        // without any tag that yields no move is no PGN at all.
        if (read.moves().isEmpty() && tags.isEmpty()) {
            reset();
            return false;
        }
        String fen = null;
        boolean chess960 = false;
        for (Map.Entry<String, String> tag : tags.entrySet()) {
            if ("fen".equalsIgnoreCase(tag.getKey())) {
                fen = tag.getValue();
            } else if ("variant".equalsIgnoreCase(tag.getKey())) {
                chess960 = isChess960Name(tag.getValue());
            }
        }
        if ((fen == null || fen.isBlank()) && chess960) {
            fen = Chess960.startFen(Chess960.STANDARD);
        }
        try {
            if (fen != null && !fen.isBlank()) {
                loadFen(fen.trim(), chess960);
            } else {
                reset();
            }
            for (String token : read.moves()) {
                Move move = moveOfToken(token);
                if (move == null || !play(move)) {
                    reset();
                    return false;
                }
            }
        } catch (RuntimeException e) {
            reset();
            return false;
        }
        String tagResult = tags.get("Result");
        boolean tagIsResult = tagResult != null && PgnMovetext.isResult(tagResult.trim());
        if ((!tagIsResult || "*".equals(tagResult.trim())) && read.result() != null) {
            tags.put("Result", read.result());
        } else if (tagResult != null && !tagIsResult) {
            tags.remove("Result");
        }
        tags.put(IMPORTED_LINE, toFullUciMoveList());
        setPgnTags(tags);
        readInPart = read.partial();
        return true;
    }

    /**
     * Whether the last {@link #loadPgn} read the moves only up to a comment or variation left open.
     */
    private boolean readInPart;

    /**
     * Whether the game was loaded by {@link #loadPgn} from a text whose moves could be read only in
     * part: a comment or variation was left open, and the moves after it are not on the board.
     * False once anything else is loaded.
     */
    public boolean pgnReadInPart() {
        return readInPart;
    }

    /**
     * Puts the tag pairs of a game's header into {@code tags} and returns the movetext after it.
     * Text before the first tag is left out; a game without tags is all movetext.
     */
    static String headerAndMovetext(String gameText, Map<String, String> tags) {
        String[] lines = gameText.split("\n", -1);
        int first = -1;
        for (int i = 0; i < lines.length; i++) {
            if (PgnText.isTagLine(lines[i])) {
                first = i;
                break;
            }
        }
        if (first < 0) {
            return gameText;
        }
        int i = first;
        for (; i < lines.length; i++) {
            Matcher tag = TAG.matcher(lines[i]);
            if (tag.matches()) {
                tags.put(tag.group(1), tag.group(2).replace("\\\"", "\"").replace("\\\\", "\\"));
            } else if (!lines[i].isBlank() && !lines[i].startsWith("%")) {
                break;
            }
        }
        return String.join("\n", Arrays.asList(lines).subList(i, lines.length));
    }

    private static final Pattern TAG = Pattern.compile("^\\s*\\[(\\w+)\\s+\"(.*)\"\\s*]\\s*$");

    private static final Pattern CASTLING = Pattern.compile("[O0o]-[O0o](-[O0o])?");

    private static final Pattern SAN_OR_LONG =
            Pattern.compile("([KQRBNP])?([a-h])?([1-8])?[x:-]?([a-h][1-8])=?\\(?([QRBNqrbn])?\\)?");

    /**
     * The legal move of the position that a movetext token writes: SAN with or without check and
     * annotation marks, "e8Q" or "e8=Q", "exd6 e.p.", long algebraic ("e2-e4", "Ng1xf3", "e2e4"),
     * castling with O or 0. Null if no legal move or more than one fits.
     */
    private Move moveOfToken(String token) {
        String t = token;
        if (t.endsWith("e.p.")) {
            t = t.substring(0, t.length() - 4);
        }
        int end = t.length();
        while (end > 0 && "+#!?".indexOf(t.charAt(end - 1)) >= 0) {
            end--;
        }
        t = t.substring(0, end);
        List<Move> legal = board.legalMoves();
        if (CASTLING.matcher(t).matches()) {
            boolean kingSide = t.length() == 3;
            for (Move m : legal) {
                if (board.getPiece(m.getFrom()).getPieceType() == PieceType.KING
                        && board.getContext().isCastleMove(m)
                        && board.getContext().isKingSideCastle(m) == kingSide) {
                    return m;
                }
            }
            return null;
        }
        Matcher san = SAN_OR_LONG.matcher(t);
        if (!san.matches()) {
            return null;
        }
        PieceType type = pieceTypeOf(san.group(1) == null ? 'P' : san.group(1).charAt(0));
        Square to = Square.valueOf(san.group(4).toUpperCase(Locale.ROOT));
        Piece promotion =
                san.group(5) == null
                        ? Piece.NONE
                        : Piece.make(
                                board.getSideToMove(),
                                pieceTypeOf(Character.toUpperCase(san.group(5).charAt(0))));
        Move found = null;
        for (Move m : legal) {
            Square from = m.getFrom();
            if (m.getTo() != to
                    || board.getPiece(from).getPieceType() != type
                    || m.getPromotion() != promotion
                    || (san.group(2) != null
                            && from.getFile().ordinal() != san.group(2).charAt(0) - 'a')
                    || (san.group(3) != null
                            && from.getRank().ordinal() != san.group(3).charAt(0) - '1')) {
                continue;
            }
            if (found != null) {
                return null; // ambiguous
            }
            found = m;
        }
        return found;
    }

    private static PieceType pieceTypeOf(char letter) {
        return switch (letter) {
            case 'K' -> PieceType.KING;
            case 'Q' -> PieceType.QUEEN;
            case 'R' -> PieceType.ROOK;
            case 'B' -> PieceType.BISHOP;
            case 'N' -> PieceType.KNIGHT;
            default -> PieceType.PAWN;
        };
    }

    private static boolean isChess960Name(String variant) {
        if (variant == null) {
            return false;
        }
        String v = variant.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        return v.equals("chess960") || v.equals("fischerandom") || v.equals("fischerrandom");
    }
}
