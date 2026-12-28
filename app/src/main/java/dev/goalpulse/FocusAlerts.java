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
    private static final String BOARD="focus_board", SENT="focusSent";
    private static final int ALERT_ID=-21, BOARD_ID=-22;

    static void clear(Context c) {
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        manager.cancel(BOARD_ID);
        manager.cancel(ALERT_ID);
    }

    private static PendingIntent open(Context c,FocusDay d,int hour,boolean missed) {
        Intent intent=new Intent(c,MainActivity.class).setAction(OPEN)
                .setData(Uri.parse("goalpulse://hour/"+d.date+"/"+hour+"/"+missed))
                .putExtra("day",d.date.toString()).putExtra("hour",hour).putExtra("missed",missed)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c,0,intent,PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private static Notification.Action action(String title,PendingIntent intent) {
        return new Notification.Action.Builder(null,title,intent).build();
    }
    private static Notification.Builder card(Context c,String channel,PendingIntent tap,
                                              long timeout,int mood) {
        return new Notification.Builder(c,channel).setSmallIcon(R.drawable.ic_check)
                .setLargeIcon(WidgetCanvas.portrait(c,mood))
                .setContentIntent(tap).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setTimeoutAfter(timeout).setColor(Doom.COLORS[mood]).setShowWhen(false);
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

    static void sync(Context c,Store db,LocalDateTime now) {
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        if (!db.started() || now.getHour()<FocusDay.FIRST || !Reminders.allowed(c)) {
            clear(c);
            return;
        }
        FocusDay d=db.focusDay(now);
        boolean report=d.hour==FocusDay.LAST;
        boolean first=!d.stamp().equals(db.prefs.getString(SENT,""));
        int current=d.pending?d.hour:-1;
        PendingIntent latest=open(c,d,current,false);
        PendingIntent earlier=open(c,d,-1,true);
        ZoneId zone=ZoneId.systemDefault();
        long midnight=Math.max(1000L,Duration.between(now.atZone(zone),
                d.date.plusDays(1).atStartOfDay(zone)).toMillis());
        if (report || d.pending) {
            // A late edit can change the missed count on the current alert. Never re-alert
            // for that edit or bring back an hourly reminder the user dismissed.
            String signature=d.stamp()+" "+d.goal+" "+d.report()+" "+d.mood;
            if(first || (!signature.equals(db.prefs.getString("lastAlert","")) && showing(manager))) {
                String title=report?"11 PM · Your day in review":Doom.ALERTS[d.mood];
                String body=report?d.goal+" · "+d.productive+" productive · "+d.missed+" missed":
                        d.goal+" · "+FocusDay.range(d.hour);
                String expanded=report?d.goal+"\n"+d.report():Doom.prompt(d);
                Notification.Builder b=card(c,Reminders.CHANNEL,latest,midnight,d.mood)
                        .setCategory(Notification.CATEGORY_REMINDER)
                        .setContentTitle(title).setContentText(body)
                        .setStyle(new Notification.BigTextStyle().bigText(expanded))
                        .setAutoCancel(!report).setOnlyAlertOnce(!first);
                if (d.pending) b.addAction(action("Log "+FocusDay.time(d.hour),latest));
                if (d.missed>0) b.addAction(action("Missed ("+d.missed+")",earlier));
                send(manager,ALERT_ID,b);
                db.prefs.edit().putString("lastAlert",signature).apply();
            }
        } else manager.cancel(ALERT_ID);
        if (first) db.prefs.edit().putString(SENT,d.stamp()).apply();
        if (report || !db.prefs.getBoolean("board",true)) {
            manager.cancel(BOARD_ID);
            return;
        }

        NotificationChannel board=new NotificationChannel(BOARD,"Hourly progress",NotificationManager.IMPORTANCE_LOW);
        board.setDescription("Quiet progress card during the day");
        board.setSound(null,null);
        manager.createNotificationChannel(board);
        int target=d.latestOpen();
        PendingIntent next=open(c,d,target,false);
        String summary=d.logged+"/"+d.due+" logged · "+d.missed+" missed";
        int badge=Doom.progressMood(d);
        Notification.Builder progress=card(c,BOARD,next,midnight,badge)
                .setCategory(Notification.CATEGORY_STATUS).setOnlyAlertOnce(true)
                .setOngoing(true).setContentTitle(summary).setSubText(d.goal)
                .setContentText(d.stats()).setProgress(d.due,d.logged,false)
                .setStyle(new Notification.BigTextStyle().bigText(d.goal+" · "+Doom.LINES[badge]+"\n"
                        +d.productive+" productive · "+d.personal+" personal · "+d.wasted+" wasted"
                        +"\nNext check-in at "+FocusDay.time(d.hour+1)));
        if (target>=0) progress.addAction(action("Log "+FocusDay.time(target),next));
        progress.addAction(action("Timeline",open(c,d,-1,false)));
        send(manager,BOARD_ID,progress);
    }

    static void test(Context c,Store db) {
        FocusDay day=db.focusDay(LocalDateTime.now());
        int mood=db.prefs.getInt("previewMood",3);
        db.prefs.edit().putInt("previewMood",(mood+1)%Doom.NAMES.length).apply();
        send(c.getSystemService(NotificationManager.class),-1,
                card(c,Reminders.CHANNEL,open(c,day,-1,false),180000L,mood)
                        .setCategory(Notification.CATEGORY_REMINDER).setAutoCancel(true)
                        .setContentTitle(Doom.ALERTS[mood]).setContentText(day.goal+" · Test reminder")
                        .setStyle(new Notification.BigTextStyle().bigText("Test only · "+Doom.LINES[mood]
                                +" Your log is unchanged.")));
    }
}
