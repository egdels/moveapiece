/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.support;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import de.schliweb.moveapiece.R;

/** The project's pages. They open in the browser or the store: the app itself has no Internet. */
public final class SupportLinks {

    static final String WEBSITE = "https://egdels.github.io/moveapiece/";
    static final String SOURCE_CODE = "https://github.com/egdels/moveapiece";
    static final String ISSUES = SOURCE_CODE + "/issues";

    private static final String PLAY_STORE_PACKAGE = "com.android.vending";

    /** Not the package of this build: a test build has a suffix the store does not know. */
    private static final String LISTING_ID = "de.schliweb.moveapiece";

    private SupportLinks() {}

    static void open(Context context, String url) {
        if (!start(context, new Intent(Intent.ACTION_VIEW, Uri.parse(url)))) {
            Toast.makeText(context, R.string.support_no_app_for_link, Toast.LENGTH_LONG).show();
        }
    }

    /** The app's page in the Play Store app, or on the web without it. */
    public static void openStoreListing(Context context) {
        Intent store =
                new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + LISTING_ID))
                        .setPackage(PLAY_STORE_PACKAGE);
        if (!start(context, store)) {
            open(context, "https://play.google.com/store/apps/details?id=" + LISTING_ID);
        }
    }

    private static boolean start(Context context, Intent intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
