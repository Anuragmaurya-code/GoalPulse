package dev.goalpulse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** A sync belongs to a local day. A recurring task can have a different row on every day. */
final class Inbox {
    static LocalDateTime slot(LocalDateTime now) {
        LocalDate day=now.toLocalDate();
        if (now.getHour()<10) return day.minusDays(1).atTime(22,0);
        return day.atTime(now.getHour()<22?10:22,0);
    }

    static LocalDate target(LocalDateTime now) {
        return now.toLocalDate().plusDays(now.getHour()>=22?1:0);
    }

    static LocalDate date(String timestamp,ZoneId device,String zone,boolean allDay,boolean floating) {
        if (timestamp==null || timestamp.isEmpty()) return null;
        if (timestamp.length()==10) return LocalDate.parse(timestamp);
        String iso=timestamp.replaceFirst("([+-]\\d\\d)(\\d\\d)$","$1:$2");
        if (iso.indexOf('Z')<0 && !iso.matches(".*[+-]\\d\\d:\\d\\d$"))
            return LocalDateTime.parse(iso).toLocalDate();
        OffsetDateTime t=OffsetDateTime.parse(iso);
        ZoneId calendar=device;
        if ((allDay || floating) && zone!=null && !zone.isEmpty()) {
            try { calendar=ZoneId.of(zone); } catch(java.time.DateTimeException unknown) { /* Device time. */ }
        }
        return t.atZoneSameInstant(calendar).toLocalDate();
    }

    static boolean inbox(String project) {
        return project!=null && project.matches("(?i)inbox[A-Za-z0-9_-]*");
    }

    static final class Row {
        final String project,id,title;
        final LocalDate day;
        Row(LocalDate day,String project,String id,String text) {
            this.day=day;this.project=project;this.id=id;
            title=DailyEntry.clean(text.replaceAll("[\\p{Cc}\\u2028\\u2029]+"," "));
        }
        String key() { return project+"/"+id; }
        boolean sameTask(Row other) {
            return day.equals(other.day) && key().equals(other.key())
                    && normal(title).equals(normal(other.title));
        }
        boolean valid(LocalDate requested) {
            return requested.equals(day) && inbox(project) && id.matches("[A-Za-z0-9_-]{1,128}")
                    && !title.isEmpty();
        }
    }

    static final class Link {
        final String project,id;
        int index;
        boolean queued;
        Link(String project,String id,int index,boolean queued) {
            this.project=project;this.id=id;this.index=index;this.queued=queued;
        }
        String key() { return project+"/"+id; }
    }

    // Mirror the editor's title-and-occurrence mapping. If the number of copies
    // changes ambiguously, detach the link instead of completing a different task.
    static void remap(List<Link> links,Checklist old,Checklist updated) {
        Map<String,List<Integer>> positions=new HashMap<>();
        for (int i=0;i<updated.size();i++)
            positions.computeIfAbsent(updated.items.get(i),k->new ArrayList<>()).add(i);
        Map<String,Integer> counts=new HashMap<>();
        int[] occurrence=new int[old.size()];
        for (int i=0;i<old.size();i++) {
            String t=old.items.get(i);
            occurrence[i]=counts.getOrDefault(t,0);
            counts.put(t,occurrence[i]+1);
        }
        for (Link l:links) {
            if (l.index<0) continue;
            String title=old.items.get(l.index);
            List<Integer> indices=positions.get(title);
            l.index=indices==null || indices.size()!=counts.get(title)?-1:indices.get(occurrence[l.index]);
            if (l.index<0) l.queued=false;
        }
    }

    // A suggestion is not a write target. Only an explicit confirmation may promote
    // an existing local line to a link or submit an older checkmark.
    static final class Match {
        final Row remote;
        final int index;
        final boolean linked;
        Match(Row remote,int index,boolean linked) {
            this.remote=remote;
            this.index=index;
            this.linked=linked;
        }

        Link confirm(DailyEntry current,long revision,Match latest,List<Link> links) {
            if (latest==null || latest.index!=index || latest.linked!=linked
                    || !remote.sameTask(latest.remote) || !remote.valid(current.date)
                    || current.revision!=revision || index<0 || index>=current.tasks.size()
                    || !normal(current.tasks.items.get(index)).equals(normal(remote.title))) return null;
            boolean found=false;
            for (Link link:links) {
                if (link.index!=index && !link.key().equals(remote.key())) continue;
                if (link.index!=index || !link.key().equals(remote.key()) || link.queued) return null;
                found=true;
            }
            if (found!=linked || (linked && !current.tasks.checked(index))) return null;
            return new Link(remote.project,remote.id,index,current.tasks.checked(index));
        }
    }

