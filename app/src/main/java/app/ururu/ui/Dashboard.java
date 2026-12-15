package app.ururu.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.*;
import android.util.Log;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import static android.view.ViewGroup.LayoutParams.*;

public final class Dashboard extends LinearLayout {
    private static final int GRID_ID = 0x7f0900bf;
    private static final String TAG = "UruruDashboard";
    private final Host host;
    private final View grid;
    private final SharedPreferences prefs, appearance;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (store, key) -> {
        if (key == null || key.equals("theme_mode")) post(this::refreshTheme);
    };

    public static void window(android.app.Activity activity, boolean dark) {
        activity.getWindow().setBackgroundDrawable(new ColorDrawable(dark ? 0xff101114 : 0xfff8f8fa));
    }
    private void refreshTheme() {
        if (isAttachedToWindow()) sync(host.panel);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        appearance.registerOnSharedPreferenceChangeListener(listener);
    }
    private final boolean dark, ko;
    private final int bg, surface, ink, muted, line, accent;
    private final List<ImageView> icons = new ArrayList<>();
    private LinearLayout cards;
    private ScrollView scroll;
    private EditText search;
    private TextView guide;

    public static boolean listGuide(FrameLayout frame) {
        if (frame == null) return false;
        Dashboard screen = frame.findViewWithTag(TAG);
        if (screen == null || screen.cards == null) return false;
        screen.showGuide();
        return true;
    }

    private void showGuide() {
        if (guide != null || prefs.getBoolean("guideRead", false)) return;
        guide = label(tr("앱을 눌러 실행하고 길게 눌러 설정을 여세요.",
                "Tap an app to open it. Hold to manage it."),13,muted,false);
        guide.setPadding(dp(4),dp(6),dp(4),dp(12));
        guide.setGravity(Gravity.CENTER);
        cards.addView(guide,MATCH_PARENT,WRAP_CONTENT);
        if (search.length() > 0) guide.setVisibility(GONE);
    }

    public static void sync(Object panel) {
        FrameLayout frame = null;
        try {
            Host host = new Host(panel);
            frame = host.frame;
            if (frame == null) return;
            Dashboard previous = frame.findViewWithTag(TAG);
            Dashboard next = new Dashboard(host);
            boolean grid = next.prefs.getBoolean("grid", false) && !host.items.isEmpty();
            next.render(grid);
            if (previous != null) frame.removeView(previous);
            frame.addView(next, MATCH_PARENT, grid ? WRAP_CONTENT : MATCH_PARENT);
        } catch (ReflectiveOperationException | RuntimeException e) {
            restore(frame, e);
        }
    }

