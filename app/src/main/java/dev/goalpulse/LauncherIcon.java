package dev.goalpulse;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import static android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
import static android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
import static android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
import static android.content.pm.PackageManager.DONT_KILL_APP;

/** Switch only launcher aliases. PulseActivity, reminders and the widget always stay enabled. */
final class LauncherIcon {
    static final String FOLLOW = "followVoldemortMood";
    private static final String ORIGINAL = "dev.goalpulse.MainActivity";
    private static final String PREFIX = "dev.goalpulse.VoldemortIcon";
    private static final int[] PORTRAITS = {
        R.mipmap.voldemort_0, R.mipmap.voldemort_1, R.mipmap.voldemort_2, R.mipmap.voldemort_3,
        R.mipmap.voldemort_4, R.mipmap.voldemort_5, R.mipmap.voldemort_6, R.mipmap.voldemort_7,
        R.mipmap.voldemort_8, R.mipmap.voldemort_9, R.mipmap.voldemort_10, R.mipmap.voldemort_11
    };

    static int preview(int mood) {
        return mood < 0 ? R.mipmap.launcher : PORTRAITS[mood];
    }

    static void sync(Context context, int mood) {
        String name = mood < 0 || mood >= PORTRAITS.length ? ORIGINAL : PREFIX + mood;
        ComponentName target = new ComponentName(context, name);
        PackageManager pm = context.getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(context.getPackageName());
        try {
            // Read the real state so an upgrade or interrupted switch can repair itself.
            List<ComponentName> stale = new ArrayList<>();
            boolean active = false;
            for (ResolveInfo item : pm.queryIntentActivities(query, 0)) {
                String current = item.activityInfo.name;
                if (name.equals(current)) active = true;
                else if (ORIGINAL.equals(current) || current.startsWith(PREFIX))
                    stale.add(new ComponentName(context, current));
            }
            if (active && stale.isEmpty()) return;
            if (Build.VERSION.SDK_INT >= 33) {
                Batch.swap(pm, active ? null : target, stale);
            } else {
                // Before API 33 enable first, so a partial change never leaves zero entries.
                if (!active) pm.setComponentEnabledSetting(target, state(target, true), DONT_KILL_APP);
                for (ComponentName old : stale)
                    pm.setComponentEnabledSetting(old, state(old, false), DONT_KILL_APP);
            }
        } catch (RuntimeException unavailable) {
            // A restricted launcher must not interrupt a check-in, alarm or widget refresh.
            Log.w("GoalPulse", "Unable to update the launcher icon", unavailable);
        }
    }

    // Reset overrides when the requested state matches the manifest default.
    private static int state(ComponentName name, boolean enable) {
        if (ORIGINAL.equals(name.getClassName()) == enable) return COMPONENT_ENABLED_STATE_DEFAULT;
        return enable ? COMPONENT_ENABLED_STATE_ENABLED : COMPONENT_ENABLED_STATE_DISABLED;
    }

    @android.annotation.TargetApi(33)
    private static final class Batch {
        static void swap(PackageManager pm, ComponentName target, List<ComponentName> stale) {
            List<PackageManager.ComponentEnabledSetting> changes = new ArrayList<>();
            if (target != null) changes.add(new PackageManager.ComponentEnabledSetting(
                    target, state(target, true), DONT_KILL_APP));
            for (ComponentName old : stale) changes.add(new PackageManager.ComponentEnabledSetting(
                    old, state(old, false), DONT_KILL_APP));
            pm.setComponentEnabledSettings(changes);
        }
    }
}
