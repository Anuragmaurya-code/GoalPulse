package dev.goalpulse;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.PersistableBundle;
import android.util.Log;
import java.util.Collections;
import java.util.List;

/** One mutable home shortcut. Never disable a launcher component to change artwork. */
final class LauncherIcon {
    static final String FOLLOW = "followVoldemortMood";
    static final String PINNED = "dev.goalpulse.MOOD_PINNED";
    private static final String ID = "goalpulse.mood";
    private static final String MOOD = "portrait";
    private static final int[] PORTRAITS = {
        R.mipmap.voldemort_0, R.mipmap.voldemort_1, R.mipmap.voldemort_2, R.mipmap.voldemort_3,
        R.mipmap.voldemort_4, R.mipmap.voldemort_5, R.mipmap.voldemort_6, R.mipmap.voldemort_7,
        R.mipmap.voldemort_8, R.mipmap.voldemort_9, R.mipmap.voldemort_10, R.mipmap.voldemort_11
    };

    static int preview(int mood) {
        return mood < 0 || mood >= PORTRAITS.length ? R.mipmap.launcher : PORTRAITS[mood];
    }

    private static ShortcutInfo shortcut(Context c, int mood) {
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (open == null || open.getComponent() == null) throw new IllegalStateException("No launcher activity");
        PersistableBundle extras = new PersistableBundle();
        extras.putInt(MOOD, mood);
        return new ShortcutInfo.Builder(c, ID)
                .setShortLabel("GoalPulse")
                .setLongLabel("Open GoalPulse")
                .setActivity(open.getComponent())
                .setIntent(open)
                .setIcon(Icon.createWithResource(c, preview(mood)))
                .setExtras(extras)
                .build();
    }

    private static ShortcutInfo find(List<ShortcutInfo> items) {
        for (ShortcutInfo item : items) if (ID.equals(item.getId())) return item;
        return null;
    }

    static boolean pinned(Context c) {
        try {
            return find(c.getSystemService(ShortcutManager.class).getPinnedShortcuts()) != null;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    // Pinning always requires a user gesture. A successful request still needs launcher approval.
    static boolean pin(Context c, int mood) {
        try {
            ShortcutManager manager = c.getSystemService(ShortcutManager.class);
            if (!manager.isRequestPinShortcutSupported()) return false;
            PendingIntent done = PendingIntent.getBroadcast(c, 0,
                    new Intent(c, GoalWidget.class).setAction(PINNED), PendingIntent.FLAG_IMMUTABLE);
            return manager.requestPinShortcut(shortcut(c, mood), done.getIntentSender());
        } catch (RuntimeException unavailable) {
            Log.w("GoalPulse", "Shortcut pinning unavailable", unavailable);
            return false;
        }
    }

    static void sync(Context c, int mood) {
        try {
            ShortcutManager manager = c.getSystemService(ShortcutManager.class);
            ShortcutInfo current = find(manager.getDynamicShortcuts());
            if (current == null) current = find(manager.getPinnedShortcuts());
            if (current == null && mood < 0) return;
            if (current != null && mood < 0 && !current.isPinned()) {
                // Retire only an unpinned long-press suggestion. Never remove a home icon.
                manager.removeDynamicShortcuts(Collections.singletonList(ID));
                return;
            }
            if (current != null && current.getExtras() != null
                    && current.getExtras().getInt(MOOD, -2) == mood) return;
            // Keep both the shortcut ID and the launcher activity stable. If rate limited,
            // the next alarm or resume sees the old portrait and retries the update.
            List<ShortcutInfo> item = Collections.singletonList(shortcut(c, mood));
            if (current == null) manager.addDynamicShortcuts(item);
            else manager.updateShortcuts(item);
        } catch (RuntimeException unavailable) {
            // Launcher restrictions and a locked user must not block logging or reminders.
            Log.w("GoalPulse", "Could not update mood shortcut", unavailable);
        }
    }
}
