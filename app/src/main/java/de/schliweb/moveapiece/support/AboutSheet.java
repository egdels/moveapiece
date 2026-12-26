/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.support;

import android.app.Activity;
import android.app.Dialog;
import android.content.pm.PackageManager;
import android.view.LayoutInflater;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import de.schliweb.moveapiece.R;
import de.schliweb.moveapiece.databinding.DialogAboutBinding;
import de.schliweb.moveapiece.databinding.ItemSupportRowBinding;
import de.schliweb.moveapiece.ui.DocumentActivity;

/**
 * The "About MoveAPiece" sheet: the ways to support the project, and its papers, which would make
 * the menu too long for a phone. Only its first entry depends on the installation: from Google Play
 * the app can be rated there, all others are asked for a star on GitHub. No donations: the same
 * build has to fit every store, and MoveAPiece is non-commercial.
 */
public final class AboutSheet {

    private AboutSheet() {}

    /**
     * @param onRate runs when the rating is chosen, before the store opens
     */
    public static Dialog show(Activity activity, Runnable onRate) {
        InstallSource source = InstallSource.detect(activity);
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        LayoutInflater inflater = LayoutInflater.from(dialog.getContext());
        DialogAboutBinding content = DialogAboutBinding.inflate(inflater);
        boolean play = source == InstallSource.GOOGLE_PLAY;
        addRow(
                dialog,
                content,
                R.drawable.ic_support_star,
                play ? R.string.support_rate_title : R.string.support_star_title,
                R.string.support_primary_summary,
                () -> {
                    if (play) {
                        onRate.run();
                        SupportLinks.openStoreListing(activity);
                    } else {
                        SupportLinks.open(activity, SupportLinks.SOURCE_CODE);
                    }
                });
        addRow(
                dialog,
                content,
                R.drawable.ic_support_public,
                R.string.support_website_title,
                R.string.support_website_summary,
                () -> SupportLinks.open(activity, SupportLinks.WEBSITE));
        if (play) { // elsewhere the first entry already leads there
            addRow(
                    dialog,
                    content,
                    R.drawable.ic_support_code,
                    R.string.support_source_title,
                    R.string.support_source_summary,
                    () -> SupportLinks.open(activity, SupportLinks.SOURCE_CODE));
        }
        addRow(
                dialog,
                content,
                R.drawable.ic_support_feedback,
                R.string.support_issue_title,
                R.string.support_issue_summary,
                () -> SupportLinks.open(activity, SupportLinks.ISSUES));
        addRow(
                dialog,
                content,
                R.drawable.ic_support_privacy,
                R.string.menu_privacy_policy,
                R.string.about_privacy_summary,
                () -> DocumentActivity.start(activity, DocumentActivity.PRIVACY_POLICY));
        addRow(
                dialog,
                content,
                R.drawable.ic_support_licenses,
                R.string.menu_licenses,
                R.string.about_licenses_summary,
                () -> DocumentActivity.start(activity, DocumentActivity.LICENSES));
        content.supportVersion.setText(versionLine(activity, source));
        dialog.setContentView(content.getRoot());
        // All of it at once, also in landscape, where half open would show the title only.
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.show();
        return dialog;
    }

    private static void addRow(
            Dialog dialog,
            DialogAboutBinding content,
            int icon,
            int title,
            int summary,
            Runnable action) {
        ItemSupportRowBinding row =
                ItemSupportRowBinding.inflate(
                        LayoutInflater.from(dialog.getContext()), content.supportRows, true);
        row.supportRowIcon.setImageResource(icon);
        row.supportRowTitle.setText(title);
        row.supportRowSummary.setText(summary);
        row.getRoot()
                .setOnClickListener(
                        v -> {
                            dialog.dismiss();
                            action.run();
                        });
    }

    private static String versionLine(Activity activity, InstallSource source) {
        String version = "";
        try {
            version =
                    activity.getPackageManager()
                            .getPackageInfo(activity.getPackageName(), 0)
                            .versionName;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            // Then the line names no number.
        }
        return source.storeName() == null
                ? activity.getString(R.string.support_version_format, version)
                : activity.getString(
                        R.string.support_version_from_format, version, source.storeName());
    }
}
