package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The fork's own logic: night mode, the weather's clock, the OTA release checks and the backdrop banner's size. */
public class ForkLogicTest {
    private static final long MIN = 60_000L;

    // ---- NightMode ------------------------------------------------------------------------------------------------

    @Test public void nightOverMidnightStartsAtStartAndEndsBeforeEnd() {
        assertFalse(NightMode.isNight(21, 22, 7));
        assertTrue(NightMode.isNight(22, 22, 7));
        assertTrue(NightMode.isNight(0, 22, 7));
        assertTrue(NightMode.isNight(6, 22, 7));
        assertFalse(NightMode.isNight(7, 22, 7));
    }

    @Test public void nightWithinOneDayAndEqualHoursMeaningNever() {
        assertTrue(NightMode.isNight(1, 0, 6));
        assertFalse(NightMode.isNight(6, 0, 6));
        for (int h = 0; h < 24; h++) assertFalse(NightMode.isNight(h, 5, 5));
    }

    @Test public void shadeIsOffByDayOrWhenSwitchedOffAndCappedAtNinety() {
        assertEquals(0.4f, NightMode.shadeAlpha(true, 23, 22, 7, 40), 1e-6);
        assertEquals(0f, NightMode.shadeAlpha(false, 23, 22, 7, 40), 0);
        assertEquals(0f, NightMode.shadeAlpha(true, 12, 22, 7, 40), 0);
        assertEquals(0.9f, NightMode.shadeAlpha(true, 23, 22, 7, 100), 1e-6);
        assertEquals(0f, NightMode.shadeAlpha(true, 23, 22, 7, -5), 0);
    }

    // ---- HomeWeather ----------------------------------------------------------------------------------------------

    @Test public void aReadingShowsForThreeHoursAndNeverFromTheFuture() {
        long now = 1_800_000_000_000L;
        assertTrue(HomeWeather.fresh(now - 10 * MIN, now));
        assertTrue(HomeWeather.fresh(now - 180 * MIN, now));
        assertFalse(HomeWeather.fresh(now - 181 * MIN, now));
        assertFalse(HomeWeather.fresh(0, now));
        // The clock went back (or the box is still in 1970 before network time): not shown.
        assertFalse(HomeWeather.fresh(now + MIN, now));
    }

    @Test public void fetchesEveryThirtyMinutesRetriesAfterFive() {
        long now = 1_800_000_000_000L;
        assertEquals(0, HomeWeather.waitMs(0, 0, now));
        assertEquals(20 * MIN, HomeWeather.waitMs(now - 10 * MIN, 0, now));
        assertEquals(0, HomeWeather.waitMs(now - 31 * MIN, 0, now));
        assertEquals(3 * MIN, HomeWeather.waitMs(now - 40 * MIN, now - 2 * MIN, now));
    }

    @Test public void aClockThatWentBackNeverStallsTheWeather() {
        long now = 1_800_000_000_000L;
        long aYearAhead = now + 365L * 24 * 60 * MIN;
        assertEquals(0, HomeWeather.waitMs(aYearAhead, 0, now));
        assertEquals(0, HomeWeather.waitMs(0, aYearAhead, now));
    }

    @Test public void everyWeatherCodeHasWords() {
        assertEquals(R.string.sky_sunny, HomeWeather.sky(0, true));
        assertEquals(R.string.sky_clear, HomeWeather.sky(0, false));
        assertEquals(R.string.sky_heavy_rain, HomeWeather.sky(65, true));
        assertEquals(R.string.sky_thunderstorm, HomeWeather.sky(99, true));
        assertEquals(R.string.sky_cloudy, HomeWeather.sky(42, true));   // unknown code
    }

    // ---- UpdateActivity -------------------------------------------------------------------------------------------

    @Test public void theReleaseVersionCodeIsReadWithOrWithoutSeparator() {
        assertEquals(26, Ota.releaseVersionCode("versionCode: 26\n\nNotes"));
        assertEquals(21, Ota.releaseVersionCode("VersionCode=21"));
        assertEquals(21, Ota.releaseVersionCode("notes first\nversionCode 21"));
        assertEquals(-1, Ota.releaseVersionCode("no number here"));
        assertEquals(-1, Ota.releaseVersionCode("versionCodes: 5x"));
        assertEquals(-1, Ota.releaseVersionCode(null));
        assertEquals(-1, Ota.releaseVersionCode("versionCode: 99999999999999999999999"));
    }

