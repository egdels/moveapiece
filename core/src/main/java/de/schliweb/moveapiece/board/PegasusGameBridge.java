/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.board;

import de.schliweb.pegasus.core.chess.ChessPosition;
import de.schliweb.pegasus.core.chess.Move;
import de.schliweb.pegasus.core.chess.OccupancyProjection;
import de.schliweb.pegasus.core.chess.Piece;
import de.schliweb.pegasus.core.chess.PieceColor;
import de.schliweb.pegasus.core.chess.PieceType;
import de.schliweb.pegasus.core.movedetect.BoardMismatch;
import de.schliweb.pegasus.core.movedetect.BoardSyncGuide;
import de.schliweb.pegasus.core.movedetect.MoveDetectionResult;
import de.schliweb.pegasus.core.movedetect.MoveDetectionState;
import de.schliweb.pegasus.core.movedetect.MoveDetector;
import de.schliweb.pegasus.core.protocol.BatteryStatus;
import de.schliweb.pegasus.core.protocol.BoardState;
import de.schliweb.pegasus.core.protocol.PegasusCommands;
import de.schliweb.pegasus.core.protocol.PegasusFrame;
import de.schliweb.pegasus.core.protocol.PegasusFrameParser;
import de.schliweb.pegasus.core.protocol.PegasusLedController;
import de.schliweb.pegasus.core.protocol.PegasusMessageType;
import de.schliweb.pegasus.core.record.SessionRecorder;
import de.schliweb.pegasus.core.transport.ConnectionState;
import de.schliweb.pegasus.core.transport.PegasusTransport;
import de.schliweb.pegasus.core.transport.ScanListener;
import de.schliweb.pegasus.core.transport.TransportError;
import de.schliweb.pegasus.core.transport.TransportListener;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Bridges a physical DGT Pegasus board (via {@link PegasusTransport}) to MoveAPiece's own game
 * state. Ports the hardware-verified connect/init/move- detection/LED-guidance sequencing from the
 * sibling "pegasus" project's {@code TransportViewModel}
 * (external/pegasus/app/.../ui/TransportViewModel.java), minus its Lichess- and
 * developer-UI-specific parts.
 *
 * <p>Keeps its own, independent {@link ChessPosition} in sync with MoveAPiece's chesslib-based
 * {@code ChessGame} purely by replaying the same UCI move strings; {@link MoveDetector}
 * hard-references pegasus' own chess classes with no interface seam, so no attempt is made to unify
 * the two.
 *
 * <p>Shared by Android and desktop. Runs entirely on the main thread of the given {@link
 * BoardScheduler}; all transport callbacks are marshalled onto it, matching the reference
 * implementation.
 */
public class PegasusGameBridge {

    private static final Logger LOG = Logger.getLogger(PegasusGameBridge.class.getName());

    /** Physical-board events relevant to MoveAPiece's game flow. */
    public interface Listener {
        void onConnectionStateChanged(ConnectionState state);

        void onPhysicalMoveConfirmed(String uci);

        /** True while the physical board disagrees with the logical position. */
        void onBoardMismatch(boolean mismatched);

        /**
         * A physical pawn reached the back rank; the board can never tell which piece was intended
         * (occupancy-only), so the UI must ask and report back via {@link #selectPromotion}.
         */
        void onPromotionRequired();

        /**
         * Physical occupancy matches several legal moves that aren't a pure promotion choice
         * (structurally near-unreachable in practice, since distinct origins almost always yield
         * distinct occupancy diffs, but handled defensively rather than silently stalling).
         * Candidates are given as UCI strings; resolve via {@link #selectCandidate}.
         */
        void onAmbiguousMove(List<String> candidateUcis);

        void onEngineMoveGuidanceComplete();

        /**
         * While a {@link #guideEngineMove} is in progress, the board has (or no longer has) pieces
         * standing or missing on squares other than the guided move's own - the same thing a
         * BOARD_MISMATCH means outside a guide, which {@link #onBoardMismatch} cannot report then
         * because physical events are routed to the guide. Fired on every guide indication while
         * deviating and once when the deviation clears; see {@link #isBoardMismatched()} and {@link
         * #mismatchSquares()} for the current state.
         */
        default void onGuideDeviation(boolean deviating) {}

        void onTransportError(TransportError error, String detail);

        /**
         * The board has sat for a while in a state the player probably needs a hint about (see
         * {@link #pendingCaptureSquare()} and {@link #liftedPieceSquare()}), or such a state just
         * ended. The host re-reads both either way and shows or clears its hint.
         */
        default void onBoardHint() {}

        /**
         * Reported once per connect (from the init sequence's battery request), and again on any
         * later transition into a worse {@link BatteryLevel}. Real Pegasus hardware also pushes a
         * fresh reading spontaneously whenever the percentage changes by 1% (CONFIRMED_ON_HARDWARE
         * 2026-09-11) - those routine drift updates are intentionally not forwarded here (would
         * mean a UI notification every few minutes for the whole session); see {@code
         * batteryReportPending} in the implementation for the exact gating. {@link
         * BatteryLevel#LOW} mirrors {@link BatteryStatus#isLow()} (seen at 10 % on real hardware,
         * 2026-10-07), {@link BatteryLevel#CRITICAL} mirrors {@link
         * BatteryStatus#isCriticallyLow()}: per DGT's protocol document, the board shuts itself
         * down within about 3 minutes once that is true.
         */
        void onBatteryStatus(int percent, BatteryLevel level);
    }

    private static final long INIT_COMMAND_SPACING_MS = 1500;

    /**
     * Keepalive poll interval: on real hardware the board drops the connection (GATT status 8,
     * connection timeout) after roughly a minute of silence. The official DGT app polls 'E' (0x45)
     * once per second the whole session; 2s is the interval the pegasus project verified as
     * sufficient on hardware (see external/pegasus docs/PEGASUS_PROTOCOL.md).
     */
    private static final long KEEPALIVE_POLL_INTERVAL_MS = 2000;

    private static final byte[] KEEPALIVE_POLL_COMMAND = {0x45};

    /**
     * Re-send interval for the check indicator while the board is otherwise idle (no physical
     * events to hang a {@link PegasusLedController#resend()} off, unlike e.g. capture guidance -
     * see {@link #updateCheckIndicator()}). Purely a display refresh, not a factor in any
     * move-confirmation decision - unlike the settle window above, this one is fine to be
     * timer-driven. Comfortably under the ~1-2s fade observed on real hardware for the pulse speed
     * specifically (CONFIRMED_ON_HARDWARE 2026-08-28; steady non-pulse patterns were separately
     * observed to hold for minutes unattended). Only this pattern is refreshed on a timer: the
     * default speed 0x02 alternate-blinks the listed squares, and re-sending such a pattern
     * restarts the alternation at its first square - a periodic refresh of a two-square move
     * indication left only one of the squares ever visible (observed on hardware 2026-09-25).
     */
    private static final long CHECK_INDICATOR_REFRESH_MS = 900;

    /**
     * How long a guided capture may sit "unproven" - the physical board already matches the guide's
     * target occupancy, but the destination square was never observed going empty - with no further
     * physical events before the guide is completed anyway. Swapping the captured piece for the
     * attacker on the destination can be quicker than the board's scan, so the square is never
     * reported empty in between; without this window the guide would then wait forever for a proof
     * that can no longer arrive, silently blocking every subsequent move (observed on hardware
     * 2026-09-25, LEDs showing only the destination). Completing early is safe here, unlike for a
     * detected move: a guided move is forced, and whatever physical steps are still outstanding at
     * that point (removing the captured piece, setting the attacker down) are all lift/replace
     * events on the destination that the detector resolves as POSITION_RESTORED.
     */
    private static final long GUIDED_CAPTURE_SETTLE_MS = 1000;

