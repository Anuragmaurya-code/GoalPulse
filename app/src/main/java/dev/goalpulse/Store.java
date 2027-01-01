package dev.goalpulse;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Short, serialized reads and writes on the app's main thread. Images never enter the database. */
final class Store extends SQLiteOpenHelper {
    private static Store instance;
    final SharedPreferences prefs;
    static Store get(Context c) {
        if (instance == null) instance = new Store(c.getApplicationContext());
        return instance;
    }

    private Store(Context c) {
        super(c, "pulse.db", null, 7);
        prefs = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("staticLogo",false)) retireLegacyShortcut(c);
        if (prefs.contains("wall") || prefs.contains("lastBoard") || prefs.contains("theme")) {
            prefs.edit().remove("wall").remove("theme").remove("position").remove("wallError")
                    .remove("lastBoard").remove("wallId").remove("updated").apply();
        }
    }

    // One upgrade only. A previously pinned item remains a usable, static app shortcut.
    private void retireLegacyShortcut(Context c) {
        android.content.pm.ShortcutManager sm=c.getSystemService(android.content.pm.ShortcutManager.class);
        final String id="goalpulse.mood";
        try {
            for (android.content.pm.ShortcutInfo pin:sm.getPinnedShortcuts()) {
                if (!id.equals(pin.getId())) continue;
                android.content.pm.ShortcutInfo fixed=new android.content.pm.ShortcutInfo.Builder(c,id)
                        .setIcon(android.graphics.drawable.Icon.createWithResource(c,R.mipmap.launcher)).build();
                if (!sm.updateShortcuts(java.util.Collections.singletonList(fixed))) return;
            }
            for (android.content.pm.ShortcutInfo item:sm.getDynamicShortcuts())
                if (id.equals(item.getId())) sm.removeDynamicShortcuts(java.util.Collections.singletonList(id));
            prefs.edit().remove("followVoldemortMood").putBoolean("staticLogo",true).apply();
        } catch (RuntimeException unavailable) {
            android.util.Log.w("GoalPulse","Legacy shortcut cleanup deferred",unavailable);
        }
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE goals (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, prompt TEXT,"
                + " first INTEGER, last INTEGER, every INTEGER, days INTEGER, enabled INTEGER,"
                + " pinned INTEGER, journal INTEGER, sent INTEGER)");
        db.execSQL("CREATE TABLE entries (goal INTEGER, slot TEXT, title TEXT, note TEXT,"
                + " recorded INTEGER, PRIMARY KEY(goal, slot))");
        db.execSQL("CREATE INDEX recent ON entries(recorded DESC)");
        addFocus(db);
        addActivities(db);
        addDaily(db);
        addChecklist(db);
        TickDb.create(db);
        TickDb.createMatches(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion<2) addFocus(db);
        if (oldVersion<3) addActivities(db);
        if (oldVersion<4) addDaily(db);
        if (oldVersion<5) addChecklist(db);
        if (oldVersion<6) TickDb.create(db);
        if (oldVersion<7) TickDb.createMatches(db);
    }

    private static void addChecklist(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE daily_log ADD COLUMN checks TEXT NOT NULL DEFAULT ''");
        db.execSQL("ALTER TABLE daily_log ADD COLUMN selected INTEGER NOT NULL DEFAULT 0");
        db.execSQL("ALTER TABLE daily_log ADD COLUMN revision INTEGER NOT NULL DEFAULT 0");
    }

    private static void addDaily(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE daily_log (day TEXT PRIMARY KEY NOT NULL,"
                +" plan TEXT NOT NULL DEFAULT '', completed TEXT NOT NULL DEFAULT '',"
                +" prompted INTEGER NOT NULL DEFAULT 0)");
    }

    private static DailyEntry daily(Cursor c) {
        return new DailyEntry(LocalDate.parse(c.getString(0)),c.getString(1),c.getString(2),
                c.getString(3),c.getInt(4),c.getLong(5));
    }

    DailyEntry daily(LocalDate day) {
        try (Cursor c=getReadableDatabase().rawQuery("SELECT day,plan,completed,checks,selected,revision FROM daily_log WHERE day=?",
                new String[]{day.toString()})) {
            return c.moveToFirst()?daily(c):new DailyEntry(day,"","");
        }
    }

    List<DailyEntry> dailyHistory(int limit) {
        List<DailyEntry> list=new ArrayList<>();
        try (Cursor c=getReadableDatabase().rawQuery(
                "SELECT day,plan,completed,checks,selected,revision FROM daily_log ORDER BY day DESC LIMIT ?",
                new String[]{Integer.toString(limit)})) {
            while (c.moveToNext()) list.add(daily(c));
        }
        return list;
    }

    private static void ensureDay(SQLiteDatabase db,LocalDate day) {
        db.execSQL("INSERT OR IGNORE INTO daily_log(day) VALUES (?)",new String[]{day.toString()});
    }

    // Invalidate pending widget and notification actions on every plan or status change.
    private void plan(SQLiteDatabase db,LocalDate date,String text) {
        DailyEntry previous=daily(date);
        if (text.equals(previous.goal)) return;
        Checklist tasks=previous.tasks.edit(text);
        TickDb.edit(this,previous,tasks);
        db.execSQL("UPDATE daily_log SET plan=?,checks=?,selected=?,revision=revision+1 WHERE day=?",
                new Object[]{text,tasks.checks,tasks.current,date.toString()});
    }

    boolean updateTasks(DailyEntry entry,Checklist tasks) {
        if (!entry.tasks.items.equals(tasks.items)) throw new IllegalArgumentException("Different plan");
        ContentValues values=new ContentValues();
        values.put("checks",tasks.checks);
        values.put("selected",tasks.current);
        values.put("revision",entry.revision+1);
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            if (db.update("daily_log",values,"day=? AND revision=?",
                    new String[]{entry.date.toString(),Long.toString(entry.revision)})!=1) return false;
            TickDb.toggled(this,entry,tasks);
            db.setTransactionSuccessful();
            return true;
        } finally { db.endTransaction(); }
    }

    // Each date owns both fields. A review writes across dates without touching either neighbour.
    void saveDaily(DailyEntry entry) {
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            ensureDay(db,entry.date);
            plan(db,entry.date,entry.goal);
            db.execSQL("UPDATE daily_log SET completed=? WHERE day=?",
                    new String[]{entry.completed,entry.date.toString()});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    void saveReview(LocalDate date,String result,String plan) {
        DailyEntry day=new DailyEntry(date,"",result);
        DailyEntry next=new DailyEntry(date.plusDays(1),plan,"");
        if (!day.reviewedWith(next)) throw new IllegalArgumentException("Both parts are required");
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            ensureDay(db,date);
            ensureDay(db,next.date);
            db.execSQL("UPDATE daily_log SET completed=? WHERE day=?",new String[]{day.completed,date.toString()});
            plan(db,next.date,next.goal);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    void markReviewDue(LocalDateTime now) {
        String first=prefs.getString("dailyFirst","");
        if (first.isEmpty()) {
            first=now.toLocalDate().toString();
            prefs.edit().putString("dailyFirst",first).apply();
        }
        LocalDate date=DailyEntry.latest(now);
        if (date.isBefore(LocalDate.parse(first)) || date.toString().equals(prefs.getString("dailyMarked",""))) return;
        SQLiteDatabase db=getWritableDatabase();
        ensureDay(db,date);
        db.execSQL("UPDATE daily_log SET prompted=1 WHERE day=?",new String[]{date.toString()});
        prefs.edit().putString("dailyMarked",date.toString()).apply();
    }

    LocalDate pendingReview(LocalDateTime now) {
        try (Cursor c=getReadableDatabase().rawQuery(
                "SELECT a.day FROM daily_log a LEFT JOIN daily_log b ON b.day=date(a.day,'+1 day')"
                +" WHERE a.prompted=1 AND a.day<=? AND (a.completed='' OR COALESCE(b.plan,'')='')"
                +" ORDER BY a.day DESC LIMIT 1",new String[]{DailyEntry.latest(now).toString()})) {
            return c.moveToFirst()?LocalDate.parse(c.getString(0)):null;
        }
    }

    private static void addFocus(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE focus_log (day TEXT NOT NULL, hour INTEGER NOT NULL CHECK(hour BETWEEN 7 AND 23),"
                +" activity INTEGER NOT NULL CHECK(activity BETWEEN 0 AND 6), goal TEXT NOT NULL, note TEXT NOT NULL,"
                +" PRIMARY KEY(day,hour))");
    }

    private static void addActivities(SQLiteDatabase db) {
        db.execSQL("ALTER TABLE focus_log ADD COLUMN activity_name TEXT");
        db.execSQL("CREATE TABLE custom_activity (normalized TEXT PRIMARY KEY, name TEXT NOT NULL,"
                +" category INTEGER NOT NULL CHECK(category IN (0,5,6)))");
    }

    List<FocusDay.Choice> activities() {
        List<FocusDay.Choice> choices=new ArrayList<>();
        try (Cursor c=getReadableDatabase().rawQuery(
                "SELECT name,category FROM custom_activity ORDER BY rowid DESC",null)) {
            while (c.moveToNext()) choices.add(new FocusDay.Choice(c.getString(0),c.getInt(1)));
        }
        for (int i=0;i<FocusDay.ACTIVITIES.length;i++) choices.add(new FocusDay.Choice(null,i));
        return choices;
    }

    boolean focus() { return prefs.getBoolean("focusMode",true); }
    boolean started() { return prefs.getBoolean("started",false); }

    QuietHours quietHours() {
        return new QuietHours(prefs.getInt("quietMode",QuietHours.OFF),
                prefs.getInt("quietFrom",QuietHours.DEFAULT_FROM),
                prefs.getInt("quietUntil",QuietHours.DEFAULT_UNTIL),
                LocalDate.ofEpochDay(prefs.getLong("quietDay",0)));
    }

    void saveQuietHours(QuietHours hours) {
        prefs.edit().putInt("quietMode",hours.mode).putInt("quietFrom",hours.from)
                .putInt("quietUntil",hours.until).putLong("quietDay",hours.onceDate.toEpochDay()).apply();
    }
    String primary() { return prefs.getString("focusTitle","Job switch"); }

    private List<FocusDay.Log> logs(String suffix,String... args) {
        List<FocusDay.Log> result=new ArrayList<>();
        try (Cursor c=getReadableDatabase().rawQuery("SELECT day,hour,activity,goal,note,activity_name FROM focus_log "+suffix,args)) {
            while (c.moveToNext()) result.add(new FocusDay.Log(LocalDate.parse(c.getString(0)),c.getInt(1),
                    new FocusDay.Choice(c.getString(5),c.getInt(2)),c.getString(3),c.getString(4)));
        }
        return result;
    }
    FocusDay focusDay(LocalDateTime now) {
        return new FocusDay(now,primary(),logs("WHERE day=?",now.toLocalDate().toString()));
    }
    List<FocusDay.Log> history(int limit) {
        return logs("ORDER BY day DESC,hour DESC LIMIT ?",String.valueOf(limit));
    }
    boolean saveHour(FocusDay.Log log) {
        if (!focus() || !FocusDay.available(log.day,log.hour,LocalDateTime.now())) return false;
        ContentValues cv=new ContentValues();
        cv.put("day",log.day.toString());
        cv.put("hour",log.hour);
        cv.put("activity",log.activity);
        cv.put("goal",log.goal);
        cv.put("note",log.note);
        cv.put("activity_name",log.name);
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            if (!log.name.equals(FocusDay.ACTIVITIES[log.activity])) {
                db.execSQL("INSERT OR IGNORE INTO custom_activity(normalized,name,category) VALUES (?,?,?)",
                        new Object[]{FocusDay.Choice.key(log.name),log.name,log.activity});
            }
            db.replaceOrThrow("focus_log",null,cv);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return true;
    }
    void removeHour(FocusDay.Log log) {
        if (FocusDay.available(log.day,log.hour,LocalDateTime.now()))
            getWritableDatabase().delete("focus_log","day=? AND hour=?",
                    new String[]{log.day.toString(),String.valueOf(log.hour)});
    }

    List<Goal> goals() {
        List<Goal> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM goals ORDER BY id", null)) {
            while (c.moveToNext()) {
                Goal g = new Goal();
                g.id = c.getInt(0);
                g.title = c.getString(1);
                g.prompt = c.getString(2);
                g.first = c.getInt(3);
                g.last = c.getInt(4);
                g.every = c.getInt(5);
                g.days = c.getInt(6);
                g.enabled = c.getInt(7) != 0;
                // Column 8 is unused. Keep the version 1 schema intact for in-place updates.
                g.journal = c.getInt(9) != 0;
                g.sentThrough = c.getLong(10);
                result.add(g);
            }
        }
        return result;
    }

    Goal find(int id) {
        for (Goal g : goals()) if (g.id == id) return g;
        return null;
    }

    void save(Goal g) {
        ContentValues cv = new ContentValues();
        cv.put("title", g.title);
        cv.put("prompt", g.prompt);
        cv.put("first", g.first);
        cv.put("last", g.last);
        cv.put("every", g.every);
        cv.put("days", g.days);
        cv.put("enabled", g.enabled);
        cv.put("journal", g.journal);
        // An edit or a new goal never generates reminders for an elapsed interval.
        g.sentThrough = Goal.stamp(LocalDateTime.now()) - (g.id == 0 ? 1 : 0);
        cv.put("sent", g.sentThrough);
        if (g.id == 0) g.id = (int) getWritableDatabase().insertOrThrow("goals", null, cv);
        else getWritableDatabase().update("goals", cv, "id=?", new String[]{"" + g.id});
    }

    void delivered(Goal g, long stamp) {
        if (stamp == g.sentThrough) return;
        g.sentThrough = stamp;
        ContentValues cv = new ContentValues();
        cv.put("sent", stamp);
        getWritableDatabase().update("goals", cv, "id=?", new String[]{"" + g.id});
    }

    void deleteGoal(int id) {
        getWritableDatabase().delete("goals", "id=?", new String[]{"" + id});
    }

    static final class Entry {
        final int id;
        final String key, title, note;
        final long when;
        Entry(int id, String key, String title, String note, long when) {
            this.id = id;
            this.key = key;
            this.title = title;
            this.note = note;
            this.when = when;
        }

        static Entry from(Cursor c) {
            return new Entry(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4));
        }
    }

    Entry entry(int id, String key) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM entries WHERE goal=? AND slot=?",
                new String[]{"" + id, key})) {
            return c.moveToFirst() ? Entry.from(c) : null;
        }
    }

    boolean done(Goal g, LocalDateTime now) { return entry(g.id, g.key(now)) != null; }

    void mark(int id, String key, String title, String note) {
        Entry old = entry(id, key);
        ContentValues cv = new ContentValues();
        cv.put("goal", id);
        cv.put("slot", key);
        cv.put("title", title);
        cv.put("note", note);
        cv.put("recorded", old == null ? System.currentTimeMillis() : old.when);
        getWritableDatabase().replaceOrThrow("entries", null, cv);
    }

    void unmark(int id, String key) {
        getWritableDatabase().delete("entries", "goal=? AND slot=?", new String[]{"" + id, key});
    }

    List<Entry> recent(int limit) {
        List<Entry> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT * FROM entries ORDER BY recorded DESC, goal DESC LIMIT " + limit, null)) {
            while (c.moveToNext()) out.add(Entry.from(c));
        }
        return out;
    }
}
