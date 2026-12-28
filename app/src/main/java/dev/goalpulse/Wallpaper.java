package dev.goalpulse;

import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class Wallpaper {
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile int revision;

    static Board snapshot(Store db, List<Goal> goals, LocalDateTime now) {
        Board b = new Board(now, db.prefs.getInt("theme", 0), db.prefs.getInt("position", 0));
        for (Goal g : goals) {
            if (!g.pinned || !g.active(now.toLocalDate())) continue;
            int slot = g.slot(now);
            String detail = !g.journal ? "Daily goal" : (slot < 0 ? "Starts " + Goal.time(g.first)
                    : Goal.time(slot) + " check-in");
            b.rows.add(new Board.Row(g.title, detail, db.done(g, now)));
        }
        return b;
    }

    @SuppressWarnings("deprecation")
    static float ratio(Context c) {
        Point p = new Point();
        c.getSystemService(WindowManager.class).getDefaultDisplay().getRealSize(p);
        return Math.max(1.6f, Math.min(2.5f, Math.max(p.x, p.y) / (float)Math.max(1, Math.min(p.x, p.y))));
    }

    static Bitmap render(Board board, int width, float ratio) {
        Bitmap bmp = Bitmap.createBitmap(width, Math.round(width * ratio), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.scale(width / 1000f, width / 1000f);
        board.draw(new AndroidSurface(canvas, 1000 * ratio), 1000 * ratio);
        return bmp;
    }

    static void update(Context c, Store db, List<Goal> goals, LocalDateTime now,
                       boolean force, Runnable finished) {
        SharedPreferences prefs = db.prefs;
        Board b = snapshot(db, goals, now);
        String signature = b.signature();
        if (!force && signature.equals(prefs.getString("lastBoard", ""))) {
            if (finished != null) finished.run();
            return;
        }
        float ratio = ratio(c);
        int token = ++revision;
        WRITER.execute(() -> {
            Bitmap bitmap = null;
            try {
                if (token != revision || !prefs.getBoolean("wall", false)) return;
                WallpaperManager wm = WallpaperManager.getInstance(c);
                if (!wm.isWallpaperSupported() || !wm.isSetWallpaperAllowed()) {
                    throw new IOException("Wallpaper changes are blocked on this device.");
                }
                bitmap = render(b, 1080, ratio);
                if (token != revision || !prefs.getBoolean("wall", false)) return;
                int id = wm.setBitmap(bitmap, null, false, WallpaperManager.FLAG_LOCK);
                if (id == 0) throw new IOException("Android rejected the wallpaper.");
                prefs.edit().putInt("wallId", id).putString("lastBoard", signature)
                        .putLong("updated", System.currentTimeMillis()).remove("wallError").apply();
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                prefs.edit().putString("wallError", "Could not set the lock screen. Check your theme and wallpaper permissions, then retry.")
                        .remove("lastBoard").apply();
            } finally {
                if (bitmap != null) bitmap.recycle();
                if (finished != null) MAIN.post(finished);
            }
        });
    }

    static void stop(Context c, Store db, boolean remove, Runnable finished) {
        revision++;
        SharedPreferences prefs = db.prefs;
        prefs.edit().putBoolean("wall", false).remove("lastBoard").remove("wallError").apply();
        Reminders.sync(c);
        WRITER.execute(() -> {
            try {
                if (!remove || prefs.getBoolean("wall", false)) return;
                WallpaperManager wm = WallpaperManager.getInstance(c);
                int ours = prefs.getInt("wallId", 0);
                // Never clear an unrelated wallpaper that the user chose separately.
                if (ours > 0 && wm.getWallpaperId(WallpaperManager.FLAG_LOCK) == ours) {
                    wm.clear(WallpaperManager.FLAG_LOCK);
                }
            } catch (IOException | RuntimeException e) {
                prefs.edit().putString("wallError", "Updates stopped. Choose a replacement lock screen in phone settings.").apply();
            } finally {
                MAIN.post(finished);
            }
        });
    }

    private static final class AndroidSurface implements Board.Surface {
        final Canvas canvas;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float height;
        AndroidSurface(Canvas canvas, float h) { this.canvas = canvas; height = h; }
        private void paint(int color, float width) {
            p.setColor(color);
            p.setStyle(width > 0 ? Paint.Style.STROKE : Paint.Style.FILL);
            p.setStrokeWidth(width);
            p.setStrokeCap(Paint.Cap.ROUND);
        }
        public void background(int a, int b) {
            p.setShader(new LinearGradient(0, 0, 800, height, a, b, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, 1000, height + 2, p);
            p.setShader(null);
        }
        public void box(float x, float y, float w, float h, float r, int color) {
            paint(color, 0);
            canvas.drawRoundRect(x, y, x+w, y+h, r, r, p);
        }
        public void line(float x, float y, float x2, float y2, float width, int color) {
            paint(color, width);
            canvas.drawLine(x, y, x2, y2, p);
        }
        public void arc(float x, float y, float r, float a, float b, float width, int color) {
            paint(color, width);
            canvas.drawArc(x-r, y-r, x+r, y+r, a, b, false, p);
        }
        public void wave(float y, float bend, float slope, float width, int color) {
            paint(color, width);
            Path path = new Path();
            path.moveTo(-20, y);
            path.cubicTo(405, y+bend, 555, y-bend, 1020, y+slope);
            canvas.drawPath(path, p);
        }
        public float measure(String val, float size, boolean bold) {
            p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            p.setTextSize(size);
            return p.measureText(val);
        }
        public void text(String val, float x, float y, float size, boolean bold, int color) {
            paint(color, 0);
            measure(val, size, bold);
            canvas.drawText(val, x, y, p);
        }
    }
}
