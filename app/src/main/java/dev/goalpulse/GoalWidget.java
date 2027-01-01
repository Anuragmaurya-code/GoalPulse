package dev.goalpulse;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** One provider, one source of truth for the live preview and every launcher placement. */
public final class GoalWidget extends AppWidgetProvider {
    static final String OPEN = "dev.goalpulse.WIDGET_OPEN";
    static final String STYLE = "widgetStyle";
    static WidgetStyle style(Store db) {
        return WidgetStyle.from(db.prefs.getString(STYLE, WidgetStyle.DOOM.name()));
    }

    static final String SHOW_NAME = "widgetNames";
    private static final String ROTATE = "dev.goalpulse.WIDGET_REFRESH";

    static WidgetState snapshot(Store db, List<Goal> goals, LocalDateTime now) {
        DailyEntry daily=db.daily(now.toLocalDate());
        if (db.started() && daily.tasks.size()>0)
            return WidgetState.tasks(daily,db.prefs.getBoolean(SHOW_NAME,true),style(db));
        if (db.started() && db.focus()) return WidgetState.focus(db.focusDay(now),db.prefs.getBoolean(SHOW_NAME,true),style(db));
        return WidgetState.read(goals, now, goal -> {
            Store.Entry entry = db.entry(goal.id, goal.key(now));
            return entry == null ? -1L : entry.when;
        }, db.prefs.getBoolean(SHOW_NAME, true)).styled(style(db));
    }

    static boolean placed(Context c) {
        try {
            return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, GoalWidget.class)).length != 0;
        } catch (IllegalStateException | SecurityException unavailable) {
            return false;
        }
    }

    static boolean request(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m.isRequestPinAppWidgetSupported()
                && m.requestPinAppWidget(new ComponentName(c, GoalWidget.class), null, null);
    }

    private static PendingIntent timer(Context c) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, GoalWidget.class).setAction(ROTATE),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void refresh(Context context) {
        try {
            publish(context.getApplicationContext());
        } catch (IllegalArgumentException | IllegalStateException | SecurityException unavailable) {
            // A launcher can remove an instance or restrict widgets during a refresh.
            // Goal saves, reminder delivery and journal actions must still work.
            android.util.Log.w("GoalPulse", "Launcher unavailable for widget refresh", unavailable);
        }
    }

    private static void publish(Context c) {
        Store db = Store.get(c);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        int[] ids = manager.getAppWidgetIds(new ComponentName(c, GoalWidget.class));
        if (ids.length == 0) {
            alarms.cancel(timer(c));
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<Goal> goals = db.goals();
        WidgetState state = snapshot(db, goals, now);
        // Cosmetic refreshes never wake the phone or require precise-alarm permission.
        boolean hasSchedule = db.started() && (db.focus() || state.checklist!=null);
        for (Goal g : goals) if (g.enabled) { hasSchedule = true; break; }
        if (hasSchedule) {
            long time = state.nextVisualUpdate(now).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            alarms.set(AlarmManager.RTC, time, timer(c));
        } else alarms.cancel(timer(c));

        Intent open = new Intent(c, PulseActivity.class).setAction(OPEN)
                .putExtra("featured", state.featured)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent click = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            Bundle size = manager.getAppWidgetOptions(id);
            int width = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int height = size.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            float ratio = width <= 0 || height <= 0 ? 2f : width / (float)height;
            boolean compact = state.style.portraitOnly(width);
            RemoteViews views = new RemoteViews(c.getPackageName(), compact ? R.layout.portrait : R.layout.widget);
            views.setImageViewBitmap(R.id.face, compact ? WidgetCanvas.roundPortrait(c, state.mood)
                    : WidgetCanvas.render(c, state, ratio));
            views.setContentDescription(R.id.face, state.description());
            views.setOnClickPendingIntent(R.id.face, click);
            if (!compact) {
                views.setViewVisibility(R.id.checkTask,state.canComplete()?android.view.View.VISIBLE:android.view.View.GONE);
                if (state.canComplete()) {
                    views.setContentDescription(R.id.checkTask,"Complete "+state.detail);
                    views.setOnClickPendingIntent(R.id.checkTask,TaskActions.complete(c,state.checklist));
                }
            }
            manager.updateAppWidget(id, views);
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        if (ROTATE.equals(intent.getAction())) {
            refresh(context);
            PulseActivity.refreshIfVisible();
        } else super.onReceive(context, intent);
    }
    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        refresh(c);
        PulseActivity.refreshIfVisible();
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        refresh(c);
    }
    @Override public void onDisabled(Context c) {
        refresh(c);
        PulseActivity.refreshIfVisible();
    }
}