    private final PegasusTransport transport;
    private final BoardScheduler scheduler;
    private final PegasusFrameParser frameParser = new PegasusFrameParser();
    private final PegasusLedController ledController;
    private BoardScheduler.Task keepaliveTask;

    /**
     * Every not-yet-run step of {@link #sendOfficialInitSequence}, so the burst can be cancelled as
     * a whole ({@link #cancelInitSequence}) when the link drops or is closed before it is over.
     */
    private final List<BoardScheduler.Task> initSequenceTasks = new ArrayList<>();

    private BoardScheduler.Task checkIndicatorTask;
    private BoardScheduler.Task guidedCaptureSettleTask;
    private BoardScheduler.Task guideLedReassertTask;
    private BoardScheduler.Task boardHintTask;
    private final MoveDetector moveDetector = new MoveDetector(ChessPosition.starting(), null);

    private final BoardSyncGuide syncGuide =
            new BoardSyncGuide(
                    new BoardSyncGuide.Listener() {
                        @Override
                        public void onIndicate(List<Integer> squares) {
                            LOG.info(
                                    "guide: board differs from target of "
                                            + guideMoveUci
                                            + " on "
                                            + squareNames(squares));
                            ledController.showSquares(
                                    shouldRevealGuideLeds(squares)
                                            ? squares
                                            : Collections.emptyList());
                            notifyGuideDeviation();
                        }

                        @Override
                        public void onTargetReached() {
                            onGuideTargetReached();
                        }
                    });

    private BoardState physicalBoard;

    /**
     * Whether the first battery reading of the current connection is still unreported to {@link
     * Listener#onBatteryStatus} - true right after (re)connect. Real Pegasus hardware pushes a
     * fresh battery status spontaneously every time the percentage changes by 1%
     * (CONFIRMED_ON_HARDWARE 2026-09-11, minutes apart, no re-request needed), not just once per
     * connect as originally assumed; reporting every one of those to the UI would mean a toast
     * every few minutes for the whole session, so only the first reading and later transitions into
     * a worse {@link BatteryLevel} are forwarded - see {@link #lastBatteryLevel}.
     */
    private boolean batteryReportPending;

    /** Worst {@link BatteryLevel} reported this connection; see {@link #batteryReportPending}. */
    private BatteryLevel lastBatteryLevel = BatteryLevel.OK;

    /**
     * Whether the currently active guide (if any) is allowed to light LEDs for the plain expected
     * move itself - {@code false} for the opening trainer's "quiz" mode, where the guide still
     * silently validates the trainee's move (only completes on the exact expected occupancy) but
     * must not reveal which squares it's waiting for. Always {@code true} for guiding the
     * book/engine side's own move, which isn't a memory test. See {@link #shouldRevealGuideLeds}
     * for what "quiz mode" still shows.
     */
    private boolean guideShowLed = true;

    /** Origin of the currently guided move, for {@link #shouldRevealGuideLeds}. */
    private int guideExpectedFrom = -1;

    /**
     * Every square whose occupancy the guided move itself changes - origin and destination plus,
     * for castling, the rook's two squares and, for en passant, the captured pawn's square. The
     * board is expected to differ from the target on these until the move is played, so they are
     * never a "deviation" ({@link #guideDeviationSquares}) and never revealed in quiz mode ({@link
     * #shouldRevealGuideLeds}). Empty while no guide is active.
     */
    private java.util.Set<Integer> guideMoveSquares = Collections.emptySet();

    private String guideMoveUci;
    private ChessPosition guideTargetPosition;

    /**
     * Destination square of the move currently being guided via {@link #guideEngineMove}, if that
     * move is a capture; {@code null} otherwise. See {@link #isGuidedCaptureUnproven()}.
     */
    private Integer guideCaptureSquare;

    private boolean guideDeviating;

    private volatile Listener listener;

    /**
     * Squares directly observed going empty (FIELD_UPDATE code 0) since the board was last in a
     * settled state. Executing a capture by hand normally means lifting the attacker, then
     * explicitly removing the captured piece (its square goes empty too, if only briefly) before
     * setting the attacker down - unlike merely lifting a piece and not yet deciding where it goes,
     * which never touches the destination square at all. Seeing the destination itself go empty is
     * therefore positive proof of a deliberate capture; see the IN_PROGRESS branch of {@link
     * #dispatchDetectionResult}.
     */
    private final java.util.Set<Integer> squaresSeenEmpty = new java.util.HashSet<>();

    /**
     * Raw BLE traffic recorder for hardware-verification sessions; {@code null} when not recording.
     */
    private SessionRecorder sessionRecorder;

    public PegasusGameBridge(
            PegasusTransport transport, BoardScheduler scheduler, Listener listener) {
        this.transport = transport;
        this.scheduler = scheduler;
        this.listener = listener;
        this.ledController =
                new PegasusLedController(
                        command -> {
                            if (transport.getConnectionState() == ConnectionState.CONNECTED) {
                                transport.write(command);
                            }
                        });
        transport.setListener(
                new TransportListener() {
                    @Override
                    public void onConnectionStateChanged(ConnectionState state) {
                        scheduler.post(
                                () -> {
                                    // Whatever is left of an earlier burst must not run against
                                    // a dropped link (write errors) or interleave with the burst
                                    // for a new one (denser than the 1.5 s spacing the board
                                    // tolerates).
                                    cancelInitSequence();
                                    if (state == ConnectionState.CONNECTED) {
                                        // Reconnect-safe: drop transient parse/move state and
                                        // re-sync via the board dump in the init sequence,
                                        // but keep the current logical position (an ongoing
                                        // game must survive a reconnect).
                                        frameParser.reset();
                                        physicalBoard = null;
                                        abortGuide();
                                        ledController.resetTracking();
                                        squaresSeenEmpty.clear();
                                        moveDetector.reset(moveDetector.position(), null);
                                        batteryReportPending = true;
                                        lastBatteryLevel = BatteryLevel.OK;
                                        cancel(keepaliveTask);
                                        sendOfficialInitSequence();
                                    }
                                    Listener l = listener();
                                    if (l != null) {
                                        l.onConnectionStateChanged(state);
                                    }
                                });
                    }

                    @Override
                    public void onDataReceived(String characteristicUuid, byte[] data) {
                        byte[] copy = data.clone();
                        recordIfActive(SessionRecorder.Direction.RX, characteristicUuid, copy);
                        scheduler.post(() -> onProtocolData(copy));
                    }

                    @Override
                    public void onDataSent(String characteristicUuid, byte[] data) {
                        // No UI action needed; MoveAPiece does not display raw TX traffic.
                        recordIfActive(SessionRecorder.Direction.TX, characteristicUuid, data);
                    }

                    @Override
                    public void onError(TransportError error, String detail) {
                        scheduler.post(
                                () -> {
                                    Listener l = listener();
                                    if (l != null) {
                                        l.onTransportError(error, detail);
                                    }
                                });
                    }
                });
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    private Listener listener() {
        return listener;
    }

    public void startScan(ScanListener scanListener, long timeoutMs) {
        transport.startScan(scanListener, timeoutMs);
    }

    public void stopScan() {
        transport.stopScan();
    }

    public void connect(String deviceAddress) {
        transport.connect(deviceAddress);
    }

    public void disconnect() {
        cancelInitSequence();
        transport.disconnect();
    }

    public void shutdown() {
        scheduler.shutdown();
        transport.disconnect();
        stopRecording();
    }

    /**
     * Starts recording raw BLE traffic (RX/TX, both GATT callback threads — {@link
     * SessionRecorder#record} is synchronized) as NDJSON to {@code file} for hardware-verification
     * sessions. Replaces any recording already in progress.
     */
    public void startRecording(File file) throws IOException {
        stopRecording();
        sessionRecorder =
                new SessionRecorder(Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8));
    }

