package ir.hyperlink.tapsi.studio;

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
import android.os.Message;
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
import org.json.JSONTokener;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {

    private static final String TAPSI_START_URL = "https://app.tapsi.cab";
    private static final String API_BASE = "https://testtok-production12.up.railway.app";
    private static final String API_URL = API_BASE + "/api/tapsi/create-license";
    private static final String PARTNER_STATUS_URL = API_BASE + "/api/tapsi/partner-status/";

    private static final String PREFS_NAME = "tapsi_studio_prefs";
    private static final String KEY_PARTNER_CODE = "partner_code";
    private static final String KEY_AUTO_COPY = "auto_copy";
    private static final String KEY_FAST_MODE = "fast_mode";
    private static final String KEY_HISTORY = "license_history";

    private static final String COLOR_BG_BAR = "#0B1120";
    private static final String COLOR_BG_SUB = "#111827";
    private static final String COLOR_BG_CARD = "#1E293B";
    private static final String COLOR_BORDER = "#334155";
    private static final String COLOR_ACCENT = "#38BDF8";
    private static final String COLOR_SUCCESS = "#10B981";
    private static final String COLOR_WARNING = "#F59E0B";
    private static final String COLOR_ERROR = "#F87171";
    private static final String COLOR_TEXT_MAIN = "#F8FAFC";
    private static final String COLOR_TEXT_MUTED = "#94A3B8";

    private SharedPreferences prefs;
    private WebView webView;
    private ProgressBar progressBar;

    private TextView statusBadge;
    private TextView quotaBadge;
    private Button partnerBtn;
    private Button autoCopyBtn;
    private Button fastModeBtn;

    private LinearLayout resultCard;
    private TextView resultTitleView;
    private TextView resultSubView;
    private TextView licenseValueView;
    private Button copyLicenseBtn;
    private Button extractBtn;
    private Button cleanBtn;

    private String partnerCode = "";
    private boolean autoCopyEnabled = true;
    private boolean fastModeEnabled = false;
    private boolean isBusy = false;
    private String lastLicenseKey = null;

    // ذخیره فقط Originهای یکتا (نه کل URLهای تکراری) برای جلوگیری از کندی و هنگ
    private final Set<String> observedCabOrigins = Collections.synchronizedSet(new LinkedHashSet<>());
    private final Set<String> observedIrOrigins = Collections.synchronizedSet(new LinkedHashSet<>());

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.parseColor(COLOR_BG_BAR));
            getWindow().setNavigationBarColor(Color.parseColor(COLOR_BG_BAR));
        }

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        partnerCode = prefs.getString(KEY_PARTNER_CODE, "").trim().toUpperCase();
        autoCopyEnabled = prefs.getBoolean(KEY_AUTO_COPY, true);
        fastModeEnabled = prefs.getBoolean(KEY_FAST_MODE, false);

        seedDefaultOrigins();

        LinearLayout rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(Color.parseColor(COLOR_BG_BAR));

        // 1. نوار هدر بالا
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setBackgroundColor(Color.parseColor(COLOR_BG_BAR));
        topBar.setPadding(dp(12), dp(8), dp(12), dp(6));
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView brandTitle = new TextView(this);
        brandTitle.setText("⚡ Tapsi Studio");
        brandTitle.setTextColor(Color.parseColor(COLOR_ACCENT));
        brandTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        brandTitle.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(brandTitle, brandLp);

        Button backBtn = createHeaderButton("◀");
        backBtn.setOnClickListener(v -> {
            if (webView != null && webView.canGoBack()) {
                webView.goBack();
            }
        });
        topBar.addView(backBtn, new LinearLayout.LayoutParams(dp(34), dp(30)));

        Button reloadBtn = createHeaderButton("🔄");
        reloadBtn.setOnClickListener(v -> {
            if (webView != null) {
                webView.reload();
            }
        });
        LinearLayout.LayoutParams reloadLp = new LinearLayout.LayoutParams(dp(34), dp(30));
        reloadLp.setMarginStart(dp(6));
        topBar.addView(reloadBtn, reloadLp);

        Button homeBtn = createHeaderButton("🏠");
        homeBtn.setOnClickListener(v -> {
            if (webView != null) {
                webView.loadUrl(TAPSI_START_URL);
            }
        });
        LinearLayout.LayoutParams homeLp = new LinearLayout.LayoutParams(dp(34), dp(30));
        homeLp.setMarginStart(dp(6));
        topBar.addView(homeBtn, homeLp);

        Button historyBtn = createHeaderButton("📜");
        historyBtn.setOnClickListener(v -> showHistoryDialog());
        LinearLayout.LayoutParams histLp = new LinearLayout.LayoutParams(dp(34), dp(30));
        histLp.setMarginStart(dp(6));
        topBar.addView(historyBtn, histLp);

        rootLayout.addView(topBar);

        // 2. نوار وضعیت و سهمیه همکار
        LinearLayout statusBar = new LinearLayout(this);
        statusBar.setOrientation(LinearLayout.HORIZONTAL);
        statusBar.setBackgroundColor(Color.parseColor(COLOR_BG_SUB));
        statusBar.setPadding(dp(12), dp(6), dp(12), dp(6));
        statusBar.setGravity(Gravity.CENTER_VERTICAL);

        quotaBadge = new TextView(this);
        quotaBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        quotaBadge.setTypeface(Typeface.DEFAULT_BOLD);
        quotaBadge.setSingleLine(true);
        quotaBadge.setEllipsize(TextUtils.TruncateAt.END);
        quotaBadge.setOnClickListener(v -> {
            if (!partnerCode.isEmpty()) {
                fetchPartnerStatus(partnerCode, true);
            } else {
                showPartnerCodeDialog();
            }
        });
        LinearLayout.LayoutParams quotaLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        statusBar.addView(quotaBadge, quotaLp);

        partnerBtn = createSmallPillButton(
                partnerCode.isEmpty() ? "🔑 ثبت کد اشتراک" : "🔑 " + partnerCode,
                partnerCode.isEmpty() ? "#78350F" : COLOR_BG_CARD,
                partnerCode.isEmpty() ? "#FCD34D" : COLOR_ACCENT,
                COLOR_BORDER
        );
        partnerBtn.setOnClickListener(v -> showPartnerCodeDialog());
        LinearLayout.LayoutParams pBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pBtnLp.setMarginStart(dp(6));
        statusBar.addView(partnerBtn, pBtnLp);

        autoCopyBtn = createSmallPillButton(
                autoCopyEnabled ? "📋 کپی خودکار: روشن" : "📋 کپی: خاموش",
                autoCopyEnabled ? "#064E3B" : COLOR_BG_CARD,
                autoCopyEnabled ? "#34D399" : COLOR_TEXT_MUTED,
                null
        );
        autoCopyBtn.setOnClickListener(v -> {
            autoCopyEnabled = !autoCopyEnabled;
            prefs.edit().putBoolean(KEY_AUTO_COPY, autoCopyEnabled).apply();
            autoCopyBtn.setText(autoCopyEnabled ? "📋 کپی خودکار: روشن" : "📋 کپی: خاموش");
            stylePillButton(
                    autoCopyBtn,
                    autoCopyEnabled ? "#064E3B" : COLOR_BG_CARD,
                    autoCopyEnabled ? "#34D399" : COLOR_TEXT_MUTED,
                    null
            );
        });
        LinearLayout.LayoutParams acLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        acLp.setMarginStart(dp(6));
        statusBar.addView(autoCopyBtn, acLp);

        fastModeBtn = createSmallPillButton(
                fastModeEnabled ? "⚡ سبک: روشن" : "⚡ سبک: خاموش",
                fastModeEnabled ? "#1E3A8A" : COLOR_BG_CARD,
                fastModeEnabled ? "#93C5FD" : COLOR_TEXT_MUTED,
                null
        );
        fastModeBtn.setOnClickListener(v -> {
            fastModeEnabled = !fastModeEnabled;
            prefs.edit().putBoolean(KEY_FAST_MODE, fastModeEnabled).apply();
            fastModeBtn.setText(fastModeEnabled ? "⚡ سبک: روشن" : "⚡ سبک: خاموش");
            stylePillButton(
                    fastModeBtn,
                    fastModeEnabled ? "#1E3A8A" : COLOR_BG_CARD,
                    fastModeEnabled ? "#93C5FD" : COLOR_TEXT_MUTED,
                    null
            );
            if (webView != null) {
                webView.getSettings().setLoadsImagesAutomatically(!fastModeEnabled);
                webView.getSettings().setBlockNetworkImage(fastModeEnabled);
                webView.reload();
            }
        });
        LinearLayout.LayoutParams fmLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        fmLp.setMarginStart(dp(6));
        statusBar.addView(fastModeBtn, fmLp);

        rootLayout.addView(statusBar);

        // 3. نوار وضعیت راهنما
        LinearLayout guideBar = new LinearLayout(this);
        guideBar.setBackgroundColor(Color.parseColor("#0F172A"));
        guideBar.setPadding(dp(12), dp(4), dp(12), dp(4));
        statusBadge = new TextView(this);
        statusBadge.setText("ابتدا وارد حساب تپسی و سپس سوپرمارکت شوید");
        statusBadge.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        statusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        guideBar.addView(statusBadge);
        rootLayout.addView(guideBar);

        // 4. نوار پیشرفت لود صفحه
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        rootLayout.addView(progressBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)));

        // 5. WebView
        FrameLayout webContainer = new FrameLayout(this);
        webView = new WebView(this);
        setupWebView();
        webContainer.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));
        rootLayout.addView(webContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        // 6. کارت نمایش نتیجه لایسنس
        resultCard = new LinearLayout(this);
        resultCard.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor(COLOR_BG_CARD));
        cardBg.setCornerRadius(dp(14));
        cardBg.setStroke(dp(1), Color.parseColor(COLOR_BORDER));
        resultCard.setBackground(cardBg);
        resultCard.setPadding(dp(14), dp(10), dp(14), dp(10));
        resultCard.setVisibility(View.GONE);

        LinearLayout resultHeaderRow = new LinearLayout(this);
        resultHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        resultHeaderRow.setGravity(Gravity.CENTER_VERTICAL);

        resultTitleView = new TextView(this);
        resultTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        resultTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        resultHeaderRow.addView(resultTitleView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeCardBtn = new TextView(this);
        closeCardBtn.setText("✕");
        closeCardBtn.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        closeCardBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        closeCardBtn.setPadding(dp(8), dp(2), dp(4), dp(2));
        closeCardBtn.setOnClickListener(v -> resultCard.setVisibility(View.GONE));
        resultHeaderRow.addView(closeCardBtn);
        resultCard.addView(resultHeaderRow);

        resultSubView = new TextView(this);
        resultSubView.setTextColor(Color.parseColor(COLOR_TEXT_MUTED));
        resultSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        resultSubView.setPadding(0, dp(2), 0, dp(4));
        resultCard.addView(resultSubView);

        LinearLayout keyActionRow = new LinearLayout(this);
        keyActionRow.setOrientation(LinearLayout.HORIZONTAL);
        keyActionRow.setGravity(Gravity.CENTER_VERTICAL);

        licenseValueView = new TextView(this);
        licenseValueView.setTextColor(Color.parseColor(COLOR_ACCENT));
        licenseValueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        licenseValueView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        licenseValueView.setTextIsSelectable(true);
        keyActionRow.addView(licenseValueView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        copyLicenseBtn = createSmallPillButton("📋 کپی", COLOR_ACCENT, "#0B1120", null);
        copyLicenseBtn.setOnClickListener(v -> copyLicenseKey());
        keyActionRow.addView(copyLicenseBtn);
        resultCard.addView(keyActionRow);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardLp.setMargins(dp(12), dp(6), dp(12), dp(2));
        rootLayout.addView(resultCard, cardLp);

        // 7. نوار دکمه‌های عملیات پایین
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(Color.parseColor(COLOR_BG_BAR));
        bottomBar.setPadding(dp(12), dp(8), dp(12), dp(10));

        extractBtn = createActionButton("⚡ استخراج و ساخت لایسنس", COLOR_ACCENT, "#0B1120", null);
        extractBtn.setOnClickListener(v -> extractAndCreateLicense());
        LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(0, dp(44), 1.6f);
        bottomBar.addView(extractBtn, exLp);

        cleanBtn = createActionButton("🧹 نشست جدید", COLOR_BG_CARD, COLOR_TEXT_MAIN, COLOR_BORDER);
        cleanBtn.setOnClickListener(v -> performDeepClean());
        LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        clLp.setMarginStart(dp(8));
        bottomBar.addView(cleanBtn, clLp);

        rootLayout.addView(bottomBar);
        setContentView(rootLayout);

        webView.loadUrl(TAPSI_START_URL);
        if (partnerCode.isEmpty()) {
            quotaBadge.setText("🔴 کد اشتراک ثبت نشده (لمس کنید)");
            quotaBadge.setTextColor(Color.parseColor(COLOR_WARNING));
            mainHandler.postDelayed(this::showPartnerCodeDialog, 450);
        } else {
            fetchPartnerStatus(partnerCode, false);
        }
    }

    private void showPartnerCodeDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("🔑 ثبت کد اشتراک همکار");
        builder.setMessage("کد اشتراک دریافتی از مدیریت (مانند SUB-XXXXXX) را وارد کنید:");

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(8), dp(20), dp(4));

        final EditText input = new EditText(this);
        input.setHint("SUB-XXXXXX");
        input.setText(partnerCode);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setSelection(input.getText().length());
        container.addView(input);

        builder.setView(container);
        builder.setPositiveButton("تایید و استعلام", (dialog, which) -> {
            String entered = input.getText().toString().trim().toUpperCase(Locale.US);
            if (entered.isEmpty()) {
                Toast.makeText(this, "کد اشتراک نمی‌تواند خالی باشد", Toast.LENGTH_SHORT).show();
            } else {
                partnerCode = entered;
                prefs.edit().putString(KEY_PARTNER_CODE, partnerCode).apply();
                partnerBtn.setText("🔑 " + partnerCode);
                stylePillButton(partnerBtn, COLOR_BG_CARD, COLOR_ACCENT, COLOR_BORDER);
                fetchPartnerStatus(partnerCode, true);
            }
        });
        builder.setNegativeButton("انصراف", null);
        builder.show();
    }

    private void fetchPartnerStatus(final String code, final boolean showToast) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(PARTNER_STATUS_URL + Uri.encode(code));
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(12000);
                conn.setRequestProperty("Accept", "application/json");

                int httpCode = conn.getResponseCode();
                String rawResp = readStreamSafe(
                        (httpCode >= 200 && httpCode < 400) ? conn.getInputStream() : conn.getErrorStream()
                );

                JSONObject res = tryParseJsonObject(rawResp);
                if (res == null) {
                    mainHandler.post(() -> {
                        quotaBadge.setText("⚠️ پاسخ نامعتبر سرور (HTTP " + httpCode + ")");
                        quotaBadge.setTextColor(Color.parseColor(COLOR_WARNING));
                    });
                    return;
                }

                mainHandler.post(() -> {
                    if (httpCode == 200 && res.optBoolean("success", false)) {
                        String name = res.optString("name", "همکار");
                        boolean active = res.optBoolean("active", true);
                        int limit = res.optInt("limit", 0);
                        int rem = res.optInt("remaining", 0);

                        if (!active) {
                            quotaBadge.setText("🚫 مسدود | " + name);
                            quotaBadge.setTextColor(Color.parseColor(COLOR_ERROR));
                        } else if (rem <= 0) {
                            quotaBadge.setText("⚠️ سهمیه تمام شد (0/" + limit + ")");
                            quotaBadge.setTextColor(Color.parseColor(COLOR_ERROR));
                        } else {
                            quotaBadge.setText("🟢 " + name + " | باقی‌مانده: " + rem + " از " + limit);
                            quotaBadge.setTextColor(Color.parseColor(COLOR_SUCCESS));
                        }
                        if (showToast) {
                            Toast.makeText(this, "✅ کد اشتراک تایید شد (" + name + ")", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        String detail = res.optString("detail", "کد نامعتبر (HTTP " + httpCode + ")");
                        quotaBadge.setText("❌ " + detail);
                        quotaBadge.setTextColor(Color.parseColor(COLOR_ERROR));
                        if (showToast) {
                            Toast.makeText(this, "❌ " + detail, Toast.LENGTH_LONG).show();
                        }
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    quotaBadge.setText("⚠️ خطا در ارتباط با سرور");
                    quotaBadge.setTextColor(Color.parseColor(COLOR_WARNING));
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void seedDefaultOrigins() {
        observedCabOrigins.clear();
        observedIrOrigins.clear();

        observedCabOrigins.add("https://tapsi.cab");
        observedCabOrigins.add("https://www.tapsi.cab");
        observedCabOrigins.add("https://app.tapsi.cab");
        observedCabOrigins.add("https://api.tapsi.cab");
        observedCabOrigins.add("https://accounts.tapsi.cab");
        observedCabOrigins.add("https://sso.tapsi.cab");

        observedIrOrigins.add("https://tapsi.ir");
        observedIrOrigins.add("https://www.tapsi.ir");
        observedIrOrigins.add("https://api.tapsi.ir");
        observedIrOrigins.add("https://sso.tapsi.ir");
        observedIrOrigins.add("https://accounts.tapsi.ir");
        observedIrOrigins.add("https://accounts-api.tapsi.ir");
        observedIrOrigins.add("https://market.tapsi.ir");
        observedIrOrigins.add("https://supermarket.tapsi.ir");
        observedIrOrigins.add("https://tapsi.markets");
        observedIrOrigins.add("https://www.tapsi.markets");
        observedIrOrigins.add("https://api.tapsi.markets");
        observedIrOrigins.add("https://apigateway.tapsi.markets");
        observedIrOrigins.add("https://tapsi.shop");
        observedIrOrigins.add("https://www.tapsi.shop");
    }

    private void recordObservedOrigin(String urlStr) {
        if (urlStr == null || urlStr.isEmpty()) return;
        try {
            Uri uri = Uri.parse(urlStr);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) return;
            if (!"http".equals(scheme) && !"https".equals(scheme)) return;

            String origin = scheme.toLowerCase(Locale.US) + "://" + host.toLowerCase(Locale.US);
            String lowerHost = host.toLowerCase(Locale.US);
            if (lowerHost.endsWith("tapsi.cab")) {
                if (observedCabOrigins.size() < 40) observedCabOrigins.add(origin);
            } else if (lowerHost.endsWith("tapsi.ir") || lowerHost.endsWith("tapsi.markets") || lowerHost.endsWith("tapsi.shop")) {
                if (observedIrOrigins.size() < 40) observedIrOrigins.add(origin);
            }
        } catch (Exception ignored) {
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadsImagesAutomatically(!fastModeEnabled);
        settings.setBlockNetworkImage(fastModeEnabled);

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cookieManager.setAcceptThirdPartyCookies(webView, true);
        }

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                } else {
                    progressBar.setVisibility(View.GONE);
                }
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView tempWebView = new WebView(view.getContext());
                tempWebView.getSettings().setJavaScriptEnabled(true);
                tempWebView.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                        if (request != null && request.getUrl() != null) {
                            String target = request.getUrl().toString();
                            if (target.startsWith("http://") || target.startsWith("https://")) {
                                webView.loadUrl(target);
                            }
                        }
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(tempWebView);
                resultMsg.sendToTarget();
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (request != null && request.getUrl() != null) {
                    recordObservedOrigin(request.getUrl().toString());
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return false;
                String url = request.getUrl().toString();
                recordObservedOrigin(url);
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
                recordObservedOrigin(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                recordObservedOrigin(url);
                CookieManager.getInstance().flush();

                if (url != null && (url.contains("tapsi.markets") || url.contains("market"))) {
                    updateStatusBadge("✅ داخل سوپرمارکت (آماده استخراج)", COLOR_SUCCESS);
                } else if (url != null && url.contains("app.tapsi.cab")) {
                    updateStatusBadge("🚕 داخل تپسی — برای ساخت لایسنس وارد سوپرمارکت شوید", COLOR_ACCENT);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame()) {
                    updateStatusBadge("⚠️ خطا در بارگذاری صفحه؛ دکمه 🔄 را بزنید", COLOR_WARNING);
                }
            }
        });
    }

    private void extractAndCreateLicense() {
        if (isBusy) return;

        if (partnerCode == null || partnerCode.trim().isEmpty()) {
            updateStatusBadge("🔒 کد اشتراک وارد نشده", COLOR_WARNING);
            showResultCard(
                    "🔒 نیاز به کد اشتراک",
                    "بدون ثبت کد اشتراک معتبر، امکان صدور لایسنس وجود ندارد.",
                    "ابتدا کد اشتراک خود را ثبت کنید.",
                    COLOR_WARNING,
                    false
            );
            showPartnerCodeDialog();
            return;
        }

        String currentUrl = webView.getUrl() != null ? webView.getUrl() : "";
        recordObservedOrigin(currentUrl);

        if (currentUrl.isEmpty() || (!currentUrl.contains("tapsi.cab") && !currentUrl.contains("tapsi.ir") && !currentUrl.contains("tapsi.markets") && !currentUrl.contains("tapsi.shop"))) {
            updateStatusBadge("❌ خارج از تپسی", COLOR_ERROR);
            showResultCard("❌ خطا در استخراج", "", "لطفاً ابتدا وارد سایت تپسی شوید.", COLOR_ERROR, false);
            return;
        }

        CookieManager cm = CookieManager.getInstance();
        cm.flush();

        // جمع‌آوری دقیق کوکی هر دامنه بدون تداخل (کوکی‌های tapsi.cab همیشه در ابتدا برای سازگاری کامل با همه کلاینت‌ها)
        Map<String, String> cookiesCab = collectCookiesForSpecificSuffix(cm, observedCabOrigins, "tapsi.cab");
        Map<String, String> cookiesIr = collectCookiesForSpecificSuffix(cm, observedIrOrigins, "tapsi.ir");
        Map<String, String> cookiesMarkets = collectCookiesForSpecificSuffix(cm, observedIrOrigins, "tapsi.markets");
        Map<String, String> cookiesShop = collectCookiesForSpecificSuffix(cm, observedIrOrigins, "tapsi.shop");

        if (cookiesCab.isEmpty()) {
            updateStatusBadge("❌ وارد حساب تپسی نشده‌اید", COLOR_ERROR);
            showResultCard(
                    "❌ اطلاعات حساب تپسی ناقص است!",
                    "",
                    "ابتدا با شماره موبایل وارد حساب تپسی (app.tapsi.cab) شوید، سپس وارد سوپرمارکت شده و دکمه ساخت لایسنس را بزنید.",
                    COLOR_ERROR,
                    false
            );
            return;
        }

        if (cookiesIr.isEmpty() && cookiesMarkets.isEmpty() && !currentUrl.contains("tapsi.markets")) {
            updateStatusBadge("❌ وارد سوپرمارکت نشده‌اید", COLOR_ERROR);
            showResultCard(
                    "❌ اطلاعات مارکت ناقص است!",
                    "",
                    "ابتدا در صفحه تپسی روی آیکون «سوپرمارکت» بزنید تا صفحه مارکت باز شود، سپس دکمه ساخت لایسنس را بزنید.",
                    COLOR_ERROR,
                    false
            );
            return;
        }

        // ترتیب استاندارد: tapsi.cab اول، سپس tapsi.ir، tapsi.markets، tapsi.shop
        List<String> cookiePairs = new ArrayList<>();
        Set<String> seenExactPairs = new LinkedHashSet<>();
        appendFlatCookies(cookiePairs, seenExactPairs, cookiesCab);
        appendFlatCookies(cookiePairs, seenExactPairs, cookiesIr);
        appendFlatCookies(cookiePairs, seenExactPairs, cookiesMarkets);
        appendFlatCookies(cookiePairs, seenExactPairs, cookiesShop);

        final String cookiesStr = !cookiePairs.isEmpty() ? TextUtils.join("; ", cookiePairs) : "empty";

        isBusy = true;
        updateStatusBadge("⏳ در حال استخراج نشست...", COLOR_WARNING);
        resultCard.setVisibility(View.GONE);
        lastLicenseKey = null;
        extractBtn.setEnabled(false);
        extractBtn.setText("⏳ در حال استخراج...");

        webView.evaluateJavascript(
                "(function() { try { return JSON.stringify(window.localStorage); } catch(e) { return '{}'; } })();",
                value -> {
                    try {
                        String localStorageData = unwrapJsString(value);
                        if (localStorageData == null || localStorageData.trim().isEmpty()) {
                            localStorageData = "{}";
                        }

                        if ("empty".equals(cookiesStr) && "{}".equals(localStorageData.trim())) {
                            isBusy = false;
                            extractBtn.setEnabled(true);
                            extractBtn.setText("⚡ استخراج و ساخت لایسنس");
                            updateStatusBadge("❌ نشست خالی است", COLOR_ERROR);
                            showResultCard("❌ نشست یافت نشد", "", "ابتدا با شماره موبایل وارد حساب خود شوید.", COLOR_ERROR, false);
                            return;
                        }

                        String detectedPhone = detectPhoneFromText(localStorageData + " " + cookiesStr);

                        JSONObject payload = new JSONObject();
                        payload.put("cookies", cookiesStr);
                        payload.put("local_storage", localStorageData);
                        payload.put("phone_number", detectedPhone);
                        payload.put("partner_code", partnerCode.trim().toUpperCase(Locale.US));

                        updateStatusBadge("⏳ در حال صدور لایسنس...", COLOR_WARNING);
                        extractBtn.setText("⏳ در حال دریافت...");
                        sendLicenseRequest(payload.toString());
                    } catch (Exception err) {
                        isBusy = false;
                        extractBtn.setEnabled(true);
                        extractBtn.setText("⚡ استخراج و ساخت لایسنس");
                        updateStatusBadge("❌ خطای سیستمی", COLOR_ERROR);
                        showResultCard("❌ خطای سیستمی", "", err.getMessage(), COLOR_ERROR, false);
                    }
                }
        );
    }

    private void sendLicenseRequest(final String jsonBody) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(API_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setRequestProperty("Accept", "application/json");
                conn.setDoOutput(true);

                byte[] input = jsonBody.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(input, 0, input.length);
                }

                int code = conn.getResponseCode();
                String rawResp = readStreamSafe(
                        (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream()
                );

                JSONObject data = tryParseJsonObject(rawResp);
                if (data == null) {
                    mainHandler.post(() -> {
                        isBusy = false;
                        extractBtn.setEnabled(true);
                        extractBtn.setText("⚡ استخراج و ساخت لایسنس");
                        updateStatusBadge("❌ خطای سرور (HTTP " + code + ")", COLOR_ERROR);
                        showResultCard("❌ خطای سرور", "", "پاسخ نامعتبر از سرور دریافت شد (کد " + code + ").", COLOR_ERROR, false);
                    });
                    return;
                }

                final boolean isOk = (code >= 200 && code < 300) && data.optBoolean("success", false);

                mainHandler.post(() -> {
                    isBusy = false;
                    extractBtn.setEnabled(true);
                    extractBtn.setText("⚡ استخراج و ساخت لایسنس");

                    if (isOk) {
                        lastLicenseKey = data.optString("license_key", "");
                        String phone = data.optString("phone_number", "نامشخص");
                        String pName = data.optString("partner_name", "همکار");
                        int used = data.optInt("quota_used", 0);
                        int limit = data.optInt("quota_limit", 0);
                        int rem = data.optInt("quota_remaining", 0);

                        quotaBadge.setText("🟢 " + pName + " | باقی‌مانده: " + rem + " از " + limit);
                        quotaBadge.setTextColor(Color.parseColor(rem > 0 ? COLOR_SUCCESS : COLOR_ERROR));

                        saveToHistory(lastLicenseKey, phone);
                        updateStatusBadge("✅ لایسنس صادر شد", COLOR_SUCCESS);
                        showResultCard(
                                "✅ لایسنس تپسی با موفقیت صادر شد",
                                "📱 شماره: " + phone + "  |  📊 سهمیه: " + used + "/" + limit,
                                lastLicenseKey,
                                COLOR_ACCENT,
                                true
                        );

                        if (autoCopyEnabled) {
                            copyLicenseKey();
                        }
                    } else {
                        String detail = data.optString("detail", "خطای نامشخص از سرور (HTTP " + code + ")");
                        updateStatusBadge("❌ خطای مجوز/سرور", COLOR_ERROR);
                        showResultCard("❌ عدم امکان صدور لایسنس", "", detail, COLOR_ERROR, false);
                        if (code == 403) {
                            fetchPartnerStatus(partnerCode, false);
                        }
                    }
                });
            } catch (Exception err) {
                mainHandler.post(() -> {
                    isBusy = false;
                    extractBtn.setEnabled(true);
                    extractBtn.setText("⚡ استخراج و ساخت لایسنس");
                    updateStatusBadge("❌ خطای ارتباط", COLOR_ERROR);
                    showResultCard("❌ خطای ارتباط با سرور", "", err.getMessage(), COLOR_ERROR, false);
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void performDeepClean() {
        if (isBusy) return;
        isBusy = true;
        updateStatusBadge("🧹 در حال پاک‌سازی کامل...", COLOR_WARNING);
        resultCard.setVisibility(View.GONE);
        seedDefaultOrigins();
        lastLicenseKey = null;

        try {
            webView.evaluateJavascript(
                    "(function(){"
                            + "try{window.localStorage.clear();}catch(e){}"
                            + "try{window.sessionStorage.clear();}catch(e){}"
                            + "try{if(window.indexedDB&&window.indexedDB.databases){window.indexedDB.databases().then(function(dbs){dbs.forEach(function(db){if(db&&db.name)window.indexedDB.deleteDatabase(db.name);});});}}catch(e){}"
                            + "return 'ok';"
                            + "})();",
                    val -> {
                        try {
                            WebStorage.getInstance().deleteAllData();
                            CookieManager cm = CookieManager.getInstance();
                            cm.removeAllCookies(removed -> {
                                cm.flush();
                                webView.clearCache(true);
                                webView.clearFormData();
                                webView.clearHistory();
                                webView.loadUrl(TAPSI_START_URL);
                                isBusy = false;
                                updateStatusBadge("ابتدا وارد حساب تپسی و سپس سوپرمارکت شوید", COLOR_TEXT_MUTED);
                                Toast.makeText(this, "✅ مرورگر پاک‌سازی شد؛ آماده ورود با شماره جدید", Toast.LENGTH_SHORT).show();
                            });
                        } catch (Exception e) {
                            isBusy = false;
                            updateStatusBadge("❌ خطا در پاک‌سازی", COLOR_ERROR);
                        }
                    }
            );
        } catch (Exception err) {
            isBusy = false;
            updateStatusBadge("❌ خطا در پاک‌سازی", COLOR_ERROR);
        }
    }

    private void saveToHistory(String licenseKey, String phone) {
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_HISTORY, "[]"));
            JSONObject item = new JSONObject();
            item.put("key", licenseKey);
            item.put("phone", phone);
            item.put("time", new SimpleDateFormat("MM/dd HH:mm", Locale.US).format(new Date()));

            JSONArray updated = new JSONArray();
            updated.put(item);
            for (int i = 0; i < arr.length() && i < 29; i++) {
                updated.put(arr.get(i));
            }
            prefs.edit().putString(KEY_HISTORY, updated.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private void showHistoryDialog() {
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_HISTORY, "[]"));
            if (arr.length() == 0) {
                Toast.makeText(this, "تاریخچه خالی است", Toast.LENGTH_SHORT).show();
                return;
            }

            ScrollView sv = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(dp(14), dp(8), dp(14), dp(8));

            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                final String key = obj.optString("key", "");
                String phone = obj.optString("phone", "نامشخص");
                String timeStr = obj.optString("time", "");

                TextView tv = new TextView(this);
                tv.setText((i + 1) + ". " + key + "\n📱 " + phone + "  |  🕒 " + timeStr);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                tv.setPadding(dp(10), dp(8), dp(10), dp(8));
                tv.setOnClickListener(v -> {
                    ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cb.setPrimaryClip(ClipData.newPlainText("Tapsi License", key));
                    Toast.makeText(this, "✅ کپی شد: " + key, Toast.LENGTH_SHORT).show();
                });
                list.addView(tv);
            }
            sv.addView(list);

            new AlertDialog.Builder(this)
                    .setTitle("📜 تاریخچه لایسنس‌های صادرشده (برای کپی لمس کنید)")
                    .setView(sv)
                    .setPositiveButton("بستن", null)
                    .setNeutralButton("پاک کردن تاریخچه", (d, w) -> {
                        prefs.edit().remove(KEY_HISTORY).apply();
                        Toast.makeText(this, "تاریخچه پاک شد", Toast.LENGTH_SHORT).show();
                    })
                    .show();
        } catch (Exception ignored) {
        }
    }

    private void copyLicenseKey() {
        if (lastLicenseKey != null && !lastLicenseKey.isEmpty()) {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Tapsi License Key", lastLicenseKey);
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "✅ کلید لایسنس کپی شد!", Toast.LENGTH_SHORT).show();
        }
    }

    private String detectPhoneFromText(String raw) {
        if (raw == null || raw.isEmpty()) return "unknown";
        try {
            Matcher m = Pattern.compile("(?:\\+98|0098|98|0)?(9\\d{9})\\b").matcher(raw);
            if (m.find()) {
                return "0" + m.group(1);
            }
        } catch (Exception ignored) {
        }
        return "unknown";
    }

    private void updateStatusBadge(String text, String colorHex) {
        statusBadge.setText(text);
        statusBadge.setTextColor(Color.parseColor(colorHex));
    }

    private void showResultCard(String title, String subtitle, String content, String contentColorHex, boolean showLicenseCopy) {
        resultTitleView.setText(title);
        if (subtitle != null && !subtitle.isEmpty()) {
            resultSubView.setText(subtitle);
            resultSubView.setVisibility(View.VISIBLE);
        } else {
            resultSubView.setVisibility(View.GONE);
        }
        licenseValueView.setText(content != null ? content : "");
        licenseValueView.setTextColor(Color.parseColor(contentColorHex));
        copyLicenseBtn.setVisibility(showLicenseCopy ? View.VISIBLE : View.GONE);
        resultCard.setVisibility(View.VISIBLE);
    }

    private Map<String, String> collectCookiesForSpecificSuffix(CookieManager cm, Set<String> origins, String hostSuffix) {
        Map<String, String> map = new LinkedHashMap<>();
        Set<String> snapshot;
        synchronized (origins) {
            snapshot = new LinkedHashSet<>(origins);
        }
        String suffixLower = hostSuffix.toLowerCase(Locale.US);
        for (String u : snapshot) {
            if (u == null) continue;
            try {
                String host = Uri.parse(u).getHost();
                if (host == null) continue;
                String hl = host.toLowerCase(Locale.US);
                if (hl.equals(suffixLower) || hl.endsWith("." + suffixLower)) {
                    parseCookieStringIntoMap(cm.getCookie(u), map);
                }
            } catch (Exception ignored) {
            }
        }
        return map;
    }

    private void parseCookieStringIntoMap(String raw, Map<String, String> map) {
        if (raw == null || raw.trim().isEmpty()) return;
        String[] pairs = raw.split(";");
        for (String pair : pairs) {
            String trimmed = pair.trim();
            int idx = trimmed.indexOf('=');
            if (idx > 0) {
                String k = trimmed.substring(0, idx).trim();
                String v = trimmed.substring(idx + 1).trim();
                if (!k.isEmpty()) {
                    map.put(k, v);
                }
            }
        }
    }

    private void appendFlatCookies(List<String> target, Set<String> seenExactPairs, Map<String, String> map) {
        for (Map.Entry<String, String> e : map.entrySet()) {
            String pair = e.getKey() + "=" + e.getValue();
            if (seenExactPairs.add(pair)) {
                target.add(pair);
            }
        }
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

    private String unwrapJsString(String value) {
        if (value == null || "null".equals(value)) {
            return "{}";
        }
        try {
            Object tok = new JSONTokener(value).nextValue();
            return tok != null ? tok.toString() : "{}";
        } catch (Exception e) {
            return "{}";
        }
    }

    private Button createActionButton(String text, String bgHex, String textHex, String strokeHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.parseColor(textHex));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setSingleLine(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(10));
        if (strokeHex != null) {
            bg.setStroke(dp(1), Color.parseColor(strokeHex));
        }
        btn.setBackground(bg);
        btn.setPadding(dp(8), 0, dp(8), 0);
        return btn;
    }

    private Button createSmallPillButton(String text, String bgHex, String textHex, String strokeHex) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        btn.setPadding(dp(8), dp(3), dp(8), dp(3));
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        stylePillButton(btn, bgHex, textHex, strokeHex);
        return btn;
    }

    private void stylePillButton(Button btn, String bgHex, String textHex, String strokeHex) {
        btn.setTextColor(Color.parseColor(textHex));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(8));
        if (strokeHex != null) {
            bg.setStroke(dp(1), Color.parseColor(strokeHex));
        }
        btn.setBackground(bg);
    }

    private Button createHeaderButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Color.parseColor(COLOR_TEXT_MAIN));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btn.setPadding(0, 0, 0, 0);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(COLOR_BG_CARD));
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), Color.parseColor(COLOR_BORDER));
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
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
