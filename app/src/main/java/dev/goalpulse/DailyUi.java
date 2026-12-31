package dev.goalpulse;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import static dev.goalpulse.Ui.*;

/** A dated day editor and a two-day evening review share the same journal entries. */
final class DailyUi {
    private final PulseActivity a;
    private final Store db;
    private static final DateTimeFormatter DAY=DateTimeFormatter.ofPattern("EEE, d MMM",Locale.ENGLISH);
    private AlertDialog dialog;
    private LocalDate editing;
    private boolean review;
    private long testUntil;
    private EditText goal, result;

    DailyUi(PulseActivity a) { this.a=a; db=a.db; }

    void settings() {
        LocalDateTime now=LocalDateTime.now();
        ReviewPrompt test=EveningAlert.currentTest(db,now);
        LinearLayout box=a.card(12), head=a.row();
        a.add(box,head,0);
        a.flex(head,a.text("Evening check-in",19,TEXT,true));
        a.put(head,a.label(test==null?"10 PM":"TEST ACTIVE",MINT),WRAP,WRAP,0,0);
        if (test!=null) {
            a.add(box,a.text("Try swiping the test away. It should stay or return quietly. Tap it and fill both fields to finish. Nothing is saved.",14,SUB,false),9);
            a.add(box,a.secondary("Stop test",()->{
                EveningAlert.stopTest(a,db,test.testUntil);
                a.render(true);
            }),12);
        } else {
            a.add(box,a.text("The reminder stays pending until you save today’s result and tomorrow’s goal.",14,SUB,false),9);
            if (!Reminders.allowed(a)) {
                a.add(box,a.secondary("Enable notifications",a::notificationSettings),12);
            } else if (db.quietHours().muted(now)) {
                a.add(box,a.text("You can test the reminder after quiet hours.",14,AMBER,false),10);
            } else {
                a.add(box,a.button("Test goal reminder",ACTIVE,MINT,()->{
                    if (EveningAlert.startTest(a,db)) {
                        a.watchClock();
                        a.render(true);
                        a.toast("Open your notifications and try swiping the test.");
                    } else a.toast("Check notification access and quiet hours.");
                }),12);
                a.add(box,a.text("The test lasts up to 5 minutes and leaves your journal unchanged.",13,SUB,false),8);
            }
        }
        if (Reminders.allowed(a) && EveningAlert.restoreBlocked(a)) {
            a.add(box,a.text("Android has blocked the quiet return after a swipe.",14,AMBER,false),10);
            a.add(box,a.link("Enable unfinished check-ins",()->a.openSettings(
                    new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE,a.getPackageName())
                            .putExtra(Settings.EXTRA_CHANNEL_ID,EveningAlert.QUIET))),4);
        }
    }

    void today(LocalDate day) {
        DailyEntry entry=db.daily(day);
        LocalDate pending=db.pendingReview(LocalDateTime.now());
        LinearLayout box=a.card(12);
        LinearLayout line=a.row();
        a.add(box,line,0);
        a.flex(line,a.label("TODAY’S GOAL",MINT));
        TextView change=a.link(entry.goal.isEmpty()?"Set goal":"Edit goal",()->edit(day,false,null));
        a.put(line,change,WRAP,WRAP,0,0);
        if (!entry.goal.isEmpty()) {
            TextView title=a.text(entry.goal,17,TEXT,true);
            title.setMaxLines(3);
            title.setEllipsize(TextUtils.TruncateAt.END);
            a.add(box,title,0);
        }
        a.divider(box,10);
        boolean done=entry.reviewedWith(db.daily(day.plusDays(1)));
        LocalDate target=pending==null?day:pending;
        String caption=pending!=null?"Finish "+pending.format(DAY)+" check-in"
                :done?"Edit evening check-in":"Evening check-in  ·  10 PM";
        a.add(box,a.link(caption+"   ›",()->edit(target,true,null)),4);
    }

    void history() {
        LocalDate today=LocalDate.now();
        LocalDate due=db.pendingReview(LocalDateTime.now());
        if (due!=null) a.add(a.body,a.primary("Finish "+due.format(DAY)+" check-in",()->edit(due,true,null)),14);
        if (!today.equals(due)) a.add(a.body,a.secondary("Evening check-in",()->edit(today,true,null)),12);
        List<DailyEntry> history=db.dailyHistory(a.pageSize+1);
        if (history.stream().noneMatch(e->e.date.equals(today))) row(db.daily(today));
        int i=0;
        for (DailyEntry e:history) {
            if (++i>a.pageSize) break;
            row(e);
        }
        if (history.size()>a.pageSize)
            a.add(a.body,a.link("Show earlier days",()->{a.pageSize+=40; a.render(true);}),12);
    }

    private void row(DailyEntry e) {
        LocalDate today=LocalDate.now();
        LinearLayout box=a.card(13), line=a.row();
        a.add(box,line,0);
        String label=e.date.equals(today)?"Today":e.date.equals(today.plusDays(1))?"Tomorrow":
                e.date.equals(today.minusDays(1))?"Yesterday":e.date.format(DAY);
        a.flex(line,a.text(label,19,TEXT,true));
        a.put(line,a.link("Edit",()->edit(e.date,false,null)),WRAP,WRAP,0,0);
        a.add(box,a.label("GOAL   /   "+e.date,MINT),4);
        a.add(box,a.text(e.goal.isEmpty()?"No goal recorded":e.goal,16,e.goal.isEmpty()?SUB:TEXT,false),6);
        if (!e.date.isAfter(today)) {
            a.add(box,a.label("COMPLETED",SUB),14);
            a.add(box,a.text(e.completed.isEmpty()?"No result recorded":e.completed,16,e.completed.isEmpty()?SUB:TEXT,false),6);
        }
    }

    void open(LocalDate date) {
        if (dialog!=null && dialog.isShowing()) return;
        edit(date,true,null);
    }

    void openTest(long until) {
        if (dialog!=null && dialog.isShowing()) return;
        ReviewPrompt test=EveningAlert.currentTest(db,LocalDateTime.now());
        if (test==null || test.testUntil!=until) {
            a.toast("That test has ended.");
            return;
        }
        edit(test.day,true,null,until);
    }

    void keep(Bundle state) {
        if (dialog==null || !dialog.isShowing()) return;
        state.putString("dailyDate",editing.toString());
        state.putBoolean("dailyReview",review);
        state.putLong(EveningAlert.TEST_UNTIL,testUntil);
        state.putString("dailyGoal",goal.getText().toString());
        state.putString("dailyResult",result.getText().toString());
    }

    void restore(Bundle state) {
        if (state.containsKey("dailyDate"))
            edit(LocalDate.parse(state.getString("dailyDate")),state.getBoolean("dailyReview"),state,
                    state.getLong(EveningAlert.TEST_UNTIL,0));
    }

    private void edit(LocalDate date,boolean evening,Bundle state) {
        edit(date,evening,state,0);
    }

    private void edit(LocalDate date,boolean evening,Bundle state,long until) {
        editing=date;
        review=evening;
        testUntil=until;
        boolean testing=until!=0;
        DailyEntry day=testing?new DailyEntry(date,"",""):db.daily(date);
        DailyEntry target=testing?new DailyEntry(date.plusDays(1),"",""):evening?db.daily(date.plusDays(1)):day;
        boolean future=date.isAfter(LocalDate.now());
        LinearLayout box=a.col();
        a.pad(box,21,16);
        a.add(box,a.label(testing?"TEST   /   PRACTICE ONLY":date.format(DAY).toUpperCase(Locale.ENGLISH),MINT),0);
        a.add(box,a.text(evening?"Evening check-in":"Daily goal",24,TEXT,true),7);
        if (testing) a.add(box,a.text("Try both fields. Your journal and wallpaper will stay unchanged.",14,SUB,false),8);
        if (evening && !day.goal.isEmpty()) {
            a.add(box,a.label("PLANNED",SUB),16);
            a.add(box,a.text(day.goal,16,TEXT,false),5);
        }
        goal=a.field(state==null?target.goal:state.getString("dailyGoal"),"What will you focus on?",DailyEntry.GOAL_LIMIT,2);
        result=a.field(state==null?day.completed:state.getString("dailyResult"),"What did you finish?",DailyEntry.RESULT_LIMIT,2);
        if (evening) completed(box,day.date);
        a.add(box,a.label("GOAL   /   "+target.date.format(DAY).toUpperCase(Locale.ENGLISH),MINT),17);
        a.add(box,goal,8);
        if (!evening && !future) completed(box,day.date);
        if (!testing && ReportWallpaper.enabled(db))
            a.add(box,a.text("These entries appear on your lock screen. Keep private details in hourly notes.",13,SUB,false),12);
        ScrollView scroller=new ScrollView(a);
        scroller.addView(box);
        dialog=new AlertDialog.Builder(a).setView(scroller).setNegativeButton("Cancel",null)
                .setPositiveButton(testing?"Finish test":evening?"Save check-in":"Save",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String plan=DailyEntry.clean(goal.getText().toString());
            String finished=DailyEntry.clean(result.getText().toString());
            if ((evening || !day.completed.isEmpty()) && finished.isEmpty()) {
                result.setError("Write what you completed"); result.requestFocus(); return;
            }
            if (plan.isEmpty() && (evening || !day.goal.isEmpty() || finished.isEmpty())) {
                goal.setError("Write a goal"); goal.requestFocus(); return;
            }
            if (testing) {
                EveningAlert.stopTest(a,db,until);
                dialog.dismiss();
                a.render(true);
                a.toast("Test complete. Your journal is unchanged.");
                return;
            }
            if (evening) db.saveReview(date,finished,plan);
            else db.saveDaily(new DailyEntry(date,plan,finished));
            dialog.dismiss();
            a.changed();
            ReportWallpaper.edited(a,date,evening?date.plusDays(1):date);
            a.toast(evening?"Evening check-in saved":"Daily journal saved");
        }));
        dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                |WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    private void completed(LinearLayout box,LocalDate date) {
        a.add(box,a.label("COMPLETED   /   "+date.format(DAY).toUpperCase(Locale.ENGLISH),MINT),17);
        a.add(box,result,8);
    }
}
