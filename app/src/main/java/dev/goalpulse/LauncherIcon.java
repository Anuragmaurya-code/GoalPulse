package dev.goalpulse;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.PersistableBundle;
import android.util.Log;
import java.util.Collections;
import java.util.List;

/** Keep legacy launcher entries and the pinned shortcut target stable across every mood. */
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

    private static ShortcutInfo.Builder portrait(Context c, int mood) {
        PersistableBundle extras = new PersistableBundle();
        extras.putInt(MOOD, mood);
        extras.putBoolean("adaptive", true);
        return new ShortcutInfo.Builder(c, ID)
                .setIcon(artwork(c, mood))
                .setExtras(extras);
    }

    private static ShortcutInfo shortcut(Context c, int mood) {
        // The OS remembers which launcher entry was enabled before this upgrade.
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (open == null || open.getComponent() == null) throw new IllegalStateException("No launcher entry");
        return portrait(c, mood)
                .setShortLabel("GoalPulse")
                .setLongLabel("Open GoalPulse")
                .setActivity(open.getComponent())
                .setIntent(new Intent(c, LauncherEntry.class).setAction(Intent.ACTION_MAIN))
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
            return manager.requestPinShortcut(shortcut(c, mood), done.getIntentSender());
        } catch (RuntimeException unavailable) {
            Log.w("GoalPulse", "Shortcut pinning unavailable", unavailable);
            return false;
        }
    }

    static synchronized void sync(Context c, int mood) {
        if (mood < 0 || mood >= PORTRAITS.length) mood = -1;
        try {
            ShortcutManager manager = c.getSystemService(ShortcutManager.class);
            ShortcutInfo current = find(manager.getPinnedShortcuts());
            if (current == null) current = find(manager.getDynamicShortcuts());
            if (current == null) {
                if (mood >= 0) manager.addDynamicShortcuts(Collections.singletonList(shortcut(c, mood)));
                return;
            }
            PersistableBundle data = current.getExtras();
            if (data != null && data.getBoolean("adaptive") && data.getInt(MOOD, -2) == mood) return;

            // A partial update preserves the original owner, intent, label and pin.
            // A throttled refresh leaves the previous metadata in place for the next retry.
            manager.updateShortcuts(Collections.singletonList(portrait(c, mood).build()));
        } catch (RuntimeException unavailable) {
            Log.w("GoalPulse", "Icon refresh deferred", unavailable);
        }
    }
}
