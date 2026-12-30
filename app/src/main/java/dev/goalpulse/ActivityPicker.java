package dev.goalpulse;

import android.app.AlertDialog;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import static dev.goalpulse.Ui.*;
import dev.goalpulse.FocusDay.Choice;

/** Search and the note stay in place while just the activity rows scroll. */
final class ActivityPicker extends BaseAdapter {
    private final PulseActivity a;
    private final List<Choice> catalog;
    private final List<Choice> visible=new ArrayList<>();
    private final EditText search;
    private final ListView list;
    private final Runnable changed;
    private String newName;
    Choice selected;

    ActivityPicker(PulseActivity activity, LinearLayout box, Runnable changed) {
        a=activity;
        this.changed=changed;
        catalog=a.db.activities();
        search=a.field("","Search or add an activity",60,1);
        search.setContentDescription("Search or add an activity");
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        a.add(box,search,12);
        list=new ListView(a);
        list.setDivider(new ColorDrawable(0x00000000));
        list.setDividerHeight(a.dp(5));
        list.setScrollbarFadingEnabled(false);
        list.setVerticalScrollBarEnabled(true);
        list.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_INSET);
        list.setSelector(new ColorDrawable(0x3372ff92));
        list.setDrawSelectorOnTop(true);
        list.setAdapter(this);
        list.setOnItemClickListener((parent,v,i,id)->choose(i));
        a.put(box,list,MATCH,a.dp(235),10,1);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) { filter(); }
        });
        filter();
    }

    String query() { return search.getText().toString(); }

    private void filter() {
        String name=Choice.clean(query());
        String key=Choice.key(name);
        newName=name.isEmpty()?null:name;
        visible.clear();
        for (Choice item:catalog) {
            if (!item.matches(name)) continue;
            if (Choice.key(item.name).equals(key)) {
                newName=null;
                visible.add(0,item);
            } else visible.add(item);
        }
        // Typing a different activity must never save the previous selection by accident.
        if (!name.isEmpty()) selected=null;
        notifyDataSetChanged();
        list.setSelection(0);
        changed.run();
    }

    private void choose(int index) {
        if (index<visible.size()) {
            select(visible.get(index));
            return;
        }
        String name=newName;
        if (name==null) return;
        int[] codes={FocusDay.PRODUCTIVE,FocusDay.PERSONAL,FocusDay.WASTED};
        new AlertDialog.Builder(a).setTitle("How should this count?")
                .setItems(new String[]{"Productive · toward my goal","Personal · other time","Wasted"},
                        (dlg,i)->select(new Choice(name,codes[i])))
                .setNegativeButton("Cancel",null).show();
    }

    void restore(Choice choice,String query) {
        if (choice!=null) select(choice);
        if (!query.isEmpty()) search.setText(query);
    }

    private void select(Choice item) {
        int index=0;
        while(index<catalog.size() && !catalog.get(index).name.equals(item.name)) index++;
        if(index==catalog.size()) { catalog.add(0,item); index=0; }
        search.setText("");
        search.clearFocus();
        a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(),0);
        selected=item;
        notifyDataSetChanged();
        list.setSelection(index);
        changed.run();
    }

    @Override public int getCount() { return visible.size()+(newName!=null?1:0); }
    @Override public Object getItem(int pos) { return pos<visible.size()?visible.get(pos):newName; }
    @Override public long getItemId(int pos) { return pos; }
    @Override public View getView(int pos,View old,ViewGroup parent) {
        TextView row=old instanceof TextView?(TextView)old:a.text("",15,TEXT,true);
        row.setMinHeight(a.dp(48));
        row.setGravity(Gravity.CENTER_VERTICAL);
        a.pad(row,13,9);
        boolean create=pos==visible.size();
        Choice item=create?null:visible.get(pos);
        boolean chosen=item!=null && selected!=null && selected.name.equals(item.name);
        int ink=item==null?MINT:item.activity==FocusDay.PERSONAL?0xff9bc8ff:
                item.activity==FocusDay.WASTED?AMBER:MINT;
        row.setText(create?"＋ Add “"+newName+"”":item.name);
        row.setBackground(a.shape(chosen?ink:RAISED,0,9));
        row.setTextColor(chosen?INK:create?MINT:TEXT);
        row.setActivated(chosen);
        return row;
    }
}