    /** Stops and flushes the current recording, if any. Safe to call repeatedly. */
    public void stopRecording() {
        SessionRecorder recorder = sessionRecorder;
        sessionRecorder = null;
        if (recorder != null) {
            try {
                recorder.close();
            } catch (IOException e) {
                LOG.log(Level.WARNING, "stopRecording: close failed", e);
            }
        }
    }

    private void recordIfActive(
            SessionRecorder.Direction dir, String characteristicUuid, byte[] data) {
        SessionRecorder recorder = sessionRecorder;
        if (recorder == null) {
            return;
        }
        try {
            recorder.record(dir, characteristicUuid, data);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "recording: write failed, stopping", e);
            stopRecording();
        }
    }

    public ConnectionState getConnectionState() {
        return transport.getConnectionState();
    }

    /**
     * Replays the exact init sequence captured from the official DGT app on real hardware
     * (docs/PEGASUS_PROTOCOL.md in external/pegasus): reset, dev key, three unlabeled bytes,
     * board-state request, and update mode — spaced 1.5s apart. Denser spacing made the board stop
     * responding to the whole burst on real hardware.
     *
     * <p>The dev-key-state query (0x5A, added after the manufacturer shared their protocol document
     * — DGT Chessboard Communication Protocol v1.2.1) is not part of that captured burst; it is a
     * read-only status request, so inserting it does not change what the official app itself writes
     * to the board. Its response is handled in {@link #onProtocolData}.
     *
     * <p>The second board-state request at the end is not part of the captured burst either. The
     * board only reports changes by itself once update mode is on, three seconds after the first
     * request was answered: a piece lifted in between was never reported, the bridge kept taking
     * its square for occupied, and a move begun there could not complete (seen on hardware
     * 2026-10-06, a move played right after a reconnect). Asking again once update mode is on
     * closes that gap.
     */
    private void sendOfficialInitSequence() {
        byte[][] seq = {
            PegasusCommands.encodeReset(),
            PegasusCommands.encodeDevKey(),
            PegasusCommands.encodeDevKeyStateRequest(),
            {0x55},
            {0x47},
            PegasusCommands.encodeBoardStateRequest(),
            {0x4C},
            PegasusCommands.encodeUpdateMode(),
            PegasusCommands.encodeBoardStateRequest(),
        };
        for (int i = 0; i < seq.length; i++) {
            byte[] cmd = seq[i];
            postInitStep(
                    () -> {
                        if (transport.getConnectionState() == ConnectionState.CONNECTED) {
                            transport.write(cmd);
                        }
                    },
                    INIT_COMMAND_SPACING_MS * i);
        }
        // The first board dump (answer to the board-state request above) arrives
        // while the burst is still going, and a mismatch found in it lights LEDs
        // right away - i.e. in between the remaining init commands. Observed on
        // hardware 2026-09-25: that pattern was logged as sent but never showed
        // on the board (init still in progress, or wiped by the update-mode
        // command). Re-assert whatever is currently lit once the burst is over;
        // a no-op when nothing is (or no longer) lit.
        postInitStep(this::reassertLedsAfterInit, INIT_COMMAND_SPACING_MS * seq.length);
        scheduleKeepalive(INIT_COMMAND_SPACING_MS * seq.length);
    }

    /** Schedules one step of the init burst, remembered in {@link #initSequenceTasks}. */
    private void postInitStep(Runnable step, long delayMs) {
        initSequenceTasks.add(scheduler.postDelayed(step, delayMs));
    }

    /** Drops every not-yet-run step of the init burst; a no-op when none is pending. */
    private void cancelInitSequence() {
        for (BoardScheduler.Task task : initSequenceTasks) {
            task.cancel();
        }
        initSequenceTasks.clear();
    }

    private void scheduleKeepalive(long delayMs) {
        cancel(keepaliveTask);
        keepaliveTask = scheduler.postDelayed(this::sendKeepalivePoll, delayMs);
    }

    private static void cancel(BoardScheduler.Task task) {
        if (task != null) {
            task.cancel();
        }
    }

    /**
     * Self-rescheduling keepalive: stops on its own once the connection is no longer CONNECTED
     * (e.g. after disconnect()/shutdown()), matching the reference implementation's design — no
     * explicit cancellation needed beyond what shutdown() already does.
     */
    private void reassertLedsAfterInit() {
        LOG.info(
                "init sequence done - re-asserting LEDs (anything lit: "
                        + ledController.isAnyLit()
                        + ")");
        ledController.resend();
    }

    private void sendKeepalivePoll() {
        if (transport.getConnectionState() != ConnectionState.CONNECTED) {
            LOG.fine("keepalive: skipped, state=" + transport.getConnectionState());
            return;
        }
        LOG.fine("keepalive: writing 0x45");
        transport.write(KEEPALIVE_POLL_COMMAND);
        scheduleKeepalive(KEEPALIVE_POLL_INTERVAL_MS);
    }

    private void onProtocolData(byte[] data) {
        for (PegasusFrame frame : frameParser.feed(data)) {
            switch (frame.type()) {
                case PegasusMessageType.BOARD_DUMP:
                    physicalBoard = BoardState.fromBoardDumpPayload(frame.payload());
                    LOG.info("board dump: " + OccupancyProjection.normalize(physicalBoard));
                    feedDetector();
                    break;
                case PegasusMessageType.FIELD_UPDATE:
                    byte[] payload = frame.payload();
                    if (payload.length == 2 && physicalBoard != null) {
                        int square = payload[0] & 0xFF;
                        int code = payload[1] & 0xFF;
                        if (square < BoardState.SQUARE_COUNT) {
                            if (code == 0) {
                                squaresSeenEmpty.add(square);
                            }
                            physicalBoard = physicalBoard.withSquare(square, code);
                            feedDetector();
                        }
                    }
                    break;
                case PegasusMessageType.BATTERY_STATUS:
                    if (frame.payloadLength() == BatteryStatus.PAYLOAD_LENGTH) {
                        BatteryStatus status = BatteryStatus.fromPayload(frame.payload());
                        LOG.info("battery: " + status);
                        // Every 1%-change push is logged above for diagnostics, but only the
                        // first reading of the connection and a fresh transition into a worse
                        // level reach the UI - see batteryReportPending's javadoc.
                        BatteryLevel level = levelOf(status);
                        boolean shouldNotify =
                                batteryReportPending || level.worseThan(lastBatteryLevel);
                        batteryReportPending = false;
                        if (level.worseThan(lastBatteryLevel)) {
                            lastBatteryLevel = level;
                        }
                        if (shouldNotify) {
                            Listener l = listener();
                            if (l != null) {
                                l.onBatteryStatus(status.percent(), level);
                            }
                        }
                    }
                    break;
                case PegasusMessageType.DEVKEY_STATE:
                    onDevKeyStateFrame(frame);
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * Handles the response to {@link PegasusCommands#encodeDevKeyStateRequest()}: without a
     * developer key accepted by the board, all subsequent board dumps/field updates are withheld
     * (see {@link PegasusCommands#encodeDevKey()}), which otherwise looks like a silently stuck
     * connection rather than a rejected key.
     */
    private void onDevKeyStateFrame(PegasusFrame frame) {
        byte[] payload = frame.payload();
        if (payload.length != 1) {
            return;
        }
        boolean accepted = payload[0] == 1;
        LOG.info("dev key state: " + (accepted ? "accepted" : "rejected"));
        if (!accepted) {
            Listener l = listener();
            if (l != null) {
                l.onTransportError(TransportError.DEVKEY_REJECTED, null);
            }
        }
    }

    private void feedDetector() {
        if (syncGuide.isActive()) {
            // Opponent-move guidance: route physical states to the guide;
            // the detector is resynchronized once the target is reached.
            cancel(guidedCaptureSettleTask);
            if (isGuidedCaptureUnproven()) {
                // Same ambiguity MoveDetector guards against for detected
                // moves (see squaresSeenEmpty above): a capture's
                // destination square stays continuously occupied throughout
                // - lifting the attacker off its origin already matches the
                // guide's target occupancy, before the captured piece has
                // actually been removed and the attacker placed down.
                // BoardSyncGuide is occupancy-only and cannot tell the
                // difference itself, so keep indicating the destination
                // instead of forwarding this state and letting it declare
                // the target reached prematurely.
                LOG.info(
                        "guide: board matches target of "
                                + guideMoveUci
                                + ", but capture square "
                                + BoardState.squareName(guideCaptureSquare)
                                + " was never seen empty - settling in "
                                + GUIDED_CAPTURE_SETTLE_MS
                                + " ms unless the board changes");
                List<Integer> captureSquareOnly = Collections.singletonList(guideCaptureSquare);
                ledController.showSquares(
                        shouldRevealGuideLeds(captureSquareOnly)
                                ? captureSquareOnly
                                : Collections.emptyList());
                cancel(guidedCaptureSettleTask);
                guidedCaptureSettleTask =
                        scheduler.postDelayed(
                                this::settleUnprovenGuidedCapture, GUIDED_CAPTURE_SETTLE_MS);
                ledController.resend();
                return;
            }
            if (isGuidedCaptureProvenByFollowUp()) {
                LOG.info(
                        "guide: board explained as play continuing after "
                                + guideMoveUci
                                + " - treating it as executed");
                completeGuideProvenByFollowUp();
                // Fall through: the event that proved the capture is itself
                // the first physical event of the next move, so the detector
                // must see it.
            } else {
                syncGuide.onPhysicalBoard(physicalBoard);
                // Every physical event during an active capture guide must
                // re-assert the current pattern: real hardware has been
                // observed to clear it on its own once the indicated square's
                // occupancy changes (e.g. lifting the captured piece), even
                // though the guide may have computed the exact same square
                // set as before and skipped sending it (dedupe). Purely
                // event-driven - fires on every physical update, never on a
                // timer, so it holds regardless of how fast or slowly the
                // player moves. No-op once the target was reached (LEDs off).
                ledController.resend();
                return;
            }
        }
        List<Move> priorPending = moveDetector.pendingCandidates();
        MoveDetectionResult result = moveDetector.onPhysicalBoard(physicalBoard);
        if (result.kind() == MoveDetectionResult.Kind.BOARD_MISMATCH
                && priorPending.size() == 1
                && moveDetector.wouldResolveIfCommitted(priorPending.get(0), physicalBoard)) {
            // physicalBoard doesn't explain as a continuation of the
            // still-open capture from the previous event - but does
            // explain cleanly once that capture is treated as already
            // finished.
            // A move that only makes sense from there - typically the
            // opponent's reply - is itself proof of that, the same
            // reasoning as the "positive proof" shortcut below, just
            // sourced from a later, unrelated physical event instead of
            // the destination square itself. Commit it for real, then
            // re-evaluate physicalBoard for real against the result - no
            // settle window, no player confirmation needed.
            dispatchDetectionResult(moveDetector.commitRecoveredCapture(priorPending.get(0)));
            dispatchDetectionResult(moveDetector.onPhysicalBoard(physicalBoard));
            ledController.resend();
            return;
        }
        dispatchDetectionResult(result);
        // Same reasoning as the capture-guide resend() above: a TX sent
        // right around when an RX FIELD_UPDATE arrives has been observed
        // to only flash briefly on real hardware before clearing itself,
        // even for squares unrelated to the one that just changed (e.g.
        // the check indicator on the king's square, see
        // updateCheckIndicator() - CONFIRMED_ON_HARDWARE 2026-08-28). Keep
        // re-asserting whatever is currently shown (a mismatch, or the
        // check indicator) on every physical event; a no-op once nothing
        // is lit.
        ledController.resend();
    }

    /**
     * True while the physical board already superficially matches the active guide's target
     * occupancy for a capture move whose destination square was never actually observed going empty
     * - i.e. the attacker was lifted but the captured piece has not (yet, provably) been removed
     * and replaced. See {@link #feedDetector}.
     */
    private boolean isGuidedCaptureUnproven() {
        return guideCaptureSquare != null
                && !squaresSeenEmpty.contains(guideCaptureSquare)
                && physicalBoard != null
                && OccupancyProjection.normalize(physicalBoard)
                        .equals(OccupancyProjection.occupancyOf(guideTargetPosition));
    }

    /**
     * Fires {@link #GUIDED_CAPTURE_SETTLE_MS} after the last physical event left the guide in the
     * "capture unproven" state (see {@link #isGuidedCaptureUnproven}): treats the capture as
     * executed and lets the guide complete. Every physical event in between cancels and reschedules
     * it ({@link #feedDetector}), so it only ever fires on a board at rest.
     */
    private void settleUnprovenGuidedCapture() {
        if (!syncGuide.isActive() || !isGuidedCaptureUnproven()) {
            return;
        }
        LOG.info(
                "guide: capture square "
                        + BoardState.squareName(guideCaptureSquare)
                        + " still unproven after "
                        + GUIDED_CAPTURE_SETTLE_MS
                        + " ms of silence - treating "
                        + guideMoveUci
                        + " as executed");
        squaresSeenEmpty.add(guideCaptureSquare);
        syncGuide.onPhysicalBoard(physicalBoard);
        ledController.resend();
    }

    /**
     * The other way out of an unproven guided capture (see {@link #isGuidedCaptureUnproven}),
     * without waiting for {@link #GUIDED_CAPTURE_SETTLE_MS}: the player has already gone on to play
     * from the resulting position. The guided move's own squares are in their post-move state
     * (origin empty, destination occupied), the board differs from the target elsewhere, and a
     * fresh detector on the target position explains that difference as a legal move in progress or
     * completed rather than a BOARD_MISMATCH. Same reasoning as {@link
     * MoveDetector#wouldResolveIfCommitted} for detected captures: a continuation that only makes
     * sense once the capture is treated as finished is itself proof of it. Deliberately excludes
     * the capture's own intermediate states (captured piece removed, attacker still in hand) -
     * those only touch the guided move's squares and stay with the guide until proven.
     */
    private boolean isGuidedCaptureProvenByFollowUp() {
        if (guideCaptureSquare == null || physicalBoard == null) {
            return false;
        }
        BoardState physical = OccupancyProjection.normalize(physicalBoard);
        BoardState target = OccupancyProjection.occupancyOf(guideTargetPosition);
        if (physical.equals(target)
                || physical.isOccupied(guideExpectedFrom)
                || !physical.isOccupied(guideCaptureSquare)) {
            return false;
        }
        MoveDetector trial = new MoveDetector(guideTargetPosition, null);
        trial.onPhysicalBoard(target);
        return trial.onPhysicalBoard(physical).kind() != MoveDetectionResult.Kind.BOARD_MISMATCH;
    }

    /**
     * Completes the guide per {@link #isGuidedCaptureProvenByFollowUp}. Unlike {@link
     * #onGuideTargetReached}, the detector is resynchronized to the target <em>occupancy</em>
     * rather than the current physical board: the board is already mid-move, and a detector reset
     * against it would only report BOARD_MISMATCH (no detection before the first exact match) - the
     * caller feeds the real physical state through the normal detection path right after.
     */
    private void completeGuideProvenByFollowUp() {
        clearGuideDeviation();
        ChessPosition newPosition = guideTargetPosition;
        cancel(guidedCaptureSettleTask);
        syncGuide.cancel();
        guideMoveUci = null;
        guideTargetPosition = null;
        guideCaptureSquare = null;
        squaresSeenEmpty.clear();
        moveDetector.reset(newPosition, OccupancyProjection.occupancyOf(newPosition));
        updateCheckIndicator();
        Listener l = listener();
        if (l != null) {
            l.onEngineMoveGuidanceComplete();
        }
    }

    private static List<String> squareNames(List<Integer> squares) {
        List<String> names = new ArrayList<>(squares.size());
        for (int square : squares) {
            names.add(BoardState.squareName(square));
        }
        return names;
    }

    private static BatteryLevel levelOf(BatteryStatus status) {
        if (status.isCriticallyLow()) {
            return BatteryLevel.CRITICAL;
        }
        return status.isLow() ? BatteryLevel.LOW : BatteryLevel.OK;
    }

    /**
     * Counts the calls of {@link #syncBoardToPosition}, so that {@link #dispatchDetectionResult}
     * notices one made from inside {@link Listener#onPhysicalMoveConfirmed}.
     */
    private int positionSyncs;

    private void dispatchDetectionResult(MoveDetectionResult result) {
        if (result.kind() != MoveDetectionResult.Kind.NO_CHANGE) {
            clearBoardHint();
        }
        if (result.kind() == MoveDetectionResult.Kind.IN_PROGRESS) {
            scheduleBoardHint();
        }
        LOG.info("detection result: " + result.kind());
        if (result.kind() == MoveDetectionResult.Kind.CONFIRMED) {
            squaresSeenEmpty.clear();
            // Show the check indicator before the host hears of the move: a host may block in
            // the callback (the desktop shows its game-over dialog modally), and the board would
            // otherwise only learn of the check once that dialog is gone.
            updateCheckIndicator();
            Listener l = listener();
            if (l != null) {
                int syncsBefore = positionSyncs;
                l.onPhysicalMoveConfirmed(result.move().uci());
                if (positionSyncs != syncsBefore) {
                    // The host did not take the move and set its own position again from inside
                    // the callback (syncBoardToPosition). LEDs and mismatch state now belong to
                    // that position; the confirmed move must not switch them off again below.
                    return;
                }
            }
        } else if (result.kind() == MoveDetectionResult.Kind.IN_PROGRESS
                && !moveDetector.pendingCandidates().isEmpty()) {
            List<Move> pending = moveDetector.pendingCandidates();
            List<Move> proven = new ArrayList<>();
            for (Move candidate : pending) {
                if (squaresSeenEmpty.contains(candidate.to())) {
                    proven.add(candidate);
                }
            }
            if (!proven.isEmpty() && shareDestination(proven)) {
                // Every proven candidate's destination was itself directly
                // observed empty at some point - the normal way to execute
                // a capture by hand is lifting the attacker, then
                // explicitly removing the captured piece (briefly vacating
                // the destination too), then placing the attacker down.
                // That sequence is positive proof of a deliberate capture,
                // unlike merely lifting a piece and not yet deciding where
                // it goes (which never touches any destination at all).
                // Apply it immediately - no settle window, no player
                // confirmation needed. Covers capture-promotions too
                // (multiple candidates, one per promotion piece, all
                // sharing the same from/to) - resolvePendingSubset() still
                // routes those through PROMOTION_REQUIRED, never silently
                // picks a piece. Also covers a pawn diagonally adjacent to
                // two different enemy pieces (occupancy can't tell which
                // one it captured either, until one destination is
                // actually observed vacated): candidates targeting the
                // *other*, never-disturbed destination are excluded from
                // proven, not just left unconfirmed - real physical
                // evidence (this destination emptied) rules them out, it
                // doesn't merely fail to confirm them.
                LOG.info(
                        "capture destination "
                                + proven.get(0).to()
                                + " was seen vacated - confirming immediately");
                dispatchDetectionResult(moveDetector.resolvePendingSubset(proven));
                return;
            }
            // Otherwise genuinely ambiguous (e.g. a two-handed "swap" that
            // never showed the destination empty): stays pending with no
            // further action here. No settle-window prompt - a UI element
            // asking the player to confirm turned out to have an
            // unreliably narrow window in practice (see git history):
            // essentially any further physical event, even an unrelated
            // one or the next half of the *same* upcoming move, moves this
            // detector on (to a fresh in-progress/mismatch/confirmed state)
            // before a real person reliably notices and taps a prompt in
            // time - and once that's happened, the prompt would be a
            // no-op anyway. Left to resolve via a later, otherwise-
            // unexplained physical event proving it by itself (see the
            // BOARD_MISMATCH recovery in feedDetector()), or manual
            // correction if truly nothing else ever explains the board.
            // No LED indication either, on purpose: showSquares() is also
            // how guideEngineMove() tells the player where to move for an
            // engine move, and reusing that for "this might be your own
            // move" reads as the app suggesting a move rather than
            // reporting what it's still unsure about - the player decides
            // the move, not the board.
            LOG.info("in-progress: pending candidate(s) " + pending);
            return;
        } else if (result.kind() == MoveDetectionResult.Kind.PROMOTION_REQUIRED) {
            // Not a mismatch and not yet confirmed - the detector is
            // legitimately waiting on selectPromotion(); routing this
            // through updateMismatchLeds would incorrectly turn the LEDs
            // off and report onBoardMismatch(false) ("back in sync") for a
            // move that was never actually applied.
            Listener l = listener();
            if (l != null) {
                l.onPromotionRequired();
            }
            return;
        } else if (result.kind() == MoveDetectionResult.Kind.AMBIGUOUS) {
            // Same reasoning as PROMOTION_REQUIRED above: not a mismatch,
            // not yet confirmed, must not be routed through updateMismatchLeds.
            List<String> candidateUcis = new ArrayList<>(result.candidates().size());
            for (Move candidate : result.candidates()) {
                candidateUcis.add(candidate.uci());
            }
            Listener l = listener();
            if (l != null) {
                l.onAmbiguousMove(candidateUcis);
            }
            return;
        }
        updateMismatchLeds(result);
    }

    /**
     * How long a single capture candidate may stay unproven before the host is told to show a hint.
     * A capture executed as a quick swap on the destination (captured piece off, attacker on,
     * within one sensor scan) never shows the square empty, and occupancy alone then cannot tell it
     * from the attacker merely being lifted; lifting the piece on that square once provides the
     * proof (see the IN_PROGRESS branch of dispatchDetectionResult).
     */
    private static final long BOARD_HINT_MS = 2000;

    private boolean boardHintShown;

    /**
     * Destination of the one capture the board may have executed but cannot prove yet (all pending
     * candidates share it and it is occupied in the tracked position), or -1.
     */
    public int pendingCaptureSquare() {
        if (moveDetector.state() != MoveDetectionState.MOVE_IN_PROGRESS) {
            return -1;
        }
        List<Move> pending = moveDetector.pendingCandidates();
        if (pending.isEmpty() || !shareDestination(pending)) {
            return -1;
        }
        int to = pending.get(0).to();
        return moveDetector.position().pieceAt(to) != null ? to : -1;
    }

    private void scheduleBoardHint() {
        cancel(boardHintTask);
        boardHintTask = scheduler.postDelayed(this::fireBoardHint, BOARD_HINT_MS);
    }

    /**
     * The one square a piece is currently lifted from (a single piece missing, nothing else
     * changed, no capture candidate pending), or -1. With the piece in hand the host can show where
     * it may go: an occupancy-only board cannot see an illegal placement onto an occupied square,
     * so without that an attempted illegal capture leaves the app silently waiting (observed on
     * hardware 2026-09-26, a pinned bishop and a protected knight).
     */
    public int liftedPieceSquare() {
        if (moveDetector.state() != MoveDetectionState.MOVE_IN_PROGRESS
                || !moveDetector.pendingCandidates().isEmpty()) {
            return -1;
        }
        BoardState physical = moveDetector.lastPhysical();
        if (physical == null) {
            return -1;
        }
        BoardMismatch diff = BoardMismatch.between(moveDetector.expectedOccupancy(), physical);
        if (diff.missingOccupied().size() != 1 || !diff.unexpectedOccupied().isEmpty()) {
            return -1;
        }
        return diff.missingOccupied().get(0);
    }

    /** Legal destinations of the lifted piece ({@link #liftedPieceSquare()}), empty if none. */
    public List<Integer> liftedPieceDestinations() {
        int square = liftedPieceSquare();
        if (square < 0) {
            return new ArrayList<>();
        }
        // A Chess960 castle shows the king's castling square, where the player puts it down.
        return moveDetector.position().destinationsFrom(square);
    }

    /** Whether the lifted piece belongs to the side not to move. */
    public boolean liftedPieceBelongsToOpponent() {
        int square = liftedPieceSquare();
        if (square < 0) {
            return false;
        }
        Piece piece = moveDetector.position().pieceAt(square);
        return piece != null && piece.color() != moveDetector.position().sideToMove();
    }

    private void fireBoardHint() {
        int square = pendingCaptureSquare();
        if (square < 0) {
            square = liftedPieceSquare();
        }
        if (square < 0) {
            return;
        }
        LOG.info("board hint for " + BoardState.squareName(square));
        boardHintShown = true;
        Listener l = listener();
        if (l != null) {
            l.onBoardHint();
        }
    }

    private void clearBoardHint() {
        cancel(boardHintTask);
        if (boardHintShown) {
            boardHintShown = false;
            Listener l = listener();
            if (l != null) {
                l.onBoardHint();
            }
        }
    }

    private static boolean shareDestination(List<Move> candidates) {
        if (candidates.isEmpty()) {
            return false;
        }
        int to = candidates.get(0).to();
        for (Move candidate : candidates) {
            if (candidate.to() != to) {
                return false;
            }
        }
        return true;
    }

    /** BOARD_MISMATCH -> light the deviating squares; back in sync -> LEDs off. */
    private void updateMismatchLeds(MoveDetectionResult result) {
        Listener l = listener();
        if (result.kind() == MoveDetectionResult.Kind.BOARD_MISMATCH && result.mismatch() != null) {
            List<Integer> squares = new ArrayList<>(result.mismatch().missingOccupied());
            squares.addAll(result.mismatch().unexpectedOccupied());
            LOG.info(
                    "mismatch: lighting squares "
                            + squares
                            + " (connectionState="
                            + transport.getConnectionState()
                            + ")");
            ledController.showSquares(squares);
            if (l != null) {
                l.onBoardMismatch(true);
            }
        } else if (result.kind() != MoveDetectionResult.Kind.NO_CHANGE
                && result.kind() != MoveDetectionResult.Kind.IN_PROGRESS) {
            updateCheckIndicator();
            if (l != null) {
                l.onBoardMismatch(false);
            }
        }
    }

    /**
     * Shows the side-to-move's king pulsing ({@link PegasusLedController#showSquaresPulsing}) if it
     * is currently in check, otherwise turns LEDs off. Checkmate needs no special case here: it's
     * still "in check" at the final position, just with no legal moves left - the phone screen
     * distinguishes an ongoing check from checkmate via the game-over text, the board only ever
     * needs to show "this king is in check" either way. Called instead of an unconditional {@code
     * off()} wherever a move has just been confirmed/resynced, so the indicator persists (as this
     * controller's new "current pattern") across whatever the next physical event does until a
     * following move changes the position again.
     */
    private void updateCheckIndicator() {
        cancel(checkIndicatorTask);
        ChessPosition position = moveDetector.position();
        if (!position.inCheck()) {
            ledController.off();
            return;
        }
        Piece king =
                position.sideToMove() == PieceColor.WHITE ? Piece.WHITE_KING : Piece.BLACK_KING;
        for (int square = 0; square < 64; square++) {
            if (position.pieceAt(square) == king) {
                ledController.showSquaresPulsing(square);
                cancel(checkIndicatorTask);
                checkIndicatorTask =
                        scheduler.postDelayed(
                                this::refreshCheckIndicator, CHECK_INDICATOR_REFRESH_MS);
                return;
            }
        }
    }

    /**
     * FEN of the bridge's own tracked position (see the class javadoc on why it keeps one). Lets a
     * host compare it with its authoritative game position, e.g. to tell whether a pending guided
     * move has already been executed on the board.
     */
    public String trackedFen() {
        return moveDetector.position().toFen();
    }

    /**
     * Whether the physical board is known to match the tracked position closely enough for play to
     * continue from it: synchronized, or merely with pieces lifted / a move pending resolution.
     * False before the first board dump of a connection and while the board is mismatched - the
     * host holds any automatic move (engine reply, book move) back until this is true again.
     */
    public boolean isBoardInSync() {
        MoveDetectionState state = moveDetector.state();
        return state != MoveDetectionState.AWAITING_BOARD
                && state != MoveDetectionState.BOARD_MISMATCH;
    }

    /**
     * Whether the board currently disagrees with the tracked position (LEDs show the squares) -
     * outside a guide per the detector, during a guide per {@link #guideDeviationSquares()}.
     */
    public boolean isBoardMismatched() {
        return moveDetector.state() == MoveDetectionState.BOARD_MISMATCH
                || !guideDeviationSquares().isEmpty();
    }

    /**
     * Which squares the board last reported as occupied, {@code [rank][file]} with rank 0 the first
     * rank and file 0 the a-file, or {@code null} before the first report.
     */
    public boolean[][] physicalOccupancy() {
        // What the board itself last reported, not what the move detector last saw: while a move
        // is being guided the detector is not fed, and its picture of the board goes stale
        // (seen on hardware: a position set up anew while the app waited for a guided move was
        // photographed and read with the squares of the position before).
        BoardState physical =
                physicalBoard != null
                        ? OccupancyProjection.normalize(physicalBoard)
                        : moveDetector.lastPhysical();
        if (physical == null) {
            return null;
        }
        boolean[][] occupied = new boolean[8][8];
        for (int square = 0; square < BoardState.SQUARE_COUNT; square++) {
            String name = BoardState.squareName(square);
            occupied[name.charAt(1) - '1'][name.charAt(0) - 'a'] = physical.isOccupied(square);
        }
        return occupied;
    }

    /**
     * The squares the board currently disagrees on while {@link #isBoardMismatched()}: those that
     * should be occupied but are empty, followed by those occupied although they should be empty -
     * the same set the LEDs show, as DGT square indices ({@link BoardState#squareName}). Empty when
     * not mismatched.
     */
    public List<Integer> mismatchSquares() {
        if (syncGuide.isActive()) {
            return guideDeviationSquares();
        }
        BoardState physical = moveDetector.lastPhysical();
        if (moveDetector.state() != MoveDetectionState.BOARD_MISMATCH || physical == null) {
            return new ArrayList<>();
        }
        BoardMismatch diff = BoardMismatch.between(moveDetector.expectedOccupancy(), physical);
        List<Integer> squares = new ArrayList<>(diff.missingOccupied());
        squares.addAll(diff.unexpectedOccupied());
        return squares;
    }

    /**
     * Squares on which the board deviates from an active guide's target beyond the guided move's
     * own origin/destination (which are expected to differ until the move is played): pieces lifted
     * or set down elsewhere meanwhile. Empty when no guide is active.
     */
    private List<Integer> guideDeviationSquares() {
        if (!syncGuide.isActive() || physicalBoard == null) {
            return new ArrayList<>();
        }
        BoardMismatch diff =
                BoardMismatch.between(
                        OccupancyProjection.occupancyOf(guideTargetPosition),
                        OccupancyProjection.normalize(physicalBoard));
        List<Integer> squares = new ArrayList<>();
        for (int square : diff.missingOccupied()) {
            if (!guideMoveSquares.contains(square)) {
                squares.add(square);
            }
        }
        for (int square : diff.unexpectedOccupied()) {
            if (!guideMoveSquares.contains(square)) {
                squares.add(square);
            }
        }
        return squares;
    }

    private void clearGuideDeviation() {
        if (guideDeviating) {
            guideDeviating = false;
            Listener l = listener();
            if (l != null) {
                l.onGuideDeviation(false);
            }
        }
    }

    /**
     * Reports the current guide deviation state to the listener (see Listener#onGuideDeviation).
     */
    private void notifyGuideDeviation() {
        boolean deviating = !guideDeviationSquares().isEmpty();
        boolean changed = deviating != guideDeviating;
        guideDeviating = deviating;
        if (deviating || changed) {
            Listener l = listener();
            if (l != null) {
                l.onGuideDeviation(deviating);
            }
        }
    }

    /** Whether a {@link #guideEngineMove} is currently in progress. */
    public boolean isGuideActive() {
        return syncGuide.isActive();
    }

    /**
     * Timer tick for {@link #updateCheckIndicator()}: unlike capture guidance, a check can leave
     * the board fully idle for a while (the player is just thinking) with no physical event to hang
     * a {@link PegasusLedController#resend()} off, so this keeps the pattern alive on a plain
     * interval instead. Self-cancelling: only re-sends and reschedules itself while the indicator
     * is still the right thing to show (still in check, no board mismatch, no active engine-move
     * guidance) - any of those transitions already calls {@link #updateCheckIndicator()} (which
     * cancels this) or {@link #guideEngineMove} from their own call sites, so this only ever needs
     * to stand down, never to reassert priority over them.
     */
    private void refreshCheckIndicator() {
        if (syncGuide.isActive()
                || moveDetector.state() == MoveDetectionState.BOARD_MISMATCH
                || !moveDetector.position().inCheck()) {
            return;
        }
        ledController.resend();
        cancel(checkIndicatorTask);
        checkIndicatorTask =
                scheduler.postDelayed(this::refreshCheckIndicator, CHECK_INDICATOR_REFRESH_MS);
    }

    /** Equivalent to {@link #guideEngineMove(String, boolean)} with LEDs enabled. */
    public void guideEngineMove(String uciMove) {
        guideEngineMove(uciMove, true);
    }

    /** Keeps the LEDs dark while a photo of the board is taken; see the LED controller. */
    public void setLedsDark(boolean dark) {
        ledController.setDark(dark);
    }

    /**
     * Waits for the human to play the given move, guiding them with LEDs on the physical board
     * unless {@code showLed} is {@code false} (the opening trainer's "quiz" mode: still validates
     * silently - only {@link Listener#onEngineMoveGuidanceComplete()} fires once the target
     * occupancy is reached, exactly as with LEDs on. With {@code showLed} false, the plain expected
     * move itself stays dark, but if the player deviates beyond it - a wrong move - the resulting
     * mismatch lights up exactly like an ordinary out-of-sync board, and stays lit until it's
     * undone; see {@link #shouldRevealGuideLeds}). Silently ignored if the move is illegal in
     * Pegasus' own parallel position, or the physical board is not currently synchronized with it —
     * both are transient conditions the caller cannot usefully act on immediately.
     */
    public void guideEngineMove(String uciMove, boolean showLed) {
        try {
            Move move = Move.fromUci(uciMove == null ? null : uciMove.trim());
            ChessPosition current = moveDetector.position();
            if (!current.legalMoves().contains(move)) {
                LOG.info("guide: ignoring " + move + " - not legal in the tracked position");
                return;
            }
            if (physicalBoard == null) {
                LOG.info("guide: ignoring " + move + " - no board state received yet");
                return;
            }
            // The board must show the current position - or that position with some pieces
            // merely lifted off it (typically the very piece about to be moved, picked up before
            // the line was started; observed on hardware 2026-09-25). Anything standing on a
            // square it shouldn't means a genuinely different position: leave that to the
            // mismatch LEDs, the host retries once the board is restored.
            BoardMismatch diff =
                    BoardMismatch.between(
                            OccupancyProjection.occupancyOf(current),
                            OccupancyProjection.normalize(physicalBoard));
            if (!diff.unexpectedOccupied().isEmpty()) {
                LOG.info(
                        "guide: ignoring "
                                + move
                                + " - unexpected pieces on "
                                + squareNames(diff.unexpectedOccupied()));
                return;
            }
            if (!diff.missingOccupied().isEmpty()) {
                LOG.info(
                        "guide: "
                                + move
                                + " requested with pieces in hand from "
                                + squareNames(diff.missingOccupied())
                                + " - guiding anyway");
            }
            cancel(checkIndicatorTask);
            guideShowLed = showLed;
            guideExpectedFrom = move.from();
            guideMoveUci = move.uci();
            guideTargetPosition = current.apply(move);
            java.util.Set<Integer> moveSquares = new java.util.HashSet<>();
            moveSquares.add(move.from());
            moveSquares.add(move.to());
            BoardMismatch footprint =
                    BoardMismatch.between(
                            OccupancyProjection.occupancyOf(current),
                            OccupancyProjection.occupancyOf(guideTargetPosition));
            moveSquares.addAll(footprint.missingOccupied());
            moveSquares.addAll(footprint.unexpectedOccupied());
            guideMoveSquares = moveSquares;
            // A capture's destination is occupied before AND after the
            // move (by the captured piece, then the attacker) - only its
            // origin square differs, so lifting the attacker alone already
            // matches the target occupancy. Track it for isGuidedCaptureUnproven().
            guideCaptureSquare = current.pieceAt(move.to()) != null ? move.to() : null;
            squaresSeenEmpty.clear();
            LOG.info(
                    "guide: started for "
                            + guideMoveUci
                            + " (capture square "
                            + (guideCaptureSquare == null
                                    ? "none"
                                    : BoardState.squareName(guideCaptureSquare))
                            + ", leds "
                            + showLed
                            + ")");
            // Route the current board through feedDetector() rather than handing it to
            // start() directly: with the attacker of a capture already in hand, the board
            // matches the target occupancy from the outset, and only feedDetector() knows
            // that this is the unproven-capture state (LED on the destination, settle window)
            // rather than "target reached".
            syncGuide.start(OccupancyProjection.occupancyOf(guideTargetPosition), null);
            feedDetector();
            if (guideCaptureSquare != null && showLed && syncGuide.isActive()) {
                // syncGuide's occupancy-only diff sees the destination as
                // already "correct" (still occupied by the piece about to
                // be captured) and so only lit the origin above. Show both
                // squares from the start so the player has a visual cue
                // this is a capture before they've lifted anything
                // (hardware-verified gap).
                ledController.showMove(move.from(), move.to());
            }
            cancel(guideLedReassertTask);
            guideLedReassertTask =
                    scheduler.postDelayed(this::reassertGuideLeds, GUIDE_LED_REASSERT_MS);
        } catch (IllegalArgumentException ignored) {
            // Malformed UCI; nothing sensible to guide toward.
        }
    }

    /**
     * Whether the given occupancy-diff squares should actually light up. {@code true}
     * unconditionally when the guide is allowed to show LEDs ({@link #guideShowLed}). Otherwise
     * (opening trainer "quiz" mode): only once the diff contains a square outside the plain
     * expected move's own origin/destination - i.e. the player has done something beyond "not yet
     * played the move" - so a wrong move surfaces exactly like any other out-of-sync board (same
     * LEDs, same "stays lit until undone" behavior), without ever revealing the answer for an
     * attempt that hasn't deviated yet.
     */
    private boolean shouldRevealGuideLeds(List<Integer> squares) {
        if (guideShowLed) {
            return true;
        }
        for (int square : squares) {
            if (!guideMoveSquares.contains(square)) {
                return true;
            }
        }
        return false;
    }

    private void onGuideTargetReached() {
        clearGuideDeviation();
        LOG.info("guide: target reached, " + guideMoveUci + " executed on the board");
        cancel(guidedCaptureSettleTask);
        ChessPosition newPosition = guideTargetPosition;
        guideMoveUci = null;
        guideTargetPosition = null;
        guideCaptureSquare = null;
        squaresSeenEmpty.clear();
        moveDetector.reset(newPosition, physicalBoard);
        updateCheckIndicator();
        Listener l = listener();
        if (l != null) {
            l.onEngineMoveGuidanceComplete();
        }
    }

    /**
     * A guide usually starts within a few tens of milliseconds of the field update that confirmed
     * the player's own move, and a pattern sent that close to an incoming FIELD_UPDATE has been
     * observed to only flash briefly before the board clears it again (see {@link #feedDetector}).
     * Every later physical event re-asserts the pattern, but a player who waits for the LEDs never
     * causes one - observed on hardware twice on 2026-09-26, both times for a capture guide that
     * stayed dark until the player moved anyway. Re-send once after a short pause. Once, not
     * periodically: re-sending restarts the alternate blink at its first square, and a periodic
     * refresh of a two-square pattern left only one square ever visible (2026-09-25).
     */
    private static final long GUIDE_LED_REASSERT_MS = 800;

    private void reassertGuideLeds() {
        if (syncGuide.isActive()) {
            LOG.info("guide: re-asserting LEDs for " + guideMoveUci);
            ledController.resend();
        }
    }

    private void abortGuide() {
        clearGuideDeviation();
        cancel(guidedCaptureSettleTask);
        cancel(guideLedReassertTask);
        syncGuide.cancel();
        guideMoveUci = null;
        guideTargetPosition = null;
        guideCaptureSquare = null;
        guideShowLed = true;
        guideExpectedFrom = -1;
        guideMoveSquares = Collections.emptySet();
    }

    /**
     * Resynchronizes Pegasus' own parallel position tracking for a new game. A board that does not
     * match the starting position is lit up as a mismatch right away - {@code off()} above cleared
     * whatever the previous game showed, and until 2026-09-25 the reset's own result was simply
     * dropped, so a mismatch that already existed (e.g. a piece in hand while the line was started)
     * went dark and stayed dark: nothing lights it again until the next physical event.
     */
    public void resetForNewGame() {
        resetForNewGame(ChessPosition.STARTING_FEN);
    }

    /**
     * Like {@link #resetForNewGame()}, for a game starting from {@code startFen}, e.g. a Chess960
     * starting position. Malformed FEN is logged and ignored.
     */
    public void resetForNewGame(String startFen) {
        ChessPosition start;
        try {
            start = ChessPosition.fromFen(startFen);
        } catch (IllegalArgumentException e) {
            LOG.log(Level.WARNING, "resetForNewGame: malformed FEN " + startFen, e);
            return;
        }
        clearBoardHint();
        cancel(checkIndicatorTask);
        abortGuide();
        ledController.off();
        squaresSeenEmpty.clear();
        MoveDetectionResult result = moveDetector.reset(start, physicalBoard);
        if (result.kind() == MoveDetectionResult.Kind.BOARD_MISMATCH) {
            updateMismatchLeds(result);
        }
    }

    /**
     * Overwrites the bridge's own tracked position with {@code fen} — the authoritative position
     * from MoveAPiece's own {@code ChessGame} — and re-evaluates it against the physical board.
     * Needed because the bridge only replays moves it actually observed (physical moves, guided
     * engine moves); on-screen tap-to-move play while the board was disconnected leaves the
     * bridge's own position stale, so a plain reconnect alone is not enough to resume physical play
     * correctly.
     *
     * <p>If the physical board doesn't match {@code fen}, the deviating squares are lit via LEDs
     * exactly like any other board mismatch (same mechanism {@link #guideEngineMove} and normal
     * move detection already use) — no separate guidance path needed. Call this after every
     * (re)connect, not just after an unexpected drop, since it is a no-op when the board already
     * matches.
     */
    public void syncBoardToPosition(String fen) {
        positionSyncs++;
        clearBoardHint();
        try {
            ChessPosition target = ChessPosition.fromFen(fen);
            abortGuide();
            squaresSeenEmpty.clear();
            LOG.info(
                    "syncBoardToPosition: fen="
                            + fen
                            + " physicalBoard="
                            + (physicalBoard == null
                                    ? "null (not yet received)"
                                    : ("\n" + OccupancyProjection.normalize(physicalBoard))));
            MoveDetectionResult result = moveDetector.reset(target, physicalBoard);
            updateMismatchLeds(result);
        } catch (IllegalArgumentException e) {
            LOG.log(Level.WARNING, "syncBoardToPosition: malformed FEN " + fen, e);
        }
    }

    /**
     * Resolves a pending {@link Listener#onPromotionRequired()} with the piece the player chose in
     * the UI. A no-op if nothing is pending (e.g. the physical board changed again before the
     * dialog was answered) - matches {@code MoveDetector#selectPromotion}'s own precondition rather
     * than throwing.
     */
    public void selectPromotion(PieceType promotion) {
        if (moveDetector.state() != MoveDetectionState.PROMOTION_PENDING) {
            return;
        }
        dispatchDetectionResult(moveDetector.selectPromotion(promotion));
    }

    /**
     * Resolves a pending {@link Listener#onAmbiguousMove} with the UCI the player chose in the UI.
     * A no-op if nothing is pending or the UCI no longer matches a pending candidate (e.g. the
     * physical board changed again before the dialog was answered).
     */
    public void selectCandidate(String uci) {
        if (moveDetector.state() != MoveDetectionState.AMBIGUOUS) {
            return;
        }
        for (Move candidate : moveDetector.pendingCandidates()) {
            if (candidate.uci().equals(uci)) {
                dispatchDetectionResult(moveDetector.selectCandidate(candidate));
                return;
            }
        }
    }
}