    @Test public void theChecksumFileGivesALowerCaseHashOrNothing() {
        String hash = "6461708c76ad98a366bc9f036ac4598f8ad4a418d6d0f11be4910ed469f9703a";
        assertEquals(hash, Ota.parseChecksum(hash + "  app-release.apk\r\n"));
        assertEquals(hash, Ota.parseChecksum(hash.toUpperCase()));
        assertNull(Ota.parseChecksum("not a hash  app-release.apk"));
        assertNull(Ota.parseChecksum(hash.substring(1)));
        assertNull(Ota.parseChecksum(null));
    }

    @Test public void aFarAwayCitysDayMayRunPastMidnight() {
        assertTrue(Appearance.isDay(23 * 60, 14 * 60, 2 * 60));
        assertTrue(Appearance.isDay(60, 14 * 60, 2 * 60));
        assertFalse(Appearance.isDay(3 * 60, 14 * 60, 2 * 60));
    }

    @Test public void aThemeMadeForDarkStaysDark() {
        assertFalse(Appearance.madeForDark(Appearance.DEFAULT_BACKGROUND, false));
        assertTrue(Appearance.madeForDark(0xFF10131A, false));
        assertFalse(Appearance.madeForDark(0xFFF1F4F9, false));
        assertTrue(Appearance.madeForDark(Appearance.DEFAULT_BACKGROUND, true));
    }

    @Test public void theNamesComeFromTheirOwnLine() {
        String file = "# note\n14/03 | Happy birthday Ann\nnames | Ann & Bob\n";
        assertEquals("Ann & Bob", Celebrations.names(file));
        assertEquals(1, Celebrations.parse(file).size());
        assertEquals("", Celebrations.names("14/03 | names"));
    }

    @Test public void aBadLineDoesNotLoseTheOthers() {
        assertEquals(1, Celebrations.parse("/ | nothing\n12/5 | Ann").size());
    }

    @Test public void aDateTheMonthDoesNotHaveIsKeptOnItsLastDay() {
        java.util.List<Celebrations.Day> days = java.util.Arrays.asList(
                new Celebrations.Day(29, 2, "leap"), new Celebrations.Day(31, 0, "month"));
        assertEquals("leap", Celebrations.yearly(days, java.time.LocalDate.of(2027, 2, 28)));
        assertNull(Celebrations.yearly(days, java.time.LocalDate.of(2028, 2, 28)));
        assertEquals("leap", Celebrations.yearly(days, java.time.LocalDate.of(2028, 2, 29)));
        assertEquals("month", Celebrations.monthly(days, java.time.LocalDate.of(2027, 4, 30)));
        assertNull(Celebrations.monthly(days, java.time.LocalDate.of(2027, 5, 30)));
    }

    // ---- AutoUpdate and Ota -----------------------------------------------------------------------------------------

    @Test public void theAutomaticCheckRunsOnceADay() {
        long now = 1_800_000_000_000L;
        assertTrue(AutoUpdate.due(0, now));
        assertFalse(AutoUpdate.due(now - 60 * MIN, now));
        assertFalse(AutoUpdate.due(now - AutoUpdate.INTERVAL_MS + MIN, now));
        assertTrue(AutoUpdate.due(now - AutoUpdate.INTERVAL_MS, now));
        assertTrue(AutoUpdate.due(now + 60 * MIN, now));   // the clock went back: check rather than wait for it
    }

    @Test public void aReleaseNameLosesItsTagsV() {
        assertEquals("3.6.2", AutoUpdate.plainName("v3.6.2"));
        assertEquals("3.6.2", AutoUpdate.plainName(" 3.6.2 "));
        assertEquals("version 4", AutoUpdate.plainName("version 4"));
    }

    @Test public void theUpdateButtonOnlyOffersANewerVersion() {
        assertEquals("3.6.3", AutoUpdate.newer(39, "v3.6.3", 38));
        assertEquals("", AutoUpdate.newer(38, "v3.6.2", 38));   // just installed
        assertEquals("", AutoUpdate.newer(0, "", 38));          // never checked
    }

