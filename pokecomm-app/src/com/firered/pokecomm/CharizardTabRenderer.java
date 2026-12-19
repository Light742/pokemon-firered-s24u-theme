package com.firered.pokecomm;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/**
 * Renders Tab 1 (CHARIZARD ARCHIVE) in DEX-OS v5.2 Pro styling:
 *  - Sub-tab 0: EVOLUTIONS & FORMS (Charmander -> Charmeleon -> Charizard -> Shiny -> Mega X/Y -> G-Max -> Tera)
 *  - Sub-tab 1: TCG CARDS (1996-2024 chronological cards with release year, set, attack & history)
 *  - Sub-tab 2: GAME HISTORY (1996-2024 design evolution across all Pokémon video game generations)
 */
public final class CharizardTabRenderer {

    public interface ShareCallback {
        void onShareTextToChat(String draftText);
    }

    public static final int SUB_EVOLUTIONS = 0;
    public static final int SUB_CARDS = 1;
    public static final int SUB_HISTORY = 2;

    private static int activeSubTab = SUB_EVOLUTIONS;
    private static String cardSearch = "";

    private static int dp(Context ctx, float v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    public static View buildView(
        final Activity activity,
        final TextView headerTitle,
        final TextView headerSub,
        final Runnable reRender,
        final ShareCallback shareCb
    ) {
        final float d = activity.getResources().getDisplayMetrics().density;
        headerTitle.setText("CHARIZARD ARCHIVE");
        headerSub.setText("// EVOLUTIONS • TCG CARDS (1996–2024) • GAME HISTORY");

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);

        // 3-Mode Sub-Tab Switcher Bar
        LinearLayout tabBar = new LinearLayout(activity);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 6));

        addSubTabBtn(activity, tabBar, "🔥 EVOLUTIONS", SUB_EVOLUTIONS, d, reRender, true);
        addSubTabBtn(activity, tabBar, "🃏 TCG CARDS", SUB_CARDS, d, reRender, true);
        addSubTabBtn(activity, tabBar, "🎮 HISTORY", SUB_HISTORY, d, reRender, false);
        root.addView(tabBar);

        if (activeSubTab == SUB_EVOLUTIONS) {
            root.addView(buildEvolutionsScroll(activity, d, shareCb),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else if (activeSubTab == SUB_CARDS) {
            root.addView(buildCardsView(activity, d, shareCb),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            root.addView(buildGameHistoryScroll(activity, d, shareCb),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        return root;
    }

    private static void addSubTabBtn(
        final Activity activity, LinearLayout parent, String label, final int subIdx,
        float d, final Runnable reRender, boolean rightGap
    ) {
        boolean sel = (activeSubTab == subIdx);
        TextView btn = makePill(activity, label,
            sel ? 0xFFE63946 : 0xFF152436,
            sel ? 0xFFFFFFFF : 0xFFAEC8DF,
            d, 10.5f, 9);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activeSubTab != subIdx) {
                    GbaSoundEngine.playCursorMove(activity);
                    activeSubTab = subIdx;
                    reRender.run();
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (rightGap) lp.rightMargin = dp(activity, 6);
        parent.addView(btn, lp);
    }

    // ==================== 1. EVOLUTIONS & ULTIMATE FORMS ====================

    private static View buildEvolutionsScroll(final Activity activity, final float d, final ShareCallback shareCb) {
        ScrollView sc = new ScrollView(activity);
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 18));

        // Volcanic Hero Banner
        LinearLayout hero = new LinearLayout(activity);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12));
        hero.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));
        TextView h1 = new TextView(activity);
        h1.setText("🔥 COMPLETE CHARIZARD EVOLUTION LINEAGE");
        h1.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        h1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        h1.setTextColor(0xFFFFD036);
        TextView h2 = new TextView(activity);
        h2.setText("From Pallet Town starter Charmander to Mega X/Y, Gigantamax & Terastallized forms. Tap any stage for full HD view & stats.");
        h2.setTypeface(Typeface.SANS_SERIF);
        h2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        h2.setTextColor(0xFFC8E2F4);
        h2.setPadding(0, dp(activity, 3), 0, 0);
        hero.addView(h1);
        hero.addView(h2);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.bottomMargin = dp(activity, 10);
        col.addView(hero, hLp);

        List<CharizardArchiveRepository.EvolutionStage> stages = CharizardArchiveRepository.getEvolutions();
        for (int i = 0; i < stages.size(); i++) {
            final CharizardArchiveRepository.EvolutionStage st = stages.get(i);
            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12));
            card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = dp(activity, 10);

            // Epic Wide HD Artwork Showcase
            ImageView art = new ImageView(activity);
            art.setImageResource(st.imageResId);
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 210));
            aLp.bottomMargin = dp(activity, 10);
            card.addView(art, aLp);

            // Title + Stage Badge Row
            LinearLayout topRow = new LinearLayout(activity);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView nameTv = new TextView(activity);
            nameTv.setText(st.name);
            nameTv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            nameTv.setTextColor(0xFFFFFFFF);
            topRow.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            topRow.addView(makeTypeBadge(activity, st.type1, st.type1Color, d));
            if (!TextUtils.isEmpty(st.type2)) {
                TextView t2 = makeTypeBadge(activity, st.type2, st.type2Color, d);
                LinearLayout.LayoutParams t2Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                t2Lp.leftMargin = dp(activity, 5);
                topRow.addView(t2, t2Lp);
            }
            card.addView(topRow);

            TextView metaTv = new TextView(activity);
            metaTv.setText(st.badge + "  •  " + st.trigger);
            metaTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            metaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            metaTv.setTextColor(0xFF38D9F5);
            metaTv.setPadding(0, dp(activity, 3), 0, dp(activity, 5));
            card.addView(metaTv);

            TextView descTv = new TextView(activity);
            descTv.setText(st.description);
            descTv.setTypeface(Typeface.SANS_SERIF);
            descTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            descTv.setLineSpacing(dp(activity, 2f), 1f);
            descTv.setTextColor(0xFFD6E6F4);
            card.addView(descTv);

            // Compact Stat Summary Strip
            int bst = st.hp + st.atk + st.def + st.spa + st.spd + st.spe;
            TextView statsTv = new TextView(activity);
            statsTv.setText(String.format(Locale.US,
                "HP %d  •  ATK %d  •  DEF %d  •  SpA %d  •  SpD %d  •  SPD %d  |  BST %d",
                st.hp, st.atk, st.def, st.spa, st.spd, st.spe, bst));
            statsTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            statsTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            statsTv.setTextColor(0xFFFFD036);
            statsTv.setPadding(0, dp(activity, 8), 0, 0);
            card.addView(statsTv);

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GbaSoundEngine.playMenuSelect(activity);
                    showEvolutionDetailDialog(activity, st, d, shareCb);
                }
            });

            col.addView(card, cLp);
        }

        sc.addView(col);
        return sc;
    }

    private static void showEvolutionDetailDialog(
        final Activity activity,
        final CharizardArchiveRepository.EvolutionStage st,
        float d,
        final ShareCallback shareCb
    ) {
        ScrollView sv = new ScrollView(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0C1420);
        box.setPadding(dp(activity, 16), dp(activity, 16), dp(activity, 16), dp(activity, 14));

        ImageView img = new ImageView(activity);
        img.setImageResource(st.imageResId);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 260));
        iLp.bottomMargin = dp(activity, 12);
        box.addView(img, iLp);

        TextView title = new TextView(activity);
        title.setText(st.name);
        title.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        title.setTextColor(0xFFFFFFFF);
        box.addView(title);

        TextView sub = new TextView(activity);
        sub.setText(st.badge + "  •  " + st.heightWeight + "\n" + st.trigger);
        sub.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        sub.setTextColor(0xFF38D9F5);
        sub.setPadding(0, dp(activity, 3), 0, dp(activity, 8));
        box.addView(sub);

        TextView desc = new TextView(activity);
        desc.setText(st.description);
        desc.setTypeface(Typeface.SANS_SERIF);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        desc.setLineSpacing(dp(activity, 2.5f), 1f);
        desc.setTextColor(0xFFE6F2FC);
        desc.setPadding(0, 0, 0, dp(activity, 10));
        box.addView(desc);

        addStatBar(activity, box, "HP", st.hp, 160, 0xFF2AE888);
        addStatBar(activity, box, "ATK", st.atk, 160, 0xFFFF6B1A);
        addStatBar(activity, box, "DEF", st.def, 160, 0xFFFFD036);
        addStatBar(activity, box, "SpA", st.spa, 165, 0xFF38D9F5);
        addStatBar(activity, box, "SpD", st.spd, 160, 0xFFB84AE0);
        addStatBar(activity, box, "SPD", st.spe, 160, 0xFFE63946);

        final AlertDialog dlg = new AlertDialog.Builder(activity).setView(sv).create();

        LinearLayout btns = new LinearLayout(activity);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(activity, 14), 0, 0);

        TextView shareBtn = makePill(activity, "📤 SHARE TO DEX CHAT", 0xFF38D9F5, 0xFF0A1019, d, 11f, 9);
        shareBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playSendChime(activity);
                dlg.dismiss();
                if (shareCb != null) {
                    String txt = "🔥 [CHARIZARD ARCHIVE] " + st.name + " (" + st.type1
                        + (st.type2 != null ? "/" + st.type2 : "") + ") — "
                        + "HP:" + st.hp + " ATK:" + st.atk + " SpA:" + st.spa + " SPD:" + st.spe
                        + " | " + st.description;
                    shareCb.onShareTextToChat(txt);
                }
            }
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sLp.rightMargin = dp(activity, 8);
        btns.addView(shareBtn, sLp);

        TextView closeBtn = makePill(activity, "CLOSE", 0xFF243548, 0xFFFFFFFF, d, 11f, 9);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        btns.addView(closeBtn);
        box.addView(btns);

        sv.addView(box);
        dlg.show();
    }

    // ==================== 2. CHARIZARD POKÉMON TCG CARDS ARCHIVE ====================

    private static View buildCardsView(final Activity activity, final float d, final ShareCallback shareCb) {
        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);

        EditText search = new EditText(activity);
        search.setText(cardSearch);
        search.setHint("🔍 Search Charizard card, year (1999, 2004, 2023), set...");
        search.setHintTextColor(0xFF7B94AD);
        search.setTextColor(0xFFFFFFFF);
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        search.setPadding(dp(activity, 14), dp(activity, 9), dp(activity, 14), dp(activity, 9));
        search.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_SEARCH_BAR, d));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.setMargins(dp(activity, 12), dp(activity, 2), dp(activity, 12), dp(activity, 8));
        wrap.addView(search, sLp);

        ScrollView sc = new ScrollView(activity);
        final LinearLayout listCol = new LinearLayout(activity);
        listCol.setOrientation(LinearLayout.VERTICAL);
        listCol.setPadding(dp(activity, 12), dp(activity, 2), dp(activity, 12), dp(activity, 18));
        sc.addView(listCol);
        wrap.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final Runnable populate = new Runnable() {
            @Override
            public void run() {
                listCol.removeAllViews();
                String q = cardSearch == null ? "" : cardSearch.trim().toLowerCase(Locale.US);
                List<CharizardArchiveRepository.TcgCardEntry> cards = CharizardArchiveRepository.getTcgCards();
                int shown = 0;

                for (final CharizardArchiveRepository.TcgCardEntry c : cards) {
                    if (!q.isEmpty()) {
                        boolean match = c.title.toLowerCase(Locale.US).contains(q)
                            || c.year.toLowerCase(Locale.US).contains(q)
                            || c.setInfo.toLowerCase(Locale.US).contains(q)
                            || c.rarity.toLowerCase(Locale.US).contains(q)
                            || c.artist.toLowerCase(Locale.US).contains(q)
                            || c.description.toLowerCase(Locale.US).contains(q);
                        if (!match) continue;
                    }
                    shown++;

                    LinearLayout card = new LinearLayout(activity);
                    card.setOrientation(LinearLayout.HORIZONTAL);
                    card.setGravity(Gravity.TOP);
                    card.setPadding(dp(activity, 11), dp(activity, 11), dp(activity, 11), dp(activity, 11));
                    card.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
                    LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    cLp.bottomMargin = dp(activity, 9);

                    ImageView thumb = new ImageView(activity);
                    thumb.setImageResource(c.imageResId);
                    thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    thumb.setBackgroundColor(0xFF0E1724);
                    LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(dp(activity, 94), dp(activity, 132));
                    tLp.rightMargin = dp(activity, 11);
                    card.addView(thumb, tLp);

                    LinearLayout info = new LinearLayout(activity);
                    info.setOrientation(LinearLayout.VERTICAL);

                    LinearLayout badges = new LinearLayout(activity);
                    badges.setOrientation(LinearLayout.HORIZONTAL);
                    badges.addView(makeTypeBadge(activity, "MADE " + c.year, c.accentColor, d));
                    TextView rar = makeTypeBadge(activity, c.rarity, 0xFF1F344A, d);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.leftMargin = dp(activity, 5);
                    badges.addView(rar, rLp);
                    info.addView(badges);

                    TextView ttl = new TextView(activity);
                    ttl.setText(c.title);
                    ttl.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                    ttl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                    ttl.setTextColor(0xFFFFFFFF);
                    ttl.setPadding(0, dp(activity, 4), 0, 0);
                    info.addView(ttl);

                    TextView setTv = new TextView(activity);
                    setTv.setText(c.setInfo + "\n" + c.hpAndMove + "  •  Art: " + c.artist);
                    setTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                    setTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
                    setTv.setTextColor(0xFF38D9F5);
                    setTv.setPadding(0, dp(activity, 2), 0, dp(activity, 4));
                    info.addView(setTv);

                    TextView descTv = new TextView(activity);
                    descTv.setText(c.description);
                    descTv.setTypeface(Typeface.SANS_SERIF);
                    descTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
                    descTv.setTextColor(0xFFC4DAED);
                    descTv.setMaxLines(4);
                    descTv.setEllipsize(TextUtils.TruncateAt.END);
                    info.addView(descTv);

                    card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    card.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            GbaSoundEngine.playMenuSelect(activity);
                            showTcgCardDetailDialog(activity, c, d, shareCb);
                        }
                    });
                    listCol.addView(card, cLp);
                }

                if (shown == 0) {
                    TextView empty = new TextView(activity);
                    empty.setText("No Charizard cards matched \"" + cardSearch + "\". Try searching a year like 1999, 2004, or 2023.");
                    empty.setTextColor(0xFF9EB5CA);
                    empty.setPadding(dp(activity, 12), dp(activity, 20), dp(activity, 12), dp(activity, 20));
                    listCol.addView(empty);
                }
            }
        };
        populate.run();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                cardSearch = s == null ? "" : s.toString();
                populate.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        return wrap;
    }

    private static void showTcgCardDetailDialog(
        final Activity activity,
        final CharizardArchiveRepository.TcgCardEntry c,
        float d,
        final ShareCallback shareCb
    ) {
        ScrollView sv = new ScrollView(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0C1420);
        box.setPadding(dp(activity, 16), dp(activity, 16), dp(activity, 16), dp(activity, 14));

        ImageView img = new ImageView(activity);
        img.setImageResource(c.imageResId);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setBackgroundColor(0xFF0C1420);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 370));
        iLp.bottomMargin = dp(activity, 12);
        box.addView(img, iLp);

        TextView yr = new TextView(activity);
        yr.setText("YEAR MADE: " + c.year + "  •  " + c.rarity);
        yr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        yr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        yr.setTextColor(0xFFFFD036);
        box.addView(yr);

        TextView ttl = new TextView(activity);
        ttl.setText(c.title);
        ttl.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        ttl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        ttl.setTextColor(0xFFFFFFFF);
        ttl.setPadding(0, dp(activity, 3), 0, dp(activity, 4));
        box.addView(ttl);

        TextView meta = new TextView(activity);
        meta.setText(c.setInfo + "\n" + c.hpAndMove + "\nIllustrator: " + c.artist);
        meta.setTypeface(Typeface.MONOSPACE);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        meta.setTextColor(0xFF38D9F5);
        meta.setPadding(0, 0, 0, dp(activity, 10));
        box.addView(meta);

        TextView desc = new TextView(activity);
        desc.setText(c.description);
        desc.setTypeface(Typeface.SANS_SERIF);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        desc.setLineSpacing(dp(activity, 2.5f), 1f);
        desc.setTextColor(0xFFE6F2FC);
        box.addView(desc);

        final AlertDialog dlg = new AlertDialog.Builder(activity).setView(sv).create();

        LinearLayout btns = new LinearLayout(activity);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(activity, 14), 0, 0);

        TextView shareBtn = makePill(activity, "📤 SHARE CARD", 0xFFFFD036, 0xFF0A1019, d, 11f, 9);
        shareBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playSendChime(activity);
                dlg.dismiss();
                if (shareCb != null) {
                    shareCb.onShareTextToChat("🃏 [CHARIZARD TCG • " + c.year + "] " + c.title
                        + " (" + c.setInfo + ") — " + c.hpAndMove + " | " + c.description);
                }
            }
        });
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sLp.rightMargin = dp(activity, 8);
        btns.addView(shareBtn, sLp);

        TextView closeBtn = makePill(activity, "CLOSE", 0xFF243548, 0xFFFFFFFF, d, 11f, 9);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        btns.addView(closeBtn);
        box.addView(btns);

        sv.addView(box);
        dlg.show();
    }

    // ==================== 3. HISTORICAL GAME DESIGNS (1996 -> 2024) ====================

    private static View buildGameHistoryScroll(final Activity activity, final float d, final ShareCallback shareCb) {
        ScrollView sc = new ScrollView(activity);
        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 18));

        LinearLayout intro = new LinearLayout(activity);
        intro.setOrientation(LinearLayout.VERTICAL);
        intro.setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12));
        intro.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));
        TextView i1 = new TextView(activity);
        i1.setText("🎮 CHARIZARD ACROSS ALL POKÉMON GAMES (1996–2024)");
        i1.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        i1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        i1.setTextColor(0xFF38D9F5);
        TextView i2 = new TextView(activity);
        i2.setText("Every sprite & 3D model milestone from 8-bit Game Boy to 16-bit GBA FireRed and HD Switch textures.");
        i2.setTypeface(Typeface.SANS_SERIF);
        i2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        i2.setTextColor(0xFFC8E2F4);
        i2.setPadding(0, dp(activity, 3), 0, 0);
        intro.addView(i1);
        intro.addView(i2);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        iLp.bottomMargin = dp(activity, 10);
        col.addView(intro, iLp);

        for (final CharizardArchiveRepository.GameEraDesign era : CharizardArchiveRepository.getGameHistory()) {
            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12));
            card.setBackground(new DexUiDrawable(
                era.year.equals("2004") ? DexUiDrawable.TYPE_HOLO_CARD : DexUiDrawable.TYPE_DEX_CARD, d));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = dp(activity, 10);

            LinearLayout top = new LinearLayout(activity);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            ImageView spriteImg = new ImageView(activity);
            spriteImg.setImageResource(era.imageResId);
            spriteImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            spriteImg.setBackgroundColor(0xFF101A28);
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(dp(activity, 96), dp(activity, 96));
            sLp.rightMargin = dp(activity, 12);
            top.addView(spriteImg, sLp);

            LinearLayout meta = new LinearLayout(activity);
            meta.setOrientation(LinearLayout.VERTICAL);

            LinearLayout pills = new LinearLayout(activity);
            pills.setOrientation(LinearLayout.HORIZONTAL);
            pills.addView(makeTypeBadge(activity, era.year, era.accentColor, d));
            TextView gPill = makeTypeBadge(activity, era.genLabel, 0xFF1A2D42, d);
            LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gLp.leftMargin = dp(activity, 5);
            pills.addView(gPill, gLp);
            meta.addView(pills);

            TextView gt = new TextView(activity);
            gt.setText(era.gameTitle);
            gt.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            gt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            gt.setTextColor(0xFFFFFFFF);
            gt.setPadding(0, dp(activity, 4), 0, 0);
            meta.addView(gt);

            TextView plat = new TextView(activity);
            plat.setText(era.platform);
            plat.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            plat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            plat.setTextColor(0xFF38D9F5);
            meta.addView(plat);

            top.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(top);

            TextView sum = new TextView(activity);
            sum.setText(era.designSummary);
            sum.setTypeface(Typeface.SANS_SERIF);
            sum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            sum.setLineSpacing(dp(activity, 2f), 1f);
            sum.setTextColor(0xFFD6E6F4);
            sum.setPadding(0, dp(activity, 9), 0, dp(activity, 5));
            card.addView(sum);

            TextView chg = new TextView(activity);
            chg.setText(era.keyChanges);
            chg.setTypeface(Typeface.MONOSPACE);
            chg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f);
            chg.setTextColor(0xFFFFD036);
            card.addView(chg);

            col.addView(card, cLp);
        }

        sc.addView(col);
        return sc;
    }

    // ==================== SHARED UI HELPERS ====================

    private static void addStatBar(Context ctx, LinearLayout parent, String label, int val, int max, int color) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(ctx, 2.5f), 0, dp(ctx, 2.5f));

        TextView l = new TextView(ctx);
        l.setText(label);
        l.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        l.setTextColor(0xFF9EB5CA);
        row.addView(l, new LinearLayout.LayoutParams(dp(ctx, 34), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = new LinearLayout(ctx);
        bar.setBackgroundColor(0xFF1A2B3D);
        float frac = Math.max(0.06f, Math.min(1f, val / (float) max));
        View fill = new View(ctx);
        fill.setBackgroundColor(color);
        bar.addView(fill, new LinearLayout.LayoutParams(0, dp(ctx, 6), frac));
        if (frac < 1f) bar.addView(new View(ctx), new LinearLayout.LayoutParams(0, dp(ctx, 6), 1f - frac));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(ctx, 6), 1f);
        bLp.rightMargin = dp(ctx, 8);
        row.addView(bar, bLp);

        TextView v = new TextView(ctx);
        v.setText(String.valueOf(val));
        v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        v.setTextColor(0xFFFFFFFF);
        v.setGravity(Gravity.END);
        row.addView(v, new LinearLayout.LayoutParams(dp(ctx, 28), ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(row);
    }

    private static TextView makeTypeBadge(Context ctx, String text, int bg, float d) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.8f);
        tv.setTextColor(0xFFFFFFFF);
        tv.setPadding(dp(ctx, 7), dp(ctx, 3), dp(ctx, 7), dp(ctx, 3));
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, bg));
        return tv;
    }

    private static TextView makePill(Context ctx, String text, int bg, int fg, float d, float spSize, int vPadDp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, spSize);
        tv.setTextColor(fg);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(ctx, 10), dp(ctx, vPadDp), dp(ctx, 10), dp(ctx, vPadDp));
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, bg));
        return tv;
    }
}
