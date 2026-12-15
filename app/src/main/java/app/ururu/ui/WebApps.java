package app.ururu.ui;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.net.URI;
import java.util.*;

public final class WebApps {
    private static final String KEY = "org.chromium.webapk.shell_apk.startUrl";

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("web_profiles",0);
    }

    static boolean valid(String url) {
        try {
            URI u = URI.create(url);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null
                    && u.getRawUserInfo()==null && u.getPort()<=65535;
        } catch (RuntimeException e) { return false; }
    }

    private static String detect(Context c,String pkg) {
        if (pkg==null || !pkg.startsWith("org.chromium.webapk.")) return null;
        try {
            PackageManager pm=c.getPackageManager();
            ApplicationInfo app=pm.getApplicationInfo(pkg,PackageManager.GET_META_DATA);
            Object value=app.metaData==null ? null : app.metaData.get(KEY);
            String url=value instanceof Integer ? pm.getResourcesForApplication(app).getString((Integer)value)
                    : (String)value;
            return valid(url) ? url : null;
        } catch (Exception e) { return null; }
    }

    public static boolean select(Context c,String pkg) {
        String url=detect(c,pkg);
        if (url==null) return false;
        create(c,url);
        return true;
    }

    static boolean existing(Context c,String pkg) {
        String url=detect(c,pkg);
        if (url==null) return false;
        for (Object saved:prefs(c).getAll().values()) {
            if (url.equals(saved)) { library(c); return true; }
        }
        create(c,url);
        return true;
    }

    private static void create(Context c,String url) {
        EditText input=new EditText(c);
        input.setSingleLine();
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("https://example.com");
        input.setText(url);
        AlertDialog d=new AlertDialog.Builder(c).setTitle(url==null?"웹 앱 추가":"웹 앱 감지됨")
                .setMessage("주소를 확인하세요. 새 로그인 공간이 홈의 ‘웹 앱’에 저장됩니다.")
                .setView(input).setNegativeButton("취소",null).setPositiveButton("복제",null).show();
        d.getButton(-1).setOnClickListener(v -> {
            String address=input.getText().toString().trim();
            if (!address.contains(":")) address="https://"+address;
            if (!valid(address)) { input.setError("올바른 HTTPS 주소를 입력하세요"); return; }
            d.dismiss();
            open(c,"web_"+UUID.randomUUID(),address);
        });
    }

    // Chromium may retain a loaded profile until process exit. Retry on the next visit.
    private static void cleanup(SharedPreferences p,Set<String> keys) {
        for (String key:keys) {
            if (!key.startsWith("remove_")) continue;
            try {
                Object store=Class.forName("org.ib6").getMethod("a").invoke(null);
                Object boundary=store.getClass().getField("a").get(store);
                Class.forName("org.chromium.support_lib_boundary.ProfileStoreBoundaryInterface")
                        .getMethod("deleteProfile",String.class).invoke(boundary,key.substring(7));
                p.edit().remove(key).apply();
            } catch (Exception | LinkageError ignored) { /* keep tombstone */ }
        }
    }

    public static void library(Context c) {
        SharedPreferences p=prefs(c);
        Set<String> keys=p.getAll().keySet();
        cleanup(p,keys);
        List<String> ids=new ArrayList<>();
        for (String key:keys) if (key.startsWith("web_")) ids.add(key);
        Collections.sort(ids,(a,b)->Long.compare(p.getLong("time_"+a,0),p.getLong("time_"+b,0)));
        String[] labels=new String[ids.size()+1];
        labels[0]="＋  주소로 추가";
        for(int i=0;i<ids.size();i++) {
            String id=ids.get(i);
            labels[i+1]=Uri.parse(p.getString(id,"")).getHost()+"   ·   "+p.getInt("number_"+id,0);
        }
        AlertDialog d=new AlertDialog.Builder(c).setTitle("웹 앱").setItems(labels,(dialog,i)->{
            if (i==0) create(c,null);
            else { String id=ids.get(i-1); open(c,id,p.getString(id,"")); }
        }).setNegativeButton("닫기",null).show();
        d.getListView().setOnItemLongClickListener((parent,v,i,row)->{
            if(i==0) return false;
            String id=ids.get(i-1);
            d.dismiss();
            new AlertDialog.Builder(c).setTitle(labels[i]).setMessage("삭제하면 로그인과 저장 데이터가 사라집니다.")
                    .setPositiveButton("삭제",(x,y)->{
                        p.edit().remove(id).remove("number_"+id).remove("time_"+id).putBoolean("remove_"+id,true).apply();
                        library(c);
                    }).setNegativeButton("취소",null).setNeutralButton("추가 복제",(x,y)->create(c,p.getString(id,""))).show();
            return true;
        });
    }

    private static void open(Context c,String id,String url) {
        if (!valid(url)) return;
        WebView web=new WebView(c) {
            @Override protected void onWindowVisibilityChanged(int visibility) {
                super.onWindowVisibilityChanged(visibility);
                if (visibility==VISIBLE) onResume();
                else onPause();
            }
        };
        try {
            Class.forName("androidx.webkit.WebViewCompat").getMethod("setProfile",WebView.class,String.class)
                    .invoke(null,web,id);
        } catch (Exception | LinkageError e) {
            web.destroy();
            Toast.makeText(c,"분리된 프로필을 열 수 없습니다. Android System WebView를 업데이트하세요.",Toast.LENGTH_LONG).show();
            return;
        }
        SharedPreferences p=prefs(c);
        if (!p.contains(id)) {
            int n=p.getInt("count",0)+1;
            p.edit().putString(id,url).putInt("count",n).putInt("number_"+id,n)
                    .putLong("time_"+id,System.currentTimeMillis()).apply();
        }
        LinearLayout root=new LinearLayout(c), bar=new LinearLayout(c);
        View.OnLayoutChangeListener firstLayout=new View.OnLayoutChangeListener() {
            public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob) {
                if (r<=l || b<=t) return;
                v.removeOnLayoutChangeListener(this);
                web.loadUrl(url);
            }
        };
        web.addOnLayoutChangeListener(firstLayout);
        Dialog d=new Dialog(c,android.R.style.Theme_Material_Light_NoActionBar) {
            @Override public void onDetachedFromWindow() {
                super.onDetachedFromWindow();
                web.removeOnLayoutChangeListener(firstLayout);
                web.stopLoading();
                web.setWebViewClient(null);
                root.removeView(web);
                web.destroy();
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);
        TextView host=new TextView(c);
        host.setSingleLine();
        host.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        host.setGravity(Gravity.CENTER);
        host.setText(Uri.parse(url).getHost());
        Button close=new Button(c), reload=new Button(c);
        close.setText("닫기");
        close.setOnClickListener(v->d.dismiss());
        reload.setText("새로고침");
        reload.setOnClickListener(v->web.reload());
        bar.addView(close);
        bar.addView(host,new LinearLayout.LayoutParams(0,-1,1));
        bar.addView(reload);
        root.addView(bar,-1,-2);
        root.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        WebSettings s=web.getSettings();
        // Use the measured mobile width without fitting a desktop layout to the screen.
        s.setUseWideViewPort(false);
        s.setLoadWithOverviewMode(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setDomStorageEnabled(true);
        s.setJavaScriptEnabled(true);
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest request) {
                return !valid(request.getUrl().toString());
            }
            public void onPageStarted(WebView w,String address,Bitmap icon) {
                host.setText(Uri.parse(address).getHost());
            }
            public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError e) {
                if(r.isForMainFrame()) Toast.makeText(c,e.getDescription(),Toast.LENGTH_LONG).show();
            }
        });
        Window window=d.getWindow();
        if (android.os.Build.VERSION.SDK_INT>=30) {
            window.setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets padding=insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(padding.left,padding.top,padding.right,padding.bottom);
                return WindowInsets.CONSUMED;
            });
        } else {
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        d.setContentView(root);
        d.setOnKeyListener((dialog,k,event)->{
            if(k!=KeyEvent.KEYCODE_BACK || !web.canGoBack()) return false;
            if(event.getAction()==KeyEvent.ACTION_UP) web.goBack();
            return true;
        });
        d.show();
        if (android.os.Build.VERSION.SDK_INT>=30) {
            // The dialog uses a light background even when the host uses a dark theme.
            int lightBars=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            window.getInsetsController().setSystemBarsAppearance(lightBars,lightBars);
        }
    }
}
