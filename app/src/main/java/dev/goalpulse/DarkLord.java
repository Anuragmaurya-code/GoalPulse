package dev.goalpulse;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import java.lang.ref.SoftReference;

/** Shared palette, portrait and scenery. No network or launcher component changes. */
final class DarkLord {
    static final int NIGHT=0xff050c0d, JADE=0xff79f2c2, GOLD=0xffe9c888, IVORY=0xfffff6df;
    static final Typeface DISPLAY=Typeface.create("serif",Typeface.BOLD);
    private static SoftReference<Bitmap> valley=new SoftReference<>(null);
    private static SoftReference<Bitmap> faces=new SoftReference<>(null);

    // Wallpaper builds and in-app previews can overlap. Only cache the two source bitmaps.
    private static synchronized Bitmap scene(Context context) {
        Bitmap b=valley.get();
        if (b==null) {
            b=BitmapFactory.decodeResource(context.getResources(),R.drawable.vale);
            valley=new SoftReference<>(b);
        }
        return b;
    }

    private static synchronized Bitmap sheet(Context context) {
        Bitmap b=faces.get();
        if (b==null) {
            b=BitmapFactory.decodeResource(context.getResources(),R.drawable.voldemort);
            faces=new SoftReference<>(b);
        }
        return b;
    }

    static Bitmap portrait(Context ctx,int mood) {
        return Bitmap.createBitmap(sheet(ctx),Voldemort.left(mood),Voldemort.top(mood),Voldemort.SIZE,Voldemort.SIZE);
    }

    static void star(Canvas c,Paint p,float x,float y,float r,int color) {
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        Path path=new Path();
        path.moveTo(x,y-r);
        path.lineTo(x+r*.22f,y-r*.21f);
        path.lineTo(x+r*.72f,y);
        path.lineTo(x+r*.22f,y+r*.21f);
        path.lineTo(x,y+r);
        path.lineTo(x-r*.22f,y+r*.21f);
        path.lineTo(x-r*.72f,y);
        path.lineTo(x-r*.22f,y-r*.21f);
        path.close();
        c.drawPath(path,p);
    }

    private static void glow(Canvas c,Paint p,float x,float y,float r,int color) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(x,y,r,color,color & 0xffffff,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r,p);
        p.setShader(null);
    }

    // Engraved double rim with four compass points. The face is always a single tile.
    static void seal(Context ctx,Canvas c,int mood,float x,float y,float radius,boolean victory) {
        c.save();
        c.translate(x,y);
        c.scale(radius/150f,radius/150f);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        int metal=victory?0xffffd87a:GOLD;
        glow(c,p,0,0,265,victory?0x66835612:0x7c138565);
        p.setColor(0xff061313);
        c.drawCircle(0,0,145,p);
        Path circle=new Path();
        circle.addCircle(0,0,135,Path.Direction.CW);
        c.save();
        c.clipPath(circle);
        int sx=Voldemort.left(mood),sy=Voldemort.top(mood);
        c.drawBitmap(sheet(ctx),new Rect(sx,sy,sx+Voldemort.SIZE,sy+Voldemort.SIZE),
                new RectF(-137,-137,137,137),p);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xff609481);
        p.setStrokeWidth(2);
        c.drawCircle(0,0,135,p);
        p.setColor(metal);
        p.setStrokeWidth(2.5f);
        for (int i=0;i<4;i++) c.drawArc(-145,-145,145,145,5+i*90,80,false,p);
        p.setStrokeWidth(1.8f);
        p.setColor(0xa0aeb597);
        c.save();
        for(int i=0;i<48;i++) {
            if(i%12!=0) c.drawLine(0,-150,0,i%3==0?-157:-153,p);
            c.rotate(7.5f);
        }
        c.restore();
        for (int i=0;i<4;i++) {
            star(c,p,0,-146,16,metal);
            c.rotate(90);
        }
        c.restore();
    }

    // Keep the left side quiet behind the main goal, and let the spires rise on the right.
    static void banner(Context ctx,Canvas c,float w,float h,boolean widget) {
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        Bitmap b=scene(ctx);
        float full=Math.max(h,w*b.getHeight()/b.getWidth());
        float top=-(full-h)*.16f;
        c.drawBitmap(b,null,new RectF(0,top,w,top+full),p);
        p.setShader(new LinearGradient(0,0,w,0,new int[]{0xf1061414,0xcb07221d,0x44102c24},
                new float[]{0,.48f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);
        p.setShader(new LinearGradient(0,0,0,h,0x00050c0d,widget?0xa8050c0d:NIGHT,Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);
    }

    static Drawable backdrop(Context ctx) {
        return new Drawable() {
            @Override public void draw(Canvas c) {
                Rect r=getBounds();
                if (r.isEmpty()) return;
                c.drawColor(NIGHT);
                float h=Math.min(r.height(),r.width()*.68f);
                c.save();
                c.clipRect(0,0,r.width(),h);
                banner(ctx,c,r.width(),h,false);
                c.restore();
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter f) {}
            @Override public int getOpacity() { return PixelFormat.OPAQUE; }
        };
    }

    // The clock sits either side of the crest on a compact split-clock lock screen.
    // Draw in screen pixels so the painting always reaches the edges on other aspect ratios.
    static void wallpaper(Context ctx,Canvas c,int width,int height,Checklist tasks) {
        float w=width,h=height, cx=w*.5f, cy=h*.103f, radius=Math.min(.060f*h,.143f*w);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        c.drawColor(NIGHT);
        Bitmap b=scene(ctx);
        float bh=Math.max(.338f*h,w*b.getHeight()/b.getWidth());
        float bw=bh*b.getWidth()/b.getHeight();
        c.drawBitmap(b,null,new RectF(cx-bw/2,h-bh,cx+bw/2,h),p);
        p.setShader(new LinearGradient(0,0,0,h,new int[]{NIGHT,NIGHT,0x00050c0d,0x11050c0d,0xb0050c0d},
                new float[]{0,Math.max(.595f,1-bh/h),.737f,.82f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);
        p.setShader(null);
        glow(c,p,cx,cy,w*.73f,0x8f0f5643);
        glow(c,p,w*.03f,h*.36f,w*.64f,0x50155341);
        glow(c,p,w,h*.54f,w*.53f,0x3914493d);

        // Fixed stars prevent the background jumping when just one task changes.
        java.util.Random stars=new java.util.Random(29);
        for(int i=0;i<154;i++) {
            float x=stars.nextFloat()*w,y=stars.nextFloat()*h*.177f;
            p.setColor(i%5==0?0x99ffe3a1:0x6076c4ae);
            c.drawCircle(x,y,(.4f+stars.nextFloat()*1.5f)*w/1080,p);
        }
        c.save();
        c.translate(cx,cy);
        c.scale(radius/150f,radius/150f);
        for(int side=0;side<2;side++) {
            p.setShader(new LinearGradient(150,0,475,0,0xb7dcbb7c,0x00dcbb7c,Shader.TileMode.CLAMP));
            p.setStrokeWidth(1.7f);
            c.drawLine(158,0,475,0,p);
            c.drawLine(182,-6,351,-6,p);
            p.setShader(null);
            star(c,p,190,0,12,GOLD);
            star(c,p,276,0,7,0xff94bfa8);
            star(c,p,339,-68,9,0xbbf4ddad);
            star(c,p,212,-92,5,0xffadcfb7);
            c.scale(-1,1);
        }
        c.restore();
        seal(ctx,c,Voldemort.checklistMood(tasks),cx,cy,radius,tasks.complete());
    }

    private DarkLord() {}
}
