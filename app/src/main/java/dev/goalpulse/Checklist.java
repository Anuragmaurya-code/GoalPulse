package dev.goalpulse;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One nonblank plan line per task. Dates, review notes and hourly entries are independent. */
final class Checklist {
    final List<String> items;
    final String checks;
    final int current, done;

    private static List<String> lines(String plan) {
        List<String> list=new ArrayList<>();
        for (String raw:plan.split("\\r\\n|[\\n\\r\\u2028\\u2029]")) {
            String title=DailyEntry.clean(raw);
            if (!title.isEmpty()) list.add(title);
        }
        return list;
    }

    Checklist(String plan,String saved,int focus) {
        this(lines(plan),saved,focus);
    }

    private Checklist(List<String> tasks,String saved,int focus) {
        items=Collections.unmodifiableList(tasks);
        StringBuilder bits=new StringBuilder();
        int count=0;
        for (int i=0;i<size();i++) {
            boolean checked=i<saved.length() && saved.charAt(i)=='1';
            bits.append(checked?'1':'0');
            if (checked) count++;
        }
        checks=bits.toString();
        done=count;
        current=openFrom(focus>=0 && focus<size()?focus:0);
    }

    int size() { return items.size(); }
    boolean checked(int i) { return checks.charAt(i)=='1'; }
    boolean complete() { return size()>0 && done==size(); }
    int percent() { return size()==0?0:Math.round(100f*done/size()); }
    String active() { return current<0?"":items.get(current); }
    String count() { return done+"/"+size(); }
    int mood() { return complete()?10:done==0?7:percent()>=70?9:8; }

    private int openFrom(int start) {
        for (int i=0;i<size();i++) {
            int at=(start+i)%size();
            if (!checked(at)) return at;
        }
        return -1;
    }

    Checklist toggle(int i) {
        StringBuilder next=new StringBuilder(checks);
        next.setCharAt(i,checked(i)?'0':'1');
        return new Checklist(items,next.toString(),checked(i)?i:current);
    }

    Checklist advance() {
        return current<0?this:new Checklist(items,checks,openFrom(current+1));
    }

    // Match by text and occurrence, never transfer a tick to an unrelated replacement.
    Checklist edit(String plan) {
        List<String> changed=lines(plan);
        if (changed.equals(items)) return this;
        Map<String,ArrayDeque<Integer>> old=new HashMap<>();
        for(int i=0;i<size();i++) old.computeIfAbsent(items.get(i),k->new ArrayDeque<>()).add(i);
        StringBuilder bits=new StringBuilder();
        int focus=0;
        for (String title:changed) {
            ArrayDeque<Integer> q=old.get(title);
            Integer was=q==null?null:q.poll();
            if (was!=null && was==current) focus=bits.length();
            bits.append(was!=null && checked(was)?'1':'0');
        }
        return new Checklist(changed,bits.toString(),focus);
    }

    List<String> matching(boolean finished) {
        List<String> result=new ArrayList<>();
        for (int i=0;i<size();i++) if (checked(i)==finished) result.add(items.get(i));
        return result;
    }

    String carryInto(String draft) {
        Map<String,Integer> seen=new HashMap<>();
        for (String s:lines(draft)) seen.put(s,seen.getOrDefault(s,0)+1);
        StringBuilder result=new StringBuilder(draft.trim());
        for (String s:matching(false)) {
            int count=seen.getOrDefault(s,0);
            if (count>0) { seen.put(s,count-1); continue; }
            if (result.length()>0) result.append('\n');
            result.append(s);
        }
        return result.toString();
    }

    // The lock screen always includes the actionable item even on a long list.
    List<Integer> visible(int limit) {
        List<Integer> out=new ArrayList<>();
        if (limit<=0) return out;
        if (size()<=limit) {
            for (int i=0;i<size();i++) out.add(i);
        } else {
            if (current>=0) out.add(current);
            for (boolean checked:new boolean[]{false,true})
                for (int i=0;i<size() && out.size()<limit;i++)
                    if (i!=current && checked(i)==checked) out.add(i);
        }
        return out;
    }
}
