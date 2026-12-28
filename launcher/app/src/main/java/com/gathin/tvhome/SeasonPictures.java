package com.gathin.tvhome;

/**
 * The pictures behind Home for each scene (Season), what moves over each (SeasonView), and where its lights are. Written by
 * launcher/seasons/make_pictures.py; how they are made and from what is in launcher/seasons/CREDITS.md.
 */
final class SeasonPictures {
    final String scene, moves;
    /** For Home in light, by day; else for the dark one. */
    final boolean day;
    /** The picture; what falls over it and what flies over it, turned once round in 3D, or 0 (SeasonView.FRAMES). */
    final int picture, strip, wings;
    /** Bulbs that twinkle and gold that catches the light: x, y on a 960 by 540 screen, colour. */
    final int[] lights;
    /** A flame's glow: x, y, radius, colour. */
    final int[] glow;
    /** The candles, in tenths of a dp: foot x, foot y, height of the flame. */
    final int[] flames;

    private SeasonPictures(String scene, boolean day, int picture, String moves, int strip, int wings, int[] lights, int[] glow, int[] flames) {
        this.scene = scene;
        this.day = day;
        this.picture = picture;
        this.moves = moves;
        this.strip = strip;
        this.wings = wings;
        this.lights = lights;
        this.glow = glow;
        this.flames = flames;
    }

    /** The date's picture for a scene, another one each day when it has several; null when it has none for that light. */
    static SeasonPictures of(String scene, boolean day, long date) {
        int n = 0;
        for (SeasonPictures p : ALL) if (p.day == day && p.scene.equals(scene)) n++;
        if (n == 0) return null;
        int k = (int) Math.floorMod(date, (long) n);
        for (SeasonPictures p : ALL) if (p.day == day && p.scene.equals(scene) && k-- == 0) return p;
        return null;
    }

