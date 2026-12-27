package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Remote-friendly settings owned by the launcher, in two panes: on the left the title and what the focused row does,
 * on the right the rows, each with its current value. System settings stay one row away. The layout (four apps per
 * row, no grid under the dock, a solid dock, animations on) is fixed in config.xml and has no row here (FixedLayout).
 */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale and appearance
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private SharedPreferences choices;
    private TextView helpTitle, helpText;
    private View weatherRow, appearanceRow, nightRow, autoUpdateRow, openOnStartRow, resetRow;
    private String clockFormat;
    /** The settings' own light: no app's colour, a calm blue. */
    static final int SETTINGS_COLOR = 0xFF3F6FE8;
    private LightField light;
    private boolean motion;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_launcher_settings);
        getWindow().setBackgroundDrawable(null);   // the light covers it all
        light = LightField.behind(findViewById(R.id.settingsRoot), SETTINGS_COLOR);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        Config config = Config.load(this);
        clockFormat = config.clockFormat;
        motion = config.animations && !config.reducedMotion;
        helpTitle = findViewById(R.id.helpTitle);
        helpText = findViewById(R.id.helpText);
        String version = Ota.installedVersionName(this);
        ((TextView) findViewById(R.id.settingsVersion)).setText(getString(R.string.settings_version, version));

        View reorderRow = row(R.id.reorderChoice, R.string.reorder, R.string.reorder_hint, v -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
        });
        reorderRow.setVisibility(config.launcherSettingsButton ? View.VISIBLE : View.GONE);
        weatherRow = row(R.id.weatherChoice, R.string.weather_title, R.string.weather_help, v -> askCity());
        appearanceRow = row(R.id.appearanceChoice, R.string.settings_section_look, R.string.appearance_help, v -> {
            Appearance.setMode(this, Appearance.next(Appearance.mode(this)));
            changed();
            // These settings take the new colours at once; Home rebuilds when it comes back.
            refreshOrRecolour();
        });
        nightRow = row(R.id.nightChoice, R.string.night_mode_title, R.string.night_mode_help, v -> {
            choices.edit().putBoolean(MainActivity.NIGHT_MODE_KEY, !nightMode()).apply();
            changed();
            refresh();
        });
        autoUpdateRow = row(R.id.autoUpdateChoice, R.string.auto_update_title, R.string.auto_update_help, v -> {
            AutoUpdate.setEnabled(this, !AutoUpdate.enabled(this));
            refresh();
        });
        row(R.id.updateChoice, R.string.ota_update, R.string.ota_update_help,
                v -> open(new Intent(this, UpdateActivity.class)));
        openOnStartRow = row(R.id.openOnStartChoice, R.string.open_on_start_label, R.string.open_on_start_help,
                v -> showOpenOnStartPicker());
        openOnStartRow.setVisibility(config.openOnStartChoice ? View.VISIBLE : View.GONE);
        row(R.id.defaultHomeChoice, R.string.home_settings, R.string.home_settings_help,
                v -> open(new Intent(this, HomeSettingsActivity.class)));
        row(R.id.tvSettingsChoice, R.string.tv_settings, R.string.tv_settings_help,
                v -> open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        resetRow = row(R.id.followThemeChoice, R.string.settings_reset, R.string.settings_reset_help, v -> {
            if (!hasOnTvChoices()) return;
            choices.edit().remove(Config.CLOCK_FORMAT_KEY).remove(OpenOnStart.KEY)
                    .remove(MainActivity.NIGHT_MODE_KEY).remove(Appearance.KEY).commit();
            changed();
            recreate();
        });

        int[] clockIds = {R.id.clockSystem, R.id.clock12, R.id.clock24};
        for (int i = 0; i < clockIds.length; i++) {
            final String value = CLOCK_FORMATS[i];
            clockChoices[i] = findViewById(clockIds[i]);
            explain(clockChoices[i], R.string.clock_format_title, R.string.clock_format_help);
            clockChoices[i].setOnClickListener(v -> {
                if (value.equals(clockFormat)) return;
                clockFormat = value;
                choices.edit().putString(Config.CLOCK_FORMAT_KEY, value).apply();
                changed();
                refresh();
            });
        }
        // Mirror text alignment without globally opting the launcher into RTL. Numeric rows
        // still need explicit ordering in Android's no-supportsRtl compatibility mode.
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) reverseRow(clockChoices);
        refresh();
        if (state == null) (config.launcherSettingsButton ? reorderRow : weatherRow).requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        light.keepDrifting(findViewById(R.id.settingsRoot), motion);
    }

    /** Every key puts the light's drift off for a moment, and its sleep for ten minutes. */
    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        if (light != null && hasWindowFocus()) light.keepDrifting(findViewById(R.id.settingsRoot), motion);
    }

    /** These settings in the right appearance, which the sun or another city may have changed since they opened. */
    private void refreshOrRecolour() {
        boolean built = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_NO;
        if (Appearance.light(this) != built) recreate();
        else refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        light.keepDrifting(findViewById(R.id.settingsRoot), false);
    }

    /** Fills a settings_row: its name, what it does for the left pane, and its action. */
    private View row(int id, int title, int help, View.OnClickListener action) {
        View row = findViewById(id);
        ((TextView) row.findViewById(R.id.rowTitle)).setText(title);
        explain(row, title, help);
        row.setOnClickListener(action);
        return row;
    }

    /** The left pane says what the focused row or choice does. */
    private void explain(View view, int title, int help) {
        view.setOnFocusChangeListener((v, focused) -> {
            if (!focused) return;
            helpTitle.setText(title);
            helpText.setText(help);
        });
    }

    private static void value(View row, CharSequence text) {
        ((TextView) row.findViewById(R.id.rowValue)).setText(text);
    }

    /** An on/off row shows a switch; its state is still said in words for a screen reader. */
    private void onOff(View row, boolean on) {
        TextView value = row.findViewById(R.id.rowValue);
        value.setText("");
        value.setCompoundDrawables(null, null, new SwitchMark(on, getColor(R.color.settings_accent),
                getResources().getDisplayMetrics().density), null);
        row.setContentDescription(((TextView) row.findViewById(R.id.rowTitle)).getText() + ", "
                + getString(on ? R.string.on : R.string.off));
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    /** Off, then every app with a TV entry point by name. Saved at once; it is read on the next boot. */
    private void showOpenOnStartPicker() {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.open_on_start_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
                    else {
                        OpenOnStart.skipThisBoot(this);
                        choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
                    }
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved, whether these
     * settings are left with Back or with the remote's Home button (which cancels the activity result).
     */
    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private void refresh() {
        for (int i = 0; i < clockChoices.length; i++) {
            clockChoices[i].setSelected(CLOCK_FORMATS[i].equals(clockFormat));
        }
        String city = HomeWeather.city(this);
        value(weatherRow, city.isEmpty() ? getString(R.string.off) : city);
        value(appearanceRow, appearanceLabel());
        onOff(nightRow, nightMode());
        onOff(autoUpdateRow, AutoUpdate.enabled(this));
        value(openOnStartRow, openOnStartLabel());
        boolean resettable = hasOnTvChoices();
        value(resetRow, resettable ? "" : getString(R.string.settings_reset_none));
        resetRow.setAlpha(resettable ? 1f : 0.6f);
    }

    /** Dark, Light, or Auto with the time it changes next ("Auto · light until 17:02"). */
    private String appearanceLabel() {
        String mode = Appearance.mode(this);
        if (Appearance.LIGHT.equals(mode)) return getString(R.string.appearance_light);
        if (!Appearance.AUTO.equals(mode)) return getString(R.string.appearance_dark);
        int[] sun = Appearance.sun(this, LocalDate.now());
        LocalTime now = LocalTime.now();
        int minute = now.getHour() * 60 + now.getMinute();
        boolean light = Appearance.isDay(minute, sun[0], sun[1]);
        // Light until sunset; dark until sunrise (tomorrow's, close enough to today's for a label).
        int until = light ? sun[1] : sun[0];
        String time = android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date.from(
                LocalDate.now().atTime((until / 60) % 24, until % 60).atZone(java.time.ZoneId.systemDefault()).toInstant()));
        return getString(light ? R.string.appearance_auto_light_until : R.string.appearance_auto_dark_until, time);
    }

    /**
     * The city for the weather line: type a name with the remote's keyboard, then pick it from the matches. With a city
     * set, Off clears it and hides the line. Only the typed name, then the picked city's position, leave the TV.
     */
    private void askCity() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        // In the dialog's own theme, which is light or dark with the appearance: in the screen's, it was white on white.
        android.widget.EditText input = new android.widget.EditText(b.getContext());
        input.setSingleLine(true);
        input.setHint(R.string.weather_search_hint);
        input.setText(HomeWeather.city(this));
        input.setSelectAllOnFocus(true);
        android.widget.FrameLayout room = new android.widget.FrameLayout(b.getContext());
        int side = Math.round(20 * getResources().getDisplayMetrics().density);   // in line with the title
        room.setPadding(side, side / 2, side, 0);
        room.addView(input);
        b.setTitle(R.string.weather_search_title)
                .setView(room)
                .setPositiveButton(R.string.search, (d, w) -> searchCity(input.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null);
        if (!HomeWeather.city(this).isEmpty()) {
            b.setNeutralButton(R.string.off, (d, w) -> {
                HomeWeather.clearCity(this);
                changed();
                refreshOrRecolour();
            });
        }
        b.show();
    }

    private void searchCity(String typed) {
        if (typed.trim().isEmpty()) return;
        new Thread(() -> {
            List<HomeWeather.Place> found;
            try {
                found = HomeWeather.search(typed);
            } catch (Exception e) {
                found = null;
            }
            List<HomeWeather.Place> result = found;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (result == null) {
                    Toast.makeText(this, R.string.weather_search_failed, Toast.LENGTH_LONG).show();
                } else if (result.isEmpty()) {
                    Toast.makeText(this, getString(R.string.weather_search_none, typed.trim()), Toast.LENGTH_LONG).show();
                } else {
                    String[] labels = new String[result.size()];
                    for (int i = 0; i < labels.length; i++) {
                        HomeWeather.Place p = result.get(i);
                        labels[i] = p.detail.isEmpty() ? p.name : p.name + " — " + p.detail;
                    }
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.weather_search_title)
                            .setItems(labels, (d, which) -> {
                                HomeWeather.setCity(this, result.get(which));
                                changed();
                                // Auto appearance follows the new city's sun: rebuild if that turned it light or dark.
                                refreshOrRecolour();
                            })
                            .setNegativeButton(android.R.string.cancel, null)
                            .show();
                }
            });
        }, "city-search").start();
    }

    /** Night mode as saved on this TV, else config.xml's night_mode. */
    private boolean nightMode() {
        return choices.getBoolean(MainActivity.NIGHT_MODE_KEY, getResources().getBoolean(R.bool.night_mode));
    }

    private boolean hasOnTvChoices() {
        return choices.contains(Config.CLOCK_FORMAT_KEY) || choices.contains(OpenOnStart.KEY)
                || choices.contains(MainActivity.NIGHT_MODE_KEY) || choices.contains(Appearance.KEY);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
