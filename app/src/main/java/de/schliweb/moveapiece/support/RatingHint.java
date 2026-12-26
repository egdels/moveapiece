/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.support;

import android.content.Context;
import android.content.pm.PackageManager;
import java.util.concurrent.TimeUnit;

/**
 * When the main screen may ask for a rating on Google Play: once ever, only in an installation from
 * there, and only after the app has proven useful - some days since it was installed and a number
 * of games won, puzzles solved, endgames done and opening lines finished.
 */
public final class RatingHint {

    /** Successes before the hint; {@code Settings} counts no further than this. */
    public static final int REQUIRED_SUCCESSES = 10;

    static final long REQUIRED_AGE_MS = TimeUnit.DAYS.toMillis(7);

    private RatingHint() {}

    public static boolean isDue(Context context, int successes, boolean shownBefore) {
        // The cheap questions first: this is asked after every success.
        return !shownBefore
                && successes >= REQUIRED_SUCCESSES
                && isDue(
                        InstallSource.detect(context),
                        firstInstallTime(context),
                        System.currentTimeMillis(),
                        successes,
                        false);
    }

    /** The rule itself. {@code firstInstallTime} is 0 if unknown. */
    static boolean isDue(
            InstallSource source,
            long firstInstallTime,
            long now,
            int successes,
            boolean shownBefore) {
        return source == InstallSource.GOOGLE_PLAY
                && !shownBefore
                && successes >= REQUIRED_SUCCESSES
                && firstInstallTime > 0
                && now - firstInstallTime >= REQUIRED_AGE_MS;
    }

    private static long firstInstallTime(Context context) {
        try {
            return context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0)
                    .firstInstallTime;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return 0;
        }
    }
}
