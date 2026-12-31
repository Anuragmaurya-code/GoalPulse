package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** An unfinished date, or a short practice session with its own identity and no journal entry. */
final class ReviewPrompt {
    static final long TEST_MILLIS=5*60_000L;
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH);
    final LocalDate day;
    final long testUntil;

    private ReviewPrompt(LocalDate day,long testUntil) {
        this.day=day;
        this.testUntil=testUntil;
    }

    static ReviewPrompt pending(LocalDate day) {
        return day==null ? null : new ReviewPrompt(day,0);
    }

    private static long millis(LocalDateTime now) {
        return now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    static ReviewPrompt startTest(LocalDateTime now,QuietHours quiet) {
        if (quiet.muted(now)) return null;
        return new ReviewPrompt(now.toLocalDate(),millis(now)+quiet.limit(now,TEST_MILLIS));
    }

    static ReviewPrompt activeTest(LocalDateTime now,QuietHours quiet,long until) {
        if (until==0 || quiet.muted(now)) return null;
        long left=until-millis(now);
        // A clock change must never extend a test beyond five minutes.
        return left<=0 || left>TEST_MILLIS ? null : new ReviewPrompt(now.toLocalDate(),until);
    }

    boolean testing() { return testUntil!=0; }
    String key() { return testing() ? "test/"+testUntil : day.toString(); }

    long timeout(LocalDateTime now,QuietHours quiet) {
        if (testing()) return quiet.limit(now,Math.max(1L,testUntil-millis(now)));
        return quiet.nextChange(now)==null ? 0 : quiet.limit(now,86400000L);
    }

    String title(LocalDate today) {
        if (testing()) return "Test · Evening check-in";
        return day.equals(today) ? "How did today go?" : "Finish your "+day.format(DATE)+" check-in";
    }

    String detail(LocalDate today) {
        if (testing()) return "Tap to try both fields. Your journal stays unchanged.";
        return day.equals(today) ? "Write what you completed and set tomorrow’s goal."
                : "What did you complete on "+day.format(DATE)+"? Set your goal for "+day.plusDays(1).format(DATE)+".";
    }
}
