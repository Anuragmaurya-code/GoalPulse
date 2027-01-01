package dev.goalpulse;

import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Reminders provide the local clock. Android provides network availability and retry. */
final class TickSync {
    static final String ACTION="dev.goalpulse.SYNC_INBOX";
    // Refresh once after upgrading so existing local checkmarks can be reviewed.
    private static final String LAST="inboxMatchSlot", REQUEST="inboxRequest", STATUS="inboxStatus",
            WRITE="inboxComplete", BLOCKED="inboxBlocked";
    private static final int JOB=2410;
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private static volatile int generation;
    private static boolean busy;
    interface Finish { void done(boolean retry); }

    static boolean enabled(Store db) { return TickToken.saved(db) && !db.prefs.getBoolean(BLOCKED,false); }
    static boolean writes(Store db) { return enabled(db) && db.prefs.getBoolean(WRITE,false); }
    static boolean busy() { return busy; }
    static String status(Store db) {
        return busy?"Syncing Inbox…":db.prefs.getString(STATUS,"");
    }

    static void setWrites(Store db,boolean enabled) {
        db.prefs.edit().putBoolean(WRITE,enabled).apply();
        if (!enabled) TickDb.pause(db);
    }

    static void disconnect(Context context) {
        Store db=Store.get(context);
        generation++;
        context.getSystemService(JobScheduler.class).cancel(JOB);
        SharedPreferences.Editor edit=db.prefs.edit().remove(WRITE).remove(REQUEST)
                .remove(LAST).remove(STATUS).remove(BLOCKED);
        TickToken.forget(edit);
        edit.apply();
        TickDb.unlink(db);
        Reminders.sync(context);
    }

