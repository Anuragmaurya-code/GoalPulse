package dev.goalpulse;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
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

/** The same measured layout is used for the lock wallpaper and the in-app preview. */
final class ReportArt {
    private static final int WHITE=0xfff2fff7, MAIN=0xff83ffa7, MUTED=0xffb2ccc1;
    private static final int BLUE=0xff99ccff, CORAL=0xffff947d, UNKNOWN=0xff75918a;
    private static final int LEFT=104, RIGHT=976, WIDTH=RIGHT-LEFT;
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
        ReportLayout frame=new ReportLayout(width,height,data.hourly);
        canvas.translate(frame.left,frame.top);
        canvas.scale(frame.scale,frame.scale);
        new ReportArt(canvas).paint(data,frame);
        return result;
    }

    private void text(String value,float x,float y,int size,Typeface font,int color,int max) {
        p.setTypeface(font);
        p.setTextSize(size);
        p.setColor(color);
        c.drawText(TextUtils.ellipsize(value,p,max,TextUtils.TruncateAt.END).toString(),x,y,p);
    }

    private void right(String value,float y,int size,Typeface font,int color,int max) {
        p.setTextAlign(Paint.Align.RIGHT);
        text(value,RIGHT,y,size,font,color,max);
        p.setTextAlign(Paint.Align.LEFT);
    }

    // A StaticLayout retains its paint. Keep each paragraph independent so its measured
    // and drawn size always match, even when the next paragraph has a different weight.
    private static StaticLayout fit(String raw,String placeholder,int height,int size,int min,
                                    int maxLines,Typeface font,int color) {
        String value=raw.isEmpty()?placeholder:raw.replaceAll("[\\s\\p{Z}]+"," ");
        TextPaint ink=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        ink.setColor(raw.isEmpty()?MUTED:color);
        ink.setTypeface(raw.isEmpty()?BODY:font);
        if (raw.isEmpty()) size=Math.min(size,38);
        while (true) {
            ink.setTextSize(size);
            StaticLayout layout=StaticLayout.Builder.obtain(value,0,value.length(),ink,WIDTH)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                    .setEllipsize(TextUtils.TruncateAt.END).setMaxLines(maxLines).build();
            if (layout.getHeight()<=height && layout.getEllipsisCount(layout.getLineCount()-1)==0)
                return layout;
            if (size>min) size=Math.max(min,size-2);
            else if (layout.getHeight()>height && maxLines>1)
                maxLines=Math.min(layout.getLineCount()-1,maxLines-1);
            else return layout;
        }
    }

    private void paragraph(StaticLayout layout,int y) {
        c.save();
        c.translate(LEFT,y);
        layout.draw(c);
        c.restore();
    }

    private void metric(int x,int value,String label,int color) {
        p.setColor(color);
        c.drawCircle(x+6,111,6,p);
        text(value+"h "+label,x+23,121,30,BODY,MUTED,254);
    }

    private void stats(DayReport d,int top) {
        c.save();
        c.translate(0,top);
        text(d.productive+"h productive  ·  "+d.percent+"%",LEFT,48,35,BODY,MAIN,462);
        right(d.goal,48,33,BODY,MUTED,388);
        int gap=6;
        float step=(WIDTH+gap)/(float)d.hours.length;
        for(int i=0;i<d.hours.length;i++) {
            int type=d.hours[i];
            p.setColor(type==DayReport.UNLOGGED?UNKNOWN:type==FocusDay.PERSONAL?BLUE:
                    type==FocusDay.WASTED?CORAL:MAIN);
            float x=LEFT+i*step;
            c.drawRoundRect(x,65,x+step-gap,81,5,5,p);
        }
        metric(LEFT,d.personal,"personal",BLUE);
        metric(414,d.wasted,"wasted",CORAL);
        metric(723,d.unlogged,"unlogged",UNKNOWN);
        c.restore();
    }

    private void paint(DayReport d,ReportLayout frame) {
        c.drawColor(0xff040d0a);
        p.setShader(new RadialGradient(894,12,1240,0xff103d2d,0x00062215,Shader.TileMode.CLAMP));
        c.drawRect(-360,-1240,2140,1252,p);
        p.setShader(null);
        p.setColor(0x303b996e);
        for(int x=0;x<1080;x+=36) for(int y=-1224;y<-36;y+=36) c.drawCircle(x,y,2,p);

        // Guarantee space for both goals and at least one line of results.
        // A short goal lends the rest of its space to the other one.
        int goals=frame.textBudget-56;
        int share=goals/2;
        StaticLayout next=fit(d.nextGoal,"Set a goal in GoalPulse",share,58,36,5,BOLD,WHITE);
        StaticLayout plan=fit(d.planned,"No goal recorded",goals-next.getHeight(),48,35,5,BODY,WHITE);
        if (goals-plan.getHeight()>share && next.getLineCount()>1)
            next=fit(d.nextGoal,"Set a goal in GoalPulse",goals-plan.getHeight(),58,36,5,BOLD,WHITE);
        StaticLayout done=fit(d.completed,"Awaiting check-in",
                frame.textBudget-next.getHeight()-plan.getHeight(),42,33,3,BODY,0xffdcece6);
        ReportLayout.Rows row=frame.arrange(next.getHeight(),plan.getHeight(),done.getHeight());
        LocalDate day=d.at.toLocalDate();

        p.setShader(new LinearGradient(70,0,1010,row.cardBottom,0xff165035,0xff0b3026,Shader.TileMode.CLAMP));
        c.drawRoundRect(65,0,1015,row.cardBottom,38,38,p);
        p.setShader(null);
        int baseline=row.first-13;
        int[] bars={12,24,38,22,14};
        p.setColor(MAIN);
        for(int i=0;i<bars.length;i++) {
            int x=LEFT+10*i, y=baseline-11;
            c.drawRoundRect(x,y-bars[i]/2,x+6,y+bars[i]/2,3,3,p);
        }
        text(d.evening?"TOMORROW’S GOAL":"TODAY’S GOAL",LEFT+65,baseline,32,MONO,MAIN,500);
        right(day.plusDays(1).format(DATE).toUpperCase(Locale.ENGLISH),baseline,29,MONO,MUTED,330);
        paragraph(next,row.first);

        text(d.evening?"TODAY’S GOAL":"YESTERDAY’S GOAL",LEFT,row.plan-13,31,MONO,BLUE,500);
        right(day.format(DATE).toUpperCase(Locale.ENGLISH),row.plan-13,29,MONO,MUTED,330);
        paragraph(plan,row.plan);
        text("COMPLETED",LEFT,row.done-12,30,MONO,MAIN,420);
        paragraph(done,row.done);
        if (d.hourly) stats(d,row.stats);
    }
}
