package dev.goalpulse;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (Reminders.TEST.equals(intent.getAction())) {
            long due = intent.getLongExtra("due", 0);
            if (Math.abs(System.currentTimeMillis() - due) < 900000L &&
                    !Store.get(context).quietHours().muted(LocalDateTime.ofInstant(
                            Instant.ofEpochMilli(due),ZoneId.systemDefault()))) Reminders.test(context);
            return;
        }
        boolean tasks=TaskActions.DISMISS.equals(intent.getAction());
        if (tasks || EveningAlert.DISMISSED.equals(intent.getAction())) {
            // Let System UI finish removing the old card. Hold the broadcast while we
            // check for a concurrent save, without waiting for another alarm.
            PendingResult pending=goAsync();
            Context app=context.getApplicationContext();
            new Handler(Looper.getMainLooper()).postDelayed(()->{
                try {
                    if (tasks) TaskActions.restore(app);
                    else EveningAlert.dismissed(app,intent);
                }
                finally { pending.finish(); }
            },450L);
            return;
        }
        if (TickSync.ACTION.equals(intent.getAction())) {
            TickSync.request(context,LocalDate.now());
            return;
        }
        TaskActions.apply(context,intent);
        Reminders.action(context, intent);
        Reminders.sync(context);
        ReportWallpaper.check(context,this);
        PulseActivity.refreshIfVisible();
    }
}
