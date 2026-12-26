/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.support;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

/**
 * Where this installation came from. The same build is published on Google Play, on F-Droid and as
 * an APK on GitHub; only an installation from Google Play can be rated there, all others are asked
 * for a star on GitHub instead.
 */
public enum InstallSource {
    GOOGLE_PLAY("Google Play"),
    FDROID("F-Droid"),
    /** An APK installed by hand, another store, or unknown. */
    OTHER(null);

    private static final String PLAY_STORE_PACKAGE = "com.android.vending";
    private static final String FDROID_PACKAGE_PREFIX = "org.fdroid.";

    private final String storeName;

    InstallSource(String storeName) {
        this.storeName = storeName;
    }

    /** The name of the store, or null for {@link #OTHER}. */
    public String storeName() {
        return storeName;
    }

    /** The source for the package name of the installer (null: unknown). */
    static InstallSource fromInstaller(String installerPackage) {
        if (PLAY_STORE_PACKAGE.equals(installerPackage)) {
            return GOOGLE_PLAY;
        }
        return installerPackage != null && installerPackage.startsWith(FDROID_PACKAGE_PREFIX)
                ? FDROID
                : OTHER;
    }

    @SuppressWarnings("deprecation") // getInstallerPackageName: the only way before Android 11
    public static InstallSource detect(Context context) {
        PackageManager packages = context.getPackageManager();
        String name = context.getPackageName();
        try {
            return fromInstaller(
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                            ? packages.getInstallSourceInfo(name).getInstallingPackageName()
                            : packages.getInstallerPackageName(name));
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return OTHER;
        }
    }
}
