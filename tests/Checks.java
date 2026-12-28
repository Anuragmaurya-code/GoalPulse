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
    static FocusDay.Log entry(int hour,int activity) {
        return new FocusDay.Log(MON,hour,activity,"Job switch","practice");
    }
    static void checkFocus() {
        eq(FocusDay.time(17),"5 PM");
        eq(FocusDay.range(12),"11 AM – 12 PM");
        eq(FocusDay.range(17),"4 PM – 5 PM");
        eq(FocusDay.available(MON,17,at(20,0)),true);
        eq(FocusDay.available(MON,21,at(20,0)),false);
        eq(FocusDay.available(MON,17,at(0,0).plusDays(1)),false);
        eq(FocusDay.available(MON,23,at(23,59)),true);
        eq(FocusDay.available(MON,6,at(11,40)),false);
        eq(FocusDay.next(at(6,59)),at(7,0));
        eq(FocusDay.next(at(7,0)),at(8,0));
        eq(FocusDay.next(at(22,15)),at(23,0));
        eq(FocusDay.next(at(23,0)),at(0,0).plusDays(1));
        List<FocusDay.Log> saved=new ArrayList<>();
        FocusDay now=new FocusDay(at(20,2),"Job switch",saved);
        eq(now.due,14); eq(now.missed,13); eq(now.open,14);
        saved.add(entry(17,0));
        now=new FocusDay(at(20,3),"Job switch",saved);
        eq(now.missed,12); eq(now.pending,true); eq(now.entries[20],null);
        eq(now.productive,1); eq(now.latestOpen(),20);
        saved.add(entry(20,5)); saved.add(entry(18,6));
        now=new FocusDay(at(20,7),"Job switch",saved);
        eq(now.personal,1); eq(now.wasted,1); eq(now.missed,11);
        eq(now.latestOpen(),19); eq(now.logged,3); eq(now.pending,false);
        FocusDay nextDay=new FocusDay(at(0,0).plusDays(1),"Other",saved);
        eq(nextDay.due,0); eq(nextDay.open,0); eq(nextDay.logged,0);
        boolean invalid=false;
        try { entry(17,-1); } catch(IllegalArgumentException ex) { invalid=true; }
        eq(invalid,true);
        java.util.Set<Integer> moods=new java.util.HashSet<>();
        for(int h=0;h<24;h++) {
            LocalDateTime t=at(h,13);
            for(int kind=-1;kind<7;kind++) {
                saved.clear();
                if (kind>=0) for(int j=7;j<=h;j++) saved.add(entry(j,kind));
                FocusDay d=new FocusDay(t,"Secret goal",saved);
                eq(d.logged+d.open,d.due);
                eq(d.missed+(d.pending?1:0),d.open);
                eq(d.productive+d.personal+d.wasted,d.logged);
                eq(d.due,Math.max(0,h-6));
                eq(d.mood>=0 && d.mood<12,true);
                if (d.pending) eq(Doom.progressMood(d)!=d.mood,true);
                else eq(Doom.progressMood(d),d.mood);
                moods.add(d.mood);
                WidgetState widget=WidgetState.focus(d,false,WidgetStyle.DOOM);
                eq(widget.description().contains("Secret goal"),false);
                eq(widget.nextVisualUpdate(t),FocusDay.next(t));
                eq(widget.remaining,d.open);
                if(h>=7) eq(Doom.prompt(d).contains(FocusDay.range(h)),true);
            }
        }
        moods.add(new FocusDay(at(8,10),"Job",Arrays.asList(entry(7,6))).mood);
        eq(moods.size(),12);
        eq(new FocusDay(at(23,10),"Job",Arrays.asList(entry(7,0),entry(8,0),entry(15,1))).top,"DSA");
    }

    public static void main(String[] args) {
        checkFocus();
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
        Goal job = Goal.sample(false), log = Goal.sample(true);
        job.id = 1; log.id = 2;
        Goal paused = Goal.sample(false), weekends = Goal.sample(false);
        paused.id = 3; paused.enabled = false;
        weekends.id = 4; weekends.days = 96;
        List<Goal> today = Arrays.asList(job,log,paused,weekends);
        LocalDateTime start = at(8,15);
        java.util.Map<String,Long> marks = new java.util.HashMap<>();
        java.util.function.Function<LocalDateTime,WidgetState> state = t -> WidgetState.read(today, t,
                goal -> marks.getOrDefault(goal.id + ":" + goal.key(t), -1L), true);
        long timestamp = start.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        WidgetState two = state.apply(start);
        eq(two.total,2);
        eq(two.remaining,2);
        eq(two.headline,"2 left");
        eq(two.face < WidgetState.CALM,true);
        eq(two.face,state.apply(at(8,35)).face);
        eq(two.featured != state.apply(at(9,0)).featured, true);
        eq(two.nextVisualUpdate(start),at(9,0));
        marks.put("1:" + job.key(start),timestamp);
        WidgetState one = state.apply(start);
        eq(one.remaining,1);
        eq(one.featured,log.id);
        eq(one.headline,"1 left");
        eq(one.detail,log.title);
        eq(one.face != two.face,true);
        WidgetState privateMode = WidgetState.read(today, start, g -> -1L, false);
        eq(privateMode.description().contains(job.title), false);
        eq(privateMode.description().contains(log.title), false);
        eq(privateMode.remaining,2);
        marks.put("2:" + log.key(start),timestamp);
        WidgetState done = state.apply(start);
        eq(done.remaining,0);
        eq(done.face,WidgetState.VICTORY);
        eq(done.headline,"All done");
        eq(done.detail,"2 of 2 complete");
        eq(done.nextVisualUpdate(start),at(9,0));
        eq(state.apply(at(8,59)).remaining,0);
        eq(state.apply(at(9,0)).remaining,1);
        eq(state.apply(at(9,0)).detail,log.title);
        eq(state.apply(start.plusDays(1)).remaining,2);
        marks.remove("1:" + job.key(start));
        eq(state.apply(start).remaining,1);
        eq(state.apply(start).detail,job.title);
        WidgetState rest = WidgetState.read(Arrays.asList(job), at(10,1), g -> timestamp,true);
        eq(rest.remaining,0);
        eq(rest.face,WidgetState.CALM);
        eq(rest.nextVisualUpdate(at(10,1)),at(0,0).plusDays(1));
        eq(WidgetState.read(Arrays.asList(paused,weekends),start,g -> -1L,true).headline,"Rest day");
        eq(WidgetState.read(new ArrayList<>(),start,g -> -1L,true).headline,"No goals");
        List<Goal> many = new ArrayList<>();
        for (int i=0;i<124;i++) { Goal g = Goal.sample(false); g.id=i+1; many.add(g); }
        eq(WidgetState.read(many,start,g->g.id==2?timestamp:-1L,true).headline,"123 left");

        // At the default schedule every pending expression appears, with no immediate repeat.
        for (int day=0;day<365;day++) {
            java.util.Set<Integer> allFaces = new java.util.HashSet<>();
            int previous = -1;
            for(int hour=7;hour<=23;hour++) {
                LocalDateTime t = at(hour,0).plusDays(day);
                WidgetState snapshot = WidgetState.read(Arrays.asList(job,log),t,g->-1L,true);
                eq(snapshot.remaining,2);
                eq(snapshot.face>=0 && snapshot.face < WidgetState.CALM,true);
                eq(snapshot.face != previous,true);
                previous = snapshot.face;
                allFaces.add(previous);
            }
            eq(allFaces.size(),14);
        }
        eq(WidgetStyle.from(null),WidgetStyle.DOOM);
        eq(WidgetStyle.from("old_style"),WidgetStyle.DOOM);
        for (WidgetStyle style : WidgetStyle.values()) {
            eq(WidgetStyle.from(style.name()),style);
            java.util.Set<String> messages=new java.util.HashSet<>();
            for (int f=0;f<WidgetState.CALM;f++) {
                String message=style.message(f);
                eq(message.trim().length()>0,true);
                eq(message.startsWith("“"),style==WidgetStyle.KANYE);
                messages.add(message);
            }
            eq(messages.size(),14);
            eq(two.styled(style).remaining,2);
            eq(one.styled(style).featured,log.id);
            eq(one.styled(style).detail,log.title);
            eq(done.styled(style).remaining,0);
            eq(done.styled(style).message,"");
            eq(rest.styled(style).message,"");
            eq(privateMode.styled(style).detail,"");
            eq(privateMode.styled(style).description().contains(job.title),false);
            eq(privateMode.styled(style).description().contains(log.title),false);
            eq(privateMode.styled(style).description().contains(privateMode.styled(style).message),true);
        }
        System.out.println("PASS  " + checks + " assertions");
    }
}
