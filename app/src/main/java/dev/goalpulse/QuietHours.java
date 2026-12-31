package dev.goalpulse;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Local clock minutes, inclusive start and exclusive end. A one-off is pinned to
 * its start date so a restart or a late alarm cannot turn it into a daily mute. */
final class QuietHours {
    static final int OFF=0, ONCE=1, DAILY=2;
    static final int DEFAULT_FROM=7*60, DEFAULT_UNTIL=9*60;
    final int mode, from, until;
    final LocalDate onceDate;

    QuietHours(int mode,int from,int until,LocalDate onceDate) {
        if (from<0 || from>=1440 || until<0 || until>=1440 || from==until)
            throw new IllegalArgumentException("Choose different start and end times.");
        this.mode=mode;
        this.from=from;
        this.until=until;
        this.onceDate=onceDate;
    }

    static QuietHours select(int mode,int from,int until,LocalDateTime now) {
        int minute=Goal.minute(now);
        LocalDate date=now.toLocalDate();
        if (from>until && minute<until) date=date.minusDays(1);
        if (from<until && minute>=until) date=date.plusDays(1);
        return new QuietHours(mode,from,until,date);
    }

    private LocalDateTime end(LocalDate date) {
        return date.plusDays(from>until?1:0).atStartOfDay().plusMinutes(until);
    }

    int modeAt(LocalDateTime now) {
        return mode==ONCE && !now.isBefore(end(onceDate)) ? OFF : mode;
    }

    boolean muted(LocalDateTime now) {
        if (mode==OFF) return false;
        if (mode==ONCE) return !now.isBefore(onceDate.atStartOfDay().plusMinutes(from))
                && now.isBefore(end(onceDate));
        int minute=Goal.minute(now);
        return from<until ? minute>=from && minute<until : minute>=from || minute<until;
    }

    LocalDateTime nextChange(LocalDateTime now) {
        if (modeAt(now)==OFF) return null;
        if (mode==ONCE) return muted(now)?end(onceDate):onceDate.atStartOfDay().plusMinutes(from);
        int boundary=muted(now)?until:from;
        LocalDateTime next=now.toLocalDate().atStartOfDay().plusMinutes(boundary);
        return next.isAfter(now)?next:next.plusDays(1);
    }

    // Existing cards should expire at the start even if Android delays the alarm.
    long limit(LocalDateTime now,long normalMillis) {
        LocalDateTime change=nextChange(now);
        if (change==null) return normalMillis;
        ZoneId zone=ZoneId.systemDefault();
        long millis=Duration.between(now.atZone(zone),change.atZone(zone)).toMillis();
        return Math.max(1L,Math.min(normalMillis,millis));
    }
}
