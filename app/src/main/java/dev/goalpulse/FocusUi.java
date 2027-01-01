package dev.goalpulse;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import static dev.goalpulse.Ui.*;

/** Today's hourly timeline and the one editor used by reminder, current and catch-up actions. */
final class FocusUi {
    private final PulseActivity a;
    private final Store db;
    private static final DateTimeFormatter DAY=DateTimeFormatter.ofPattern("EEE, d MMM yyyy",Locale.ENGLISH);
    private static final int BLUE=0xff9bc8ff;
    boolean missedOnly;
    private AlertDialog editor;
    private EditText note;
    private LocalDate editDate;
    private int editHour;
    private ActivityPicker picker;

    FocusUi(PulseActivity activity) { a=activity; db=a.db; }
    private int color(int index) {
        return index==FocusDay.WASTED?AMBER:index==FocusDay.PERSONAL?BLUE:MINT;
    }

    void welcome() {
        a.heading("GOALPULSE   /   HOURLY", "Make each hour count");
        LinearLayout hero=a.card(24);
        a.add(hero,a.label("YOUR MAIN GOAL",MINT),0);
        EditText title=a.field("Job switch","One goal",60,1);
        a.add(hero,title,10);
        a.add(hero,a.text("Check in every hour from 7 AM to 11 PM. Pick an activity and add a note if you want.",16,TEXT,false),16);
        a.add(hero,a.text("GoalPulse reminds you every 5 minutes until you save or the hour changes. You can turn off repeats in Settings.",15,SUB,false),12);
        a.add(hero,a.text("Busy at 5 PM? Fill in that hour later today. The timeline resets at midnight.",15,SUB,false),12);
        a.add(a.body,a.primary("Start hourly check-ins",()->{
            String value=title.getText().toString().trim();
            if (value.isEmpty()) {title.setError("Name your goal");return;}
            db.prefs.edit().putString("focusTitle",value).putBoolean("started",true)
                    .putBoolean("focusMode",true).apply();
            a.navigate(0); Reminders.sync(a); a.requestIfNeeded();
        }),20);
        a.add(a.body,a.link("Use separate goals instead",()->{
            db.prefs.edit().putBoolean("focusMode",false).apply();
            a.navigate(0);
        }),6);
        a.add(a.body,a.text("Your logs stay on this phone. No account needed.",14,SUB,false),14);
    }

    private ImageView portrait(Companion companion,int mood) {
        ImageView v=new ImageView(a);
        v.setBackground(a.shape(companion.shadows[mood],0,13));
        v.setClipToOutline(true);
        v.setImageBitmap(WidgetCanvas.portrait(a,companion,mood));
        v.setContentDescription(companion.title+" · "+companion.names[mood]);
        return v;
    }

