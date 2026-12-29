package dev.goalpulse;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One five-minute window can make at most one sound, even after a delayed wake. */
final class FocusReminder {
    static final int MINUTES = 5;
    static final int SLOTS = 60 / MINUTES;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a",Locale.ENGLISH);

    final FocusDay day;
    final LocalDateTime next;
    final int slot, firstSlot, attempt;
    final boolean ongoing, report, alert;

    FocusReminder(LocalDateTime now, FocusDay day, boolean repeat, String previousHour,
                  int previousSlot, int startSlot) {
        this.day = day;
        boolean newHour = !day.stamp().equals(previousHour);
        slot = now.getMinute() / MINUTES;
        report = day.hour == FocusDay.LAST;
        ongoing = day.pending && repeat;
        // A first launch at 5:35 deserves the usual friendly opening.
        firstSlot = newHour ? slot : Math.min(startSlot, slot);
        attempt = ongoing ? slot - firstSlot : 0;
        alert = newHour ? day.pending || report : ongoing && slot > previousSlot;
        // Recompute from the clock, never replay a backlog or let a retry spill
        // into the following hour. Midnight is also a wake-up to clear the report.
        next = ongoing && slot + 1 < SLOTS
                ? now.withMinute((slot + 1) * MINUTES).withSecond(0).withNano(0)
                : FocusDay.next(now);
    }

    int face() {
        return attempt > 0 ? Doom.retryFace(attempt) : day.mood;
    }

    String title() {
        if (attempt > 0) return Doom.retryTitle(day,attempt);
        return report ? "11 PM · Your day in review" : Doom.ALERTS[day.mood];
    }

    String body() {
        if (attempt > 0) return "Log " + FocusDay.time(day.hour) + " · " + day.goal;
        if (report) return day.goal + " · " + day.productive + " productive · " + day.missed + " missed";
        return day.goal + " · " + FocusDay.range(day.hour);
    }

    String expanded() {
        if (attempt > 0) {
            String detail = report ? "Your day in review\n" + day.report()
                    : "Choose what you did. A note is optional.";
            return day.goal + " · " + FocusDay.range(day.hour) + "\n" + detail;
        }
        return report ? day.goal + "\n" + day.report() : Doom.prompt(day);
    }

    String nextLabel() {
        if (next.getHour() == day.hour) return "Next reminder at " + next.format(TIME);
        if (next.getHour() == 0) return "New day at midnight";
        return "Next check-in at " + FocusDay.time(next.getHour());
    }
}
