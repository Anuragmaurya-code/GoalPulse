package dev.goalpulse;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.lang.ref.SoftReference;

/** Only the finished small image crosses the launcher boundary. The source atlas stays here. */
final class WidgetCanvas implements WidgetArt.Surface {
    private static SoftReference<Bitmap> cache = new SoftReference<>(null);
    private final Bitmap sheet;
    private final Canvas canvas;
    private final float width;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Typeface HEAD = Typeface.create("sans-serif-black", Typeface.NORMAL);
    private static final Typeface BODY = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private WidgetCanvas(Context c, Canvas canvas, float width) {
        this.canvas = canvas;
        this.width = width;
        Bitmap source = cache.get();
        if (source == null) {
            source = BitmapFactory.decodeResource(c.getResources(), R.drawable.pip);
            cache = new SoftReference<>(source);
        }
        sheet = source;
    }

    static Bitmap render(Context c, WidgetState state, float ratio) {
        ratio = Math.max(.91f, Math.min(2.25f, ratio));
        int h = Math.min(400, Math.round(490 / ratio));
        int w = Math.round(ratio * h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.scale(h / 400f, h / 400f);
        float units = 400f * w / h;
        WidgetArt.draw(new WidgetCanvas(c, canvas, units), state, units);
        return bmp;
    }

    public void background(int a, int b, float radius) {
        Path path = new Path();
        path.addRoundRect(0, 0, width, 400, radius, radius, Path.Direction.CW);
        canvas.clipPath(path);
        p.setShader(new LinearGradient(0, 0, width*.2f, 400, a, b, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, 400, p);
        p.setShader(null);
    }
    private void paint(int color, float width) {
        p.setStyle(width > 0 ? Paint.Style.STROKE : Paint.Style.FILL);
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
    }
    public void disc(float x, float y, float r, int color) {
        paint(color, 0);
        canvas.drawCircle(x, y, r, p);
    }
    public void line(float x, float y, float dx, float dy, float stroke, int color) {
        paint(color, stroke);
        canvas.drawLine(x, y, x + dx, y + dy, p);
    }
    public void ring(float x, float y, float r, float sweep, float stroke, int color) {
        paint(color, stroke);
        canvas.drawArc(x-r, y-r, x+r, y+r, -90, sweep, false, p);
    }
    public void star(float x, float y, float r, int color) {
        paint(color, 0);
        Path path = new Path();
        path.moveTo(x, y-r);
        path.quadTo(x, y, x+r, y);
        path.quadTo(x, y, x, y+r);
        path.quadTo(x, y, x-r, y);
        path.quadTo(x, y, x, y-r);
        canvas.drawPath(path, p);
    }
    public void sprite(int index, float x, float y, float size) {
        int[] f = WidgetArt.FRAMES[index];
        paint(0xffffffff, 0);
        canvas.drawBitmap(sheet, new Rect(f[0], f[1], f[2], f[3]), new RectF(x, y, x+size, y+size), p);
    }
    public float measure(String value, float size, boolean bold) {
        p.setTypeface(bold ? HEAD : BODY);
        p.setTextSize(size);
        return p.measureText(value);
    }
    public void text(String value, float x, float baseline, float size, boolean bold, int color) {
        paint(color, 0);
        measure(value, size, bold);
        canvas.drawText(value, x, baseline, p);
    }
}
