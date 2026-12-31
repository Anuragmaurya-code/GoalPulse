package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** All schedules follow local wall time. Each date owns its own inclusive range. */
final class Goal {
    static final int ALL = 127;
    static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    int id;
    String title = "", prompt = "";
    int first = 420, last = 1380, every = 60, days = ALL;
    boolean enabled = true, journal;
    long sentThrough = Long.MIN_VALUE;

    static Goal sample(boolean journal) {
        Goal g = new Goal();
        g.journal = journal;
        g.title = journal ? "Hourly journal" : "Job switch";
        g.prompt = journal ? "What did you do in the last hour?" : "Did you prepare for your job switch?";
        return g;
    }

    boolean active(LocalDate date) {
        return enabled && (days & (1 << (date.getDayOfWeek().getValue() - 1))) != 0;
    }

    static int minute(LocalDateTime time) { return time.getHour() * 60 + time.getMinute(); }
    static long stamp(LocalDateTime time) { return time.toLocalDate().toEpochDay() * 1440 + minute(time); }

    int slot(LocalDateTime now) {
        int cur = minute(now);
        if (!active(now.toLocalDate()) || cur < first) return -1;
        return first + (Math.min(cur, last) - first) / every * every;
    }

    // A daily tick lasts through midnight. A journal tick belongs to only one interval.
    String key(LocalDateTime now) {
        return now.toLocalDate().toString() + (journal ? "/" + slot(now) : "");
    }

    long latest(LocalDateTime now) {
        int s = slot(now);
        return s < 0 ? Long.MIN_VALUE : stamp(now) - minute(now) + s;
    }

    boolean shouldNotify(LocalDateTime now, boolean done) {
        return !done && minute(now) <= last && latest(now) > sentThrough;
    }

    // A late alarm must not resurrect a slot that was due during quiet hours.
    boolean shouldNotify(LocalDateTime now,boolean done,QuietHours quiet) {
        return !quiet.muted(now) && shouldNotify(now,done)
                && !quiet.muted(now.toLocalDate().atStartOfDay().plusMinutes(slot(now)));
    }

    /** Skip the backlog after a late wake. The next reminder stays anchored to first. */
    LocalDateTime next(LocalDateTime now, boolean done) {
        return next(now,done,null);
    }

    LocalDateTime next(LocalDateTime now,boolean done,QuietHours quiet) {
        if (!enabled || days == 0) return null;
        // A one-off mute may skip the next occurrence of a weekly goal.
        int horizon=quiet!=null && quiet.modeAt(now)==QuietHours.ONCE ? 14 : 7;
        for (int offset = 0; offset <= horizon; offset++) {
            LocalDate d = now.toLocalDate().plusDays(offset);
            if (!active(d) || (offset == 0 && done && !journal)) continue;
            int m = first;
            if (offset == 0 && minute(now) >= first) {
                m += ((minute(now) - first) / every + 1) * every;
            }
            for (;m<=last;m+=every) {
                LocalDateTime candidate=d.atStartOfDay().plusMinutes(m);
                if (quiet==null || !quiet.muted(candidate)) return candidate;
            }
        }
        return null;
    }

    String cadence() {
        if (first == last) return "Once";
        if (every == 60) return "Hourly";
        if (every % 60 == 0) return "Every " + (every / 60) + "h";
        return "Every " + every + " min";
    }

    static String time(int minute) {
        return java.time.LocalTime.of(minute / 60, minute % 60).format(CLOCK);
    }

    String window() {
        return time(first) + (first == last ? "" : " – " + time(last));
    }
}
