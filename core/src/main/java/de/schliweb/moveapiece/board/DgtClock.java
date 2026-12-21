/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import de.schliweb.pegasus.core.chess.PieceColor;
import de.schliweb.pegasus.core.protocol.PegasusFrame;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.logging.Logger;

/**
 * A DGT3000 or DGT XL that hangs on a DGT e-Board by its cable, set to the mode for computers (on
 * the DGT3000 option 25). The board passes the commands on to it and its answers back.
 *
 * <p>The clock takes one command at a time: the next goes out once the last one is acknowledged, or
 * after {@link #ACK_TIMEOUT_MS} without an answer. A command that the clock reports as garbled is
 * sent once more. Times are worked out when they go out, not when they are handed over, so that a
 * wait for the clock does not put them behind.
 *
 * <p>White's time is on the left, unless {@link #setWhiteLeft} says otherwise.
 *
 * <p>The commands, the clock's answers and the DGT XL's segment codes follow PicoChess
 * (github.com/JohanSjoblom/picochess, dgt/board.py and dgt/util.py), see THIRD-PARTY-NOTICES.md.
 *
 * <p>Main thread only, like {@link DgtGameBridge}.
 */
public final class DgtClock implements BoardClock {

    private static final Logger LOG = Logger.getLogger(DgtClock.class.getName());

    /** The board's message carrying the clock's times, or its answer to a command. */
    static final int BWTIME = 0x8D;

    static final long ACK_TIMEOUT_MS = 1500;

    // A command for the clock: the board's "clock message", its length, a start mark, the command,
    // its bytes and an end mark.
    private static final int CLOCK_MESSAGE = 0x2B;
    private static final int START = 0x03;
    private static final int END = 0x00;
    private static final int DISPLAY = 0x01;
    private static final int END_DISPLAY = 0x03;
    private static final int VERSION = 0x09;
    private static final int SET_AND_RUN = 0x0A;
    private static final int ASCII = 0x0C;

    // Which side's time runs, in a set-and-run command.
    private static final int RUN_LEFT = 0x01;
    private static final int RUN_RIGHT = 0x02;
    private static final int RUN_NONE = 0x04;

    /** How a DGT3000 answers a set-and-run, seen through a Chessconnect Adapter. */
    private static final int SET_AND_RUN_TAKEN = 0x40;

    /** The answer that a command is not possible: the clock is not in the mode for computers. */
    private static final int NOT_IN_MODE = 0x90;

    /** The board's update mode for its squares alone, the one the app has always used. */
    static final byte[] UPDATE_BOARD = {0x44};

    /** The update mode for the squares and the clock's messages, as PicoChess uses it. */
    static final byte[] UPDATE_WITH_CLOCK = {0x4B};

    /** How far the question for a clock has come. */
    private enum Search {
        /** Asked in the board's usual update mode. */
        PLAIN,
        /** No answer there: asked once more in the update mode with the clock's messages. */
        WITH_CLOCK_MODE,
        /** Answered, or given up and back in the usual update mode. */
        DONE
    }

    /** Times to set, as they were at {@code at}; worked out anew when they go out. */
    private record Times(long white, long black, PieceColor running, long at) {
        long remaining(PieceColor side, long now) {
            long time = side == PieceColor.WHITE ? white : black;
            return side == running ? Math.max(0, time - (now - at)) : time;
        }
    }

    private final Consumer<byte[]> board;
    private final BoardScheduler scheduler;
    private final LongSupplier clockMs;
    private Runnable onFound;

    /** Commands not yet sent: their bytes, or {@link Times} to be worked out on the way. */
    private final ArrayDeque<Object> queue = new ArrayDeque<>();

    private byte[] waitingFor;
    private boolean resent;
    private BoardScheduler.Task timeout;

    private boolean connected;
    private Search search = Search.DONE;

    /** The search gave up and put the board back into its usual update mode. */
    private boolean fellBack;

