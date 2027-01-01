package dev.goalpulse;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Exactly one attention-grabbing card, one optional quiet card. Never post one per missed hour. */
final class FocusAlerts {
    static final String OPEN="dev.goalpulse.OPEN_HOUR";
    static final String REPEAT="repeatFocus";
    static final String BOARD="focus_board";
    private static final String SENT="focusSent";
    private static final String SLOT="focusSlot", START="focusFirstSlot";
    private static final int ALERT_ID=-21, BOARD_ID=-22;

    static void clear(Context c) {
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        manager.cancel(BOARD_ID);
        manager.cancel(ALERT_ID);
    }

    static Intent entry(Context c,FocusDay d,int hour,boolean missed) {
        return new Intent(c,PulseActivity.class).setAction(OPEN)
                .setData(Uri.parse("goalpulse://hour/"+d.date+"/"+hour+"/"+missed))
                .putExtra("day",d.date.toString()).putExtra("hour",hour).putExtra("missed",missed)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }
    private static PendingIntent open(Context c,FocusDay d,int hour,boolean missed) {
        return PendingIntent.getActivity(c,0,entry(c,d,hour,missed),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private static Notification.Action action(String title,PendingIntent intent) {
        return new Notification.Action.Builder(null,title,intent).build();
    }
    private static Notification.Builder card(Context c,String channel,PendingIntent tap,
                                              long timeout,Companion companion,int mood) {
        return new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_check)
                .setLargeIcon(WidgetCanvas.portrait(c,companion,mood))
                .setContentIntent(tap).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setTimeoutAfter(timeout).setColor(companion.colors[mood]).setShowWhen(false);
    }
    private static void send(NotificationManager m,int id,Notification.Builder builder) {
        try { m.notify(id,builder.build()); }
        catch (SecurityException ignored) { /* Permission may have changed during rendering. */ }
    }

    private static boolean showing(NotificationManager manager) {
        for (android.service.notification.StatusBarNotification active:manager.getActiveNotifications())
            if (active.getId()==ALERT_ID) return true;
        return false;
    }

    static FocusReminder plan(Store db,LocalDateTime now,FocusDay day) {
        return new FocusReminder(now,day,db.prefs.getBoolean(REPEAT,true),
                db.prefs.getString(SENT,""),db.prefs.getInt(SLOT,0),db.prefs.getInt(START,0),
                GoalWidget.style(db).companion());
    }

    static void sync(Context c,Store db,LocalDateTime now,FocusReminder plan,QuietHours quiet,boolean showingTasks) {
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        FocusDay d=plan.day;
        boolean report=plan.report;
        int current=d.pending?d.hour:-1;
        PendingIntent latest=open(c,d,current,false);
        PendingIntent earlier=open(c,d,-1,true);
        ZoneId zone=ZoneId.systemDefault();
        long expiry=quiet.limit(now,Math.max(1000L,Duration.between(now.atZone(zone),
                d.date.plusDays(1).atStartOfDay(zone)).toMillis()));
        if (report || d.pending) {
            // Retrying updates the same notification ID. A catch-up edit or settings
            // change can refresh the content but must not sound a second time.
            boolean urgent=MissedFloat.due(db,d);
            String signature=TickSync.enabled(db)+" "+urgent+" "+plan.companion+" "+d.stamp()+" "+d.goal+" "+d.report()+" "+d.mood+" "+plan.ongoing+" "+plan.attempt+" "+quiet.nextChange(now);
            if(plan.alert || (!signature.equals(db.prefs.getString("lastAlert","")) && showing(manager))) {
                long untilNextHour=Duration.between(now,FocusDay.next(now)).toMillis();
                Notification.Builder b=card(c,Reminders.CHANNEL,latest,
                        report?expiry:Math.min(expiry,Math.max(1000L,untilNextHour)),plan.companion,plan.face())
                        .setCategory(Notification.CATEGORY_REMINDER)
                        .setContentTitle(plan.title()).setContentText(plan.body())
                        .setStyle(new Notification.BigTextStyle().bigText(plan.expanded()))
                        .setOngoing(plan.ongoing || urgent).setAutoCancel(!report && !plan.ongoing && !urgent)
                        .setOnlyAlertOnce(!plan.alert);
                if (urgent) b.setSubText(d.missed+" missed");
                if (d.pending) b.addAction(action("Log "+FocusDay.time(d.hour),latest));
                if (d.missed>0) b.addAction(action("Missed ("+d.missed+")",earlier));
                if (d.hour==10 && TickSync.enabled(db))
                    b.addAction(action("Sync now",TickSync.button(c)));
                send(manager,ALERT_ID,b);
                db.prefs.edit().putString("lastAlert",signature).apply();
            }
        } else manager.cancel(ALERT_ID);
        db.prefs.edit().putString(SENT,d.stamp()).putInt(SLOT,plan.slot)
                .putInt(START,plan.firstSlot).apply();
        if (showingTasks || report || !db.prefs.getBoolean("board",true)) {
            manager.cancel(BOARD_ID);
            return;
        }

        NotificationChannel board=new NotificationChannel(BOARD,"Goal progress",NotificationManager.IMPORTANCE_LOW);
        board.setDescription("Your next task or hourly summary");
        board.setSound(null,null);
        manager.createNotificationChannel(board);
        int target=d.latestOpen();
        PendingIntent next=open(c,d,target,false);
        String summary=d.logged+"/"+d.due+" logged · "+d.missed+" missed";
        int badge=plan.companion.progressMood(d);
        String nudge=plan.companion==Companion.VOLDEMORT ? "\n"+Voldemort.nextStep(d) : "";
        String timing=quiet.muted(plan.next)?"Quiet hours from "+Goal.time(quiet.from)
                +" to "+Goal.time(quiet.until):plan.nextLabel();
        Notification.Builder progress=card(c,BOARD,next,expiry,plan.companion,badge)
                .setCategory(Notification.CATEGORY_STATUS).setOnlyAlertOnce(true)
                .setOngoing(true).setContentTitle(summary).setSubText(d.goal)
                .setContentText(d.stats()).setProgress(d.due,d.logged,false)
                .setStyle(new Notification.BigTextStyle().bigText(d.goal+" · "+plan.companion.lines[badge]+"\n"
                        +d.productive+" productive · "+d.personal+" personal · "+d.wasted+" wasted"+nudge
                        +"\n"+timing));
        if (target>=0) progress.addAction(action("Log "+FocusDay.time(target),next));
        progress.addAction(action("Timeline",open(c,d,-1,false)));
        send(manager,BOARD_ID,progress);
    }

    static void test(Context c,Store db,long expiry) {
        FocusDay day=db.focusDay(LocalDateTime.now());
        Companion companion=GoalWidget.style(db).companion();
        String key=companion==Companion.DOOM?"previewMood":"previewVoldemort";
        int mood=db.prefs.getInt(key,3);
        db.prefs.edit().putInt(key,(mood+1)%companion.names.length).apply();
        PendingIntent tap=db.focus()?open(c,day,-1,false):PendingIntent.getActivity(c,0,
                new Intent(c,PulseActivity.class),PendingIntent.FLAG_IMMUTABLE);
        String title=db.focus()?day.goal:companion.title;
        send(c.getSystemService(NotificationManager.class),-1,
                card(c,Reminders.CHANNEL,tap,expiry,companion,mood)
                        .setCategory(Notification.CATEGORY_REMINDER).setAutoCancel(true)
                        .setContentTitle(companion.alerts[mood]).setContentText(title+" · Test reminder")
                        .setStyle(new Notification.BigTextStyle().bigText("Test only · "+companion.lines[mood]
                                +" Your log is unchanged.")));
    }
}
