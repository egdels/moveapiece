/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece;

import android.content.Context;
import de.schliweb.moveapiece.endgame.Endgame;

/** The endgames' names as the screens show them. */
final class EndgameNames {
    private EndgameNames() {}

    static String name(Context context, Endgame endgame) {
        return context.getString(nameRes(endgame));
    }

    private static int nameRes(Endgame endgame) {
        switch (endgame) {
            case QUEEN_MATE:
                return R.string.endgame_kq_k;
            case ROOK_MATE:
                return R.string.endgame_kr_k;
            case PAWN_WIN:
                return R.string.endgame_kp_k_win;
            case PAWN_HOLD:
                return R.string.endgame_kp_k_hold;
            case QUEEN_VS_PAWN_WIN:
                return R.string.endgame_kq_kp_win;
            case QUEEN_VS_PAWN_HOLD:
                return R.string.endgame_kq_kp_hold;
            case LUCENA:
                return R.string.endgame_lucena;
            case PHILIDOR:
                return R.string.endgame_philidor;
            case BISHOPS_MATE:
                return R.string.endgame_kbb_k;
            default:
                return R.string.endgame_kbn_k;
        }
    }
}