    static final class Merge {
        final String plan;
        final Checklist tasks;
        final Map<Integer,Match> matches=new HashMap<>();
        int added,finished,updated,skipped,ambiguous;
        Merge(DailyEntry before,List<Link> links,List<Row> open,Set<String> completed) {
            List<String> names=new ArrayList<>(before.tasks.items);
            StringBuilder bits=new StringBuilder(before.tasks.checks);
            Map<String,Link> index=new HashMap<>();
            Set<Integer> attached=new HashSet<>();
            for (Link l:links) {
                index.put(l.key(),l);
                if (l.index>=0) attached.add(l.index);
            }
            Set<String> local=new HashSet<>();
            for (int i=0;i<names.size();i++) if (!attached.contains(i)) local.add(normal(names.get(i)));
            int length=String.join("\n",names).length();
            Set<String> live=new HashSet<>();
            Map<String,Row> unique=new HashMap<>();
            Set<String> repeated=new HashSet<>();
            for (Row row:open) {
                if (!row.valid(before.date) || !live.add(row.key())) continue;
                String name=normal(row.title);
                if (unique.put(name,row)!=null) repeated.add(name);
                Link l=index.get(row.key());
                if (l==null) {
                    // Manual tasks are never silently turned into remote write targets.
                    if (local.contains(name)) continue;
                    int extra=row.title.length()+(names.isEmpty()?0:1);
                    if (length+extra>DailyEntry.GOAL_LIMIT) {skipped++;continue;}
                    links.add(new Link(row.project,row.id,names.size(),false));
                    names.add(row.title);
                    bits.append('0');
                    length+=extra;
                    added++;
                } else if (l.index>=0 && !l.queued && !normal(names.get(l.index)).equals(name)) {
                    int delta=row.title.length()-names.get(l.index).length();
                    if (length+delta>DailyEntry.GOAL_LIMIT) {skipped++;continue;}
                    names.set(l.index,row.title);
                    length+=delta;
                    updated++;
                }
            }
            // Absence from the Inbox is never proof of completion.
            for (Link l:links) if (l.index>=0 && completed.contains(l.key()) && !live.contains(l.key())) {
                if (bits.charAt(l.index)=='0') { bits.setCharAt(l.index,'1');finished++; }
                l.queued=false;
            }
            plan=String.join("\n",names);
            tasks=new Checklist(plan,bits.toString(),before.tasks.current);

            // Compare the final list, including any renames. Don't guess when either
            // side has duplicate names. Keep deleted and detached IDs detached.
            Map<String,Integer> positions=new HashMap<>();
            for (int i=0;i<names.size();i++) {
                String name=normal(names.get(i));
                positions.put(name,positions.containsKey(name)?-1:i);
            }
            for (Map.Entry<String,Row> pair:unique.entrySet()) {
                String name=pair.getKey();
                Row item=pair.getValue();
                Integer pos=positions.get(name);
                if (pos==null) continue;
                if (pos<0 || repeated.contains(name)) {
                    if (local.contains(name)) ambiguous++;
                    continue;
                }
                Link l=index.get(item.key());
                if (l==null && local.contains(name) && !attached.contains(pos))
                    matches.put(pos,new Match(item,pos,false));
                else if (l!=null && l.index==pos && !l.queued && tasks.checked(pos))
                    matches.put(pos,new Match(item,pos,true));
            }
        }
        boolean changed() { return added+finished+updated>0; }
    }

    private static String normal(String s) { return s.trim().replaceAll("\\s+"," ").toLowerCase(Locale.ROOT); }

    // New imports can arrive while the evening editor is already open.
    static String mergeDraft(String base,String draft,String latest) {
        if (base.equals(latest)) return draft;
        if (base.equals(draft)) return latest;
        Map<String,Integer> counts=new HashMap<>();
        for(String title:new Checklist(base,"",0).items) counts.put(title,counts.getOrDefault(title,0)+1);
        List<String> extra=new ArrayList<>();
        for(String title:new Checklist(latest,"",0).items) {
            int count=counts.getOrDefault(title,0);
            if (count==0) extra.add(title); else counts.put(title,count-1);
        }
        return new Checklist(String.join("\n",extra),"",0).carryInto(draft);
    }

    private Inbox() {}
}
