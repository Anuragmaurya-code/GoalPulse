package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** The checklist rolls at midnight. The original hourly report still closes at 10 PM. */
final class DayReport {
    static final LocalTime AT=DailyEntry.REVIEW, REAPPLY=LocalTime.of(9,0);
    static final int UNLOGGED=-1;
    final LocalDateTime at;
    final String goal;
    final DailyEntry yesterday, today;
    final boolean hourly;
    final int productive, personal, wasted, unlogged, percent;
    final int[] hours;

    DayReport(FocusDay day, LocalDateTime now, DailyEntry yesterday, DailyEntry today, boolean hourly) {
        at=cutoff(now);
        if (!day.date.equals(at.toLocalDate()) || day.hour!=at.getHour()
                || !today.date.equals(now.toLocalDate()) || !yesterday.date.equals(today.date.minusDays(1)))
            throw new IllegalArgumentException("Report dates do not match");
        this.yesterday=yesterday;
        this.today=today;
        this.hourly=hourly;
        goal=hourly?day.goal:"Daily goals";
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
