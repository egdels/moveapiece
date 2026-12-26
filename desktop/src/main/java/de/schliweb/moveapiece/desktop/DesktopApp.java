/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Taskbar;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.logging.Logger;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javax.imageio.ImageIO;

/** JavaFX entry point for the desktop build of MoveAPiece. */
public class DesktopApp extends Application {

    private static final Logger LOG = Logger.getLogger(DesktopApp.class.getName());

    private GameController controller;

    @Override
    public void start(Stage stage) {
        stage.setTitle("MoveAPiece");
        BufferedImage icon = loadIcon();
        // Same artwork as the Android app's launcher icon (see
        // desktop/packaging.gradle's header comment) - jpackage sets the
        // packaged app's icon separately, this covers the window icon for a
        // plain `:desktop:run` (title bar on Windows/Linux; macOS windows
        // don't show one).
        stage.getIcons().add(toFxImage(icon));
        // A background trial leaves the Dock alone (see Trial#configureToolkit), and so does the
        // packaged Mac app: the Dock already shows its bundle's icon, drawn the way the system
        // draws every app's, and an image set here would replace that with plain pixels.
        if (!Trial.isBackground() && !isPackagedMacApp()) {
            setDockIcon(icon);
        }
        controller =
                new GameController(
                        stage,
                        // A trial run only says what it would have opened.
                        Trial.isActive()
                                ? address -> LOG.info("browser: " + address)
                                : getHostServices()::showDocument);
        BorderPane root = controller.buildView();
        Scene scene = new Scene(root, 900, 640);
        Styles.apply(scene);
        stage.setScene(scene);
        if (Trial.isActive()) {
            TrialDriver.start(stage, controller);
        }
        stage.show();
        // Never smaller than the board's and the side panel's own minimum: below it, buttons and
        // texts of the side panel would be cut off.
        double frameWidth = stage.getWidth() - scene.getWidth();
        double frameHeight = stage.getHeight() - scene.getHeight();
        double startMinWidth = frameWidth + root.minWidth(-1);
        double startMinHeight = frameHeight + root.minHeight(-1);
        stage.setMinWidth(startMinWidth);
        stage.setMinHeight(startMinHeight);
        // Texts that come later (a puzzle's rating line, a second status line, the puzzle
        // buttons) need more height: the minimum grows with the side panel's content at its width,
        // and shrinks back with it.
        scene.addPostLayoutPulseListener(
                () -> {
                    Region side = (Region) root.getRight();
                    if (side == null || side.getWidth() <= 0) {
                        return;
                    }
                    double needed =
                            frameHeight
                                    + root.snappedTopInset()
                                    + root.snappedBottomInset()
                                    + side.minHeight(side.getWidth());
                    double min = Math.ceil(Math.max(startMinHeight, needed));
                    if (Math.abs(stage.getMinHeight() - min) >= 1) {
                        stage.setMinHeight(min);
                        if (stage.getHeight() < min) {
                            stage.setHeight(min);
                        }
                    }
                });
    }

    /**
     * JavaFX calls this once, automatically, when the last window closes (implicit exit) - a
     * separate {@code setOnCloseRequest} handler calling {@code controller.shutdown()} too used to
     * make that happen twice, crashing the second call (see StockfishEngine#shutdown's Javadoc).
     */
    @Override
    public void stop() {
        if (controller != null) {
            controller.shutdown();
        }
    }

    public static void main(String[] args) {
        Trial.configureToolkit();
        launch(args);
    }

    private static BufferedImage loadIcon() {
        try (InputStream in = DesktopApp.class.getResourceAsStream("icon.png")) {
            BufferedImage source = ImageIO.read(in);
            return isMac() ? maskToMacTile(source) : source;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Image toFxImage(BufferedImage awtImage) {
        try {
            ByteArrayOutputStream pngBytes = new ByteArrayOutputStream();
            ImageIO.write(awtImage, "png", pngBytes);
            return new Image(new ByteArrayInputStream(pngBytes.toByteArray()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * {@code Stage.getIcons()} alone does not actually set the Dock tile on macOS - a long-standing
     * JavaFX bug (JDK-8095033) that still applies as of this JavaFX version: the app just keeps
     * showing the default Java icon there. {@code java.awt.Taskbar} (JDK 9+, toolkit-agnostic - it
     * doesn't require or start a Swing/AWT UI) is the mechanism that actually works, on macOS and
     * anywhere else that supports it; {@code isSupported} guards make this a no-op elsewhere (e.g.
     * Windows, which doesn't support runtime taskbar-icon changes through this API at all).
     */
    private static void setDockIcon(BufferedImage icon) {
        if (!Taskbar.isTaskbarSupported()) {
            return;
        }
        Taskbar taskbar = Taskbar.getTaskbar();
        if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
            taskbar.setIconImage(icon);
        }
    }

    /** The launcher that jpackage builds names the app's path in this property. */
    private static boolean isPackagedMacApp() {
        return isMac() && System.getProperty("jpackage.app-path") != null;
    }

    private static boolean isMac() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    /**
     * The Mac icon's tile: a rounded square that leaves a tenth of the canvas free on every side,
     * with a corner radius of 18 % of the canvas. {@code packaging.gradle}'s {@code generateIcons}
     * task draws the same tile into the bundled .icns.
     */
    private static final double ICON_PADDING_FRACTION = 0.10;

    private static final double ICON_RADIUS_FRACTION = 0.18;

    /**
     * Pads and clips the square icon to the Mac icon's tile. {@code java.awt.Taskbar}'s Dock tile
     * (see {@link #setDockIcon}) shows exactly the pixels it is given, so without this a running
     * app would show a plain square where the bundled icon shows a rounded one.
     */
    private static BufferedImage maskToMacTile(BufferedImage source) {
        int size = Math.max(source.getWidth(), source.getHeight());
        double padding = size * ICON_PADDING_FRACTION;
        double content = size - 2 * padding;
        double arc = 2 * size * ICON_RADIUS_FRACTION;

        BufferedImage result = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setClip(new RoundRectangle2D.Double(padding, padding, content, content, arc, arc));
        g.drawImage(
                source,
                (int) Math.round(padding),
                (int) Math.round(padding),
                (int) Math.round(content),
                (int) Math.round(content),
                null);
        g.dispose();
        return result;
    }
}
