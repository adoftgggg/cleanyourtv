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
                    new int[] {618, 121, 0x7AACFF, 664, 88, 0xFFEEDE, 694, 169, 0xFFBB49, 711, 208, 0xFFE2C8, 659, 104, 0xFFF3E4, 687, 154, 0xFFC44C, 694, 286, 0xFFC258, 635, 166, 0xFFE3B6, 719, 253, 0xFFC073, 678, 130, 0xFFEBD4, 610, 280, 0xFF8D30, 698, 189, 0xFFBB45, 657, 116, 0xFFEDC5, 590, 282, 0xFFC293, 619, 244, 0xFFD9B3, 649, 136, 0xFFE6CC, 605, 250, 0xFFE9E5, 627, 198, 0xFFC98B, 707, 235, 0xFFBC58, 671, 118, 0xFFEAB1, 623, 213, 0xFFC167, 680, 143, 0xFFC551, 720, 273, 0xFFB25A, 613, 259, 0xFFBD63, 637, 288, 0xFF873C, 624, 232, 0xFFBB50, 682, 286, 0xFFBC40, 667, 291, 0xFF9541, 646, 147, 0xFFE1A2, 611, 230, 0xFFE5CE, 703, 217, 0xFFCA73, 633, 187, 0xFFB35D, 699, 202, 0xFFDC9B, 661, 250, 0xFFC251, 622, 281, 0xFF8D46, 709, 278, 0xFF9839, 709, 247, 0xFFBA60, 648, 282, 0xFFBC68, 658, 238, 0xFFBD4D, 663, 262, 0xFFCB69, 673, 249, 0xFFAB51, 646, 160, 0xFFDC85, 640, 177, 0xFFD26A, 663, 279, 0xFFBB51, 681, 299, 0xFFAD14, 660, 130, 0xFFCA65, 667, 224, 0xFF812C, 688, 181, 0xFFC34D, 635, 236, 0xFFAA45, 631, 223, 0xFFC86E, 648, 231, 0xFFD480, 668, 139, 0xFFBD52, 697, 228, 0xFFB14D, 682, 166, 0xFFD07A, 670, 237, 0xFFA14B, 655, 299, 0xFF9630, 648, 245, 0xFF8148, 653, 270, 0xFFC656, 697, 241, 0xFF9C5B, 650, 258, 0xFFC361},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("christmas", true, R.drawable.season_christmas_day, "snow", R.drawable.season_strip_snow, 0,
                    new int[] {661, 251, 0xFFEFCE, 664, 262, 0xFFF4DB, 667, 222, 0xFF7065, 674, 248, 0xFFD1C3, 684, 270, 0xFFD9B4, 664, 235, 0xFFE7CE, 687, 234, 0xFFBAAA, 675, 163, 0xFFCAAA, 673, 212, 0xFFECCB, 690, 249, 0xFFD1A7, 647, 232, 0xFFE8CB, 681, 152, 0xFFB98B, 651, 268, 0xFFEFB6, 698, 268, 0xFFE9D8, 668, 146, 0xFFD49C, 691, 178, 0xFFEE9E, 686, 283, 0xFFD577, 663, 195, 0xFFDFA7, 661, 211, 0xFFD2AD, 663, 161, 0xFFDEB1, 687, 218, 0xFFE2CA, 685, 202, 0xFFE7CA, 666, 133, 0xFFBE91, 664, 281, 0xFFDAB4, 670, 174, 0xFFE8C9, 648, 249, 0xFFD9B7},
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
                    new int[] {}),
            new SeasonPictures("hearts", true, R.drawable.season_hearts_day, "roses", R.drawable.season_strip_roses, 0,
                    new int[] {},
                    new int[] {},
                    new int[] {}),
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
                    new int[] {585, 89, 0xFFDBAF, 639, 84, 0xFFD9AB, 709, 89, 0xFFD8A9, 587, 103, 0xFFAB4E, 766, 102, 0xFFD6A8, 767, 116, 0xFFA73E, 572, 103, 0xFFD9AB, 638, 97, 0xFFAD22, 585, 117, 0xFF9D2A, 788, 116, 0xFFDFC6, 781, 130, 0xFFA83F, 766, 128, 0xFFA831, 610, 118, 0xFFD7AA, 700, 110, 0xFF9E1B, 751, 128, 0xFFD7A9, 769, 142, 0xFF9A22, 582, 130, 0xFFA019, 726, 138, 0xFFA528},
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("epiphany", true, R.drawable.season_epiphany_day, "motes", 0, 0,
                    new int[] {741, 192, 0xFFBC97, 695, 116, 0xFFCC72, 761, 182, 0xFFAE4B, 673, 196, 0xFF6139, 688, 127, 0xFFD48D, 634, 105, 0xFFD683, 650, 108, 0xFFDA94, 660, 125, 0xFFC76C, 658, 205, 0xFF9109, 764, 164, 0xFFA02A, 736, 180, 0xFF9920, 593, 132, 0xFFC55C, 715, 107, 0xFFD886, 694, 209, 0xFF9D0F, 670, 153, 0xFFA83D, 729, 207, 0xFFAC2A, 604, 144, 0xFF9D23, 607, 132, 0xFFBE54},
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
