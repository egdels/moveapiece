/*
 * Copyright (C) 2026 Christian Kierdorf
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package de.schliweb.moveapiece.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.ArrowKeyMovementMethod;
import android.text.method.LinkMovementMethod;
import android.text.style.BulletSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;
import android.text.util.Linkify;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import de.schliweb.moveapiece.R;
import de.schliweb.moveapiece.databinding.ActivityDocumentBinding;
import de.schliweb.moveapiece.docs.MarkdownDocument;
import de.schliweb.moveapiece.docs.MarkdownDocument.Block;
import de.schliweb.moveapiece.docs.MarkdownDocument.BlockType;
import de.schliweb.moveapiece.docs.MarkdownDocument.Span;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Shows one Markdown file from the assets: the help in the device's language (the asset name is the
 * {@code help_asset} string, so Android's own resource lookup picks the language), the privacy
 * policy or the open-source licenses. app/build.gradle copies them from the repository, so the text
 * is maintained in one place for GitHub, this app and the desktop app. Google Play wants the
 * privacy policy reachable from inside the app; as text it keeps the app offline. The licenses page
 * gives everyone who gets the app the license texts its components require to come along. The
 * privacy policy and the licenses are kept in English only; a line in the user's language says so
 * above them.
 *
 * <p>The file is read, parsed and styled on a background thread - the licenses are some 2,000 lines
 * - and shown as a list, which lays out only what is on screen.
 */
public class DocumentActivity extends AppCompatActivity {

    public static final String PRIVACY_POLICY = "PRIVACY.md";
    public static final String LICENSES = "OPEN-SOURCE-LICENSES.md";

    private static final String EXTRA_ASSET = "asset";

    /**
     * A web address with a path, such as github.com/egdels/moveapiece, without punctuation that
     * ends the sentence. Not Patterns.WEB_URL: that takes file names like CHANGELOG.md for a domain
     * (.md is Moldova's) and keeps a full stop after the address. Nor the closing ">" of an address
     * in angle brackets, as the license texts write them; the path may be just "/", as in
     * https://fsf.org/.
     */
    private static final Pattern WEB_ADDRESS =
            Pattern.compile("(https://)?[\\w-]+(\\.[\\w-]+)+/([^\\s>]*[^\\s.,;:)>])?");

    /** The page last shown, kept so that a rotation or a second visit does not build it again. */
    private static volatile Page cachedPage;

    private final ExecutorService loader = Executors.newSingleThreadExecutor();

    /** A block ready to show: its kind (null for the note above the text) and its styled text. */
    private record Item(BlockType type, CharSequence text) {}

    private record Page(String key, String title, List<Item> items) {}

    public static void start(Context context, String asset) {
        context.startActivity(
                new Intent(context, DocumentActivity.class).putExtra(EXTRA_ASSET, asset));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityDocumentBinding binding = ActivityDocumentBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        SystemBars.applyToolbarScreen(this, binding.toolbar, binding.screenContent);
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        binding.screenContent.setLayoutManager(new LinearLayoutManager(this));

        String asset = getIntent().getStringExtra(EXTRA_ASSET);
        // Empty where the app is in English, or for the help, which exists in every language.
        String note =
                PRIVACY_POLICY.equals(asset) || LICENSES.equals(asset)
                        ? getString(R.string.document_english_only)
                        : "";
        String key = asset + "|" + getResources().getDisplayMetrics().density;
        Page cached = cachedPage;
        if (cached != null && cached.key().equals(key)) {
            show(binding, cached, note);
            return;
        }
        loader.execute(
                () -> {
                    Page page = load(key, asset);
                    cachedPage = page;
                    runOnUiThread(
                            () -> {
                                if (!isDestroyed()) {
                                    show(binding, page, note);
                                }
                            });
                });
    }

