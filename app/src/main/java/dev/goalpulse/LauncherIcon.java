package dev.goalpulse;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.PersistableBundle;
import android.util.Log;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The drawer uses aliases. The pinned shortcut always opens the same activity. */
final class LauncherIcon {
    static final String FOLLOW = "followVoldemortMood";
    static final String PINNED = "dev.goalpulse.MOOD_PINNED";
    private static final String ID = "goalpulse.mood";
    private static final String MOOD = "portrait";
    private static final String ORIGINAL = "dev.goalpulse.MainActivity";
    private static final String PREFIX = "dev.goalpulse.VoldemortIcon";
    private static final int[] PORTRAITS = {
        R.mipmap.voldemort_0, R.mipmap.voldemort_1, R.mipmap.voldemort_2, R.mipmap.voldemort_3,
        R.mipmap.voldemort_4, R.mipmap.voldemort_5, R.mipmap.voldemort_6, R.mipmap.voldemort_7,
        R.mipmap.voldemort_8, R.mipmap.voldemort_9, R.mipmap.voldemort_10, R.mipmap.voldemort_11
    };

    static int preview(int mood) {
        return mood < 0 || mood >= PORTRAITS.length ? R.mipmap.launcher : PORTRAITS[mood];
    }

    private static ComponentName drawer(Context c, int mood) {
        return new ComponentName(c, mood < 0 ? ORIGINAL : PREFIX + mood);
    }

    private static Icon artwork(Context c, int mood) {
        // Draw the two unmasked layers, including the 18dp bleed on a 108dp canvas.
        // Sending a pre-masked circle can cause the launcher to frame it a second time.
        AdaptiveIconDrawable icon = (AdaptiveIconDrawable) c.getDrawable(preview(mood));
        Bitmap pixels = Bitmap.createBitmap(324, 324, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(pixels);
        for (Drawable layer : new Drawable[]{icon.getBackground(), icon.getForeground()}) {
            layer.setBounds(0, 0, pixels.getWidth(), pixels.getHeight());
            layer.draw(canvas);
        }
        return Icon.createWithAdaptiveBitmap(pixels);
    }

    private static ShortcutInfo shortcut(Context c, int mood, ComponentName owner) {
        PersistableBundle extras = new PersistableBundle();
        extras.putInt(MOOD, mood);
        extras.putBoolean("adaptive", true);
        return new ShortcutInfo.Builder(c, ID)
                .setShortLabel("GoalPulse")
                .setLongLabel("Open GoalPulse")
                .setActivity(owner)
                .setIntent(new Intent(c, LauncherEntry.class).setAction(Intent.ACTION_MAIN))
                .setIcon(artwork(c, mood))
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

    static boolean pin(Context c, int mood) {
        try {
            ShortcutManager manager = c.getSystemService(ShortcutManager.class);
            if (!manager.isRequestPinShortcutSupported()) return false;
            PendingIntent done = PendingIntent.getBroadcast(c, 0,
                    new Intent(c, GoalWidget.class).setAction(PINNED), PendingIntent.FLAG_IMMUTABLE);
            return manager.requestPinShortcut(shortcut(c, mood, drawer(c, mood)), done.getIntentSender());
        } catch (RuntimeException unavailable) {
            Log.w("GoalPulse", "Shortcut pinning unavailable", unavailable);
            return false;
        }
    }

    private static boolean updateHome(Context c, int mood, ComponentName owner) {
        ShortcutManager manager = c.getSystemService(ShortcutManager.class);
        ShortcutInfo current = find(manager.getDynamicShortcuts());
        if (current == null) current = find(manager.getPinnedShortcuts());
        if (mood < 0 && current == null) return true;
        if (mood < 0 && !current.isPinned()) {
            manager.removeDynamicShortcuts(Collections.singletonList(ID));
            return true;
        }
        // Refresh existing 2.5.1 pins even if their mood has not changed.
        PersistableBundle data = current == null ? null : current.getExtras();
        if (data != null && data.getBoolean("adaptive") && data.getInt(MOOD, -2) == mood
                && owner.equals(current.getActivity())) return true;
        List<ShortcutInfo> item = Collections.singletonList(shortcut(c, mood, owner));
        return current == null ? manager.addDynamicShortcuts(item) : manager.updateShortcuts(item);
    }

    private static void setEnabled(PackageManager pm, ComponentName alias, boolean enabled) {
        boolean byDefault = ORIGINAL.equals(alias.getClassName());
        int state = enabled == byDefault ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                : enabled ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                          : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        pm.setComponentEnabledSetting(alias, state, PackageManager.DONT_KILL_APP);
    }

    static synchronized void sync(Context c, int mood) {
        if (mood < 0 || mood >= PORTRAITS.length) mood = -1;
        PackageManager pm = c.getPackageManager();
        ComponentName target = drawer(c, mood);
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(c.getPackageName());
        try {
            List<ComponentName> previous = new ArrayList<>();
            boolean active = false;
            for (ResolveInfo result : pm.queryIntentActivities(query, 0)) {
                String name = result.activityInfo.name;
                if (target.getClassName().equals(name)) active = true;
                else if (ORIGINAL.equals(name) || name.startsWith(PREFIX))
                    previous.add(new ComponentName(c, name));
            }
            // A shortcut owner must be a live launcher activity. Move the existing
            // ID to the new owner before retiring the old one, including on upgrades.
            if (!active) setEnabled(pm, target, true);
            boolean moved = false;
            try {
                moved = updateHome(c, mood, target);
            } finally {
                // Keep the old owner on throttling. The next refresh retries.
                if (!moved && !active && !previous.isEmpty()) setEnabled(pm, target, false);
            }
            if (moved) for (ComponentName old : previous) setEnabled(pm, old, false);
        } catch (RuntimeException unavailable) {
            Log.w("GoalPulse", "Icon refresh deferred", unavailable);
        }
    }
}
