package com.firered.pokecomm;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders Tab 3 (POKÉMON FIRERED POKÉDEX — Exclusive #001-#151 Kanto Database)
 * styled natively to match the DEX-OS v5.2 Pokédex Messaging App, with authentic FireRed
 * Pokédex entries, habitats, FR EXCLUSIVE filter, live stat bars, and 1-tap Share to Chat!
 */
public final class FireRedPokedexTabRenderer {

    private static String activeFilter = "ALL";
    private static String searchQuery = "";

    private static final String[][] FILTERS = new String[][] {
        { "ALL",          "📕 ALL 151" },
        { "FR_EXCLUSIVE", "🔥 FR EXCLUSIVE" },
        { "STARTERS",     "⭐ STARTERS" },
        { "LEGENDARY",    "👑 LEGENDARY" },
        { "FIRE",         "🔥 FIRE" },
        { "WATER",        "💧 WATER" },
        { "ELECTRIC",     "⚡ ELECTRIC" },
        { "GRASS",        "🌿 GRASS" },
        { "PSYCHIC",      "🔮 PSYCHIC" },
        { "DRAGON",       "🐉 DRAGON" },
        { "POISON",       "☠ POISON" },
        { "GHOST",        "👻 GHOST" }
    };

    private static int dp(Context ctx, float v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    public static View buildView(
        final Activity activity,
        final TextView headerTitle,
        final TextView headerSub,
        final Runnable reRender,
        final CharizardTabRenderer.ShareCallback shareCb
    ) {
        final float d = activity.getResources().getDisplayMetrics().density;
        final List<FireRedPokedexRepository.DexEntry> displayed = new ArrayList<>(
            FireRedPokedexRepository.filter(activity, activeFilter, searchQuery)
        );

        headerTitle.setText("FIRERED POKÉDEX");
        headerSub.setText("// KANTO #001–#151 EXCLUSIVE • " + displayed.size() + " ENTRIES");

        LinearLayout wrap = new LinearLayout(activity);
        wrap.setOrientation(LinearLayout.VERTICAL);

        // 1. Live DEX-OS Search Bar
        EditText search = new EditText(activity);
        search.setText(searchQuery);
        search.setHint("🔍 Search FireRed Pokémon, #001–#151, type, habitat...");
        search.setHintTextColor(0xFF7B94AD);
        search.setTextColor(0xFFFFFFFF);
        search.setTypeface(Typeface.SANS_SERIF);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        search.setSingleLine(true);
        search.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
        search.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_SEARCH_BAR, d));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.setMargins(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 8));
        wrap.addView(search, sLp);

        // 2. Horizontal Filter Chips (ALL 151 / FR EXCLUSIVE / STARTERS / LEGENDARY / TYPES)
        HorizontalScrollView hsv = new HorizontalScrollView(activity);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(activity);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(dp(activity, 12), 0, dp(activity, 12), dp(activity, 8));

        for (final String[] f : FILTERS) {
            final String key = f[0];
            String label = f[1];
            boolean sel = key.equals(activeFilter);
            int bgColor;
            int fgColor;
            if (sel) {
                bgColor = "FR_EXCLUSIVE".equals(key) ? 0xFFE63946 : 0xFF38D9F5;
                fgColor = "FR_EXCLUSIVE".equals(key) ? 0xFFFFFFFF : 0xFF0A1019;
            } else {
                bgColor = "FR_EXCLUSIVE".equals(key) ? 0xFF351920 : 0xFF152436;
                fgColor = "FR_EXCLUSIVE".equals(key) ? 0xFFFF8890 : 0xFFC4DAED;
            }

            TextView chip = new TextView(activity);
            chip.setText(label);
            chip.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            chip.setTextColor(fgColor);
            chip.setPadding(dp(activity, 11), dp(activity, 6), dp(activity, 11), dp(activity, 6));
            chip.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, bgColor));
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!key.equals(activeFilter)) {
                        GbaSoundEngine.playCursorMove(activity);
                        activeFilter = key;
                        reRender.run();
                    }
                }
            });
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.rightMargin = dp(activity, 6);
            chipRow.addView(chip, cLp);
        }
        hsv.addView(chipRow);
        wrap.addView(hsv);

        // 3. Smooth 120Hz FireRed Pokédex ListView
        ListView lv = new ListView(activity);
        lv.setDivider(null);
        lv.setDividerHeight(dp(activity, 8));
        lv.setPadding(dp(activity, 12), dp(activity, 2), dp(activity, 12), dp(activity, 14));
        lv.setClipToPadding(false);
        lv.setBackgroundColor(Color.TRANSPARENT);

        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return displayed.size(); }
            @Override public Object getItem(int pos) { return displayed.get(pos); }
            @Override public long getItemId(int pos) { return displayed.get(pos).dexNo; }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                final FireRedPokedexRepository.DexEntry e = displayed.get(position);
                int c1 = FireRedPokedexRepository.getTypeColor(e.type1);
                int c2 = e.type2 != null ? FireRedPokedexRepository.getTypeColor(e.type2) : c1;

                LinearLayout card = new LinearLayout(activity);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setPadding(dp(activity, 11), dp(activity, 10), dp(activity, 11), dp(activity, 10));
                card.setBackground(new DexUiDrawable(
                    e.dexNo == 6 || e.frExclusive ? DexUiDrawable.TYPE_HOLO_CARD : DexUiDrawable.TYPE_DEX_CARD, d));

                String artPath = FireRedPokedexRepository.getOfficialArtAssetPath(e.dexNo);
                LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(dp(activity, 56), dp(activity, 56));
                avLp.rightMargin = dp(activity, 11);
                CircularAvatarView av = new CircularAvatarView(activity);
                av.setAssetAvatar(artPath, c1, e.frExclusive, 0xFFE63946);
                card.addView(av, avLp);

                LinearLayout mid = new LinearLayout(activity);
                mid.setOrientation(LinearLayout.VERTICAL);

                // Row 1: #006 CHARIZARD  [FR ONLY]  [BST 534]
                LinearLayout topRow = new LinearLayout(activity);
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView nm = new TextView(activity);
                nm.setText(e.formattedNo() + "  " + e.name.toUpperCase(Locale.US));
                nm.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                nm.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                nm.setTextColor(0xFFFFFFFF);
                nm.setSingleLine(true);
                nm.setEllipsize(TextUtils.TruncateAt.END);
                topRow.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                if (e.frExclusive) {
                    TextView frTag = makeMiniPill(activity, "🔥 FR ONLY", 0xFFD92B2B, d);
                    LinearLayout.LayoutParams frLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    frLp.rightMargin = dp(activity, 5);
                    topRow.addView(frTag, frLp);
                }

                TextView bstTv = new TextView(activity);
                bstTv.setText("BST " + e.bst());
                bstTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                bstTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
                bstTv.setTextColor(0xFFFFD036);
                topRow.addView(bstTv);
                mid.addView(topRow);

                // Row 2: Type badges + Species + Habitat
                LinearLayout typeRow = new LinearLayout(activity);
                typeRow.setOrientation(LinearLayout.HORIZONTAL);
                typeRow.setGravity(Gravity.CENTER_VERTICAL);
                typeRow.setPadding(0, dp(activity, 3), 0, dp(activity, 4));
                typeRow.addView(makeMiniPill(activity, e.type1, c1, d));
                if (!TextUtils.isEmpty(e.type2)) {
                    TextView t2 = makeMiniPill(activity, e.type2, c2, d);
                    LinearLayout.LayoutParams t2Lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    t2Lp.leftMargin = dp(activity, 4);
                    typeRow.addView(t2, t2Lp);
                }
                TextView hab = new TextView(activity);
                hab.setText("  •  " + e.species + " (" + e.habitat + ")");
                hab.setTypeface(Typeface.SANS_SERIF);
                hab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f);
                hab.setTextColor(0xFF7FA6C8);
                hab.setSingleLine(true);
                hab.setEllipsize(TextUtils.TruncateAt.END);
                typeRow.addView(hab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                mid.addView(typeRow);

                // Row 3: Authentic Pokémon FireRed Description Preview
                TextView desc = new TextView(activity);
                desc.setText(e.description);
                desc.setTypeface(Typeface.SANS_SERIF);
                desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
                desc.setTextColor(0xFFC2D9EC);
                desc.setMaxLines(2);
                desc.setEllipsize(TextUtils.TruncateAt.END);
                mid.addView(desc);

                card.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                return card;
            }
        };

        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                GbaSoundEngine.playMenuSelect(activity);
                showFireRedEntryDialog(activity, displayed.get(position), d, shareCb);
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString();
                displayed.clear();
                displayed.addAll(FireRedPokedexRepository.filter(activity, activeFilter, searchQuery));
                headerSub.setText("// KANTO #001–#151 EXCLUSIVE • " + displayed.size() + " ENTRIES");
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        wrap.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return wrap;
    }

    private static void showFireRedEntryDialog(
        final Activity activity,
        final FireRedPokedexRepository.DexEntry e,
        float d,
        final CharizardTabRenderer.ShareCallback shareCb
    ) {
        int c1 = FireRedPokedexRepository.getTypeColor(e.type1);
        int c2 = e.type2 != null ? FireRedPokedexRepository.getTypeColor(e.type2) : c1;

        ScrollView sv = new ScrollView(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0C1420);
        box.setPadding(dp(activity, 16), dp(activity, 16), dp(activity, 16), dp(activity, 14));

        // Top Official HD Artwork + Authentic GBA FireRed Sprite Showcase
        String artPath = FireRedPokedexRepository.getOfficialArtAssetPath(e.dexNo);
        String frPath  = FireRedPokedexRepository.getFrlgSpriteAssetPath(e.dexNo);

        LinearLayout artBanner = new LinearLayout(activity);
        artBanner.setOrientation(LinearLayout.HORIZONTAL);
        artBanner.setGravity(Gravity.CENTER_VERTICAL);
        artBanner.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
        artBanner.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        abLp.bottomMargin = dp(activity, 12);

        android.graphics.Bitmap officialBmp = FireRedPokedexRepository.loadAssetBitmapSync(activity, artPath);
        ImageView bigArt = new ImageView(activity);
        if (officialBmp != null) bigArt.setImageBitmap(officialBmp);
        bigArt.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bigArt.setBackgroundColor(0xFF0E1B2B);
        artBanner.addView(bigArt, new LinearLayout.LayoutParams(0, dp(activity, 155), 1.4f));

        LinearLayout spriteCol = new LinearLayout(activity);
        spriteCol.setOrientation(LinearLayout.VERTICAL);
        spriteCol.setGravity(Gravity.CENTER_HORIZONTAL);
        spriteCol.setPadding(dp(activity, 10), 0, 0, 0);
        android.graphics.Bitmap frBmp = FireRedPokedexRepository.loadAssetBitmapSync(activity, frPath);
        ImageView sprIv = new ImageView(activity);
        if (frBmp != null) {
            android.graphics.Bitmap crisp = android.graphics.Bitmap.createScaledBitmap(frBmp, 192, 192, false);
            sprIv.setImageBitmap(crisp);
        }
        sprIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        sprIv.setBackgroundColor(0xFF132030);
        spriteCol.addView(sprIv, new LinearLayout.LayoutParams(dp(activity, 88), dp(activity, 88)));
        TextView sprLbl = new TextView(activity);
        sprLbl.setText("GBA FIRERED\nSPRITE");
        sprLbl.setGravity(Gravity.CENTER);
        sprLbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        sprLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
        sprLbl.setTextColor(0xFFFFD036);
        sprLbl.setPadding(0, dp(activity, 5), 0, 0);
        spriteCol.addView(sprLbl);
        artBanner.addView(spriteCol, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(artBanner, abLp);

        LinearLayout hdrRow = new LinearLayout(activity);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout idCol = new LinearLayout(activity);
        idCol.setOrientation(LinearLayout.VERTICAL);

        TextView dexTitle = new TextView(activity);
        dexTitle.setText(e.formattedNo() + "  " + e.name.toUpperCase(Locale.US));
        dexTitle.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        dexTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17.5f);
        dexTitle.setTextColor(0xFFFFFFFF);
        idCol.addView(dexTitle);

        TextView spTv = new TextView(activity);
        spTv.setText(e.species + "  •  Habitat: " + e.habitat);
        spTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        spTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f);
        spTv.setTextColor(0xFF38D9F5);
        idCol.addView(spTv);

        LinearLayout badges = new LinearLayout(activity);
        badges.setOrientation(LinearLayout.HORIZONTAL);
        badges.setPadding(0, dp(activity, 5), 0, 0);
        badges.addView(makeMiniPill(activity, e.type1, c1, d));
        if (!TextUtils.isEmpty(e.type2)) {
            TextView t2 = makeMiniPill(activity, e.type2, c2, d);
            LinearLayout.LayoutParams t2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            t2Lp.leftMargin = dp(activity, 5);
            badges.addView(t2, t2Lp);
        }
        if (e.frExclusive) {
            TextView fr = makeMiniPill(activity, "🔥 FIRERED EXCLUSIVE", 0xFFD92B2B, d);
            LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fLp.leftMargin = dp(activity, 5);
            badges.addView(fr, fLp);
        }
        idCol.addView(badges);
        hdrRow.addView(idCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(hdrRow);

        // Official Pokémon FireRed Entry Quote Box
        LinearLayout quoteCard = new LinearLayout(activity);
        quoteCard.setOrientation(LinearLayout.VERTICAL);
        quoteCard.setPadding(dp(activity, 13), dp(activity, 11), dp(activity, 13), dp(activity, 11));
        quoteCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_HOLO_CARD, d));
        LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qLp.topMargin = dp(activity, 12);
        qLp.bottomMargin = dp(activity, 12);

        TextView qHdr = new TextView(activity);
        qHdr.setText("📕 POKÉMON FIRERED ENTRY (GBA • KANTO)");
        qHdr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        qHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        qHdr.setTextColor(0xFFFFD036);
        quoteCard.addView(qHdr);

        TextView qBody = new TextView(activity);
        qBody.setText("\"" + e.description + "\"");
        qBody.setTypeface(Typeface.SANS_SERIF);
        qBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        qBody.setLineSpacing(dp(activity, 2.8f), 1f);
        qBody.setTextColor(0xFFF2F8FC);
        qBody.setPadding(0, dp(activity, 5), 0, 0);
        quoteCard.addView(qBody);
        box.addView(quoteCard, qLp);

        // FireRed Base Stats (6 Bars + Total BST)
        TextView stHdr = new TextView(activity);
        stHdr.setText("BASE STATS TELEMETRY  •  TOTAL BST: " + e.bst());
        stHdr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        stHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        stHdr.setTextColor(0xFF38D9F5);
        stHdr.setPadding(0, 0, 0, dp(activity, 5));
        box.addView(stHdr);

        addStatBar(activity, box, "HP",  e.hp,  255, 0xFF2AE888);
        addStatBar(activity, box, "ATK", e.atk, 160, 0xFFFF6B1A);
        addStatBar(activity, box, "DEF", e.def, 180, 0xFFFFD036);
        addStatBar(activity, box, "SpA", e.spa, 160, 0xFF38D9F5);
        addStatBar(activity, box, "SpD", e.spd, 160, 0xFFB84AE0);
        addStatBar(activity, box, "SPD", e.spe, 150, 0xFFE63946);

        // FireRed Location & Evolution Card
        LinearLayout metaCard = new LinearLayout(activity);
        metaCard.setOrientation(LinearLayout.VERTICAL);
        metaCard.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
        metaCard.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_DEX_CARD, d));
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mLp.topMargin = dp(activity, 10);

        TextView locTv = new TextView(activity);
        locTv.setText("📍 FIRERED LOCATION: " + e.location + "\n⚡ EVOLUTION: " + e.evolution);
        locTv.setTypeface(Typeface.SANS_SERIF);
        locTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        locTv.setLineSpacing(dp(activity, 3f), 1f);
        locTv.setTextColor(0xFFD6E6F4);
        metaCard.addView(locTv);
        box.addView(metaCard, mLp);

        final AlertDialog dlg = new AlertDialog.Builder(activity).setView(sv).create();

        // Action Bar: Share to DEX Chat + Close
        LinearLayout btns = new LinearLayout(activity);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(activity, 14), 0, 0);

        TextView shareBtn = new TextView(activity);
        shareBtn.setText("📤 SHARE TO DEX CHAT");
        shareBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        shareBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        shareBtn.setTextColor(0xFF0A1019);
        shareBtn.setGravity(Gravity.CENTER);
        shareBtn.setPadding(dp(activity, 12), dp(activity, 9), dp(activity, 12), dp(activity, 9));
        shareBtn.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, 0xFF38D9F5));
        shareBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GbaSoundEngine.playSendChime(activity);
                dlg.dismiss();
                if (shareCb != null) {
                    String msg = "📕 [FIRERED POKÉDEX " + e.formattedNo() + "] " + e.name
                        + " (" + e.type1 + (e.type2 != null ? "/" + e.type2 : "") + ") — \""
                        + e.description + "\" | BST:" + e.bst() + " • Loc: " + e.location;
                    shareCb.onShareTextToChat(msg);
                }
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = dp(activity, 8);
        btns.addView(shareBtn, b1);

        TextView closeBtn = new TextView(activity);
        closeBtn.setText("CLOSE");
        closeBtn.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        closeBtn.setTextColor(0xFFFFFFFF);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setPadding(dp(activity, 14), dp(activity, 9), dp(activity, 14), dp(activity, 9));
        closeBtn.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, 0xFF243548));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        btns.addView(closeBtn);
        box.addView(btns);

        sv.addView(box);
        dlg.show();
    }

    private static void addStatBar(Context ctx, LinearLayout parent, String label, int val, int max, int color) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(ctx, 2.2f), 0, dp(ctx, 2.2f));

        TextView l = new TextView(ctx);
        l.setText(label);
        l.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f);
        l.setTextColor(0xFF9EB5CA);
        row.addView(l, new LinearLayout.LayoutParams(dp(ctx, 34), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = new LinearLayout(ctx);
        bar.setBackgroundColor(0xFF1A2B3D);
        float frac = Math.max(0.05f, Math.min(1f, val / (float) max));
        View fill = new View(ctx);
        fill.setBackgroundColor(color);
        bar.addView(fill, new LinearLayout.LayoutParams(0, dp(ctx, 5.5f), frac));
        if (frac < 1f) bar.addView(new View(ctx), new LinearLayout.LayoutParams(0, dp(ctx, 5.5f), 1f - frac));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(ctx, 5.5f), 1f);
        bLp.rightMargin = dp(ctx, 8);
        row.addView(bar, bLp);

        TextView v = new TextView(ctx);
        v.setText(String.valueOf(val));
        v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f);
        v.setTextColor(0xFFFFFFFF);
        v.setGravity(Gravity.END);
        row.addView(v, new LinearLayout.LayoutParams(dp(ctx, 28), ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(row);
    }

    private static TextView makeMiniPill(Context ctx, String text, int bg, float d) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
        tv.setTextColor(0xFFFFFFFF);
        tv.setPadding(dp(ctx, 6), dp(ctx, 2.5f), dp(ctx, 6), dp(ctx, 2.5f));
        tv.setBackground(new DexUiDrawable(DexUiDrawable.TYPE_PILL, d, bg));
        return tv;
    }
}
