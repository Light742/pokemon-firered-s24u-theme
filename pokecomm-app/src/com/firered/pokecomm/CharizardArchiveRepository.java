package com.firered.pokecomm;

import java.util.ArrayList;
import java.util.List;

/**
 * Complete Charizard Archive data powering the CHARIZARD tab:
 *  1. All Charizard evolution stages & ultimate forms (Charmander -> Charmeleon -> Charizard ->
 *     Shiny -> Mega X -> Mega Y -> Gigantamax -> Terastallized) with bespoke HD artwork.
 *  2. Comprehensive chronological Charizard Pokémon TCG Card Archive (1996-2024) with release year,
 *     set details, HP, signature move, illustrator, and collector history.
 *  3. Complete historical Charizard game design evolution across all generations (Gen I -> Gen IX).
 */
public final class CharizardArchiveRepository {

    public static final class EvolutionStage {
        public String name;
        public String badge;
        public String type1;
        public String type2;
        public int type1Color;
        public int type2Color;
        public int imageResId;
        public String trigger;
        public String heightWeight;
        public int hp, atk, def, spa, spd, spe;
        public String description;
    }

    public static final class TcgCardEntry {
        public String year;
        public String title;
        public String setInfo;
        public String rarity;
        public String hpAndMove;
        public String artist;
        public int accentColor;
        public int imageResId;
        public String description;
    }

    public static final class GameEraDesign {
        public String year;
        public String genLabel;
        public String gameTitle;
        public String platform;
        public int imageResId;
        public int accentColor;
        public String designSummary;
        public String keyChanges;
    }

    private static List<EvolutionStage> evoCache;
    private static List<TcgCardEntry> cardCache;
    private static List<GameEraDesign> historyCache;

