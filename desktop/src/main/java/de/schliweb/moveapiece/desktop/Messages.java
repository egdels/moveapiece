/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * Localized UI strings, driven by the JVM's default locale (i.e. the host OS locale) exactly like
 * the Android app follows the device locale - no in-app language picker on either platform. Backed
 * by {@code i18n/Messages.properties} (English default) plus {@code _de}, {@code _fr}, {@code _es},
 * {@code _it}, {@code _nl} variants, matching the Android app's six locales (see the {@code
 * strings.xml} files under {@code app/src/main/res}, which several keys here are copied from
 * verbatim for parity).
 */
final class Messages {

    static final String BUNDLE_NAME = "de.schliweb.moveapiece.desktop.i18n.Messages";

    private static final ResourceBundle BUNDLE =
            ResourceBundle.getBundle(BUNDLE_NAME, Locale.getDefault());

    private Messages() {}

    /**
     * Plain lookup, no placeholder substitution - safe for strings containing literal
     * apostrophes/braces.
     */
    static String get(String key) {
        return BUNDLE.getString(key);
    }

    /** The strings in the language the app runs in, for a trial run's matching of texts. */
    static ResourceBundle bundle() {
        return BUNDLE;
    }

    private static final ResourceBundle ENGLISH =
            ResourceBundle.getBundle(
                    "de.schliweb.moveapiece.desktop.i18n.Messages",
                    Locale.ROOT,
                    ResourceBundle.Control.getNoFallbackControl(
                            ResourceBundle.Control.FORMAT_PROPERTIES));

    /** The English text, whatever the language: for searches that find English names too. */
    static String english(String key) {
        return ENGLISH.getString(key);
    }

    /**
     * Lookup with {0}/{1}/... placeholder substitution via {@link MessageFormat}. Arguments are
     * stringified first so a plain {0} placeholder never triggers MessageFormat's locale-sensitive
     * default Number formatting (which would e.g. turn an Elo rating of 2200 into "2.200"/"2,200"
     * depending on locale) - every argument here is meant to be substituted verbatim, never
     * grouped/localized.
     */
    static String get(String key, Object... args) {
        Object[] stringArgs = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            stringArgs[i] = String.valueOf(args[i]);
        }
        return MessageFormat.format(BUNDLE.getString(key), stringArgs);
    }

    /**
     * A count with its word in the right number ("1 mistake", "2 mistakes"): the text under {@code
     * key} gets {@code count} as a number, so it can choose its words with a choice format such as
     * {@code {0,choice,0#{0} mistakes|1#{0} mistake|1<{0} mistakes}} - each language with its own
     * rule (French writes 0 in the singular, German "Fehler" either way).
     *
     * @param number a second number for the text's {1}, written without grouping like a rating
     */
    static String count(String key, int count, int number) {
        return new MessageFormat(BUNDLE.getString(key), Locale.getDefault())
                .format(new Object[] {count, String.valueOf(number)});
    }

    /** {@link #count(String, int, int)} for a text with the count alone. */
    static String count(String key, int count) {
        return new MessageFormat(BUNDLE.getString(key), Locale.getDefault())
                .format(new Object[] {count});
    }
}
