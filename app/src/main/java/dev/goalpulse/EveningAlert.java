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
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One persistent, dated prompt, independent of the hourly alert and its midnight reset. */
final class EveningAlert {
    static final String OPEN="dev.goalpulse.REVIEW", DISMISSED="dev.goalpulse.REVIEW_DISMISSED";
    private static final int ID=-23;
    private static final String LAST="reviewNotified", RETRY="reviewRetry", QUIET="review_restore";
    private static final int FLAGS=PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH);

    static void dismissed(Store db,Intent i) {
        if (DISMISSED.equals(i.getAction()) && db.prefs.getString(LAST,"").equals(i.getStringExtra("day"))) {
            // Newer Android versions allow swiping an ongoing card while unlocked.
            db.prefs.edit().putLong(RETRY,System.currentTimeMillis()+60000L).apply();
        }
    }

    static LocalDateTime sync(Context c,Store db,LocalDateTime now,boolean allowed,QuietHours hours) {
        if (!db.started()) return null;
        LocalDateTime next=DailyEntry.next(now);
        db.markReviewDue(now);
        LocalDate day=db.pendingReview(now);
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        if (day==null) {
            manager.cancel(ID);
            if (db.prefs.contains(RETRY)) db.prefs.edit().remove(RETRY).apply();
            return next;
        }
        if (!allowed) {
            if (hours.muted(now)) db.prefs.edit().putString(LAST,day.toString()).remove(RETRY).apply();
            return next;
        }
        // Keep the review outstanding, but never sound a missed 10 PM alert at wake-up.
        boolean first=!day.toString().equals(db.prefs.getString(LAST,""))
                && !hours.muted(day.atTime(DailyEntry.REVIEW));
        long wait=db.prefs.getLong(RETRY,0)-System.currentTimeMillis();
        if (!first && wait>0 && wait<=60000L)
            return Reminders.earlier(next,now.plusNanos(wait*1000000L));

        boolean current=day.equals(now.toLocalDate());
        String title=current?"How did today go?":"Finish your "+day.format(DATE)+" check-in";
        String text=current?"Write what you completed and set tomorrow’s goal."
                :"What did you complete on "+day.format(DATE)+"? Set your goal for "+day.plusDays(1).format(DATE)+".";
        String signature=day+"/"+current+"/"+hours.nextChange(now);
        boolean visible=false;
        for(StatusBarNotification n:manager.getActiveNotifications()) {
            if (n.getId()!=ID) continue;
            visible=true;
            if (signature.equals(n.getNotification().extras.getString("reviewKey"))) return next;
        }
        String channel=Reminders.CHANNEL;
        if (!first && !visible) {
            NotificationChannel quiet=new NotificationChannel(QUIET,"Unfinished evening check-ins",NotificationManager.IMPORTANCE_LOW);
            quiet.setSound(null,null);
            manager.createNotificationChannel(quiet);
            channel=QUIET;
        }
        Uri uri=Uri.parse("goalpulse://review/"+day);
        Intent open=new Intent(c,PulseActivity.class).setData(uri).setAction(OPEN)
                .putExtra("day",day.toString()).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap=PendingIntent.getActivity(c,ID,open,FLAGS);
        PendingIntent dismiss=PendingIntent.getBroadcast(c,ID,new Intent(c,ReminderReceiver.class)
                .setData(uri).setAction(DISMISSED).putExtra("day",day.toString()),FLAGS);
        Notification.Builder card=new Notification.Builder(c,channel)
                .setSmallIcon(R.drawable.ic_check).setColor(Ui.MINT)
                .setContentTitle(title).setContentText(text).setContentIntent(tap).setDeleteIntent(dismiss)
                .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setOngoing(true)
                .setAutoCancel(false).setOnlyAlertOnce(!first)
                .addAction(new Notification.Action.Builder(null,"Write check-in",tap).build());
        if (hours.nextChange(now)!=null) card.setTimeoutAfter(hours.limit(now,86400000L));
        card.getExtras().putString("reviewKey",signature);
        try {
            manager.notify(ID,card.build());
            db.prefs.edit().putString(LAST,day.toString()).remove(RETRY).apply();
        } catch(SecurityException denied) { /* Notification access changed. Retry on the next sync. */ }
        return next;
    }
}