    public static synchronized List<EvolutionStage> getEvolutions() {
        if (evoCache != null) return evoCache;
        evoCache = new ArrayList<>();

        evoCache.add(evo(
            "CHARMANDER", "#0004 • BASE STAGE", "FIRE", null, 0xFFE64A19, 0,
            R.drawable.zard_evo_charmander,
            "Pallet Town Starter (Prof. Oak)", "2'00\" • 18.7 lbs",
            39, 52, 43, 60, 50, 65,
            "From the time it is born, a flame burns at the tip of its tail. Its life would end if the flame were to go out. In FireRed, it is the iconic starter chosen by Trainers aiming for raw offensive firepower."
        ));

        evoCache.add(evo(
            "CHARMELEON", "#0005 • STAGE 1", "FIRE", null, 0xFFD92B2B, 0,
            R.drawable.zard_evo_charmeleon,
            "Evolves from Charmander at Lv. 16", "3'07\" • 41.9 lbs",
            58, 64, 58, 80, 65, 80,
            "It lashes about with its tail to knock down its foe, then tears up the fallen opponent with razor-sharp claws. Its scales deepen to volcanic crimson as its fierce fighting spirit awakens."
        ));

        evoCache.add(evo(
            "CHARIZARD", "#0006 • STAGE 2 • FIRERED MASCOT", "FIRE", "FLYING", 0xFFE63946, 0xFF5A7AD8,
            R.drawable.zard_evo_charizard,
            "Evolves from Charmeleon at Lv. 36", "5'07\" • 199.5 lbs",
            78, 84, 78, 109, 85, 100,
            "The legendary cover mascot of Pokémon FireRed! Its wings carry it up to 4,600 feet high, unleashing fire intense enough to melt boulders. It seeks only worthy opponents in battle."
        ));

        evoCache.add(evo(
            "SHINY CHARIZARD", "#0006 ★ • GEN III ICON", "FIRE", "FLYING", 0xFF2B2D42, 0xFFD92B2B,
            R.drawable.zard_evo_shiny,
            "Ultra-Rare 1/8192 Encounter in FireRed", "5'07\" • 199.5 lbs",
            78, 84, 78, 109, 85, 100,
            "Pokémon FireRed & Gen III permanently redesigned Shiny Charizard from Gen II's purple palette into the legendary obsidian Jet-Black body with crimson inner wings — widely considered the greatest shiny Pokémon of all time."
        ));

        evoCache.add(evo(
            "MEGA CHARIZARD X", "MEGA EVOLUTION • CHARIZARDITE X", "FIRE", "DRAGON", 0xFF1D63B8, 0xFF38D9F5,
            R.drawable.zard_evo_mega_x,
            "Mega Evolve holding Charizardite X (Gen VI)", "5'07\" • 243.6 lbs",
            78, 130, 111, 130, 85, 100,
            "The overwhelming power of Mega Evolution turns its body charcoal black and its flames scorching electric blue. Finally gaining the coveted Dragon typing with Tough Claws boosting contact attacks."
        ));

        evoCache.add(evo(
            "MEGA CHARIZARD Y", "MEGA EVOLUTION • CHARIZARDITE Y", "FIRE", "FLYING", 0xFFFF6B1A, 0xFFFFB703,
            R.drawable.zard_evo_mega_y,
            "Mega Evolve holding Charizardite Y (Gen VI)", "5'07\" • 221.6 lbs",
            78, 104, 78, 159, 115, 100,
            "Streamlined for blistering aerial supremacy with massive serrated wings and wrist fins. Its Drought ability summons harsh sunlight instantly, pushing its monstrous 159 Sp. Atk Fire moves to apocalyptic heat."
        ));

        evoCache.add(evo(
            "GIGANTAMAX CHARIZARD", "G-MAX FORM • GEN VIII TITAN", "FIRE", "FLYING", 0xFFD92B2B, 0xFFFF9F1C,
            R.drawable.zard_evo_gmax,
            "Gigantamax Factor in Power Spots (Gen VIII)", "91'10\"+ • ??? lbs",
            78, 84, 78, 109, 85, 100,
            "Towering over 91 feet tall as Champion Leon's undefeated ace! Its wings become pure roaring curtains of flame exceeding 3,600°F, unleashing G-Max Wildfire which engulfs the entire battlefield in fire for 4 turns."
        ));

        evoCache.add(evo(
            "TERASTALLIZED CHARIZARD", "TERA CROWN • GEN IX UNRIVALED", "FIRE", "TERA CRYSTAL", 0xFFB84AE0, 0xFFFFD036,
            R.drawable.zard_evo_tera,
            "7-Star Mighty Unrivaled Tera Raid (Gen IX)", "5'07\" • Crystalline",
            78, 84, 78, 109, 85, 100,
            "Crowned with gleaming crystalline facets and a blazing Tera jewel, Charizard headlined Pokémon Scarlet & Violet's very first 7-Star Black Crystal Tera Raid event in December 2022."
        ));

        return evoCache;
    }

