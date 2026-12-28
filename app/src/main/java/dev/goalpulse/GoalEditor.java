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
    private final MainActivity a;
    private final Goal goal;
    private final EditText title, prompt, interval;
    private final CheckBox pinned, enabled;
    private final TextView firstButton, lastButton, modeDaily, modeJournal, modeDetail;
    private final TextView[] days = new TextView[7];
    private int first, last, weekdays;
    private boolean journal;

    GoalEditor(MainActivity activity, Goal g, Bundle state) {
        a = activity;
        goal = g;
        first = state == null ? g.first : state.getInt("first");
        last = state == null ? g.last : state.getInt("last");
        weekdays = state == null ? g.days : state.getInt("days");
        journal = state == null ? g.journal : state.getBoolean("journal");
        a.newPage();
        a.heading("REMINDER", g.id == 0 ? "New goal" : "Edit goal");
        LinearLayout c = a.card(18);
        a.add(c, a.label("GOAL NAME", SUB), 0);
        title = a.field(state == null ? g.title : state.getString("title"), "Job switch", 60, 1);
        a.add(c, title, 8);
        a.add(c, a.label("NOTIFICATION MESSAGE", SUB), 16);
        prompt = a.field(state == null ? g.prompt : state.getString("prompt"), "Did you prepare for your job switch?", 500, 2);
        a.add(c, prompt, 8);
        a.add(c, a.label("WHEN TO RESET", SUB), 18);
        LinearLayout mode = a.row();
        a.add(c, mode, 9);
        modeDaily = a.secondary("Daily goal", () -> choose(false));
        modeJournal = a.secondary("Each interval", () -> choose(true));
        a.flex(mode, modeDaily);
        a.gap(mode, 7);
        a.flex(mode, modeJournal);
        modeDetail = a.text("", 14, SUB, false);
        a.add(c, modeDetail, 10);
        choose(journal);

        LinearLayout timing = a.card(13);
        LinearLayout times = a.row();
        a.add(timing, times, 0);
        a.flex(times, a.label("FIRST ALERT", SUB));
        a.gap(times, 8);
        a.flex(times, a.label("LAST ALLOWED", SUB));
        LinearLayout buttons = a.row();
        a.add(timing, buttons, 7);
        firstButton = a.secondary(Goal.time(first), () -> time(true));
        lastButton = a.secondary(Goal.time(last), () -> time(false));
        a.flex(buttons, firstButton);
        a.gap(buttons, 8);
        a.flex(buttons, lastButton);
        a.add(timing, a.link("Use full day  ·  12 AM to 11:59 PM", () -> {
            first = 0;
            last = 1439;
            refreshTimes();
        }), 2);
        a.add(timing, a.label("REPEAT EVERY", SUB), 8);
        LinearLayout repeat = a.row();
        a.add(timing, repeat, 8);
        interval = a.field(state == null ? String.valueOf(g.every) : state.getString("every"), "60", 4, 1);
        interval.setInputType(InputType.TYPE_CLASS_NUMBER);
        a.put(repeat, interval, a.dp(93), WRAP, 0, 0);
        a.gap(repeat, 13);
        a.flex(repeat, a.text("minutes  ·  15 to 1440", 14, SUB, false));
        LinearLayout presets = a.row();
        a.add(timing, presets, 10);
        for (int m : new int[]{30, 60, 90, 120}) {
            if (m != 30) a.gap(presets, 5);
            TextView set = a.secondary(m == 60 ? "1h" : m == 120 ? "2h" : m + "m",
                    () -> interval.setText(String.valueOf(m)));
            a.pad(set, 2, 6);
            a.flex(presets, set);
        }
        a.add(timing, a.text("Alerts start at the first time and repeat through the last allowed minute. Use the same time for one daily alert.", 13, SUB, false), 12);
        a.add(timing, a.label("REMINDER DAYS", SUB), 18);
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
        pinned = a.check("Pin to lock screen", state == null ? g.pinned : state.getBoolean("pinned"));
        enabled = a.check("Active", state == null ? g.enabled : state.getBoolean("enabled"));
        a.add(options, pinned, 0);
        a.add(options, a.text("Pinned titles and status are visible when you enable the wallpaper. Keep names short to fit.", 14, SUB, false), 1);
        a.add(options, enabled, 8);
        a.add(options, a.text("Pause a goal to hide it and stop its reminders.", 14, SUB, false), 0);
        a.add(a.body, a.primary(g.id == 0 ? "Create goal" : "Save changes", this::save), 18);
        a.add(a.body, a.link("Cancel", this::close), 5);
        if (g.id != 0) a.add(a.body, a.button("Delete goal", 0, PINK, this::delete), 8);
    }

    private void style(TextView v, boolean chosen) {
        v.setBackground(a.shape(chosen ? MINT : RAISED, 0, 13));
        v.setTextColor(chosen ? INK : TEXT);
        v.setSelected(chosen);
    }
    private void choose(boolean value) {
        journal = value;
        style(modeDaily, !value);
        style(modeJournal, value);
        modeDetail.setText(value ? "Each alert opens a fresh check-in. Saving a note checks off just that interval."
                : "Remind me until I check it off. Start again the next scheduled day.");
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
        if (pinned.isChecked() && a.db.pinsExcept(goal.id) >= Goal.PIN_LIMIT) {
            a.toast("Unpin another goal first. Eight fit on the lock screen.");
            return;
        }
        goal.title = name;
        goal.prompt = message;
        goal.first = first;
        goal.last = last;
        goal.days = weekdays;
        goal.every = minutes;
        goal.journal = journal;
        goal.pinned = pinned.isChecked();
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
                || pinned.isChecked() != goal.pinned || enabled.isChecked() != goal.enabled;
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
        state.putBoolean("pinned", pinned.isChecked());
        state.putBoolean("enabled", enabled.isChecked());
        state.putBoolean("journal", journal);
    }
}
