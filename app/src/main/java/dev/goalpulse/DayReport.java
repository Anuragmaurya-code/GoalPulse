package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** A frozen, note-free snapshot. Each check-in describes one preceding hour. */
final class DayReport {
    static final LocalTime AT=LocalTime.of(22,0);
    static final int UNLOGGED=-1;
    final LocalDateTime at;
    final String goal;
    final int productive, personal, wasted, unlogged, percent;
    final int[] hours;

    DayReport(FocusDay day, LocalDateTime at) {
        this.at=at;
        goal=day.goal;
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

    static LocalDate firstDate(LocalDateTime enabled) {
        return enabled.toLocalTime().isBefore(AT)?enabled.toLocalDate():enabled.toLocalDate().plusDays(1);
    }

    static LocalDate latestDate(LocalDateTime now) {
        return now.toLocalTime().isBefore(AT)?now.toLocalDate().minusDays(1):now.toLocalDate();
    }

    static LocalDateTime due(LocalDateTime now,String first,String last) {
        if (first.isEmpty()) return null;
        LocalDate date=latestDate(now);
        if (date.isBefore(LocalDate.parse(first)) || (!last.isEmpty() && !date.isAfter(LocalDate.parse(last))))
            return null;
        return date.atTime(AT);
    }
}
