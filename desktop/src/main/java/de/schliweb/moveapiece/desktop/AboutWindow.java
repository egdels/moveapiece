/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * The menu's "About MoveAPiece": the project's pages, the privacy policy, the licenses and the
 * version. The desktop counterpart of the Android app's {@code support.AboutSheet}, without its
 * rating: there is no store to rate this app in.
 */
final class AboutWindow {

    private static final String WEBSITE = "https://egdels.github.io/moveapiece/";
    private static final String SOURCE_CODE = "https://github.com/egdels/moveapiece";
    private static final String ISSUES = SOURCE_CODE + "/issues";

    /** The one window, while it is open: the menu brings it to the front instead of a second. */
    private static Stage open;

    private AboutWindow() {}

    /**
     * @param browser opens an address in the system's browser; the app itself never goes online
     */
    static void show(Stage owner, Consumer<String> browser) {
        if (open != null) {
            DocumentWindow.bringBack(open);
            return;
        }
        Label title = new Label(Messages.get("menu_about"));
        title.getStyleClass().add("about-title");
        Label subtitle = new Label(Messages.get("support_subtitle"));
        subtitle.setWrapText(true);
        subtitle.getStyleClass().add("about-subtitle");
        Label version = new Label(Messages.get("support_version_format", version()));
        version.getStyleClass().add("about-version");
        VBox content =
                new VBox(
                        title,
                        subtitle,
                        link("support_star_title", "support_primary_summary", SOURCE_CODE, browser),
                        link("support_website_title", "support_website_summary", WEBSITE, browser),
                        link("support_issue_title", "support_issue_summary", ISSUES, browser),
                        row(
                                "menu_privacy_policy",
                                "about_privacy_summary",
                                () -> DocumentWindow.show(owner, DocumentWindow.PRIVACY_POLICY)),
                        row(
                                "menu_licenses",
                                "about_licenses_summary",
                                () -> DocumentWindow.show(owner, DocumentWindow.LICENSES)),
                        version);
        content.getStyleClass().add("about");
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("document-scroll");

        Stage stage = new Stage();
        stage.initOwner(owner);
        stage.setTitle(Messages.get("menu_about"));
        Scene scene = new Scene(scroll, 420, 420);
        Styles.apply(scene);
        DocumentWindow.closeOnEscapeOrShortcutW(scene, stage);
        stage.setScene(scene);
        stage.setMinWidth(400); // the longest row, in French
        stage.setMinHeight(240);
        stage.setOnHidden(e -> open = null);
        stage.show();
        // Not on the first row, which would look chosen.
        scroll.requestFocus();
        open = stage;
    }

    private static Button link(
            String title, String summary, String address, Consumer<String> browser) {
        Button row = row(title, summary, () -> browser.accept(address));
        // Where it leads, before the browser opens - or to type in, should it not.
        row.setTooltip(new Tooltip(address));
        return row;
    }

    private static Button row(String title, String summary, Runnable action) {
        Label titleLabel = new Label(Messages.get(title));
        titleLabel.getStyleClass().add("about-row-title");
        Label summaryLabel = new Label(Messages.get(summary));
        summaryLabel.getStyleClass().add("about-row-summary");
        // One line each: a button with wrapping text in it takes the height of its narrowest form.
        Button row = new Button(null, new VBox(2, titleLabel, summaryLabel));
        row.setAccessibleText(titleLabel.getText() + ", " + summaryLabel.getText());
        row.getStyleClass().add("about-row");
        row.setMaxWidth(Double.MAX_VALUE);
        row.setOnAction(e -> action.run());
        return row;
    }

    /** The version of this build, written into the resources by desktop/build.gradle. */
    static String version() {
        try (InputStream in = AboutWindow.class.getResourceAsStream("version.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
