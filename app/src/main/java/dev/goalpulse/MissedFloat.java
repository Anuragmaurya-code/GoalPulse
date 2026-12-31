package dev.goalpulse;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static dev.goalpulse.Ui.*;

/** One user-authorized, non-modal window. All calls are on the main thread. */
final class MissedFloat {
    private static final String ENABLED="floatMissed", SAVED="floatSaved";
    private static final int TYPE=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    private static MissedFloat live;
    private static BroadcastReceiver screen;
    private static int left=-1, top=-1;
    private final Context app;
    private final WindowManager wm;
    private final WindowManager.LayoutParams params;
    private final LinearLayout chip;
    private final String key;
    private final boolean preview;
    private final Runnable expire;

    static void saved(Store db,LocalDate day,int hour) {
        LocalDateTime now=LocalDateTime.now();
        if (day.equals(now.toLocalDate()) && hour<now.getHour())
            db.prefs.edit().putString(SAVED,day+"/"+now.getHour()+"/"+hour).apply();
    }

    static boolean due(Store db,FocusDay day) {
        return db.prefs.getBoolean(ENABLED,true) && day.needsFloat(db.prefs.getString(SAVED,""));
    }

    private static boolean allowed(Context c) {
        return !Store.get(c).quietHours().muted(LocalDateTime.now())
                && Settings.canDrawOverlays(c) && Reminders.allowed(c);
    }

    private static FocusDay target(Context app) {
        Store db=Store.get(app);
        LocalDateTime now=LocalDateTime.now();
        if (!db.started() || !db.focus() || now.getHour()<FocusDay.FIRST+6 || !allowed(app)) return null;
        FocusDay day=db.focusDay(now);
        return due(db,day)?day:null;
    }

    // Dock in GoalPulse so the floating window never covers the activity picker or Save button.
    static void dock(PulseActivity a,FocusUi focus) {
        FocusDay day=target(a);
        if (day==null) return;
        TextView strip=a.button(day.missed+" missed   ·   Log "+FocusDay.time(day.hour)+"   ›",
                0xff20331d,MINT,()->focus.edit(day.date,day.hour));
        a.root.addView(strip,0,new LinearLayout.LayoutParams(MATCH,WRAP));
    }

    static void sync(Context context) {
        Context app=context.getApplicationContext();
        FocusDay day=target(app);
        if (live!=null && live.preview && day==null && allowed(app)
                && app.getSystemService(PowerManager.class).isInteractive()
                && !app.getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            Store db=Store.get(app);
            if (db.started() && db.focus() && db.prefs.getBoolean(ENABLED,true)) return;
        }
        if (day==null || PulseActivity.inFront()) {
            listen(app,false);
            remove();
            return;
        }
        listen(app,true);
        if (!app.getSystemService(PowerManager.class).isInteractive()
                || app.getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            remove();
            return;
        }
        show(app,day,false);
    }

    private static void listen(Context app,boolean active) {
        if (active && screen==null) {
            screen=new BroadcastReceiver() {
                @Override public void onReceive(Context c,Intent event) {
                    if (Intent.ACTION_SCREEN_OFF.equals(event.getAction())) remove();
                    else sync(c);
                }
            };
            IntentFilter events=new IntentFilter(Intent.ACTION_SCREEN_OFF);
            events.addAction(Intent.ACTION_SCREEN_ON);
            events.addAction(Intent.ACTION_USER_PRESENT);
            if (Build.VERSION.SDK_INT>=33) app.registerReceiver(screen,events,Context.RECEIVER_NOT_EXPORTED);
            else app.registerReceiver(screen,events);
        } else if (!active && screen!=null) {
            app.unregisterReceiver(screen);
            screen=null;
        }
    }

    private static void remove() {
        MissedFloat old=live;
        live=null;
        if (old==null) return;
        old.chip.removeCallbacks(old.expire);
        try { old.wm.removeViewImmediate(old.chip); }
        catch (IllegalArgumentException ignored) { /* Permission or display was removed. */ }
    }

    private static void show(Context app,FocusDay day,boolean demo) {
        Companion companion=GoalWidget.style(Store.get(app)).companion();
        QuietHours quiet=Store.get(app).quietHours();
        String key=day.stamp()+"/"+day.missed+"/"+day.mood+"/"+companion+"/"+demo
                +"/"+quiet.nextChange(LocalDateTime.now());
        if (live!=null && live.key.equals(key) && live.chip.isAttachedToWindow()) return;
        remove();
        try {
            MissedFloat next=new MissedFloat(app,day,companion,key,demo);
            next.wm.addView(next.chip,next.params);
            live=next;
            LocalDateTime now=LocalDateTime.now();
            // A visible window also reconciles at the hour boundary if an alarm is late.
            long lifetime=demo?15000L:Math.max(1000L,Duration.between(now,FocusDay.next(now)).toMillis()+100);
            next.chip.postDelayed(next.expire,quiet.limit(now,lifetime)+10L);
        } catch (RuntimeException denied) {
            remove();
            if (demo) Toast.makeText(app,"Check display over other apps access.",Toast.LENGTH_LONG).show();
            else android.util.Log.w("GoalPulse","Floating reminder unavailable",denied);
        }
    }

