/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import static org.junit.Assert.assertEquals;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

/** The character sets a PGN file comes in. */
public class PgnTextTest {

    private static final String TEXT = "[White \"Müller\"]\n\n1. e4 *\n";

    @Test
    public void decode_utf8WithAndWithoutByteOrderMark() {
        byte[] plain = TEXT.getBytes(StandardCharsets.UTF_8);
        assertEquals(TEXT, PgnText.decode(plain));
        byte[] withBom = new byte[plain.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(plain, 0, withBom, 3, plain.length);
        assertEquals(TEXT, PgnText.decode(withBom));
    }

    @Test
    public void decode_utf16WithAndWithoutByteOrderMark() {
        // Java's UTF_16 writes a big-endian byte order mark.
        assertEquals(TEXT, PgnText.decode(TEXT.getBytes(StandardCharsets.UTF_16)));
        byte[] le = TEXT.getBytes(StandardCharsets.UTF_16LE);
        byte[] leWithBom = new byte[le.length + 2];
        leWithBom[0] = (byte) 0xFF;
        leWithBom[1] = (byte) 0xFE;
        System.arraycopy(le, 0, leWithBom, 2, le.length);
        assertEquals(TEXT, PgnText.decode(leWithBom));
        assertEquals(TEXT, PgnText.decode(le));
        assertEquals(TEXT, PgnText.decode(TEXT.getBytes(StandardCharsets.UTF_16BE)));
    }

    @Test
    public void decode_latin1AndWindows1252WhenNotUtf8() {
        assertEquals(TEXT, PgnText.decode(TEXT.getBytes(StandardCharsets.ISO_8859_1)));
        String quoted = "[Event \"„Open“\"]\n";
        assertEquals(quoted, PgnText.decode(quoted.getBytes(Charset.forName("windows-1252"))));
    }

    @Test
    public void decodedLatin1Pgn_importsWithItsNames() {
        ChessGame game = new ChessGame();
        game.loadPgn(PgnText.decode(TEXT.getBytes(StandardCharsets.ISO_8859_1)));
        assertEquals("Müller", game.pgnTags().get("White"));
    }
}
