package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Goals are keyed by the day they belong to, even when written the night before. */
final class DailyEntry {
    static final LocalTime REVIEW = LocalTime.of(22,0);
    static final int GOAL_LIMIT = 2000, RESULT_LIMIT = 400;
    final LocalDate date;
    final String goal, completed;
    final Checklist tasks;
    final long revision;

    DailyEntry(LocalDate date, String goal, String completed) {
        this(date,goal,completed,"",0,0);
    }

    DailyEntry(LocalDate date,String goal,String completed,String marks,int current,long revision) {
        this.date = date;
        this.revision=revision;
        this.goal = clean(goal);
        this.completed = clean(completed);
        tasks=new Checklist(this.goal,marks,current);
    }

    boolean accepts(LocalDate today,long version,int item) {
        return date.equals(today) && revision==version && item>=0 && tasks.current==item;
    }

    static String clean(String text) {
        if (text == null || text.replaceAll("[\\p{Z}\\s\\p{Cf}]","").isEmpty()) return "";
        return text.trim();
    }

    static LocalDate latest(LocalDateTime now) {
        return now.toLocalTime().isBefore(REVIEW) ? now.toLocalDate().minusDays(1) : now.toLocalDate();
    }

    static LocalDateTime next(LocalDateTime now) {
        return now.toLocalTime().isBefore(REVIEW) ? now.toLocalDate().atTime(REVIEW)
                : now.toLocalDate().plusDays(1).atStartOfDay();
    }

    boolean reviewedWith(DailyEntry next) {
        return next.date.equals(date.plusDays(1)) && !completed.isEmpty() && !next.goal.isEmpty();
    }
}
