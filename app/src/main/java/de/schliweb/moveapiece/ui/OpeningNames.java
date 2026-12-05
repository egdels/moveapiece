/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ui;

import android.content.Context;
import de.schliweb.moveapiece.R;
import de.schliweb.moveapiece.training.OpeningLine;
import java.util.HashMap;
import java.util.Map;

/**
 * Resolves an {@link OpeningLine}'s platform-agnostic {@link OpeningLine#id()} to a localized
 * display name via this app's Android string resources - the localization side of {@code :core}'s
 * deliberately UI-free opening library.
 */
public final class OpeningNames {

    private static final Map<String, Integer> RES_BY_ID = new HashMap<>();

    static {
        RES_BY_ID.put("ruy_lopez", R.string.opening_ruy_lopez);
        RES_BY_ID.put("italian", R.string.opening_italian);
        RES_BY_ID.put("sicilian_najdorf", R.string.opening_sicilian_najdorf);
        RES_BY_ID.put("queens_gambit_declined", R.string.opening_queens_gambit_declined);
        RES_BY_ID.put("kings_indian", R.string.opening_kings_indian);
        RES_BY_ID.put("french", R.string.opening_french);
        RES_BY_ID.put("caro_kann", R.string.opening_caro_kann);
        RES_BY_ID.put("english", R.string.opening_english);
        RES_BY_ID.put("scandinavian", R.string.opening_scandinavian);
        RES_BY_ID.put("slav", R.string.opening_slav);
        RES_BY_ID.put("nimzo_indian", R.string.opening_nimzo_indian);
        RES_BY_ID.put("gruenfeld", R.string.opening_gruenfeld);
        RES_BY_ID.put("scotch", R.string.opening_scotch);
        RES_BY_ID.put("pirc", R.string.opening_pirc);
        RES_BY_ID.put("london", R.string.opening_london);
        RES_BY_ID.put("vienna", R.string.opening_vienna);
        RES_BY_ID.put("kings_gambit", R.string.opening_kings_gambit);
        RES_BY_ID.put("benoni", R.string.opening_benoni);
        RES_BY_ID.put("catalan", R.string.opening_catalan);
        RES_BY_ID.put("trompowsky", R.string.opening_trompowsky);

        // The variations (OpeningVariations): the name of each next to its opening's.
        RES_BY_ID.put("ruy_lopez:berlin", R.string.opening_ruy_lopez_berlin);
        RES_BY_ID.put("ruy_lopez:open", R.string.opening_ruy_lopez_open);
        RES_BY_ID.put("ruy_lopez:steinitz", R.string.opening_ruy_lopez_steinitz);
        RES_BY_ID.put("ruy_lopez:exchange", R.string.opening_ruy_lopez_exchange);
        RES_BY_ID.put("ruy_lopez:d3", R.string.opening_ruy_lopez_d3);
        RES_BY_ID.put("italian:two_knights", R.string.opening_italian_two_knights);
        RES_BY_ID.put("italian:d6", R.string.opening_italian_d6);
        RES_BY_ID.put("italian:evans", R.string.opening_italian_evans);
        RES_BY_ID.put("italian:center", R.string.opening_italian_center);
        RES_BY_ID.put("sicilian_najdorf:e5", R.string.opening_sicilian_najdorf_e5);
        RES_BY_ID.put("sicilian_najdorf:e6", R.string.opening_sicilian_najdorf_e6);
        RES_BY_ID.put("sicilian_najdorf:ng4", R.string.opening_sicilian_najdorf_ng4);
        RES_BY_ID.put(
                "sicilian_najdorf:english_attack",
                R.string.opening_sicilian_najdorf_english_attack);
        RES_BY_ID.put("sicilian_najdorf:bg5", R.string.opening_sicilian_najdorf_bg5);
        RES_BY_ID.put("sicilian_najdorf:be2", R.string.opening_sicilian_najdorf_be2);
        RES_BY_ID.put(
                "queens_gambit_declined:tarrasch",
                R.string.opening_queens_gambit_declined_tarrasch);
        RES_BY_ID.put(
                "queens_gambit_declined:cambridge_springs",
                R.string.opening_queens_gambit_declined_cambridge_springs);
        RES_BY_ID.put(
                "queens_gambit_declined:exchange",
                R.string.opening_queens_gambit_declined_exchange);
        RES_BY_ID.put("queens_gambit_declined:bf4", R.string.opening_queens_gambit_declined_bf4);
        RES_BY_ID.put("kings_indian:mar_del_plata", R.string.opening_kings_indian_mar_del_plata);
        RES_BY_ID.put("kings_indian:na6", R.string.opening_kings_indian_na6);
        RES_BY_ID.put("kings_indian:nbd7", R.string.opening_kings_indian_nbd7);
        RES_BY_ID.put("kings_indian:classical", R.string.opening_kings_indian_classical);
        RES_BY_ID.put("kings_indian:saemisch", R.string.opening_kings_indian_saemisch);
        RES_BY_ID.put("kings_indian:fianchetto", R.string.opening_kings_indian_fianchetto);
        RES_BY_ID.put("french:winawer", R.string.opening_french_winawer);
        RES_BY_ID.put("french:rubinstein", R.string.opening_french_rubinstein);
        RES_BY_ID.put("french:advance", R.string.opening_french_advance);
        RES_BY_ID.put("french:tarrasch", R.string.opening_french_tarrasch);
        RES_BY_ID.put("french:exchange", R.string.opening_french_exchange);
        RES_BY_ID.put("caro_kann:karpov", R.string.opening_caro_kann_karpov);
        RES_BY_ID.put("caro_kann:tartakower", R.string.opening_caro_kann_tartakower);
        RES_BY_ID.put("caro_kann:advance", R.string.opening_caro_kann_advance);
        RES_BY_ID.put("caro_kann:panov", R.string.opening_caro_kann_panov);
        RES_BY_ID.put("english:symmetrical", R.string.opening_english_symmetrical);
        RES_BY_ID.put("english:bb4", R.string.opening_english_bb4);
        RES_BY_ID.put("english:e3", R.string.opening_english_e3);
        RES_BY_ID.put("english:g3", R.string.opening_english_g3);
        RES_BY_ID.put("scandinavian:qd6", R.string.opening_scandinavian_qd6);
        RES_BY_ID.put("scandinavian:modern", R.string.opening_scandinavian_modern);
        RES_BY_ID.put("scandinavian:nf3", R.string.opening_scandinavian_nf3);
        RES_BY_ID.put("scandinavian:bc4", R.string.opening_scandinavian_bc4);
        RES_BY_ID.put("slav:semi_slav", R.string.opening_slav_semi_slav);
        RES_BY_ID.put("slav:chebanenko", R.string.opening_slav_chebanenko);
        RES_BY_ID.put("slav:exchange", R.string.opening_slav_exchange);
        RES_BY_ID.put("slav:quiet", R.string.opening_slav_quiet);
        RES_BY_ID.put("nimzo_indian:huebner", R.string.opening_nimzo_indian_huebner);
        RES_BY_ID.put("nimzo_indian:b6", R.string.opening_nimzo_indian_b6);
        RES_BY_ID.put("nimzo_indian:classical", R.string.opening_nimzo_indian_classical);
        RES_BY_ID.put("nimzo_indian:saemisch", R.string.opening_nimzo_indian_saemisch);
        RES_BY_ID.put("gruenfeld:rb1_cxd4", R.string.opening_gruenfeld_rb1_cxd4);
        RES_BY_ID.put("gruenfeld:rb1_nc6", R.string.opening_gruenfeld_rb1_nc6);
        RES_BY_ID.put("gruenfeld:exchange", R.string.opening_gruenfeld_exchange);
        RES_BY_ID.put("gruenfeld:russian", R.string.opening_gruenfeld_russian);
        RES_BY_ID.put("gruenfeld:bf4", R.string.opening_gruenfeld_bf4);
        RES_BY_ID.put("scotch:classical", R.string.opening_scotch_classical);
        RES_BY_ID.put("scotch:mieses", R.string.opening_scotch_mieses);
        RES_BY_ID.put("scotch:gambit", R.string.opening_scotch_gambit);
        RES_BY_ID.put("pirc:c5", R.string.opening_pirc_c5);
        RES_BY_ID.put("pirc:classical", R.string.opening_pirc_classical);
        RES_BY_ID.put("pirc:be3", R.string.opening_pirc_be3);
        RES_BY_ID.put("london:c5", R.string.opening_london_c5);
        RES_BY_ID.put("london:g6", R.string.opening_london_g6);
        RES_BY_ID.put("london:nd2", R.string.opening_london_nd2);
        RES_BY_ID.put("london:bxd6", R.string.opening_london_bxd6);
        RES_BY_ID.put("vienna:be7", R.string.opening_vienna_be7);
        RES_BY_ID.put("vienna:nc6", R.string.opening_vienna_nc6);
        RES_BY_ID.put("vienna:bc4", R.string.opening_vienna_bc4);
        RES_BY_ID.put("vienna:g3", R.string.opening_vienna_g3);
        RES_BY_ID.put("kings_gambit:declined", R.string.opening_kings_gambit_declined);
        RES_BY_ID.put("kings_gambit:falkbeer", R.string.opening_kings_gambit_falkbeer);
        RES_BY_ID.put("kings_gambit:modern", R.string.opening_kings_gambit_modern);
        RES_BY_ID.put("kings_gambit:bishops", R.string.opening_kings_gambit_bishops);
        RES_BY_ID.put("kings_gambit:hanstein", R.string.opening_kings_gambit_hanstein);
        RES_BY_ID.put("benoni:re8", R.string.opening_benoni_re8);
        RES_BY_ID.put("benoni:a6", R.string.opening_benoni_a6);
        RES_BY_ID.put("benoni:classical", R.string.opening_benoni_classical);
        RES_BY_ID.put("benoni:fianchetto", R.string.opening_benoni_fianchetto);
        RES_BY_ID.put("benoni:taimanov", R.string.opening_benoni_taimanov);
        RES_BY_ID.put("catalan:open", R.string.opening_catalan_open);
        RES_BY_ID.put("catalan:bb4", R.string.opening_catalan_bb4);
        RES_BY_ID.put("catalan:qc2", R.string.opening_catalan_qc2);
        RES_BY_ID.put("catalan:ne5", R.string.opening_catalan_ne5);
        RES_BY_ID.put("trompowsky:e6", R.string.opening_trompowsky_e6);
        RES_BY_ID.put("trompowsky:d5", R.string.opening_trompowsky_d5);
        RES_BY_ID.put("trompowsky:bh4", R.string.opening_trompowsky_bh4);
        RES_BY_ID.put("trompowsky:d5_advance", R.string.opening_trompowsky_d5_advance);
    }

    private OpeningNames() {}

    /** The opening's name; for a variation the opening's name, a dash and the variation's. */
    public static String displayName(Context context, OpeningLine line) {
        if (!line.isVariation()) {
            return name(context, line.id());
        }
        return name(context, line.openingId()) + " – " + name(context, line.id());
    }

    /**
     * What the line above the board calls the line being drilled: the opening's name, or - once the
     * variation has shown itself - the variation's alone, which the trainee chose the opening of
     * and which keeps that line from wrapping and the board from shifting.
     */
    public static String drillName(Context context, OpeningLine line) {
        return line.isVariation() ? variationName(context, line) : displayName(context, line);
    }

    /** A variation's own name without its opening's; "Main line" for an opening's main line. */
    public static String variationName(Context context, OpeningLine line) {
        return line.isVariation()
                ? name(context, line.id())
                : context.getString(R.string.opening_main_line);
    }

    /**
     * The name of the line with this id alone: an opening's name, or a variation's without its
     * opening's.
     */
    public static String name(Context context, String id) {
        Integer resId = RES_BY_ID.get(id);
        if (resId == null) {
            throw new IllegalStateException("no display name mapped for opening id: " + id);
        }
        return context.getString(resId);
    }
}