    private String name;
    private boolean xl;
    private boolean whiteLeft = true;

    /** The times last handed over, to stop them where they are, see {@link #stop}. */
    private Times last;

    /** A move is shown and stays until the times run again or {@link #endMove}. */
    private boolean moveShown;

    public DgtClock(Consumer<byte[]> board, BoardScheduler scheduler) {
        this(board, scheduler, () -> System.nanoTime() / 1_000_000);
    }

    DgtClock(Consumer<byte[]> board, BoardScheduler scheduler, LongSupplier clockMs) {
        this.board = board;
        this.scheduler = scheduler;
        this.clockMs = clockMs;
    }

    /** Also what makes the clock be looked for: nobody asks for it where it is not used. */
    @Override
    public void setOnFound(Runnable onFound) {
        this.onFound = onFound;
    }

    /** Which side of the clock shows White's time. */
    public void setWhiteLeft(boolean left) {
        whiteLeft = left;
    }

    @Override
    public String name() {
        return name;
    }

    /**
     * The board is connected, in its usual update mode, and has answered: forgets the clock and
     * asks whether one is there. Without an answer the board is switched to the update mode with
     * the clock's messages and asked again; without an answer there either, it goes back to the
     * usual mode, so that a board without a clock is left as it always was.
     */
    public void onConnected() {
        forget();
        connected = true;
        name = null;
        xl = false;
        moveShown = false;
        last = null;
        lookForClock();
    }

    /** The connection is gone: nothing more goes out. */
    public void onDisconnected() {
        forget();
        connected = false;
    }

    /**
     * A new game: a move still shown goes, and a clock not found so far is looked for again, as it
     * may have been switched on or set to the mode for computers since.
     */
    public void onNewGame() {
        endMove();
        if (connected && name == null && search == Search.DONE) {
            lookForClock();
        }
    }

    private void lookForClock() {
        fellBack = false;
        if (onFound == null) {
            search = Search.DONE;
            return;
        }
        search = Search.PLAIN;
        send(command(VERSION));
    }

    private void forget() {
        queue.clear();
        waitingFor = null;
        cancelTimeout();
        search = Search.DONE;
    }

    /** A frame from the board that is not about its squares; true if it was the clock's. */
    public boolean onFrame(PegasusFrame frame) {
        if (frame.type() != BWTIME) {
            return false;
        }
        byte[] data = frame.payload();
        if (data.length < 7) {
            return true;
        }
        if ((data[0] & 0x0F) == 0x0A || (data[3] & 0x0F) == 0x0A) {
            onAnswer(data);
        }
        // Otherwise the times the clock shows: the app's clock is the one that counts.
        return true;
    }

    private void onAnswer(byte[] m) {
        int ack0 = (m[1] & 0x7F) | ((m[3] << 3) & 0x80);
        int ack1 = (m[2] & 0x7F) | ((m[3] << 2) & 0x80);
        int ack2 = (m[4] & 0x7F) | ((m[0] << 3) & 0x80);
        if (ack0 == SET_AND_RUN_TAKEN
                && waitingFor != null
                && (waitingFor[3] & 0xFF) == SET_AND_RUN) {
            // A DGT3000 answers every set-and-run so, and shows the times all the same; sent once
            // more it does not answer at all, and the next command would wait for nothing.
            LOG.fine("clock: set-and-run taken (0x40)");
            next();
            return;
        }
        if (ack0 != 0x10) {
            LOG.warning(String.format("clock: garbled command (0x%02X)", ack0));
            byte[] again = waitingFor;
            if (again != null && !resent) {
                resent = true;
                write(again);
            } else if (again != null) {
                noAnswer();
            }
            return;
        }
        if (ack1 == VERSION) {
            found(ack2);
        } else if (ack1 == NOT_IN_MODE) {
            LOG.info("clock: not in the mode for computers");
            if (waitingFor != null) {
                noAnswer();
            }
            return;
        }
        if (waitingFor != null && ack1 == (waitingFor[3] & 0xFF)) {
            next();
        } else {
            // A button pressed on the clock, or an answer too late: not to the command waiting.
            LOG.fine(String.format("clock: answer 0x%02X not waited for", ack1));
        }
    }