    private static void restore(FrameLayout frame, Exception e) {
        Log.w(TAG, "Restoring built-in grid", e);
        if (frame == null) return;
        View overlay = frame.findViewWithTag(TAG);
        if (overlay != null) frame.removeView(overlay);
        View grid = frame.findViewById(GRID_ID);
        if (grid != null) {
            grid.setLayoutParams(new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
            grid.setVisibility(VISIBLE);
        }
    }

    private Dashboard(Host host) {
        super(host.frame.getContext());
        this.host = host;
        grid = host.frame.findViewById(GRID_ID);
        prefs = getContext().getSharedPreferences("ururu_layout", 0);
        Configuration config = getResources().getConfiguration();
        ko = "ko".equals(config.getLocales().get(0).getLanguage());
        appearance = getContext().getSharedPreferences("host_appearance", 0);
        String mode = appearance.getString("theme_mode", "DARK");
        dark = "DARK".equals(mode) || ("AUTO".equals(mode)
                && (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        bg = dark ? 0xff101114 : 0xfff8f8fa;
        surface = dark ? 0xff191a1f : Color.WHITE;
        ink = dark ? 0xfff3f3f6 : 0xff19191e;
        muted = dark ? 0xffa6a6b5 : 0xff626271;
        line = dark ? 0xff303138 : 0xffe1e1e8;
        accent = dark ? 0xffb5afff : 0xff584dcc;
        setTag(TAG);
        setOrientation(VERTICAL);
        setBackgroundColor(bg);
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private String tr(String kr, String en) { return ko ? kr : en; }
    private LinearLayout group(boolean vertical) {
        LinearLayout g = new LinearLayout(getContext());
        g.setOrientation(vertical ? VERTICAL : HORIZONTAL);
        g.setGravity(Gravity.CENTER_VERTICAL);
        return g;
    }
    private TextView label(String text, int size, int color, boolean medium) {
        TextView v = new TextView(getContext());
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        v.setLetterSpacing(size > 19 ? -.032f : -.008f);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    private GradientDrawable box(int color, int radius, int border) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (border != 0) d.setStroke(Math.max(1, dp(1)), border);
        return d;
    }
    private void touch(View v, int radius, View.OnClickListener tap) {
        v.setForeground(new RippleDrawable(android.content.res.ColorStateList.valueOf(
                dark ? 0x25ffffff : 0x16000000), null, box(Color.WHITE, radius, 0)));
        v.setOnClickListener(tap);
        v.setFocusable(true);
    }
    private void space(LinearLayout parent, int n) {
        parent.addView(new Space(getContext()), dp(n), dp(n));
    }
    private void toggle(boolean toGrid) {
        dismissKeyboard();
        prefs.edit().putBoolean("grid", toGrid).apply();
        // A drag in the native grid may have changed the order.
        sync(host.panel);
    }
    private void render(boolean nativeGrid) throws ReflectiveOperationException {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT);
        if (nativeGrid) {
            lp.topMargin = dp(48);
            TextView list = label(tr("목록으로 보기", "List view"), 14, accent, true);
            list.setGravity(Gravity.CENTER);
            touch(list, 8, v -> toggle(false));
            addView(list, MATCH_PARENT, dp(48));
        } else if (host.items.isEmpty()) {
            empty();
        } else {
            library();
        }
        grid.setLayoutParams(lp);
        grid.setVisibility(nativeGrid ? VISIBLE : GONE);
    }

    private View createButton() {
        LinearLayout btn = group(false);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(52));
        GradientDrawable fill = box(0xff6259d9, 13, 0x55ffffff);
        fill.setColors(new int[]{0xff766cf1,0xff5c50d3});
        btn.setBackground(fill);
        btn.addView(new Glyph('+', Color.WHITE), dp(21), dp(21));
        space(btn, 8);
        btn.addView(label(tr("앱 복제하기","Clone app"),16,Color.WHITE,true));
        touch(btn,13,v -> {
            dismissKeyboard();
            try { host.choose(); }
            catch (ReflectiveOperationException e) { restore(host.frame,e); }
        });
        LinearLayout actions = group(false);
        actions.addView(btn,new LayoutParams(0,WRAP_CONTENT,1));
        space(actions,8);
        TextView web = label(tr("웹 앱","Web apps"),15,ink,true);
        web.setGravity(Gravity.CENTER);
        web.setBackground(box(surface,13,line));
        touch(web,13,v -> WebApps.library(getContext()));
        actions.addView(web,dp(96),dp(52));
        return actions;
    }

    private void empty() {
        // Keep the instruction across successive refreshes after the first clone.
        if (!prefs.contains("guideRead")) prefs.edit().putBoolean("guideRead",false).apply();
        ScrollView scroller = new ScrollView(getContext());
        scroller.setFillViewport(true);
        LinearLayout content = group(true);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(18),dp(16),dp(18),dp(60));
        content.addView(new Artwork(getContext(),false,dark),MATCH_PARENT,dp(232));
        space(content, 14);
        TextView title = label(tr("첫 앱을 복제해 보세요","Clone your first app"),27,ink,true);
        title.setGravity(Gravity.CENTER);
        content.addView(title);
        space(content,10);
        TextView hint = label(tr("한 기기에서 여러 계정을\n로그아웃 없이 사용하세요.",
                "Use a second account without\nsigning out of your first."),15,muted,false);
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(dp(3),1);
        content.addView(hint);
        space(content,30);
        content.addView(createButton(),MATCH_PARENT,WRAP_CONTENT);
        scroller.addView(content,MATCH_PARENT,WRAP_CONTENT);
        addView(scroller,MATCH_PARENT,MATCH_PARENT);
    }

    private void library() throws ReflectiveOperationException {
        setPadding(dp(18),0,dp(18),dp(14));
        boolean shortScreen = getResources().getConfiguration().screenHeightDp < 540;
        if (!shortScreen) {
            LinearLayout hero = group(false);
            GradientDrawable wash = box(surface,16,line);
            wash.setOrientation(GradientDrawable.Orientation.TL_BR);
            wash.setColors(new int[]{surface, dark ? 0xff1e1e2e : 0xffefedff});
            hero.setBackground(wash);
            hero.setPadding(dp(19),0,dp(7),0);
            LinearLayout caption = group(true);
            caption.addView(label(tr("내 앱","My apps"),25,ink,true));
            space(caption,4);
            int n = host.items.size();
            caption.addView(label(tr("복제 앱 " + n + "개",n + (n == 1 ? " clone" : " clones")),14,muted,false));
            hero.addView(caption,new LayoutParams(0,WRAP_CONTENT,1));
            hero.addView(new Artwork(getContext(),true,dark),dp(119),dp(116));
            space(this,8);
            addView(hero,MATCH_PARENT,WRAP_CONTENT);
        }
        space(this,14);
        LinearLayout tools = group(false);
        LinearLayout field = group(false);
        field.setBackground(box(surface,12,line));
        field.setPadding(dp(14),0,0,0);
        field.addView(new Glyph('?', muted),dp(20),dp(20));
        search = new EditText(getContext());
        search.setBackground(null);
        search.setTextSize(15);
        search.setTextColor(ink);
        search.setSingleLine();
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setHint(tr("복제 앱 검색","Search clones"));
        search.setHintTextColor(muted);
        search.setPadding(dp(10),0,0,0);
        search.setOnEditorActionListener((v,action,event) -> { dismissKeyboard(); return true; });
        field.addView(search,new LayoutParams(0,dp(48),1));
        Glyph clear = new Glyph('x',muted);
        clear.setContentDescription(tr("검색어 지우기","Clear search"));
        touch(clear,12,v -> search.setText(""));
        clear.setVisibility(GONE);
        field.addView(clear,dp(48),dp(48));
        tools.addView(field,new LayoutParams(0,WRAP_CONTENT,1));
        space(tools,10);
        Glyph switcher = new Glyph('#',ink);
        switcher.setBackground(box(surface,12,line));
        switcher.setContentDescription(tr("격자 보기 및 순서 변경","Grid view and reorder"));
        touch(switcher,12,v -> toggle(true));
        tools.addView(switcher,dp(48),dp(48));
        addView(tools,MATCH_PARENT,WRAP_CONTENT);
        space(this,14);
        scroll = new ScrollView(getContext());
        cards = group(true);
        scroll.addView(cards,MATCH_PARENT,WRAP_CONTENT);
        addView(scroll,new LayoutParams(MATCH_PARENT,0,1));
        for (Host.Item item : host.items) row(item);
        TextView blank = label(tr("검색 결과가 없어요","No matching clones"),15,muted,false);
        blank.setGravity(Gravity.CENTER);
        blank.setVisibility(GONE);
        cards.addView(blank,MATCH_PARENT,dp(88));
        if (!prefs.getBoolean("guideRead",true)) showGuide();
        search.addTextChangedListener(new TextWatcher() {
            private final List<String> searchKeys = new ArrayList<>();
            private String previous = "";
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable s) {
                String query = s.toString().trim().toLowerCase(Locale.ROOT);
                clear.setVisibility(s.length() == 0 ? GONE : VISIBLE);
                if (query.equals(previous)) return;
                previous = query;
                if (searchKeys.isEmpty()) {
                    for (Host.Item item : host.items)
                        searchKeys.add((item.title+" "+item.pkg).toLowerCase(Locale.ROOT));
                }
                boolean found = false;
                for (int i=0; i<host.items.size(); i++) {
                    boolean show = searchKeys.get(i).contains(query);
                    cards.getChildAt(i).setVisibility(show ? VISIBLE : GONE);
                    found |= show;
                }
                blank.setVisibility(found ? GONE : VISIBLE);
                if (guide != null) guide.setVisibility(query.isEmpty() ? VISIBLE : GONE);
                scroll.scrollTo(0,0);
            }
        });
        space(this,10);
        addView(createButton(),MATCH_PARENT,WRAP_CONTENT);
    }

