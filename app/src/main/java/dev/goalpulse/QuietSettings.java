package dev.goalpulse;

import android.app.TimePickerDialog;
import android.text.format.DateFormat;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalDateTime;
import static dev.goalpulse.Ui.*;

/** Editing the times while Off only saves the two clock values. */
final class QuietSettings {
    private static final String[] MODES={"Off","Once","Daily"};
    private final PulseActivity a;
    private final QuietHours hours;

    private QuietSettings(PulseActivity a) {
        this.a=a;
        hours=a.db.quietHours();
    }

    static void settings(PulseActivity a) {
        new QuietSettings(a).draw(LocalDateTime.now());
    }

    private void draw(LocalDateTime now) {
        int mode=hours.modeAt(now);
        LinearLayout card=a.card(12);
        LinearLayout head=a.row();
        a.add(card,head,0);
        a.flex(head,a.text("Quiet hours",19,TEXT,true));
        if (hours.muted(now))
            a.put(head,a.label("MUTED",MINT),WRAP,WRAP,0,0);
        LinearLayout modes=a.row();
        a.add(card,modes,13);
        for (int index=0;index<MODES.length;index++) {
            int choice=index;
            if (index>0) a.gap(modes,6);
            TextView button=a.button(MODES[choice],choice==mode?MINT:RAISED,choice==mode?INK:TEXT,()->{
                if (choice!=hours.modeAt(LocalDateTime.now())) save(choice,hours.from,hours.until);
            });
            button.setSelected(choice==mode);
            button.setContentDescription("Quiet hours, "+MODES[choice]);
            a.flex(modes,button);
        }
        LinearLayout labels=a.row(), times=a.row();
        a.add(card,labels,16);
        a.add(card,times,6);
        for (int i=0;i<2;i++) {
            boolean start=i==0;
            if (!start) { a.gap(labels,8); a.gap(times,8); }
            String name=start?"From":"Until";
            String time=Goal.time(start?hours.from:hours.until);
            a.flex(labels,a.label(start?"FROM":"UNTIL",SUB));
            TextView button=a.secondary(time,()->pick(start));
            button.setContentDescription(name+", "+time);
            a.flex(times,button);
        }
        String detail;
        if (mode==QuietHours.OFF) detail="Choose Once or Daily to mute notifications and floating reminders.";
        else if (hours.muted(now)) detail="Muted until "+Goal.time(hours.until)
                +(hours.nextChange(now).toLocalDate().equals(now.toLocalDate())?"":" tomorrow")
                +". You can still log hours.";
        else if (mode==QuietHours.ONCE) detail="Mutes once, starting "+
                (hours.onceDate.equals(now.toLocalDate())?"today":"tomorrow")+" at "+Goal.time(hours.from)+".";
        else detail=hours.from>hours.until?"Repeats daily. Reminders resume the following day."
                :"Repeats daily. You can still log hours while muted.";
        a.add(card,a.text(detail,14,SUB,false),11);
    }

    private void pick(boolean start) {
        int time=start?hours.from:hours.until;
        TimePickerDialog dialog=new TimePickerDialog(a,(view,h,m)->{
            int value=h*60+m;
            save(hours.modeAt(LocalDateTime.now()),start?value:hours.from,start?hours.until:value);
        },time/60,time%60,DateFormat.is24HourFormat(a));
        dialog.setTitle(start?"Mute from":"Resume at");
        dialog.show();
    }

    private void save(int mode,int from,int until) {
        if (from==until) {
            a.toast("Choose different start and end times.");
            return;
        }
        a.db.saveQuietHours(QuietHours.select(mode,from,until,LocalDateTime.now()));
        a.changed();
    }

    static void status(PulseActivity a,LocalDateTime now) {
        QuietHours hours=a.db.quietHours();
        if (hours.muted(now))
            a.add(a.body,a.button("Muted until "+Goal.time(hours.until)+"   ·   Quiet hours   ›",
                    ACTIVE,MINT,()->a.navigate(3)),10);
    }
}
