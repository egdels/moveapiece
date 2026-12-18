/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece;

import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.TableRow;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import com.github.bhlangonijr.chesslib.Side;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import de.schliweb.moveapiece.databinding.ActivityProgressBinding;
import de.schliweb.moveapiece.endgame.Endgame;
import de.schliweb.moveapiece.endgame.EndgameProgress;
import de.schliweb.moveapiece.puzzle.PuzzleRating;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.TrainingProgress;
import de.schliweb.moveapiece.ui.OpeningNames;
import de.schliweb.moveapiece.ui.SystemBars;

/**
 * The menu's "Progress" page: what the app has kept of the trainee's practice - the puzzle rating
 * and, for each opening and colour, how many of its lines are solid ({@link TrainingProgress}) -
 * and a button each to start over. It only shows and resets; nothing is set here. Reads and writes
 * {@link Settings}; {@link MainActivity} takes a reset over when it comes back to the front.
 * Mirrors the desktop app's {@code ProgressWindow}.
 */
public class ProgressActivity extends AppCompatActivity {

    private static final String STATE_ASKING = "asking";

    private ActivityProgressBinding binding;
    private Settings settings;

    /** The title of the question that is open, or 0: asked again after a rotation. */
    private int asking;

    private androidx.appcompat.app.AlertDialog question;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new Settings(this);
        binding = ActivityProgressBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        SystemBars.applyToolbarScreen(this, binding.toolbar, binding.screenContent);
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        binding.resetPuzzlesButton.setOnClickListener(
                v -> confirm(R.string.progress_reset_puzzles));
        binding.resetOpeningsButton.setOnClickListener(
                v -> confirm(R.string.progress_reset_openings));
        binding.resetEndgamesButton.setOnClickListener(
                v -> confirm(R.string.progress_reset_endgames));
        refresh();
        if (savedInstanceState != null && savedInstanceState.getInt(STATE_ASKING) != 0) {
            confirm(savedInstanceState.getInt(STATE_ASKING));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ASKING, asking);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onDestroy() {
        if (question != null) {
            question.dismiss();
        }
        super.onDestroy();
    }

    private void confirm(int title) {
        asking = title;
        question =
                new MaterialAlertDialogBuilder(this)
                        .setTitle(title)
                        .setMessage(R.string.progress_reset_confirm)
                        .setPositiveButton(
                                R.string.action_ok,
                                (dialog, which) -> {
                                    if (title == R.string.progress_reset_puzzles) {
                                        settings.setPuzzleRating(PuzzleRating.START);
                                    } else if (title == R.string.progress_reset_endgames) {
                                        settings.setEndgameProgress(new EndgameProgress());
                                    } else {
                                        settings.setTrainingProgress(TrainingProgress.EMPTY);
                                    }
                                    refresh();
                                })
                        .setNegativeButton(R.string.action_cancel, null)
                        .setOnDismissListener(
                                dialog -> {
                                    // Not while the page is taken down for a rotation: then the
                                    // question
                                    // is still open and is asked again.
                                    if (!isChangingConfigurations()) {
                                        asking = 0;
                                    }
                                })
                        .show();
    }

    private void refresh() {
        EndgameProgress endgames = settings.getEndgameProgress();
        binding.resetEndgamesButton.setEnabled(!endgames.isEmpty());
        binding.endgamesList.removeAllViews();
        for (Endgame endgame : Endgame.values()) {
            String name = EndgameNames.name(this, endgame);
            boolean done = endgames.isMastered(endgame);
            TextView line = new TextView(this);
            String text = (done ? "✓  " : "–  ") + name;
            line.setText(text);
            line.setContentDescription(
                    done ? getString(R.string.endgame_done_accessible_format, name) : name);
            line.setTextAppearance(
                    com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            line.setPadding(0, 0, 0, Math.round(6 * getResources().getDisplayMetrics().density));
            binding.endgamesList.addView(line);
        }
        PuzzleRating rating = settings.getPuzzleRating();
        binding.puzzleRatingText.setText(
                getString(R.string.progress_puzzle_rating_format, rating.rating()));
        binding.puzzlesPlayedText.setText(
                getString(R.string.progress_puzzles_played_format, rating.played()));
        binding.resetPuzzlesButton.setEnabled(!rating.equals(PuzzleRating.START));

        TrainingProgress progress = settings.getTrainingProgress();
        // What the trainee drills: an opening's variations, or its main line alone.
        boolean variations = settings.getLastGameSetup().variations();
        binding.resetOpeningsButton.setEnabled(!progress.isEmpty());
        binding.openingsTable.removeAllViews();
        String white = getString(R.string.color_white);
        String black = getString(R.string.color_black);
        TableRow heading = row("", white, black, true);
        // Each row below names its colours for TalkBack; the heading would only be read alone.
        heading.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        binding.openingsTable.addView(heading);
        for (OpeningLine opening : OpeningRepository.ALL) {
            String name = OpeningNames.displayName(this, opening);
            String whiteStatus = statusText(progress.summary(opening, Side.WHITE, variations));
            String blackStatus = statusText(progress.summary(opening, Side.BLACK, variations));
            TableRow row = row(name, whiteStatus, blackStatus, false);
            // One item for TalkBack: "Italian Game. White: solid. Black: new."
            row.setContentDescription(
                    getString(
                            R.string.progress_row_description_format,
                            name,
                            white,
                            whiteStatus,
                            black,
                            blackStatus));
            ViewCompat.setScreenReaderFocusable(row, true);
            for (int i = 0; i < row.getChildCount(); i++) {
                row.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            binding.openingsTable.addView(row);
        }
    }

    /** "new", "shaky", "2 of 4" or "solid" for an opening's lines of one colour. */
    private String statusText(TrainingProgress.Summary summary) {
        if (summary.isPartlySolid()) {
            return getString(
                    R.string.progress_status_some_format, summary.solid(), summary.total());
        }
        switch (summary.status()) {
            case NEW:
                return getString(R.string.progress_status_new);
            case SOLID:
                return getString(R.string.progress_status_solid);
            default:
                return getString(R.string.progress_status_shaky);
        }
    }

    private TableRow row(String name, String white, String black, boolean heading) {
        TableRow row = new TableRow(this);
        row.addView(cell(name, heading, 0));
        row.addView(cell(white, heading, 16));
        row.addView(cell(black, heading, 16));
        return row;
    }

    private TextView cell(String text, boolean heading, int startPaddingDp) {
        TextView cell = new TextView(this);
        cell.setText(text);
        cell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        if (heading) {
            cell.setTypeface(cell.getTypeface(), Typeface.BOLD);
        }
        int vertical = dp(6);
        cell.setPadding(dp(startPaddingDp), vertical, 0, vertical);
        return cell;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
