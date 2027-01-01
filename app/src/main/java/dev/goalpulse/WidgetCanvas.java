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
    private final Context context;
    private final Canvas canvas;
    private final float width;
    private boolean wizard, victory;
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
        WidgetCanvas painter=new WidgetCanvas(c,canvas,units);
        painter.wizard=state.style==WidgetStyle.VOLDEMORT;
        painter.victory=state.checklist!=null && state.checklist.tasks.complete();
        WidgetArt.draw(painter,state,units);
        return bmp;
    }

    static Bitmap roundPortrait(Context context, int mood) {
        int n=Voldemort.SIZE;
        Bitmap face=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        DarkLord.seal(context,new Canvas(face),mood,n/2f,n/2f,n*.45f,mood==10);
        return face;
    }

    static Bitmap portrait(Context context,Companion companion,int mood) {
        if (companion==Companion.VOLDEMORT) return DarkLord.portrait(context,mood);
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
        if (wizard) {
            DarkLord.banner(context,canvas,width,300,true);
            paint(0x995d806e,4);
            canvas.drawPath(path,p);
            return;
        }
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
        if (style==WidgetStyle.VOLDEMORT) {
            float r=Math.min(123,size*.455f);
            float center=size<187?300-size*.51f:150;
            DarkLord.seal(context,canvas,index,x+size*.48f,center,r,victory);
            return;
        }
        Bitmap sheet=portraitSheet();
        int n=sheet.getWidth()/3;
        int sx=index%3*n, sy=index/3*n;
        Rect source=new Rect(sx+1,sy+1,sx+n-1,sy+n-1);
        float y=300-size;
        paint(0xffffffff,0);
        canvas.drawBitmap(sheet,source,new RectF(x,y,x+size,300),p);
        p.setShader(new LinearGradient(x,0,x+size*.19f,0,0xff000000,0x00000000,Shader.TileMode.CLAMP));
        canvas.drawRect(x-1,y,x+size*.2f,300,p);
        p.setShader(null);
    }
    public float measure(String value,float size,boolean bold) {
        p.setTypeface(wizard && bold ? DarkLord.DISPLAY : bold ? HEAD : BODY);
        p.setTextSize(size);
        return p.measureText(value);
    }
    public void text(String value,float x,float baseline,float size,boolean bold,int color) {
        paint(color,0);
        measure(value,size,bold);
        canvas.drawText(value,x,baseline,p);
    }
}
