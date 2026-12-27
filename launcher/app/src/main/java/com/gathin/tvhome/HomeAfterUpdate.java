package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.Looper;

/**
 * An update replaces the launcher's process, and Home with it: when the installer then closes, Android resumes the
 * last task it still has, so confirming an update dropped the TV into the last app used (Netflix on the Xiaomi box)
 * instead of Home. Once the new version is in place, this puts Home back in front, if the launcher is the Home.
 */
public final class HomeAfterUpdate extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) return;
        Ota.apkFile(context).delete();   // installed: no longer needed
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo current = context.getPackageManager().resolveActivity(home, 0);
        if (current == null || current.activityInfo == null
                || !context.getPackageName().equals(current.activityInfo.packageName)) return;
        try {
            context.startActivity(home.setPackage(context.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) {
            // Refused from the background on this firmware: see below.
        }
        // Android 10 and later often drops that start without a word, the launcher having no window any more. The remote's
        // helper may press Home instead; it is bound again a moment after the update.
        Handler main = new Handler(Looper.getMainLooper());
        main.postDelayed(HomeAfterUpdate::pressHome, 1_500);
        main.postDelayed(HomeAfterUpdate::pressHome, 4_500);
    }

    private static void pressHome() {
        if (MainActivity.inFront) return;
        AccessibilityService helper = InputKeyService.running != null ? InputKeyService.running : HomeKeyService.running;
        if (helper != null) helper.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME);
    }
}
