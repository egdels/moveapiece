/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.desktop;

import static org.junit.Assert.assertEquals;

import de.schliweb.moveapiece.analysis.MoveQuality;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;
import org.junit.Test;

/** The piece letters of a language in shown moves, and the counts of the analysis report. */
public class LocalNotationTest {

    @Test
    public void san_replacesEveryPieceLetter_andLeavesTheRest() {
        assertEquals("Sf3", LocalNotation.san("Nf3", "KDTLS"));
        assertEquals("exd8=D+", LocalNotation.san("exd8=Q+", "KDTLS"));
        assertEquals("O-O-O", LocalNotation.san("O-O-O", "KDTLS"));
        assertEquals(
                "1. e4 e5 2. Sf3 Sc6 3. Lb5",
                LocalNotation.san("1. e4 e5 2. Nf3 Nc6 3. Bb5", "KDTLS"));
        assertEquals("Txe8#", LocalNotation.san("Rxe8#", "KDTLS"));
        assertEquals("Fb5", LocalNotation.san("Bb5", "RDTFC"));
    }

    @Test
    public void san_keepsTheEnglishLetters_whenTheLanguagesAreNotFive() {
        assertEquals("Nf3", LocalNotation.san("Nf3", ""));
    }

    @Test
    public void promotionChoice_takesTheLanguagesLettersAndTheEnglishOnes() {
        assertEquals(0, LocalNotation.promotionChoice("d", "KDTLS"));
        assertEquals(1, LocalNotation.promotionChoice("T", "KDTLS"));
        assertEquals(2, LocalNotation.promotionChoice("l", "KDTLS"));
        assertEquals(3, LocalNotation.promotionChoice("s", "KDTLS"));
        assertEquals(0, LocalNotation.promotionChoice("q", "KDTLS"));
        assertEquals(3, LocalNotation.promotionChoice("n", "KDTLS"));
        assertEquals(3, LocalNotation.promotionChoice("p", "KDTLP"));
        // French: "r" is the king (roi), no promotion piece - the English rook then.
        assertEquals(1, LocalNotation.promotionChoice("r", "RDTFC"));
        assertEquals(2, LocalNotation.promotionChoice("f", "RDTFC"));
        assertEquals(-1, LocalNotation.promotionChoice("k", "KQRBN"));
        assertEquals(-1, LocalNotation.promotionChoice("x", "KQRBN"));
        assertEquals(-1, LocalNotation.promotionChoice("", "KQRBN"));
    }

    @Test
    public void pawns_thatRoundToZeroHaveNoSign() {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            assertEquals("0,0", LocalNotation.signedPawns(-0.04));
            assertEquals("0,0", LocalNotation.pawns(-0.04));
            assertEquals("+0,4", LocalNotation.signedPawns(0.4));
            assertEquals("0,0", LocalNotation.whiteScore(-4, true));
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    public void whiteScore_isFromWhitesSide_andWritesMatesAsMoves() {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.ROOT);
        try {
            assertEquals("+1.2", LocalNotation.whiteScore(120, true));
            assertEquals("-1.2", LocalNotation.whiteScore(120, false));
            assertEquals("#3", LocalNotation.whiteScore(MoveQuality.mateToCp(3), true));
            assertEquals("-#3", LocalNotation.whiteScore(MoveQuality.mateToCp(3), false));
            assertEquals("#2", LocalNotation.whiteScore(MoveQuality.mateToCp(-2), false));
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    public void counts_readInTheNumberOfEveryLanguage() throws IOException {
        assertEquals("0 mistakes", count("", "analysis_mistakes", 0));
        assertEquals("1 mistake", count("", "analysis_mistakes", 1));
        assertEquals("2 mistakes", count("", "analysis_mistakes", 2));
        assertEquals("1 Ungenauigkeit", count("_de", "analysis_inaccuracies", 1));
        assertEquals("3 Ungenauigkeiten", count("_de", "analysis_inaccuracies", 3));
        assertEquals("2 Fehler", count("_de", "analysis_mistakes", 2));
        assertEquals("0 gaffe", count("_fr", "analysis_blunders", 0));
        assertEquals("1 gaffe", count("_fr", "analysis_blunders", 1));
        assertEquals("2 gaffes", count("_fr", "analysis_blunders", 2));
        assertEquals("1 error garrafal", count("_es", "analysis_blunders", 1));
        assertEquals("2 errori gravi", count("_it", "analysis_blunders", 2));
        assertEquals("1 fout", count("_nl", "analysis_mistakes", 1));
        for (String bundle : new String[] {"", "_de", "_fr", "_es", "_it", "_nl"}) {
            for (String key :
                    new String[] {
                        "analysis_inaccuracies", "analysis_mistakes", "analysis_blunders"
                    }) {
                for (int n = 0; n <= 12; n++) {
                    String text = count(bundle, key, n);
                    assertEquals(key + bundle + " " + n, true, text.startsWith(n + " "));
                }
            }
        }
    }

    private static String count(String bundle, String key, int n) throws IOException {
        Properties properties = new Properties();
        try (InputStream in =
                LocalNotationTest.class.getResourceAsStream(
                        "i18n/Messages" + bundle + ".properties")) {
            if (in == null) {
                throw new IOException("Missing Messages" + bundle + ".properties");
            }
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return new MessageFormat(properties.getProperty(key), Locale.ROOT).format(new Object[] {n});
    }
}