    void today() {
        LocalDateTime now=LocalDateTime.now();
        FocusDay day=db.focusDay(now);
        Companion guide=GoalWidget.style(db).companion();
        a.heading(day.date.format(DAY).toUpperCase(Locale.ENGLISH),day.goal,
                guide==Companion.VOLDEMORT?day.mood:0);
        QuietSettings.status(a,now);
        a.daily.today(day.date);
        LinearLayout hero=a.card(14);
        LinearLayout top=a.row();
        a.add(hero,top,0);
        LinearLayout detail=a.col();
        a.flex(top,detail);
        a.add(detail,a.label(day.due==0?"STARTS AT 7 AM":day.pending?"NOW   /   "+FocusDay.time(day.hour):
                day.hour<23?"NEXT   /   "+FocusDay.time(day.hour+1):"DAY IN REVIEW",MINT),0);
        String title=day.due==0?"Ready for today":day.pending?FocusDay.range(day.hour):
                day.missed==0?"All caught up":day.missed+" missed";
        a.add(detail,a.text(title,21,TEXT,true),7);
        a.add(detail,a.text(guide.today(day),15,SUB,false),5);
        if (guide!=Companion.VOLDEMORT) {
            a.gap(top,8);
            a.put(top,portrait(guide,day.mood),a.dp(80),a.dp(80),0,0);
        }
        if (day.due>0) {
            int target=day.latestOpen();
            String action=day.pending?"Log "+FocusDay.time(day.hour):target>=0?"Catch up  ·  "+FocusDay.time(target):"Edit "+FocusDay.time(day.hour);
            a.add(hero,a.primary(action,()->edit(day.date,target>=0?target:day.hour)),12);
        } else {
            a.add(hero,a.text("The 7 AM check-in covers 6–7 AM.",14,SUB,false),10);
        }
        if (!Reminders.allowed(a))
            a.add(a.body,a.button("Enable hourly notifications",0xff392b22,AMBER,a::notificationSettings),10);
        else if (!Reminders.exact(a))
            a.add(a.body,a.button("Timing is approximate  ·  Set up",0xff392b22,AMBER,a::exactSettings),10);

        LinearLayout summary=a.row();
        a.add(a.body,summary,22);
        a.flex(summary,a.label("TODAY",SUB));
        a.put(summary,a.label(day.logged+" / "+day.due+" LOGGED",MINT),WRAP,WRAP,0,0);
        LinearLayout strip=a.row();
        a.add(a.body,strip,10);
        for(int i=FocusDay.FIRST;i<=FocusDay.LAST;i++) {
            if(i>FocusDay.FIRST) a.gap(strip,3);
            FocusDay.Log e=day.entries[i];
            View v=new View(a);
            v.setBackground(a.shape(e!=null?color(e.activity):i<day.hour?PINK:i==day.hour?TEXT:EDGE,0,2));
            a.put(strip,v,0,a.dp(8),0,1);
        }
        LinearLayout totals=a.row();
        totals.setBaselineAligned(false);
        a.add(a.body,totals,14);
        stat(totals,"Productive",day.productive,MINT);
        stat(totals,"Personal",day.personal,BLUE);
        stat(totals,"Wasted",day.wasted,AMBER);
        stat(totals,"Missed",day.missed,PINK);
        if (day.hour==23 && !day.top.isEmpty()) {
            a.add(a.body,a.text("Most logged  ·  "+day.top,14,TEXT,true),12);
        }
        if(day.missed==0) missedOnly=false;
        LinearLayout timeline=a.row();
        a.add(a.body,timeline,18);
        a.flex(timeline,a.text(missedOnly?"Missed today":"Timeline",21,TEXT,true));
        if(day.missed>0) {
            a.put(timeline,a.link(missedOnly?"Show all":"Missed ("+day.missed+")",()->{
                missedOnly=!missedOnly;
                a.render(true);
            }),WRAP,WRAP,0,0);
        }
        a.add(a.body,a.text("Tap an hour to log or edit it until midnight.",13,SUB,false),0);
        for (int h=day.hour;h>=FocusDay.FIRST;h--) {
            FocusDay.Log e=day.entries[h];
            if (missedOnly && (e!=null || h==day.hour)) continue;
            final int hour=h;
            LinearLayout row=a.row();
            a.pad(row,11,11);
            a.tap(row,PANEL,10,()->edit(day.date,hour));
            row.setMinimumHeight(a.dp(52));
            TextView at=a.text(FocusDay.time(h),14,TEXT,true);
            at.setTypeface(Typeface.MONOSPACE);
            a.put(row,at,a.dp(66),WRAP,0,0);
            String status=e!=null?e.name:h==day.hour?"Check in":"Missed";
            int ink=e!=null?color(e.activity):h==day.hour?MINT:PINK;
            LinearLayout item=a.col();
            a.flex(row,item);
            a.add(item,a.text(status,15,ink,true),0);
            if(e!=null && !e.note.isEmpty()) {
                TextView noteView=a.text(e.note,13,SUB,false);
                noteView.setMaxLines(2);
                noteView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                a.add(item,noteView,3);
            }
            row.setContentDescription(FocusDay.time(h)+", "+status);
            a.put(row,a.text(e==null?"+":"›",21,ink,false),WRAP,WRAP,0,0);
            a.add(a.body,row,7);
        }
        if(day.hour<23 && !missedOnly) {
            a.add(a.body,a.label("UPCOMING",SUB),20);
            for(int h=Math.max(FocusDay.FIRST,day.hour+1);h<=23;h++)
                a.add(a.body,a.text(FocusDay.time(h)+"     ·     "+FocusDay.range(h),14,SUB,false),12);
        }
    }

    private void stat(LinearLayout box,String title,int value,int color) {
        LinearLayout col=a.col();
        a.flex(box,col);
        a.add(col,a.text(""+value,24,color,true),0);
        a.add(col,a.text(title,13,SUB,false),1);
    }

