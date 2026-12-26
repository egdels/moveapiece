/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.support;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RatingHintTest {

    private static final long NOW = 1_800_000_000_000L;
    private static final long OLD_ENOUGH = NOW - RatingHint.REQUIRED_AGE_MS;
    private static final int ENOUGH = RatingHint.REQUIRED_SUCCESSES;

    @Test
    public void due_fromGooglePlay_afterEnoughDaysAndSuccesses() {
        assertTrue(RatingHint.isDue(InstallSource.GOOGLE_PLAY, OLD_ENOUGH, NOW, ENOUGH, false));
    }

    @Test
    public void notDue_outsideGooglePlay() {
        assertFalse(RatingHint.isDue(InstallSource.FDROID, OLD_ENOUGH, NOW, ENOUGH, false));
        assertFalse(RatingHint.isDue(InstallSource.OTHER, OLD_ENOUGH, NOW, ENOUGH, false));
    }

    @Test
    public void notDue_tooEarly() {
        assertFalse(
                RatingHint.isDue(InstallSource.GOOGLE_PLAY, OLD_ENOUGH, NOW, ENOUGH - 1, false));
        assertFalse(
                RatingHint.isDue(InstallSource.GOOGLE_PLAY, OLD_ENOUGH + 1, NOW, ENOUGH, false));
    }

    @Test
    public void notDue_withUnknownInstallTime() {
        assertFalse(RatingHint.isDue(InstallSource.GOOGLE_PLAY, 0, NOW, ENOUGH, false));
    }

    @Test
    public void notDue_onceShown() {
        assertFalse(RatingHint.isDue(InstallSource.GOOGLE_PLAY, OLD_ENOUGH, NOW, ENOUGH, true));
    }

    @Test
    public void installers_mapToTheirSource() {
        assertEquals(InstallSource.GOOGLE_PLAY, InstallSource.fromInstaller("com.android.vending"));
        assertEquals(InstallSource.FDROID, InstallSource.fromInstaller("org.fdroid.fdroid"));
        assertEquals(InstallSource.FDROID, InstallSource.fromInstaller("org.fdroid.basic"));
        assertEquals(
                InstallSource.OTHER,
                InstallSource.fromInstaller("com.google.android.packageinstaller"));
        assertEquals(InstallSource.OTHER, InstallSource.fromInstaller(null));
    }
}
