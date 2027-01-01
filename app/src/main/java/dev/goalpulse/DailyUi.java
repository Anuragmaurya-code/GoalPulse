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
    private String basePlan;

    boolean refreshDraft() {
        if (dialog==null || !dialog.isShowing() || testUntil!=0) return true;
        String latest=db.daily(review?editing.plusDays(1):editing).goal;
        if (basePlan.equals(latest)) return true;
        String draft=goal.getText().toString();
        String merged=Inbox.mergeDraft(basePlan,draft,latest);
        if (merged.length()>DailyEntry.GOAL_LIMIT) {
            goal.setError("Shorten the draft to fit the new Inbox tasks.");
            return false;
        }
        basePlan=latest;
        if (!merged.equals(draft)) {
            int at=goal.getSelectionStart();
            goal.setText(merged);
            goal.setSelection(Math.min(merged.length(),Math.max(0,at)));
        }
        return true;
    }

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

    private int flash=-1;

    void today(LocalDate day) {
        DailyEntry entry=db.daily(day);
        Checklist tasks=entry.tasks;
        LocalDate pending=db.pendingReview(LocalDateTime.now());
        LinearLayout box=a.card(12), line=a.row();
        a.add(box,line,0);
        int accent=tasks.complete()?0xffffd17d:MINT;
        a.flex(line,a.label(tasks.complete()?"MISSION COMPLETE":"TODAY’S TASKS",DarkLord.GOLD));
        a.put(line,a.link(tasks.size()==0?"Add tasks":"Edit tasks",()->edit(day,false,null)),WRAP,WRAP,0,0);
        if (tasks.size()==0) {
            a.add(box,a.text("Add one task per line. Check them off as you go.",15,SUB,false),2);
        } else {
            LinearLayout count=a.row();
            a.add(box,count,0);
            a.flex(count,a.text(tasks.done+" of "+tasks.size()+" done",24,DarkLord.IVORY,true));
            a.put(count,a.text(tasks.percent()+"%",19,accent,true),WRAP,WRAP,0,0);
            android.widget.ProgressBar bar=new android.widget.ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
            bar.setMax(tasks.size());
            bar.setProgress(tasks.done);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
            a.put(box,bar,MATCH,a.dp(10),7,0);
            java.util.Map<Integer,Inbox.Match> matches=TickSync.writes(db) && !TickSync.busy()
                    ? TickDb.matches(db,day) : java.util.Collections.emptyMap();
            for (int i=0;i<tasks.size();i++) {
                task(box,entry,i,true);
                Inbox.Match match=matches.get(i);
                if (match!=null) TickUi.offer(a,box,entry,match);
            }
        }
        if (TickSync.enabled(db))
            a.add(box,a.link(TickSync.busy()?"Syncing Inbox…":"Sync today from TickTick",()->TickSync.manual(a,day,null)),3);
        a.divider(box,10);
        boolean done=entry.reviewedWith(db.daily(day.plusDays(1)));
        LocalDate target=pending==null?day:pending;
        String caption=pending!=null?"Finish "+pending.format(DAY)+" check-in"
                :done?"Edit evening check-in":"Evening check-in  ·  10 PM";
        a.add(box,a.link(caption+"   ›",()->edit(target,true,null)),4);
    }

    private void task(LinearLayout box,DailyEntry entry,int index,boolean live) {
        Checklist list=entry.tasks;
        boolean checked=list.checked(index), selected=index==list.current && live;
        android.widget.CheckBox tick=a.check(list.items.get(index),checked);
        tick.setTextColor(checked?SUB:selected?MINT:TEXT);
        tick.setTypeface(android.graphics.Typeface.DEFAULT,selected?1:0);
        tick.setPadding(a.dp(6),a.dp(6),a.dp(8),a.dp(6));
        if (selected) tick.setBackground(a.shape(ACTIVE,0xff397d64,10));
        if (checked) tick.setPaintFlags(tick.getPaintFlags()|android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        tick.setOnClickListener(v->{
            if (entry.date.isAfter(LocalDate.now()) || (live && !entry.date.equals(LocalDate.now()))) {
                a.toast("The date changed. Check the task in your journal.");
            } else if (db.updateTasks(entry,list.toggle(index))) {
                if (live) flash=index;
                ReportWallpaper.check(a,null);
            } else a.toast("Your checklist changed. Try again.");
            a.changed();
            flash=-1;
        });
        a.add(box,tick,4);
        if (live && flash==index) {
            tick.setAlpha(.4f);
            tick.setTranslationX(a.dp(5));
            tick.animate().alpha(1).translationX(0).setDuration(230).start();
        }
    }

    private void comparison(LocalDate today) {
        LinearLayout box=a.card(12), columns=a.row();
        columns.setBaselineAligned(false);
        columns.setGravity(android.view.Gravity.TOP);
        a.add(box,columns,0);
        for (int i=0;i<2;i++) {
            Checklist list=db.daily(today.minusDays(1-i)).tasks;
            if (i==1) a.gap(columns,14);
            LinearLayout col=a.col();
            a.flex(columns,col);
            a.add(col,a.label(i==0?"YESTERDAY":"TODAY",i==0?SUB:MINT),0);
            a.add(col,a.text(list.size()==0?"No tasks":list.count()+" done",18,TEXT,true),8);
            for (int j:list.visible(6)) {
                boolean checked=list.checked(j);
                TextView t=a.text((checked?"✓  ":"○  ")+list.items.get(j),14,checked?MINT:SUB,false);
                t.setMaxLines(2);
                t.setEllipsize(TextUtils.TruncateAt.END);
                a.add(col,t,9);
            }
            if (list.size()>6) a.add(col,a.text("+"+(list.size()-6)+" more",13,SUB,false),8);
        }
    }

    void history() {
        LocalDate today=LocalDate.now();
        LocalDate due=db.pendingReview(LocalDateTime.now());
        comparison(today);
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
        if (e.tasks.size()==0) a.add(box,a.text("No tasks planned",15,SUB,false),5);
        else if (e.date.isAfter(today)) a.add(box,a.text(e.goal,16,TEXT,false),6);
        else {
            a.add(box,a.label(e.tasks.count()+" DONE   /   "+e.date,MINT),4);
            for (int i=0;i<e.tasks.size();i++) task(box,e,i,false);
        }
        if (!e.completed.isEmpty() && !e.completed.equalsIgnoreCase("null")) {
            a.add(box,a.label("REVIEW",SUB),12);
            a.add(box,a.text(e.completed,16,TEXT,false),6);
        }
    }

    private void carry(LocalDate from) {
        String draft=goal.getText().toString();
        String merged=db.daily(from).tasks.carryInto(draft);
        if (merged.length()>DailyEntry.GOAL_LIMIT) {
            a.toast("Shorten the list before adding more tasks.");
        } else if (merged.equals(draft.trim())) {
            a.toast("All unfinished tasks are already on your list.");
        } else {
            goal.setText(merged);
            goal.setSelection(merged.length());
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
        state.putString("dailyBase",basePlan);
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
        basePlan=state==null?target.goal:state.getString("dailyBase",target.goal);
        boolean future=date.isAfter(LocalDate.now());
        LinearLayout box=a.col();
        a.pad(box,21,16);
        a.add(box,a.label(testing?"TEST   /   PRACTICE ONLY":date.format(DAY).toUpperCase(Locale.ENGLISH),MINT),0);
        a.add(box,a.text(evening?"Evening check-in":"Daily tasks",24,TEXT,true),7);
        if (testing) a.add(box,a.text("Try both fields. Your journal and wallpaper will stay unchanged.",14,SUB,false),8);
        if (evening && !day.goal.isEmpty()) {
            a.add(box,a.label(day.tasks.count()+" DONE",MINT),16);
            for (int i=0;i<day.tasks.size();i++) {
                boolean done=day.tasks.checked(i);
                a.add(box,a.text((done?"✓  ":"○  ")+day.tasks.items.get(i),15,done?MINT:SUB,false),6);
            }
        }
        goal=a.field(state==null?target.goal:state.getString("dailyGoal"),"One task per line",DailyEntry.GOAL_LIMIT,evening?3:4);
        result=a.field(state==null?day.completed:state.getString("dailyResult"),"What did you finish?",DailyEntry.RESULT_LIMIT,2);
        if (evening) {
            completed(box,day.date);
            if (day.tasks.done>0) a.add(box,a.link("Use checked tasks",()->{
                String notes=String.join("\n",db.daily(date).tasks.matching(true));
                if (!DailyEntry.clean(result.getText().toString()).isEmpty()) {
                    a.toast("Your result already has text.");
                } else if (notes.length()>DailyEntry.RESULT_LIMIT) {
                    a.toast("Write a short summary of your completed tasks.");
                } else {
                    result.setText(notes);
                    result.setSelection(notes.length());
                }
            }),2);
        }
        a.add(box,a.label("TASKS   /   "+target.date.format(DAY).toUpperCase(Locale.ENGLISH),MINT),17);
        a.add(box,a.text("One task per line. Press Enter to start another.",14,SUB,false),6);
        a.add(box,goal,8);
        if (!testing) TickUi.importButton(a,box,target.date);
        LocalDate from=target.date.minusDays(1);
        if (!testing && !from.isAfter(LocalDate.now())) {
            Checklist source=db.daily(from).tasks;
            if (source.size()>source.done)
                a.add(box,a.link("Carry unfinished tasks from "+from.format(DAY),()->carry(from)),4);
        }
        if (!evening && !future) completed(box,day.date);
        if (!testing && ReportWallpaper.enabled(db))
            a.add(box,a.text("Task titles are visible on your lock screen. Keep private details in hourly notes.",13,SUB,false),12);
        ScrollView scroller=new ScrollView(a);
        scroller.addView(box);
        dialog=new AlertDialog.Builder(a).setView(scroller).setNegativeButton("Cancel",null)
                .setPositiveButton(testing?"Finish test":evening?"Save check-in":"Save",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if (!refreshDraft()) return;
            String plan=DailyEntry.clean(goal.getText().toString());
            String finished=DailyEntry.clean(result.getText().toString());
            if ((evening || (!day.completed.isEmpty() && !day.completed.equalsIgnoreCase("null"))) && finished.isEmpty()) {
                result.setError("Write what you completed"); result.requestFocus(); return;
            }
            if (plan.isEmpty() && (evening || (day.goal.isEmpty() && finished.isEmpty()))) {
                goal.setError("Add at least one task"); goal.requestFocus(); return;
            }
            if (testing) {
                EveningAlert.stopTest(a,db,until);
                dialog.dismiss();
                a.render(true);
                a.toast("Test complete. Your journal is unchanged.");
                return;
            }
            if (plan.isEmpty() && !day.goal.isEmpty()) {
                new AlertDialog.Builder(a).setTitle("Remove all tasks for this day?")
                        .setMessage("This clears the checklist and its ticks. Your hourly entries stay intact.")
                        .setNegativeButton("Cancel",null)
                        .setPositiveButton("Remove tasks",(alert,which)->{
                            db.saveDaily(new DailyEntry(date,"",finished));
                            dialog.dismiss();
                            a.changed();
                            ReportWallpaper.edited(a,date,date);
                        }).show();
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
