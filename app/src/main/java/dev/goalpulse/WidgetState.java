package dev.goalpulse;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.ToLongFunction;

/** One task per active goal. A journal uses only its current interval, exactly like Today. */
final class WidgetState {
    static final int CALM = 14, VICTORY = 15;
    private static final int[][] STAGES = {
            {0, 1, 2, 3, 4}, {5, 6, 7, 8, 9}, {10, 11, 12, 13}
    };

    final int remaining, total, face, featured;
    final String headline, detail, message;
    final WidgetStyle style;
    final int mood;
    final FocusDay day;
    final DailyEntry checklist;

    WidgetState(int remaining, int total, int face, int featured, String headline, String detail) {
        this(remaining, total, face, featured, headline, detail, WidgetStyle.DOOM);
    }

    private WidgetState(int remaining, int total, int face, int featured, String headline,
                        String detail, WidgetStyle style) {
        this(remaining,total,face,featured,headline,detail,style,null);
    }
    private WidgetState(int remaining, int total, int face, int featured, String headline,
                        String detail, WidgetStyle style, FocusDay day) {
        this(remaining,total,face,featured,headline,detail,style,day,null);
    }
    private WidgetState(int remaining,int total,int face,int featured,String headline,String detail,
                        WidgetStyle style,FocusDay day,DailyEntry checklist) {
        this.day=day;
        this.checklist=checklist;
        this.style = style;
        this.mood=checklist!=null ? (style==WidgetStyle.VOLDEMORT
                ? Voldemort.checklistMood(checklist.tasks) : checklist.tasks.mood())
                : day!=null ? day.mood : style==WidgetStyle.VOLDEMORT ? Voldemort.goalFace(face)
                : face==VICTORY ? 10 : face==CALM ? 11 : face%12;
        this.message = checklist!=null?"":style.hasGallery() && day!=null ? style.companion().cue(day) : style.message(face);
        this.remaining = remaining;
        this.total = total;
        this.face = face;
        this.featured = featured;
        this.headline = headline;
        this.detail = detail;
    }

    WidgetState styled(WidgetStyle style) {
        return new WidgetState(remaining,total,face,featured,headline,detail,style,day,checklist);
    }

    static WidgetState tasks(DailyEntry entry,boolean showName,WidgetStyle style) {
        Checklist tasks=entry.tasks;
        return new WidgetState(tasks.size()-tasks.done,tasks.size(),tasks.complete()?VICTORY:tasks.done==0?0:1,
                0,tasks.count()+" done",showName?tasks.active():"",style,null,entry);
    }

    boolean canComplete() {
        return checklist!=null && remaining>0 && !detail.isEmpty();
    }
    static WidgetState focus(FocusDay day,boolean showName,WidgetStyle style) {
        String title=day.due==0?"At 7 AM":day.open==0?(day.hour==23?"All done":"Logged"):day.open+" left";
        String sub=day.due==0?(showName?day.goal:"First check-in"):day.open==0?
                day.logged+" of "+day.due+" logged":showName?day.goal:"";
        int index=day.open==0?(day.due==0?CALM:VICTORY):Math.floorMod(day.date.getDayOfYear()+day.hour,14);
        return new WidgetState(day.open,day.due,index,0,title,sub,style,day);
    }

    static WidgetState read(List<Goal> goals, LocalDateTime now, ToLongFunction<Goal> recorded,
                            boolean showName) {
        List<Goal> open = new ArrayList<>();
        int total = 0, start = 1439, end = 0;
        long latest = -1;
        for (Goal g : goals) {
            if (!g.active(now.toLocalDate())) continue;
            total++;
            long time = recorded.applyAsLong(g);
            if (time >= 0) {
                latest = Math.max(latest, time);
            } else {
                open.add(g);
                start = Math.min(start, g.first);
                end = Math.max(end, g.last);
            }
        }
        int n = open.size();
        if (total == 0) {
            return new WidgetState(0, 0, CALM, 0, goals.isEmpty() ? "No goals" : "Rest day",
                    goals.isEmpty() ? "Tap to get started" : "Nothing scheduled");
        }
        if (n == 0) {
            long hour = now.withMinute(0).withSecond(0).withNano(0)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            return new WidgetState(0, total, latest >= hour ? VICTORY : CALM, 0, "All done",
                    total + " of " + total + " complete");
        }
        int elapsed = Goal.minute(now) - start;
        int span = Math.max(60, end - start + 1);
        int stage = elapsed < 0 ? 0 : Math.min(2, 3 * elapsed / span);
        // A different shuffle every day. A stable board keeps its face through redraws.
        int[] choices = STAGES[stage].clone();
        long day = now.toLocalDate().toEpochDay();
        Random random = new Random(day * 314159L + stage * 619L);
        for (int i = choices.length - 1; i > 0; i--) {
            int pick = random.nextInt(i + 1);
            int swap = choices[pick]; choices[pick] = choices[i]; choices[i] = swap;
        }
        int hour = now.getHour();
        int face = choices[(hour + n - 1) % choices.length];
        Goal focus = open.get((int)Math.floorMod(day + hour, (long)n));
        String detail = showName ? focus.title : "";
        return new WidgetState(n, total, face, focus.id, n + " left", detail);
    }

    String description() {
        if (checklist!=null) return headline+". "+(detail.isEmpty()?"":detail+". ")+"Open Today.";
        if(day!=null) return (remaining==0?headline:remaining+(remaining==1?" check-in left":" check-ins left"))
                +". "+detail+". "+message+" Open Today.";
        if (remaining == 0) return headline + ". " + detail + ". Open GoalPulse.";
        return remaining + (remaining == 1 ? " goal left. " : " goals left. ") + (detail.isEmpty() ? "" : detail + ". ") + message + " Open Today.";
    }

    LocalDateTime nextVisualUpdate(LocalDateTime now) {
        if (checklist!=null) return now.toLocalDate().plusDays(1).atStartOfDay();
        if (day!=null) return FocusDay.next(now);
        if (remaining > 0 || face == VICTORY)
            return now.withMinute(0).withSecond(0).withNano(0).plusHours(1);
        return now.toLocalDate().plusDays(1).atStartOfDay();
    }
}
