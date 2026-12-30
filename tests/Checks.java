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
        eq(WidgetStyle.from(null).companion(),Companion.DOOM);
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
        DayReport r=new DayReport(day,ten);
        eq(r.percent,25); eq(r.hours.length,16); eq(r.unlogged,9);
        eq(r.hours[0],0); eq(r.hours[5],5); eq(r.hours[6],6); eq(r.hours[15],-1);
        eq(new DayReport(new FocusDay(at(5,0),"Other",entries),at(5,0)).percent,0);
        String mon=MON.toString(),yesterday=MON.minusDays(1).toString();
        eq(DayReport.firstDate(at(21,59)),MON);
        eq(DayReport.firstDate(ten),MON.plusDays(1));
        eq(DayReport.latestDate(at(15,10)),MON.minusDays(1));
        eq(DayReport.due(ten,"","",""),null);
        eq(DayReport.due(at(21,59),mon,"",""),null);
        eq(DayReport.due(ten,mon,"",""),ten);
        eq(DayReport.due(at(22,45),mon,mon,""),null);
        eq(DayReport.due(at(23,55),mon,yesterday,""),ten);
        eq(DayReport.due(at(0,1).plusDays(1),mon,mon,""),null);
        eq(DayReport.due(at(6,30).plusDays(1),mon,"",""),ten);
        eq(DayReport.due(ten.plusDays(1),mon,mon,""),ten.plusDays(1));
        LocalDateTime nine=at(9,0).plusDays(1);
        eq(DayReport.due(nine.minusNanos(1),mon,mon,""),null);
        eq(DayReport.due(nine,mon,mon,""),nine);
        eq(DayReport.due(nine,mon,mon,mon),null);
        eq(DayReport.due(nine,"",mon,""),null);
        eq(DayReport.due(nine,MON.plusDays(1).toString(),mon,""),null);
        eq(DayReport.due(nine.plusHours(3),mon,"",""),nine);
        eq(DayReport.due(nine.plusHours(3),mon,mon,mon),null);
        eq(DayReport.due(nine.plusHours(13),mon,mon,mon),ten.plusDays(1));
        eq(DayReport.due(nine,mon,MON.plusDays(1).toString(),""),null);
        eq(DayReport.due(nine.plusDays(3),mon,mon,mon),nine.plusDays(3));
        eq(DayReport.due(nine,mon,mon,yesterday),nine);
        eq(DayReport.due(ten,mon,"",yesterday),ten);
        eq(r.snapshot().contains("private note"),false);
        eq(r.snapshot().contains("Mock Interview"),false);
        eq(DayReport.restore("",MON),null);
        eq(DayReport.restore("damaged\nsnapshot\ntext",MON),null);
        eq(DayReport.restore(r.snapshot(),MON.plusDays(1)),null);
        DayReport original=DayReport.restore(r.snapshot(),MON);
        eq(original.goal,"Job switch");
        eq(original.at,ten);
        eq(original.percent,25);
        eq(Arrays.equals(original.hours,r.hours),true);
        ArrayList<FocusDay.Log> later=new ArrayList<>(entries);
        later.add(entry(22,0));
        DayReport changed=new DayReport(new FocusDay(ten,"Learn guitar",later),ten);
        eq(changed.productive,5);
        eq(original.productive,4);
        eq(original.hours[15],DayReport.UNLOGGED);
        eq(changed.hours[15],FocusDay.PRODUCTIVE);
        eq(DayReport.restore(changed.snapshot(),MON).goal,"Learn guitar");
        // Every five-minute wake for a full week, including midnight and the month boundary.
        String last="",morning="";
        int writes=0;
        for (int m=0;m<7*1440;m+=5) {
            LocalDateTime now=MON.atStartOfDay().plusMinutes(m);
            LocalDateTime due=DayReport.due(now,mon,last,morning);
            boolean refresh=now.getHour()==9 && !now.toLocalDate().equals(MON);
            eq(due!=null,now.getMinute()==0 && (refresh || now.getHour()==22));
            if (due==null) continue;
            eq(due,now);
            last=DayReport.latestDate(due).toString();
            if (refresh) morning=last;
            eq(DayReport.due(now,mon,last,morning),null);
            writes++;
        }
        eq(writes,13);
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
            eq(style.matchesLauncher(true),style==WidgetStyle.VOLDEMORT);
            eq(style.matchesLauncher(false),false);
            eq(style.portraitOnly(64),style==WidgetStyle.VOLDEMORT);
            eq(style.portraitOnly(0),false);
            eq(style.portraitOnly(110),false);
        }
        java.io.File root=new java.io.File("app/src/main");
        javax.xml.parsers.DocumentBuilder reader=javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder();
        org.w3c.dom.Document doc=reader.parse(new java.io.File(root,"AndroidManifest.xml"));
        org.w3c.dom.NodeList aliases=doc.getElementsByTagName("activity-alias");
        eq(aliases.getLength(),1+Voldemort.NAMES.length);
        eq(doc.getElementsByTagName("activity").getLength(),2);
        org.w3c.dom.Element ui=(org.w3c.dom.Element)doc.getElementsByTagName("activity").item(0);
        eq(ui.getAttribute("android:name"),"dev.goalpulse.PulseActivity");
        eq(ui.getElementsByTagName("intent-filter").getLength(),0);
        org.w3c.dom.Element target=(org.w3c.dom.Element)doc.getElementsByTagName("activity").item(1);
        eq(target.getAttribute("android:name"),"dev.goalpulse.LauncherEntry");
        eq(target.hasAttribute("android:taskAffinity"),true);
        eq(target.getAttribute("android:taskAffinity"),"");
        eq(target.getElementsByTagName("intent-filter").getLength(),0);
        // A dragged app icon belongs to a component, while a pinned shortcut belongs to an ID.
        // Protect both paths even if all aliases happen to share the same drawable.
        String launcher = new String(java.nio.file.Files.readAllBytes(
                new java.io.File(root,"java/dev/goalpulse/LauncherIcon.java").toPath()),
                java.nio.charset.StandardCharsets.UTF_8);
        eq(launcher.contains("setComponentEnabledSetting"),false);
        eq(launcher.contains("removeDynamicShortcuts"),false);
        eq(launcher.contains("disableShortcuts"),false);
        eq(launcher.contains("\"goalpulse.mood\""),true);
        eq(launcher.contains("updateShortcuts("),true);
        java.util.Set<String> images=new java.util.HashSet<>();
        java.util.Map<String,org.w3c.dom.Element> names=new java.util.HashMap<>();
        for (int i=0;i<aliases.getLength();i++) {
            org.w3c.dom.Element alias=(org.w3c.dom.Element)aliases.item(i);
            names.put(alias.getAttribute("android:name"),alias);
        }
        for (int i=-1;i<Voldemort.NAMES.length;i++) {
            String name=i<0?"MainActivity":"VoldemortIcon"+i;
            String resource=i<0?"launcher":"voldemort_"+i;
            org.w3c.dom.Element alias=names.get("dev.goalpulse."+name);
            eq(alias!=null,true);
            eq(alias.getAttribute("android:enabled"),String.valueOf(i<0));
            eq(alias.getAttribute("android:exported"),"true");
            eq(alias.getAttribute("android:targetActivity"),target.getAttribute("android:name"));
            eq(alias.getAttribute("android:icon"),"@mipmap/launcher");
            eq(((org.w3c.dom.Element)alias.getElementsByTagName("action").item(0)).getAttribute("android:name"),"android.intent.action.MAIN");
            eq(((org.w3c.dom.Element)alias.getElementsByTagName("category").item(0)).getAttribute("android:name"),"android.intent.category.LAUNCHER");
            org.w3c.dom.Document icon=reader.parse(new java.io.File(root,"res/mipmap-anydpi-v26/"+resource+".xml"));
            eq(icon.getDocumentElement().getTagName(),"adaptive-icon");
            if (i<0) continue;
            eq(((org.w3c.dom.Element)icon.getElementsByTagName("inset").item(0)).getAttribute("android:drawable"),"@drawable/launcher_"+resource);
            byte[] pixels=java.nio.file.Files.readAllBytes(new java.io.File(root,"res/drawable-nodpi/launcher_"+resource+".webp").toPath());
            eq(pixels.length>0,true);
            eq(images.add(java.util.Base64.getEncoder().encodeToString(pixels)),true);
        }
    }

    public static void main(String[] args) throws Exception {
        checkLauncher();
        checkFloating();
        checkFocus();
        checkRetries();
        checkVoldemort();
        checkReport();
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
