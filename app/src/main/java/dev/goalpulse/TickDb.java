package dev.goalpulse;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Collections;
import java.util.Set;

/** All changes to a checklist and its external row identities commit together. */
final class TickDb {
    static void create(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE inbox_link (day TEXT NOT NULL, project TEXT NOT NULL, task TEXT NOT NULL,"
                +" pos INTEGER NOT NULL, queued INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(day,project,task))");
    }

    static void createMatches(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE inbox_match (day TEXT NOT NULL, pos INTEGER NOT NULL, project TEXT NOT NULL,"
                +" task TEXT NOT NULL, title TEXT NOT NULL, linked INTEGER NOT NULL, PRIMARY KEY(day,pos))");
    }

    static Map<Integer,Inbox.Match> matches(Store store,LocalDate day) {
        Map<Integer,Inbox.Match> result=new HashMap<>();
        try (Cursor c=store.getReadableDatabase().rawQuery(
                "SELECT pos,project,task,title,linked FROM inbox_match WHERE day=?",new String[]{day.toString()})) {
            while (c.moveToNext()) {
                Inbox.Row remote=new Inbox.Row(day,c.getString(1),c.getString(2),c.getString(3));
                result.put(c.getInt(0),new Inbox.Match(remote,c.getInt(0),c.getInt(4)!=0));
            }
        }
        return result;
    }

    // Keep suggestions across process death without letting the worker send them.
    private static void remember(SQLiteDatabase db,LocalDate day,Inbox.Merge result) {
        LocalDate today=LocalDate.now();
        db.delete("inbox_match","day=? OR day<? OR day>?",
                new String[]{day.toString(),today.toString(),today.plusDays(1).toString()});
        if (day.isBefore(today) || day.isAfter(today.plusDays(1))) return;
        for (Inbox.Match m:result.matches.values())
            db.execSQL("INSERT INTO inbox_match(day,pos,project,task,title,linked) VALUES(?,?,?,?,?,?)",
                    new Object[]{day.toString(),m.index,m.remote.project,m.remote.id,m.remote.title,m.linked?1:0});
    }

    static boolean confirm(Store store,DailyEntry snapshot,Inbox.Match match) {
        LocalDate day=snapshot.date;
        if (!day.equals(LocalDate.now()) || !TickSync.writes(store) || TickSync.busy()) return false;
        SQLiteDatabase db=store.getWritableDatabase();
        db.beginTransaction();
        try {
            Inbox.Link link=match.confirm(store.daily(day),snapshot.revision,
                    matches(store,day).get(match.index),links(store,day));
            if (link==null) return false;
            put(db,day,Collections.singletonList(link));
            db.delete("inbox_match","day=? AND pos=?",new String[]{day.toString(),Integer.toString(match.index)});
            db.setTransactionSuccessful();
            return true;
        } finally { db.endTransaction(); }
    }

    static List<Inbox.Link> links(Store store,LocalDate day) {
        List<Inbox.Link> rows=new ArrayList<>();
        try(Cursor c=store.getReadableDatabase().rawQuery(
                "SELECT project,task,pos,queued FROM inbox_link WHERE day=?",new String[]{day.toString()})) {
            while (c.moveToNext()) rows.add(new Inbox.Link(c.getString(0),c.getString(1),c.getInt(2),c.getInt(3)!=0));
        }
        return rows;
    }

    private static void put(SQLiteDatabase db,LocalDate day,List<Inbox.Link> links) {
        String stamp=day.toString();
        for (Inbox.Link link:links)
            db.execSQL("INSERT OR REPLACE INTO inbox_link(day,project,task,pos,queued) VALUES(?,?,?,?,?)",
                    new Object[]{stamp,link.project,link.id,link.index,link.queued?1:0});
    }

    static void edit(Store store,DailyEntry before,Checklist after) {
        List<Inbox.Link> rows=links(store,before.date);
        Inbox.remap(rows,before.tasks,after);
        store.getWritableDatabase().delete("inbox_match","day=?",new String[]{before.date.toString()});
        put(store.getWritableDatabase(),before.date,rows);
    }

    static void toggled(Store store,DailyEntry before,Checklist after) {
        if (before.tasks.checks.equals(after.checks)) return;
        boolean send=TickSync.writes(store);
        SQLiteDatabase db=store.getWritableDatabase();
        for(int i=0;i<after.size();i++) if(before.tasks.checked(i)!=after.checked(i)) {
            db.delete("inbox_match","day=? AND pos=? AND linked=1",
                    new String[]{before.date.toString(),Integer.toString(i)});
            db.execSQL("UPDATE inbox_link SET queued=? WHERE day=? AND pos=?",
                    new Object[]{send && after.checked(i)?1:0,before.date.toString(),i});
        }
    }

    static Inbox.Merge merge(Store store,LocalDate day,List<Inbox.Row> rows,Set<String> completed) {
        SQLiteDatabase db=store.getWritableDatabase();
        db.beginTransaction();
        try {
            DailyEntry old=store.daily(day);
            List<Inbox.Link> links=links(store,day);
            Inbox.Merge result=new Inbox.Merge(old,links,rows,completed);
            if (result.changed()) {
                db.execSQL("INSERT OR IGNORE INTO daily_log(day) VALUES(?)",new Object[]{day.toString()});
                db.execSQL("UPDATE daily_log SET plan=?,checks=?,selected=?,revision=revision+1 WHERE day=?",
                        new Object[]{result.plan,result.tasks.checks,result.tasks.current,day.toString()});
            }
            put(db,day,links);
            remember(db,day,result);
            db.setTransactionSuccessful();
            return result;
        } finally { db.endTransaction(); }
    }

    static int pending(Store store) {
        return (int)android.database.DatabaseUtils.longForQuery(store.getReadableDatabase(),
                "SELECT count(*) FROM inbox_link WHERE queued=1",null);
    }

    static List<Inbox.Row> queue(Store store) {
        List<Inbox.Row> queue=new ArrayList<>();
        try(Cursor c=store.getReadableDatabase().rawQuery(
                "SELECT day,project,task,pos FROM inbox_link WHERE queued=1 ORDER BY day,pos LIMIT 30",null)) {
            while(c.moveToNext()) {
                LocalDate day=LocalDate.parse(c.getString(0));
                Checklist list=store.daily(day).tasks;
                int index=c.getInt(3);
                if(index>=0 && index<list.size() && list.checked(index))
                    queue.add(new Inbox.Row(day,c.getString(1),c.getString(2),list.items.get(index)));
            }
        }
        return queue;
    }

    static boolean pending(Store store,Inbox.Row row) {
        return android.database.DatabaseUtils.longForQuery(store.getReadableDatabase(),
                "SELECT count(*) FROM inbox_link WHERE day=? AND project=? AND task=? AND queued=1",
                new String[]{row.day.toString(),row.project,row.id})==1;
    }

    static void acknowledge(Store store,Inbox.Row row) {
        store.getWritableDatabase().execSQL("UPDATE inbox_link SET queued=0 WHERE day=? AND project=? AND task=?",
                new Object[]{row.day.toString(),row.project,row.id});
    }

    static void pause(Store store) {
        store.getWritableDatabase().execSQL("UPDATE inbox_link SET queued=0 WHERE queued=1");
    }

    static void unlink(Store store) {
        store.getWritableDatabase().delete("inbox_match",null,null);
        store.getWritableDatabase().delete("inbox_link",null,null);
    }

    private TickDb() {}
}
