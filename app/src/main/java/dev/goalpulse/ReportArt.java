package dev.goalpulse;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Portrait layout for a system lock screen. The clock and unlock controls own the ends. */
final class ReportArt {
    private static final int WHITE=0xfff1fff6, MAIN=0xff83ffa7, MUTED=0xffa9c6bb;
    private static final int BLUE=0xff90c7ff, CORAL=0xffff937e, UNKNOWN=0xff638078;
    private static final Typeface BOLD=Typeface.create("sans-serif-black",Typeface.NORMAL);
    private static final Typeface BODY=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private static final Typeface MONO=Typeface.MONOSPACE;
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("EEE, d MMM   /   h:mm a",Locale.ENGLISH);
    private final Canvas c;
    private final TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private ReportArt(Canvas canvas) { c=canvas; }

    static Bitmap render(DayReport data,int width,int height) {
        Bitmap result=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(result);
        float scale=Math.min(width/1080f,height/1690f);
        canvas.translate(width*.5f,height*.53f);
        canvas.scale(scale,scale);
        canvas.translate(-540,0);
        new ReportArt(canvas).paint(data,width/scale,height/scale);
        return result;
    }

    private void text(String value,float x,float y,float size,Typeface font,int color,float max) {
        p.setTypeface(font);
        p.setTextSize(size);
        p.setColor(color);
        p.setTextSize(Math.max(size*.68f,Math.min(size,size*max/Math.max(1,p.measureText(value)))));
        String label=TextUtils.ellipsize(value,p,max,TextUtils.TruncateAt.END).toString();
        c.drawText(label,x,y,p);
    }

    private void metric(float x,int value,String label,int color) {
        p.setColor(color);
        c.drawCircle(x+8,305,8,p);
        text(label,x+32,317,34,BODY,MUTED,240);
        text(value+"h",x,400,70,BOLD,WHITE,230);
    }

    private void paint(DayReport d,float w,float h) {
        c.drawColor(0xff050d0b);
        p.setShader(new RadialGradient(900,-480,1030,0xff0e3b2c,0x00062215, Shader.TileMode.CLAMP));
        c.drawRect(540-w/2,-h,540+w/2,h,p);
        p.setShader(null);
        p.setColor(0x303b996e);
        for(float x=0;x<1080;x+=36) for(float y=-h*.52f;y<-490;y+=36) c.drawCircle(x,y,2,p);
        // The mark echoes the pulse on Today. Keep it away from the lock-screen clock.
        float[] bars={24,54,90,62,28};
        p.setColor(MAIN);
        for(int i=0;i<bars.length;i++)
            c.drawRoundRect(110+17*i,-379-bars[i]/2,120+17*i,-379+bars[i]/2,5,5,p);
        text("GOALPULSE",213,-367,35,MONO,MAIN,227);
        p.setTextAlign(Paint.Align.RIGHT);
        text(d.at.format(STAMP).toUpperCase(Locale.ENGLISH),968,-367,33,MONO,MUTED,510);
        p.setTextAlign(Paint.Align.LEFT);
        text(d.goal,108,-226,92,BOLD,WHITE,860);
        String number=d.productive+"h";
        text(number,101,-24,182,BOLD,MAIN,425);
        text("productive",108,36,44,BODY,WHITE,425);
        p.setTextAlign(Paint.Align.RIGHT);
        text(d.hours.length==0?"—":d.percent+"%",965,-24,110,BOLD,WHITE,389);
        text("of "+d.hours.length+" hours",965,36,42,BODY,MUTED,390);
        p.setTextAlign(Paint.Align.LEFT);
        float step=867f/Math.max(d.hours.length,1);
        for(int i=0;i<d.hours.length;i++) {
            int type=d.hours[i];
            p.setColor(type==DayReport.UNLOGGED?UNKNOWN:type==FocusDay.PERSONAL?BLUE:
                    type==FocusDay.WASTED?CORAL:MAIN);
            float x=110+i*step;
            c.drawRoundRect(x,108,x+step-8,161,9,9,p);
        }
        if (d.hours.length==0) text("First check-in at 7 AM",110,160,38,BODY,MUTED,860);
        else {
            text("6 AM",110,214,32,MONO,MUTED,250);
            p.setTextAlign(Paint.Align.RIGHT);
            text(FocusDay.time(d.at.getHour()),968,214,32,MONO,MUTED,250);
            p.setTextAlign(Paint.Align.LEFT);
        }
        metric(110,d.personal,"Personal",BLUE);
        metric(413,d.wasted,"Wasted",CORAL);
        metric(716,d.unlogged,"Unlogged",UNKNOWN);
    }
}