    @Test public void theSceneFollowsTheDate() {
        String[][] days = {{"2027-01-01", "new-year"}, {"2027-01-05", "christmas"}, {"2027-01-06", "epiphany"}, {"2027-02-09", "carnival"}, {"2027-05-01", "may-1"}, {"2027-05-30", "mothers-day"}, {"2026-05-31", "mothers-day"}, {"2023-06-04", "mothers-day"}, {"2023-05-28", "spring"}, {"2027-01-07", "winter"}, {"2027-02-14", "hearts"},
                {"2027-03-26", "easter"}, {"2027-03-29", "easter"}, {"2027-03-30", "spring"}, {"2027-06-21", "summer"},
                {"2027-07-14", "july-14"}, {"2027-09-22", "autumn"}, {"2027-10-18", "halloween"}, {"2027-11-01", "halloween"},
                {"2027-11-02", "autumn"}, {"2026-12-27", "christmas"}, {"2026-12-31", "new-year"}};
        for (String[] d : days) assertEquals(d[0], d[1], Season.scene("auto", java.time.LocalDate.parse(d[0]), null, null));
        assertEquals(java.time.LocalDate.of(2027, 3, 28), Season.easter(2027));
        assertEquals(java.time.LocalDate.of(2024, 3, 31), Season.easter(2024));
    }

    @Test public void everySceneHasItsPicturesByNightAndNearlyAllByDay() {
        for (int d = 0; d < 366; d++) {
            java.time.LocalDate day = java.time.LocalDate.of(2027, 1, 1).plusDays(d);
            String scene = Season.scene("auto", day, null, null);
            assertNotNull(day + " " + scene, SeasonPictures.of(scene, false, day.toEpochDay()));
            boolean fireworks = scene.equals("new-year") || scene.equals("july-14");
            assertEquals(day + " " + scene, fireworks, SeasonPictures.of(scene, true, day.toEpochDay()) == null);
        }
        assertNotNull(SeasonPictures.of("party", true, 0));
        assertNotNull(SeasonPictures.of("party", false, 0));
    }

    @Test public void theFamilysDaysHaveTheirScene() {
        java.time.LocalDate day = java.time.LocalDate.of(2027, 3, 14), christmas = java.time.LocalDate.of(2027, 12, 12);
        assertEquals("party", Season.scene("auto", day, "Joyeux anniversaire Ann", null));
        assertEquals("hearts", Season.scene("auto", day, "Joyeux anniversaire de mariage, Ann & Bob", null));
        assertEquals("hearts", Season.scene("auto", day, null, "Joyeux mois-anniversaire"));
        assertEquals("christmas", Season.scene("auto", christmas, null, "Joyeux mois-anniversaire"));
        assertEquals("halloween", Season.scene("halloween", day, null, null));
        assertEquals("", Season.scene("", day, null, null));
        assertEquals("", Season.scene("circus", day, null, null));
    }

    @Test public void hexIsLowerCaseTwoDigitsPerByte() {
        assertEquals("00ff10a5", Ota.toHex(new byte[] {0, (byte) 0xFF, 0x10, (byte) 0xA5}));
        assertEquals("", Ota.toHex(new byte[0]));
    }

    // ---- Appearance and greeting ------------------------------------------------------------------------------------

    @Test public void autoIsLightFromSunriseToSunset() {
        assertFalse(Appearance.isDay(7 * 60 + 59, 8 * 60, 17 * 60));
        assertTrue(Appearance.isDay(8 * 60, 8 * 60, 17 * 60));
        assertTrue(Appearance.isDay(16 * 60 + 59, 8 * 60, 17 * 60));
        assertFalse(Appearance.isDay(17 * 60, 8 * 60, 17 * 60));
    }

    @Test public void theAppearanceRowCyclesDarkLightAuto() {
        assertEquals(Appearance.LIGHT, Appearance.next(Appearance.DARK));
        assertEquals(Appearance.AUTO, Appearance.next(Appearance.LIGHT));
        assertEquals(Appearance.DARK, Appearance.next(Appearance.AUTO));
    }

    @Test public void twoNamesAreSaidEitherWay() {
        assertEquals("Ann & Bob", GreetingNames.order("Ann & Bob", false));
        assertEquals("Bob & Ann", GreetingNames.order("Ann & Bob", true));
        assertEquals("Ann", GreetingNames.order("Ann", true));
        assertEquals("A & B & C", GreetingNames.order("A & B & C", true));
        assertEquals(" & B", GreetingNames.order(" & B", true));
    }

