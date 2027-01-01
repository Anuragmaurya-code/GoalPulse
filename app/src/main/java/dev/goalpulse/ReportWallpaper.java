package dev.goalpulse;

import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static dev.goalpulse.Ui.*;

/** Scheduled updates and edits use the latest dated entries, never yesterday's frozen preview. */
final class ReportWallpaper {
    private static final String FIRST="reportFirst", STATUS="reportStatus";
    private static final String SLOT="dailyWallpaperSlot", REV="dailyWallpaperRevision";
    private static final ExecutorService WRITER=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static String inFlight;

    static boolean enabled(Store db) { return db.prefs.contains(FIRST); }

    private static DayReport report(Store db,LocalDateTime now) {
        LocalDateTime end=DayReport.cutoff(now);
        LocalDate date=now.toLocalDate();
        return new DayReport(db.focusDay(end),now,db.daily(date.minusDays(1)),db.daily(date),db.focus());
    }

    static void hourChanged(Context c,LocalDate date) {
        if (date.equals(DailyEntry.latest(LocalDateTime.now()))) edited(c,date,date);
    }

    static void edited(Context c,LocalDate first,LocalDate last) {
        Store db=Store.get(c);
        if (!enabled(db)) return;
        LocalDate shown=LocalDate.now().minusDays(1);
        if (last.isBefore(shown) || first.isAfter(shown.plusDays(1))) return;
        SharedPreferences p=db.prefs;
        p.edit().putInt(REV,p.getInt(REV,0)+1).apply();
        check(c,null);
    }

    static void check(Context context,BroadcastReceiver receiver) {
        Store db=Store.get(context);
        if (!db.started() || !enabled(db)) return;
        LocalDateTime now=LocalDateTime.now();
        String key="dark-lord/"+DayReport.slot(now)+"/"+db.prefs.getInt(REV,0)+"/"+db.focus()
                +"/"+db.daily(now.toLocalDate()).revision+"/"+db.daily(now.toLocalDate().minusDays(1)).revision;
        if (key.equals(db.prefs.getString(SLOT,"")) || key.equals(inFlight)) return;
        DayReport data=report(db,now);
        inFlight=key;
        apply(context,data,receiver==null?null:receiver.goAsync(),key);
    }

    @SuppressWarnings("deprecation")
    private static Point dimensions(Context c) {
        Point screen=new Point(1080,2160);
        Display display=c.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        if (display!=null) display.getRealSize(screen);
        int shortSide=Math.max(1,Math.min(screen.x,screen.y));
        int width=Math.min(1440,shortSide);
        return new Point(width,Math.round(width*(Math.max(screen.x,screen.y)/(float)shortSide)));
    }

    private static boolean write(Context app,DayReport report,boolean manual) {
        Bitmap frame=null;
        try {
            WallpaperManager wm=WallpaperManager.getInstance(app);
            if (!wm.isWallpaperSupported() || !wm.isSetWallpaperAllowed()) return false;
            Point size=dimensions(app);
            frame=ReportArt.render(app,report,size.x,size.y);
            if (!manual && !app.getSharedPreferences("settings",Context.MODE_PRIVATE).contains(FIRST)) return false;
            return wm.setBitmap(frame,null,false,WallpaperManager.FLAG_LOCK)>0;
        } catch(IOException | RuntimeException e) {
            return false;
        } finally {
            if (frame!=null) frame.recycle();
        }
    }

    private static void apply(Context c,DayReport report,BroadcastReceiver.PendingResult pending,String key) {
        boolean manual=key==null;
        Context app=c.getApplicationContext();
        // Serial writes ensure an edit during the 10 PM render wins, even on a slow device.
        WRITER.execute(()->{
            boolean success=write(app,report,manual);
            MAIN.post(()->{
                try {
                    Store db=Store.get(app);
                    if (!manual && key.equals(inFlight)) inFlight=null;
                    if (!manual && !enabled(db)) return;
                    DateTimeFormatter stamp=DateTimeFormatter.ofPattern("d MMM, h:mm a",Locale.ENGLISH);
                    String status=success?"Last applied · "+LocalDateTime.now().format(stamp)
                            :"Couldn’t change the lock screen. Check your wallpaper settings.";
                    SharedPreferences.Editor e=db.prefs.edit().putString(STATUS,status);
                    if (!manual && success) e.putString(SLOT,key);
                    e.apply();
                    if (manual) Toast.makeText(app,success?"Lock screen updated":status,Toast.LENGTH_LONG).show();
                    PulseActivity.refreshIfVisible();
                } finally {
                    if (pending!=null) pending.finish();
                }
            });
        });
    }

    static void settings(PulseActivity a) {
        SharedPreferences prefs=a.db.prefs;
        LinearLayout card=a.card(12);
        a.add(card,a.label("LOCK SCREEN",MINT),0);
        CheckBox enabled=a.check("10 PM report + 9 AM refresh",enabled(a.db));
        enabled.setOnCheckedChangeListener((v,state)->{
            SharedPreferences.Editor edit=prefs.edit().remove("reportSnapshot").remove("reportLast")
                    .remove("reportReapplied").remove(SLOT);
            if (state) {
                edit.putString(FIRST,LocalDate.now().toString()).apply();
                check(a,null);
            } else {
                edit.remove(FIRST).apply();
                a.toast("Updates stopped. Your current wallpaper stays in place.");
            }
            Reminders.sync(a);
        });
        a.add(card,enabled,6);
        a.add(card,a.text("Show your Dark Lord wallpaper with today’s checklist and yesterday’s results. Updates after each change, at 10 PM, midnight and 9 AM. Task titles are visible on your lock screen. Hourly notes stay private.",14,SUB,false),5);
        a.add(card,a.secondary("Preview & test wallpaper",()->preview(a)),13);
        String status=prefs.getString(STATUS,"");
        if (!status.isEmpty()) a.add(card,a.text(status,13,SUB,false),8);
    }

    private static void preview(PulseActivity a) {
        DayReport report=report(a.db,LocalDateTime.now());
        Point screen=dimensions(a);
        LinearLayout box=a.col();
        a.pad(box,18,8);
        int height=Math.min(a.dp(540),Math.round(a.getResources().getDisplayMetrics().heightPixels*.64f));
        int width=Math.round(height*(screen.x/(float)screen.y));
        ImageView preview=new ImageView(a);
        preview.setImageBitmap(ReportArt.render(a,report,width,height));
        preview.setContentDescription("Today "+report.today.tasks.count()+". "+report.today.goal
                +". Yesterday "+report.yesterday.tasks.count()+". "+report.yesterday.goal);
        a.put(box,preview,MATCH,height,0,0);
        a.add(box,a.text("Apply now changes only the lock screen. Long entries are shortened here. The full text stays in Journal.",14,SUB,false),12);
        ScrollView scroller=new ScrollView(a);
        scroller.addView(box);
        new AlertDialog.Builder(a).setTitle("Lock screen preview").setView(scroller)
                .setNegativeButton("Cancel",null).setPositiveButton("Apply now",(dlg,which)->
                        apply(a,report(a.db,LocalDateTime.now()),null,null)).show();
    }
}
