package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
        assertEquals(26, UpdateActivity.releaseVersionCode("versionCode: 26\n\nNotes"));
        assertEquals(21, UpdateActivity.releaseVersionCode("VersionCode=21"));
        assertEquals(21, UpdateActivity.releaseVersionCode("notes first\nversionCode 21"));
        assertEquals(-1, UpdateActivity.releaseVersionCode("no number here"));
        assertEquals(-1, UpdateActivity.releaseVersionCode("versionCodes: 5x"));
        assertEquals(-1, UpdateActivity.releaseVersionCode(null));
        assertEquals(-1, UpdateActivity.releaseVersionCode("versionCode: 99999999999999999999999"));
    }

    @Test public void theChecksumFileGivesALowerCaseHashOrNothing() {
        String hash = "6461708c76ad98a366bc9f036ac4598f8ad4a418d6d0f11be4910ed469f9703a";
        assertEquals(hash, UpdateActivity.parseChecksum(hash + "  app-release.apk\r\n"));
        assertEquals(hash, UpdateActivity.parseChecksum(hash.toUpperCase()));
        assertNull(UpdateActivity.parseChecksum("not a hash  app-release.apk"));
        assertNull(UpdateActivity.parseChecksum(hash.substring(1)));
        assertNull(UpdateActivity.parseChecksum(null));
    }

    // ---- HeroBanner -----------------------------------------------------------------------------------------------

    @Test public void theBannerFitsTheRoomAt16By9() {
        assertArrayEquals(new int[] {796, 448}, HeroBanner.fit(864, 448, 0));
        assertArrayEquals(new int[] {640, 360}, HeroBanner.fit(640, 1000, 0));
    }

    @Test public void theBannerIsNeverBlownUpPastTwoAndAHalfTimes() {
        assertArrayEquals(new int[] {800, 450}, HeroBanner.fit(1600, 900, 320));
        assertArrayEquals(new int[] {796, 448}, HeroBanner.fit(864, 448, 1280));
    }

    @Test public void noRoomNoBanner() {
        assertNull(HeroBanner.fit(0, 448, 320));
        assertNull(HeroBanner.fit(864, 0, 320));
    }
}