    void keep(Bundle state) {
        state.putBoolean("missedOnly",missedOnly);
        if(editor==null || !editor.isShowing()) return;
        state.putString("editDay",editDate.toString());
        state.putInt("editHour",editHour);
        state.putString("editNote",note.getText().toString());
        state.putString("search",picker.query());
        if (picker.selected!=null) {
            state.putInt("activity",picker.selected.activity);
            state.putString("choice",picker.selected.name);
        }
    }
    void restore(Bundle state) {
        missedOnly=state.getBoolean("missedOnly");
        if(state.containsKey("editDay"))
            a.root.post(()->{
                edit(LocalDate.parse(state.getString("editDay")),state.getInt("editHour"));
                if(editor!=null && editor.isShowing()) {
                    note.setText(state.getString("editNote"));
                    picker.restore(state.containsKey("choice")?
                            new FocusDay.Choice(state.getString("choice"),state.getInt("activity")):null,
                            state.getString("search",""));
                }
            });
    }

    private void updateSave() {
        if (editor!=null && editor.isShowing() && editor.getButton(AlertDialog.BUTTON_POSITIVE)!=null)
            editor.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(picker.selected!=null);
    }

    void edit(LocalDate day,int hour) {
        LocalDateTime now=LocalDateTime.now();
        if (!db.focus() || !FocusDay.available(day,hour,now)) {
            a.toast("You can only log elapsed hours from today.");
            return;
        }
        if (editor!=null && editor.isShowing()) {
            a.toast("Finish the open check-in first.");
            return;
        }
        editDate=day;
        editHour=hour;
        FocusDay.Log previous=db.focusDay(now).entries[hour];
        String goal=previous==null?db.primary():previous.goal;
        LinearLayout box=a.col();
        a.pad(box,20,12);
        a.add(box,a.label(day.format(DAY).toUpperCase(Locale.ENGLISH),MINT),2);
        a.add(box,a.text(FocusDay.range(hour),25,TEXT,true),6);
        String plan=db.daily(day).tasks.active();
        if (!plan.isEmpty()) {
            TextView daily=a.text(plan,14,SUB,false);
            daily.setMaxLines(2);
            daily.setEllipsize(android.text.TextUtils.TruncateAt.END);
            a.add(box,daily,6);
        }
        picker=new ActivityPicker(a,box,this::updateSave);
        note=a.field(previous==null?"":previous.note,"Optional note",2000,2);
        note.setMaxLines(3);
        a.add(box,note,12);
        if (previous!=null) a.add(box,a.button("Remove check-in",0,PINK,()->
                new AlertDialog.Builder(a).setTitle("Reopen "+FocusDay.time(hour)+"?")
                        .setMessage("This will remove the activity and note.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{
                            db.removeHour(previous);
                            ReportWallpaper.hourChanged(a,day);
                            editor.dismiss();
                            a.changed();
                        }).show()),8);
        editor=new AlertDialog.Builder(a).setView(box).setNegativeButton("Cancel",null)
                .setPositiveButton("Save "+FocusDay.time(hour),null).create();
        editor.setOnShowListener(ignored->{
            if (previous!=null) picker.restore(new FocusDay.Choice(previous.name,previous.activity),"");
            updateSave();
            editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                if(picker.selected==null) return;
                if (!db.saveHour(new FocusDay.Log(day,hour,picker.selected,goal,note.getText().toString().trim()))) {
                    a.toast("That day has ended. Today’s log is still open.");
                }
                ReportWallpaper.hourChanged(a,day);
                if (previous==null) MissedFloat.saved(db,day,hour);
                editor.dismiss();
                a.changed();
            });
        });
        editor.show();
        editor.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    void history() {
        List<FocusDay.Log> list=db.history(a.pageSize+1);
        if (list.isEmpty()) {
            a.add(a.body,a.text("Saved hours will appear here. You can edit today’s entries until midnight.",15,SUB,false),12);
            return;
        }
        LocalDate current=null;
        int n=0;
        for (FocusDay.Log log:list) {
            if(++n>a.pageSize) break;
            if (!log.day.equals(current)) {
                current=log.day;
                a.add(a.body,a.label(current.format(DAY).toUpperCase(Locale.ENGLISH),MINT),19);
            }
            LinearLayout card=a.card(8);
            a.add(card,a.label(FocusDay.time(log.hour)+"    /    "+log.goal,SUB),0);
            a.add(card,a.text(log.name,17,color(log.activity),true),7);
            if (!log.note.isEmpty()) {
                TextView text=a.text(log.note,15,TEXT,false);
                text.setTextIsSelectable(true);
                a.add(card,text,6);
            }
            if(db.focus() && log.day.equals(LocalDate.now()))
                a.add(card,a.link("Edit "+FocusDay.time(log.hour),()->edit(log.day,log.hour)),4);
        }
        if(list.size()>a.pageSize) a.add(a.body,a.secondary("Older check-ins",()->{
            a.pageSize+=40; a.render(true);
        }),10);
    }

    void settings() {
        LinearLayout card=a.card(12);
        boolean focus=db.focus();
        a.add(card,a.label(focus?"HOURLY FOCUS   /   7 AM – 11 PM":"SEPARATE GOALS",MINT),0);
        if (focus) {
            a.add(card,a.text(db.primary(),21,TEXT,true),9);
            a.add(card,a.link("Change main goal",this::rename),3);
            CheckBox repeat=a.check("Repeat every 5 minutes",db.prefs.getBoolean(FocusAlerts.REPEAT,true));
            repeat.setOnCheckedChangeListener((v,state)->{
                db.prefs.edit().putBoolean(FocusAlerts.REPEAT,state).apply();
                Reminders.sync(a);
            });
            a.add(card,repeat,6);
            a.add(card,a.text("The current reminder stays in your notification panel. Save the hour to stop repeats. They end when the next hour begins.",14,SUB,false),4);
        }
        CheckBox progress=a.check("Ongoing progress notification",db.prefs.getBoolean("board",true));
        progress.setOnCheckedChangeListener((v,state)->{
            db.prefs.edit().putBoolean("board",state).apply(); Reminders.sync(a);
        });
        a.add(card,progress,2);
        a.add(card,a.text("Show the next task with Complete and Next task. Without a plan, show hourly progress until 11 PM.",14,SUB,false),4);
        a.add(card,a.text(focus?"Your separate goals are saved with their alerts paused.":"Your hourly timeline is paused. All saved entries stay in Journal.",14,SUB,false),10);
        a.add(card,a.secondary(focus?"Use separate goals":"Use hourly focus",()->{
            new AlertDialog.Builder(a).setTitle(focus?"Switch to separate goals?":"Switch to hourly focus?")
                .setMessage(focus?"Your saved goal schedules will resume. Hourly focus will pause.":"Hourly check-ins run from 7 AM to 11 PM. Separate goal alerts will pause.")
                .setNegativeButton("Cancel",null).setPositiveButton("Switch",(d,w)->{
                    db.prefs.edit().putBoolean("focusMode",!focus).apply();
                    missedOnly=false;
                    Reminders.sync(a);
                    a.navigate(0);
                    a.requestIfNeeded();
                }).show();
        }),10);
    }

    private void rename() {
        LinearLayout box=a.col();
        a.pad(box,22,10);
        EditText name=a.field(db.primary(),"Your goal",60,1);
        a.add(box,name,6);
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle("Main goal").setView(box)
                .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String title=name.getText().toString().trim();
            if (title.isEmpty()) { name.setError("Name your goal"); return; }
            db.prefs.edit().putString("focusTitle",title).apply();
            dialog.dismiss();
            a.changed();
        }));
        dialog.show();
    }

    void gallery() {
        LinearLayout box=a.col();
        a.pad(box,22,17);
        LinearLayout controls=a.row();
        Companion companion=GoalWidget.style(db).companion();
        int count=companion.names.length;
        ImageView picture=portrait(companion,0);
        picture.setAdjustViewBounds(true);
        TextView counter=a.label("",SUB);
        TextView title=a.text("",22,TEXT,true);
        TextView line=a.text("",16,MINT,false);
        a.add(box,counter,0);
        a.put(box,picture,MATCH,a.dp(210),12,0);
        a.add(box,title,12);
        a.add(box,line,3);
        TextView prompt=a.text("",15,SUB,false);
        if (companion==Companion.VOLDEMORT) a.add(box,prompt,8);
        a.add(box,controls,14);
        int[] selected={0};
        Runnable render=()->{
            int i=selected[0];
            counter.setText(companion.title.toUpperCase(Locale.ENGLISH)+"   /   "+(i+1)+" OF "+count);
            prompt.setText("“"+companion.alerts[i]+"”");
            title.setText(companion.names[i]);
            line.setText(companion.lines[i]);
            picture.setImageBitmap(WidgetCanvas.portrait(a,companion,i));
            picture.setBackground(a.shape(companion.shadows[i],0,13));
            picture.setContentDescription(companion.names[i]);
        };
        a.flex(controls,a.secondary("Previous",()->{selected[0]=(selected[0]+count-1)%count;render.run();}));
        a.gap(controls,8);
        a.flex(controls,a.primary("Next",()->{selected[0]=(selected[0]+1)%count;render.run();}));
        render.run();
        ScrollView scroller=new ScrollView(a);
        scroller.addView(box);
        new AlertDialog.Builder(a).setView(scroller).setPositiveButton("Close",null).show();
    }
}
