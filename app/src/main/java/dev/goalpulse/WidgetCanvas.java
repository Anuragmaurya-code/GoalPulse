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

/** Only the small finished frame goes to the launcher. */
final class WidgetCanvas implements WidgetArt.Surface {
    private static SoftReference<Bitmap> cache = new SoftReference<>(null);
    private static SoftReference<Bitmap> wizardCache = new SoftReference<>(null);
    private final Context context;
    private final Canvas canvas;
    private final float width;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Typeface HEAD = Typeface.create("sans-serif-black", Typeface.NORMAL);
    private static final Typeface BODY = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private WidgetCanvas(Context c, Canvas canvas, float width) {
        this.canvas = canvas;
        this.width = width;
        this.context = c;
    }

    static Bitmap render(Context c, WidgetState state, float ratio) {
        // Fill the launcher allocation even when an old two-row placement survives an update.
        ratio = Math.max(.95f,Math.min(4.5f,ratio));
        int h = Math.min(WidgetArt.HEIGHT, Math.round(632 / ratio));
        int w = Math.round(ratio * h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.scale(h / 300f, h / 300f);
        float units = 300f * w / h;
        WidgetArt.draw(new WidgetCanvas(c, canvas, units), state, units);
        return bmp;
    }

    private static Bitmap wizardSheet(Context context) {
        Bitmap sheet=wizardCache.get();
        if (sheet==null) {
            sheet=BitmapFactory.decodeResource(context.getResources(),R.drawable.voldemort);
            wizardCache=new SoftReference<>(sheet);
        }
        return sheet;
    }

    private static Rect wizardBounds(int mood) {
        int x=Voldemort.left(mood), y=Voldemort.top(mood);
        return new Rect(x,y,x+Voldemort.SIZE,y+Voldemort.SIZE);
    }

    static Bitmap roundPortrait(Context context, int mood) {
        Bitmap tile = portrait(context, Companion.VOLDEMORT, mood);
        int n = tile.getWidth();
        Bitmap face = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        brush.setShader(new android.graphics.BitmapShader(tile, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(face).drawCircle(n / 2f, n / 2f, n / 2f, brush);
        return face;
    }

    static Bitmap portrait(Context context,Companion companion,int mood) {
        if (companion==Companion.VOLDEMORT) {
            Rect r=wizardBounds(mood);
            return Bitmap.createBitmap(wizardSheet(context),r.left,r.top,r.width(),r.height());
        }
        Bitmap b=Bitmap.createBitmap(240,240,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);
        c.drawColor(Doom.SHADOWS[mood]);
        c.translate(0,-60);
        Mask.draw(new WidgetCanvas(context,c,240),240,240,mood);
        return b;
    }

    public void background(int a,int b,float r) {
        Path path = new Path();
        path.addRoundRect(0,0,width,300,r,r,Path.Direction.CW);
        canvas.clipPath(path);
        p.setShader(new LinearGradient(0,0,width*.53f,0,a,b,Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,width,300,p);
        p.setShader(null);
    }

    private void paint(int color, float stroke) {
        p.setStyle(stroke > 0 ? Paint.Style.STROKE : Paint.Style.FILL);
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(stroke);
    }
    public void disc(float x,float y,float r,int color) {
        paint(color,0);
        canvas.drawCircle(x,y,r,p);
    }
    public void line(float x,float y,float dx,float dy,float stroke,int color) {
        paint(color,stroke);
        canvas.drawLine(x,y,x+dx,y+dy,p);
    }
    public void poly(int color,float... points) {
        paint(color,0);
        Path path=new Path();
        path.moveTo(points[0],points[1]);
        for (int i=2; i<points.length; i+=2) path.lineTo(points[i],points[i+1]);
        path.close();
        canvas.drawPath(path,p);
    }
    private Bitmap portraitSheet() {
        Bitmap sheet=cache.get();
        if (sheet==null) {
            BitmapFactory.Options opts=new BitmapFactory.Options();
            opts.inSampleSize=2;
            sheet=BitmapFactory.decodeResource(context.getResources(),R.drawable.portraits,opts);
            cache=new SoftReference<>(sheet);
        }
        return sheet;
    }
    public void portrait(WidgetStyle style,int index,float x,float size) {
        boolean wizard=style==WidgetStyle.VOLDEMORT;
        Bitmap sheet=wizard?wizardSheet(context):portraitSheet();
        Rect source;
        if (wizard) source=wizardBounds(index);
        else {
            int n=sheet.getWidth()/3;
            int sx=index%3*n, sy=index/3*n;
            source=new Rect(sx+1,sy+1,sx+n-1,sy+n-1);
        }
        float y=300-size;
        paint(0xffffffff,0);
        canvas.drawBitmap(sheet,source,new RectF(x,y,x+size,300),p);
        p.setShader(new LinearGradient(x,0,x+size*.19f,0,0xff000000,0x00000000,Shader.TileMode.CLAMP));
        canvas.drawRect(x-1,y,x+size*.2f,300,p);
        p.setShader(null);
    }
    public float measure(String value,float size,boolean bold) {
        p.setTypeface(bold ? HEAD : BODY);
        p.setTextSize(size);
        return p.measureText(value);
    }
    public void text(String value,float x,float baseline,float size,boolean bold,int color) {
        paint(color,0);
        measure(value,size,bold);
        canvas.drawText(value,x,baseline,p);
    }
}
