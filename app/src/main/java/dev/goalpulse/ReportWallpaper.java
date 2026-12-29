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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static dev.goalpulse.Ui.*;

/** Reuse the local hourly alarm. A report is written at most once per scheduled date. */
final class ReportWallpaper {
    private static final String FIRST="reportFirst", LAST="reportLast", STATUS="reportStatus";
    private static final ExecutorService WRITER=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static boolean busy;

    static void check(Context context,BroadcastReceiver receiver) {
        Store db=Store.get(context);
        if (busy || !db.started() || !db.focus()) return;
        LocalDateTime time=DayReport.due(LocalDateTime.now(),db.prefs.getString(FIRST,""),
                db.prefs.getString(LAST,""));
        if (time==null) return;
        DayReport report=new DayReport(db.focusDay(time),time);
        apply(context,report,receiver==null?null:receiver.goAsync(),false);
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
            if(!wm.isWallpaperSupported() || !wm.isSetWallpaperAllowed()) return false;
            Point size=dimensions(app);
            frame=ReportArt.render(report,size.x,size.y);
            SharedPreferences prefs=app.getSharedPreferences("settings",Context.MODE_PRIVATE);
            if (!manual && (!prefs.contains(FIRST) || !prefs.getBoolean("focusMode",true))) return false;
            // Never request the current wallpaper or touch the home screen.
            return wm.setBitmap(frame,null,false,WallpaperManager.FLAG_LOCK)>0;
        } catch(IOException | RuntimeException e) {
            return false;
        } finally {
            if (frame!=null) frame.recycle();
        }
    }

    private static void apply(Context c,DayReport report,BroadcastReceiver.PendingResult pending,boolean manual) {
        Context app=c.getApplicationContext();
        if (busy) {
            if (pending!=null) pending.finish();
            if (manual) Toast.makeText(app,"A report is already being applied.",Toast.LENGTH_SHORT).show();
            return;
        }
        busy=true;
        WRITER.execute(()->{
            boolean success=write(app,report,manual);
            MAIN.post(()->{
                try {
                    Store db=Store.get(app);
                    String date=report.at.format(DateTimeFormatter.ofPattern("d MMM, h:mm a",Locale.ENGLISH));
                    String status=success?"Last applied · "+date:"Couldn’t change the lock screen. Try Apply now or check your phone’s wallpaper settings.";
                    SharedPreferences.Editor e=db.prefs.edit().putString(STATUS,status);
                    if (!manual || success) {
                        // A manual test before 10 PM never consumes tonight's scheduled update.
                        e.putString(LAST,DayReport.latestDate(report.at).toString());
                    }
                    e.apply();
                    if (manual) Toast.makeText(app,success?"Lock screen updated":status,Toast.LENGTH_LONG).show();
                    MainActivity.refreshIfVisible();
                } finally {
                    busy=false;
                    if (pending!=null) pending.finish();
                }
            });
        });
    }

    static void settings(MainActivity a) {
        SharedPreferences prefs=a.db.prefs;
        LinearLayout card=a.card(12);
        a.add(card,a.label("LOCK SCREEN",MINT),0);
        CheckBox enabled=a.check("Daily wallpaper at 10 PM",prefs.contains(FIRST));
        enabled.setOnCheckedChangeListener((v,state)->{
            if (state) {
                prefs.edit().putString(FIRST,DayReport.firstDate(LocalDateTime.now()).toString()).apply();
                a.toast("The next 10 PM report will replace your lock screen.");
                Reminders.sync(a);
            } else {
                prefs.edit().remove(FIRST).apply();
                a.toast("Updates stopped. Your current wallpaper stays in place.");
            }
        });
        a.add(card,enabled,6);
        a.add(card,a.text("Replace your lock screen with your goal and hourly totals until the next 10 PM update. Anyone can see them. Notes stay private.",14,SUB,false),5);
        a.add(card,a.secondary("Preview & test wallpaper",()->preview(a)),13);
        String status=prefs.getString(STATUS,"");
        if (!status.isEmpty()) a.add(card,a.text(status,13,SUB,false),8);
    }

    private static void preview(MainActivity a) {
        LocalDateTime now=LocalDateTime.now();
        DayReport report=new DayReport(a.db.focusDay(now),now);
        Point screen=dimensions(a);
        LinearLayout box=a.col();
        a.pad(box,18,8);
        int height=Math.min(a.dp(405),Math.round(a.getResources().getDisplayMetrics().heightPixels*.48f));
        int width=Math.round(height*(screen.x/(float)screen.y));
        ImageView preview=new ImageView(a);
        preview.setImageBitmap(ReportArt.render(report,width,height));
        preview.setContentDescription(report.goal+", "+report.productive+" productive hours out of "+report.hours.length);
        a.put(box,preview,MATCH,height,0,0);
        a.add(box,a.text("Apply now replaces your lock screen with this snapshot. The home screen and daily schedule stay unchanged. To restore an older wallpaper, select it again in phone settings.",14,SUB,false),12);
        ScrollView scroller=new ScrollView(a);
        scroller.addView(box);
        new AlertDialog.Builder(a).setTitle("Today so far").setView(scroller)
                .setNegativeButton("Cancel",null).setPositiveButton("Apply now",(dlg,which)->
                        apply(a,report,null,true)).show();
    }
}
