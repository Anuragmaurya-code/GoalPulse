package dev.goalpulse;

import android.Manifest;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class PulseActivity extends Ui {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final String[] TABS = {"Today", "Journal", "Widget", "Settings"};
    private static WeakReference<PulseActivity> visible = new WeakReference<>(null);
    Store db;
    int tab, pageSize = 40;
    private int featuredId;
    GoalEditor editor;
    private Intent pendingOpen;
    private FocusUi focus;
    private boolean showSeparate;
    private final Runnable hourChange=new Runnable(){
        @Override public void run() {
            if (visible.get()!=PulseActivity.this) return;
            Reminders.sync(PulseActivity.this);
            ReportWallpaper.check(PulseActivity.this,null);
            refreshIfVisible();
            watchClock();
        }
    };

    private void watchClock() {
        root.removeCallbacks(hourChange);
        if (db.focus()) {
            LocalDateTime now=LocalDateTime.now();
            long elapsed=(now.getMinute()*60L+now.getSecond())*1000+now.getNano()/1000000;
            root.postDelayed(hourChange,3600020L-elapsed);
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Store.get(this);
        focus=new FocusUi(this);
        showSeparate=!db.focus();
        root = col();
        root.setBackgroundColor(BG);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets space = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(space.left, space.top, space.right, space.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
        if (state == null) pendingOpen = getIntent();
        else {
            tab = state.getInt("tab");
            showSeparate=state.getBoolean("separate",!db.focus());
            focus.restore(state);
            if (state.containsKey("edit")) {
                int id = state.getInt("edit");
                Goal g = id == 0 ? new Goal() : db.find(id);
                if (g != null) editor = new GoalEditor(this, g, state);
            }
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("tab", tab);
        state.putBoolean("separate",showSeparate);
        focus.keep(state);
        if (editor != null) editor.keep(state);
    }

    @Override protected void onResume() {
        super.onResume();
        visible = new WeakReference<>(this);
        watchClock();
        Reminders.sync(this);
        ReportWallpaper.check(this,null);
        refreshIfVisible();
        if (pendingOpen != null) handleOpen();
    }
    @Override protected void onPause() {
        root.removeCallbacks(hourChange);
        visible.clear();
        MissedFloat.sync(this);
        super.onPause();
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        pendingOpen = intent;
        if (visible.get() == this) handleOpen();
    }
    private void handleOpen() {
        Intent event = pendingOpen;
        pendingOpen = null;
        if (FocusAlerts.OPEN.equals(event.getAction())) {
            if (!db.focus() || !db.started()) return;
            focus.missedOnly=event.getBooleanExtra("missed",false);
            navigate(0);
            int hour=event.getIntExtra("hour",-1);
            if (hour>=0 && LocalDate.now().toString().equals(event.getStringExtra("day")))
                focus.edit(LocalDate.now(),hour);
            else if (hour>=0) toast("That day has ended. Here is today’s timeline.");
            return;
        }
        if (GoalWidget.OPEN.equals(event.getAction())) {
            openFeatured(event.getIntExtra("featured", 0));
            return;
        }
        if (!Reminders.OPEN.equals(event.getAction()) || db.focus()) return;
        Goal g = db.find(event.getIntExtra("id", -1));
        LocalDateTime now = LocalDateTime.now();
        if (g == null || !g.active(now.toLocalDate())) return;
        if (!g.key(now).equals(event.getStringExtra("key"))) {
            toast("That reminder has ended. Your latest interval is on Today.");
            return;
        }
        record(g, now);
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { back(); }
    private void back() {
        if (editor != null) editor.close();
        else if (tab != 0) navigate(0);
        else moveTaskToBack(true);
    }
    static boolean inFront() { return visible.get()!=null; }

    static void refreshIfVisible() {
        PulseActivity a = visible.get();
        if (a != null && a.editor == null) a.render(true);
    }
    void navigate(int dest) {
        editor = null;
        if (dest==1) showSeparate=!db.focus();
        if (dest==0) watchClock();
        tab = dest;
        render(false);
    }
    void changed() {
        Reminders.sync(this);
        render(true);
    }

    void render(boolean preserve) {
        int y = preserve && scroll != null ? scroll.getScrollY() : 0;
        newPage();
        if (!db.started()) { if (db.focus()) focus.welcome(); else welcome(); return; }
        MissedFloat.dock(this,focus);
        switch (tab) {
            case 1: journal(); break;
            case 2: widget(); break;
            case 3: setup(); break;
            default: if (db.focus()) focus.today(); else today();
        }
        LinearLayout nav = row();
        nav.setBackgroundColor(0xff0c140f);
        pad(nav, 3, 5);
        for (int i = 0; i < TABS.length; i++) {
            int dest = i;
            int color = i == tab ? MINT : SUB;
            LinearLayout item = col();
            item.setGravity(Gravity.CENTER);
            pad(item, 0, 8);
            tap(item, i == tab ? ACTIVE : 0, 10, () -> navigate(dest));
            put(item, icon(i, color), dp(23), dp(23), 0, 0);
            put(item, text(TABS[i], 11, color, true), WRAP, WRAP, 5, 0);
            item.setContentDescription(TABS[i]);
            item.setSelected(i == tab);
            flex(nav, item);
        }
        add(root, nav, 0);
        if (y > 0) {
            final android.widget.ScrollView target = scroll;
            target.post(() -> target.scrollTo(0, y));
        }
    }

    private void welcome() {
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.mark);
        put(body, logo, dp(84), dp(84), 0, 0);
        heading("OFFLINE   /   DAILY GOALS", "GoalPulse");
        add(body, text("Choose what you want to see each hour. You can edit these examples or start fresh.",
                17, SUB, false), 12);
        for (boolean isJournal : new boolean[]{false, true}) {
            Goal g = Goal.sample(isJournal);
            LinearLayout c = card(16);
            add(c, label(isJournal ? "EACH INTERVAL" : "DAILY GOAL", MINT), 0);
            add(c, text(g.title, 21, TEXT, true), 9);
            add(c, text(g.prompt, 15, SUB, false), 5);
        }
        add(body, text("Every hour from 7 AM to 11 PM, every day. Pick a home-screen style in Settings.", 14, SUB, false), 18);
        add(body, primary("Use these two goals", () -> start(true)), 20);
        add(body, link("Start with my own goal", () -> start(false)), 5);
        add(body, text("No account or internet needed. Notes stay on this phone.", 13, SUB, false), 10);
    }

    private void start(boolean examples) {
        if (examples && db.goals().isEmpty()) {
            db.save(Goal.sample(false));
            db.save(Goal.sample(true));
        }
        db.prefs.edit().putBoolean("started", true).apply();
        navigate(0);
        if (examples) {
            Reminders.sync(this);
            requestIfNeeded();
        } else edit(new Goal());
    }

    void edit(Goal g) {
        editor = new GoalEditor(this, g, null);
    }

    private void today() {
        LocalDateTime now = LocalDateTime.now();
        List<Goal> all = db.goals();
        int count = 0, checked = 0;
        LocalDateTime upcoming = null;
        Goal nextGoal = null;
        int simultaneous = 0;
        for (Goal g : all) {
            boolean done = db.done(g, now);
            if (g.active(now.toLocalDate())) {
                count++;
                if (done) checked++;
            }
            LocalDateTime next = g.next(now, done);
            if (next != null && (upcoming == null || next.isBefore(upcoming))) {
                upcoming = next;
                nextGoal = g;
                simultaneous = 1;
            } else if (next != null && next.equals(upcoming)) simultaneous++;
        }
        heading(now.format(DAY).toUpperCase(Locale.ENGLISH), "Today");
        if (!all.isEmpty()) {
            LinearLayout hero = col();
            add(body, hero, 16);
            LinearLayout stats = row();
            add(hero, stats, 0);
            flex(stats, text(count == 0 ? "Rest day" : count == checked ? "All done" :
                    (count - checked) + " left", 26, MINT, true));
            if (count > 0) {
                put(stats, label(checked + " / " + count + " DONE", SUB), WRAP, WRAP, 0, 0);
                LinearLayout bar = row();
                put(hero, bar, MATCH, dp(6), 10, 0);
                int slots = Math.min(24, count);
                for (int i=0;i<slots;i++) {
                    if (i>0) gap(bar, 4);
                    View segment = new View(this);
                    segment.setBackground(shape(i < Math.round(slots * checked / (float)count) ? MINT : EDGE,0,2));
                    put(bar,segment,0,MATCH,0,1);
                }
            }
            if (upcoming != null) {
                String day = upcoming.toLocalDate().equals(now.toLocalDate()) ? "" :
                        upcoming.format(DateTimeFormatter.ofPattern("EEE ", Locale.ENGLISH));
                String summary = simultaneous > 1 ? simultaneous + " reminders" : nextGoal.title;
                add(hero, text("Next  ·  " + day + upcoming.format(Goal.CLOCK) + "  ·  " + summary, 14, SUB, false), 10);
            }
        }
        if (!Reminders.allowed(this)) {
            add(body, button("Notifications off  ·  Enable", 0xff392b22, AMBER, this::notificationSettings), 12);
        } else if (!Reminders.exact(this)) {
            add(body, button("Timing is approximate  ·  Set up", 0xff392b22, AMBER, this::exactSettings), 12);
        }
        LinearLayout line = row();
        add(body, line, 14);
        flex(line, label("GOALS", SUB));
        put(line, link("+ Add goal", () -> edit(new Goal())), WRAP, WRAP, 0, 0);
        if (all.isEmpty()) {
            LinearLayout c = card(8);
            add(c, text("What do you want to remember?", 19, TEXT, true), 0);
            add(c, text("Set a prompt and choose your reminder times. The home widget will track what’s left.", 15, SUB, false), 9);
            add(c, primary("Create a goal", () -> edit(new Goal())), 16);
        }
        for (Goal g : all) if (g.id == featuredId && g.active(now.toLocalDate())) goalCard(g, now);
        for (Goal g : all) if (g.id != featuredId && g.active(now.toLocalDate())) goalCard(g, now);
        for (Goal g : all) if (!g.active(now.toLocalDate())) goalCard(g, now);
        if (!all.isEmpty() && !GoalWidget.placed(this)) {
            add(body, secondary("Preview home widget", () -> navigate(2)), 16);
        }
    }

    private void goalCard(Goal g, LocalDateTime now) {
        boolean active = g.active(now.toLocalDate()), done = db.done(g, now);
        LinearLayout c = card(8);
        LinearLayout header = row();
        add(c, header, 0);
        String status = !g.enabled ? "PAUSED" : !active ? "OFF TODAY" : done ? "DONE" : "OPEN";
        flex(header, label(status, !active ? SUB : MINT));
        put(header, label(g.journal ? "INTERVAL" : "DAILY", SUB), WRAP, WRAP, 0, 0);
        add(c, text(g.title, 21, done ? SUB : TEXT, true), 7);
        add(c, text(g.prompt, 15, SUB, false), 5);
        add(c, text(g.cadence() + "  ·  " + g.window(), 13, TEXT, false), 9);
        if (g.journal && active && g.slot(now) >= 0) {
            add(c, text(Goal.time(g.slot(now)) + " check-in", 13, SUB, false), 5);
        }
        LinearLayout actions = row();
        add(c, actions, 11);
        if (active) {
            if (done) {
                flex(actions, secondary("Undo", () -> undo(g, now)));
                gap(actions, 6);
                flex(actions, secondary("Note", () -> record(g, now)));
            } else if (g.journal) {
                flex(actions, primary("Write note", () -> record(g, now)));
                gap(actions, 6);
                flex(actions, secondary("Check in", () -> complete(g, now)));
            } else {
                flex(actions, primary("Done today", () -> complete(g, now)));
                gap(actions, 6);
                flex(actions, secondary("Note", () -> record(g, now)));
            }
            gap(actions, 3);
        }
        put(actions, link("Edit", () -> edit(g)), WRAP, WRAP, 0, 0);
    }

    private void complete(Goal g, LocalDateTime now) {
        String key = g.key(now);
        if (db.entry(g.id, key) == null) db.mark(g.id, key, g.title, "");
        changed();
    }

    private void undo(Goal g, LocalDateTime now) {
        Store.Entry e = db.entry(g.id, g.key(now));
        if (e == null) return;
        if (!e.note.isEmpty()) { confirmDelete(e); return; }
        db.unmark(g.id, e.key);
        changed();
    }

    private void record(Goal g, LocalDateTime now) {
        String key = g.key(now);
        Store.Entry e = db.entry(g.id, key);
        noteDialog(g.id, key, g.title, e == null ? "" : e.note, g.prompt, e == null);
    }

    private void noteDialog(int id, String key, String title, String note, String prompt, boolean newEntry) {
        LinearLayout box = col();
        pad(box, 22, 12);
        add(box, text(prompt, 16, SUB, false), 0);
        EditText field = field(note, "What did you do?", 4000, 4);
        add(box, field, 12);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setNegativeButton("Cancel", null).setPositiveButton(newEntry ? "Save & check off" : "Save", null).create();
        d.setOnShowListener(unused -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String entered = field.getText().toString().trim();
            if (entered.isEmpty()) { field.setError("Enter a note first"); return; }
            db.mark(id, key, title, entered);
            d.dismiss();
            changed();
        }));
        d.show();
    }

    private void confirmDelete(Store.Entry entry) {
        new AlertDialog.Builder(this).setTitle("Remove this check-in?")
                .setMessage("This also deletes its note. Removing a current check-in reopens the goal.")
                .setNegativeButton("Cancel", null).setPositiveButton("Remove", (d,w) -> {
                    db.unmark(entry.id, entry.key);
                    changed();
                }).show();
    }

    private void journal() {
        heading("SAVED ON THIS PHONE", "Journal");
        LinearLayout tabs=row();
        add(body,tabs,15);
        flex(tabs,button("Hourly log",showSeparate?RAISED:MINT,showSeparate?TEXT:INK,()->{
            showSeparate=false; pageSize=40; render(false);
        }));
        gap(tabs,7);
        flex(tabs,button("Separate goals",showSeparate?MINT:RAISED,showSeparate?INK:TEXT,()->{
            showSeparate=true; pageSize=40; render(false);
        }));
        if (!showSeparate) {focus.history(); return;}
        List<Store.Entry> list = db.recent(pageSize + 1);
        if (list.isEmpty()) {
            add(body, text("Check off a goal or reply to a reminder. Your entries will appear here, newest first.", 16, SUB, false), 18);
        }
        LocalDate previous = null;
        int index = 0;
        for (Store.Entry e : list) {
            if (++index > pageSize) break;
            LocalDateTime at = local(e.when);
            if (!at.toLocalDate().equals(previous)) {
                add(body, label(at.format(DAY).toUpperCase(Locale.ENGLISH), SUB), 24);
                previous = at.toLocalDate();
            }
            LinearLayout c = card(10);
            LinearLayout line = row();
            add(c, line, 0);
            flex(line, text(e.title, 18, TEXT, true));
            put(line, text(at.format(Goal.CLOCK), 13, MINT, true), WRAP, WRAP, 0, 0);
            TextView note = text(e.note.isEmpty() ? "Checked off" : e.note, 16, SUB, false);
            note.setTextIsSelectable(true);
            add(c, note, 8);
            LinearLayout actions = row();
            add(c, actions, 7);
            flex(actions, link(e.note.isEmpty() ? "Add note" : "Edit note", () ->
                    noteDialog(e.id, e.key, e.title, e.note, at.format(DAY) + "  ·  " + at.format(Goal.CLOCK), false)));
            flex(actions, button("Remove", 0, PINK, () -> confirmDelete(e)));
        }
        if (list.size() > pageSize) add(body, secondary("Show older entries", () -> {
            pageSize += 40;
            render(true);
        }), 12);
    }

    private static LocalDateTime local(long when) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(when), ZoneId.systemDefault());
    }

    private void widget() {
        boolean placed = GoalWidget.placed(this);
        heading("HOME SCREEN   /   2 × 1", "Widget style");
        WidgetState state=GoalWidget.snapshot(db,db.goals(),LocalDateTime.now());
        LinearLayout grid = null;
        int usable = Math.min(dp(620),getResources().getDisplayMetrics().widthPixels - dp(36));
        int imageHeight = Math.max(dp(55), (usable - dp(26))/4);
        for (WidgetStyle style: WidgetStyle.values()) {
            if (style.ordinal()%2==0) {
                grid = row();
                grid.setBaselineAligned(false);
                add(body,grid,style.ordinal()==0 ? 18 : 10);
            } else gap(grid,10);
            boolean active=state.style==style;
            // The last style spans the row with its preview and label side by side.
            boolean wide=style==WidgetStyle.TERMINAL;
            LinearLayout choice=wide?row():col();
            put(grid,choice,0,WRAP,0,1);
            choice.setBackground(shape(active ? ACTIVE : PANEL,0,13));
            choice.setSelected(active);
            choice.setFocusable(true);
            choice.setContentDescription(style.title+(active?", selected":", select this style"));
            ImageView image=new ImageView(this);
            image.setImageBitmap(WidgetCanvas.render(this,state.styled(style),2f));
            put(choice,image,wide?imageHeight*2:MATCH,imageHeight,0,0);
            LinearLayout caption=row();
            pad(caption,6,6);
            if (wide) flex(choice,caption); else add(choice,caption,3);
            flex(caption,text(style.title,13,active?MINT:TEXT,true));
            View indicator=new View(this);
            indicator.setBackground(shape(active ? MINT : 0,active ? MINT : SUB,10));
            put(caption,indicator,dp(10),dp(10),0,0);
            choice.setOnClickListener(v->{
                if (style==state.style) return;
                db.prefs.edit().putString(GoalWidget.STYLE,style.name()).apply();
                if (state.style.companion()!=style.companion() && db.focus()) Reminders.sync(this);
                else GoalWidget.refresh(this);
                render(true);
            });
        }
        String info;
        switch(state.style) {
            case VOLDEMORT: info=db.focus()
                    ? "Voldemort joins Today and your reminders. Expect sarcasm, a next step and the occasional compliment."
                    : "Voldemort adds a portrait and a nudge to each goal reminder. Your own message stays first.";
                break;
            case KANYE: info="Short excerpts from Kanye West’s 2018 posts rotate with your goals."; break;
            case KOHLI: info="Cricket prompts and changing match-day portraits. Clear the list for the winning smile."; break;
            case TERMINAL: info="The squares fill as you check off goals. A white square marks the next step."; break;
            default: info="Doom reacts to your check-ins. A missed hour is different from an hour you mark as wasted.";
        }
        add(body,text(info,14,SUB,false),13);
        if (state.style==WidgetStyle.VOLDEMORT) iconChoice(state);
        if (state.style.hasGallery()) add(body,link("Explore 12 moods",focus::gallery),3);
        if (!placed) {
            add(body,primary("Add 2 × 1 widget",this::requestWidget),15);
        } else {
            add(body,primary("Open Today",()->openFeatured(state.featured)),15);
        }
        divider(body,20);
        android.widget.CheckBox titles=check("Show a goal name",db.prefs.getBoolean(GoalWidget.SHOW_NAME,true));
        titles.setOnCheckedChangeListener((button,value)->{
            db.prefs.edit().putBoolean(GoalWidget.SHOW_NAME,value).apply();
            GoalWidget.refresh(this);
            render(true);
        });
        add(body,titles,4);
        add(body,text("Hide the title to leave only the count and the message. Journal notes stay private.",14,SUB,false),0);
        add(body,label("PLACEMENT",MINT),20);
        String help=placed ? "Still seeing the old square? Long-press the widget and resize to one row, or remove and add the widget again."
                : "You can also long-press the home screen and choose Widgets → GoalPulse.";
        add(body,text(help,14,SUB,false),8);
        add(body,text(db.focus()?"The count includes this hour and any earlier gaps. Tap to open Today.":"Tap the widget to open Today.",14,SUB,false),12);
    }

    private void iconChoice(WidgetState state) {
        boolean follow=db.prefs.getBoolean(LauncherIcon.FOLLOW,true);
        boolean pinned=LauncherIcon.pinned(this);
        LinearLayout panel=card(12);
        LinearLayout line=row();
        add(panel,line,0);
        ImageView icon=new ImageView(this);
        icon.setImageResource(LauncherIcon.preview(follow ? state.mood : -1));
        put(line,icon,dp(48),dp(48),0,0);
        gap(line,9);
        LinearLayout labels=col();
        flex(line,labels);
        android.widget.CheckBox toggle=check("Match icons to mood",follow);
        toggle.setOnCheckedChangeListener((button,value)->{
            db.prefs.edit().putBoolean(LauncherIcon.FOLLOW,value).apply();
            GoalWidget.refresh(this);
            render(true);
        });
        add(labels,toggle,0);
        TextView name=text(follow ? Voldemort.NAMES[state.mood] : "Original GoalPulse icon",13,follow?MINT:SUB,false);
        pad(name,7,2);
        add(labels,name,0);
        if (follow && !pinned) {
            add(panel,text("The drawer follows his mood. Use Pin mood icon to keep a spot on your home screen.",14,SUB,false),9);
            add(panel,primary("Pin mood icon",()->{
                if (LauncherIcon.pinned(this)) {
                    render(true);
                    return;
                }
                if (!LauncherIcon.pin(this,state.mood)) {
                    new AlertDialog.Builder(this).setTitle("Pin from the app drawer")
                            .setMessage("Long-press GoalPulse and drag the shortcut with Voldemort’s face onto your home screen. If your launcher hides shortcuts, you can still use the 2 × 1 widget.")
                            .setPositiveButton("Got it",null).show();
                }
            }),12);
        } else if (pinned) {
            add(panel,text(follow ? "Your pinned icon and app drawer follow the same mood."
                    : "Your pinned icon keeps its spot and uses the regular logo.",14,SUB,false),9);
        }
        if (follow) add(panel,text("Seeing a white ring? Resize the GoalPulse widget to 1 × 1 for a borderless portrait.",13,SUB,false),9);
    }

    private void requestWidget() {
        boolean requested=false;
        try { requested=GoalWidget.request(this); }
        catch (RuntimeException unsupported) { /* Use the launcher's picker. */ }
        if(!requested) new AlertDialog.Builder(this).setTitle("Add GoalPulse manually")
                .setMessage("Long-press an empty space on your home screen, open Widgets and drag GoalPulse into place.")
                .setPositiveButton("Got it",null).show();
    }

    private void openFeatured(int id) {
        if (editor != null) {
            toast("Finish editing your goal first.");
            return;
        }
        featuredId = id;
        focus.missedOnly=false;
        navigate(0);
    }

    private void setup() {
        heading("GOALPULSE", "Settings");
        LinearLayout style = row();
        pad(style,14,8);
        tap(style,ACTIVE,12,()->navigate(2));
        flex(style,text("Widget style",16,TEXT,true));
        put(style,link(GoalWidget.style(db).title + "   ›",()->navigate(2)),WRAP,WRAP,0,0);
        add(body,style,18);
        focus.settings();
        if (db.focus()) {
            MissedFloat.settings(this);
            ReportWallpaper.settings(this);
        }
        boolean allowed = Reminders.allowed(this);
        boolean exact = Reminders.exact(this);
        setupBlock("Notifications", allowed ? "Enabled" : "Off",
                db.focus()?"Allow floating notifications for Goal reminders. Banners appear briefly while your phone is unlocked. Battery saving can delay repeats.":"Write a note or check off a goal from its notification.",
                allowed ? "Notification settings" : "Enable notifications", this::notificationSettings, allowed);
        if (allowed) {
            LinearLayout tests = row();
            add(body, tests, 10);
            flex(tests, secondary("Test now", () -> Reminders.test(this)));
            gap(tests, 7);
            flex(tests, secondary("Test in 1 min", () -> {
                Reminders.testInOneMinute(this);
                toast(Reminders.exact(this) ? "Lock your phone. A test is due in one minute."
                        : "Test scheduled. Approximate timing may delay it.");
            }));
        }
        if (Build.VERSION.SDK_INT >= 31) {
            setupBlock("Reminder timing", exact ? "Precise" : "Approximate",
                    "Allow Alarms & reminders for precise times. Without access, Android may deliver late or miss the end of a window.",
                    "Alarms & reminders", this::exactSettings, exact);
        }
        LinearLayout help = card(15);
        add(help, text("POCO and Xiaomi phones", 18, TEXT, true), 0);
        add(help, text("If reminders are late, allow Background autostart for GoalPulse under Settings → Apps → Permissions. In battery settings, choose No restrictions for GoalPulse. Menu names vary.", 15, SUB, false), 10);
        add(help, text("If you force-stop the app, open it again to restart reminders.", 14, SUB, false), 9);
        add(help, link("Open app settings", this::appSettings), 6);
        add(body, label("LOCAL STORAGE", MINT), 24);
        add(body, text("Everything is stored on this phone. Uninstalling clears your entries.", 14, SUB, false), 8);
        add(body, text("GoalPulse 2.5.2   ·   No ads or accounts", 13, SUB, false), 16);
    }

    private void setupBlock(String title, String state, String detail, String action, Runnable run, boolean ok) {
        LinearLayout c = card(15);
        LinearLayout titleRow = row();
        add(c, titleRow, 0);
        flex(titleRow, text(title, 18, TEXT, true));
        put(titleRow, text(state, 13, ok ? MINT : AMBER, true), WRAP, WRAP, 0, 0);
        add(c, text(detail, 15, SUB, false), 9);
        add(c, secondary(action, run), 13);
    }

    void requestIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED && !db.prefs.getBoolean("requested", false)) {
            db.prefs.edit().putBoolean("requested", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 41);
        }
    }
    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 41 && editor == null) changed();
    }
    void notificationSettings() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED &&
                (!db.prefs.getBoolean("requested", false) || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
            db.prefs.edit().putBoolean("requested", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 41);
            return;
        }
        Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        android.app.NotificationChannel channel = getSystemService(NotificationManager.class)
                .getNotificationChannel(Reminders.CHANNEL);
        if (channel != null && channel.getImportance() == NotificationManager.IMPORTANCE_NONE) {
            i.setAction(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_CHANNEL_ID, Reminders.CHANNEL);
        }
        openSettings(i);
    }
    void exactSettings() {
        if (Build.VERSION.SDK_INT >= 31)
            openSettings(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
    }
    private void appSettings() {
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        catch (RuntimeException e) { toast("Open Settings → Apps → GoalPulse"); }
    }
    void openSettings(Intent intent) {
        try { startActivity(intent); } catch (RuntimeException e) { appSettings(); }
    }
}
