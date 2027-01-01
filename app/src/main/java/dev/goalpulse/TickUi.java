package dev.goalpulse;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static dev.goalpulse.Ui.*;

final class TickUi {
    static void settings(PulseActivity a) {
        Store db=a.db;
        boolean paired=TickToken.saved(db), active=TickSync.enabled(db);
        LinearLayout card=a.card(12), top=a.row();
        a.add(card,top,0);
        a.flex(top,a.text("TickTick Inbox",20,TEXT,true));
        a.put(top,a.label(active?"ON":paired?"PAUSED":"OFF",active?MINT:AMBER),WRAP,WRAP,0,0);
        a.add(card,a.text("10 AM  ·  Today’s tasks\n10 PM  ·  Tomorrow’s plan",15,SUB,false),9);
        String status=TickSync.status(db);
        if(!status.isEmpty()) a.add(card,a.text(status,14,paired && !active?AMBER:MINT,false),9);
        if(!paired) {
            a.add(card,a.text("Optional. Import scheduled Inbox tasks without replacing your own.",14,SUB,false),8);
            if(!TickSync.busy()) a.add(card,a.secondary("Connect TickTick",()->connect(a)),12);
            return;
        }
        if (active) {
            int queued=TickDb.pending(db);
            if (queued>0) a.add(card,a.text(queued+" waiting to send",14,AMBER,false),6);
            LocalDateTime now=LocalDateTime.now();
            boolean tomorrow=Inbox.target(now).isAfter(now.toLocalDate());
            a.add(card,a.text(tomorrow?"Sync now imports tomorrow’s Inbox.":"Sync now imports today’s Inbox.",14,SUB,false),9);
            if(!TickSync.busy()) a.add(card,a.primary("Sync now",()->
                    TickSync.manual(a,Inbox.target(LocalDateTime.now()),null)),12);
            CheckBox send=a.check("Also complete in TickTick",TickSync.writes(db));
            send.setOnClickListener(v->{
                if (send.isChecked()) {
                    send.setChecked(false);
                    new AlertDialog.Builder(a).setTitle("Send checkmarks to TickTick?")
                        .setMessage("Checking a linked task in GoalPulse, the widget or notification will complete it in TickTick. Review existing checkmarks in Today. Offline checks wait for a connection. Undo in GoalPulse won’t reopen a task already sent.")
                        .setNegativeButton("Cancel",null)
                        .setPositiveButton("Enable",(d,w)->{
                            if(TickSync.enabled(db)) TickSync.setWrites(db,true);
                            a.render(true);
                        }).show();
                } else {
                    TickSync.setWrites(db,false);
                    a.render(true);
                }
            });
            a.add(card,send,4);
            a.add(card,a.text(TickSync.writes(db)?"New checkmarks on linked tasks sync automatically. Review earlier checkmarks in Today. Undo stays local.":
                    "Your checkmarks stay in GoalPulse. TickTick completions appear on refresh.",13,SUB,false),0);
        }
        a.add(card,a.link("Disconnect TickTick",()->new AlertDialog.Builder(a)
                .setTitle("Disconnect TickTick?")
                .setMessage("Keep all tasks and ticks on this phone. Remove the saved token and cancel pending syncs. An already sent request may still finish.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Disconnect",(d,w)->{
                    TickSync.disconnect(a);
                    a.render(true);
                }).show()),4);
    }

    static void offer(PulseActivity a,LinearLayout box,DailyEntry entry,Inbox.Match match) {
        boolean checked=entry.tasks.checked(match.index);
        String local=entry.tasks.items.get(match.index);
        String date=entry.date.format(java.time.format.DateTimeFormatter.ofPattern("d MMM",java.util.Locale.ENGLISH));
        LinearLayout line=a.row();
        a.add(box,line,0);
        a.gap(line,12);
        a.flex(line,a.text(checked?"Open in TickTick":"TickTick match",13,AMBER,false));
        String label=checked?"Send checkmark":"Link task";
        android.widget.TextView action=a.button(label,RAISED,MINT,()->{
            String detail="GoalPulse · "+date+"\n"+local+"\n\nTickTick Inbox · "+date+"\n"+match.remote.title;
            String question=checked
                    ? "This completes the Inbox task. Undo in GoalPulse won’t reopen it."
                    : "Link these tasks for this day. Checking this task will also complete it in TickTick.";
            new AlertDialog.Builder(a)
                    .setTitle(checked?"Complete in TickTick?":"Link to TickTick?")
                    .setMessage(detail+"\n\n"+question)
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton(checked?(match.linked?"Send":"Link & send"):"Link",(d,w)->{
                        if (!TickDb.confirm(a.db,entry,match)) {
                            a.toast("The task or sync changed. Refresh today and try again.");
                            a.render(true);
                        } else if (checked) {
                            TickSync.manual(a,entry.date,null);
                        } else {
                            a.toast("Linked to TickTick");
                            a.render(true);
                        }
                    }).show();
        });
        action.setContentDescription(label+", "+local);
        a.put(line,action,WRAP,WRAP,0,0);
    }

    private static void connect(PulseActivity a) {
        LinearLayout content=a.col();
        a.pad(content,21,18);
        a.add(content,a.label("OPTIONAL   /   TICKTICK",MINT),0);
        a.add(content,a.text("Connect Inbox",24,DarkLord.IVORY,true),8);
        a.add(content,a.text("On TickTick Web, open your avatar → Settings → Account & Security → API Token. Create a token and paste it here.",15,TEXT,false),12);
        a.add(content,a.link("Open TickTick Web",()->{
            try { a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://ticktick.com/webapp/"))); }
            catch (android.content.ActivityNotFoundException missing) {a.toast("Open ticktick.com in your browser.");}
        }),4);
        EditText field=a.field("","API token",4096,1);
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        field.setSaveEnabled(false);
        field.setLongClickable(true);
        a.add(content,field,8);
        a.add(content,a.text("Keep this token private. GoalPulse encrypts it on this phone and talks directly to TickTick. Sending checkmarks starts off.",14,SUB,false),10);
        a.add(content,a.text("Imports begin now. Task names may appear on your lock screen, notifications and widgets. Your hourly notes stay local.",14,AMBER,false),9);
        ScrollView scroller=new ScrollView(a);
        scroller.addView(content);
        AlertDialog dialog=new AlertDialog.Builder(a).setView(scroller)
                .setNegativeButton("Cancel",null).setPositiveButton("Connect & sync",null).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String token=field.getText().toString().trim();
            if(!token.matches("[!-~]{8,4096}")) {
                field.setError("Paste the API token from TickTick Web");return;
            }
            if (TickSync.busy() || TickToken.saved(a.db)) return;
            dialog.dismiss();
            TickSync.manual(a,Inbox.target(LocalDateTime.now()),token);
        }));
        dialog.setOnDismissListener(d->field.setText(""));
        dialog.show();
    }

    static void importButton(PulseActivity a,LinearLayout box,LocalDate day) {
        if (!TickSync.enabled(a.db) || day.isBefore(LocalDate.now())) return;
        a.add(box,a.link("Sync from TickTick",()->TickSync.manual(a,day,null)),4);
    }
    private TickUi() {}
}
