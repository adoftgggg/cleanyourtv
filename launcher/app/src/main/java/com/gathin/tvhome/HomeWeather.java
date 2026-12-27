package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * The weather now above the date ("9°  ·  Cloudy"), for the city picked in launcher settings. Data from Open-Meteo,
 * which needs no account or key: the only things sent are the name typed in the city search, then that city's
 * latitude and longitude. Fetched only while Home is on screen, at most every 30 minutes (5 after a failure); no
 * service, no alarm. Without a city nothing is fetched and the line stays hidden.
 */
final class HomeWeather {
    static final String CITY_KEY = "weather_city";
    private static final String LAT_KEY = "weather_lat", LON_KEY = "weather_lon";
    private static final String CACHE = "home_weather";
    private static final long REFRESH_MS = 30 * 60_000L, RETRY_MS = 5 * 60_000L;
    /** A reading older than this is not shown. */
    private static final long STALE_MS = 3 * 60 * 60_000L;
    private static final int TIMEOUT_MS = 8_000;

    private final Context ctx;
    private final Handler main;
    private final Runnable onChange;
    private final SharedPreferences settings;
    private final SharedPreferences cache;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private boolean running;
    private boolean fetching;
    private final Runnable tick = this::refresh;

    HomeWeather(Context ctx, Handler main, Runnable onChange) {
        this.ctx = ctx.getApplicationContext();
        this.main = main;
        this.onChange = onChange;
        settings = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        cache = ctx.getSharedPreferences(CACHE, Context.MODE_PRIVATE);
    }

    /** A city from the search: its name, a detail line (region, country) and where it is. */
    static final class Place {
        final String name, detail;
        final double lat, lon;

        Place(String name, String detail, double lat, double lon) {
            this.name = name;
            this.detail = detail;
            this.lat = lat;
            this.lon = lon;
        }
    }

    /** Home is on screen: show what is cached, fetch if it is old, and keep it fresh until {@link #stop}. */
    void start() {
        running = true;
        onChange.run();
        refresh();
    }

    void stop() {
        running = false;
        main.removeCallbacks(tick);
    }

    void shutdown() {
        stop();
        io.shutdownNow();
    }