    public static synchronized List<TcgCardEntry> getTcgCards() {
        if (cardCache != null) return cardCache;
        cardCache = new ArrayList<>();

        cardCache.add(card("1996 / 1999", "CHARIZARD (BASE SET HOLO)", "Base Set #4/102 • Original WotC / Media Factory",
            "HOLO RARE • GRAIL", "120 HP • Energy Burn / Fire Spin (100)", "Mitsuhiro Arita",
            0xFFFFB703, R.drawable.tcg_01_base1_4,
            "Made in October 1996 (Japan) and January 1999 (English). The most legendary trading card in history — featuring sparkling cosmos/starlight foil behind Arita's roaring Charizard. 1st Edition Shadowless PSA 10 copies have sold for over $400,000."));

        cardCache.add(card("2000", "DARK CHARIZARD", "Team Rocket #4/82 • Wizards of the Coast",
            "HOLO RARE", "80 HP • Nail Flick / Continuous Fireball", "Ken Sugimori",
            0xFFE63946, R.drawable.tcg_02_base5_4,
            "Released April 2000 in the Team Rocket expansion. The first villainous 'Dark' Charizard card, trading high HP for explosive coin-flip damage under Team Rocket's control."));

        cardCache.add(card("2000", "BLAINE'S CHARIZARD", "Gym Challenge #2/132 • Wizards of the Coast",
            "HOLO RARE", "100 HP • Roaring Flames / Flame Jet", "Ken Sugimori",
            0xFFFF6B1A, R.drawable.tcg_03_gym2_2,
            "Released October 2000 as Cinnabar Island Gym Leader Blaine's ultimate ace. Famous for a first-print Fighting Energy symbol misprint on Roaring Flames, later corrected in limited late runs."));

        cardCache.add(card("2002", "SHINING CHARIZARD", "Neo Destiny #107/105 • Secret Rare",
            "SHINING SECRET", "100 HP • White-Hot Flame (100)", "Hironobu Yoshida",
            0xFF38D9F5, R.drawable.tcg_04_neo4_107,
            "Made in February 2002 as the final Neo-era treasure. The very first Shiny Charizard ever printed in the TCG, featuring raised metallic silver-black foil etched exclusively onto Charizard's body."));

        cardCache.add(card("2002", "CRYSTAL CHARIZARD", "Skyridge #146/144 • e-Card Secret Rare",
            "CRYSTAL SECRET", "110 HP • Crystal Type / Fireblast / Dragon Tail", "Kouki Saitou",
            0xFFB84AE0, R.drawable.tcg_05_ecard3_146,
            "Released in 2002–2003 in Wizards of the Coast's final expansion, Skyridge. Its Crystal Type Poké-Body let it shift into Fire, Lightning, or Fighting type — making it one of the scarcest English Charizards ever made."));

        cardCache.add(card("2004", "CHARIZARD ex (FIRERED & LEAFGREEN)", "EX FireRed & LeafGreen #105/112",
            "ULTRA RARE ex", "160 HP • Energy Flame / Slash / Burn Down (200)", "Mitsuhiro Arita",
            0xFFE63946, R.drawable.tcg_06_ex6_105,
            "Made in August 2004 directly alongside Pokémon FireRed for Game Boy Advance! Boasted a then-record 160 HP and massive 200-damage Burn Down attack with blazing silver-bordered holo artwork."));

        cardCache.add(card("2006", "CHARIZARD ★ GOLD STAR (DELTA)", "EX Dragon Frontiers #100/101",
            "GOLD STAR GRAIL", "90 HP • Rotating Claws / Dark Swirl (150)", "Masakazu Fukuda",
            0xFFFFD036, R.drawable.tcg_07_ex15_100,
            "Released November 2006 as a Darkness-type Delta Species Shiny Charizard! Pulled roughly 1 in every 72 packs, its jet-black lightning art makes it one of the highest-value modern-vintage grails."));

        cardCache.add(card("2009", "CHARIZARD G LV.X", "Platinum: Supreme Victors #143/147",
            "LV.X ULTRA RARE", "120 HP • Call for Power / Malevolent Fire (150)", "Wataru Kawahara",
            0xFFFF6B1A, R.drawable.tcg_08_pl3_143,
            "Made in August 2009 during the Diamond & Pearl / Platinum era. Showcased Charizard bursting dynamically past the silver metallic card frame as Team Galactic's powerhouse."));

        cardCache.add(card("2012", "SHINY CHARIZARD (SECRET RARE)", "Black & White: Plasma Storm #136/135",
            "GOLD SECRET RARE", "160 HP • Split Bomb / Scorching Fire (150)", "Ayaka Yoshida",
            0xFFFFD036, R.drawable.tcg_09_bw8_136,
            "Released February 2013 (JP Dec 2012). Featured textured gold borders and a gleaming jet-black Shiny Charizard surging upward through fiery smoke."));

        cardCache.add(card("2014", "M CHARIZARD-EX (MEGA X)", "XY Flashfire #69/106 • Dragon Type",
            "MEGA ULTRA RARE", "230 HP • Wild Blaze (300)", "5ban Graphics",
            0xFF38D9F5, R.drawable.tcg_10_xy2_69,
            "Made in May 2014 celebrating Mega Evolution! Debuted Dragon-type Mega Charizard X unleashing 300-damage Wild Blaze with bold Japanese katakana attack art across the card."));

        cardCache.add(card("2014", "M CHARIZARD-EX (MEGA Y)", "XY Flashfire #13/106 • Fire Type",
            "MEGA ULTRA RARE", "220 HP • Crimson Dive (300)", "5ban Graphics",
            0xFFFF6B1A, R.drawable.tcg_10y_xy2_13,
            "Made in May 2014 alongside Mega X. Showcases Fire-type Mega Charizard Y plunging forward in flames with its blazing 300-damage Crimson Dive attack."));

        cardCache.add(card("2014", "M CHARIZARD-EX X (SECRET RARE)", "XY Flashfire #108/106 • Gold Border",
            "MEGA SECRET RARE", "230 HP • Wild Blaze (300)", "5ban Graphics",
            0xFFFFD036, R.drawable.tcg_10b_xy2_108,
            "The ultra-rare gold-framed Secret Rare chase card of XY Flashfire (#108/106), gleaming with metallic gold borders and blue flames."));

        cardCache.add(card("2016", "CHARIZARD HOLO (XY EVOLUTIONS)", "XY Evolutions #11/108 • 20th Anniversary",
            "HOLO RARE", "150 HP • Energy Burn / Fire Spin (200)", "Mitsuhiro Arita",
            0xFFFFB703, R.drawable.tcg_11_xy12_11,
            "Made in November 2016 for Pokémon's 20th Anniversary. Faithfully recreated the iconic 1999 Base Set frame and artwork while scaling HP and damage for modern gameplay."));

        cardCache.add(card("2019", "SHINY CHARIZARD-GX (HIDDEN FATES)", "Hidden Fates Shiny Vault #SV49/SV94",
            "SHINY FULL ART", "250 HP • Wing Attack / Crimson Storm (300) / Raging Out-GX", "5ban Graphics",
            0xFFE63946, R.drawable.tcg_12_sma_sv49,
            "Released August 2019 in Hidden Fates. This etched black-and-silver Shiny Charizard-GX became the defining chase card of the late Sun & Moon era."));

        cardCache.add(card("2020", "CHARIZARD VMAX (DARKNESS ABLAZE)", "Sword & Shield: Darkness Ablaze #20/189",
            "VMAX ULTRA RARE", "330 HP • Claw Slash (100) / G-Max Wildfire (300)", "aky CG Works",
            0xFFFF6B1A, R.drawable.tcg_13_swsh3_20,
            "Made in August 2020. Brought Gigantamax Charizard to the TCG with an enormous 330 HP and blazing full-bleed textured etching."));

        cardCache.add(card("2021", "CELEBRATIONS CLASSIC CHARIZARD", "Celebrations Classic Collection #4/102",
            "25TH ANNIVERSARY", "120 HP • Energy Burn / Fire Spin (100)", "Mitsuhiro Arita",
            0xFFFFD036, R.drawable.tcg_14_cel25c_4,
            "Made in October 2021 for Pokémon's 25th Anniversary. Combines the exact 1999 Base Set stats and Arita artwork with modern confetti-holo texture and the golden 25th Pikachu stamp."));

        cardCache.add(card("2022", "CHARIZARD V (ALTERNATE ART)", "Sword & Shield: Brilliant Stars #154/172",
            "ALT ART ULTRA", "220 HP • Incinerate (90) / Heat Blast (180)", "Ryota Murayama",
            0xFFE63946, R.drawable.tcg_15_swsh9_154,
            "Made in February 2022. Universally praised as one of the greatest modern artworks — depicting an intense mid-air clash between Charizard and Venusaur in a glowing forest clearing."));

        cardCache.add(card("2023", "CHARIZARD ex (OBSIDIAN FLAMES TERA)", "Obsidian Flames #223/197 • Special Illustration",
            "TERA DARK SIR", "330 HP • Infernal Reign / Burning Darkness (180+)", "Akira Egawa",
            0xFFB84AE0, R.drawable.tcg_16_sv3_223,
            "Released August 2023. Debuted Terastallized Darkness-type Charizard ex — both a top World Championship tournament deck staple and a dazzling crystalline art masterpiece."));

        cardCache.add(card("2023", "CHARIZARD ex (POKÉMON 151 SIR)", "Scarlet & Violet — 151 #199/165",
            "SPECIAL ILLUS. RARE", "330 HP • Brave Wing / Explosive Vortex (330)", "miki kudo",
            0xFFFF9F1C, R.drawable.tcg_17_sv3pt5_199,
            "Released September 2023 celebrating the original 151 Kanto Pokédex! Features a breathtaking sunset canyon painting where Charmander and Charmeleon climb the cliffs before Charizard takes flight."));

        cardCache.add(card("2024", "SHINY TERA CHARIZARD ex SIR", "Scarlet & Violet: Paldean Fates #234/091",
            "SHINY TERA SIR", "330 HP • Infernal Reign / Burning Darkness (180+)", "Akira Egawa",
            0xFFE63946, R.drawable.tcg_18_sv4pt5_234,
            "Made in January 2024 in Paldean Fates. Unites Shiny Jet-Black Charizard with Terastallized crystal geometry and roaring golden-crimson lightning."));

        return cardCache;
    }

