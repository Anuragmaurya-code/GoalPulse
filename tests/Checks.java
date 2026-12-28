package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** No Android runtime, package manager or network required. */
public class Checks {
    private static final LocalDate MON = LocalDate.of(2026, 12, 28);
    private static int checks;
    static LocalDateTime at(int hour, int minute) { return MON.atTime(hour, minute); }
    static void eq(Object actual, Object expected) {
        if (!Objects.equals(actual, expected)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
        checks++;
    }
    static List<Integer> day(Goal g, boolean tickOnFirst) {
        List<Integer> delivered = new ArrayList<>();
        String completed = "";
        for (int i = 0; i < 1440; i++) {
            LocalDateTime time = MON.atStartOfDay().plusMinutes(i);
            if (g.shouldNotify(time, completed.equals(g.key(time)))) {
                delivered.add(i);
                if (tickOnFirst && delivered.size() == 1) completed = g.key(time);
                g.sentThrough = g.latest(time);
                eq(g.shouldNotify(time, false), false);
            }
        }
        return delivered;
    }
    public static void main(String[] args) {
        Goal daily = Goal.sample(false), journal = Goal.sample(true);
        eq(daily.next(at(6,59), false), at(7,0));
        eq(daily.next(at(7,0), false), at(8,0));
        eq(journal.next(at(7,59), true), at(8,0));
        eq(daily.next(at(7,15), true), at(7,0).plusDays(1));
        eq(daily.next(at(22,59), false), at(23,0));
        eq(daily.next(at(23,0), false), at(7,0).plusDays(1));
        eq(daily.shouldNotify(at(6,59), false), false);
        eq(daily.shouldNotify(at(7,0), true), false);
        eq(daily.shouldNotify(at(23,0), false), true);
        eq(daily.shouldNotify(at(23,1), false), false);
        eq(daily.key(at(7,0)), daily.key(at(22,59)));
        eq(daily.key(at(23,59)).equals(daily.key(at(0,0).plusDays(1))), false);
        eq(journal.key(at(7,0)), journal.key(at(7,59)));
        eq(journal.key(at(7,59)).equals(journal.key(at(8,0))), false);
        eq(day(daily, false).size(), 17);
        eq(day(Goal.sample(false), true), Arrays.asList(420));
        eq(day(journal, true).size(), 17);
        Goal allDay = new Goal();
        allDay.first = 0;
        allDay.last = 1439;
        eq(day(allDay, false).size(), 24);
        eq(allDay.next(at(23,59), false), at(0,0).plusDays(1));

        Goal odd = new Goal();
        odd.first = 427;
        odd.last = 584;
        odd.every = 45;
        eq(day(odd, false), Arrays.asList(427, 472, 517, 562));
        odd.days = 1;
        eq(odd.next(at(11,0), false), at(7,7).plusWeeks(1));
        eq(odd.next(at(6,0).plusDays(1), false), at(7,7).plusWeeks(1));
        eq(odd.active(MON.plusDays(1)), false);
        odd.enabled = false;
        eq(odd.next(at(8,0), false), null);
        eq(odd.shouldNotify(at(8,0), false), false);
        Goal once = new Goal();
        once.first = once.last = 780;
        eq(day(once, false), Arrays.asList(780));

        Goal late = new Goal();
        late.sentThrough = Goal.stamp(at(8,0));
        eq(late.shouldNotify(at(11,34), false), true);
        eq(late.latest(at(11,34)), Goal.stamp(at(11,0)));
        late.sentThrough = late.latest(at(11,34));
        eq(late.shouldNotify(at(11,35), false), false);
        eq(late.next(at(11,35), false), at(12,0));
        eq(late.shouldNotify(at(12,0), false), true);

        // Verify every minute against independently enumerated daily times.
        for (int interval : new int[]{15, 16, 30, 45, 60, 90, 120, 187, 1440}) {
            Goal g = new Goal();
            g.first = 87; g.last = 1379; g.every = interval;
            List<Integer> slots = new ArrayList<>();
            for (int i = g.first; i <= g.last; i += interval) slots.add(i);
            for (int i = 0; i < 1440; i++) {
                LocalDateTime now = MON.atStartOfDay().plusMinutes(i);
                int previous = -1, expected = 1440 + g.first;
                for (int t : slots) {
                    if (t <= i) previous = t;
                    else { expected = t; break; }
                }
                eq(g.slot(now), previous);
                eq(g.next(now,false), MON.atStartOfDay().plusMinutes(expected));
            }
        }
        Board board = new Board(at(8,0), 0, 0);
        Board same = new Board(at(8,20), 0, 0);
        Board hour = new Board(at(9,0), 0, 0);
        eq(board.signature(), same.signature());
        eq(board.signature().equals(hour.signature()), false);
        board.rows.add(new Board.Row("A", "Daily goal", false));
        same.rows.add(new Board.Row("A", "Daily goal", true));
        eq(board.signature().equals(same.signature()), false);
        System.out.println("PASS  " + checks + " assertions");
    }
}
