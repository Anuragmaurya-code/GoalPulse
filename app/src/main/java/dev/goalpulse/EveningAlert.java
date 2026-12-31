package dev.goalpulse;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.service.notification.StatusBarNotification;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** A dated prompt independent of hourly reminders. Practice uses the same card with a separate ID. */
final class EveningAlert {
    static final String OPEN="dev.goalpulse.REVIEW", DISMISSED="dev.goalpulse.REVIEW_DISMISSED";
    static final String QUIET="review_restore", TEST_UNTIL="reviewTestUntil";
    private static final int ID=-23, TEST_ID=-24;
    private static final String LAST="reviewNotified";
    private static final int FLAGS=PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;

    static ReviewPrompt currentTest(Store db,LocalDateTime now) {
        return ReviewPrompt.activeTest(now,db.quietHours(),db.prefs.getLong(TEST_UNTIL,0));
    }

    static boolean startTest(Context c,Store db) {
        LocalDateTime now=LocalDateTime.now();
        QuietHours quiet=db.quietHours();
        ReviewPrompt test=ReviewPrompt.startTest(now,quiet);
        if (test==null || !Reminders.allowed(c)) return false;
        if (!post(c,test,now,quiet,true)) return false;
        db.prefs.edit().putLong(TEST_UNTIL,test.testUntil).apply();
        return true;
    }

    static void stopTest(Context c,Store db,long until) {
        if (until==0 || db.prefs.getLong(TEST_UNTIL,0)!=until) return;
        db.prefs.edit().remove(TEST_UNTIL).apply();
        Reminders.cancel(c,TEST_ID);
    }

    // A swipe can arrive after a save, a different evening or a new test. Re-read state before
    // posting and never let a test dismissal affect the real reminder, or vice versa.
    static void dismissed(Context c,Intent event) {
        Store db=Store.get(c);
        LocalDateTime now=LocalDateTime.now();
        QuietHours quiet=db.quietHours();
        if (!db.started() || quiet.muted(now) || !Reminders.allowed(c)) return;
        ReviewPrompt current=event.hasExtra(TEST_UNTIL) ? currentTest(db,now)
                : ReviewPrompt.pending(db.pendingReview(now));
        if (current!=null && current.key().equals(event.getStringExtra("day")))
            post(c,current,now,quiet,false);
    }

    static LocalDateTime sync(Context c,Store db,LocalDateTime now,boolean allowed,QuietHours hours) {
        if (!db.started()) return null;
        long until=db.prefs.getLong(TEST_UNTIL,0);
        if (until!=0) {
            ReviewPrompt test=ReviewPrompt.activeTest(now,hours,until);
            if (test==null || !allowed) stopTest(c,db,until);
            else post(c,test,now,hours,false);
        }
        LocalDateTime next=DailyEntry.next(now);
        db.markReviewDue(now);
        LocalDate day=db.pendingReview(now);
        if (day==null) {
            Reminders.cancel(c,ID);
            return next;
        }
        if (!allowed) {
            if (hours.muted(now)) db.prefs.edit().putString(LAST,day.toString()).apply();
            return next;
        }
        // Keep the review outstanding, but never sound a missed 10 PM alert at wake-up.
        boolean first=!day.toString().equals(db.prefs.getString(LAST,""))
                && !hours.muted(day.atTime(DailyEntry.REVIEW));
        if (post(c,ReviewPrompt.pending(day),now,hours,first) && first)
            db.prefs.edit().putString(LAST,day.toString()).apply();
        return next;
    }

    static boolean restoreBlocked(Context c) {
        NotificationChannel ch=c.getSystemService(NotificationManager.class).getNotificationChannel(QUIET);
        return ch!=null && ch.getImportance()==NotificationManager.IMPORTANCE_NONE;
    }

    private static boolean post(Context c,ReviewPrompt prompt,LocalDateTime now,QuietHours hours,boolean first) {
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        int id=prompt.testing()?TEST_ID:ID;
        LocalDate today=now.toLocalDate();
        String signature="v3/"+prompt.key()+"/"+today+"/"+hours.nextChange(now);
        for (StatusBarNotification n:manager.getActiveNotifications()) {
            if (n.getId()==id && signature.equals(n.getNotification().extras.getString("reviewKey"))) return true;
        }
        String channel=Reminders.CHANNEL;
        if (!first) {
            NotificationChannel quiet=new NotificationChannel(QUIET,"Unfinished evening check-ins",NotificationManager.IMPORTANCE_LOW);
            quiet.setSound(null,null);
            manager.createNotificationChannel(quiet);
            channel=QUIET;
        }
        Uri uri=Uri.parse("goalpulse://review/"+prompt.key());
        Intent open=new Intent(c,PulseActivity.class).setData(uri).setAction(OPEN)
                .putExtra("day",prompt.day.toString()).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Intent remove=new Intent(c,ReminderReceiver.class).setData(uri).setAction(DISMISSED)
                .putExtra("day",prompt.key());
        if (prompt.testing()) {
            open.putExtra(TEST_UNTIL,prompt.testUntil);
            remove.putExtra(TEST_UNTIL,prompt.testUntil);
        }
        PendingIntent tap=PendingIntent.getActivity(c,id,open,FLAGS);
        PendingIntent dismiss=PendingIntent.getBroadcast(c,id,remove,FLAGS);
        String text=prompt.detail(today);
        Notification.Builder card=new Notification.Builder(c,channel)
                // Otherwise Android can fold the prompt into an hourly summary whose
                // tap launches the app instead of opening the two-field check-in.
                .setGroup(prompt.testing()?"dev.goalpulse.REVIEW_TEST":"dev.goalpulse.EVENING")
                .setSmallIcon(R.drawable.ic_check).setColor(Ui.MINT)
                .setContentTitle(prompt.title(today)).setContentText(text).setContentIntent(tap).setDeleteIntent(dismiss)
                .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setOngoing(true)
                .setAutoCancel(false).setOnlyAlertOnce(!first)
                .addAction(new Notification.Action.Builder(null,prompt.testing()?"Try check-in":"Write check-in",tap).build());
        long timeout=prompt.timeout(now,hours);
        if (timeout>0) card.setTimeoutAfter(timeout);
        card.getExtras().putString("reviewKey",signature);
        Notification notification=card.build();
        notification.flags|=Notification.FLAG_NO_CLEAR;
        try {
            manager.notify(id,notification);
            return true;
        } catch(SecurityException denied) { return false; }
    }
}
