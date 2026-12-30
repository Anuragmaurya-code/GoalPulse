package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** A report always compares one calendar day's plan and outcome with the next goal. */
final class DayReport {
    static final LocalTime AT=DailyEntry.REVIEW, REAPPLY=LocalTime.of(9,0);
    static final int UNLOGGED=-1;
    final LocalDateTime at;
    final String goal, planned, completed, nextGoal;
    final boolean evening, hourly;
    final int productive, personal, wasted, unlogged, percent;
    final int[] hours;

    DayReport(FocusDay day, LocalDateTime now, DailyEntry previous, DailyEntry next, boolean hourly) {
        at=cutoff(now);
        if (!day.date.equals(previous.date) || !day.date.equals(at.toLocalDate())
                || !next.date.equals(day.date.plusDays(1)) || day.hour!=at.getHour())
            throw new IllegalArgumentException("Report dates do not match");
        evening=now.toLocalDate().equals(day.date);
        this.hourly=hourly;
        goal=hourly?day.goal:"Daily goals";
        planned=previous.goal;
        completed=previous.completed;
        nextGoal=next.goal;
        productive=day.productive;
        personal=day.personal;
        wasted=day.wasted;
        unlogged=day.open;
        percent=day.due==0?0:Math.round(100f*productive/day.due);
        hours=new int[day.due];
        for(int i=0;i<hours.length;i++) {
            FocusDay.Log log=day.entries[i+FocusDay.FIRST];
            hours[i]=log==null?UNLOGGED:log.productive()?FocusDay.PRODUCTIVE:log.activity;
        }
    }

    static LocalDateTime cutoff(LocalDateTime now) {
        LocalDate day=DailyEntry.latest(now);
        return day.atTime(day.equals(now.toLocalDate())?now.getHour():FocusDay.LAST,0);
    }

    static LocalDateTime slot(LocalDateTime now) {
        LocalTime time=now.toLocalTime();
        return now.toLocalDate().atTime(!time.isBefore(AT)?AT:
                !time.isBefore(REAPPLY)?REAPPLY:LocalTime.MIDNIGHT);
    }

    static LocalDateTime next(LocalDateTime now) {
        return now.toLocalTime().isBefore(REAPPLY)?now.toLocalDate().atTime(REAPPLY):DailyEntry.next(now);
    }
}