    public static synchronized List<GameEraDesign> getGameHistory() {
        if (historyCache != null) return historyCache;
        historyCache = new ArrayList<>();

        historyCache.add(era("1996", "GEN I (JP)", "Pokémon Red & Green / Blue", "Game Boy (8-Bit)",
            R.drawable.zard_era_1996_rg, 0xFF8FB86E,
            "Charizard's classic original Game Boy era sprite. Stockier body, fierce flared wings, and iconic Super Game Boy orange-red tint that kicked off Pokémania worldwide.",
            "• First-ever cover star of Pokémon Red\n• Iconic Fire/Flying final starter blueprint"));

        historyCache.add(era("1998", "GEN I (YELLOW)", "Pokémon Yellow: Special Pikachu", "Game Boy / Game Boy Color",
            R.drawable.zard_era_1998_y, 0xFFE63946,
            "Completely redrawn for Pokémon Yellow to closely mirror Ken Sugimori's official artwork and the hit TV anime series.",
            "• Refined dragon snout & wing silhouette\n• Enhanced fiery orange-crimson SGB/GBC palette"));

        historyCache.add(era("1999–2000", "GEN II", "Pokémon Gold, Silver & Crystal", "Game Boy Color",
            R.drawable.zard_era_1999_gsc, 0xFFFFB703,
            "Full-color GBC sprites brought vibrant orange scales and deep teal inner wings to handheld battles for the first time. Crystal introduced animated entry sprites.",
            "• First Shiny Charizard (originally Purple w/ dark green wings in Gen II!)\n• First flame animation upon entering battle"));

        historyCache.add(era("2004", "GEN III • MASCOT", "Pokémon FireRed & LeafGreen", "Game Boy Advance (16-Bit)",
            R.drawable.zard_era_2004_frlg, 0xFFFF4D2D,
            "The golden era of Pokémon FireRed! Authentic 64×64 GBA battle sprite with sharp outlines, vibrant orange-teal wings, and the permanent redesign of Shiny Charizard into Jet-Black & Crimson.",
            "• Official Pokémon FireRed title screen & box mascot\n• Debuted the iconic Black & Red Shiny Charizard\n• Added Blast Burn ultimate move & FireRed Habitat Dex"));

        historyCache.add(era("2006–2009", "GEN IV", "Diamond, Pearl, Platinum & HG/SS", "Nintendo DS",
            R.drawable.zard_era_2006_hgss, 0xFF38D9F5,
            "Expanded 80×80 high-resolution pixel sprites with deeper contrast, sharper wing claws, and overworld following sprites behind the Trainer in HeartGold & SoulSilver.",
            "• First 3D-textured battle stages beneath 2D sprites\n• Red's Lv. 84 Charizard boss battle atop Mt. Silver"));

        historyCache.add(era("2010–2012", "GEN V", "Pokémon Black, White & B2/W2", "Nintendo DS",
            R.drawable.zard_era_2010_bw, 0xFFFF9F1C,
            "Peak of 2D pixel animation — every frame of Charizard's battle sprite continuously breathed, beat its wings, and flickered its blazing tail flame without pausing.",
            "• Continuous 60fps skeletal-pixel sprite animation\n• Dynamic camera zoom during intense fire attacks"));

        historyCache.add(era("2013", "GEN VI • 3D & MEGA", "Pokémon X & Y / ORAS", "Nintendo 3DS",
            R.drawable.zard_era_2013_xy, 0xFF38D9F5,
            "Landmark jump to full cel-shaded 3D models with bold ink outlines and perpetual mid-air flying pose. Introduced TWO distinct Mega Evolutions: Mega Charizard X (Black/Blue Dragon) and Mega Charizard Y (Solar Ace).",
            "• First mainline cel-shaded 3D Charizard model\n• Mega Charizard X & Mega Charizard Y debut"));

        historyCache.add(era("2016–2018", "GEN VII • HD SWITCH", "Sun, Moon & Let's Go, Pikachu!/Eevee!", "Nintendo 3DS / Switch",
            R.drawable.zard_era_2019_home, 0xFFFFB703,
            "Charizard became Alola's Poké Ride Glide mount and returned to Kanto in full 1080p HD on Nintendo Switch in Let's Go, allowing Trainers to fly high above Pallet Town and Viridian City on its back!",
            "• High-definition lighting & smooth Switch shaders\n• Ridable flying Charizard over Kanto's overworld"));

        historyCache.add(era("2019", "GEN VIII • GIGANTAMAX", "Pokémon Sword & Shield", "Nintendo Switch",
            R.drawable.zard_real_gmax, 0xFFE63946,
            "Crowned as Galar Champion Leon's undefeated partner! Gained the towering Gigantamax form featuring living wings of pure roaring wildfire and glowing molten chest markings.",
            "• Gigantamax Charizard + signature G-Max Wildfire\n• Enhanced fiery particle shaders on stadium battles"));

        historyCache.add(era("2022–2024", "GEN IX • NEXT-GEN HD", "Pokémon Scarlet & Violet", "Nintendo Switch",
            R.drawable.zard_hist_2023, 0xFFB84AE0,
            "Completely rebuilt PBR 3D mesh with realistic finely-bumped reptilian skin scales, translucent leathery wing membranes, expressive eyes, grounded battle stance, and sparkling crystalline Terastallization!",
            "• Realistic PBR scale textures & lighting reflections\n• Returned to grounded roaring stance from classic FireRed\n• Headlined the first-ever 7-Star Mighty Tera Raid"));

        return historyCache;
    }

