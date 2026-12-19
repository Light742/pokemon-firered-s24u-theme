package com.firered.pokecomm;

import android.content.Context;
import android.text.TextUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Exclusive Pokémon FireRed Pokédex (#001-#151 Kanto) loaded from assets/firered_pokedex.tsv.
 * Contains authentic Pokémon FireRed descriptions, habitats, FireRed version-exclusive flags,
 * Gen III base stats, evolution chains, and FireRed catch locations.
 */
public final class FireRedPokedexRepository {

    public static final class DexEntry {
        public int dexNo;
        public String name;
        public String species;
        public String type1;
        public String type2;
        public int hp, atk, def, spa, spd, spe;
        public String habitat;
        public boolean frExclusive;
        public String location;
        public String evolution;
        public String description;

        public String formattedNo() {
            return String.format(Locale.US, "#%03d", dexNo);
        }

        public int bst() {
            return hp + atk + def + spa + spd + spe;
        }
    }

    private static List<DexEntry> cachedAll = null;

    public static synchronized List<DexEntry> loadAll(Context ctx) {
        if (cachedAll != null && !cachedAll.isEmpty()) return cachedAll;
        cachedAll = new ArrayList<>(151);
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(
                ctx.getAssets().open("firered_pokedex.tsv"), StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] cols = line.split("\t", -1);
                if (cols.length < 16) continue;
                DexEntry e = new DexEntry();
                e.dexNo = parseInt(cols[0], 0);
                e.name = cols[1];
                e.species = cols[2];
                e.type1 = cols[3];
                e.type2 = TextUtils.isEmpty(cols[4]) ? null : cols[4];
                e.hp = parseInt(cols[5], 50);
                e.atk = parseInt(cols[6], 50);
                e.def = parseInt(cols[7], 50);
                e.spa = parseInt(cols[8], 50);
                e.spd = parseInt(cols[9], 50);
                e.spe = parseInt(cols[10], 50);
                e.habitat = cols[11];
                e.frExclusive = "1".equals(cols[12].trim());
                e.location = cols[13];
                e.evolution = cols[14];
                e.description = cols[15];
                cachedAll.add(e);
            }
        } catch (Throwable ignored) {
        } finally {
            if (br != null) {
                try { br.close(); } catch (Throwable ignored) {}
            }
        }
        return cachedAll;
    }

    public static List<DexEntry> filter(Context ctx, String filterKey, String query) {
        List<DexEntry> all = loadAll(ctx);
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        List<DexEntry> out = new ArrayList<>();

        for (DexEntry e : all) {
            if (!matchesFilter(e, filterKey)) continue;
            if (!q.isEmpty()) {
                boolean hit = e.name.toLowerCase(Locale.US).contains(q)
                    || e.formattedNo().contains(q)
                    || String.valueOf(e.dexNo).equals(q)
                    || e.type1.toLowerCase(Locale.US).contains(q)
                    || (e.type2 != null && e.type2.toLowerCase(Locale.US).contains(q))
                    || e.habitat.toLowerCase(Locale.US).contains(q)
                    || e.description.toLowerCase(Locale.US).contains(q)
                    || e.location.toLowerCase(Locale.US).contains(q);
                if (!hit) continue;
            }
            out.add(e);
        }
        return out;
    }

    private static boolean matchesFilter(DexEntry e, String filterKey) {
        if (TextUtils.isEmpty(filterKey) || "ALL".equals(filterKey)) return true;
        if ("FR_EXCLUSIVE".equals(filterKey)) return e.frExclusive;
        if ("STARTERS".equals(filterKey)) return e.dexNo >= 1 && e.dexNo <= 9;
        if ("LEGENDARY".equals(filterKey)) return e.dexNo == 144 || e.dexNo == 145 || e.dexNo == 146 || e.dexNo == 150 || e.dexNo == 151;
        return filterKey.equalsIgnoreCase(e.type1) || (e.type2 != null && filterKey.equalsIgnoreCase(e.type2));
    }

    /**
     * Real official HD Pokémon artwork (all #001-#151 bundled flat in assets/ as dex_XXX.jpg)
     * and authentic GBA FireRed/LeafGreen battle sprites (assets/fr_XXX.png).
     * Kept flat in assets/ to avoid Windows aapt2 subdirectory backslash path bugs.
     */
    public static String getOfficialArtAssetPath(int dexNo) {
        if (dexNo < 1 || dexNo > 151) return null;
        return String.format(Locale.US, "dex_%03d.jpg", dexNo);
    }

    public static String getFrlgSpriteAssetPath(int dexNo) {
        if (dexNo < 1 || dexNo > 151) return null;
        return String.format(Locale.US, "fr_%03d.png", dexNo);
    }

    public static android.graphics.Bitmap loadAssetBitmapSync(Context ctx, String assetPath) {
        if (TextUtils.isEmpty(assetPath)) return null;
        java.io.InputStream in = null;
        try {
            in = ctx.getAssets().open(assetPath);
            return android.graphics.BitmapFactory.decodeStream(in);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public static int getTypeColor(String type) {
        if (type == null) return 0xFF4A6075;
        switch (type.toUpperCase(Locale.US)) {
            case "FIRE":     return 0xFFE63946;
            case "WATER":    return 0xFF2274D8;
            case "GRASS":    return 0xFF2FA858;
            case "ELECTRIC": return 0xFFD8A000;
            case "PSYCHIC":  return 0xFFD83B78;
            case "ICE":      return 0xFF38BFD6;
            case "DRAGON":   return 0xFF6B4AE0;
            case "POISON":   return 0xFF9B42C8;
            case "GROUND":   return 0xFFC28E36;
            case "ROCK":     return 0xFF968052;
            case "FLYING":   return 0xFF5A7AD8;
            case "BUG":      return 0xFF7FA828;
            case "FIGHTING": return 0xFFC4422B;
            case "GHOST":    return 0xFF624998;
            case "STEEL":    return 0xFF6D8399;
            case "NORMAL":
            default:         return 0xFF788591;
        }
    }

    public static String getTypeEmoji(String type) {
        if (type == null) return "●";
        switch (type.toUpperCase(Locale.US)) {
            case "FIRE":     return "🔥";
            case "WATER":    return "💧";
            case "GRASS":    return "🌿";
            case "ELECTRIC": return "⚡";
            case "PSYCHIC":  return "🔮";
            case "ICE":      return "❄";
            case "DRAGON":   return "🐉";
            case "POISON":   return "☠";
            case "GROUND":   return "⛰";
            case "ROCK":     return "🪨";
            case "FLYING":   return "🪽";
            case "BUG":      return "🐞";
            case "FIGHTING": return "🥊";
            case "GHOST":    return "👻";
            case "STEEL":    return "⚙";
            default:         return "★";
        }
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable e) { return def; }
    }
}
