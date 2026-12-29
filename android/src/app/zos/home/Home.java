package app.zos.home;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The phone's home screen. One WebView shows ZOS itself and holds the bridge to Android.
 * A second WebView, with no bridge, shows websites.
 */
public class Home extends Activity {
    static final String HOST = "appassets.androidplatform.net";
    static final int PICK = 1, CAMERA = 2;
    PermissionRequest asking;
    FrameLayout root;
    WebView os, web;
    LinearLayout browser;
    TextView title;
    View video;
    WebChromeClient.CustomViewCallback videoDone;
    ValueCallback<Uri[]> picker;

    @SuppressLint("SetJavaScriptEnabled")
    WebView view() {
        WebView v = new WebView(this);
        WebSettings s = v.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        v.setWebChromeClient(new Chrome());
        return v;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.BLACK);
        bar(false);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        setContentView(root);

        os = view();
        os.setBackgroundColor(Color.BLACK);
        os.setOverScrollMode(View.OVER_SCROLL_NEVER);
        os.getSettings().setTextZoom(100);
        os.addJavascriptInterface(new Bridge(), "ZNative");
        os.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (!HOST.equals(u.getHost())) return null;
                try {
                    String p = u.getPath();
                    if (p.equals("/index.html")) return new WebResourceResponse("text/html", "utf-8", getAssets().open("index.html"));
                    if (p.startsWith("/icon/")) return new WebResourceResponse("image/png", null, icon(p.substring(6)));
                } catch (Exception e) { /* answered as an empty reply below */ }
                return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, String u) {
                if (HOST.equals(Uri.parse(u).getHost())) return false;
                visit(u);
                return true;
            }
        });
        root.addView(os, full());
        os.loadUrl("https://" + HOST + "/index.html");
    }

    FrameLayout.LayoutParams full() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    /** Draws under the status bar; dark icons when the page behind it is light. */
    void bar(boolean light) {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | (light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0));
    }

    ByteArrayInputStream icon(String pkg) throws Exception {
        Drawable d = getPackageManager().getApplicationIcon(pkg);
        Bitmap b = Bitmap.createBitmap(168, 168, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, 168, 168);
        d.draw(new Canvas(b));
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, o);
        return new ByteArrayInputStream(o.toByteArray());
    }

    void start(Intent i) {
        try { startActivity(i); } catch (Exception e) { Toast.makeText(this, "No app can open that", Toast.LENGTH_SHORT).show(); }
    }

    /** Google Play and non-web links go to their own app; websites open inside ZOS. */
    void visit(String u) {
        Uri uri = Uri.parse(u);
        String s = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        boolean site = s.equals("https") || s.equals("http");
        if (site && !"play.google.com".equals(uri.getHost())) { browse(u); return; }
        if (site || s.equals("market") || s.equals("mailto") || s.equals("geo") || s.equals("sms")) start(new Intent(Intent.ACTION_VIEW, uri));
        else if (s.equals("tel")) start(new Intent(Intent.ACTION_DIAL, uri));
        else if (s.equals("intent")) {
            try {
                Intent i = Intent.parseUri(u, Intent.URI_INTENT_SCHEME);
                String back = i.getStringExtra("browser_fallback_url");
                i.addCategory(Intent.CATEGORY_BROWSABLE);
                i.setComponent(null);
                i.setSelector(null);
                i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(i); } catch (Exception e) { if (back != null && back.startsWith("https://")) browse(back); }
            } catch (Exception e) { /* malformed link */ }
        }
    }

    Button key(String t, String say, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextColor(0xFFFFF1DC);
        b.setContentDescription(say);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(l);
        return b;
    }

    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    void browse(String u) {
        if (browser == null) {
            browser = new LinearLayout(this);
            browser.setOrientation(LinearLayout.VERTICAL);
            browser.setBackgroundColor(0xFF2B0F1C);
            browser.setClickable(true);
            int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
            browser.setPadding(0, id > 0 ? getResources().getDimensionPixelSize(id) : dp(24), 0, 0);
            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(key("Z", "Back to ZOS", new View.OnClickListener() { public void onClick(View v) { shut(); } }));
            title = new TextView(this);
            title.setSingleLine(true);
            title.setTextColor(0xFFFFF1DC);
            top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            top.addView(key("Reload", "Reload page", new View.OnClickListener() { public void onClick(View v) { web.reload(); } }));
            top.addView(key("Browser", "Open in your browser", new View.OnClickListener() { public void onClick(View v) {
                if (web.getUrl() != null) start(new Intent(Intent.ACTION_VIEW, Uri.parse(web.getUrl())));
            } }));
            browser.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
            web = view();
            web.getSettings().setBuiltInZoomControls(true);
            web.getSettings().setDisplayZoomControls(false);
            web.getSettings().setLoadWithOverviewMode(true);
            web.getSettings().setUseWideViewPort(true);
            CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
            web.setWebViewClient(new WebViewClient() {
                @Override public boolean shouldOverrideUrlLoading(WebView v, String u) {
                    Uri x = Uri.parse(u);
                    String s = x.getScheme() == null ? "" : x.getScheme().toLowerCase();
                    if ((s.equals("https") || s.equals("http")) && !"play.google.com".equals(x.getHost())) return false;
                    visit(u);
                    return true;
                }
                @Override public void onPageStarted(WebView v, String u, Bitmap i) { title.setText(Uri.parse(u).getHost()); }
            });
            web.setDownloadListener(new DownloadListener() {
                public void onDownloadStart(String u, String agent, String how, String type, long size) {
                    if (u.startsWith("http")) start(new Intent(Intent.ACTION_VIEW, Uri.parse(u)));
                }
            });
            browser.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            root.addView(browser, full());
        }
        browser.setVisibility(View.VISIBLE);
        web.onResume();
        bar(false);
        title.setText(Uri.parse(u).getHost());
        web.loadUrl(u);
        web.requestFocus();
    }

    void shut() {
        if (browser == null || browser.getVisibility() != View.VISIBLE) return;
        endVideo();
        browser.setVisibility(View.GONE);
        web.loadUrl("about:blank");
        web.clearHistory();
        web.onPause();
        js("zRefresh()");
    }

    void endVideo() {
        if (video == null) return;
        root.removeView(video);
        video = null;
        videoDone.onCustomViewHidden();
    }

    void js(String s) { os.evaluateJavascript("window.zRefresh&&" + s, null); }

    @Override protected void onResume() { super.onResume(); if (os != null) js("zRefresh()"); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); shut(); js("zHome()"); }

    @Override public void onBackPressed() {
        if (video != null) endVideo();
        else if (browser != null && browser.getVisibility() == View.VISIBLE) {
            if (web.canGoBack()) web.goBack(); else shut();
        } else js("zBack()");
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code != PICK || picker == null) return;
        Uri[] r = null;
        if (result == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                r = new Uri[data.getClipData().getItemCount()];
                for (int i = 0; i < r.length; i++) r[i] = data.getClipData().getItemAt(i).getUri();
            } else if (data.getData() != null) r = new Uri[] { data.getData() };
        }
        picker.onReceiveValue(r);
        picker = null;
    }

    void answer(boolean yes) {
        if (asking == null) return;
        if (yes) asking.grant(new String[] { PermissionRequest.RESOURCE_VIDEO_CAPTURE }); else asking.deny();
        asking = null;
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] got) {
        if (code == CAMERA) answer(got.length > 0 && got[0] == PackageManager.PERMISSION_GRANTED);
    }

    class Chrome extends WebChromeClient {
        /** Only ZOS's own Camera app may use the camera, never a website. */
        @Override public void onPermissionRequest(PermissionRequest r) {
            boolean video = java.util.Arrays.asList(r.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE);
            if (!video || !HOST.equals(r.getOrigin().getHost())) { r.deny(); return; }
            if (asking != null) asking.deny();
            asking = r;
            if (checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) answer(true);
            else requestPermissions(new String[] { android.Manifest.permission.CAMERA }, CAMERA);
        }
        @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (picker != null) picker.onReceiveValue(null);
            picker = cb;
            Intent i = p.createIntent();
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
            try { startActivityForResult(i, PICK); } catch (Exception e) { picker = null; return false; }
            return true;
        }
        @Override public void onShowCustomView(View v, CustomViewCallback cb) {
            if (video != null) { cb.onCustomViewHidden(); return; }
            video = v;
            videoDone = cb;
            v.setBackgroundColor(Color.BLACK);
            root.addView(v, full());
        }
        @Override public void onHideCustomView() { endVideo(); }
    }

    /** What ZOS can ask Android to do. Called off the main thread. */
    class Bridge {
        @JavascriptInterface public String apps() {
            JSONArray out = new JSONArray();
            PackageManager pm = getPackageManager();
            List<ResolveInfo> l = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
            java.util.Collections.sort(l, new ResolveInfo.DisplayNameComparator(pm));
            Set<String> seen = new HashSet<String>();
            seen.add(getPackageName());
            for (ResolveInfo r : l) {
                String p = r.activityInfo.packageName;
                if (!seen.add(p)) continue;
                try { out.put(new JSONObject().put("p", p).put("n", r.loadLabel(pm).toString())); } catch (Exception e) { /* skip it */ }
            }
            return out.toString();
        }
        @JavascriptInterface public void launch(final String p) {
            run(new Runnable() { public void run() {
                Intent i = getPackageManager().getLaunchIntentForPackage(p);
                if (i != null) start(i); else js("zRefresh()");
            } });
        }
        @JavascriptInterface public void info(final String p) {
            run(new Runnable() { public void run() { start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", p, null))); } });
        }
        @JavascriptInterface public void web(final String u) { run(new Runnable() { public void run() { visit(u); } }); }
        @JavascriptInterface public void settings() { run(new Runnable() { public void run() { start(new Intent(Settings.ACTION_SETTINGS)); } }); }
        @JavascriptInterface public void bar(final boolean light) { run(new Runnable() { public void run() { Home.this.bar(light); } }); }
        @JavascriptInterface public void torch(boolean on) {
            try {
                CameraManager m = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
                for (String id : m.getCameraIdList())
                    if (Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) { m.setTorchMode(id, on); return; }
            } catch (Exception e) { /* no flash, or the camera is busy */ }
        }
        void run(Runnable r) { runOnUiThread(r); }
    }
}