    private static final SeasonPictures[] ALL = {
            new SeasonPictures("christmas", false, R.drawable.season_christmas_night, "snow", R.drawable.season_strip_snow, 0,
                    new int[] {618, 121, 0x7AACFF, 656, 94, 0xFFF2ED, 673, 94, 0xFFF2EC, 697, 284, 0xFFC363, 690, 169, 0xFFC353, 619, 244, 0xFFDFCA, 613, 275, 0xFFA52A, 661, 251, 0xFFBA3E, 682, 146, 0xFFC366, 678, 134, 0xFFD99C, 682, 285, 0xFFB026, 632, 286, 0xFF761C, 693, 183, 0xFFB727, 669, 109, 0xFFF0C4, 714, 250, 0xFFAD4B, 646, 287, 0xFF781A, 639, 169, 0xFFC972, 698, 201, 0xFFD29A, 718, 272, 0xFFB252, 658, 115, 0xFFE3B9, 704, 230, 0xFFC264, 649, 136, 0xFFEDD3, 703, 216, 0xFFBC5C, 626, 207, 0xFFD793, 673, 120, 0xFFE5BE, 663, 263, 0xFFC253, 628, 229, 0xFFCD76, 617, 258, 0xFFC15B, 664, 282, 0xFFB13D, 663, 236, 0xFFBB57, 669, 225, 0xFF6A10, 651, 233, 0xFFBB56, 674, 248, 0xFFAC47, 657, 127, 0xFFC77E, 652, 269, 0xFFBC3C, 638, 236, 0xFF9B21, 649, 249, 0xFFB95C, 699, 241, 0xFF6E46, 636, 189, 0xFFAC5F, 688, 235, 0xFFA554, 685, 272, 0xFFAF55, 631, 246, 0xFFCD86, 673, 270, 0xFFBF63, 664, 213, 0xFFC661, 646, 157, 0xFFD283, 707, 276, 0xFF962B, 627, 272, 0xFF772F, 652, 218, 0xFF9E52, 665, 136, 0xFFAA6A, 678, 164, 0xFF9453, 674, 205, 0xFFAC32, 693, 223, 0xFF8235, 670, 173, 0xFFBE4B, 690, 249, 0xFFB55E, 688, 194, 0xFFC665, 662, 196, 0xFFB64F, 706, 261, 0xFF5E22, 683, 260, 0xFF8242, 670, 147, 0xFFCC71, 650, 172, 0xFF9650},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("christmas", true, R.drawable.season_christmas_day, "snow", R.drawable.season_strip_snow, 0,
                    new int[] {661, 251, 0xFFEFCE, 664, 262, 0xFFF4DB, 667, 222, 0xFF7065, 674, 248, 0xFFD1C3, 664, 235, 0xFFE8CF, 684, 270, 0xFFD9B4, 687, 234, 0xFFBAAB, 675, 163, 0xFFCAAA, 673, 212, 0xFFECCC, 690, 249, 0xFFD1A7, 647, 232, 0xFFE8CB, 681, 152, 0xFFB98A, 651, 268, 0xFFEFB5, 698, 268, 0xFFE9D9, 668, 146, 0xFFD49C, 686, 283, 0xFFD577, 691, 178, 0xFFEE9E, 663, 195, 0xFFE0A8, 661, 211, 0xFFD2AD, 663, 161, 0xFFDEB1, 687, 218, 0xFFE3CB, 685, 202, 0xFFE8CB, 666, 133, 0xFFBE91, 664, 281, 0xFFDAB4, 670, 174, 0xFFE7C8, 648, 249, 0xFFDAB7},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("winter", false, R.drawable.season_winter_night, "snow", R.drawable.season_strip_snow, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {7284, 2859, 65}),
            new SeasonPictures("winter", true, R.drawable.season_winter_day, "snow", R.drawable.season_strip_snow, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("spring", false, R.drawable.season_spring_night, "petals", R.drawable.season_strip_petals, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("spring", true, R.drawable.season_spring_day, "petals", R.drawable.season_strip_petals, R.drawable.season_strip_butterfly,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("summer", false, R.drawable.season_summer_night, "glints", 0, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("summer", true, R.drawable.season_summer_day, "glints", 0, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("autumn", false, R.drawable.season_autumn_night, "leaves", R.drawable.season_strip_leaves, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("autumn", true, R.drawable.season_autumn_day, "leaves", R.drawable.season_strip_leaves, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("halloween", false, R.drawable.season_halloween_night, "leaves", R.drawable.season_strip_leaves, R.drawable.season_strip_bat,
                    new int[] {},
                    new int[] {652, 235, 105, 0xFF9A42, 857, 240, 62, 0xFF9A42},
                    new int[] {5780, 2613, 158, 6104, 2783, 160, 8319, 2701, 158, 9641, 2583, 156, 3507, 2694, 156}),
            new SeasonPictures("halloween", true, R.drawable.season_halloween_day, "leaves", R.drawable.season_strip_leaves, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {5780, 2613, 158, 6104, 2783, 160, 8319, 2701, 158, 9641, 2583, 156, 3507, 2694, 156}),
            new SeasonPictures("new-year", false, R.drawable.season_new_year_night, "fireworks", 0, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("new-year", true, R.drawable.season_new_year_day, "gold", R.drawable.season_strip_gold, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("july-14", false, R.drawable.season_july_14_night, "fireworks", 0, 0,
                    new int[] {662, 115, 0xFFE6D1, 662, 130, 0xFFCB97, 669, 160, 0xFFAC5E, 668, 144, 0xFFC598, 666, 255, 0xFF9E52, 655, 192, 0xFFC79F, 657, 179, 0xFFC6A4, 649, 217, 0xFFC598, 675, 225, 0xFFA356, 670, 179, 0xFFAB6E, 675, 200, 0xFFC399, 659, 152, 0xFFDAC5, 664, 217, 0xFFB87A, 655, 206, 0xFFAC6C, 653, 240, 0xFFD7C2, 681, 239, 0xFFC19C, 638, 250, 0xFFE1DF, 681, 269, 0xFFC997, 652, 264, 0xFFEADE, 687, 257, 0xFFA768, 658, 165, 0xFFD1B1, 645, 274, 0xFFAF64, 692, 288, 0xFFECD6, 637, 265, 0xFFB17B, 677, 213, 0xFFB985, 636, 287, 0xFFE8CE, 693, 275, 0xFFAF78, 653, 252, 0xFFA55A, 650, 291, 0xFFB56F, 672, 288, 0xFFB06C, 654, 228, 0xFF923D},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("july-14", true, R.drawable.season_july_14_day, "tricolour", R.drawable.season_strip_confetti, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("hearts", false, R.drawable.season_hearts_night, "roses", R.drawable.season_strip_roses, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {8455, 1923, 206, 8876, 2294, 208, 8112, 2605, 209}),
            new SeasonPictures("hearts", true, R.drawable.season_hearts_day, "roses", R.drawable.season_strip_roses, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {8455, 1923, 206, 8876, 2294, 208, 8112, 2605, 209}),
            new SeasonPictures("party", false, R.drawable.season_party_night, "confetti", R.drawable.season_strip_confetti, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {7008, 1005, 159, 6774, 985, 158, 6453, 989, 158, 6281, 1013, 160, 6391, 1040, 161, 6703, 1049, 162, 6979, 1033, 161}),
            new SeasonPictures("party", true, R.drawable.season_party_day, "confetti", R.drawable.season_strip_confetti, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {7008, 1005, 159, 6774, 985, 158, 6453, 989, 158, 6281, 1013, 160, 6391, 1040, 161, 6703, 1049, 162, 6979, 1033, 161}),
            new SeasonPictures("easter", false, R.drawable.season_easter_night, "fireflies", 0, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("easter", true, R.drawable.season_easter_day, "petals", R.drawable.season_strip_petals, R.drawable.season_strip_butterfly,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("epiphany", false, R.drawable.season_epiphany_night, "motes", 0, 0,
                    new int[] {671, 83, 0xFFD0A4, 640, 88, 0xFFD2A6, 714, 88, 0xFFD5AD, 708, 99, 0xFF9F22, 669, 95, 0xFF9A17, 749, 99, 0xFFD8B3, 634, 99, 0xFFD0A2, 720, 107, 0xFFDDAE, 750, 137, 0xFF870C, 708, 111, 0xFF9F11, 738, 153, 0xFFA635, 646, 131, 0xFF9829, 682, 102, 0xFFD5AE, 682, 144, 0xFF8809},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("epiphany", true, R.drawable.season_epiphany_day, "motes", 0, 0,
                    new int[] {685, 110, 0xFFD193, 708, 110, 0xFFA13E, 670, 104, 0xFFA757, 699, 122, 0xFFC98B, 719, 105, 0xFFDEA3, 738, 152, 0xFFAC45, 692, 160, 0xFF6025, 738, 127, 0xFF9E2F, 651, 111, 0xFFCE96, 697, 107, 0xFFF9F1, 746, 141, 0xFFA340, 645, 122, 0xFFA12B, 671, 89, 0xFFD78F, 707, 148, 0xFF8E14},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("carnival", false, R.drawable.season_carnival_night, "confetti", R.drawable.season_strip_confetti, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("carnival", true, R.drawable.season_carnival_day, "confetti", R.drawable.season_strip_confetti, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("may-1", false, R.drawable.season_may_1_night, "motes", 0, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("may-1", true, R.drawable.season_may_1_day, "motes", 0, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("mothers-day", false, R.drawable.season_mothers_day_night, "petals", R.drawable.season_strip_petals, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("mothers-day", true, R.drawable.season_mothers_day_day, "petals", R.drawable.season_strip_petals, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {})};
}
