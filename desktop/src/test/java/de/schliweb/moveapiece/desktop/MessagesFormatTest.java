/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * The six message bundles as {@link java.text.MessageFormat} reads them: a text with placeholders
 * must write an apostrophe twice - a single one swallows the placeholders after it, which then show
 * as "{0}" - and has the same placeholders in every language.
 */
public class MessagesFormatTest {

    private static final String[] BUNDLES = {"", "_de", "_fr", "_es", "_it", "_nl"};
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d)\\}");
    private static final Pattern LONE_APOSTROPHE = Pattern.compile("(?<!')'(?!')");

    @Test
    public void textsWithPlaceholders_writeEveryApostropheTwice() throws IOException {
        for (String bundle : BUNDLES) {
            Properties messages = load(bundle);
            for (String key : messages.stringPropertyNames()) {
                String text = messages.getProperty(key);
                if (PLACEHOLDER.matcher(text).find()) {
                    assertFalse(
                            key + " in Messages" + bundle + ": " + text,
                            LONE_APOSTROPHE.matcher(text).find());
                }
            }
        }
    }

    @Test
    public void everyLanguage_hasTheKeysAndPlaceholdersOfTheEnglishText() throws IOException {
        Properties english = load("");
        for (String bundle : BUNDLES) {
            Properties messages = load(bundle);
            assertEquals(
                    "keys of Messages" + bundle,
                    new TreeSet<>(english.stringPropertyNames()),
                    new TreeSet<>(messages.stringPropertyNames()));
            for (String key : english.stringPropertyNames()) {
                String text = messages.getProperty(key);
                assertNotNull(key + " in Messages" + bundle, text);
                assertEquals(
                        key + " in Messages" + bundle,
                        placeholders(english.getProperty(key)),
                        placeholders(text));
            }
        }
    }

    private static Set<String> placeholders(String text) {
        Set<String> found = new TreeSet<>();
        Matcher matcher = PLACEHOLDER.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }

    private static Properties load(String bundle) throws IOException {
        Properties properties = new Properties();
        try (InputStream in =
                MessagesFormatTest.class.getResourceAsStream(
                        "i18n/Messages" + bundle + ".properties")) {
            if (in == null) {
                throw new IOException("Missing Messages" + bundle + ".properties");
            }
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