    static PendingIntent button(Context c) {
        return PendingIntent.getBroadcast(c,JOB,new Intent(c,ReminderReceiver.class).setAction(ACTION),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void request(Context c,LocalDate day) {
        Store db=Store.get(c);
        if (!enabled(db)) return;
        db.prefs.edit().putString(REQUEST,day.toString()).apply();
        arm(c,db,LocalDateTime.now());
    }

    private static boolean due(Store db,LocalDateTime now) {
        return !Inbox.slot(now).toString().equals(db.prefs.getString(LAST,""));
    }

    static LocalDateTime arm(Context c,Store db,LocalDateTime now) {
        if (!enabled(db) || !db.started()) return null;
        if (due(db,now) || db.prefs.contains(REQUEST) || TickDb.pending(db)>0) {
            JobScheduler jobs=c.getSystemService(JobScheduler.class);
            if (jobs.getPendingJob(JOB)==null) {
                JobInfo job=new JobInfo.Builder(JOB,new ComponentName(c,TickJob.class))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPersisted(true)
                        .setBackoffCriteria(5*60_000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                        .build();
                if (jobs.schedule(job)==JobScheduler.RESULT_FAILURE)
                    db.prefs.edit().putString(STATUS,"Sync waiting. Tap Sync now to retry.").apply();
            }
        }
        return Inbox.slot(now).plusHours(12);
    }

    static void manual(Context context,LocalDate day,String connecting) {
        if (busy) {
            Toast.makeText(context,"Already syncing your Inbox",Toast.LENGTH_SHORT).show();
            return;
        }
        Store db=Store.get(context);
        if (connecting==null) {
            if (!enabled(db)) return;
            db.prefs.edit().putString(REQUEST,day.toString()).apply();
        }
        run(context,day,connecting,null);
    }

    static boolean startJob(Context context,Finish finish) {
        Store db=Store.get(context);
        if (!enabled(db) || !db.started()) return false;
        LocalDateTime now=LocalDateTime.now();
        String requested=db.prefs.getString(REQUEST,"");
        LocalDate day=requested.isEmpty()?null:LocalDate.parse(requested);
        if (day!=null && day.isBefore(now.toLocalDate())) {
            db.prefs.edit().remove(REQUEST).apply();
            day=now.toLocalDate();
        }
        if (day==null && due(db,now)) day=Inbox.target(now);
        if (day==null && TickDb.pending(db)==0) return false;
        if (busy) {
            MAIN.post(()->finish.done(true));
            return true;
        }
        run(context,day,null,finish);
        return true;
    }

    private static final class Result {
        List<Inbox.Row> rows;
        Set<String> completed=Collections.emptySet();
        String error,sealed;
        int sent,skipped;
        boolean retry,blocked,partial;
    }

    private static void run(Context context,LocalDate day,String connecting,Finish finish) {
        Context app=context.getApplicationContext();
        Store db=Store.get(app);
        LocalDateTime now=LocalDateTime.now();
        ZoneId zone=ZoneId.systemDefault();
        int session=generation;
        busy=true;
        PulseActivity.refreshIfVisible();
        IO.execute(()->{
            Result result=new Result();
            try {
                String token;
                try {
                    token=connecting==null?TickToken.read(db):connecting;
                    if (connecting!=null) result.sealed=TickToken.seal(token);
                } catch(Exception unavailable) {
                    result.blocked=true;
                    throw new TickApi.Failure(-1);
                }
                TickApi api=new TickApi(token,zone);
                if (session!=generation) return;
                if (day!=null) {
                    result.rows=api.open(day);
                    if (connecting==null) {
                        try { result.completed=api.completed(day,TickDb.links(db,day),result.rows); }
                        catch (IOException | org.json.JSONException incomplete) { result.partial=true; }
                    }
                }
                if (connecting==null && writes(db) && session==generation)
                    push(db,api,session,day,result);
            } catch(TickApi.Failure failure) {
                int code=failure.code;
                result.blocked=code==-1 || code==401 || code==403;
                result.error=code==-1?"Phone key unavailable. Disconnect and reconnect TickTick.":
                        result.blocked?"TickTick denied access. Check the token and permissions.":
                        code==429?"TickTick is busy. Retrying later.":"TickTick returned HTTP "+code+". Check sync settings.";
                result.retry=code==429 || code>=500 || code==408;
                if (!result.retry && !result.blocked && session==generation && TickDb.pending(db)>0) {
                    result.error+=" Checkmarks kept locally.";
                    TickDb.pause(db);
                }
            } catch(IOException offline) {
                result.error=connecting==null?"Waiting for a connection. Sync will retry.":"Couldn’t reach TickTick. Check your connection and try again.";
                result.retry=true;
            } catch(Exception invalid) {
                result.error="Couldn’t read the TickTick response. Try Sync now.";
                result.retry=true;
            } finally {
                MAIN.post(()->apply(app,session,day,now,zone,result,finish));
            }
        });
    }

    private static void push(Store db,TickApi api,int session,LocalDate day,Result result) throws Exception {
        Map<LocalDate,List<Inbox.Row>> live=new HashMap<>();
        if (result.rows!=null) live.put(day,result.rows);
        for (Inbox.Row row:TickDb.queue(db)) {
            if (session!=generation || !writes(db)) return;
            if(!live.containsKey(row.day)) live.put(row.day,api.open(row.day));
            // Only complete the exact open occurrence originally imported. Never advance
            // a recurring task a second time after a lost response, move or rename.
            boolean same=false;
            for(Inbox.Row remote:live.get(row.day)) {
                if(remote.sameTask(row)) { same=true;break; }
            }
            if(session!=generation || !writes(db) || !TickDb.pending(db,row)) continue;
            if (same) {
                try { api.complete(row); result.sent++; }
                catch(TickApi.Failure failure) {
                    if(failure.code!=404 && failure.code!=410) throw failure;
                    result.skipped++;
                }
                // The read happened before the POST. Do not offer that checkmark again.
                live.get(row.day).removeIf(remote->remote.key().equals(row.key()));
            } else result.skipped++;
            if(session==generation) TickDb.acknowledge(db,row);
        }
    }

    private static void apply(Context app,int session,LocalDate day,LocalDateTime now,ZoneId zone,
                              Result result,Finish finish) {
        busy=false;
        if (session!=generation) { if (finish!=null) finish.done(false);return; }
        Store db=Store.get(app);
        SharedPreferences.Editor prefs=db.prefs.edit();
        boolean connecting=result.sealed!=null && !TickToken.saved(db);
        String status=result.error;
        boolean changed=false;
        if (status==null) {
            if (connecting) {
                TickToken.save(prefs,result.sealed);
                prefs.remove(BLOCKED).putBoolean(WRITE,false);
            }
            StringBuilder summary=new StringBuilder();
            if (day!=null) {
                Inbox.Merge m=TickDb.merge(db,day,result.rows,result.completed);
                changed=m.changed();
                summary.append(day.format(DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH)))
                        .append(" · ").append(m.added).append(" added");
                if(m.updated>0) summary.append(" · ").append(m.updated).append(" renamed");
                if(m.finished>0) summary.append(" · ").append(m.finished).append(" completed");
                if(m.skipped>0) summary.append(" · ").append(m.skipped).append(" too long to fit");
                if (day.equals(LocalDate.now()) && writes(db)) {
                    if (!m.matches.isEmpty()) summary.append(" · ").append(m.matches.size()).append(" to review in Today");
                    if (m.ambiguous>0) summary.append(" · duplicate names left unlinked");
                }
            }
            if (result.partial) summary.append(" · completion lookup unavailable");
            if (result.sent>0) summary.append(summary.length()>0?" · ":"").append(result.sent).append(" sent");
            if (result.skipped>0) summary.append(summary.length()>0?" · ":"").append(result.skipped).append(" no longer match");
            status=summary.length()==0?"Inbox up to date":summary.toString();
        } else if(result.blocked && TickToken.saved(db)) {
            prefs.putBoolean(BLOCKED,true);
            TickDb.pause(db);
        }
        if (day!=null && !result.retry && zone.equals(ZoneId.systemDefault())) {
            if(day.equals(Inbox.target(now)) && (TickToken.saved(db) || result.error==null))
                prefs.putString(LAST,Inbox.slot(now).toString());
            if (day.toString().equals(db.prefs.getString(REQUEST,""))) prefs.remove(REQUEST);
        }
        prefs.putString(STATUS,status).apply();
        if (changed) ReportWallpaper.check(app,null);
        if (finish!=null) finish.done(enabled(db) && !result.blocked && (result.retry ||
                db.prefs.contains(REQUEST) || TickDb.pending(db)>0 || due(db,LocalDateTime.now())));
        Reminders.sync(app);
        PulseActivity.inboxChanged();
        if (finish==null && PulseActivity.inFront()) Toast.makeText(app,status,Toast.LENGTH_LONG).show();
    }
    private TickSync() {}
}