    private void row(Host.Item item) throws ReflectiveOperationException {
        LinearLayout row = group(false);
        row.setBackground(box(surface,14,line));
        row.setPadding(dp(14),dp(10),dp(5),dp(10));
        ImageView image = new ImageView(getContext());
        item.bind(image);
        icons.add(image);
        row.addView(image,dp(46),dp(46));
        space(row,13);
        LinearLayout text = group(true);
        TextView title = label(item.title,16,ink,true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        text.addView(title);
        space(text,2);
        TextView sub = label(tr("복제본 ", "Clone ") + (item.id + 1) + "  ·  " + item.pkg,12,muted,false);
        sub.setSingleLine();
        sub.setEllipsize(TextUtils.TruncateAt.END);
        text.addView(sub);
        row.addView(text,new LayoutParams(0,WRAP_CONTENT,1));
        TextView open = label(tr("실행","Open"),13,accent,true);
        open.setPadding(dp(10),dp(6),dp(10),dp(6));
        open.setBackground(box(dark ? 0xff2a2842 : 0xffeeecff,8,0));
        if (getResources().getConfiguration().screenWidthDp >= 360
                && getResources().getConfiguration().fontScale <= 1.25f) row.addView(open);
        Glyph settings = new Glyph('=',muted);
        settings.setContentDescription(item.title + tr(" 설정"," settings"));
        touch(settings,12,v -> item.settings(getContext()));
        row.addView(settings,dp(48),dp(48));
        touch(row,14,v -> {
            dismissKeyboard();
            prefs.edit().putBoolean("guideRead",true).apply();
            if (guide != null) { cards.removeView(guide); guide = null; }
            if (WebApps.existing(getContext(),item.pkg)) return;
            try { item.launch(); }
            catch (ReflectiveOperationException e) { restore(host.frame,e); }
        });
        row.setOnLongClickListener(v -> { item.settings(getContext()); return true; });
        LayoutParams lp = new LayoutParams(MATCH_PARENT,WRAP_CONTENT);
        lp.bottomMargin = dp(9);
        cards.addView(row,lp);
    }

    private void dismissKeyboard() {
        if (search != null) {
            search.clearFocus();
            getContext().getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(),0);
        }
    }
    @Override protected void onDetachedFromWindow() {
        appearance.unregisterOnSharedPreferenceChangeListener(listener);
        for (ImageView image : icons) host.release(image);
        super.onDetachedFromWindow();
    }

    private final class Glyph extends View {
        final char shape;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(char shape, int color) {
            super(Dashboard.this.getContext());
            this.shape = shape;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.9f);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override protected void onDraw(Canvas c) {
            c.translate(getWidth()/2f, getHeight()/2f);
            float scale = getResources().getDisplayMetrics().density;
            c.scale(scale,scale);
            switch (shape) {
                case '?':
                    c.drawCircle(-1.5f,-1.5f,6,paint);
                    c.drawLine(3,3,7.5f,7.5f,paint);
                    break;
                case '#':
                    for(int x : new int[]{-8,2}) for(int y : new int[]{-8,2})
                        c.drawRoundRect(x,y,x+6,y+6,1.5f,1.5f,paint);
                    break;
                case '=':
                    for(int j : new int[]{-1,1}) {
                        c.drawLine(-8,4*j,8,4*j,paint);
                        paint.setStyle(Paint.Style.FILL);
                        c.drawCircle(3*j,4*j,2.9f,paint);
                    }
                    break;
                default:
                    if (shape == 'x') c.rotate(45);
                    c.drawLine(-7,0,7,0,paint);
                    c.drawLine(0,-7,0,7,paint);
            }
        }
    }
}