    @Test public void frenchSaysEtBetweenTheNames() {
        assertEquals("Bob et Ann", GreetingNames.shown(GreetingNames.order("Ann & Bob", true), "fr"));
        assertEquals("Joyeux anniversaire de mariage, Ann et Bob",
                GreetingNames.shown("Joyeux anniversaire de mariage, Ann & Bob", "fr"));
        assertEquals("Ann & Bob", GreetingNames.shown("Ann & Bob", "en"));
        assertEquals("Ann", GreetingNames.shown("Ann", "fr"));
    }

    @Test public void christmasAndNewYearHaveTheirOwnGreeting() {
        assertEquals(Greetings.NONE, Greetings.special(java.time.LocalDate.of(2026, 12, 24), 16));
        assertEquals(Greetings.CHRISTMAS_EVE, Greetings.special(java.time.LocalDate.of(2026, 12, 24), 17));
        assertEquals(Greetings.CHRISTMAS, Greetings.special(java.time.LocalDate.of(2026, 12, 25), 8));
        assertEquals(Greetings.NEW_YEARS_EVE, Greetings.special(java.time.LocalDate.of(2026, 12, 31), 20));
        assertEquals(Greetings.NEW_YEAR, Greetings.special(java.time.LocalDate.of(2027, 1, 1), 0));
        assertEquals(Greetings.NONE, Greetings.special(java.time.LocalDate.of(2027, 1, 2), 12));
    }

    @Test public void aDrawPicksAVariantAndKeepsIt() {
        String[] v = {"Bonjour", "Coucou", "Salut"};
        assertEquals("Coucou", Greetings.pick(v, 1));
        assertEquals("Coucou", Greetings.pick(v, 4));
        assertEquals("Bonjour", Greetings.pick(v, -3));
        assertNull(Greetings.pick(new String[0], 2));
        assertTrue(Greetings.varied("fr"));
        assertFalse(Greetings.varied("de"));
    }

    @Test public void anUnpluggedBoxsOldDateIsNotBelievedAtStart() {
        long real = 1_798_363_420_000L, old = 1_795_068_700_000L;
        assertFalse(Appearance.clockTrusted(old, real, 25_000));      // just started, behind a time already seen
        assertTrue(Appearance.clockTrusted(real + 1, real, 29_000));  // network time arrived
        assertTrue(Appearance.clockTrusted(old, real, 180_000));      // offline: the clock is all there is
        assertTrue(Appearance.clockTrusted(old, 0, 25_000));          // nothing seen yet
    }

    @Test public void aBandTakesItsBannersMainColour() {
        int[] netflix = new int[100];
        java.util.Arrays.fill(netflix, 0xFFFFFFFF);
        for (int i = 0; i < 12; i++) netflix[i] = 0xFFE50914;
        assertEquals(0xFFE50914, BandTone.base(netflix));
        // several colours: the main one, not their mix
        int[] store = new int[100];
        java.util.Arrays.fill(store, 0xFFFFFFFF);
        for (int i = 0; i < 20; i++) store[i] = i < 9 ? 0xFF00C853 : i < 14 ? 0xFFFF1744 : 0xFF2979FF;
        assertEquals(0xFF00C853, BandTone.base(store));
        assertTrue(BandTone.neutral(0xFFF0F0F0));
        assertFalse(BandTone.neutral(0xFFE50914));
    }

    @Test public void coloursSurviveTheTripThroughHsv() {
        for (int c : new int[] {0xFFE50914, 0xFF0578FF, 0xFF12A5B8, 0xFFFF8800, 0xFF808080, 0xFF000000, 0xFFFFFFFF, 0xFF8040FF}) {
            float[] k = BandTone.hsv(c);
            assertEquals(c, BandTone.rgb(k[0], k[1], k[2]));
        }
    }

    @Test public void theLightHasNoShapeAndNoEdge() {
        int n = LightField.POOLS + 1;
        for (int place = 0; place < LightField.PLACES; place++) {
            short[] w = LightField.weights(false, place);
            for (int y = 0; y < LightField.H; y++) {
                for (int x = 0; x < LightField.W; x++) {
                    int at = (y * LightField.W + x) * n;
                    assertEquals(256, w[at] + w[at + 1] + w[at + 2]);
                    assertEquals(w[y * LightField.W * n + 3], w[at + 3]);   // as strong at the sides as in the middle
                    if (y > 0) assertTrue(w[at - LightField.W * n + 3] - w[at + 3] <= 12);   // it fades without a step
                }
            }
            assertEquals(255, w[3]);
            assertTrue(w[w.length - 1] <= 1);
        }
    }

