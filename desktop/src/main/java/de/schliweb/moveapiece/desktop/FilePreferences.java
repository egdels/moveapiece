/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.TreeSet;
import java.util.prefs.AbstractPreferences;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * {@link Preferences} kept in one properties file instead of the platform's store, for a trial run
 * (see {@link Trial}): the same API, so {@link Settings} works unchanged, while nothing of the
 * player's own preferences is read or written.
 *
 * <p>Every value is one line {@code <node path>\t<key>=<value>}, for example {@code
 * /de/schliweb/moveapiece/desktop\tengineElo=2200}. Each change is written to the file at once (a
 * trial may be stopped at any moment), through a temporary file and a move, so the file is never
 * half written. A node without values is not kept, as nodes of the platform's store are only kept
 * once they hold something.
 */
final class FilePreferences extends AbstractPreferences {

    /** The whole tree's values and the file they live in; every node of a tree shares one. */
    private static final class Store {
        private final Path file;
        private final Properties values = new Properties();

        Store(Path file) {
            this.file = file;
            if (Files.isRegularFile(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    values.load(in);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }

        synchronized String get(String path, String key) {
            return values.getProperty(path + SEPARATOR + key);
        }

        synchronized void put(String path, String key, String value) {
            values.setProperty(path + SEPARATOR + key, value);
            save();
        }

        synchronized void remove(String path, String key) {
            if (values.remove(path + SEPARATOR + key) != null) {
                save();
            }
        }

        synchronized String[] keys(String path) {
            TreeSet<String> keys = new TreeSet<>();
            String prefix = path + SEPARATOR;
            for (String name : values.stringPropertyNames()) {
                if (name.startsWith(prefix)) {
                    keys.add(name.substring(prefix.length()));
                }
            }
            return keys.toArray(new String[0]);
        }

        /** The names of the nodes right below {@code path} that hold values themselves or below. */
        synchronized String[] children(String path) {
            TreeSet<String> children = new TreeSet<>();
            String prefix = path.equals("/") ? "/" : path + "/";
            for (String name : values.stringPropertyNames()) {
                String nodePath = name.substring(0, name.indexOf(SEPARATOR));
                if (nodePath.startsWith(prefix) && nodePath.length() > prefix.length()) {
                    String rest = nodePath.substring(prefix.length());
                    int slash = rest.indexOf('/');
                    children.add(slash < 0 ? rest : rest.substring(0, slash));
                }
            }
            return children.toArray(new String[0]);
        }

        /** Forgets the node at {@code path} and everything below it. */
        synchronized void removeNode(String path) {
            String own = path + SEPARATOR;
            String below = path + "/";
            boolean changed =
                    values.keySet()
                            .removeIf(
                                    name ->
                                            ((String) name).startsWith(own)
                                                    || ((String) name).startsWith(below));
            if (changed) {
                save();
            }
        }

        private void save() {
            try {
                Path folder = file.toAbsolutePath().getParent();
                Files.createDirectories(folder);
                Path temporary = Files.createTempFile(folder, "preferences", ".tmp");
                try (OutputStream out = Files.newOutputStream(temporary)) {
                    values.store(out, "MoveAPiece trial preferences");
                }
                try {
                    Files.move(
                            temporary,
                            file,
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    /** Between a node's path and a key: neither node names nor the app's keys contain a tab. */
    private static final char SEPARATOR = '\t';

    private final Store store;

    private FilePreferences(FilePreferences parent, String name, Store store) {
        super(parent, name);
        this.store = store;
    }

    /** The root node of the tree kept in {@code file}, read from it if it exists. */
    static Preferences root(Path file) {
        return new FilePreferences(null, "", new Store(file));
    }

    @Override
    protected void putSpi(String key, String value) {
        store.put(absolutePath(), key, value);
    }

    @Override
    protected String getSpi(String key) {
        return store.get(absolutePath(), key);
    }

    @Override
    protected void removeSpi(String key) {
        store.remove(absolutePath(), key);
    }

    @Override
    protected void removeNodeSpi() {
        store.removeNode(absolutePath());
    }

    @Override
    protected String[] keysSpi() {
        return store.keys(absolutePath());
    }

    @Override
    protected String[] childrenNamesSpi() {
        return store.children(absolutePath());
    }

    @Override
    protected AbstractPreferences childSpi(String name) {
        return new FilePreferences(this, name, store);
    }

    /** Nothing to do: every change is in the file already. */
    @Override
    protected void syncSpi() throws BackingStoreException {}

    /** Nothing to do: every change is in the file already. */
    @Override
    protected void flushSpi() throws BackingStoreException {}
}
