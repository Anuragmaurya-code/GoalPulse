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
        EveningAlert.dismissed(Store.get(context),intent);
        Reminders.action(context, intent);
        Reminders.sync(context);
        ReportWallpaper.check(context,this);
        PulseActivity.refreshIfVisible();
    }
}
