package dev.goalpulse;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** The progress notification and home widget use the same date- and revision-bound actions. */
final class TaskActions {
    private static final String COMPLETE="dev.goalpulse.TASK_COMPLETE", NEXT="dev.goalpulse.TASK_NEXT";
    static final String DISMISS="dev.goalpulse.TASK_DISMISS";
    private static final int CARD=-25;
    private static final int FLAGS=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;

    private static PendingIntent event(Context c,DailyEntry e,String action) {
        Intent i=new Intent(c,ReminderReceiver.class).setAction(action)
                .setData(Uri.parse("goalpulse://tasks/"+e.date+"/"+e.revision+"/"+e.tasks.current))
                .putExtra("day",e.date.toString()).putExtra("revision",e.revision).putExtra("index",e.tasks.current);
        return PendingIntent.getBroadcast(c,CARD,i,FLAGS);
    }

    static PendingIntent complete(Context c,DailyEntry e) { return event(c,e,COMPLETE); }

    static void apply(Context c,Intent i) {
        boolean complete=COMPLETE.equals(i.getAction());
        if (!complete && !NEXT.equals(i.getAction())) return;
        LocalDate today=LocalDate.now();
        if (!today.toString().equals(i.getStringExtra("day"))) return;
        Store db=Store.get(c);
        DailyEntry e=db.daily(today);
        int index=i.getIntExtra("index",-1);
        if (!e.accepts(today,i.getLongExtra("revision",-1),index)) return;
        db.updateTasks(e,complete?e.tasks.toggle(index):e.tasks.advance());
    }

    private static Notification.Action button(String label,PendingIntent event) {
        Notification.Action.Builder b=new Notification.Action.Builder(null,label,event);
        if (Build.VERSION.SDK_INT>=31) b.setAuthenticationRequired(true);
        return b.build();
    }

    static void restore(Context c) {
        LocalDateTime now=LocalDateTime.now();
        Store db=Store.get(c);
        QuietHours quiet=db.quietHours();
        if (db.started() && Reminders.allowed(c) && !quiet.muted(now))
            sync(c,db,now,true,quiet);
    }

    static boolean sync(Context c,Store db,LocalDateTime now,boolean allowed,QuietHours quiet) {
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        DailyEntry e=db.daily(now.toLocalDate());
        Checklist tasks=e.tasks;
        if (!allowed || !db.started() || tasks.size()==0 || !db.prefs.getBoolean("board",true)) {
            manager.cancel(CARD);
            return false;
        }
        if (tasks.complete()) {
            // A finished checklist no longer needs a persistent reminder.
            manager.cancel(CARD);
            return true;
        }
        NotificationChannel board=new NotificationChannel(FocusAlerts.BOARD,"Goal progress",NotificationManager.IMPORTANCE_LOW);
        board.setDescription("Your next task or hourly summary");
        board.setSound(null,null);
        manager.createNotificationChannel(board);
        Intent open=new Intent(c,PulseActivity.class).setAction(GoalWidget.OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap=PendingIntent.getActivity(c,CARD,open,FLAGS);
        String progress=tasks.count()+" tasks done";
        String title=tasks.active();
        String subtitle=db.focus()?progress+"  ·  "+db.primary():progress;
        ZoneId zone=ZoneId.systemDefault();
        long midnight=Duration.between(now.atZone(zone),e.date.plusDays(1).atStartOfDay(zone)).toMillis();
        Notification.Builder card=new Notification.Builder(c,FocusAlerts.BOARD)
                .setSmallIcon(R.drawable.ic_check).setContentIntent(tap)
                .setGroup("dev.goalpulse.TASKS").setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true).setShowWhen(false)
                .setColor(Ui.MINT)
                .setContentTitle(title).setContentText(subtitle)
                .setStyle(new Notification.BigTextStyle().bigText(title+"\n"+subtitle))
                .setProgress(tasks.size(),tasks.done,false)
                .setOngoing(true).setAutoCancel(false)
                .setTimeoutAfter(quiet.limit(now,Math.max(1,midnight)));
        card.setDeleteIntent(event(c,e,DISMISS)).addAction(button("Complete",complete(c,e)));
        if (tasks.size()-tasks.done>1) card.addAction(button("Next task",event(c,e,NEXT)));
        Notification n=card.build();
        n.flags|=Notification.FLAG_NO_CLEAR;
        try { manager.notify(CARD,n); }
        catch (SecurityException denied) { /* The user can revoke access at any time. */ }
        return true;
    }
}
