package dev.goalpulse;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Keep the lock clock, fingerprint area and bottom controls clear. Coordinates are design pixels. */
final class ReportArt {
    private static final int WHITE=0xfff1fff6, MAIN=0xff83ffa7, MUTED=0xffa9c6bb;
    private static final int BLUE=0xff90c7ff, CORAL=0xffff937e, UNKNOWN=0xff638078;
    private static final Typeface BOLD=Typeface.create("sans-serif-black",Typeface.NORMAL);
    private static final Typeface BODY=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private static final Typeface MONO=Typeface.MONOSPACE;
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("EEE, d MMM",Locale.ENGLISH);
    private final Canvas c;
    private final TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private ReportArt(Canvas canvas) { c=canvas; }

    static Bitmap render(DayReport data,int width,int height) {
        Bitmap result=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(result);
        float scale=Math.min(width/1080f,height/2150f);
        canvas.translate(width*.5f,height*.525f);
        canvas.scale(scale,scale);
        canvas.translate(-540,0);
        new ReportArt(canvas).paint(data,width/scale,height/scale);
        return result;
    }

    private void text(String value,float x,float y,float size,Typeface font,int color,float max) {
        p.setTypeface(font);
        p.setTextSize(size);
        p.setColor(color);
        p.setTextSize(Math.max(size*.72f,Math.min(size,size*max/Math.max(1,p.measureText(value)))));
        c.drawText(TextUtils.ellipsize(value,p,max,TextUtils.TruncateAt.END).toString(),x,y,p);
    }

    private void right(String value,float x,float y,float size,Typeface font,int color,float max) {
        p.setTextAlign(Paint.Align.RIGHT);
        text(value,x,y,size,font,color,max);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void paragraph(String raw,String placeholder,int x,int top,int width,int height,
                           int size,int min,int maxLines,Typeface font,int color) {
        String value=raw.isEmpty()?placeholder:raw.replaceAll("[\\s\\p{Z}]+"," ");
        p.setColor(raw.isEmpty()?MUTED:color);
        p.setTypeface(raw.isEmpty()?BODY:font);
        StaticLayout layout;
        int lines=maxLines;
        do {
            p.setTextSize(size);
            layout=StaticLayout.Builder.obtain(value,0,value.length(),p,width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                    .setEllipsize(TextUtils.TruncateAt.END).setMaxLines(lines).build();
            if (layout.getHeight()<=height && layout.getEllipsisCount(layout.getLineCount()-1)==0) break;
            if (size>min) size=Math.max(min,size-2);
            else if (layout.getHeight()>height && lines>1) lines--;
            else break;
        } while (true);
        c.save();
        c.translate(x,top);
        c.clipRect(-3,-4,width+3,height+3);
        layout.draw(c);
        c.restore();
    }

    private void metric(int x,int value,String label,int color) {
        p.setColor(color);
        c.drawCircle(x+6,6,7,p);
        text(value+"h "+label,x+25,17,32,BODY,MUTED,253);
    }

    private void stats(DayReport d,int y) {
        c.save();
        c.translate(0,y);
        text(d.productive+"h",103,-126,92,BOLD,MAIN,175);
        text("productive",109+p.measureText(d.productive+"h")+12,-128,41,BODY,WHITE,320);
        right(d.percent+"%",972,-126,76,BOLD,WHITE,300);
        float step=869f/d.hours.length;
        for(int i=0;i<d.hours.length;i++) {
            int type=d.hours[i];
            p.setColor(type==DayReport.UNLOGGED?UNKNOWN:type==FocusDay.PERSONAL?BLUE:
                    type==FocusDay.WASTED?CORAL:MAIN);
            float x=110+i*step;
            c.drawRoundRect(x,-86,x+step-8,-39,8,8,p);
        }
        metric(110,d.personal,"personal",BLUE);
        metric(408,d.wasted,"wasted",CORAL);
        metric(684,d.unlogged,"unlogged",UNKNOWN);
        c.restore();
    }

    private void paint(DayReport d,float w,float h) {
        c.drawColor(0xff050d0b);
        p.setShader(new RadialGradient(900,-510,1150,0xff0e3b2c,0x00062215,Shader.TileMode.CLAMP));
        c.drawRect(540-w/2,-h,540+w/2,h,p);
        p.setShader(null);
        p.setColor(0x353b996e);
        for(float x=0;x<1080;x+=36) for(float y=-h*.52f;y<-625;y+=36) c.drawCircle(x,y,2,p);
        if (!d.hourly) c.translate(0,100);
        float[] bars={17,35,62,41,22};
        p.setColor(MAIN);
        for(int i=0;i<bars.length;i++)
            c.drawRoundRect(110+14*i,-537-bars[i]/2,118+14*i,-537+bars[i]/2,4,4,p);
        text("GOALPULSE",197,-525,34,MONO,MAIN,210);
        right(d.goal,970,-525,40,BODY,WHITE,530);
        p.setColor(0xff28513e);
        c.drawRect(110,-477,970,-474,p);
        LocalDate day=d.at.toLocalDate();
        text(d.evening?"TODAY":"YESTERDAY",110,-409,36,MONO,MUTED,470);
        right(day.format(DATE).toUpperCase(Locale.ENGLISH),970,-409,32,MONO,MUTED,380);
        if (d.hourly) stats(d,-156);
        else c.translate(0,-241);

        // The two journal fields have separate text budgets. Long entries cannot displace the goal.
        text("PLANNED",110,-63,31,MONO,BLUE,400);
        paragraph(d.planned,"No plan recorded",109,-39,860,97,44,36,2,BODY,WHITE);
        text("COMPLETED",110,117,31,MONO,MAIN,400);
        paragraph(d.completed,"Awaiting your check-in",109,140,860,126,43,34,3,BODY,WHITE);
        p.setColor(0xff103121);
        c.drawRoundRect(77,316,1003,598,40,40,p);
        p.setColor(MAIN);
        c.drawRoundRect(111,361,121,393,5,5,p);
        text(d.evening?"TOMORROW’S GOAL":"TODAY’S GOAL",141,389,35,MONO,MAIN,465);
        right(day.plusDays(1).format(DATE).toUpperCase(Locale.ENGLISH),959,389,30,MONO,MUTED,337);
        paragraph(d.nextGoal,"Set a goal in GoalPulse",112,421,846,147,60,38,3,BOLD,WHITE);
    }
}