    @Test public void theLightGoesRoundWithoutAJump() {
        int[] before = LightField.moment(0f);
        for (int i = 1; i <= 500; i++) {
            int[] now = LightField.moment(i / 500f);
            assertEquals(256, now[0] + now[1] + now[2]);
            for (int k = 0; k < 3; k++) assertTrue(now[k] >= 0 && Math.abs(now[k] - before[k]) <= 5);
            before = now;
        }
        assertArrayEquals(LightField.moment(0f), before);
    }

    @Test public void wordsReadOnTheLightOfAnyApp() {
        for (int c : new int[] {0xFFE50914, 0xFF0578FF, 0xFFFF8800, 0xFFFFE600, 0xFF00C853, 0xFFF0F0F0, 0xFF101010}) {
            for (int i = 0; i < 2; i++) {   // the two pools behind words
                assertTrue(contrast(0xFFFFFFFF, LightField.palette(c, false)[i]) > 4.5);
                assertTrue(contrast(0xFF121821, LightField.palette(c, true)[i]) > 7);
            }
        }
    }

    private static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    private static double luminance(int c) {
        double sum = 0;
        double[] share = {0.0722, 0.7152, 0.2126};
        for (int i = 0; i < 3; i++) {
            double v = ((c >> (8 * i)) & 0xFF) / 255.0;
            sum += share[i] * (v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4));
        }
        return sum;
    }

    @Test public void aLineStartsWithACapital() {
        assertEquals("Dimanche 27 décembre", MainActivity.capitalised("dimanche 27 décembre"));
        assertEquals("", MainActivity.capitalised(""));
    }

    @Test public void theWeatherDropsWordsBeforeItIsCut() {
        java.util.List<String> w = HomeWeather.wordings("7°  Partiellement nuageux", "Paris", "Demain 3°/10°", "pluie");
        assertTrue(w.get(0).endsWith("Demain 3°/10°, pluie"));
        for (int i = 1; i < w.size(); i++) assertTrue(w.get(i).length() < w.get(i - 1).length());
        assertEquals("7°  Partiellement nuageux", w.get(w.size() - 1));
        assertEquals(2, HomeWeather.wordings("7°  Pluie", "Paris", "", "").size());
    }

    @Test public void aLineTakesTheLongestWordingThatFits() {
        float[] widths = {900, 700, 500};
        assertArrayEquals(new int[] {0, 1000}, FitLine.choose(widths, 900, 0.88f));
        assertArrayEquals(new int[] {0, 888}, FitLine.choose(widths, 800, 0.88f));   // a little smaller is enough
        assertArrayEquals(new int[] {1, 1000}, FitLine.choose(widths, 710, 0.88f));
        assertArrayEquals(new int[] {2, 800}, FitLine.choose(widths, 400, 0.88f));   // nothing shorter: shrunk, never cut
    }

    @Test public void onlyTheLogoIsLit() {
        int w = 64, h = 36;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {   // a gradient, with a white bar as its logo
                boolean bar = y >= 14 && y < 22 && x >= 16 && x < 48;
                px[y * w + x] = bar ? 0xFFFFFFFF : 0xFF000000 | (y * 3) << 8 | 0x40 + y * 3;
            }
        }
        int[] logo = LogoLight.find(px, w, h);
        assertEquals(255, logo[18 * w + 32] >>> 24);
        assertTrue(logo[13 * w + 32] >>> 24 > 0);   // it spills over the strokes' edges
        assertEquals(0, logo[5 * w + 32] >>> 24);
        assertEquals(0, logo[31 * w + 8] >>> 24);
        for (int i = 0; i < px.length; i++) px[i] = px[i] == 0xFFFFFFFF ? 0xFFE50914 : 0xFFFFFFFF;   // red on white
        int red = LogoLight.find(px, w, h)[18 * w + 32] >>> 24;
        assertTrue(red > 150 && red < 220);   // lit the same way, and still to be read
        java.util.Arrays.fill(px, 0xFF0578FF);
        assertNull(LogoLight.find(px, w, h));   // no logo, no light
    }
}
