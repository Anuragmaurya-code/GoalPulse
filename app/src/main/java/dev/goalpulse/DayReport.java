package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** The 10 PM report and the following 9 AM refresh share one note-free snapshot. */
final class DayReport {
    static final LocalTime AT=LocalTime.of(22,0), REAPPLY=LocalTime.of(9,0);
    static final int UNLOGGED=-1;
    final LocalDateTime at;
    final String goal;
    final int productive, personal, wasted, unlogged, percent;
    final int[] hours;

    DayReport(FocusDay day, LocalDateTime at) {
        this(at,day.goal,slots(day));
    }

    private static int[] slots(FocusDay day) {
        int[] entries=new int[day.due];
        for(int i=0;i<entries.length;i++) {
            FocusDay.Log log=day.entries[i+FocusDay.FIRST];
            entries[i]=log==null?UNLOGGED:log.productive()?FocusDay.PRODUCTIVE:log.activity;
        }
        return entries;
    }

    private DayReport(LocalDateTime at,String goal,int[] hours) {
        this.at=at;
        this.goal=goal;
        this.hours=hours;
        int work=0,off=0,lost=0;
        for (int h:hours) {
            switch(h) {
                case FocusDay.PRODUCTIVE: work++; break;
                case FocusDay.PERSONAL: off++; break;
                case FocusDay.WASTED: lost++; break;
                case UNLOGGED: break;
                default: throw new IllegalArgumentException("Invalid report category");
            }
        }
        productive=work;
        personal=off;
        wasted=lost;
        unlogged=hours.length-work-off-lost;
        percent=hours.length==0?0:Math.round(100f*work/hours.length);
    }

    // Save the displayed fields only, so a later edit or rename cannot rewrite last night.
    String snapshot() {
        StringBuilder data=new StringBuilder();
        for (int h:hours) data.append((char)('0'+h+1));
        return at+"\n"+data+"\n"+goal;
    }

    static DayReport restore(String snapshot,LocalDate expected) {
        try {
            String[] fields=snapshot.split("\n",3);
            if (fields.length!=3) return null;
            LocalDateTime at=LocalDateTime.parse(fields[0]);
            if (!at.toLocalDate().equals(expected) || at.toLocalTime().isBefore(AT)
                    || fields[1].length()!=at.getHour()-FocusDay.FIRST+1) return null;
            int[] values=new int[fields[1].length()];
            for (int i=0;i<values.length;i++) values[i]=fields[1].charAt(i)-'0'-1;
            return new DayReport(at,fields[2],values);
        } catch (java.time.DateTimeException | IllegalArgumentException invalid) {
            return null;
        }
    }

    static LocalDate firstDate(LocalDateTime enabled) {
        return enabled.toLocalTime().isBefore(AT)?enabled.toLocalDate():enabled.toLocalDate().plusDays(1);
    }

    static LocalDate latestDate(LocalDateTime now) {
        return now.toLocalTime().isBefore(AT)?now.toLocalDate().minusDays(1):now.toLocalDate();
    }

    /** Both markers refer to the evening's date. A delayed wake applies only the newest due slot. */
    static LocalDateTime due(LocalDateTime now,String first,String last,String reapplied) {
        if (first.isEmpty()) return null;
        LocalDate date=latestDate(now);
        if (date.isBefore(LocalDate.parse(first))) return null;
        LocalDateTime morning=date.plusDays(1).atTime(REAPPLY);
        if (!now.isBefore(morning)) {
            if (!last.isEmpty() && date.isBefore(LocalDate.parse(last))) return null;
            return reapplied.isEmpty() || date.isAfter(LocalDate.parse(reapplied)) ? morning : null;
        }
        return last.isEmpty() || date.isAfter(LocalDate.parse(last)) ? date.atTime(AT) : null;
    }
}
