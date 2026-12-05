/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import androidx.appcompat.app.AppCompatActivity;
import de.schliweb.moveapiece.databinding.ActivityOpeningLibraryBinding;
import de.schliweb.moveapiece.training.OpeningLine;
import de.schliweb.moveapiece.training.OpeningRepository;
import de.schliweb.moveapiece.training.OpeningSearch;
import de.schliweb.moveapiece.training.OpeningVariations;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Searchable browser over {@link OpeningRepository#ALL}: tap a name to open {@link
 * OpeningPreviewActivity}. Purely a reference viewer, distinct from the opening trainer (which
 * quizzes a fixed line as part of a live game). The search ({@link OpeningSearch#library}) also
 * finds the variations, by their names in the user's language and in English; a variation found
 * opens its opening's preview on that variation.
 */
public class OpeningLibraryActivity extends AppCompatActivity {

    private ActivityOpeningLibraryBinding binding;

    /** The names the search looks at, by line id: the user's language first, then English. */
    private final Map<String, List<String>> searchNames = new HashMap<>();

    private List<OpeningLine> filtered = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOpeningLibraryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        SystemBars.applyToolbarScreen(this, binding.toolbar, binding.screenContent);
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        Context englishContext = englishContext();
        for (OpeningLine opening : OpeningRepository.ALL) {
            for (OpeningLine line : OpeningVariations.library(opening)) {
                List<String> names = new ArrayList<>();
                names.add(OpeningNames.name(this, line.id()));
                String inEnglish = OpeningNames.name(englishContext, line.id());
                if (!names.contains(inEnglish)) {
                    names.add(inEnglish);
                }
                searchNames.put(line.id(), names);
            }
        }

        binding.openingListView.setOnItemClickListener(
                (parent, view, position, id) -> {
                    OpeningLine chosen = filtered.get(position);
                    Intent intent = new Intent(this, OpeningPreviewActivity.class);
                    intent.putExtra(OpeningPreviewActivity.EXTRA_OPENING_ID, chosen.id());
                    startActivity(intent);
                });

        binding.searchInput.addTextChangedListener(
                new TextWatcher() {
                    @Override
                    public void beforeTextChanged(
                            CharSequence s, int start, int count, int after) {}

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {
                        applyFilter(s.toString());
                    }

                    @Override
                    public void afterTextChanged(Editable s) {}
                });

        applyFilter("");
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    /**
     * A context with the app's English names. English is the default resource set ({@code
     * values/}), which every APK and every split of an app bundle carries, so no language has to be
     * downloaded for it.
     */
    @SuppressLint("AppBundleLocaleChanges")
    private Context englishContext() {
        Configuration english = new Configuration(getResources().getConfiguration());
        english.setLocale(Locale.ENGLISH);
        return createConfigurationContext(english);
    }

    private void applyFilter(String query) {
        filtered = OpeningSearch.library(OpeningRepository.ALL, searchNames::get, query);

        List<String> names = new ArrayList<>();
        for (OpeningLine line : filtered) {
            names.add(OpeningNames.displayName(this, line));
        }
        binding.openingListView.setAdapter(
                new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));

        boolean empty = filtered.isEmpty();
        binding.emptyText.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.openingListView.setVisibility(empty ? View.GONE : View.VISIBLE);
    }
}
