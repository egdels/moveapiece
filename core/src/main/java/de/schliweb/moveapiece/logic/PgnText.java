/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.logic;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Turns the bytes and text of a PGN file into what chesslib's parser reads reliably: the right
 * character set, plain line ends, and of a game only what belongs to it (see {@link #prepareGame}).
 */
public final class PgnText {

    private static final Pattern TAG_LINE = Pattern.compile("^\\s*\\[\\w+\\s+\".*\"\\s*]\\s*$");
    private static final Pattern RESULT_AT_END = Pattern.compile("(1-0|0-1|1/2-1/2|\\*)\\s*$");
    private static final Pattern CASTLE_LONG = Pattern.compile("(?<![\\w-])0-0-0(?![\\w-])");
    private static final Pattern CASTLE_SHORT = Pattern.compile("(?<![\\w-])0-0(?![\\w-])");

    private PgnText() {}

    /**
     * Decodes the bytes of a PGN file: UTF-8 (with or without a byte order mark), UTF-16 with a
     * byte order mark (or without one, recognised by its zero bytes), and otherwise - bytes that
     * are no valid UTF-8, as in many older files - Windows-1252, the superset of ISO-8859-1 that
     * such files mostly are.
     */
    public static String decode(byte[] bytes) {
        int n = bytes.length;
        if (n >= 3
                && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF) {
            return new String(bytes, 3, n - 3, StandardCharsets.UTF_8);
        }
        if (n >= 2 && (bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF) {
            return new String(bytes, 2, n - 2, StandardCharsets.UTF_16BE);
        }
        if (n >= 2 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xFE) {
            return new String(bytes, 2, n - 2, StandardCharsets.UTF_16LE);
        }
        Charset utf16 = utf16WithoutBom(bytes);
        if (utf16 != null) {
            return new String(bytes, utf16);
        }
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException notUtf8) {
            return new String(bytes, singleByteCharset());
        }
    }

    /** UTF-16 text without a byte order mark: mostly ASCII, so every other byte is zero. */
    private static Charset utf16WithoutBom(byte[] bytes) {
        int pairs = Math.min(bytes.length / 2, 512);
        if (pairs < 2) {
            return null;
        }
        int zeroEven = 0;
        int zeroOdd = 0;
        for (int i = 0; i < pairs * 2; i += 2) {
            if (bytes[i] == 0) {
                zeroEven++;
            }
            if (bytes[i + 1] == 0) {
                zeroOdd++;
            }
        }
        if (zeroEven * 10 >= pairs * 9 && zeroOdd == 0) {
            return StandardCharsets.UTF_16BE;
        }
        if (zeroOdd * 10 >= pairs * 9 && zeroEven == 0) {
            return StandardCharsets.UTF_16LE;
        }
        return null;
    }

    private static Charset singleByteCharset() {
        try {
            return Charset.forName("windows-1252");
        } catch (RuntimeException unsupported) {
            return StandardCharsets.ISO_8859_1;
        }
    }

    /** Unix line ends, also for Windows and classic Mac files, and no byte order mark. */
    public static String normalizeLineEnds(String text) {
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        return normalized.startsWith("﻿") ? normalized.substring(1) : normalized;
    }

    /** Whether {@code line} is a tag pair such as {@code [White "Alice"]}. */
    static boolean isTagLine(String line) {
        return TAG_LINE.matcher(line).matches();
    }

    /**
     * One game's text as chesslib reads it: without '%' escape lines and without free text before
     * its first tag; castling written with zeros ("0-0") as with the letter O; and with a result
     * token at the end of the movetext, which chesslib needs to parse the moves at all.
     */
    static String prepareGame(String gameText) {
        String[] lines = normalizeLineEnds(gameText).split("\n", -1);
        boolean hasTag = false;
        for (String line : lines) {
            if (isTagLine(line)) {
                hasTag = true;
                break;
            }
        }
        List<String> kept = new ArrayList<>();
        boolean tagSeen = false;
        String lastMovetext = null;
        for (String line : lines) {
            if (line.startsWith("%")) {
                continue;
            }
            if (isTagLine(line)) {
                tagSeen = true;
                kept.add(line);
                continue;
            }
            if (hasTag && !tagSeen) {
                continue; // text before the first tag
            }
            String movetext =
                    CASTLE_SHORT
                            .matcher(CASTLE_LONG.matcher(line).replaceAll("O-O-O"))
                            .replaceAll("O-O");
            kept.add(movetext);
            if (!movetext.isBlank()) {
                lastMovetext = movetext;
            }
        }
        if (lastMovetext == null || !RESULT_AT_END.matcher(lastMovetext).find()) {
            kept.add("");
            kept.add("*");
        }
        return String.join("\n", kept) + "\n";
    }
}
