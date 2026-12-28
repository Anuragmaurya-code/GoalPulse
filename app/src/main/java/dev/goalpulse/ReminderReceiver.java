package dev.goalpulse;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (Reminders.TEST.equals(intent.getAction())) {
            long due = intent.getLongExtra("due", 0);
            if (Math.abs(System.currentTimeMillis() - due) < 900000L) Reminders.test(context);
            return;
        }
        Reminders.action(context, intent);
        PendingResult pending = goAsync();
        Reminders.sync(context, false, pending::finish);
        MainActivity.refreshIfVisible();
    }
}
