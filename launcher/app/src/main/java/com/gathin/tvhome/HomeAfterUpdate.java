package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;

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
            // Refused from the background on this firmware: the next Home key brings it back as before.
        }
    }
}