    private void found(int version) {
        search = Search.DONE; // the board stays in the mode the clock answered in
        if (fellBack) {
            // The answer came after the search had given up: its messages are wanted after all.
            fellBack = false;
            board.accept(UPDATE_WITH_CLOCK);
        }
        int main = version >> 4;
        xl = main != 2;
        String found = xl ? "DGT XL" : "DGT3000";
        LOG.info(String.format("clock: %s, version %d.%d", found, main, version & 0x0F));
        if (!found.equals(name)) {
            name = found;
            if (onFound != null) {
                onFound.run();
            }
        }
    }

    @Override
    public void showTimes(long whiteMs, long blackMs, PieceColor running) {
        if (name == null) {
            return;
        }
        last = new Times(whiteMs, blackMs, running, clockMs.getAsLong());
        // Times not yet sent are out of date now, and so are the ends of their messages.
        queue.removeIf(Times.class::isInstance);
        if (!moveShown) {
            queue.removeIf(DgtClock::isEndDisplay);
        }
        queue.add(last);
        if (!moveShown) {
            // Some clocks only show the new times once a message is ended.
            send(command(END_DISPLAY));
        } else if (waitingFor == null) {
            next();
        }
    }

    @Override
    public void stop() {
        if (name == null || last == null || last.running() == null) {
            return;
        }
        long now = clockMs.getAsLong();
        showTimes(
                last.remaining(PieceColor.WHITE, now), last.remaining(PieceColor.BLACK, now), null);
    }

    @Override
    public void showMove(String san, String uci, int moveNumber, PieceColor side) {
        if (name == null) {
            return;
        }
        moveShown = true;
        if (xl) {
            send(xlText(uci));
        } else {
            send(asciiText(moveText(san, moveNumber, side)));
        }
    }

    @Override
    public void endMove() {
        if (name == null || !moveShown) {
            return;
        }
        moveShown = false;
        send(command(END_DISPLAY));
    }

    /** "12.Nf3", "12...Nf3", or the move alone where that is too long for eight places. */
    static String moveText(String san, int moveNumber, PieceColor side) {
        String text = moveNumber + (side == PieceColor.WHITE ? "." : "...") + san;
        if (text.length() > 8) {
            text = moveNumber + (side == PieceColor.WHITE ? "." : "..") + san;
        }
        return text.length() > 8 ? san : text;
    }

    /** Hours, minutes and seconds, a started second counting as there; at most 9:59:59. */
    static int[] hms(long milliseconds) {
        long seconds = Math.max(0, (milliseconds + 999) / 1000);
        seconds = Math.min(seconds, 9 * 3600 + 59 * 60 + 59);
        return new int[] {(int) (seconds / 3600), (int) (seconds / 60 % 60), (int) (seconds % 60)};
    }

    // ------------------------------------------------------------ commands

    static byte[] command(int command, int... data) {
        byte[] bytes = new byte[data.length + 5];
        bytes[0] = (byte) CLOCK_MESSAGE;
        bytes[1] = (byte) (data.length + 3);
        bytes[2] = (byte) START;
        bytes[3] = (byte) command;
        for (int i = 0; i < data.length; i++) {
            bytes[4 + i] = (byte) data[i];
        }
        bytes[bytes.length - 1] = (byte) END;
        return bytes;
    }

    /** Up to eight characters on the DGT3000, no beep. */
    static byte[] asciiText(String text) {
        byte[] chars =
                String.format(Locale.ROOT, "%-8.8s", text).getBytes(StandardCharsets.US_ASCII);
        int[] data = new int[9];
        for (int i = 0; i < 8; i++) {
            data[i] = chars[i];
        }
        data[8] = 0; // no beep
        return command(ASCII, data);
    }

