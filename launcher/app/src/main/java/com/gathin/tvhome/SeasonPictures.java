package com.gathin.tvhome;

/**
 * The photos behind Home for each scene (Season), what moves over each (SeasonView), and where its lights are. Written by
 * launcher/seasons/make_pictures.py; the photos and their licences are in launcher/seasons/CREDITS.md.
 */
final class SeasonPictures {
    final String scene, moves;
    /** For Home in light, by day; else for the dark one. */
    final boolean day;
    final int picture;
    /** Bulbs and windows that twinkle: x, y on a 960 by 540 screen, colour. */
    final int[] lights;
    /** A flame's glow: x, y, radius, colour. */
    final int[] glow;

    private SeasonPictures(String scene, boolean day, int picture, String moves, int[] lights, int[] glow) {
        this.scene = scene;
        this.day = day;
        this.picture = picture;
        this.moves = moves;
        this.lights = lights;
        this.glow = glow;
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
            new SeasonPictures("christmas", false, R.drawable.season_christmas_town_night, "snow",
                    new int[] {585, 160, 0xFFF3CA, 581, 145, 0xFFE7D9, 616, 170, 0xF9FFD1, 565, 159, 0xFAFFF1, 634, 139, 0xFFF8F0, 646, 134, 0xFFEBDB, 637, 162, 0xFFE8D8, 604, 147, 0xFFDED2, 760, 258, 0xFFC36F, 627, 180, 0xFFE5B1, 625, 196, 0xFFE687, 638, 202, 0xFFD28A, 557, 141, 0xE4FBFF, 757, 273, 0xFFD69D, 532, 146, 0xFFF3EA, 587, 185, 0xFFC45F, 732, 267, 0xFFC677, 747, 260, 0xFFC864, 672, 145, 0xFFAC5E, 727, 235, 0xFFB759, 720, 284, 0xFFBC6B, 732, 223, 0xFFB44B, 629, 233, 0xFFC863, 652, 196, 0xFFB565, 661, 158, 0xFFC075, 647, 180, 0xFFBE7A, 736, 210, 0xFFA643, 672, 208, 0xFFA25C, 628, 217, 0xFFBE4E, 693, 144, 0xFFB566, 736, 245, 0xFFD483, 714, 267, 0xFFCA77, 680, 196, 0xFFC17A, 666, 247, 0xFFCF86, 772, 269, 0xFFC975, 586, 131, 0xFFFDF2, 785, 152, 0xFFC683, 654, 237, 0xFFC484, 744, 228, 0xFFD075, 616, 255, 0xFFCF4F, 820, 214, 0xFFD091, 664, 260, 0xFFE0A8, 710, 129, 0xFFBB75, 758, 292, 0xFFCD9C, 618, 144, 0xFFEBEF, 681, 128, 0xFFC478, 696, 130, 0xFFB872, 832, 193, 0xFFBF70, 550, 194, 0xFFC9AA, 675, 181, 0xFFBD75, 701, 116, 0xFFBC6D, 795, 192, 0xFFCD8C, 721, 254, 0xFFAF61, 737, 188, 0xFFB055, 596, 233, 0xFFBF64, 664, 219, 0xFFBA6E, 820, 200, 0xFFCC84, 848, 273, 0xFFC778, 686, 171, 0xFFBD79, 811, 154, 0xFFBF7D, 829, 164, 0xFFB572, 679, 249, 0xFFD892, 692, 157, 0xFFA048, 756, 245, 0xFFB059},
                    new int[] {}),
            new SeasonPictures("christmas", false, R.drawable.season_christmas_trees_night, "snow",
                    new int[] {633, 281, 0xFFCCBE, 817, 270, 0xFFA3D1, 807, 254, 0xFFB1C3, 811, 210, 0xFFC9BD, 793, 255, 0xFFA8CB, 805, 234, 0xFFB0E9, 648, 292, 0xFFC6B8, 630, 265, 0xFFC5C2, 778, 276, 0xFFB5D5, 803, 273, 0xFF9CD5, 725, 228, 0xFFD1D7, 779, 247, 0xFFC9C9, 822, 251, 0xFFD0AC, 775, 173, 0xFFD0E6, 791, 279, 0xFFB2DB, 818, 235, 0xFFB9D5, 792, 229, 0xFFACE7, 738, 222, 0xFFC1F1, 658, 281, 0xFFCDAF, 782, 263, 0xFFC6DF, 826, 208, 0xFFAFD5, 798, 188, 0xFFB7DF, 808, 286, 0xFFA2E3, 627, 214, 0xFFDBDB, 818, 197, 0xFFB7DD, 819, 168, 0xFFC7F4, 765, 276, 0xFFC0E7, 799, 169, 0xFFCACE, 769, 236, 0xFFD4D6, 735, 236, 0xFFDAD3, 831, 267, 0xFFB9ED, 763, 193, 0xFFD0EB, 834, 192, 0xFFC4EB, 786, 163, 0xFFC9DE, 750, 231, 0xFFDBA1, 743, 252, 0xFFD8D2, 829, 286, 0xFFC2BA, 808, 159, 0xFFD9E7, 776, 188, 0xFFB0F7, 655, 303, 0xFFC2B1, 826, 180, 0xFFB9F4, 748, 264, 0xFFC8DC, 797, 211, 0xFFE2C3, 647, 271, 0xFFD8A9, 831, 240, 0xFFAFFA, 769, 263, 0xFFBFE4, 757, 242, 0xFFB2EE, 766, 223, 0xFFCCDA, 808, 178, 0xFFC3E2, 746, 179, 0xFFE2DC, 724, 213, 0xFFDFE3, 779, 227, 0xFFD7D2, 625, 303, 0xFFF489, 783, 289, 0xFFB6BD, 749, 204, 0xFFBCF1, 652, 233, 0xFFD9A3, 835, 254, 0xFFBBE9, 630, 246, 0xFFD4A4, 835, 221, 0xFFB7F3, 621, 255, 0xFFC9D0, 789, 177, 0xFFD1D7, 621, 228, 0xFFCBE2, 735, 200, 0xFFCFF5, 744, 278, 0xFFCAD8},
                    new int[] {}),
            new SeasonPictures("christmas", true, R.drawable.season_christmas_poster_day, "snow",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("winter", false, R.drawable.season_winter_forest_night, "snow",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("winter", true, R.drawable.season_winter_frost_day, "snow",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("spring", false, R.drawable.season_spring_bluebells_night, "motes",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("spring", true, R.drawable.season_spring_bluebells_day, "motes",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("summer", false, R.drawable.season_summer_palms_night, "glints",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("summer", true, R.drawable.season_summer_palms_day, "glints",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("autumn", false, R.drawable.season_autumn_loch_night, "leaves",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("autumn", true, R.drawable.season_autumn_loch_day, "leaves",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("halloween", false, R.drawable.season_halloween_pumpkin_night, "motes",
                    new int[] {},
                    new int[] {715, 222, 95, 16747045}),
            new SeasonPictures("halloween", true, R.drawable.season_halloween_poster_day, "leaves",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("new-year", false, R.drawable.season_new_year_como_night, "",
                    new int[] {606, 161, 0xFFC5A3, 669, 160, 0xFFAE6F, 655, 155, 0xFFAB8A, 619, 153, 0xFFBC80, 575, 179, 0xFFBDB7, 569, 164, 0xFFE4E0, 685, 132, 0xFFBF79, 585, 156, 0xFFB58B, 683, 156, 0xFFCDD7, 704, 147, 0xFFB066, 642, 181, 0xFFB997, 724, 173, 0xFFB98E, 698, 130, 0xFFC870, 717, 153, 0xFFAA6D, 610, 193, 0xFFBC80, 655, 195, 0xFFB76F, 623, 190, 0xFFD5CE, 617, 176, 0xFFA775, 555, 172, 0xFFB98B, 630, 165, 0xFFBB8C, 567, 190, 0xFFB6B4, 597, 191, 0xFFCAAE, 723, 141, 0xFFBD85, 591, 142, 0xFFB57A, 610, 211, 0xFFAB77, 587, 175, 0xFFB55D, 671, 198, 0xFF9C7C, 670, 308, 0xFFEBA9, 633, 210, 0xFFB080, 657, 303, 0xFFC3BA, 584, 192, 0xFFB18C, 729, 193, 0xFFB46D, 643, 168, 0xFFAC5E, 588, 206, 0xFFA999, 683, 204, 0xFFB39A, 668, 211, 0xFFC279, 743, 192, 0xFFAD68, 542, 165, 0xFFC0AB, 582, 218, 0xFFBEAE, 733, 152, 0xFFA96C, 578, 139, 0xFFB9A6, 686, 233, 0xFFC18E, 647, 314, 0xFFE2AC, 692, 214, 0xFFB271, 700, 174, 0xFFAD82, 619, 224, 0xFFB996, 625, 305, 0xFFD399, 738, 178, 0xFFAB68, 735, 132, 0xFFB87D, 651, 217, 0xFFAA6E, 691, 310, 0xFFE9B0, 668, 232, 0xFFBD8C, 611, 299, 0xFFD58E, 759, 198, 0xFF835F, 623, 237, 0xFF9C9A, 776, 280, 0xFF9374, 561, 222, 0xFFBD8D, 745, 164, 0xFF825F, 594, 232, 0xFFB17A, 795, 287, 0xFF8E71, 717, 213, 0xFFB482, 702, 234, 0xFFBE69, 598, 295, 0xEFD5FF, 703, 256, 0xFFEA76},
                    new int[] {}),
            new SeasonPictures("new-year", false, R.drawable.season_new_year_bay_night, "",
                    new int[] {599, 182, 0xFF9C8C, 629, 234, 0xFF8170, 795, 271, 0xFFD596, 610, 218, 0xFF7A7B, 844, 246, 0xF1FFF7, 778, 272, 0xD1FFC3, 827, 238, 0xEAFFDD, 609, 164, 0xFF7C71, 845, 189, 0xFF7880, 767, 253, 0x93E6FF, 608, 203, 0xFF757D, 813, 208, 0xFF8D9D, 617, 151, 0xFF837A, 822, 192, 0xFF7371, 800, 259, 0x82D3FF, 808, 241, 0xB0FFE0, 823, 176, 0xFF7A7E, 801, 217, 0xFFB5AC, 839, 272, 0xFFCD8E, 827, 252, 0xFAFFB8, 827, 266, 0xE7FFBF, 629, 136, 0xFFA192, 654, 259, 0xE9FFDF, 610, 189, 0xFF746C, 861, 246, 0xFFF9C4, 645, 232, 0xFF897F, 750, 276, 0xFFD36D, 808, 271, 0xFFDABA, 724, 227, 0xF2FFF3, 787, 224, 0xFFC7B3, 624, 218, 0xFF7470, 660, 233, 0xFFA294, 518, 217, 0xFFE093, 771, 226, 0xFFA698, 625, 162, 0xFFB4A3, 640, 147, 0xFF8274, 680, 228, 0xFFA094, 700, 243, 0xFDFFF1, 655, 130, 0xFFA98A, 582, 257, 0xFFE7ED, 518, 249, 0xF6FFE9, 754, 221, 0xFF9991, 718, 215, 0xFFA297, 620, 197, 0xFF8B81, 846, 224, 0xFFEEA2, 638, 220, 0xFFCBB9, 727, 247, 0xFFFCF4, 692, 221, 0xFFAD9A, 638, 167, 0xA8FFD7, 809, 190, 0xFFABA1, 817, 162, 0xFF6667, 648, 279, 0xFFFFC4, 690, 118, 0xFFD2A6, 622, 179, 0xFFB4A7, 875, 267, 0xFFA469, 630, 207, 0xF3FFEF, 731, 207, 0xFF988E, 513, 237, 0xFFDD94, 567, 262, 0xFFE1D6, 497, 225, 0xFFD97F, 797, 204, 0xFF8485, 803, 178, 0xFFCCBB, 704, 216, 0xFFADA0, 745, 211, 0xFFA394},
                    new int[] {}),
            new SeasonPictures("hearts", false, R.drawable.season_hearts_roses_night, "roses",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("hearts", true, R.drawable.season_hearts_roses_day, "roses",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("easter", false, R.drawable.season_easter_eggs_night, "petals",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("easter", true, R.drawable.season_easter_eggs_day, "petals",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("july-14", false, R.drawable.season_july14_eiffel_night, "",
                    new int[] {529, 242, 0xFFF7E7, 622, 316, 0xFFD6E1, 529, 229, 0xFFD3CD, 572, 263, 0xF8EDFF, 513, 229, 0xFFB99B, 530, 261, 0xFFF5EB, 553, 242, 0xFFDCE7, 584, 270, 0xFFE2EE, 542, 232, 0xA8AEFF, 630, 273, 0xFFDFFC, 577, 196, 0xB8A2FF, 578, 181, 0x8B7CFF, 569, 149, 0x805FFF, 628, 304, 0xFFE2F5, 574, 212, 0xFFB3D3, 548, 168, 0x7E6DFF, 618, 135, 0xCC85FF, 564, 203, 0xB28FFF, 572, 225, 0x7866FF, 523, 212, 0xFFC1FC, 559, 158, 0x9A8CFF, 631, 129, 0xFFAEE9, 587, 142, 0x7C57FF, 568, 248, 0x7376FF, 542, 180, 0x978EFF, 621, 263, 0xC59EFF, 683, 269, 0xE0D9FF, 592, 174, 0x9173FF, 565, 179, 0x9785FF, 606, 143, 0xAC98FF, 585, 254, 0x9688FF, 604, 253, 0x7D67FF, 580, 235, 0xA6A1FF, 842, 274, 0xFFBDEB, 585, 159, 0x947FFF, 653, 273, 0xFFC7F4, 879, 275, 0xEFA0FF, 699, 269, 0xDEDAFF, 864, 266, 0xFFBDFA, 664, 264, 0xE2D6FF, 569, 306, 0xF0FFF6, 552, 190, 0x5F4BFF, 561, 216, 0xA699FF, 811, 281, 0xF4B1FF, 538, 212, 0xA887FF, 556, 229, 0x6655FF, 594, 229, 0x8A6AFF, 627, 286, 0xFFDBF4, 562, 281, 0xFFA9B8, 679, 306, 0xDDEDFF, 598, 157, 0xAB69FF, 570, 166, 0x634BFF, 539, 198, 0x7B67FF, 694, 255, 0xECECFF, 611, 294, 0xFF9494, 587, 211, 0xECDDFF, 600, 283, 0xFF7C9A, 878, 252, 0xFFA3E6, 639, 251, 0xB785FF, 708, 260, 0xD0C9FF, 587, 288, 0xFF88A2, 592, 190, 0xD5A2FF, 681, 282, 0xEFCFFF, 647, 125, 0xEFD1FF},
                    new int[] {}),
            new SeasonPictures("party", false, R.drawable.season_party_candles_night, "confetti",
                    new int[] {},
                    new int[] {545, 195, 55, 16757850, 650, 192, 55, 16757850, 755, 192, 55, 16757850, 860, 192, 55, 16757850}),
            new SeasonPictures("party", true, R.drawable.season_party_candles_day, "confetti",
                    new int[] {},
                    new int[] {545, 190, 50, 16757850, 650, 186, 50, 16757850, 755, 186, 50, 16757850, 850, 190, 50, 16757850}),
            new SeasonPictures("epiphany", false, R.drawable.season_epiphany_galette_night, "motes",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("epiphany", true, R.drawable.season_epiphany_galette_day, "motes",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("carnival", false, R.drawable.season_carnival_mask_night, "confetti",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("carnival", true, R.drawable.season_carnival_mask_day, "confetti",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("may-1", false, R.drawable.season_may_day_muguet_night, "motes",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("may-1", true, R.drawable.season_may_day_muguet_day, "motes",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("mothers-day", false, R.drawable.season_mothers_peonies_night, "petals",
                    new int[] {},
                    new int[] {}),
            new SeasonPictures("mothers-day", true, R.drawable.season_mothers_peonies_day, "petals",
                    new int[] {},
                    new int[] {})};
}
