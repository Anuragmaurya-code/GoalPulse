package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;

/** A slot is named by its ending clock hour. 17 means the 4–5 PM block. */
final class FocusDay {
    static final int FIRST=7, LAST=23, COUNT=LAST-FIRST+1;
    static final String[] ACTIVITIES={"DSA","Backend / Spring Boot","System Design",
            "Job Applications","Interview Preparation","Office / Personal","Wasted Hour"};
    static final int PRODUCTIVE=0, PERSONAL=5, WASTED=6;
    // The original seven numeric values remain readable. A named activity also
    // records its own label, using the number only for its progress category.
    static final class Choice {
        final String name;
        final int activity;
        Choice(String name,int activity) {
            if(activity<0 || activity>=ACTIVITIES.length) throw new IllegalArgumentException("Activity");
            this.name=name==null?ACTIVITIES[activity]:clean(name);
            if(this.name.isEmpty()) throw new IllegalArgumentException("Empty activity");
            this.activity=activity;
        }
        static String clean(String value) { return value.trim().replaceAll("\\s+"," "); }
        static String key(String value) { return clean(value).toLowerCase(Locale.ROOT); }
        boolean matches(String query) { return key(name).contains(key(query)); }
        boolean builtin() { return name.equals(ACTIVITIES[activity]); }
    }
    static final class Log {
        final LocalDate day;
        final int hour, activity;
        final String goal, note, name;
        Log(LocalDate day,int hour,int activity,String goal,String note) {
            this(day,hour,new Choice(null,activity),goal,note);
        }
        Log(LocalDate day,int hour,Choice choice,String goal,String note) {
            if (hour<FIRST || hour>LAST)
                throw new IllegalArgumentException("Invalid hourly entry");
            this.day=day;
            this.hour=hour;
            this.activity=choice.activity;
            this.name=choice.name;
            this.goal=goal;
            this.note=note;
        }
        boolean productive() { return activity<PERSONAL; }
    }

    final LocalDate date;
    final int hour, due, logged, productive, personal, wasted, open, missed, streak;
    final String goal, top;
    final Log[] entries=new Log[24];
    final boolean pending;
    final int mood;

    FocusDay(LocalDateTime now,String goal,List<Log> logs) {
        date=now.toLocalDate();
        hour=now.getHour();
        this.goal=goal;
        due=Math.max(0,hour-FIRST+1);
        for (Log log:logs) if (log.day.equals(date) && log.hour<=hour) entries[log.hour]=log;
        int work=0, off=0, lost=0, topCount=0, chain=0;
        Map<String,Integer> counts=new HashMap<>();
        String topName="";
        for (int i=FIRST;i<=hour;i++) {
            Log log=entries[i];
            if (log==null) {
                if (i<hour) chain=0;
                continue;
            }
            if (log.productive()) { work++; chain++; }
            else { chain=0; if (log.activity==PERSONAL) off++; else lost++; }
            int frequency=counts.getOrDefault(log.name,0)+1;
            counts.put(log.name,frequency);
            if (frequency>topCount) {
                topName=log.name;
                topCount=frequency;
            }
        }
        productive=work;
        personal=off;
        wasted=lost;
        logged=work+off+lost;
        top=topName;
        open=due-logged;
        pending=hour>=FIRST && entries[hour]==null;
        missed=open-(pending?1:0);
        streak=chain;
        mood=chooseMood();
    }

    static boolean available(LocalDate day,int slot,LocalDateTime now) {
        return day.equals(now.toLocalDate()) && slot>=FIRST && slot<=LAST && slot<=now.getHour();
    }
    static String time(int h) { return (h>12?h-12:h)+(h>=12?" PM":" AM"); }
    static String range(int h) { return time(h-1)+" – "+time(h); }
    static LocalDateTime next(LocalDateTime now) {
        if (now.getHour()<FIRST) return now.toLocalDate().atTime(FIRST,0);
        return now.withMinute(0).withSecond(0).withNano(0).plusHours(1);
    }
    String stamp() { return date+"/"+hour; }
    // The current hour is due, never missed. A genuine catch-up buys the rest of this hour.
    boolean needsFloat(String saved) {
        if (!pending || missed<6) return false;
        for (int h=FIRST;h<hour;h++)
            if (entries[h]!=null && (stamp()+"/"+h).equals(saved)) return false;
        return true;
    }

    int latestOpen() {
        for (int h=hour;h>=FIRST;h--) if (entries[h]==null) return h;
        return -1;
    }
    String stats() {
        return productive+" productive  ·  "+personal+" personal  ·  "+wasted+" wasted  ·  "+missed+" missed";
    }
    String report() {
        return stats()+"\n"+(top.isEmpty()?"No activity logged yet.":"Most logged · "+top)
                +(pending?"\n"+time(hour)+" is still open.":"");
    }

    private int chooseMood() {
        if (due==0) return 11;
        int last=pending?hour-1:hour;
        Log recent=entries[last];
        if (hour==LAST && open==0 && productive>0) return 10;
        if (recent!=null && recent.activity==WASTED) {
            if (last>FIRST && entries[last-1]!=null && entries[last-1].activity==WASTED) return 6;
            return pending?5:4;
        }
        if (!pending && recent!=null) {
            if (recent.activity==PERSONAL) return 11;
            if (streak>=3) return streak%2==0?10:9;
            if (streak==2) return 7;
            return 8;
        }
        if (missed>0) {
            // Do not equate an unlogged meeting or commute with a wasted hour.
            int[] cues={2,3,1,7,0,3,2,8,1};
            return cues[(hour-FIRST+date.getDayOfYear())%cues.length];
        }
        if (streak>=3) return hour%2==0?9:8;
        if (streak>0) return 7;
        return hour==FIRST?0:1;
    }
}
