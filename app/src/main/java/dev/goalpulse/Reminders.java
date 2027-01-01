package dev.goalpulse;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

final class Reminders {
    static final String CHANNEL = "goals_v1";
    static final String TICK = "dev.goalpulse.TICK", DONE = "dev.goalpulse.DONE",
            NOTE = "dev.goalpulse.NOTE", OPEN = "dev.goalpulse.OPEN";
    private static final int IMMUTABLE = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    static void channel(Context c) {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Goal reminders", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Your scheduled prompts and check-ins");
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    static boolean allowed(Context c) {
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = manager.getNotificationChannel(CHANNEL);
        return (Build.VERSION.SDK_INT < 33 ||
                c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
                && manager.areNotificationsEnabled() && (ch == null || ch.getImportance() != NotificationManager.IMPORTANCE_NONE);
    }

    static boolean exact(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private static PendingIntent alarmIntent(Context c, int id) {
        return PendingIntent.getBroadcast(c, id, new Intent(c, ReminderReceiver.class).setAction(TICK), IMMUTABLE);
    }

    private static void schedule(Context c, LocalDateTime next) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent primary = alarmIntent(c, 0), fallback = alarmIntent(c, 1);
        if (next == null) {
            am.cancel(primary);
            am.cancel(fallback);
            return;
        }
        long when = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        if (exact(c)) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, primary);
                // Android cancels exact alarms when access is revoked. Keep one inexact backup.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when + 300000L, fallback);
                return;
            } catch (SecurityException revoked) {
                // Access changed between the check and the call.
            }
        }
        am.cancel(primary);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, fallback);
    }

    static LocalDateTime earlier(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        return b == null || a.isBefore(b) ? a : b;
    }

    /** Reconcile all goals in one wake-up, including simultaneous prompts. Always re-arm before drawing. */
    static void sync(Context context) {
        Context c = context.getApplicationContext();
        Store db = Store.get(c);
        channel(c);
        LocalDateTime now = LocalDateTime.now();
        QuietHours quiet=db.quietHours();
        boolean muted=quiet.muted(now);
        boolean notify=!muted && allowed(c);
        // Clear GoalPulse's existing cards, including progress and delayed tests.
        // Journal dates, wallpaper refreshes and widgets keep running while muted.
        if (muted) c.getSystemService(NotificationManager.class).cancelAll();
        boolean showingTasks=TaskActions.sync(c,db,now,notify,quiet);
        LocalDateTime wake=EveningAlert.sync(c,db,now,notify,quiet);
        if (db.started()) {
            wake=earlier(wake,TickSync.arm(c,db,now));
            wake=earlier(wake,quiet.nextChange(now));
            if (ReportWallpaper.enabled(db)) wake=earlier(wake,DayReport.next(now));
        }
        if (db.focus()) {
            boolean active=db.started() && notify && now.getHour()>=FocusDay.FIRST;
            FocusReminder plan=active?FocusAlerts.plan(db,now,db.focusDay(now)):null;
            LocalDateTime next=muted?null:active?plan.next:FocusDay.next(now);
            schedule(c,db.started()?earlier(next,wake):null);
            if (!db.prefs.getBoolean("runningFocus",false) && db.started()) {
                for (Goal g:db.goals()) cancel(c,g.id);
                db.prefs.edit().putBoolean("runningFocus",true).apply();
            }
            if (active) FocusAlerts.sync(c,db,now,plan,quiet,showingTasks);
            else FocusAlerts.clear(c);
            MissedFloat.sync(c);
            GoalWidget.refresh(c);
            return;
        }
        MissedFloat.sync(c);
        if (db.prefs.getBoolean("runningFocus",false)) {
            FocusAlerts.clear(c);
            db.prefs.edit().putBoolean("runningFocus",false).apply();
        }
        List<Goal> goals = db.goals();
        LocalDateTime next = null;
        for (Goal g : goals) {
            if (!g.enabled) continue;
            boolean done = db.done(g, now);
            if (g.sentThrough > Goal.stamp(now)) db.delivered(g, Goal.stamp(now) - 1);
            if (done || !g.active(now.toLocalDate())) cancel(c, g.id);
            if (notify && g.shouldNotify(now,done,quiet)) post(c,g,now,quiet);
            if (g.latest(now) > g.sentThrough) db.delivered(g, g.latest(now));
            if (!muted) next=earlier(next,g.next(now,done,quiet));
        }
        schedule(c, earlier(next,wake));
        GoalWidget.refresh(c);
    }

    static void cancel(Context c, int id) {
        c.getSystemService(NotificationManager.class).cancel(id);
    }

    private static Intent intent(Context c, Class<?> receiver, String action, Goal g, String key) {
        return new Intent(c, receiver).setAction(action)
                .setData(Uri.parse("goalpulse://entry/" + g.id + "/" + Uri.encode(key)))
                .putExtra("id", g.id).putExtra("key", key);
    }

    private static Notification.Builder base(Context c, String title, String text, PendingIntent open) {
        return new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_check)
                .setColor(0xff20ae53).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_REMINDER)
                .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(false);
    }

    private static void post(Context c, Goal g, LocalDateTime now,QuietHours quiet) {
        String key = g.key(now);
        PendingIntent open = PendingIntent.getActivity(c, g.id,
                intent(c, PulseActivity.class, OPEN, g, key)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP), IMMUTABLE);
        Notification.Builder b = base(c, g.title, g.prompt, open);
        // Keep each custom goal's exact title, question and inline actions.
        if (GoalWidget.style(Store.get(c))==WidgetStyle.VOLDEMORT) {
            int slot=Math.floorMod((g.slot(now)-g.first)/g.every+now.getDayOfYear(),WidgetState.CALM);
            int face=Voldemort.goalFace(slot);
            b.setLargeIcon(WidgetCanvas.portrait(c,Companion.VOLDEMORT,face))
                    .setColor(Voldemort.COLORS[face])
                    .setStyle(new Notification.BigTextStyle().bigText(g.prompt+"\n"+Voldemort.GOAL_LINES[slot]));
        }
        int mutable = PendingIntent.FLAG_UPDATE_CURRENT |
                (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        PendingIntent write = PendingIntent.getBroadcast(c, g.id,
                intent(c, ReminderReceiver.class, NOTE, g, key), mutable);
        RemoteInput input = new RemoteInput.Builder("text").setLabel("What did you do?").build();
        Notification.Action.Builder reply = new Notification.Action.Builder(null, "Write note", write)
                .addRemoteInput(input);
        PendingIntent check = PendingIntent.getBroadcast(c, g.id,
                intent(c, ReminderReceiver.class, DONE, g, key), IMMUTABLE);
        Notification.Action.Builder done = new Notification.Action.Builder(null,
                g.journal ? "Check in" : "Done today", check);
        if (Build.VERSION.SDK_INT >= 31) {
            reply.setAuthenticationRequired(true);
            done.setAuthenticationRequired(true);
        }
        if (g.journal) b.addAction(reply.build()).addAction(done.build());
        else b.addAction(done.build()).addAction(reply.build());
        b.setTimeoutAfter(quiet.limit(now,Math.max(1000L, Duration.between(now.atZone(ZoneId.systemDefault()),
                now.toLocalDate().plusDays(1).atStartOfDay(ZoneId.systemDefault())).toMillis())));
        try { c.getSystemService(NotificationManager.class).notify(g.id, b.build()); }
        catch (SecurityException denied) { /* User disabled notifications while we were building. */ }
    }

    static void action(Context c, Intent event) {
        String type = event.getAction();
        if (!DONE.equals(type) && !NOTE.equals(type)) return;
        Store db = Store.get(c);
        if (db.focus()) return;
        Goal g = db.find(event.getIntExtra("id", -1));
        if (g == null || !g.enabled) return;
        String key = event.getStringExtra("key");
        LocalDateTime now = LocalDateTime.now();
        if (key == null || !g.active(now.toLocalDate())) return;
        String message = "";
        if (NOTE.equals(type)) {
            Bundle data = RemoteInput.getResultsFromIntent(event);
            if (data == null) return;
            message = data.getCharSequence("text", "").toString().trim();
            if (message.isEmpty()) return;
        }
        // A late reply may finish its original journal interval, never the new one.
        boolean current = key.equals(g.key(now));
        if (!current && (!g.journal || !NOTE.equals(type))) return;
        Store.Entry old = db.entry(g.id, key);
        if (old == null || !message.isEmpty()) db.mark(g.id, key, g.title, message);
        if (current) cancel(c, g.id);
    }

    static final String TEST = "dev.goalpulse.TEST";

    static void testInOneMinute(Context c) {
        long due = System.currentTimeMillis() + 60000L;
        PendingIntent event = PendingIntent.getBroadcast(c, 2,
                new Intent(c, ReminderReceiver.class).setAction(TEST).putExtra("due", due), IMMUTABLE);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        if (exact(c)) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, event);
                return;
            } catch (SecurityException revoked) {
                // Continue with the same approximate timing used for ordinary reminders.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, event);
    }

    static void test(Context c) {
        if (!allowed(c)) return;
        Store db=Store.get(c);
        QuietHours quiet=db.quietHours();
        LocalDateTime now=LocalDateTime.now();
        if (quiet.muted(now)) return;
        if (db.focus() || GoalWidget.style(db)==WidgetStyle.VOLDEMORT) {
            FocusAlerts.test(c,db,quiet.limit(now,180000L));
            return;
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, PulseActivity.class), IMMUTABLE);
        try {
            c.getSystemService(NotificationManager.class).notify(-1, base(c, "GoalPulse",
                    "Your test reminder arrived. Your goals are unchanged.", open)
                    .setTimeoutAfter(quiet.limit(now,300000L)).build());
        } catch (SecurityException denied) {
            // The user can re-enable notifications on Setup.
        }
    }
}
