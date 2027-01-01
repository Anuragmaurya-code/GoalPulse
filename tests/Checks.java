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

    static FocusReminder reminder(LocalDateTime now,List<FocusDay.Log> saved,boolean repeat,FocusReminder last) {
        FocusDay day=new FocusDay(now,"Job switch",saved);
        return new FocusReminder(now,day,repeat,last==null?"":last.day.stamp(),
                last==null?0:last.slot,last==null?0:last.firstSlot,Companion.DOOM);
    }

    static void checkReviewPrompts() {
        LocalDateTime ten=at(22,0);
        QuietHours off=QuietHours.select(QuietHours.OFF,420,540,ten);
        QuietHours night=QuietHours.select(QuietHours.DAILY,1320,540,ten);
        ReviewPrompt due=ReviewPrompt.pending(MON);
        eq(ReviewPrompt.pending(null),null);
        eq(due.testing(),false);
        eq(due.key(),MON.toString());
        eq(due.timeout(ten,off),0L);
        eq(due.timeout(ten.minusMinutes(2),night),120000L);
        eq(due.title(MON.plusDays(1)).contains("28 Dec"),true);
        eq(due.detail(MON.plusDays(1)).contains("29 Dec"),true);
        eq(due.key().equals(ReviewPrompt.pending(MON.plusDays(1)).key()),false);

        ReviewPrompt test=ReviewPrompt.startTest(ten,off);
        eq(test.testing(),true);
        eq(test.timeout(ten,off),300000L);
        eq(test.key().equals(due.key()),false);
        eq(ReviewPrompt.activeTest(ten,off,0),null);
        eq(ReviewPrompt.activeTest(ten.minusSeconds(1),off,test.testUntil),null);
        eq(ReviewPrompt.activeTest(ten,night,test.testUntil),null);
        eq(ReviewPrompt.startTest(ten,night),null);
        eq(ReviewPrompt.startTest(ten.plusSeconds(1),off).key().equals(test.key()),false);
        for (int i=0;i<300;i++) {
            LocalDateTime now=ten.plusSeconds(i);
            ReviewPrompt retry=ReviewPrompt.activeTest(now,off,test.testUntil);
            eq(retry.key(),test.key());
            eq(retry.timeout(now,off),300000L-i*1000L);
        }
        eq(ReviewPrompt.activeTest(ten.plusMinutes(5),off,test.testUntil),null);
        ReviewPrompt nearMute=ReviewPrompt.startTest(ten.minusMinutes(1),night);
        eq(nearMute.timeout(ten.minusSeconds(1),night),1000L);
        eq(ReviewPrompt.activeTest(ten,off,nearMute.testUntil),null);
        ReviewPrompt late=ReviewPrompt.startTest(at(23,59),off);
        eq(ReviewPrompt.activeTest(at(0,1).plusDays(1),off,late.testUntil).key(),late.key());
    }

    static void checkQuietHours() {
        QuietHours off=QuietHours.select(QuietHours.OFF,QuietHours.DEFAULT_FROM,QuietHours.DEFAULT_UNTIL,at(8,0));
        eq(off.from,420); eq(off.until,540);
        eq(off.muted(at(7,0)),false);
        eq(off.nextChange(at(7,0)),null);
        eq(off.limit(at(6,59),180000),180000L);
        QuietHours daily=QuietHours.select(QuietHours.DAILY,420,540,at(12,30));
        eq(daily.nextChange(at(6,59)),at(7,0));
        eq(daily.nextChange(at(7,0)),at(9,0));
        eq(daily.nextChange(at(9,0)),at(7,0).plusDays(1));
        eq(daily.limit(at(6,59),180000),60000L);
        eq(daily.muted(at(7,0).minusNanos(1)),false);
        eq(daily.muted(at(9,0).minusNanos(1)),true);
        eq(daily.muted(at(9,0)),false);
        QuietHours once=QuietHours.select(QuietHours.ONCE,420,540,at(23,0));
        eq(once.nextChange(at(23,0)),at(7,0).plusDays(1));
        eq(once.muted(at(7,0)),false);
        eq(once.muted(at(7,0).plusDays(1)),true);
        eq(once.modeAt(at(9,0).plusDays(1)),QuietHours.OFF);
        eq(once.nextChange(at(9,0).plusDays(1)),null);
        eq(once.muted(at(7,0).plusDays(2)),false);
        eq(QuietHours.select(QuietHours.ONCE,420,540,at(8,23)).muted(at(8,23)),true);
        QuietHours night=QuietHours.select(QuietHours.ONCE,22*60+15,6*60+35,at(2,30));
        eq(night.onceDate,MON.minusDays(1));
        eq(night.muted(at(22,15).minusDays(1)),true);
        eq(night.nextChange(at(2,30)),at(6,35));
        eq(night.muted(at(6,35)),false);
        eq(night.muted(at(22,15)),false);
        boolean rejected=false;
        try { QuietHours.select(QuietHours.ONCE,420,420,at(8,0)); }
        catch (IllegalArgumentException expected) { rejected=true; }
        eq(rejected,true);

        // Check every minute, including a midnight boundary and a one-minute window.
        for (int[] times:new int[][]{{420,540},{0,1},{1439,0},{1280,366},{380,379},{468,562}}) {
            int from=times[0],until=times[1];
            QuietHours q=QuietHours.select(QuietHours.DAILY,from,until,at(0,0));
            for (int i=0;i<1440;i++) {
                LocalDateTime now=at(0,0).plusMinutes(i).plusSeconds(28);
                boolean expected=Math.floorMod(i-from,1440)<Math.floorMod(until-from,1440);
                eq(q.muted(now),expected);
                LocalDateTime boundary=q.nextChange(now);
                eq(boundary.isAfter(now),true);
                eq(q.muted(boundary.minusNanos(1)),expected);
                eq(q.muted(boundary),!expected);
            }
        }

        Goal g=Goal.sample(true);
        g.first=450; g.last=900;
        eq(g.next(at(6,59),false,daily),at(9,30));
        eq(g.shouldNotify(at(8,30),false,daily),false);
        eq(g.shouldNotify(at(9,0),false,daily),false); // delayed 8:30 delivery
        eq(g.shouldNotify(at(9,30),false,daily),true);
        eq(g.shouldNotify(at(9,30),true,daily),false);
        g.days=1; g.first=420; g.last=420;
        eq(g.next(at(6,0),false,daily),null);
        eq(g.next(at(6,0),false,off),at(7,0));
        eq(g.next(at(8,0),false,QuietHours.select(QuietHours.ONCE,420,540,at(8,0))),at(7,0).plusDays(7));
        for (boolean repeat:new boolean[]{false,true}) {
            List<FocusDay.Log> saved=new ArrayList<>();
            FocusReminder previous=null;
            int sounds=0;
            for (int minute=420;minute<600;minute++) {
                LocalDateTime now=at(0,0).plusMinutes(minute);
                if (!daily.muted(now)) {
                    FocusReminder active=reminder(now,saved,repeat,previous);
                    if (minute==540) {
                        eq(active.alert,true); eq(active.attempt,0);
                        eq(active.day.missed,2);
                        eq(active.day.hour,9);
                    }
                    if (active.alert) sounds++;
                    previous=active;
                }
            }
            eq(sounds,repeat?12:1);
            eq(FocusDay.available(MON,7,at(9,0)),true);
        }
    }

    static void checkRetries() {
        List<FocusDay.Log> saved=new ArrayList<>();
        for (boolean repeat:new boolean[]{false,true}) {
            int fired=0;
            FocusReminder last=null;
            for(int h=0;h<24;h++) {
                java.util.Set<String> lines=new java.util.HashSet<>();
                for(int m=0;m<60;m++) {
                    LocalDateTime time=at(h,m).plusSeconds(2);
                    FocusReminder r=reminder(time,saved,repeat,last);
                    eq(r.ongoing,h>=7 && repeat);
                    eq(r.alert,h>=7 && (repeat ? m%5==0 : m==0));
                    eq(r.report,h==23);
                    eq(r.next.isAfter(time),true);
                    eq(r.next,h<7?at(7,0):repeat?at(h,0).plusMinutes((m/5+1)*5):FocusDay.next(time));
                    if(r.alert) {
                        fired++;
                        eq(lines.add(r.title()),true);
                        eq(r.face()>=0 && r.face()<Doom.NAMES.length,true);
                        eq(r.body().contains("Job switch"),true);
                        if (r.attempt>0) eq(r.body().startsWith("Log "+FocusDay.time(h)),true);
                        if (h==23) eq(r.expanded().contains("productive"),true);
                    }
                    // Foreground resume, backup alarm or duplicate broadcast.
                    eq(reminder(time.plusSeconds(1),saved,repeat,r).alert,false);
                    last=r;
                }
            }
            eq(fired,repeat?204:17);
        }
        FocusReminder first=reminder(at(17,0),saved,true,null);
        eq(first.nextLabel(),"Next reminder at 5:05 PM");
        FocusReminder retry=reminder(at(17,5),saved,true,first);
        eq(retry.alert,true); eq(retry.attempt,1);
        eq(retry.expanded().contains("4 PM – 5 PM"),true);
        saved.add(entry(15,1));
        FocusReminder edited=reminder(at(17,7),saved,true,retry);
        eq(edited.alert,false); eq(edited.ongoing,true); eq(edited.next,at(17,10));
        eq(reminder(at(17,7),saved,false,edited).next,at(18,0));
        FocusReminder late=reminder(at(17,28),saved,true,edited);
        eq(late.alert,true); eq(late.next,at(17,30));
        eq(reminder(at(17,29),saved,true,late).alert,false);
        FocusReminder rollover=reminder(at(18,0),saved,true,late);
        eq(rollover.alert,true); eq(rollover.attempt,0);
        eq(rollover.day.missed,late.day.missed+1);
        eq(rollover.next,at(18,5));
        saved.add(entry(17,5));
        FocusReminder logged=reminder(at(17,8),saved,true,edited);
        eq(logged.next,at(18,0)); eq(logged.ongoing,false);
        eq(logged.nextLabel(),"Next check-in at 6 PM");
        eq(reminder(at(17,10),saved,true,logged).alert,false);
        eq(reminder(at(17,20),saved,true,null).alert,false);
        eq(reminder(at(18,5),saved,true,rollover).alert,true);
        FocusReminder evening=reminder(at(23,35),saved,true,rollover);
        eq(evening.attempt,0); eq(evening.title(),"11 PM · Your day in review");
        FocusReminder last=reminder(at(23,55),saved,true,evening);
        eq(last.alert,true); eq(last.ongoing,true); eq(last.next,at(0,0).plusDays(1));
        saved.add(entry(23,2));
        FocusReminder report=reminder(at(23,56),saved,true,last);
        eq(report.ongoing,false); eq(report.alert,false);
        eq(report.title(),"11 PM · Your day in review");
        eq(report.next,at(0,0).plusDays(1));
        FocusReminder midnight=reminder(report.next,saved,true,last);
        eq(midnight.alert,false); eq(midnight.ongoing,false);
        eq(midnight.next,at(7,0).plusDays(1));
    }

    static void checkVoldemort() {
        Companion wizard=WidgetStyle.VOLDEMORT.companion();
        eq(wizard,Companion.VOLDEMORT);
        eq(WidgetStyle.from("VOLDEMORT"),WidgetStyle.VOLDEMORT);
        eq(WidgetStyle.from(null).companion(),Companion.VOLDEMORT);
        eq(WidgetStyle.from("DOOM"),WidgetStyle.DOOM);
        eq(WidgetStyle.values()[0],WidgetStyle.VOLDEMORT);
        eq(Voldemort.checklistMood(new Checklist("","",0)),0);
        String[] progress={"0000","1000","1100","1110","1111"};
        int[] moods={0,8,8,9,10};
        for (int i=0;i<progress.length;i++) {
            DailyEntry plan=new DailyEntry(MON,"One\nTwo\nThree\nFour","",progress[i],0,i);
            eq(Voldemort.checklistMood(plan.tasks),moods[i]);
            WidgetState w=WidgetState.tasks(plan,true,WidgetStyle.VOLDEMORT);
            eq(w.mood,moods[i]);
            eq(w.styled(WidgetStyle.DOOM).styled(WidgetStyle.VOLDEMORT).mood,moods[i]);
            eq(w.canComplete(),i<4);
        }
        for (WidgetStyle s:WidgetStyle.values())
            if (s!=WidgetStyle.VOLDEMORT) eq(s.companion(),Companion.DOOM);
        for (String[] bank:new String[][]{wizard.names,wizard.alerts,wizard.lines}) {
            eq(bank.length,12);
            eq(new java.util.HashSet<>(Arrays.asList(bank)).size(),12);
        }
        eq(wizard.shadows.length,12);
        eq(wizard.colors.length,12);
        java.util.Set<String> retries=new java.util.HashSet<>();
        java.util.Set<Integer> badges=new java.util.HashSet<>();
        for(int h=7;h<=23;h++) {
            for (int kind:new int[]{-1,0,5,6}) {
                List<FocusDay.Log> entries=new ArrayList<>();
                for(int i=7;i<h && kind>=0;i++) entries.add(entry(i,kind));
                FocusDay d=new FocusDay(at(h,0),"Job switch",entries);
                WidgetState widget=WidgetState.focus(d,false,WidgetStyle.VOLDEMORT);
                eq(widget.description().contains("Job switch"),false);
                eq(widget.remaining,d.open);
                eq(widget.mood,d.mood);
                eq(widget.message,wizard.cue(d));
                eq(wizard.progressMood(d)!=d.mood,true);
                eq(widget.styled(WidgetStyle.DOOM).message,Doom.cue(d));
                java.util.Set<String> titles=new java.util.HashSet<>();
                int previous=-1;
                for(int i=0;i<FocusReminder.SLOTS;i++) {
                    LocalDateTime now=at(h,i*5);
                    FocusReminder r=new FocusReminder(now,d,true,i==0?"":d.stamp(),i-1,0,wizard);
                    eq(r.attempt,i);
                    eq(r.next,now.plusMinutes(5));
                    eq(r.alert,true);
                    eq(r.ongoing,true);
                    eq(r.body().contains(d.goal),true);
                    eq(r.expanded().contains(d.goal),true);
                    eq(r.expanded().contains("practice"),false);
                    eq(titles.add(r.title()),true);
                    eq(r.face()>=0 && r.face()<12,true);
                    eq(r.face()!=previous,true);
                    previous=r.face();
                    badges.add(previous);
                    if (i>0) retries.add(r.title());
                    if (h==23) eq(r.expanded().contains(d.report()),true);
                    else eq(r.expanded().contains(FocusDay.range(h)),true);
                    // Switching companions during a retry changes the card without another sound.
                    FocusReminder switched=new FocusReminder(now,d,true,d.stamp(),i,0,Companion.DOOM);
                    eq(switched.alert,false);
                    eq(switched.next,r.next);
                    eq(switched.title().equals(r.title()),false);
                }
                entries.add(entry(h,0));
                FocusDay logged=new FocusDay(at(h,56),d.goal,entries);
                FocusReminder saved=new FocusReminder(at(h,56),logged,true,d.stamp(),11,0,wizard);
                eq(saved.ongoing,false);
                eq(saved.alert,false);
                if (h==23) eq(saved.expanded().contains("Log 11 PM"),false);
                eq(wizard.progressMood(logged),logged.mood);
                FocusReminder quiet=new FocusReminder(at(h,6),d,false,d.stamp(),0,0,wizard);
                eq(quiet.alert,false);
                eq(quiet.next,FocusDay.next(at(h,6)));
            }
        }
        eq(retries.size(),22);
        eq(badges.size(),11); // Victory is for logged work. Check all twelve Today states below.
        for (int i=0;i<12;i++) {
            WidgetState w=WidgetPreview.wizardExample(i);
            eq(w.mood,i);
            eq(w.style,WidgetStyle.VOLDEMORT);
            eq(wizard.today(w.day).isEmpty(),false);
        }
        java.util.Set<String> jobs=new java.util.HashSet<>(), other=new java.util.HashSet<>();
        for (int hour=7;hour<=21;hour++) {
            jobs.add(Voldemort.nextStep(new FocusDay(at(hour,0),"  JOB   switch ",new ArrayList<>())));
            other.add(Voldemort.nextStep(new FocusDay(at(hour,0),"Learn piano",new ArrayList<>())));
        }
        eq(jobs.size(),8);
        eq(other.size(),6);
        eq(java.util.Collections.disjoint(jobs,other),true);
    }

    static void checkReportLayout() {
        for (int[] screen:new int[][]{{691,1536},{1220,2712},{1080,2400},{1080,1920},{484,1075},{1440,3200},{1080,2520}}) {
            int width=screen[0], height=screen[1];
            for (boolean hourly:new boolean[]{false,true}) {
                ReportLayout frame=new ReportLayout(width,height,hourly);
                eq(frame.left>=-.01f,true);
                eq(Math.round(frame.top),Math.round(.18f*height));
                eq(frame.top+ReportLayout.HEIGHT*frame.scale<=.59f*height+.01f,true);
                if (width==691) {
                    eq(frame.top>245,true);
                    eq(frame.top+ReportLayout.HEIGHT*frame.scale<930,true);
                    if (hourly) eq(Math.round(frame.top+frame.stats*frame.scale),824);
                }
                for (int count=1;count<=50;count++) {
                    int row=frame.rowHeight(count);
                    eq(row>=64,true);
                    eq(ReportLayout.FIRST+Math.min(count,6)*row+(count>6?52:16)<=frame.history,true);
                    eq(frame.history+252<frame.stats,true);
                    eq(frame.stats+(hourly?129:0),ReportLayout.HEIGHT);
                }
            }
        }
    }

    static void checkTasks() {
        DailyEntry legacy=new DailyEntry(MON,"DP 2 questions Java resume","Already saved");
        eq(legacy.tasks.size(),1);
        eq(legacy.tasks.active(),legacy.goal);
        eq(legacy.tasks.done,0);
        eq(legacy.completed,"Already saved");
        Checklist empty=new Checklist("\n \u200b \r\n", "011",6);
        eq(empty.current,-1); eq(empty.percent(),0); eq(empty.complete(),false);
        Checklist c=new Checklist("  DP 1\r\nDP 2\n\n  Java \nResume ","",0);
        eq(c.items,Arrays.asList("DP 1","DP 2","Java","Resume"));
        eq(c.checks,"0000");
        eq(c.advance().active(),"DP 2");
        eq(c.advance().done,0);
        c=c.toggle(0);
        eq(c.current,1);eq(c.percent(),25);
        eq(c.matching(true),Arrays.asList("DP 1"));
        eq(c.matching(false),Arrays.asList("DP 2","Java","Resume"));
        eq(c.carryInto("Java\nNew task"),"Java\nNew task\nDP 2\nResume");
        eq(c.carryInto(c.carryInto("")),c.carryInto(""));
        eq(c.advance().advance().advance().current,1);
        Checklist edited=c.edit("Resume\nDP 1\nDP 2\nNew");
        eq(edited.current,2);eq(edited.checks,"0100");
        eq(edited.edit("New title\nResume").checks,"00");
        Checklist repeated=new Checklist("Read\nRead\nRead","010",0);
        eq(repeated.edit("Read\nLearn\nRead\nRead").checks,"0010");
        eq(repeated.carryInto("Read"),"Read\nRead");
        eq(repeated.carryInto("Read\nRead"),"Read\nRead");
        DailyEntry snapshot=new DailyEntry(MON,"One\nTwo","", "10",1,12);
        eq(snapshot.accepts(MON,12,1),true);
        eq(snapshot.accepts(MON.plusDays(1),12,1),false);
        eq(snapshot.accepts(MON,13,1),false);
        eq(snapshot.accepts(MON,12,0),false);
        for (WidgetStyle style:WidgetStyle.values()) {
            WidgetState w=WidgetState.tasks(snapshot,true,style);
            eq(w.total,2);eq(w.remaining,1);eq(w.detail,"Two");eq(w.mood,8);
            eq(w.canComplete(),true);eq(w.styled(WidgetStyle.VOLDEMORT).detail,"Two");
            WidgetState hidden=WidgetState.tasks(snapshot,false,style);
            eq(hidden.canComplete(),false);eq(hidden.description().contains("Two"),false);
            WidgetState done=WidgetState.tasks(new DailyEntry(MON,"One\nTwo","", "11",0,13),true,style);
            eq(done.remaining,0);eq(done.canComplete(),false);eq(done.mood,10);
            eq(done.nextVisualUpdate(at(13,0)),MON.plusDays(1).atStartOfDay());
        }
        for (int length=1;length<=30;length++) {
            StringBuilder lines=new StringBuilder();
            for(int i=0;i<length;i++) lines.append(i).append("\n");
            Checklist list=new Checklist(lines.toString(),"",0);
            for (int i=0;i<length;i++) {
                eq(list.current,i);
                eq(list.visible(6).contains(i),true);
                eq(list.visible(6).size(),Math.min(length,6));
                eq(list.done,i);
                eq(list.advance().done,i);
                eq(list.toggle(i).toggle(i).checks,list.checks);
                list=list.toggle(i);
            }
            eq(list.complete(),true);eq(list.percent(),100);eq(list.current,-1);
            eq(list.advance().current,-1);
        }
    }

    static void checkReport() {
        FocusDay.Choice custom=new FocusDay.Choice("  Mock   Interview  ",FocusDay.PRODUCTIVE);
        eq(custom.name,"Mock Interview");
        eq(custom.matches("  iNteR  "),true);
        eq(custom.matches("DSA"),false);
        eq(FocusDay.Choice.key(" MOCK   INTERVIEW"),FocusDay.Choice.key(custom.name));
        List<FocusDay.Log> entries=Arrays.asList(entry(7,0),entry(8,5),
                new FocusDay.Log(MON,9,custom,"Job switch","private note"),
                new FocusDay.Log(MON,10,new FocusDay.Choice("Reading",0),"Job switch",""),
                new FocusDay.Log(MON,11,custom,"Job switch",""),
                new FocusDay.Log(MON,12,new FocusDay.Choice("Lunch",5),"Job switch",""),
                new FocusDay.Log(MON,13,new FocusDay.Choice("Doomscrolling",6),"Job switch",""),
                entry(23,1));
        LocalDateTime ten=at(22,0);
        FocusDay day=new FocusDay(ten,"Job switch",entries);
        eq(day.top,"Mock Interview"); eq(day.productive,4); eq(day.personal,2); eq(day.wasted,1);
        eq(day.entries[7].name,"DSA"); eq(day.entries[10].name,"Reading");
        LocalDate tomorrow=MON.plusDays(1);
        DailyEntry planned=new DailyEntry(MON,"  Practice SQL  ","Solved 3 queries");
        DailyEntry next=new DailyEntry(tomorrow,"Apply for two roles","");
        eq(planned.goal,"Practice SQL");
        eq(planned.reviewedWith(next),true);
        eq(planned.reviewedWith(new DailyEntry(tomorrow," \u00a0\u200b\n ","done")),false);
        eq(new DailyEntry(MON,"Goal","\t").reviewedWith(next),false);
        eq(planned.reviewedWith(planned),false);
        DayReport r=new DayReport(day,ten,new DailyEntry(MON.minusDays(1),"Yesterday",""),planned,true);
        eq(r.percent,25); eq(r.hours.length,16); eq(r.unlogged,9);
        eq(r.hours[0],0); eq(r.hours[5],5); eq(r.hours[6],6); eq(r.hours[15],-1);
        eq(r.today.goal,"Practice SQL");eq(r.today.completed,"Solved 3 queries");
        eq(r.yesterday.goal,"Yesterday");
        LocalDateTime midnight=tomorrow.atStartOfDay(),nine=tomorrow.atTime(9,0);
        eq(DailyEntry.latest(ten.minusNanos(1)),MON.minusDays(1));
        eq(DailyEntry.latest(ten),MON);
        eq(DailyEntry.latest(midnight),MON);
        eq(DailyEntry.latest(nine),MON);
        eq(DailyEntry.latest(nine.plusHours(13)),tomorrow);
        eq(DailyEntry.next(ten.minusNanos(1)),ten);
        eq(DailyEntry.next(ten),midnight);
        eq(DailyEntry.next(midnight),tomorrow.atTime(22,0));
        eq(DayReport.cutoff(ten),ten);
        eq(DayReport.cutoff(midnight),MON.atTime(23,0));
        eq(DayReport.cutoff(nine),MON.atTime(23,0));
        eq(DayReport.slot(midnight),midnight);
        eq(DayReport.slot(nine.minusNanos(1)),midnight);
        eq(DayReport.slot(nine),nine);
        eq(DayReport.next(ten),midnight);
        eq(DayReport.next(midnight),nine);
        eq(DayReport.next(nine),tomorrow.atTime(22,0));
        List<FocusDay.Log> late=new ArrayList<>(entries);
        late.add(entry(22,0));
        DayReport morning=new DayReport(new FocusDay(at(23,0),"Job switch",late),nine,
                new DailyEntry(MON,"Practice SQL","Solved 5 queries"),next,true);
        eq(morning.today.date,tomorrow); eq(morning.productive,6); eq(morning.hours.length,17);
        eq(morning.yesterday.completed,"Solved 5 queries"); eq(morning.today.goal,next.goal);
        eq(morning.yesterday.completed.contains("private note"),false);
        // Walk a week through New Year one minute at a time.
        int changes=0;
        for (int m=0;m<7*1440;m++) {
            LocalDateTime now=MON.atStartOfDay().plusMinutes(m);
            LocalDateTime slot=DayReport.slot(now);
            eq(slot.isAfter(now),false);
            eq(DayReport.next(now).isAfter(now),true);
            eq(slot.equals(now),now.getMinute()==0 && (now.getHour()==0||now.getHour()==9||now.getHour()==22));
            eq(DayReport.cutoff(now).toLocalDate(),DailyEntry.latest(now));
            if (slot.equals(now)) changes++;
        }
        eq(changes,21);
    }

    static void checkFloating() {
        List<FocusDay.Log> saved=new ArrayList<>();
        for (int h=0;h<24;h++) {
            FocusDay d=new FocusDay(at(h,59),"Job switch",saved);
            eq(d.needsFloat(""),h>=13);
            eq(d.needsFloat(d.stamp()+"/7"),h>=13); // A removed entry cannot dismiss the reminder.
        }
        FocusDay five=new FocusDay(at(12,59),"Goal",saved);
        eq(five.open,6); eq(five.missed,5);
        eq(five.needsFloat(""),false);
        FocusDay six=new FocusDay(at(13,0),"Goal",saved);
        eq(six.missed,6); eq(six.needsFloat(""),true);
        saved.add(entry(7,5));
        FocusDay caughtUp=new FocusDay(at(13,2),"Goal",saved);
        eq(caughtUp.needsFloat(""),false);
        FocusDay late=new FocusDay(at(17,3),"Goal",saved);
        eq(late.needsFloat(""),true);
        String checked=late.stamp()+"/7";
        eq(late.needsFloat(checked),false);
        eq(late.needsFloat(late.stamp()+"/8"),true);
        eq(new FocusDay(at(18,0),"Goal",saved).needsFloat(checked),true);
        saved.add(entry(17,2));
        FocusDay current=new FocusDay(at(17,9),"Goal",saved);
        eq(current.needsFloat(""),false);
        eq(current.missed,9);
        eq(new FocusDay(at(0,1).plusDays(1),"Goal",saved).needsFloat(""),false);
        eq(new FocusDay(at(17,1).plusDays(1),"Goal",saved).needsFloat(checked),true);
    }

    static void checkLauncher() throws Exception {
        for (WidgetStyle style:WidgetStyle.values()) {
            eq(style.portraitOnly(64),style==WidgetStyle.VOLDEMORT);
            eq(style.portraitOnly(0),false);
            eq(style.portraitOnly(110),false);
        }
        java.io.File root=new java.io.File("app/src/main");
        javax.xml.parsers.DocumentBuilder reader=javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder();
        org.w3c.dom.Document doc=reader.parse(new java.io.File(root,"AndroidManifest.xml"));
        org.w3c.dom.NodeList aliases=doc.getElementsByTagName("activity-alias");
        eq(aliases.getLength(),1+Voldemort.NAMES.length);
        eq(((org.w3c.dom.Element)doc.getElementsByTagName("application").item(0)).getAttribute("android:usesCleartextTraffic"),"false");
        eq(((org.w3c.dom.Element)doc.getElementsByTagName("application").item(0)).getAttribute("android:allowBackup"),"false");
        eq(((org.w3c.dom.Element)doc.getElementsByTagName("service").item(0)).getAttribute("android:permission"),"android.permission.BIND_JOB_SERVICE");
        eq(doc.getElementsByTagName("activity").getLength(),2);
        org.w3c.dom.Element ui=(org.w3c.dom.Element)doc.getElementsByTagName("activity").item(0);
        eq(ui.getAttribute("android:name"),"dev.goalpulse.PulseActivity");
        eq(ui.getElementsByTagName("intent-filter").getLength(),0);
        org.w3c.dom.Element target=(org.w3c.dom.Element)doc.getElementsByTagName("activity").item(1);
        eq(target.getAttribute("android:name"),"dev.goalpulse.LauncherEntry");
        eq(target.hasAttribute("android:taskAffinity"),true);
        eq(target.getAttribute("android:taskAffinity"),"");
        eq(target.getElementsByTagName("intent-filter").getLength(),0);
        // Legacy aliases are kept solely for installed home icons.
        eq(new java.io.File(root,"java/dev/goalpulse/LauncherIcon.java").exists(),false);
        org.w3c.dom.Document icon=reader.parse(new java.io.File(root,"res/mipmap-anydpi-v26/launcher.xml"));
        eq(icon.getDocumentElement().getTagName(),"adaptive-icon");
        java.util.Map<String,org.w3c.dom.Element> names=new java.util.HashMap<>();
        for (int i=0;i<aliases.getLength();i++) {
            org.w3c.dom.Element alias=(org.w3c.dom.Element)aliases.item(i);
            names.put(alias.getAttribute("android:name"),alias);
        }
        for (int i=-1;i<Voldemort.NAMES.length;i++) {
            String name=i<0?"MainActivity":"VoldemortIcon"+i;
            org.w3c.dom.Element alias=names.get("dev.goalpulse."+name);
            eq(alias!=null,true);
            eq(alias.getAttribute("android:enabled"),String.valueOf(i<0));
            eq(alias.getAttribute("android:exported"),"true");
            eq(alias.getAttribute("android:targetActivity"),target.getAttribute("android:name"));
            eq(alias.getAttribute("android:icon"),"@mipmap/launcher");
            eq(((org.w3c.dom.Element)alias.getElementsByTagName("action").item(0)).getAttribute("android:name"),"android.intent.action.MAIN");
            eq(((org.w3c.dom.Element)alias.getElementsByTagName("category").item(0)).getAttribute("android:name"),"android.intent.category.LAUNCHER");
        }
    }

    static void checkInbox() {
        java.time.ZoneId india=java.time.ZoneId.of("Asia/Kolkata");
        for (int minute=0;minute<1440;minute++) {
            LocalDateTime now=MON.atStartOfDay().plusMinutes(minute);
            LocalDateTime slot=Inbox.slot(now);
            eq(Inbox.target(now),minute<1320?MON:MON.plusDays(1));
            eq(slot,minute<600?MON.minusDays(1).atTime(22,0):at(minute<1320?10:22,0));
            eq(slot.plusHours(12).isAfter(now),true);
        }
        eq(Inbox.date("2026-12-27T18:30:00+0000",india,"Asia/Kolkata",true,false),MON);
        eq(Inbox.date("2026-12-27T18:29:59Z",india,null,false,false),MON.minusDays(1));
        eq(Inbox.date("2026-12-28T23:59:59.000+05:30",india,"",false,false),MON);
        eq(Inbox.date("2026-12-28",india,"",true,false),MON);
        eq(Inbox.date("2026-12-28T23:00:00-0800",india,"America/Los_Angeles",true,false),MON);
        eq(Inbox.date("2026-12-28T23:00:00-0800",india,"America/Los_Angeles",false,false),MON.plusDays(1));
        eq(Inbox.date("",india,"",false,false),null);
        eq(Inbox.date("2026-12-28T19:18:03",india,"",false,false),MON);
        DailyEntry d=new DailyEntry(MON,"Manual\nRead","Review","10",1,1);
        List<Inbox.Link> links=new ArrayList<>();
        Inbox.Row a=new Inbox.Row(MON,"inbox123","a","Revise\nJava");
        Inbox.Row b=new Inbox.Row(MON,"inbox123","b","Mock interview");
        List<Inbox.Row> rows=Arrays.asList(a,a,b,new Inbox.Row(MON,"inbox123","x","MANUAL"),
                new Inbox.Row(MON,"other","y","Private"),
                new Inbox.Row(MON,"inbox123","../","Bad ID"),
                new Inbox.Row(MON.plusDays(1),"inbox123","c","Tomorrow"));
        java.util.Set<String> none=java.util.Collections.emptySet();
        Inbox.Merge m=new Inbox.Merge(d,links,rows,none);
        eq(m.plan,"Manual\nRead\nRevise Java\nMock interview");
        eq(m.tasks.checks,"1000");eq(m.tasks.current,1);eq(m.added,2);
        eq(links.size(),2);
        DailyEntry current=new DailyEntry(MON,m.plan,"Notes","1010",3,2);
        Inbox.Merge again=new Inbox.Merge(current,links,rows,none);
        eq(again.changed(),false);eq(again.tasks.checks,"1010");eq(links.size(),2);
        Inbox.Merge gone=new Inbox.Merge(current,links,new ArrayList<>(),none);
        eq(gone.changed(),false);
        Inbox.Merge rename=new Inbox.Merge(current,links,
                Arrays.asList(new Inbox.Row(MON,"inbox123","a","Core Java")),java.util.Collections.singleton(b.key()));
        eq(rename.tasks.checks,"1011");eq(rename.tasks.items.get(2),"Core Java");
        eq(rename.finished,1);eq(rename.updated,1);
        links.get(1).queued=true;
        Checklist edit=current.tasks.edit("Mock interview\nRead\nManual\nSpring");
        Inbox.remap(links,current.tasks,edit);
        eq(links.get(1).index,0);eq(links.get(1).queued,true);eq(links.get(0).index,-1);
        DailyEntry revised=new DailyEntry(MON,String.join("\n",edit.items),"",edit.checks,edit.current,3);
        eq(new Inbox.Merge(revised,links,rows,none).added,0);
        Inbox.remap(links,edit,edit.edit("Mock interview\nMock interview"));
        eq(links.get(1).index,-1);eq(links.get(1).queued,false);
        List<Inbox.Link> same=new ArrayList<>();
        Inbox.Merge twins=new Inbox.Merge(d,same,Arrays.asList(a,
                new Inbox.Row(MON,"inbox123","another","Revise Java")),none);
        eq(twins.added,2);eq(same.size(),2);
        String full=String.join("",java.util.Collections.nCopies(2000,"x"));
        Inbox.Merge overflow=new Inbox.Merge(new DailyEntry(MON,full,""),new ArrayList<>(),rows,none);
        eq(overflow.added,0);eq(overflow.skipped,3);eq(overflow.plan,full);
        eq(Inbox.mergeDraft("A","A\nType more","A\nB"),"A\nType more\nB");
        eq(Inbox.mergeDraft("A","A\nB","A\nB"),"A\nB");
        eq(Inbox.mergeDraft("A","A","Updated"),"Updated");
        eq(Inbox.mergeDraft("A","Edited","A\nB"),"Edited\nB");
    }

    static void checkTickTickMatches() {
        // A v2.10.0 checklist with a checked manual entry and an open linked task.
        DailyEntry d=new DailyEntry(MON,"chapter  review\nWeekly notes","Journal","10",1,7);
        Inbox.Row a=new Inbox.Row(MON,"inbox42","a","Chapter Review");
        Inbox.Row b=new Inbox.Row(MON,"inbox42","b","Weekly notes");
        List<Inbox.Link> links=new ArrayList<>();
        links.add(new Inbox.Link("inbox42","b",1,false));
        java.util.Set<String> none=java.util.Collections.emptySet();
        Inbox.Merge m=new Inbox.Merge(d,links,Arrays.asList(b,a,a),none);
        eq(m.changed(),false);eq(m.plan,d.goal);eq(m.tasks.checks,"10");eq(m.tasks.current,1);
        eq(links.size(),1);eq(links.get(0).queued,false);eq(m.matches.size(),1);
        Inbox.Match review=m.matches.get(0);
        eq(review.remote.key(),a.key());eq(review.linked,false);
        eq(review.confirm(d,6,review,links),null);
        eq(review.confirm(d,7,null,links),null);
        eq(review.confirm(d,7,new Inbox.Match(b,0,false),links),null);
        Inbox.Link approved=review.confirm(d,7,review,links);
        eq(approved.index,0);eq(approved.key(),a.key());eq(approved.queued,true);
        eq(new Inbox.Row(MON,"inbox42","a","chapter  review").sameTask(a),true);
        eq(new Inbox.Row(MON,"inbox42","a","Chapter Review Extra").sameTask(a),false);
        eq(new Inbox.Row(MON.plusDays(1),"inbox42","a",a.title).sameTask(a),false);
        eq(new Inbox.Row(MON,"inbox42","c",a.title).sameTask(a),false);
        eq(new Inbox.Row(MON,"inbox43","a",a.title).sameTask(a),false);

        // Queue pending, then already sent, and an older checkmark made before opt-in.
        links.add(approved);
        eq(review.confirm(d,7,review,links),null);
        eq(new Inbox.Merge(d,links,Arrays.asList(a,b),none).matches.isEmpty(),true);
        approved.queued=false;
        eq(new Inbox.Merge(d,links,Arrays.asList(b),none).matches.isEmpty(),true);
        Inbox.Merge older=new Inbox.Merge(d,links,Arrays.asList(a,b),none);
        eq(older.changed(),false);eq(older.matches.size(),1);
        Inbox.Match send=older.matches.get(0);
        eq(send.linked,true);eq(send.confirm(d,7,send,links).queued,true);
        eq(send.confirm(d,7,review,links),null);
        eq(approved.queued,false);

        // An unchecked task may be linked explicitly without sending a completion.
        links.remove(approved);
        DailyEntry unchecked=new DailyEntry(MON,d.goal,"","00",1,8);
        Inbox.Match link=new Inbox.Merge(unchecked,links,Arrays.asList(a,b),none).matches.get(0);
        eq(link.confirm(unchecked,8,link,links).queued,false);
        List<Inbox.Row> duplicate=Arrays.asList(a,new Inbox.Row(MON,"inbox42","x","CHAPTER REVIEW"));
        Inbox.Merge many=new Inbox.Merge(d,links,duplicate,none);
        eq(many.matches.isEmpty(),true);eq(many.ambiguous,1);eq(many.added,0);
        DailyEntry twins=new DailyEntry(MON,"chapter review\nChapter Review","","10",1,1);
        Inbox.Merge localTwins=new Inbox.Merge(twins,new ArrayList<>(),Arrays.asList(a),none);
        eq(localTwins.matches.isEmpty(),true);eq(localTwins.ambiguous,1);
        links.add(new Inbox.Link("inbox42","a",-1,false));
        eq(review.confirm(d,7,review,links),null);
        eq(new Inbox.Merge(d,links,Arrays.asList(a,b),none).matches.isEmpty(),true);
        eq(new Inbox.Merge(d,links,Arrays.asList(new Inbox.Row(MON.plusDays(1),"inbox42","c",a.title),
                new Inbox.Row(MON,"other","c",a.title)),none).matches.isEmpty(),true);
    }

    public static void main(String[] args) throws Exception {
        checkInbox();
        checkTickTickMatches();
        checkLauncher();
        checkFloating();
        checkFocus();
        checkRetries();
        checkQuietHours();
        checkReviewPrompts();
        checkVoldemort();
        checkReport();
        checkReportLayout();
        checkTasks();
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
        eq(WidgetStyle.from(null),WidgetStyle.VOLDEMORT);
        eq(WidgetStyle.from("old_style"),WidgetStyle.VOLDEMORT);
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
