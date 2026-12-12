/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece;

import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.Test;

/**
 * Every view of a layout must also be in its landscape variant: view binding makes a view that one
 * variant lacks nullable, and code written against the portrait layout then fails only in landscape
 * (the New Game dialog once did so for the clock).
 */
public class LayoutVariantsTest {

    private static final Path RES = Paths.get("src", "main", "res");
    private static final Pattern ID = Pattern.compile("@\\+id/(\\w+)");

    @Test
    public void landscapeLayouts_haveEveryViewOfThePortraitOnes() throws IOException {
        Path land = RES.resolve("layout-land");
        assertTrue("run from the app module: " + land.toAbsolutePath(), Files.isDirectory(land));
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(land)) {
            for (Path landFile :
                    files.filter(f -> f.toString().endsWith(".xml")).collect(Collectors.toList())) {
                Path portrait = RES.resolve("layout").resolve(landFile.getFileName());
                if (!Files.exists(portrait)) {
                    continue;
                }
                Set<String> lacking = ids(portrait);
                lacking.removeAll(ids(landFile));
                if (!lacking.isEmpty()) {
                    missing.add(landFile.getFileName() + " lacks " + lacking);
                }
            }
        }
        assertTrue(String.join("; ", missing), missing.isEmpty());
    }

    private static Set<String> ids(Path layout) throws IOException {
        Set<String> ids = new TreeSet<>();
        Matcher m = ID.matcher(new String(Files.readAllBytes(layout), StandardCharsets.UTF_8));
        while (m.find()) {
            ids.add(m.group(1));
        }
        return ids;
    }
}
