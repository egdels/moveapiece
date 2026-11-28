/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.junit.Test;

/** Every opening and every variation of the trainer has a name in each of the six languages. */
public class OpeningNamesTest {

    private static final String[] BUNDLES = {"", "_de", "_fr", "_es", "_it", "_nl"};

    @Test
    public void everyLineOfTheLibrary_isNamedInEveryLanguage() throws IOException {
        for (String bundle : BUNDLES) {
            Properties messages = load(bundle);
            for (OpeningLine opening : OpeningRepository.ALL) {
                for (OpeningLine line : OpeningVariations.library(opening)) {
                    String key = "opening_" + line.id().replace(':', '_');
                    String name = messages.getProperty(key);
                    assertTrue(key + " in Messages" + bundle, name != null);
                    assertFalse(key + " in Messages" + bundle, name.isBlank());
                }
            }
            assertTrue(messages.getProperty("opening_main_line") != null);
            assertTrue(messages.getProperty("opening_variation_label") != null);
        }
    }

    @Test
    public void variation_isNamedAfterItsOpening() {
        OpeningLine italian = OpeningRepository.byId("italian");
        OpeningLine evans = OpeningRepository.byId("italian:evans");
        assertEquals(
                OpeningNames.displayName(italian) + " – " + OpeningNames.variationName(evans),
                OpeningNames.displayName(evans));
        assertEquals(Messages.get("opening_main_line"), OpeningNames.variationName(italian));
    }

    private static Properties load(String bundle) throws IOException {
        Properties properties = new Properties();
        try (InputStream in =
                OpeningNamesTest.class.getResourceAsStream(
                        "i18n/Messages" + bundle + ".properties")) {
            if (in == null) {
                throw new IOException("Missing Messages" + bundle + ".properties");
            }
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
