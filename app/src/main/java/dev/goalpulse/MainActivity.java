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

public final class MainActivity extends Ui {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final String[] TABS = {"Today", "Journal", "Lock screen", "Setup"};
    private static WeakReference<MainActivity> visible = new WeakReference<>(null);
    Store db;
    int tab, pageSize = 40;
    GoalEditor editor;
    private Intent pendingOpen;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Store.get(this);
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
        if (editor != null) editor.keep(state);
    }

    @Override protected void onResume() {
        super.onResume();
        visible = new WeakReference<>(this);
        Reminders.sync(this);
        refreshIfVisible();
        if (pendingOpen != null) handleOpen();
    }
    @Override protected void onPause() {
        visible.clear();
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
        if (!Reminders.OPEN.equals(event.getAction())) return;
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
    static void refreshIfVisible() {
        MainActivity a = visible.get();
        if (a != null && a.editor == null) a.render(true);
    }
    void navigate(int dest) {
        editor = null;
        tab = dest;
        render(false);
    }
    void changed() {
        Reminders.sync(this);
        render(true);
    }

    private void render(boolean preserve) {
        int y = preserve && scroll != null ? scroll.getScrollY() : 0;
        newPage();
        if (!db.prefs.getBoolean("started", false)) { welcome(); return; }
        switch (tab) {
            case 1: journal(); break;
            case 2: lockScreen(); break;
            case 3: setup(); break;
            default: today();
        }
        LinearLayout nav = row();
        nav.setBackgroundColor(0xff0f1c25);
        pad(nav, 3, 5);
        for (int i = 0; i < TABS.length; i++) {
            int dest = i;
            int color = i == tab ? MINT : SUB;
            LinearLayout item = col();
            item.setGravity(Gravity.CENTER);
            pad(item, 0, 9);
            tap(item, i == tab ? 0xff183635 : 0, 16, () -> navigate(dest));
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
        heading("YOUR DAILY REMINDERS", "GoalPulse");
        add(body, text("Choose what you want to see each hour. You can edit these examples or start fresh.",
                17, SUB, false), 12);
        for (boolean isJournal : new boolean[]{false, true}) {
            Goal g = Goal.sample(isJournal);
            LinearLayout c = card(16);
            add(c, label(isJournal ? "EACH INTERVAL" : "ONCE DONE, QUIET UNTIL TOMORROW", isJournal ? LILAC : MINT), 0);
            add(c, text(g.title, 21, TEXT, true), 9);
            add(c, text(g.prompt, 16, SUB, false), 6);
        }
        add(body, text("Every hour from 7 AM to 11 PM, every day. Lock-screen updates are optional.", 14, SUB, false), 18);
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
        if (g.id == 0) g.pinned = db.pinsExcept(0) < Goal.PIN_LIMIT;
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
            LinearLayout hero = card(17);
            hero.setBackground(shape(0xff153533, 0xff28504a, 22));
            add(hero, label("CURRENT PROGRESS", MINT), 0);
            add(hero, text(count == 0 ? "No goals scheduled" : checked + " of " + count + " done", 26, TEXT, true), 7);
            if (count > 0) {
                LinearLayout bar = row();
                put(hero, bar, MATCH, dp(6), 12, 0);
                if (checked > 0) {
                    View filled = new View(this);
                    filled.setBackground(shape(MINT, 0, 8));
                    put(bar, filled, 0, MATCH, 0, checked);
                }
                if (count > checked) {
                    View empty = new View(this);
                    empty.setBackground(shape(0xff335450, 0, 8));
                    put(bar, empty, 0, MATCH, 0, count - checked);
                }
            }
            if (upcoming != null) {
                String day = upcoming.toLocalDate().equals(now.toLocalDate()) ? "" :
                        upcoming.format(DateTimeFormatter.ofPattern("EEE ", Locale.ENGLISH));
                String summary = simultaneous > 1 ? simultaneous + " reminders" : nextGoal.title;
                add(hero, text("Next  ·  " + day + upcoming.format(Goal.CLOCK) + "  ·  " + summary, 14, 0xffc1e1d9, false), 13);
            }
        }
        if (!Reminders.allowed(this)) {
            add(body, button("Notifications off  ·  Enable", 0xff392b22, AMBER, this::notificationSettings), 12);
        } else if (!Reminders.exact(this)) {
            add(body, button("Timing is approximate  ·  Set up", 0xff392b22, AMBER, this::exactSettings), 12);
        }
        if (db.prefs.contains("wallError")) {
            add(body, button("Lock screen needs attention", RAISED, AMBER, () -> navigate(2)), 10);
        }
        LinearLayout line = row();
        add(body, line, 14);
        flex(line, text("My goals", 20, TEXT, true));
        put(line, link("+  Add goal", () -> edit(new Goal())), WRAP, WRAP, 0, 0);
        if (all.isEmpty()) {
            LinearLayout c = card(8);
            add(c, text("What do you want to remember?", 19, TEXT, true), 0);
            add(c, text("Set a prompt and choose your reminder times. Pin it to see it on the lock screen.", 15, SUB, false), 9);
            add(c, primary("Create a goal", () -> edit(new Goal())), 16);
        }
        for (Goal g : all) if (g.active(now.toLocalDate())) goalCard(g, now);
        for (Goal g : all) if (!g.active(now.toLocalDate())) goalCard(g, now);
        if (!all.isEmpty() && !db.prefs.getBoolean("wall", false)) {
            add(body, secondary("Preview lock screen", () -> navigate(2)), 16);
        }
    }

    private void goalCard(Goal g, LocalDateTime now) {
        boolean active = g.active(now.toLocalDate()), done = db.done(g, now);
        LinearLayout c = card(11);
        LinearLayout header = row();
        add(c, header, 0);
        String status = !g.enabled ? "PAUSED" : !active ? "OFF TODAY" : done ? "DONE" : "UNDONE";
        flex(header, label(status, !active ? SUB : done ? MINT : AMBER));
        if (g.pinned) put(header, label("PINNED", SUB), WRAP, WRAP, 0, 0);
        add(c, text(g.title, 22, TEXT, true), 11);
        add(c, text(g.prompt, 16, SUB, false), 6);
        add(c, text(g.cadence() + "  ·  " + g.window(), 13, g.journal ? LILAC : MINT, true), 12);
        if (g.journal && active && g.slot(now) >= 0) {
            add(c, text(Goal.time(g.slot(now)) + " check-in", 13, SUB, false), 5);
        }
        LinearLayout actions = row();
        add(c, actions, 14);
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

    private void lockScreen() {
        boolean on = db.prefs.getBoolean("wall", false);
        heading(on ? "HOURLY UPDATES ON" : "PREVIEW", "Lock screen");
        Board board = Wallpaper.snapshot(db, db.goals(), LocalDateTime.now());
        float ratio = Wallpaper.ratio(this);
        ImageView preview = new ImageView(this);
        preview.setImageBitmap(Wallpaper.render(board, 540, ratio));
        preview.setContentDescription("Lock-screen wallpaper with " + board.rows.size() + " goals");
        preview.setBackground(shape(BG, EDGE, 17));
        preview.setClipToOutline(true);
        LinearLayout line = row();
        line.setGravity(Gravity.CENTER);
        add(body, line, 17);
        int width = Math.min(dp(188), Math.round(getResources().getDisplayMetrics().heightPixels * .44f / ratio));
        put(line, preview, width, Math.round(width * ratio), 0, 0);
        String err = db.prefs.getString("wallError", "");
        if (!err.isEmpty()) add(body, text(err, 15, AMBER, false), 12);
        else if (on && db.prefs.contains("updated")) {
            LocalDateTime at = local(db.prefs.getLong("updated", 0));
            add(body, text("Last applied  ·  " + at.format(DAY) + " at " + at.format(Goal.CLOCK), 13, MINT, true), 12);
        }
        if (board.rows.isEmpty()) {
            add(body, text("No pinned goals are active today. Edit a goal on Today to pin it.", 15, AMBER, false), 12);
        }
        if (on) {
            LinearLayout buttons = row();
            add(body, buttons, 16);
            flex(buttons, primary("Refresh now", () -> applyWall(true)));
            gap(buttons, 10);
            flex(buttons, secondary("Turn off", this::stopWall));
        } else {
            add(body, primary("Enable lock screen", () -> {
                if (db.pinsExcept(0) == 0) {
                    toast("Pin a goal before enabling the wallpaper.");
                    return;
                }
                new AlertDialog.Builder(this).setTitle("Replace your lock wallpaper?")
                        .setMessage("Anyone who sees your lock screen can read pinned titles and status. Notes stay private. The image refreshes hourly and when you check off a goal.\n\nSave your current wallpaper first if you want it back. GoalPulse cannot restore it. Your home screen is not targeted.")
                        .setNegativeButton("Cancel", null).setPositiveButton("Enable", (d,w) -> {
                            db.prefs.edit().putBoolean("wall", true).apply();
                            applyWall(true);
                        }).show();
            }), 15);
        }
        add(body, label("COLOUR", SUB), 20);
        options(Board.THEMES, board.theme, 0, "theme");
        add(body, label("POSITION", SUB), 17);
        options(new String[]{"Higher", "Middle", "Lower"}, board.position, -1, "position");
        add(body, text("Your phone adds its own clock and notifications. Move the list to avoid overlap. Tick goals in the app or from a notification.", 14, SUB, false), 16);
        add(body, text("All active pinned goals appear together. The wallpaper refreshes on the hour, including overnight. If another image takes over on HyperOS, turn off Wallpaper Carousel or Glance.", 14, SUB, false), 10);
    }

    private void options(String[] items, int selected, int offset, String preference) {
        LinearLayout choices = row();
        add(body, choices, 8);
        for (int i = 0; i < items.length; i++) {
            if (i > 0) gap(choices, 6);
            int value = i + offset;
            boolean chosen = value == selected;
            TextView b = button(items[i], chosen ? MINT : RAISED, chosen ? INK : TEXT, () -> {
                db.prefs.edit().putInt(preference, value).apply();
                render(true);
                if (db.prefs.getBoolean("wall", false)) applyWall(false);
            });
            b.setSelected(chosen);
            flex(choices, b);
        }
    }

    private void applyWall(boolean feedback) {
        if (feedback) toast("Updating lock screen…");
        Reminders.sync(this, true, () -> {
            if (visible.get() != this || editor != null) return;
            if (feedback && db.prefs.getBoolean("wall", false))
                toast(db.prefs.contains("wallError") ? "Check wallpaper settings" : "Lock screen updated");
            render(true);
        });
    }

    private void stopWall() {
        new AlertDialog.Builder(this).setTitle("Stop hourly updates?")
                .setMessage("Keep the last image or clear GoalPulse’s lock wallpaper. Clearing it may show your home wallpaper. Your earlier lock image cannot be restored here.")
                .setPositiveButton("Clear image", (d,w) -> disableWall(true))
                .setNeutralButton("Keep image", (d,w) -> disableWall(false))
                .setNegativeButton("Cancel", null).show();
    }

    private void disableWall(boolean remove) {
        Wallpaper.stop(getApplicationContext(), db, remove, MainActivity::refreshIfVisible);
        render(true);
    }

    private void setup() {
        heading("GOALPULSE", "Setup");
        boolean allowed = Reminders.allowed(this);
        boolean exact = Reminders.exact(this);
        boolean on = db.prefs.getBoolean("wall", false);
        setupBlock("Notifications", allowed ? "Enabled" : "Off",
                "Receive your own prompt. You can write a note or check off the goal from the notification.",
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
        setupBlock("Lock screen", on ? "On" : "Optional", "Pin up to eight goals. Only the titles, timing and status appear.",
                on ? "Manage wallpaper" : "Preview wallpaper", () -> navigate(2), on);
        LinearLayout help = card(15);
        add(help, text("POCO and Xiaomi phones", 18, TEXT, true), 0);
        add(help, text("If reminders are late, allow Background autostart for GoalPulse under Settings → Apps → Permissions. In battery settings, choose No restrictions for GoalPulse. Menu names vary.", 15, SUB, false), 10);
        add(help, text("If you force-stop the app, open it again to restart reminders.", 14, SUB, false), 9);
        add(help, link("Open app settings", this::appSettings), 6);
        add(body, label("LOCAL STORAGE", MINT), 24);
        add(body, text("Everything is stored on this phone. Uninstalling clears your entries. A wallpaper you applied can stay until you change it.", 14, SUB, false), 8);
        add(body, text("GoalPulse 1.0.0   ·   No ads or accounts", 13, SUB, false), 16);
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
    private void notificationSettings() {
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
    private void exactSettings() {
        if (Build.VERSION.SDK_INT >= 31)
            openSettings(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
    }
    private void appSettings() {
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        catch (RuntimeException e) { toast("Open Settings → Apps → GoalPulse"); }
    }
    private void openSettings(Intent intent) {
        try { startActivity(intent); } catch (RuntimeException e) { appSettings(); }
    }
}