    @Override
    protected void onDestroy() {
        loader.shutdownNow();
        super.onDestroy();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void show(ActivityDocumentBinding binding, Page page, String note) {
        setTitle(page.title());
        List<Item> items = new ArrayList<>();
        if (!note.isEmpty()) {
            items.add(new Item(null, note));
        }
        items.addAll(page.items());
        binding.screenContent.setAdapter(new BlockAdapter(items));
    }

    /** Runs on the loader thread. */
    private Page load(String key, String asset) {
        MarkdownDocument document = MarkdownDocument.parse(readAsset(asset), "MoveAPiece");
        List<Item> items = new ArrayList<>();
        for (Block block : document.blocks()) {
            SpannableStringBuilder text = styled(block);
            if (block.type() == BlockType.BULLET) {
                text.setSpan(
                        new BulletSpan(dp(10)), 0, text.length(), Spanned.SPAN_INCLUSIVE_EXCLUSIVE);
            }
            // The files name their web addresses as plain text; make them tappable.
            Linkify.addLinks(text, WEB_ADDRESS, "https://");
            items.add(new Item(block.type(), text));
        }
        return new Page(key, document.title(), Collections.unmodifiableList(items));
    }

    private String readAsset(String asset) {
        // Not InputStream.readAllBytes: that needs API 33, minSdk is 26.
        try (InputStream in = getAssets().open(asset)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1; ) {
                bytes.write(buffer, 0, n);
            }
            return bytes.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            // The files are part of the APK (see app/build.gradle); missing means a broken build.
            throw new UncheckedIOException(e);
        }
    }

    private static SpannableStringBuilder styled(Block block) {
        SpannableStringBuilder text = new SpannableStringBuilder();
        for (Span span : block.spans()) {
            int start = text.length();
            text.append(span.text());
            int end = text.length();
            int style = (span.bold() ? Typeface.BOLD : 0) | (span.italic() ? Typeface.ITALIC : 0);
            if (style != 0) {
                text.setSpan(new StyleSpan(style), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (span.code()) {
                text.setSpan(
                        new TypefaceSpan("monospace"),
                        start,
                        end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return text;
    }

    private int dp(int value) {
        return Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    /** One TextView per block; a heading is marked as one for TalkBack's heading navigation. */
    private final class BlockAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        private static final int NOTE = -1;

        private final List<Item> items;

        BlockAdapter(List<Item> items) {
            this.items = items;
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        @Override
        public int getItemViewType(int position) {
            BlockType type = items.get(position).type();
            return type == null ? NOTE : type.ordinal();
        }

        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            TextView view = new TextView(DocumentActivity.this);
            RecyclerView.LayoutParams params =
                    new RecyclerView.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            params.leftMargin = dp(20);
            params.rightMargin = dp(20);
            params.topMargin = dp(10);
            view.setTextAppearance(
                    com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            if (viewType == NOTE) {
                view.setTypeface(view.getTypeface(), Typeface.ITALIC);
                params.topMargin = dp(16);
            } else if (viewType == BlockType.HEADING.ordinal()) {
                view.setTextAppearance(
                        com.google.android.material.R.style.TextAppearance_Material3_TitleMedium);
                ViewCompat.setAccessibilityHeading(view, true);
                params.topMargin = dp(20);
            } else if (viewType == BlockType.BULLET.ordinal()) {
                params.leftMargin = dp(24);
                params.topMargin = dp(6);
            }
            view.setLayoutParams(params);
            // A license text, an address or the privacy contact can be copied.
            view.setTextIsSelectable(true);
            return new RecyclerView.ViewHolder(view) {};
        }

        @Override
        public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
            TextView view = (TextView) holder.itemView;
            Item item = items.get(position);
            view.setText(item.text());
            boolean links =
                    item.text() instanceof Spanned spanned
                            && spanned.getSpans(0, spanned.length(), URLSpan.class).length > 0;
            // Links open on a tap; a long press selects in either case.
            view.setMovementMethod(
                    links
                            ? LinkMovementMethod.getInstance()
                            : ArrowKeyMovementMethod.getInstance());
            // The space under a heading, and the end of the page.
            RecyclerView.LayoutParams params = (RecyclerView.LayoutParams) view.getLayoutParams();
            if (position == items.size() - 1) {
                params.bottomMargin = dp(24);
            } else {
                params.bottomMargin = item.type() == BlockType.HEADING ? dp(4) : 0;
            }
            view.setLayoutParams(params);
        }

        @Override
        public void onViewAttachedToWindow(RecyclerView.ViewHolder holder) {
            // A selectable TextView that the list reuses lets its text be selected again only
            // once it has been switched off and on.
            holder.itemView.setEnabled(false);
            holder.itemView.setEnabled(true);
        }
    }
}
