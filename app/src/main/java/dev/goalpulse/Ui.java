package dev.goalpulse;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

abstract class Ui extends Activity {
    static final int BG = DarkLord.NIGHT, PANEL = 0xff0d1c1c, RAISED = 0xff193432, EDGE = 0xff2a4943;
    static final int TEXT = 0xffeff8f4, SUB = 0xffacc4bc, MINT = DarkLord.JADE, INK = 0xff06271e;
    static final int AMBER = DarkLord.GOLD, PINK = 0xffffa29a, ACTIVE = 0xff103b31;
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    LinearLayout root, body;
    ScrollView scroll;

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }
    void pad(View view, int x, int y) { view.setPadding(dp(x), dp(y), dp(x), dp(y)); }
    LinearLayout col() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    void put(LinearLayout parent, View child, int width, int height, int top, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height, weight);
        p.topMargin = dp(top);
        parent.addView(child, p);
    }
    void add(LinearLayout p, View v, int top) { put(p, v, MATCH, WRAP, top, 0); }
    void flex(LinearLayout row, View v) { put(row, v, 0, WRAP, 0, 1); }
    void gap(LinearLayout row, int w) { put(row, new View(this), dp(w), 1, 0, 0); }
    GradientDrawable shape(int fill, int border, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radius));
        if (border != 0) g.setStroke(dp(1), border);
        return g;
    }
    void tap(View v, int fill, int radius, Runnable action) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x3379f2c2), shape(fill, 0, radius),
                shape(0xffffffff, 0, radius)));
        v.setFocusable(true);
        v.setOnClickListener(x -> action.run());
    }
    TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        if (bold && size>=21) t.setTypeface(DarkLord.DISPLAY);
        if (size>=18) t.setLetterSpacing(-.015f);
        t.setTextSize(size);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, 1.08f);
        return t;
    }
    TextView label(String value, int color) {
        TextView t = text(value, 11, color, true);
        t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setLetterSpacing(.1f);
        return t;
    }
    void heading(String kicker,String line) { heading(kicker,line,0); }

    void heading(String kicker,String line,int mood) {
        LinearLayout heading=row(), title=col();
        add(body,heading,0);
        flex(heading,title);
        add(title,label(kicker,DarkLord.GOLD),0);
        add(title,text(line,30,DarkLord.IVORY,true),5);
        View rule=new View(this) {
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float y=getHeight()*.5f;
                p.setShader(new android.graphics.LinearGradient(0,0,getWidth(),0,
                        DarkLord.GOLD,0x00e9c888,android.graphics.Shader.TileMode.CLAMP));
                c.drawRect(dp(10),y-dp(1)/3f,getWidth(),y+dp(1)/3f,p);
                p.setShader(null);
                DarkLord.star(c,p,dp(4),y,dp(5),DarkLord.GOLD);
            }
        };
        put(title,rule,MATCH,dp(10),7,0);
        gap(heading,7);
        View crest=new View(this) {
            @Override protected void onDraw(Canvas c) {
                DarkLord.seal(getContext(),c,mood,getWidth()/2f,getHeight()/2f,getHeight()*.45f,mood==10);
            }
        };
        crest.setContentDescription(Companion.VOLDEMORT.title+" · "+Voldemort.NAMES[mood]);
        put(heading,crest,dp(90),dp(88),0,0);
    }

    void divider(LinearLayout parent, int margin) {
        View line=new View(this);
        line.setBackgroundColor(EDGE);
        put(parent,line,MATCH,dp(1),margin,0);
    }

    LinearLayout card(int top) {
        LinearLayout c = col();
        GradientDrawable surface=shape(PANEL,EDGE,16);
        surface.setOrientation(GradientDrawable.Orientation.TL_BR);
        surface.setColors(new int[]{0xff102623,0xff0b1919,0xff0a1617});
        c.setBackground(surface);
        pad(c, 15, 14);
        add(body, c, top);
        return c;
    }
    TextView button(String name, int fill, int color, Runnable action) {
        TextView t = text(name, 14, color, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));
        pad(t, 9, 9);
        tap(t, fill, 9, action);
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Button.class.getName());
            }
        });
        return t;
    }
    TextView primary(String name, Runnable action) { return button(name, MINT, INK, action); }
    TextView secondary(String name, Runnable action) { return button(name, RAISED, TEXT, action); }
    TextView link(String name, Runnable action) { return button(name, 0, MINT, action); }
    CheckBox check(String value, boolean checked) {
        CheckBox v = new CheckBox(this);
        v.setText(value);
        v.setTextSize(15);
        v.setTextColor(TEXT);
        v.setMinHeight(dp(48));
        v.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{MINT,SUB}));
        v.setChecked(checked);
        return v;
    }
    EditText field(String value, String hint, int limit, int lines) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES |
                (lines > 1 ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        if (lines == 1) e.setSingleLine(true);
        else { e.setMinLines(lines); e.setMaxLines(7); }
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        e.setTextColor(TEXT);
        e.setHintTextColor(0xff91a9a1);
        e.setTextSize(16);
        e.setBackground(shape(PANEL, EDGE, 9));
        e.setOnFocusChangeListener((v, focused) -> v.setBackground(shape(PANEL,focused ? MINT : EDGE,9)));
        e.setMinHeight(dp(48));
        pad(e,12,11);
        e.setHint(hint);
        e.setText(value);
        e.setSelection(e.getText().length());
        return e;
    }

    void newPage() {
        root.removeAllViews();
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        body = col();
        int dx = Math.max(dp(18), (getResources().getDisplayMetrics().widthPixels - dp(620)) / 2);
        body.setPadding(dx, dp(17), dx, dp(24));
        scroll.addView(body, new ScrollView.LayoutParams(MATCH, WRAP));
        put(root, scroll, MATCH, 0, 0, 1);
    }

    View icon(int which, int color) {
        return new View(this) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float unit = Math.min(getWidth(), getHeight()) / 24f;
                c.scale(unit, unit);
                p.setColor(color);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.9f);
                p.setStrokeCap(Paint.Cap.ROUND);
                if (which == 0) {
                    c.drawArc(2.5f, 2.5f, 21.5f, 21.5f, -8, 296, false, p);
                    c.drawLine(8, 11, 11.5f, 15, p);
                    c.drawLine(11.5f, 15, 20, 5, p);
                } else if (which == 1) {
                    c.drawRoundRect(4, 3, 20, 21, 3, 3, p);
                    c.drawLine(8, 3, 8, 21, p);
                    c.drawLine(12, 9, 16, 9, p);
                    c.drawLine(12, 13, 15, 13, p);
                } else if (which == 2) {
                    c.drawRoundRect(2, 5, 22, 19, 3, 3, p);
                    c.drawLine(6, 10, 10, 10, p);
                    c.drawLine(6, 14, 8, 14, p);
                    c.drawCircle(16, 12, 2.5f, p);
                } else {
                    for (int i = 0; i < 2; i++) {
                        int y = 7 + i * 10, x = 9 + i * 6;
                        c.drawLine(3, y, x-3, y, p);
                        c.drawLine(x+3, y, 21, y, p);
                        c.drawCircle(x, y, 3, p);
                    }
                }
            }
        };
    }
}
