package ir.hyperlink.tapsi.client;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private static final String API_GET_LICENSE =
            "https://testtok-production12.up.railway.app/api/tapsi/get-license/";
    private static final String TAPSI_HOME_URL = "https://app.tapsi.cab";

    private static final String PREFS_NAME = "tapsi_link_client_prefs";
    private static final String KEY_SAVED_LICENSES = "saved_licenses";

    private static final String COLOR_BG = "#0B1120";
    private static final String COLOR_SURFACE = "#131C2E";
    private static final String COLOR_CARD = "#1E293B";
    private static final String COLOR_BORDER = "#334155";
    private static final String COLOR_CYAN = "#38BDF8";
    private static final String COLOR_GREEN = "#10B981";
    private static final String COLOR_GOLD = "#F59E0B";
    private static final String COLOR_ERROR = "#F87171";
    private static final String COLOR_TEXT = "#F8FAFC";
    private static final String COLOR_MUTED = "#94A3B8";

    private static final String[] LEGACY_TARGET_DOMAINS = {
            ".tapsi.cab",
            ".tapsi.ir",
            ".tapsi.markets",
            ".tapsi.shop"
    };

    private static final Set<String> RESERVED_COOKIE_ATTRS = new HashSet<>(Arrays.asList(
            "path", "domain", "expires", "max-age", "secure", "httponly", "samesite"
    ));

    private static final String[] CITY_NAMES = {
            "تهران (میدان آزادی)",
            "تهران (ونک / ولیعصر)",
            "تهران (صادقیه / غرب)",
            "تهران (تهرانپارس / شرق)",
            "مشهد (مرکز شهر)",
            "اصفهان (دروازه شیراز)",
            "شیراز (میدان نمازی)",
            "کرج (فلکه اول گوهردشت)",
            "تبریز (آبرسان)"
    };
    private static final double[] CITY_LATS = {
            35.6997, 35.7575, 35.7219, 35.7366, 36.2972, 32.6164, 29.6272, 35.8400, 38.0658
    };
    private static final double[] CITY_LNGS = {
            51.3380, 51.4100, 51.3347, 51.5366, 59.6067, 51.6660, 52.5199, 50.9715, 46.3268
    };

    private SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private FrameLayout rootContainer;
    private ScrollView loginScreen;
    private EditText licenseInput;
    private Button authBtn;
    private TextView loginStatusView;
    private LinearLayout recentSection;
    private LinearLayout recentListContainer;

    private LinearLayout portalScreen;
    private WebView webView;
    private ProgressBar portalProgress;
    private TextView portalStatusBadge;

    private boolean isLoadingAuth = false;
    private boolean isPortalVisible = false;
    private String activeLicenseKey = "";
    private String activeCookies = "";
    private String activeLocalStorage = "{}";

    private int selectedCityIndex = 0;
    private double fallbackLat = CITY_LATS[0];
    private double fallbackLng = CITY_LNGS[0];

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.parseColor(COLOR_BG));
            getWindow().setNavigationBarColor(Color.parseColor(COLOR_BG));
        }

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(Color.parseColor(COLOR_BG));

        buildLoginScreen();
        buildPortalScreen();

        rootContainer.addView(loginScreen, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        rootContainer.addView(portalScreen, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        portalScreen.setVisibility(View.GONE);
        loginScreen.setVisibility(View.VISIBLE);

        setContentView(rootContainer);
        refreshRecentLicensesUI();
    }

    private void buildLoginScreen() {
        loginScreen = new ScrollView(this);
        loginScreen.setFillViewport(true);
        loginScreen.setBackgroundColor(Color.parseColor(COLOR_BG));

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(Gravity.CENTER);
        wrapper.setPadding(dp(22), dp(28), dp(22), dp(28));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor(COLOR_SURFACE));
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), Color.parseColor(COLOR_BORDER));
        card.setBackground(cardBg);
        card.setPadding(dp(22), dp(26), dp(22), dp(24));

        TextView iconBadge = new TextView(this);
        iconBadge.setText("🚕");
        iconBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        iconBadge.setGravity(Gravity.CENTER);
        GradientDrawable iconBg = new GradientDrawable();
        iconBg.setColor(Color.parseColor(COLOR_CARD));
        iconBg.setShape(GradientDrawable.OVAL);
        iconBg.setStroke(dp(1), Color.parseColor(COLOR_CYAN));
        iconBadge.setBackground(iconBg);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(68), dp(68));
        iconLp.bottomMargin = dp(14);
        card.addView(iconBadge, iconLp);

        TextView titleView = new TextView(this);
        titleView.setText("Tapsi Link");
        titleView.setTextColor(Color.parseColor(COLOR_TEXT));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleLp.bottomMargin = dp(6);
        card.addView(titleView, titleLp);

        TextView subView = new TextView(this);
        subView.setText("کلید لایسنس تپسی خود را وارد کنید تا بدون نیاز به ورود مجدد به حساب متصل شوید.");
        subView.setTextColor(Color.parseColor(COLOR_MUTED));
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subView.setGravity(Gravity.CENTER);
        subView.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.bottomMargin = dp(20);
        card.addView(subView, subLp);

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.parseColor(COLOR_BG));
        inputBg.setCornerRadius(dp(12));
        inputBg.setStroke(dp(1), Color.parseColor(COLOR_BORDER));
        inputRow.setBackground(inputBg);
        inputRow.setPadding(dp(12), dp(4), dp(8), dp(4));

        licenseInput = new EditText(this);
        licenseInput.setHint("TAPSI-XXXXXXXX-XXXXXXXX");
        licenseInput.setHintTextColor(Color.parseColor("#475569"));
        licenseInput.setTextColor(Color.parseColor(COLOR_TEXT));
        licenseInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        licenseInput.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        licenseInput.setSingleLine(true);
        licenseInput.setBackground(null);
        licenseInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        licenseInput.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        inputRow.addView(licenseInput, new LinearLayout.LayoutParams(0, dp(44), 1f));

        Button pasteBtn = createPillButton("📋 چسباندن", COLOR_CARD, COLOR_CYAN, COLOR_BORDER);
        pasteBtn.setOnClickListener(v -> pasteFromClipboard());
        inputRow.addView(pasteBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)));

        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        inLp.bottomMargin = dp(12);
        card.addView(inputRow, inLp);

        loginStatusView = new TextView(this);
        loginStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        loginStatusView.setGravity(Gravity.CENTER);
        loginStatusView.setVisibility(View.GONE);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.bottomMargin = dp(12);
        card.addView(loginStatusView, stLp);

        authBtn = createMainButton("🔓 ورود و اجرای لایسنس", COLOR_CYAN, "#0B1120", null);
        authBtn.setOnClickListener(v -> verifyAndLogin(licenseInput.getText().toString()));
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        card.addView(authBtn, btnLp);

        recentSection = new LinearLayout(this);
        recentSection.setOrientation(LinearLayout.VERTICAL);
        recentSection.setVisibility(View.GONE);
        LinearLayout.LayoutParams recSecLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        recSecLp.topMargin = dp(20);

        TextView recHeader = new TextView(this);
        recHeader.setText("🕒 لایسنس‌های اخیر (برای ورود سریع لمس کنید)");
        recHeader.setTextColor(Color.parseColor(COLOR_MUTED));
        recHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        recHeader.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams rhLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rhLp.bottomMargin = dp(8);
        recentSection.addView(recHeader, rhLp);

        recentListContainer = new LinearLayout(this);
        recentListContainer.setOrientation(LinearLayout.VERTICAL);
        recentSection.addView(recentListContainer);

        card.addView(recentSection, recSecLp);
        wrapper.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        loginScreen.addView(wrapper);
    }

    private void buildPortalScreen() {
        portalScreen = new LinearLayout(this);
        portalScreen.setOrientation(LinearLayout.VERTICAL);
        portalScreen.setBackgroundColor(Color.parseColor(COLOR_BG));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setBackgroundColor(Color.parseColor(COLOR_BG));
        topBar.setPadding(dp(10), dp(7), dp(10), dp(7));
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView brandTxt = new TextView(this);
        brandTxt.setText("🚕 Tapsi");
        brandTxt.setTextColor(Color.parseColor(COLOR_CYAN));
        brandTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        brandTxt.setTypeface(Typeface.DEFAULT_BOLD);
        topBar.addView(brandTxt);

        portalStatusBadge = new TextView(this);
        portalStatusBadge.setText(CITY_NAMES[selectedCityIndex]);
        portalStatusBadge.setTextColor(Color.parseColor(COLOR_GREEN));
        portalStatusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        portalStatusBadge.setSingleLine(true);
        portalStatusBadge.setEllipsize(TextUtils.TruncateAt.END);
        portalStatusBadge.setGravity(Gravity.CENTER_VERTICAL);
        portalStatusBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        portalStatusBadge.setOnClickListener(v -> showLocationPickerDialog());
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        badgeLp.setMarginStart(dp(6));
        badgeLp.setMarginEnd(dp(6));
        topBar.addView(portalStatusBadge, badgeLp);

        Button locBtn = createIconBtn("📍", COLOR_CARD, COLOR_CYAN, COLOR_BORDER);
        locBtn.setOnClickListener(v -> showLocationPickerDialog());
        topBar.addView(locBtn, new LinearLayout.LayoutParams(dp(34), dp(32)));

        Button homeBtn = createIconBtn("🏠", COLOR_CARD, COLOR_TEXT, COLOR_BORDER);
        homeBtn.setOnClickListener(v -> {
            if (webView != null) webView.loadUrl(TAPSI_HOME_URL);
        });
        LinearLayout.LayoutParams homeLp = new LinearLayout.LayoutParams(dp(34), dp(32));
        homeLp.setMarginStart(dp(5));
        topBar.addView(homeBtn, homeLp);

        Button syncBtn = createIconBtn("🔄", COLOR_CARD, COLOR_GOLD, COLOR_BORDER);
        syncBtn.setOnClickListener(v -> forceSyncCurrentAccount());
        LinearLayout.LayoutParams syncLp = new LinearLayout.LayoutParams(dp(34), dp(32));
        syncLp.setMarginStart(dp(5));
        topBar.addView(syncBtn, syncLp);

        Button logoutBtn = createIconBtn("🚪", "#3F1D2B", COLOR_ERROR, "#7F1D1D");
        logoutBtn.setOnClickListener(v -> confirmAndResetSession());
        LinearLayout.LayoutParams outLp = new LinearLayout.LayoutParams(dp(34), dp(32));
        outLp.setMarginStart(dp(5));
        topBar.addView(logoutBtn, outLp);

        portalScreen.addView(topBar);

        portalProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        portalProgress.setMax(100);
        portalProgress.setVisibility(View.GONE);
        portalScreen.addView(portalProgress, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(3)));

        webView = new WebView(this);
        setupWebView();
        portalScreen.addView(webView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(false);
        settings.setSupportMultipleWindows(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cm.setAcceptThirdPartyCookies(webView, true);
        }

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    portalProgress.setVisibility(View.VISIBLE);
                    portalProgress.setProgress(newProgress);
                } else {
                    portalProgress.setVisibility(View.GONE);
                }
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return false;
                String url = request.getUrl().toString();
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (url != null && url.startsWith("http")) {
                    view.evaluateJavascript(buildRuntimeInjectionScript(url), null);
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                CookieManager.getInstance().flush();
                if (url != null && url.startsWith("http")) {
                    view.evaluateJavascript(buildRuntimeInjectionScript(url), null);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame()) {
                    Toast.makeText(MainActivity.this, "⚠️ خطا در بارگذاری صفحه؛ دکمه 🔄 را بزنید", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void verifyAndLogin(String rawInput) {
        if (isLoadingAuth) return;

        final String rawKey = rawInput != null ? rawInput.trim().toUpperCase(Locale.US) : "";
        if (rawKey.isEmpty()) {
            showLoginStatus("⚠️ لطفاً کلید لایسنس را وارد کنید.", COLOR_GOLD);
            return;
        }
        if (!rawKey.startsWith("TAPSI-")) {
            showLoginStatus("⚠️ فرمت کلید لایسنس نامعتبر است (باید با TAPSI- شروع شود).", COLOR_GOLD);
            return;
        }

        isLoadingAuth = true;
        authBtn.setEnabled(false);
        authBtn.setText("⏳ در حال استعلام و دریافت نشست...");
        showLoginStatus("📡 در حال اتصال به سرور و تایید لایسنس...", COLOR_CYAN);

        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(API_GET_LICENSE + Uri.encode(rawKey));
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Accept", "application/json");

                int httpCode = conn.getResponseCode();
                String rawResp = readStreamSafe(
                        (httpCode >= 200 && httpCode < 400) ? conn.getInputStream() : conn.getErrorStream()
                );

                JSONObject body = tryParseJsonObject(rawResp);
                if (body == null) {
                    mainHandler.post(() -> {
                        isLoadingAuth = false;
                        authBtn.setEnabled(true);
                        authBtn.setText("🔓 ورود و اجرای لایسنس");
                        showLoginStatus("❌ پاسخ نامعتبر از سرور (HTTP " + httpCode + ").", COLOR_ERROR);
                    });
                    return;
                }

                boolean success = (httpCode == 200) && body.optBoolean("success", false);

                if (success) {
                    JSONObject dataObj = body.optJSONObject("data");
                    if (dataObj == null) dataObj = new JSONObject();

                    String cookiesStr = "";
                    Object rawCookies = dataObj.opt("cookies");
                    if (rawCookies instanceof String) {
                        cookiesStr = (String) rawCookies;
                    } else if (rawCookies instanceof JSONArray || rawCookies instanceof JSONObject) {
                        cookiesStr = rawCookies.toString();
                    }

                    String lsStr = "{}";
                    Object rawLs = dataObj.opt("local_storage");
                    if (rawLs instanceof String && !((String) rawLs).trim().isEmpty()) {
                        lsStr = (String) rawLs;
                    } else if (rawLs instanceof JSONObject) {
                        lsStr = rawLs.toString();
                    }

                    final String finalCookies = cookiesStr;
                    final String finalLs = lsStr;

                    mainHandler.post(() -> {
                        isLoadingAuth = false;
                        authBtn.setEnabled(true);
                        authBtn.setText("🔓 ورود و اجرای لایسنس");

                        activeLicenseKey = rawKey;
                        activeCookies = finalCookies;
                        activeLocalStorage = finalLs;

                        saveLicenseToHistory(rawKey);
                        refreshRecentLicensesUI();
                        showLoginStatus("✅ دسترسی تایید شد؛ در حال باز کردن پورتال تپسی...", COLOR_GREEN);

                        startPortalSession();
                    });
                } else {
                    String errMsg = body.optString("detail",
                            body.optString("message", "لایسنس نامعتبر است یا یافت نشد (HTTP " + httpCode + ")."));
                    mainHandler.post(() -> {
                        isLoadingAuth = false;
                        authBtn.setEnabled(true);
                        authBtn.setText("🔓 ورود و اجرای لایسنس");
                        showLoginStatus("❌ " + errMsg, COLOR_ERROR);
                    });
                }
            } catch (Exception e) {
                mainHandler.post(() -> {
                    isLoadingAuth = false;
                    authBtn.setEnabled(true);
                    authBtn.setText("🔓 ورود و اجرای لایسنس");
                    showLoginStatus("❌ خطا در ارتباط با سرور. اتصال اینترنت را بررسی کنید.", COLOR_ERROR);
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void startPortalSession() {
        deepCleanAllWebData(() -> {
            injectCookiesSmart(activeCookies);
            portalStatusBadge.setText(CITY_NAMES[selectedCityIndex]);
            loginScreen.setVisibility(View.GONE);
            portalScreen.setVisibility(View.VISIBLE);
            isPortalVisible = true;
            webView.loadUrl(TAPSI_HOME_URL);
        });
    }

    private void forceSyncCurrentAccount() {
        Toast.makeText(this, "🔄 در حال پاک‌سازی کش و همگام‌سازی مجدد اکانت...", Toast.LENGTH_SHORT).show();
        deepCleanAllWebData(() -> {
            injectCookiesSmart(activeCookies);
            webView.loadUrl(TAPSI_HOME_URL);
        });
    }

    private void deepCleanAllWebData(final Runnable onDone) {
        Runnable cookieCleanup = () -> {
            try {
                if (webView != null) {
                    webView.clearCache(true);
                    webView.clearFormData();
                    webView.clearHistory();
                }
                WebStorage.getInstance().deleteAllData();
                CookieManager cm = CookieManager.getInstance();
                cm.removeAllCookies(value -> {
                    cm.flush();
                    if (onDone != null) mainHandler.post(onDone);
                });
            } catch (Exception e) {
                if (onDone != null) mainHandler.post(onDone);
            }
        };

        try {
            if (webView != null) {
                webView.evaluateJavascript(
                        "(function(){"
                                + "try{window.localStorage.clear();}catch(e){}"
                                + "try{window.sessionStorage.clear();}catch(e){}"
                                + "try{if(window.indexedDB&&window.indexedDB.databases){window.indexedDB.databases().then(function(dbs){dbs.forEach(function(db){if(db&&db.name)window.indexedDB.deleteDatabase(db.name);});});}}catch(e){}"
                                + "try{if('caches' in window){caches.keys().then(function(n){for(var i=0;i<n.length;i++)caches.delete(n[i]);});}}catch(e){}"
                                + "return 'ok';"
                                + "})();",
                        val -> cookieCleanup.run()
                );
            } else {
                cookieCleanup.run();
            }
        } catch (Exception e) {
            cookieCleanup.run();
        }
    }

    private boolean isCerberusMarketJwt(String value) {
        if (value == null || value.isEmpty()) return false;
        if (value.contains("cerberus.membership") || value.contains("TapsiMarket")) return true;
        String[] segments = value.split("\\.");
        if (segments.length >= 2 && value.length() > 40) {
            try {
                byte[] decoded = android.util.Base64.decode(
                        segments[1], android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING
                );
                String payload = new String(decoded, StandardCharsets.UTF_8);
                return payload.contains("cerberus") || payload.contains("TapsiMarket") || payload.contains("tapsi.markets");
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    private String sanitizeLocalStorageForCab(String localStorageRaw) {
        if (localStorageRaw == null || localStorageRaw.trim().isEmpty()) return "{}";
        try {
            JSONObject ls = new JSONObject(localStorageRaw);
            JSONObject cleaned = new JSONObject();
            JSONArray names = ls.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String k = names.optString(i);
                    String v = ls.optString(k, "");
                    if (isCerberusMarketJwt(v)
                            || v.contains("cerberus.membership")
                            || v.contains("TapsiMarket")
                            || v.contains("tapsi.markets")
                            || k.toLowerCase(Locale.US).contains("cerberus")) {
                        continue;
                    }
                    cleaned.put(k, ls.get(k));
                }
            }
            return cleaned.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    /**
     * تزریق هوشمند کوکی‌ها:
     * 1) فرمت جدید آرایه JSON با دامنه دقیق (سازگار با لایسنس‌های v2.2)
     * 2) فرمت استاندارد رشته‌ای k=v; ... و آبجکت JSON (سازگار با v2.0/v2.1/v2.3 و لایسنس‌های قدیمی)
     */
    private void injectCookiesSmart(String rawCookies) {
        if (rawCookies == null) return;
        String trimmed = rawCookies.trim();
        if (trimmed.isEmpty() || "empty".equalsIgnoreCase(trimmed)) return;

        CookieManager cm = CookieManager.getInstance();

        if (trimmed.startsWith("[")) {
            try {
                JSONArray arr = new JSONArray(trimmed);
                Set<String> seenCabNames = new HashSet<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.optJSONObject(i);
                    if (obj == null) continue;
                    String name = obj.optString("name", "").trim();
                    String value = obj.optString("value", "").trim();
                    String domain = obj.optString("domain", ".tapsi.cab").trim().toLowerCase(Locale.US);
                    if (name.isEmpty() || RESERVED_COOKIE_ATTRS.contains(name.toLowerCase(Locale.US))) continue;
                    if (!domain.startsWith(".")) domain = "." + domain;

                    // روی دامنه اصلی تپسی، از توکن‌های مارکت/سربروس و بازنویسی کوکی اول جلوگیری کن
                    if (".tapsi.cab".equals(domain)) {
                        if (isCerberusMarketJwt(value)) continue;
                        if (seenCabNames.contains(name)) continue;
                        seenCabNames.add(name);
                    }

                    String baseUrl = "https://" + domain.substring(1);
                    String header = name + "=" + value + "; Domain=" + domain + "; Path=/; Secure";
                    cm.setCookie(baseUrl, header);
                }
                cm.flush();
                return;
            } catch (Exception ignored) {
            }
        }

        String flatCookies = trimmed;
        if (trimmed.startsWith("{")) {
            try {
                JSONObject obj = new JSONObject(trimmed);
                StringBuilder csb = new StringBuilder();
                Iterator<String> keys = obj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    if (csb.length() > 0) csb.append("; ");
                    csb.append(k).append("=").append(obj.optString(k, ""));
                }
                flatCookies = csb.toString();
            } catch (Exception ignored) {
            }
        }

        String[] parts = flatCookies.split(";");
        for (String domain : LEGACY_TARGET_DOMAINS) {
            String host = domain.startsWith(".") ? domain.substring(1) : domain;
            String baseUrl = "https://" + host;
            boolean isCabDomain = ".tapsi.cab".equals(domain);
            Set<String> seenCabNames = new HashSet<>();

            for (String part : parts) {
                String p = part.trim();
                if (p.isEmpty()) continue;
                int eqIdx = p.indexOf('=');
                if (eqIdx <= 0) continue;

                String name = p.substring(0, eqIdx).trim();
                String value = p.substring(eqIdx + 1).trim();
                if (RESERVED_COOKIE_ATTRS.contains(name.toLowerCase(Locale.US))) continue;

                if (isCabDomain) {
                    if (isCerberusMarketJwt(value)) continue;
                    if (seenCabNames.contains(name)) continue;
                    seenCabNames.add(name);
                }

                String cookieHeader = name + "=" + value + "; Domain=" + domain + "; Path=/; Secure";
                cm.setCookie(baseUrl, cookieHeader);
            }
        }
        cm.flush();
    }

    /**
     * تزریق زمان اجرا:
     * 1) بازیابی امن localStorage پاک‌سازی‌شده (بدون توکن‌های Cerberus/TapsiMarket) روی app.tapsi.cab
     * 2) پاک‌سازی اولیه localStorage روی tapsi.markets تا SSO بدون تداخل اجرا شود
     * 3) تزریق Fallback موقعیت مکانی (GPS)
     */
    private String buildRuntimeInjectionScript(String url) {
        String safeLic = JSONObject.quote(activeLicenseKey != null ? activeLicenseKey : "");
        String safeCabLs = JSONObject.quote(sanitizeLocalStorageForCab(activeLocalStorage));
        return "(function(){"
                + "try{"
                + "var host=window.location.hostname||'';"
                + "var lic=" + safeLic + ";"
                + "if(host==='app.tapsi.cab'){"
                + "var ck='__tapsi_cab_ls_init_'+lic;"
                + "if(window.sessionStorage.getItem(ck)!=='1'){"
                + "window.sessionStorage.setItem(ck,'1');"
                + "var lsObj=JSON.parse(" + safeCabLs + ");"
                + "if(lsObj&&typeof lsObj==='object'){"
                + "for(var k in lsObj){if(Object.prototype.hasOwnProperty.call(lsObj,k)){"
                + "if(!window.localStorage.getItem(k)){window.localStorage.setItem(k,typeof lsObj[k]==='string'?lsObj[k]:JSON.stringify(lsObj[k]));}"
                + "}}"
                + "}"
                + "}"
                + "}"
                + "if(host.indexOf('tapsi.markets')!==-1||host.indexOf('tapsi.shop')!==-1){"
                + "var mk='__tapsi_market_init_'+lic;"
                + "if(window.sessionStorage.getItem(mk)!=='1'){"
                + "window.localStorage.clear();"
                + "window.sessionStorage.setItem(mk,'1');"
                + "}"
                + "}"
                + "}catch(e){}"
                + "try{"
                + "window.__tapsiFallbackLat=" + fallbackLat + ";"
                + "window.__tapsiFallbackLng=" + fallbackLng + ";"
                + "if(navigator.geolocation&&!navigator.geolocation.__tapsiPatched){"
                + "var orig=navigator.geolocation.getCurrentPosition.bind(navigator.geolocation);"
                + "navigator.geolocation.__tapsiPatched=true;"
                + "navigator.geolocation.getCurrentPosition=function(success,error,options){"
                + "var resolved=false;"
                + "var timer=setTimeout(function(){"
                + "if(!resolved&&success){resolved=true;success({coords:{latitude:window.__tapsiFallbackLat,longitude:window.__tapsiFallbackLng,accuracy:15,altitude:null,altitudeAccuracy:null,heading:null,speed:null},timestamp:Date.now()});}"
                + "},2500);"
                + "orig(function(pos){if(!resolved){resolved=true;clearTimeout(timer);if(success)success(pos);}},"
                + "function(err){if(!resolved){resolved=true;clearTimeout(timer);if(success){success({coords:{latitude:window.__tapsiFallbackLat,longitude:window.__tapsiFallbackLng,accuracy:15,altitude:null,altitudeAccuracy:null,heading:null,speed:null},timestamp:Date.now()});}else if(error){error(err);}}},"
                + "{enableHighAccuracy:true,timeout:2200,maximumAge:0});"
                + "};"
                + "}"
                + "}catch(e){}"
                + "})();";
    }

    private void showLocationPickerDialog() {
        new AlertDialog.Builder(this)
                .setTitle("📍 انتخاب شهر پیش‌فرض نقشه")
                .setSingleChoiceItems(CITY_NAMES, selectedCityIndex, (dialog, which) -> {
                    selectedCityIndex = which;
                    fallbackLat = CITY_LATS[which];
                    fallbackLng = CITY_LNGS[which];
                    portalStatusBadge.setText(CITY_NAMES[which]);
                    if (webView != null) {
                        webView.evaluateJavascript(
                                "window.__tapsiFallbackLat=" + fallbackLat + ";window.__tapsiFallbackLng=" + fallbackLng + ";",
                                null
                        );
                    }
                    Toast.makeText(this, "موقعیت روی «" + CITY_NAMES[which] + "» تنظیم شد", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .setNegativeButton("بستن", null)
                .show();
    }

    private void confirmAndResetSession() {
        new AlertDialog.Builder(this)
                .setTitle("🚪 خروج و پاک‌سازی نشست")
                .setMessage("تمامی کوکی‌ها و اطلاعات حساب فعلی تپسی و سوپرمارکت پاک شده و به صفحه ورود لایسنس بازمی‌گردید. ادامه می‌دهید؟")
                .setPositiveButton("بله، خروج", (d, w) -> {
                    deepCleanAllWebData(() -> {
                        isPortalVisible = false;
                        activeLicenseKey = "";
                        activeCookies = "";
                        activeLocalStorage = "{}";
                        portalScreen.setVisibility(View.GONE);
                        loginScreen.setVisibility(View.VISIBLE);
                        loginStatusView.setVisibility(View.GONE);
                        webView.loadUrl("about:blank");
                        Toast.makeText(this, "✅ نشست با موفقیت پاک‌سازی شد", Toast.LENGTH_SHORT).show();
                    });
                })
                .setNegativeButton("انصراف", null)
                .show();
    }

    private void saveLicenseToHistory(String key) {
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_SAVED_LICENSES, "[]"));
            JSONArray updated = new JSONArray();
            updated.put(key);
            for (int i = 0; i < arr.length() && updated.length() < 10; i++) {
                String existing = arr.optString(i, "");
                if (!existing.isEmpty() && !existing.equalsIgnoreCase(key)) {
                    updated.put(existing);
                }
            }
            prefs.edit().putString(KEY_SAVED_LICENSES, updated.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private void removeLicenseFromHistory(String key) {
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_SAVED_LICENSES, "[]"));
            JSONArray updated = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                String existing = arr.optString(i, "");
                if (!existing.isEmpty() && !existing.equalsIgnoreCase(key)) {
                    updated.put(existing);
                }
            }
            prefs.edit().putString(KEY_SAVED_LICENSES, updated.toString()).apply();
            refreshRecentLicensesUI();
        } catch (Exception ignored) {
        }
    }

    private void refreshRecentLicensesUI() {
        recentListContainer.removeAllViews();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_SAVED_LICENSES, "[]"));
            if (arr.length() == 0) {
                recentSection.setVisibility(View.GONE);
                return;
            }
            recentSection.setVisibility(View.VISIBLE);
            for (int i = 0; i < arr.length(); i++) {
                final String key = arr.optString(i, "");
                if (key.isEmpty()) continue;

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                GradientDrawable rBg = new GradientDrawable();
                rBg.setColor(Color.parseColor(COLOR_BG));
                rBg.setCornerRadius(dp(10));
                rBg.setStroke(dp(1), Color.parseColor(COLOR_BORDER));
                row.setBackground(rBg);
                row.setPadding(dp(12), dp(8), dp(8), dp(8));

                TextView keyTxt = new TextView(this);
                keyTxt.setText("🔑 " + key);
                keyTxt.setTextColor(Color.parseColor(COLOR_TEXT));
                keyTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                keyTxt.setTypeface(Typeface.MONOSPACE);
                keyTxt.setSingleLine(true);
                keyTxt.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(keyTxt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                TextView delBtn = new TextView(this);
                delBtn.setText("✕");
                delBtn.setTextColor(Color.parseColor(COLOR_MUTED));
                delBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                delBtn.setPadding(dp(10), dp(2), dp(6), dp(2));
                delBtn.setOnClickListener(v -> removeLicenseFromHistory(key));
                row.addView(delBtn);

                row.setOnClickListener(v -> {
                    licenseInput.setText(key);
                    verifyAndLogin(key);
                });

                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                rLp.bottomMargin = dp(6);
                recentListContainer.addView(row, rLp);
            }
        } catch (Exception e) {
            recentSection.setVisibility(View.GONE);
        }
    }

    private void pasteFromClipboard() {
        try {
            ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cb != null && cb.hasPrimaryClip() && cb.getPrimaryClip() != null && cb.getPrimaryClip().getItemCount() > 0) {
                CharSequence txt = cb.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (txt != null) {
                    licenseInput.setText(txt.toString().trim());
                    licenseInput.setSelection(licenseInput.getText().length());
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void showLoginStatus(String msg, String colorHex) {
        loginStatusView.setText(msg);
        loginStatusView.setTextColor(Color.parseColor(colorHex));
        loginStatusView.setVisibility(View.VISIBLE);
    }

    private String readStreamSafe(InputStream is) {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
        } catch (Exception ignored) {
        }
        return sb.toString();
    }

    private JSONObject tryParseJsonObject(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return new JSONObject(raw.trim());
        } catch (Exception ignored) {
            return null;
        }
    }

    private Button createMainButton(String text, String bgHex, String textHex, String strokeHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.parseColor(textHex));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(12));
        if (strokeHex != null) bg.setStroke(dp(1), Color.parseColor(strokeHex));
        btn.setBackground(bg);
        return btn;
    }

    private Button createPillButton(String text, String bgHex, String textHex, String strokeHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.parseColor(textHex));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(dp(10), 0, dp(10), 0);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(8));
        if (strokeHex != null) bg.setStroke(dp(1), Color.parseColor(strokeHex));
        btn.setBackground(bg);
        return btn;
    }

    private Button createIconBtn(String text, String bgHex, String textHex, String strokeHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.parseColor(textHex));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btn.setPadding(0, 0, 0, 0);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(9));
        if (strokeHex != null) bg.setStroke(dp(1), Color.parseColor(strokeHex));
        btn.setBackground(bg);
        return btn;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        ));
    }

    @Override
    public void onBackPressed() {
        if (isPortalVisible && webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