    private static EvolutionStage evo(
        String name, String badge, String t1, String t2, int c1, int c2, int img,
        String trigger, String hw, int hp, int atk, int def, int spa, int spd, int spe, String desc
    ) {
        EvolutionStage e = new EvolutionStage();
        e.name = name;
        e.badge = badge;
        e.type1 = t1;
        e.type2 = t2;
        e.type1Color = c1;
        e.type2Color = c2;
        e.imageResId = img;
        e.trigger = trigger;
        e.heightWeight = hw;
        e.hp = hp;
        e.atk = atk;
        e.def = def;
        e.spa = spa;
        e.spd = spd;
        e.spe = spe;
        e.description = desc;
        return e;
    }

    private static TcgCardEntry card(
        String year, String title, String setInfo, String rarity, String hpAndMove,
        String artist, int accent, int img, String desc
    ) {
        TcgCardEntry c = new TcgCardEntry();
        c.year = year;
        c.title = title;
        c.setInfo = setInfo;
        c.rarity = rarity;
        c.hpAndMove = hpAndMove;
        c.artist = artist;
        c.accentColor = accent;
        c.imageResId = img;
        c.description = desc;
        return c;
    }

    private static GameEraDesign era(
        String year, String gen, String game, String plat, int img, int accent, String sum, String changes
    ) {
        GameEraDesign g = new GameEraDesign();
        g.year = year;
        g.genLabel = gen;
        g.gameTitle = game;
        g.platform = plat;
        g.imageResId = img;
        g.accentColor = accent;
        g.designSummary = sum;
        g.keyChanges = changes;
        return g;
    }
}
