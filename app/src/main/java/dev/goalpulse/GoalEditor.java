package dev.goalpulse;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.InputType;
import android.text.format.DateFormat;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import static dev.goalpulse.Ui.*;

final class GoalEditor {
    private final PulseActivity a;
    private final Goal goal;
    private final EditText title, prompt, interval;
    private final CheckBox enabled;
    private final TextView firstButton, lastButton, modeDaily, modeJournal, modeDetail;
    private final TextView[] days = new TextView[7];
    private int first, last, weekdays;
    private boolean journal;

    GoalEditor(PulseActivity activity, Goal g, Bundle state) {
        a = activity;
        goal = g;
        first = state == null ? g.first : state.getInt("first");
        last = state == null ? g.last : state.getInt("last");
        weekdays = state == null ? g.days : state.getInt("days");
        journal = state == null ? g.journal : state.getBoolean("journal");
        a.newPage();
        // Keep Save reachable without scrolling the long schedule form.
        LinearLayout head=a.row();
        head.setBackgroundColor(BG);
        a.pad(head,12,7);
        a.put(head,a.link("Cancel",this::close),WRAP,WRAP,0,0);
        TextView pageTitle=a.text(g.id==0?"New goal":"Edit goal",19,TEXT,true);
        pageTitle.setGravity(android.view.Gravity.CENTER);
        a.flex(head,pageTitle);
        TextView saveButton=a.primary("Save",this::save);
        a.put(head,saveButton,a.dp(75),WRAP,0,0);
        a.root.addView(head,0,new LinearLayout.LayoutParams(MATCH,WRAP));
        LinearLayout c=a.body;
        a.add(c, a.label("GOAL NAME", SUB), 0);
        title = a.field(state == null ? g.title : state.getString("title"), "Job switch", 60, 1);
        a.add(c, title, 8);
        a.add(c, a.label("NOTIFICATION MESSAGE", SUB), 15);
        prompt = a.field(state == null ? g.prompt : state.getString("prompt"), "Did you prepare for your job switch?", 500, 2);
        a.add(c, prompt, 8);
        a.add(c, a.label("RESET", MINT), 18);
        LinearLayout mode = a.row();
        a.add(c, mode, 9);
        modeDaily = a.secondary("Daily goal", () -> choose(false));
        modeJournal = a.secondary("Each interval", () -> choose(true));
        a.flex(mode, modeDaily);
        a.gap(mode, 7);
        a.flex(mode, modeJournal);
        modeDetail = a.text("", 13, SUB, false);
        a.add(c, modeDetail, 10);
        choose(journal);

        a.divider(a.body,17);
        LinearLayout timing = a.body;
        LinearLayout schedule=a.row();
        a.add(timing,schedule,5);
        a.flex(schedule,a.label("SCHEDULE",MINT));
        a.put(schedule,a.link("Full day",()->{
            first=0;
            last=1439;
            refreshTimes();
        }),WRAP,WRAP,0,0);
        LinearLayout times = a.row();
        a.add(timing, times, 0);
        a.flex(times, a.label("FIRST ALERT", SUB));
        a.gap(times, 8);
        a.flex(times, a.label("END TIME", SUB));
        LinearLayout buttons = a.row();
        a.add(timing, buttons, 7);
        firstButton = a.secondary(Goal.time(first), () -> time(true));
        lastButton = a.secondary(Goal.time(last), () -> time(false));
        a.flex(buttons, firstButton);
        a.gap(buttons, 8);
        a.flex(buttons, lastButton);
        a.add(timing,a.label("REPEAT EVERY",SUB),15);
        LinearLayout repeat = a.row();
        a.add(timing, repeat, 8);
        interval = a.field(state == null ? String.valueOf(g.every) : state.getString("every"), "60", 4, 1);
        interval.setInputType(InputType.TYPE_CLASS_NUMBER);
        a.put(repeat, interval, a.dp(80), WRAP, 0, 0);
        a.gap(repeat, 13);
        a.flex(repeat, a.text("minutes   (15–1440)", 14, SUB, false));
        LinearLayout presets = a.row();
        a.add(timing, presets, 10);
        for (int m : new int[]{30, 60, 90, 120}) {
            if (m != 30) a.gap(presets, 5);
            TextView set = a.secondary(m == 60 ? "1h" : m == 120 ? "2h" : m + "m",
                    () -> interval.setText(String.valueOf(m)));
            a.pad(set, 2, 6);
            a.flex(presets, set);
        }
        a.add(timing, a.text("For one daily alert, set both times to the same minute.", 13, SUB, false), 12);
        a.add(timing, a.label("DAYS", MINT), 18);
        LinearLayout week = a.row();
        a.add(timing, week, 9);
        String[] names = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        for (int i = 0; i < 7; i++) {
            int index = i;
            if (i != 0) a.gap(week, 4);
            days[i] = a.secondary(names[i].substring(0, 1), () -> {
                weekdays ^= 1 << index;
                updateDays();
            });
            a.pad(days[i], 0, 7);
            days[i].setContentDescription(names[i]);
            a.flex(week, days[i]);
        }
        updateDays();
        LinearLayout options = a.card(13);
        enabled = a.check("Active", state == null ? g.enabled : state.getBoolean("enabled"));
        a.add(options, enabled, 0);
        a.add(options, a.text("Switch off to pause reminders and remove this goal from the widget.", 14, SUB, false), 0);
        if (g.id != 0) a.add(a.body, a.button("Delete goal", 0, PINK, this::delete), 8);
    }