    private MissedFloat(Context app,FocusDay day,Companion companion,String key,boolean demo) {
        this.app=app;
        this.key=key;
        preview=demo;
        Context window=app;
        if (Build.VERSION.SDK_INT>=30) {
            Display display=app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
            window=app.createDisplayContext(display).createWindowContext(TYPE,null);
        }
        wm=window.getSystemService(WindowManager.class);
        params=new WindowManager.LayoutParams(WRAP,WRAP,TYPE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP | Gravity.LEFT;
        params.setTitle("GoalPulse check-in");
        chip=new LinearLayout(window);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable panel=new GradientDrawable();
        panel.setColor(0xff0b1812);
        panel.setCornerRadius(dp(19));
        panel.setStroke(dp(1),0xff31583d);
        chip.setBackground(panel);
        chip.setElevation(dp(7));
        chip.setPadding(dp(7),dp(7),dp(15),dp(7));
        ImageView face=new ImageView(window);
        int mood=demo?3:day.mood;
        face.setImageBitmap(WidgetCanvas.portrait(window,companion,mood));
        GradientDrawable backing=new GradientDrawable();
        backing.setColor(companion.shadows[mood]);
        backing.setCornerRadius(dp(13));
        face.setBackground(backing);
        face.setClipToOutline(true);
        chip.addView(face,dp(44),dp(44));
        LinearLayout labels=new LinearLayout(window);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(9),0,0,0);
        String count=(demo?"TEST": "GOALPULSE")+"  ·  "+(demo?6:day.missed)+" MISSED";
        String action=demo?"Tap to close":"Log "+FocusDay.time(day.hour)+"   ›";
        labels.addView(label(window,count,10,AMBER));
        labels.addView(label(window,action,16,MINT));
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        chip.addView(labels,WRAP,WRAP);
        chip.setContentDescription(count+". "+action);
        chip.setOnClickListener(v->open());
        chip.setOnTouchListener(new Drag());
        chip.measure(View.MeasureSpec.UNSPECIFIED,View.MeasureSpec.UNSPECIFIED);
        position(left<0?window.getResources().getDisplayMetrics().widthPixels-chip.getMeasuredWidth()-dp(12):left,
                top<0?dp(158):top);
        expire=()->{
            if (live!=this) return;
            remove();
            sync(app);
        };
    }

    private void open() {
        if (preview) { remove(); sync(app); return; }
        FocusDay day=target(app);
        if (day==null) { sync(app); return; }
        // Only a deliberate tap opens an activity. The alarm never launches UI.
        try {
            app.startActivity(FocusAlerts.entry(app,day,day.hour,false).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException blocked) {
            Toast.makeText(app,"Open GoalPulse to log this hour.",Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int value) {
        return Math.round(value*chip.getResources().getDisplayMetrics().density);
    }

    private static TextView label(Context c,String value,int size,int color) {
        TextView t=new TextView(c);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        return t;
    }

    private void position(int x,int y) {
        android.util.DisplayMetrics bounds=chip.getResources().getDisplayMetrics();
        params.x=Math.max(0,Math.min(x,bounds.widthPixels-chip.getMeasuredWidth()));
        params.y=Math.max(0,Math.min(y,bounds.heightPixels-chip.getMeasuredHeight()-dp(48)));
    }

    private final class Drag implements View.OnTouchListener {
        private final int slop=ViewConfiguration.get(chip.getContext()).getScaledTouchSlop();
        private float startX,startY;
        private int x,y;
        private boolean moved;
        @Override public boolean onTouch(View v,MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x=params.x; y=params.y;
                    startX=event.getRawX(); startY=event.getRawY(); moved=false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    int dx=Math.round(event.getRawX()-startX), dy=Math.round(event.getRawY()-startY);
                    if (!moved && Math.hypot(dx,dy)<slop) return true;
                    moved=true;
                    position(x+dx,y+dy);
                    left=params.x; top=params.y;
                    try { wm.updateViewLayout(chip,params); }
                    catch (IllegalArgumentException | SecurityException unavailable) { remove(); }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!moved) v.performClick();
                    return true;
                default: return true;
            }
        }
    }

    static void settings(PulseActivity a) {
        LinearLayout card=a.card(12);
        a.add(card,a.label("FLOATING REMINDER",MINT),0);
        boolean access=Settings.canDrawOverlays(a);
        a.add(card,a.text("After 6 missed check-ins, a movable reminder stays above other apps. Tap it to log this hour. Saving a new entry clears it for the hour.",14,SUB,false),8);
        if (!access) {
            a.add(card,a.secondary("Allow display over other apps",()->{
                a.db.prefs.edit().putBoolean(ENABLED,true).apply();
                a.openSettings(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:"+a.getPackageName())));
            }),12);
            a.add(card,a.text("Choose GoalPulse and allow access. The reminder shows a count and time only.",13,SUB,false),7);
            return;
        }
        CheckBox enabled=a.check("Float after 6 missed check-ins",a.db.prefs.getBoolean(ENABLED,true));
        enabled.setOnCheckedChangeListener((v,state)->{
            a.db.prefs.edit().putBoolean(ENABLED,state).apply();
            a.changed();
        });
        a.add(card,enabled,6);
        if (!Reminders.allowed(a)) a.add(card,a.link("Enable notifications",a::notificationSettings),3);
        else if (enabled.isChecked()) a.add(card,a.secondary("Preview for 15 seconds",()->{
            if (a.db.quietHours().muted(LocalDateTime.now())) {
                a.toast("Quiet hours are on.");
                return;
            }
            Context app=a.getApplicationContext();
            show(app,a.db.focusDay(LocalDateTime.now()),true);
            if (live!=null) listen(app,true);
        }),6);
    }
}