    static String city(Context ctx) {
        return ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).getString(CITY_KEY, "");
    }

    /** The picked city's {latitude, longitude}, or null when none is set. */
    static double[] place(Context ctx) {
        SharedPreferences s = ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        if (s.getString(CITY_KEY, "").isEmpty() || !s.contains(LAT_KEY) || !s.contains(LON_KEY)) return null;
        return new double[] {Double.longBitsToDouble(s.getLong(LAT_KEY, 0)), Double.longBitsToDouble(s.getLong(LON_KEY, 0))};
    }

    /** Saves the picked city; the next Home refresh fetches its weather. */
    static void setCity(Context ctx, Place p) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).edit().putString(CITY_KEY, p.name)
                .putLong(LAT_KEY, Double.doubleToLongBits(p.lat)).putLong(LON_KEY, Double.doubleToLongBits(p.lon)).apply();
        ctx.getSharedPreferences(CACHE, Context.MODE_PRIVATE).edit().clear().apply();
    }

    static void clearCity(Context ctx) {
        ctx.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE).edit().remove(CITY_KEY).remove(LAT_KEY)
                .remove(LON_KEY).apply();
        ctx.getSharedPreferences(CACHE, Context.MODE_PRIVATE).edit().clear().apply();
    }

    /**
     * A reading taken at atMs can be shown at nowMs: it is less than STALE_MS old, and not from the future (a clock that
     * went back, or the box's 1970 before network time, never shows a reading it cannot date).
     */
    static boolean fresh(long atMs, long nowMs) {
        return atMs > 0 && nowMs >= atMs && nowMs - atMs <= STALE_MS;
    }

    /**
     * How long to wait before the next fetch: REFRESH_MS after a reading, RETRY_MS after a failure, whichever ends last;
     * 0 to fetch now. A time stamp in the future (the clock went back) counts as none, so a wrong clock never stalls it.
     */
    static long waitMs(long atMs, long failedMs, long nowMs) {
        long next = atMs > 0 && atMs <= nowMs ? atMs + REFRESH_MS - nowMs : 0;
        long retry = failedMs > 0 && failedMs <= nowMs ? failedMs + RETRY_MS - nowMs : 0;
        return Math.max(0, Math.max(next, retry));
    }

    /**
     * The weather in words, longest first, for a line that shows the longest that fits: "7°  Cloudy · Paris · 2°/9°", then
     * without what matters least (tomorrow's sky, the city, the forecast). Empty when no city is set or the last reading
     * is too old.
     */
    java.util.List<String> lines() {
        if (city(ctx).isEmpty() || !fresh(cache.getLong("at_ms", 0), System.currentTimeMillis())) {
            return java.util.Collections.emptyList();
        }
        int temp = (int) Math.round(Double.longBitsToDouble(cache.getLong("temp_c", 0)));
        String now = temp + "°  " + ctx.getString(sky(cache.getInt("code", 3), cache.getBoolean("day", true)));
        String[] day = daily(java.time.LocalDate.now(), java.time.LocalTime.now().getHour());
        return wordings(now, city(ctx), day[0], day[1]);
    }

    /** now, place, the day's range ("2°/9°", "Tomorrow 3°/10°" or empty) and that day's sky (or empty), longest first. */
    static java.util.List<String> wordings(String now, String place, String range, String sky) {
        java.util.List<String> out = new ArrayList<>();
        String dot = "  ·  ";
        if (!range.isEmpty() && !sky.isEmpty()) out.add(now + dot + place + dot + range + ", " + sky);
        if (!range.isEmpty()) {
            out.add(now + dot + place + dot + range);
            out.add(now + dot + range);
        }
        out.add(now + dot + place);
        out.add(now);
        return out;
    }

    /** From 18:00, tomorrow's forecast is the useful one; before, today's low and high. */
    static final int TOMORROW_FROM_HOUR = 18;

    /**
     * Which of the two forecast days to show: 0 today, 1 tomorrow, -1 none. firstDay is the reading's first day
     * (Open-Meteo's daily.time[0], in the city's time zone): a reading taken before midnight has today as its second.
     */
    static int forecastIndex(java.time.LocalDate firstDay, java.time.LocalDate today, int hour) {
        if (firstDay == null) return -1;
        int todayIndex = firstDay.equals(today) ? 0 : firstDay.plusDays(1).equals(today) ? 1 : -1;
        if (todayIndex < 0) return -1;
        if (hour >= TOMORROW_FROM_HOUR) return todayIndex == 0 ? 1 : -1;
        return todayIndex;
    }

    /** {"2°/9°", ""}, or {"Tomorrow 3°/10°", "rain"} from 18:00; two empty strings without a daily forecast. */
    private String[] daily(java.time.LocalDate today, int hour) {
        java.time.LocalDate first;
        try {
            first = java.time.LocalDate.parse(cache.getString("daily_day", ""));
        } catch (Exception e) {
            return new String[] {"", ""};
        }
        int i = forecastIndex(first, today, hour);
        if (i < 0 || !cache.contains("max_" + i)) return new String[] {"", ""};
        String range = Math.round(Double.longBitsToDouble(cache.getLong("min_" + i, 0))) + "°/"
                + Math.round(Double.longBitsToDouble(cache.getLong("max_" + i, 0))) + "°";
        if (hour < TOMORROW_FROM_HOUR) return new String[] {range, ""};
        return new String[] {ctx.getString(R.string.weather_tomorrow, range),
                ctx.getString(sky(cache.getInt("dcode_" + i, 3), true)).toLowerCase(Locale.getDefault())};
    }

    /** The network or the right time has just arrived (seconds after a cold start): a try that failed before it is done again. */
    void retryNow() {
        if (!running) return;
        if (fetching) {
            again = true;
            return;
        }
        if (cache.getLong("failed_ms", 0) == 0 && fresh(cache.getLong("at_ms", 0), System.currentTimeMillis())) {
            onChange.run();   // hidden so far when the clock was still at its old date
        }
        cache.edit().remove("failed_ms").apply();
        refresh();
    }

    /** retryNow() came while a fetch was under way: if that one fails, try once more at once. */
    private boolean again;

    private void refresh() {
        main.removeCallbacks(tick);
        if (!running || city(ctx).isEmpty()) return;
        // A reading from before the daily forecast was asked for is fetched again now, not in half an hour.
        long at = cache.contains("daily_day") ? cache.getLong("at_ms", 0) : 0;
        long wait = waitMs(at, cache.getLong("failed_ms", 0), System.currentTimeMillis());
        if (wait > 0) {
            main.postDelayed(tick, wait);
            return;
        }
        if (fetching) return;
        fetching = true;
        double lat = Double.longBitsToDouble(settings.getLong(LAT_KEY, 0));
        double lon = Double.longBitsToDouble(settings.getLong(LON_KEY, 0));
        try {
            io.execute(() -> {
                boolean ok;
                try {
                    String where = String.format(Locale.ROOT, "latitude=%.4f&longitude=%.4f", lat, lon);
                    JSONObject reply = get("https://api.open-meteo.com/v1/forecast?" + where
                            + "&current=temperature_2m,weather_code,is_day"
                            + "&daily=temperature_2m_min,temperature_2m_max,weather_code&forecast_days=2&timezone=auto");
                    JSONObject current = reply.getJSONObject("current");
                    SharedPreferences.Editor edit = cache.edit();
                    JSONObject daily = reply.optJSONObject("daily");
                    if (daily != null && daily.optJSONArray("time") != null) {
                        JSONArray days = daily.getJSONArray("time");
                        edit.putString("daily_day", days.getString(0));
                        for (int i = 0; i < Math.min(2, days.length()); i++) {
                            edit.putLong("min_" + i, Double.doubleToLongBits(daily.getJSONArray("temperature_2m_min").getDouble(i)))
                                    .putLong("max_" + i, Double.doubleToLongBits(daily.getJSONArray("temperature_2m_max").getDouble(i)))
                                    .putInt("dcode_" + i, daily.getJSONArray("weather_code").getInt(i));
                        }
                    } else {
                        edit.putString("daily_day", "");   // asked and none given: not asked again at once
                    }
                    // Another city was picked meanwhile: this weather is not its.
                    if (settings.getLong(LAT_KEY, 0) != Double.doubleToLongBits(lat)
                            || settings.getLong(LON_KEY, 0) != Double.doubleToLongBits(lon)) throw new java.util.concurrent.CancellationException();
                    edit.putLong("at_ms", System.currentTimeMillis())
                            .putLong("temp_c", Double.doubleToLongBits(current.getDouble("temperature_2m")))
                            .putInt("code", current.getInt("weather_code")).putBoolean("day", current.getInt("is_day") == 1)
                            .remove("failed_ms").commit();
                    ok = true;
                } catch (java.util.concurrent.CancellationException e) {
                    ok = false;
                } catch (Exception e) {
                    cache.edit().putLong("failed_ms", System.currentTimeMillis()).commit();
                    ok = false;
                }
                boolean done = ok;
                main.post(() -> {
                    fetching = false;
                    if (done) onChange.run();
                    else if (again) cache.edit().remove("failed_ms").apply();
                    again = false;
                    refresh();
                });
            });
        } catch (RejectedExecutionException shutDown) {
            fetching = false;
        }
    }

    /** Up to five cities matching what was typed, best first; blocks, so call it off the main thread. */
    static List<Place> search(String name) throws Exception {
        JSONObject reply = get("https://geocoding-api.open-meteo.com/v1/search?count=5&format=json&name="
                + URLEncoder.encode(name.trim(), "UTF-8") + "&language=" + Locale.getDefault().getLanguage());
        List<Place> out = new ArrayList<>();
        JSONArray results = reply.optJSONArray("results");
        if (results == null) return out;
        for (int i = 0; i < results.length(); i++) {
            JSONObject r = results.getJSONObject(i);
            StringBuilder detail = new StringBuilder(r.optString("admin1"));
            String country = r.optString("country");
            if (!country.isEmpty()) detail.append(detail.length() > 0 ? ", " : "").append(country);
            out.add(new Place(r.getString("name"), detail.toString(), r.getDouble("latitude"), r.getDouble("longitude")));
        }
        return out;
    }

    private static JSONObject get(String url) throws IOException, org.json.JSONException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
            return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } finally {
            connection.disconnect();
        }
    }

    /** The words for a WMO weather code. */
    static int sky(int code, boolean day) {
        switch (code) {
            case 0: return day ? R.string.sky_sunny : R.string.sky_clear;
            case 1: case 2: return R.string.sky_partly_cloudy;
            case 3: return R.string.sky_cloudy;
            case 45: case 48: return R.string.sky_fog;
            case 51: case 53: case 55: case 56: case 57: return R.string.sky_drizzle;
            case 61: case 63: case 66: return R.string.sky_rain;
            case 65: case 67: return R.string.sky_heavy_rain;
            case 71: case 73: case 75: case 77: case 85: case 86: return R.string.sky_snow;
            case 80: case 81: case 82: return R.string.sky_showers;
            default: return code >= 95 ? R.string.sky_thunderstorm : R.string.sky_cloudy;
        }
    }
}