    private void style(TextView v, boolean chosen) {
        v.setBackground(a.shape(chosen ? ACTIVE : PANEL, chosen ? MINT : EDGE, 9));
        v.setTextColor(chosen ? MINT : SUB);
        v.setSelected(chosen);
    }
    private void choose(boolean value) {
        journal = value;
        style(modeDaily, !value);
        style(modeJournal, value);
        modeDetail.setText(value ? "Each reminder opens a fresh check-in."
                : "Checking off this goal stops today’s reminders.");
    }
    private void updateDays() {
        for (int i = 0; i < days.length; i++) style(days[i], (weekdays & (1 << i)) != 0);
    }
    private void refreshTimes() {
        firstButton.setText(Goal.time(first));
        lastButton.setText(Goal.time(last));
    }
    private void time(boolean start) {
        int value = start ? first : last;
        new TimePickerDialog(a, (view, hour, minute) -> {
            if (start) first = hour * 60 + minute;
            else last = hour * 60 + minute;
            refreshTimes();
        }, value / 60, value % 60, DateFormat.is24HourFormat(a)).show();
    }
    private void save() {
        String name = title.getText().toString().trim();
        String message = prompt.getText().toString().trim();
        int minutes;
        try { minutes = Integer.parseInt(interval.getText().toString()); }
        catch (NumberFormatException e) { minutes = 0; }
        if (name.isEmpty()) { title.setError("Enter a name"); title.requestFocus(); return; }
        if (message.isEmpty()) { prompt.setError("Enter your notification text"); prompt.requestFocus(); return; }
        if (minutes < 15 || minutes > 1440) {
            interval.setError("Use 15 to 1440 minutes");
            interval.requestFocus();
            return;
        }
        if (first > last) { a.toast("Choose an end time on the same day, after the start."); return; }
        if (weekdays == 0) { a.toast("Select at least one day."); return; }
        goal.title = name;
        goal.prompt = message;
        goal.first = first;
        goal.last = last;
        goal.days = weekdays;
        goal.every = minutes;
        goal.journal = journal;
        goal.enabled = enabled.isChecked();
        a.db.save(goal);
        Reminders.cancel(a, goal.id);
        Reminders.sync(a);
        a.navigate(0);
        if (goal.enabled) a.requestIfNeeded();
    }
    private void delete() {
        new AlertDialog.Builder(a).setTitle("Delete this goal?")
                .setMessage("Reminders will stop. Existing journal entries will stay on this phone.")
                .setNegativeButton("Cancel", null).setPositiveButton("Delete", (d,w) -> {
                    a.db.deleteGoal(goal.id);
                    Reminders.cancel(a, goal.id);
                    Reminders.sync(a);
                    a.navigate(0);
                }).show();
    }
    void close() {
        boolean changed = !title.getText().toString().equals(goal.title) || !prompt.getText().toString().equals(goal.prompt)
                || first != goal.first || last != goal.last || weekdays != goal.days || journal != goal.journal
                || !interval.getText().toString().equals(String.valueOf(goal.every))
                || enabled.isChecked() != goal.enabled;
        if (!changed) { a.navigate(0); return; }
        new AlertDialog.Builder(a).setTitle("Discard your changes?")
                .setNegativeButton("Keep editing", null).setPositiveButton("Discard", (d,w) -> a.navigate(0)).show();
    }
    void keep(Bundle state) {
        state.putInt("edit", goal.id);
        state.putString("title", title.getText().toString());
        state.putString("prompt", prompt.getText().toString());
        state.putString("every", interval.getText().toString());
        state.putInt("first", first);
        state.putInt("last", last);
        state.putInt("days", weekdays);
        state.putBoolean("enabled", enabled.isChecked());
        state.putBoolean("journal", journal);
    }
}
