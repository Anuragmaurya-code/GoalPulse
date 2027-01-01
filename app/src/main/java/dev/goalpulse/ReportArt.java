package dev.goalpulse;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.content.Context;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import java.util.List;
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

    static Bitmap render(Context ctx,DayReport data,int width,int height) {
        Bitmap result=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(result);
        ReportLayout frame=new ReportLayout(width,height,data.hourly);
        DarkLord.wallpaper(ctx,canvas,width,height,data.today.tasks);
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
        Checklist tasks=d.today.tasks;
        int accent=tasks.complete()?GOLD:DarkLord.JADE;
        header(d.today,accent);
        if (tasks.size()==0) {
            p.setColor(0x55215440);
            c.drawRoundRect(68,178,1012,frame.history-50,30,30,p);
            check(132,288,52,false,MAIN);
            text("Plan your first task",194,303,49,BOLD,WHITE,770);
            text("Open Today in GoalPulse to add tasks.",LEFT,382,36,BODY,MUTED,WIDTH);
        } else {
            int row=frame.rowHeight(tasks.size()), y=ReportLayout.FIRST;
            for (int index:tasks.visible(ReportLayout.LIMIT)) {
                task(tasks,index,y,row,accent);
                y+=row;
            }
            if (tasks.size()>ReportLayout.LIMIT)
                text("+"+(tasks.size()-ReportLayout.LIMIT)+" more in GoalPulse",LEFT,y+31,30,BODY,MUTED,WIDTH);
        }
        history(d.yesterday,frame.history);
        if (d.hourly) stats(d,frame.stats);
    }

    private static final int GOLD=0xffffd17d;

    private void header(DailyEntry today,int accent) {
        Checklist list=today.tasks;
        String stamp=today.date.format(DATE).toUpperCase(Locale.ENGLISH);
        if (list.size()>0) stamp+="   /   "+list.done+" OF "+list.size()+" DONE";
        text(stamp,LEFT,43,29,MONO,DarkLord.GOLD,697);
        text(list.complete()?"Mission complete":"Today’s goals",LEFT-3,113,64,DarkLord.DISPLAY,
                list.complete()?GOLD:DarkLord.IVORY,724);
        if (list.size()==0) return;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(9);
        p.setColor(0x44458d79);
        c.drawCircle(916,70,58,p);
        p.setColor(accent);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(858,12,974,128,-90,360f*list.done/list.size(),false,p);
        p.setStyle(Paint.Style.FILL);
        DarkLord.star(c,p,916,12,12,DarkLord.GOLD);
        p.setTextAlign(Paint.Align.CENTER);
        text(list.percent()+"%",916,82,34,BOLD,accent,105);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void check(float x,float y,float size,boolean done,int ink) {
        float r=size/2;
        p.setColor(ink);
        p.setStyle(done?Paint.Style.FILL:Paint.Style.STROKE);
        p.setStrokeWidth(3.8f);
        c.drawRoundRect(x-r,y-r,x+r,y+r,r*.37f,r*.37f,p);
        if (done) {
            p.setColor(0xff0e2920);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(size*.105f);
            c.drawLine(x-r*.46f,y,x-r*.1f,y+r*.36f,p);
            c.drawLine(x-r*.1f,y+r*.36f,x+r*.5f,y-r*.34f,p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    // Measure each title independently. Keep one large line for short tasks and
    // use the extra height for wrapping when the list is short.
    private void task(Checklist tasks,int i,int top,int h,int accent) {
        boolean next=tasks.current==i, done=tasks.checked(i);
        float mid=top+h/2f;
        if (next) {
            p.setShader(new LinearGradient(64,top,1016,top+h,0xff10543f,0xff0d2826,Shader.TileMode.CLAMP));
            c.drawRoundRect(66,top+3,1014,top+h-3,24,24,p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            p.setColor(0x9988daba);
            c.drawRoundRect(67,top+4,1013,top+h-4,23,23,p);
            p.setStyle(Paint.Style.FILL);
            DarkLord.star(c,p,67,mid,Math.min(18,h*.2f),DarkLord.GOLD);
        } else if (i!=tasks.size()-1 && i+1!=tasks.current) {
            p.setColor(0x273f996d);
            c.drawRect(LEFT,top+h-1,RIGHT,top+h+1,p);
        }
        int size=Math.min(next?62:53,Math.round(h*.62f));
        String label=tasks.items.get(i);
        TextPaint ink=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        ink.setTypeface(next?BOLD:BODY);
        ink.setColor(done?0xff9bb8ac:next?0xffedfff7:WHITE);
        ink.setStrikeThruText(done);
        int room=h-14;
        StaticLayout line;
        int maxLines=Math.min(4,Math.max(1,room/46));
        do {
            ink.setTextSize(size);
            line=StaticLayout.Builder.obtain(label,0,label.length(),ink,786)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                    .setEllipsize(TextUtils.TruncateAt.END).setMaxLines(maxLines).build();
            if (line.getHeight()<=room && line.getEllipsisCount(line.getLineCount()-1)==0) break;
            if (size>36) size=Math.max(36,size-2);
            else if (line.getHeight()>room && maxLines>1) maxLines--;
            else break;
        } while(true);
        // A single short task gets a separate next-up caption.
        boolean caption=next && h>=160 && line.getHeight()+60<=room;
        if (caption) text("UP NEXT",190,mid-line.getHeight()/2f-9,27,MONO,MAIN,720);
        float center=mid+(caption?20:0);
        check(130,center,Math.min(52,h*.61f),done,done||next?accent:0xff85ad9f);
        c.save();
        c.clipRect(186,top+4,RIGHT,top+h-4);
        c.translate(190,center-line.getHeight()/2f);
        line.draw(c);
        c.restore();
    }

    private void history(DailyEntry yesterday,int y) {
        Checklist list=yesterday.tasks;
        p.setColor(0xe60c211e);
        c.drawRoundRect(66,y,1014,y+252,28,28,p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setColor(0x554e8975);
        c.drawRoundRect(66,y,1014,y+252,28,28,p);
        p.setStyle(Paint.Style.FILL);
        text("Yesterday",LEFT,y+52,42,DarkLord.DISPLAY,DarkLord.IVORY,470);
        String stamp=yesterday.date.format(DATE).toUpperCase(Locale.ENGLISH);
        right((list.size()==0?"":list.count()+"   /   ")+stamp,y+48,27,MONO,MUTED,424);
        if (list.size()==0) {
            String note=yesterday.completed.replaceAll("\\s+"," ");
            if (note.isEmpty() || note.equalsIgnoreCase("null")) note="No tasks planned";
            text(note,LEFT,y+154,37,BODY,MUTED,WIDTH);
            return;
        }
        p.setColor(0x44547a67);
        c.drawRect(539,y+85,541,y+224,p);
        column(list.matching(true),LEFT,y,DarkLord.JADE,true);
        column(list.matching(false),571,y,CORAL,false);
    }

    private void column(List<String> tasks,int x,int y,int ink,boolean done) {
        text(done?"COMPLETED":"UNFINISHED",x,y+101,27,MONO,ink,395);
        if (tasks.isEmpty()) text(done?"None":"All done",x,y+156,34,BODY,MUTED,398);
        for (int i=0;i<Math.min(3,tasks.size());i++) {
            float baseline=y+146+41*i;
            if (i==2 && tasks.size()>3) {
                text("+"+(tasks.size()-2)+" more",x,baseline,31,BODY,MUTED,394);
                break;
            }
            p.setColor(ink);
            p.setStrokeWidth(4);
            p.setStrokeCap(Paint.Cap.ROUND);
            if (done) {
                c.drawLine(x,baseline-12,x+8,baseline-4,p);
                c.drawLine(x+8,baseline-4,x+24,baseline-23,p);
            } else c.drawLine(x,baseline-12,x+21,baseline-12,p);
            text(tasks.get(i),x+40,baseline,34,BODY,0xffd4e5df,360);
        }
    }
}
