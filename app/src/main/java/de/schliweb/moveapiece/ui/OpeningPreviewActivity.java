/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import androidx.appcompat.app.AppCompatActivity;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import de.schliweb.moveapiece.R;
import de.schliweb.moveapiece.databinding.ActivityOpeningPreviewBinding;
import de.schliweb.moveapiece.logic.ChessGame;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningLinePlayer;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Read-only step-through viewer for a single {@link OpeningLine}: a non-interactive board plus
 * Previous/Next controls, backed by {@link OpeningLinePlayer}. Reached from {@link
 * OpeningLibraryActivity}.
 */
public class OpeningPreviewActivity extends AppCompatActivity {

    public static final String EXTRA_OPENING_ID = "opening_id";
    private static final String STATE_PLY = "ply";
    private static final String STATE_LINE = "line";

    private ActivityOpeningPreviewBinding binding;
    private OpeningLinePlayer player;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // An opening's id, or a variation's: then the opening is shown on that variation.
        String openingId = getIntent().getStringExtra(EXTRA_OPENING_ID);
        OpeningLine requested = openingId == null ? null : OpeningRepository.byId(openingId);
        if (requested == null) {
            finish();
            return;
        }
        OpeningLine opening = OpeningVariations.openingOf(requested);
        // The opening's variations, the main line first; a rotation keeps the one being shown.
        List<OpeningLine> lines = OpeningVariations.library(opening);
        String savedLineId =
                savedInstanceState == null
                        ? requested.id()
                        : savedInstanceState.getString(STATE_LINE);
        OpeningLine line = opening;
        for (OpeningLine candidate : lines) {
            if (candidate.id().equals(savedLineId)) {
                line = candidate;
            }
        }

        binding = ActivityOpeningPreviewBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        SystemBars.applyToolbarScreen(this, binding.toolbar, binding.screenContent);
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        setTitle(OpeningNames.displayName(this, opening));

        player = new OpeningLinePlayer(line);
        // Unlike MainActivity, this Activity declares no configChanges, so a
        // rotation destroys and recreates it; without this it would silently
        // jump back to the start of the line every time the device rotates.
        if (savedInstanceState != null) {
            int savedPly = savedInstanceState.getInt(STATE_PLY, 0);
            while (player.ply() < savedPly && player.hasNext()) {
                player.next();
            }
        }
        binding.previewBoardView.setInteractive(false);
        binding.moveListText.setText(fullSan(line));

        List<String> variationNames = new ArrayList<>();
        for (OpeningLine candidate : lines) {
            variationNames.add(libraryName(opening, candidate));
        }
        ArrayAdapter<String> variationAdapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, variationNames);
        variationAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.variationSpinner.setAdapter(variationAdapter);
        binding.variationSpinner.setSelection(lines.indexOf(line));
        binding.variationSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parent, View view, int position, long id) {
                        OpeningLine chosen = lines.get(position);
                        if (chosen == player.line()) {
                            return; // the spinner reporting its initial selection
                        }
                        // Stays on the position as far as the two lines agree.
                        player = new OpeningLinePlayer(chosen, player);
                        binding.moveListText.setText(fullSan(chosen));
                        refresh();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {}
                });

        binding.previousButton.setOnClickListener(
                v -> {
                    player.previous();
                    refresh();
                });
        binding.nextButton.setOnClickListener(
                v -> {
                    player.next();
                    refresh();
                });

        refresh();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_PLY, player.ply());
        outState.putString(STATE_LINE, player.line().id());
    }

    /**
     * A line's name in the variation list, with the colour whose trainee drills it: the library
     * shows the lines met with White and those met with Black side by side. A main line no colour
     * drills on its own (the Najdorf's, which stops at 5...a6) is called what it is: the opening's
     * moves only.
     */
    private String libraryName(OpeningLine opening, OpeningLine line) {
        Set<Side> sides = OpeningVariations.librarySides(opening, line);
        if (sides.isEmpty()) {
            return getString(
                    line == opening
                            ? R.string.library_opening_moves_only
                            : R.string.opening_main_line);
        }
        int side;
        if (sides.size() == 2) {
            side = R.string.library_side_both;
        } else {
            side =
                    sides.contains(Side.WHITE)
                            ? R.string.library_side_white
                            : R.string.library_side_black;
        }
        return getString(
                R.string.library_line_side_format,
                OpeningNames.variationName(this, line),
                getString(side));
    }

    private static String fullSan(OpeningLine line) {
        ChessGame game = new ChessGame();
        for (String uci : line.uciMoves()) {
            game.applyUciMove(uci);
        }
        return game.toSan();
    }

    private void refresh() {
        ChessGame game = player.gameAtCurrentPly();
        Piece[] pieces = new Piece[64];
        for (int i = 0; i < 64; i++) {
            pieces[i] = game.pieceAt(Square.squareAt(i));
        }
        binding.previewBoardView.setBoard(pieces);

        Square[] lastMove = player.lastMoveSquares();
        binding.previewBoardView.setLastMove(
                lastMove == null ? null : lastMove[0], lastMove == null ? null : lastMove[1]);

        binding.progressText.setText(
                getString(
                        R.string.opening_preview_progress_format,
                        // Moves as chess counts them: a white and a black half-move each.
                        (player.ply() + 1) / 2,
                        (player.totalPlies() + 1) / 2));

        binding.previousButton.setEnabled(player.hasPrevious());
        binding.nextButton.setEnabled(player.hasNext());
    }
}
