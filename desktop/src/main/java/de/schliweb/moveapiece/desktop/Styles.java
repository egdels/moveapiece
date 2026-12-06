/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.util.Map;
import javafx.collections.ListChangeListener;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;

/**
 * Applies the app's shared visual theme (app.css) to a Scene or DialogPane, and the app's own words
 * to a dialog's standard buttons.
 */
final class Styles {

    private static final String STYLESHEET = Styles.class.getResource("app.css").toExternalForm();

    private Styles() {}

    static void apply(Scene scene) {
        scene.getStylesheets().add(STYLESHEET);
    }

    static void apply(DialogPane pane) {
        pane.getStylesheets().add(STYLESHEET);
        localizeStandardButtons(pane);
        pane.getButtonTypes()
                .addListener(
                        (ListChangeListener<ButtonType>) change -> localizeStandardButtons(pane));
    }

    /** The message keys of JavaFX's standard buttons. */
    private static final Map<ButtonType, String> STANDARD_BUTTONS =
            Map.of(
                    ButtonType.OK, "button_ok",
                    ButtonType.CANCEL, "button_cancel",
                    ButtonType.CLOSE, "button_close");

    /**
     * OK, Cancel and Close in the app's language: JavaFX has its own words for them, but not in
     * every language the app speaks (none in Dutch).
     */
    private static void localizeStandardButtons(DialogPane pane) {
        for (Map.Entry<ButtonType, String> standard : STANDARD_BUTTONS.entrySet()) {
            Node button = pane.lookupButton(standard.getKey());
            if (button instanceof Button b) {
                b.setText(Messages.get(standard.getValue()));
            }
        }
    }
}