    /** The move's squares on the DGT XL's six places of seven segments: "e2 e4". */
    static byte[] xlText(String uci) {
        String text =
                uci.length() >= 4 ? uci.substring(0, 2) + " " + uci.substring(2, 4) + " " : "";
        text = String.format(Locale.ROOT, "%-6.6s", text);
        int[] s = new int[6];
        for (int i = 0; i < 6; i++) {
            s[i] = segments(text.charAt(i));
        }
        // The places go right to left in each half; no dots, no beep.
        return command(DISPLAY, s[2], s[1], s[0], s[5], s[4], s[3], 0, 0);
    }

    private static int segments(char c) {
        return switch (Character.toLowerCase(c)) {
            case '1' -> 0x06;
            case '2' -> 0x5B;
            case '3' -> 0x4F;
            case '4' -> 0x66;
            case '5' -> 0x6D;
            case '6' -> 0x7D;
            case '7' -> 0x07;
            case '8' -> 0x7F;
            case 'a' -> 0x5F;
            case 'b' -> 0x7C;
            case 'c' -> 0x58;
            case 'd' -> 0x5E;
            case 'e' -> 0x7B;
            case 'f' -> 0x71;
            case 'g' -> 0x3D;
            case 'h' -> 0x74;
            default -> 0x00;
        };
    }

    // ------------------------------------------------------------ one at a time

    private static boolean isEndDisplay(Object command) {
        return command instanceof byte[] bytes && Arrays.equals(bytes, command(END_DISPLAY));
    }

    private void send(byte[] command) {
        if (isEndDisplay(command) && isEndDisplay(queue.peekLast())) {
            return; // one end is enough
        }
        queue.add(command);
        if (waitingFor == null) {
            next();
        }
    }

    /** No answer in time: on to the next command, or the next step of looking for a clock. */
    private void onTimeout() {
        timeout = null;
        noAnswer();
    }

    /** The command waiting got no answer that helps, or none in time. */
    private void noAnswer() {
        cancelTimeout();
        if (search == Search.PLAIN) {
            LOG.info("clock: no answer, asking again with the clock's messages on");
            search = Search.WITH_CLOCK_MODE;
            board.accept(UPDATE_WITH_CLOCK);
            resent = false;
            write(command(VERSION));
            return;
        }
        if (search == Search.WITH_CLOCK_MODE) {
            LOG.info("clock: none found, back to the board's usual update mode");
            search = Search.DONE;
            fellBack = true;
            board.accept(UPDATE_BOARD);
        }
        next();
    }

    private void next() {
        cancelTimeout();
        waitingFor = null;
        Object command = queue.poll();
        if (command != null) {
            resent = false;
            write(command instanceof Times times ? encode(times) : (byte[]) command);
        }
    }

    /** The set-and-run command for {@code times}, as they are now. */
    private byte[] encode(Times times) {
        long now = clockMs.getAsLong();
        long white = times.remaining(PieceColor.WHITE, now);
        long black = times.remaining(PieceColor.BLACK, now);
        long left = whiteLeft ? white : black;
        long right = whiteLeft ? black : white;
        int run = RUN_NONE;
        if (times.running() != null) {
            run = (times.running() == PieceColor.WHITE) == whiteLeft ? RUN_LEFT : RUN_RIGHT;
        }
        int[] l = hms(left);
        int[] r = hms(right);
        return command(SET_AND_RUN, l[0], l[1], l[2], r[0], r[1], r[2], run);
    }

    private void write(byte[] command) {
        cancelTimeout();
        waitingFor = command;
        LOG.fine(() -> "clock: " + Arrays.toString(command));
        board.accept(command);
        timeout = scheduler.postDelayed(this::onTimeout, ACK_TIMEOUT_MS);
    }

    private void cancelTimeout() {
        if (timeout != null) {
            timeout.cancel();
            timeout = null;
        }
    }
}
