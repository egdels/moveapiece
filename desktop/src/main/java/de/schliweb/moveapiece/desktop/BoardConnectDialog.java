/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import de.schliweb.moveapiece.board.ChessconnectAdapter;
import de.schliweb.moveapiece.board.PhysicalBoardBridge;
import de.schliweb.moveapiece.logic.BoardType;
import de.schliweb.pegasus.core.transport.DiscoveredDevice;
import de.schliweb.pegasus.core.transport.ScanListener;
import de.schliweb.pegasus.core.transport.TransportError;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Modal device-scan/pick dialog for the physical board, following {@link GameSetupDialog}'s "static
 * utility returning an {@code Optional}" shape. Starts a scan as soon as it's shown and stops it
 * once closed either way - mirrors the Android app's {@code MainActivity.showPegasusScanDialog},
 * minus the runtime-permission step (macOS has no Android-style BLE permission prompt).
 *
 * <p>There is nothing to configure: the dialog scans with the bridge it is given, lists every named
 * device in range (recognised boards first) and returns the one picked. Working out whether that
 * device is a DGT Pegasus or a Chessnut is the caller's job ({@code
 * GameController.connectWithDetection}).
 */
final class BoardConnectDialog {

    private static final Logger LOG = Logger.getLogger(BoardConnectDialog.class.getName());

    private static final long SCAN_TIMEOUT_MS = 15000;

    private BoardConnectDialog() {}

    /**
     * @param serialBoards DGT e-Boards on a serial port of the computer, listed first; the scan
     *     adds the Bluetooth LE devices after them
     */
    static Optional<DiscoveredDevice> show(
            Stage owner, PhysicalBoardBridge bridge, List<DiscoveredDevice> serialBoards) {
        ObservableList<DiscoveredDevice> items = FXCollections.observableArrayList(serialBoards);
        // How many entries at the top of the list are recognised boards (by name or port).
        int[] boardCount = {serialBoards.size()};
        ListView<DiscoveredDevice> listView = new ListView<>(items);
        Label placeholder = new Label(Messages.get("pegasus_scan_empty"));
        placeholder.setWrapText(true);
        listView.setPlaceholder(placeholder);
        listView.setCellFactory(
                lv ->
                        new ListCell<>() {
                            @Override
                            protected void updateItem(DiscoveredDevice item, boolean empty) {
                                super.updateItem(item, empty);
                                // Just the advertised name (the Chessnut Air sends it with a
                                // trailing newline): address and signal strength are developer
                                // detail.
                                setText(
                                        empty || item == null || item.getName() == null
                                                ? null
                                                : item.getName().trim());
                            }
                        });
        listView.setPrefSize(360, 240);

        // No board type to choose: the caller works it out from the device picked.
        VBox content = new VBox(8, listView);

        Dialog<DiscoveredDevice> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(Messages.get("dialog_board_connect"));
        dialog.getDialogPane().setContent(content);
        Styles.apply(dialog.getDialogPane());
        ButtonType connectType =
                new ButtonType(Messages.get("action_connect"), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(connectType, ButtonType.CANCEL);

        Node connectButtonNode = dialog.getDialogPane().lookupButton(connectType);
        connectButtonNode.setDisable(true);
        listView.getSelectionModel()
                .selectedItemProperty()
                .addListener((obs, old, val) -> connectButtonNode.setDisable(val == null));
        listView.setOnMouseClicked(
                e -> {
                    if (e.getClickCount() == 2
                            && listView.getSelectionModel().getSelectedItem() != null) {
                        ((Button) connectButtonNode).fire();
                    }
                });

        ScanListener scanListener =
                new ScanListener() {
                    @Override
                    public void onDeviceFound(DiscoveredDevice device) {
                        if (device.getName() == null || device.getName().isBlank()) {
                            // Unnamed BLE devices clutter the list and are never a
                            // supported board; both always advertise a name.
                            return;
                        }
                        // Recognised boards (by name or advertised service) go to the top of the
                        // list. The desktop transports report no advertised services yet, so
                        // here it is the name alone; Android already passes them.
                        boolean isBoard =
                                BoardType.guessFromAdvertisement(
                                                        device.getName(),
                                                        device.getAdvertisedServiceUuids())
                                                != null
                                        || ChessconnectAdapter.isAdvertisedBy(
                                                device.getName(),
                                                device.getAdvertisedServiceUuids());
                        Platform.runLater(
                                () -> {
                                    if (items.contains(device)) {
                                        return;
                                    }
                                    items.add(isBoard ? boardCount[0]++ : items.size(), device);
                                });
                    }

                    @Override
                    public void onScanFinished() {
                        // The list stops growing; an empty one says so instead of searching on.
                        Platform.runLater(
                                () -> placeholder.setText(Messages.get("board_no_board_found")));
                    }

                    @Override
                    public void onScanFailed(TransportError error, String detail) {
                        Platform.runLater(
                                () -> {
                                    if (!serialBoards.isEmpty()) {
                                        // Bluetooth is off or not allowed, but a board on a
                                        // serial port can still be picked.
                                        LOG.log(
                                                Level.WARNING,
                                                "Bluetooth scan failed: {0} {1}",
                                                new Object[] {error, detail});
                                        placeholder.setText(Messages.get("board_no_board_found"));
                                        return;
                                    }
                                    dialog.setResult(null);
                                    dialog.close();
                                    showScanError(owner, error, detail);
                                });
                    }
                };
        if (bridge != null) {
            bridge.startScan(scanListener, SCAN_TIMEOUT_MS);
        }

        dialog.setResultConverter(
                buttonType -> {
                    if (buttonType != connectType) {
                        return null;
                    }
                    return listView.getSelectionModel().getSelectedItem();
                });

        Optional<DiscoveredDevice> result = dialog.showAndWait();
        if (bridge != null) {
            bridge.stopScan();
        }
        return result;
    }

    private static void showScanError(Stage owner, TransportError error, String detail) {
        LOG.log(Level.WARNING, "Bluetooth scan failed: {0} {1}", new Object[] {error, detail});
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(owner);
        alert.setTitle(Messages.get("dialog_error_title"));
        alert.setHeaderText(null);
        alert.setContentText(errorText(error));
        Styles.apply(alert.getDialogPane());
        alert.showAndWait();
    }

    /** What went wrong with the board connection, in words rather than the error's name. */
    static String errorText(TransportError error) {
        return Messages.get(
                switch (error) {
                    case BLUETOOTH_DISABLED -> "board_bluetooth_off";
                    case PERMISSION_DENIED -> "pegasus_permission_required";
                    case LOCATION_DISABLED, SCAN_FAILED -> "pegasus_scan_failed";
                    case CONNECT_FAILED, CONNECT_TIMEOUT -> "board_error_connect";
                    case DISCONNECTED_UNEXPECTEDLY, RECONNECT_GIVEN_UP -> "board_error_lost";
                    case SERVICE_NOT_FOUND, CHARACTERISTIC_NOT_FOUND -> "board_error_unsupported";
                    case NOTIFICATION_SETUP_FAILED, WRITE_FAILED, DEVKEY_REJECTED ->
                            "board_error_communication";
                });
    }
}
