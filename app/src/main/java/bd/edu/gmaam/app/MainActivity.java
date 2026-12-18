package bd.edu.gmaam.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String HOME = "https://www.gmadedu.com";
    private static final String PHONE = "tel:01819076263";
    private static final String MAP = "https://maps.google.com/?cid=12004880743075015896";
    private static final String UPDATE_API =
        "https://api.github.com/repos/satysinan-beep/private-repository/releases/latest";
    private static final int GREEN = 0xFF0F6B45;
    private static final int REQ_FILE = 1;
    private static final int REQ_CAM = 2;

    private WebView web;
    private ProgressBar bar;
    private SwipeRefreshLayout swipe;
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingPerm;
    private boolean backOnce = false;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private boolean online() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            NetworkInfo n = cm.getActiveNetworkInfo();
            return n != null && n.isConnected();
        } catch (Exception e) { return true; }
    }

    private TextView item(String emoji, String label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(emoji + "\n" + label);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(11);
        t.setTextColor(0xFF14261C);
        t.setPadding(0, dp(8), 0, dp(8));
        t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        t.setOnClickListener(l);
        return t;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF4F7F5);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(ColorStateList.valueOf(GREEN));
        root.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(4)));

        web = new WebView(this);
        web.setBackgroundColor(0xFFF4F7F5);
        swipe = new SwipeRefreshLayout(this);
        swipe.setColorSchemeColors(GREEN);
        swipe.addView(web);
        swipe.setOnChildScrollUpCallback((parent, child) -> web.getScrollY() > 0);
        swipe.setOnRefreshListener(() -> web.reload());
        root.addView(swipe, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        View line = new View(this);
        line.setBackgroundColor(0xFFDBE5DF);
        root.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.HORIZONTAL);
        menu.setBackgroundColor(0xFFFFFFFF);
        menu.addView(item("🏠", "হোম", v -> web.loadUrl(HOME)));
        menu.addView(item("🔄", "রিফ্রেশ", v -> web.reload()));
        menu.addView(item("📤", "শেয়ার", v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            String u = web.getUrl() == null ? HOME : web.getUrl();
            i.putExtra(Intent.EXTRA_TEXT, u);
            startActivity(Intent.createChooser(i, "শেয়ার করুন"));
        }));
        menu.addView(item("📞", "কল", v ->
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse(PHONE)))));
        menu.addView(item("📍", "ম্যাপ", v ->
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(MAP)))));
        root.addView(menu, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(online() ? WebSettings.LOAD_DEFAULT : WebSettings.LOAD_CACHE_ELSE_NETWORK);

        web.setDownloadListener((url, ua, cd, mime, len) ->
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))));

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                bar.setProgress(p);
                bar.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
                if (p >= 100) swipe.setRefreshing(false);
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                String t = "*/*";
                String[] types = p.getAcceptTypes();
                if (types != null && types.length > 0 && types[0] != null
                        && types[0].contains("/") && !types[0].contains(",")) {
                    t = types[0];
                }
                i.setType(t);
                if (p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                try {
                    startActivityForResult(Intent.createChooser(i, "ফাইল বাছুন"), REQ_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }

            @Override
            public void onPermissionRequest(final PermissionRequest r) {
                runOnUiThread(() -> {
                    if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        r.grant(r.getResources());
                    } else {
                        pendingPerm = r;
                        requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
                    }
                });
            }
        });

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                String host = u.getHost() == null ? "" : u.getHost();
                String scheme = u.getScheme() == null ? "" : u.getScheme();
                boolean own = host.endsWith("gmadedu.com") || host.endsWith("gmaam.edu.bd");
                if (own && scheme.startsWith("http")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) {}
                return true;
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                swipe.setRefreshing(false);
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                swipe.setRefreshing(false);
                if (r.isForMainFrame()) v.loadUrl("file:///android_asset/offline.html");
            }
        });

        if (b != null) web.restoreState(b); else web.loadUrl(HOME);

        if (b == null) checkForUpdate();
    }

    private void checkForUpdate() {
        new Thread(() -> {
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                int current = pi.versionCode;

                HttpURLConnection c = (HttpURLConnection) new URL(UPDATE_API).openConnection();
                c.setRequestProperty("User-Agent", "gmaam-app");
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                if (c.getResponseCode() != 200) return;
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONObject o = new JSONObject(sb.toString());
                String tag = o.optString("tag_name", "v0").replaceAll("[^0-9]", "");
                int latest = tag.isEmpty() ? 0 : Integer.parseInt(tag);
                JSONArray assets = o.optJSONArray("assets");
                if (latest <= current || assets == null || assets.length() == 0) return;
                final String url = assets.getJSONObject(0).getString("browser_download_url");

                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    new AlertDialog.Builder(this)
                        .setTitle("নতুন আপডেট আছে")
                        .setMessage("অ্যাপের নতুন সংস্করণ পাওয়া গেছে। এখনই আপডেট করতে চান?")
                        .setPositiveButton("আপডেট করুন", (d, w) ->
                            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))))
                        .setNegativeButton("পরে", null)
                        .show();
                });
            } catch (Exception ignored) { }
        }).start();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_FILE && fileCallback != null) {
            Uri[] r = null;
            if (res == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    r = new Uri[n];
                    for (int k = 0; k < n; k++) r[k] = data.getClipData().getItemAt(k).getUri();
                } else if (data.getData() != null) {
                    r = new Uri[]{data.getData()};
                }
            }
            fileCallback.onReceiveValue(r);
            fileCallback = null;
        } else {
            super.onActivityResult(req, res, data);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(req, perms, grants);
        if (req == REQ_CAM && pendingPerm != null) {
            if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
                pendingPerm.grant(pendingPerm.getResources());
            } else {
                pendingPerm.deny();
            }
            pendingPerm = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle o) {
        super.onSaveInstanceState(o);
        web.saveState(o);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
        } else if (backOnce) {
            super.onBackPressed();
        } else {
            backOnce = true;
            Toast.makeText(this, "বের হতে আবার চাপুন", Toast.LENGTH_SHORT).show();
            new Handler().postDelayed(() -> backOnce = false, 2000);
        }
    }
}
