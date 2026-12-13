package com.gp.tcllauncher;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "tcl_home_prefs";
    private static final String KEY_FAVORITES_ORDER = "favorite_packages_ordered";
    private static final String KEY_FAVORITES_INIT = "favorites_initialized";
    private static final String KEY_HIDDEN_APPS = "hidden_packages";
    private static final String KEY_THEME_INDEX = "theme_index";
    private static final String KEY_SUN_BRIGHTNESS = "sun_brightness_enabled";
    private static final String TAG = "TCLHome";
    private static final String KEY_SENTINELTV_PINNED_V1 = "sentineltv_pinned_v1";

    private static final String[] THEME_NAMES = {"Obsidian", "Midnight", "AMOLED", "Aurora"};
    private static final int[][] THEME_GRADIENTS = {
            {Color.parseColor("#04060B"), Color.parseColor("#090E1A"), Color.parseColor("#030509")},
            {Color.parseColor("#050B18"), Color.parseColor("#0B1630"), Color.parseColor("#030710")},
            {Color.parseColor("#000000"), Color.parseColor("#040507"), Color.parseColor("#000000")},
            {Color.parseColor("#061018"), Color.parseColor("#0C1C26"), Color.parseColor("#04080D")}
    };

    private static final List<String> DEFAULT_FAVORITE_HINTS = Arrays.asList(
            "com.sentineltv.app",
            "com.apple.atve.androidtv.appletv",
            "com.disney.disneyplus",
            "com.formulaone.production",
            "com.mercadolibre.android.mplay_tv",
            "com.netflix.ninja",
            "com.amazon.amazonvideo.livingroom",
            "tv.twitch.android.app",
            "com.google.android.youtube.tv",
            "com.spotify.tv.android",
            "com.globo.globotv"
    );

    private static final Map<String, Integer> APP_GLOW_COLORS = new HashMap<>();
    static {
        APP_GLOW_COLORS.put("com.sentineltv.app", Color.parseColor("#22D3EE"));
        APP_GLOW_COLORS.put("com.netflix.ninja", Color.parseColor("#E50914"));
        APP_GLOW_COLORS.put("com.formulaone.production", Color.parseColor("#E10600"));
        APP_GLOW_COLORS.put("com.google.android.youtube.tv", Color.parseColor("#FF2A2A"));
        APP_GLOW_COLORS.put("com.disney.disneyplus", Color.parseColor("#0082F3"));
        APP_GLOW_COLORS.put("com.amazon.amazonvideo.livingroom", Color.parseColor("#00A8E1"));
        APP_GLOW_COLORS.put("tv.twitch.android.app", Color.parseColor("#9146FF"));
        APP_GLOW_COLORS.put("com.mercadolibre.android.mplay_tv", Color.parseColor("#F5C518"));
        APP_GLOW_COLORS.put("com.apple.atve.androidtv.appletv", Color.parseColor("#A5B4FC"));
        APP_GLOW_COLORS.put("com.spotify.tv.android", Color.parseColor("#1DB954"));
    }

    private static class AppEntry {
        String packageName;
        String label;
        Drawable banner;
        Drawable icon;
        Intent launchIntent;
        boolean isTvApp;
    }

    private static class CardTag {
        final String packageName;
        final boolean isFeatured;

        CardTag(String packageName, boolean isFeatured) {
            this.packageName = packageName;
            this.isFeatured = isFeatured;
        }
    }

    private class CinemaBackdropView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int themeIdx = 0;
        private int glowColor = Color.parseColor("#22D3EE");
        private int targetGlowColor = Color.parseColor("#22D3EE");
        private ValueAnimator glowAnimator;
        private int cachedW = -1;
        private int cachedH = -1;

        CinemaBackdropView(Context ctx) {
            super(ctx);
        }

        void setTheme(int index) {
            if (this.themeIdx != index) {
                this.themeIdx = index;
                cachedW = -1;
                invalidate();
            }
        }

        void setGlowColor(int color) {
            if (this.targetGlowColor == color) return;
            this.targetGlowColor = color;
            if (glowAnimator != null) {
                glowAnimator.cancel();
            }
            glowAnimator = ValueAnimator.ofObject(new ArgbEvaluator(), this.glowColor, color);
            glowAnimator.setDuration(260);
            glowAnimator.setInterpolator(new DecelerateInterpolator());
            glowAnimator.addUpdateListener(anim -> {
                this.glowColor = (int) anim.getAnimatedValue();
                rebuildGlowShader(getWidth(), getHeight());
                invalidate();
            });
            glowAnimator.start();
        }

        private void rebuildShaders(int w, int h) {
            if (w <= 0 || h <= 0) return;
            int[] cols = THEME_GRADIENTS[themeIdx % THEME_GRADIENTS.length];
            bgPaint.setShader(new LinearGradient(0, 0, w * 0.45f, h, cols, null, Shader.TileMode.CLAMP));
            vignettePaint.setShader(new LinearGradient(
                    0, h * 0.55f, 0, h,
                    new int[]{Color.TRANSPARENT, Color.argb(115, 0, 0, 0)},
                    null,
                    Shader.TileMode.CLAMP));
            rebuildGlowShader(w, h);
            cachedW = w;
            cachedH = h;
        }

        private void rebuildGlowShader(int w, int h) {
            if (w <= 0 || h <= 0) return;
            int centerCol = Color.argb(68, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor));
            int midCol = Color.argb(24, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor));
            glowPaint.setShader(new RadialGradient(
                    w * 0.34f, -h * 0.12f, Math.max(1f, w * 0.72f),
                    new int[]{centerCol, midCol, Color.TRANSPARENT},
                    new float[]{0f, 0.48f, 1f},
                    Shader.TileMode.CLAMP));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            rebuildShaders(w, h);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w != cachedW || h != cachedH) {
                rebuildShaders(w, h);
            }
            canvas.drawRect(0, 0, w, h, bgPaint);
            canvas.drawRect(0, 0, w, h, glowPaint);
            canvas.drawRect(0, 0, w, h, vignettePaint);
        }
    }

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService appLoaderExecutor = Executors.newSingleThreadExecutor();
    private final Locale ptBrLocale = new Locale("pt", "BR");
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", ptBrLocale);
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE, d 'de' MMM", ptBrLocale);
    private int reloadGeneration = 0;
    private Runnable pendingGlowRunnable;
    private CinemaBackdropView backdropView;
    private ScrollView rootScrollView;
    private HorizontalScrollView favoritesScrollView;
    private View firstFocusableCard;
    private TextView clockView;
    private TextView dateView;
    private TextView weatherView;
    private TextView networkView;
    private TextView ramBtn;
    private TextView sunBtn;
    private TextView themeBtn;

    private TextView heroEyebrow;
    private TextView heroTitle;
    private TextView heroSubtitle;

    private LinearLayout favoritesRow;
    private LinearLayout allAppsGrid;
    private TextView favSectionTitle;
    private TextView allAppsSectionTitle;

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<String> favoriteOrder = new ArrayList<>();
    private final Set<String> hiddenPackages = new HashSet<>();
    private SharedPreferences prefs;
    private int currentThemeIndex = 0;
    private boolean sunBrightnessEnabled = true;
    private int sunriseMinutes = 6 * 60;
    private int sunsetMinutes = 18 * 60;
    private int lastAppliedSunBacklight = -1;
    private long lastWeatherFetchMs = 0;

    private final Runnable clockTicker = new Runnable() {
        @Override
        public void run() {
            updateClockAndSystemInfo();
            uiHandler.postDelayed(this, 10000);
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            reloadApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        currentThemeIndex = prefs.getInt(KEY_THEME_INDEX, 0) % THEME_NAMES.length;
        sunBrightnessEnabled = prefs.getBoolean(KEY_SUN_BRIGHTNESS, true);

        setContentView(buildRootLayout());
        applyThemeBackground();
        reloadApps();
        updateClockAndSystemInfo();
        fetchWeatherIfNeeded();
        applySunBrightnessIfEnabled();

        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pkgFilter.addDataScheme("package");
        registerReceiver(packageReceiver, pkgFilter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateClockAndSystemInfo();
        fetchWeatherIfNeeded();
        applySunBrightnessIfEnabled();
        uiHandler.removeCallbacks(clockTicker);
        uiHandler.post(clockTicker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        uiHandler.removeCallbacks(clockTicker);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiHandler.removeCallbacksAndMessages(null);
        appLoaderExecutor.shutdownNow();
        try {
            unregisterReceiver(packageReceiver);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onBackPressed() {
        // Home launcher stays on screen; jump back to top/first app when navigated away
        if (rootScrollView != null) {
            rootScrollView.smoothScrollTo(0, 0);
        }
        if (favoritesScrollView != null) {
            favoritesScrollView.smoothScrollTo(0, 0);
        }
        if (firstFocusableCard != null && getCurrentFocus() != firstFocusableCard) {
            firstFocusableCard.requestFocus();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_SETTINGS) {
            openTvSettingsDirect();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private View buildRootLayout() {
        FrameLayout root = new FrameLayout(this);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        backdropView = new CinemaBackdropView(this);
        backdropView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(backdropView);

        rootScrollView = new ScrollView(this);
        rootScrollView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        rootScrollView.setVerticalScrollBarEnabled(false);
        rootScrollView.setClipToPadding(false);
        rootScrollView.setClipChildren(false);
        rootScrollView.setPadding(dp(56), dp(34), dp(56), dp(44));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        content.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. Floating tvOS Top Bar
        content.addView(buildTopBar());

        // 2. Fixed-Height Cinema Hero Spotlight (Zero-relayout 60fps D-Pad)
        content.addView(buildHeroSpotlight());

        // 3. Favorites Top Shelf
        favSectionTitle = buildSectionTitle("FAVORITOS");
        LinearLayout.LayoutParams favTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        favTitleLp.topMargin = dp(4);
        favTitleLp.bottomMargin = dp(6);
        favSectionTitle.setLayoutParams(favTitleLp);
        content.addView(favSectionTitle);

        favoritesScrollView = new HorizontalScrollView(this);
        favoritesScrollView.setHorizontalScrollBarEnabled(false);
        favoritesScrollView.setClipChildren(false);
        favoritesScrollView.setClipToPadding(false);
        favoritesScrollView.setPadding(dp(10), dp(14), dp(10), dp(18));
        favoritesScrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        favoritesRow = new LinearLayout(this);
        favoritesRow.setOrientation(LinearLayout.HORIZONTAL);
        favoritesRow.setClipChildren(false);
        favoritesRow.setClipToPadding(false);
        favoritesScrollView.addView(favoritesRow);
        content.addView(favoritesScrollView);

        // 4. All Apps Grid
        allAppsSectionTitle = buildSectionTitle("TODOS OS APLICATIVOS");
        LinearLayout.LayoutParams allTitleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        allTitleLp.topMargin = dp(18);
        allTitleLp.bottomMargin = dp(12);
        allAppsSectionTitle.setLayoutParams(allTitleLp);
        content.addView(allAppsSectionTitle);

        allAppsGrid = new LinearLayout(this);
        allAppsGrid.setOrientation(LinearLayout.VERTICAL);
        allAppsGrid.setClipChildren(false);
        allAppsGrid.setClipToPadding(false);
        allAppsGrid.setPadding(dp(6), dp(10), dp(6), dp(16));
        content.addView(allAppsGrid);

        rootScrollView.addView(content);
        root.addView(rootScrollView);
        return root;
    }

    private View buildHeroSpotlight() {
        LinearLayout heroRow = new LinearLayout(this);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        heroRow.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(114));
        lp.topMargin = dp(16);
        lp.bottomMargin = dp(10);
        heroRow.setLayoutParams(lp);

        LinearLayout heroLeft = new LinearLayout(this);
        heroLeft.setOrientation(LinearLayout.VERTICAL);
        heroLeft.setGravity(Gravity.CENTER_VERTICAL);
        heroLeft.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        heroEyebrow = new TextView(this);
        heroEyebrow.setText("●  SMART TV PRO  •  4K CINEMA");
        heroEyebrow.setTextColor(Color.parseColor("#22D3EE"));
        heroEyebrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        heroEyebrow.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        heroEyebrow.setLetterSpacing(0.14f);
        heroEyebrow.setSingleLine(true);
        heroEyebrow.setPadding(dp(11), dp(4), dp(12), dp(4));
        heroEyebrow.setBackground(makeRoundedBg(Color.argb(36, 34, 211, 238), Color.argb(72, 34, 211, 238), 1, 14));
        LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        heroEyebrow.setLayoutParams(ebLp);
        heroLeft.addView(heroEyebrow);

        heroTitle = new TextView(this);
        heroTitle.setText("TCL Home");
        heroTitle.setTextColor(Color.parseColor("#FFFFFF"));
        heroTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 35);
        heroTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heroTitle.setLetterSpacing(-0.02f);
        heroTitle.setSingleLine(true);
        heroTitle.setEllipsize(TextUtils.TruncateAt.END);
        heroTitle.setIncludeFontPadding(false);
        LinearLayout.LayoutParams htLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        htLp.topMargin = dp(7);
        htLp.bottomMargin = dp(4);
        heroTitle.setLayoutParams(htLp);
        heroLeft.addView(heroTitle);

        heroSubtitle = new TextView(this);
        heroSubtitle.setText("Pressione OK para abrir  •  Segure OK para opções");
        heroSubtitle.setTextColor(Color.parseColor("#9BA8BE"));
        heroSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        heroSubtitle.setSingleLine(true);
        heroSubtitle.setEllipsize(TextUtils.TruncateAt.END);
        heroLeft.addView(heroSubtitle);

        heroRow.addView(heroLeft);

        TextView remoteHint = new TextView(this);
        remoteHint.setText("OK Abrir   ·   Segurar OK Opções");
        remoteHint.setTextColor(Color.parseColor("#7C8AA3"));
        remoteHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        remoteHint.setPadding(dp(14), dp(7), dp(14), dp(7));
        remoteHint.setBackground(makeRoundedBg(Color.parseColor("#0DFFFFFF"), Color.parseColor("#18FFFFFF"), 1, 18));
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.leftMargin = dp(20);
        hintLp.bottomMargin = dp(6);
        remoteHint.setLayoutParams(hintLp);
        heroRow.addView(remoteHint);

        return heroRow;
    }

    private void updateHeroForApp(AppEntry app) {
        if (heroEyebrow == null || heroTitle == null || heroSubtitle == null || app == null) return;
        String pkg = app.packageName;
        Integer glowObj = APP_GLOW_COLORS.get(pkg);
        int accent = glowObj != null ? glowObj : Color.parseColor("#38BDF8");

        String eyebrow = "●  APLICATIVO SMART TV";
        String desc = "Pronto para abrir em tela cheia";

        if ("com.sentineltv.app".equals(pkg)) {
            eyebrow = "●  STREAMING PESSOAL  •  CINEMA & SÉRIES";
            desc = "Catálogo Telegram, séries & sitcoms com reprodução direta em alta definição";
        } else if ("com.formulaone.production".equals(pkg)) {
            eyebrow = "●  ESPORTES AO VIVO  •  4K HDR";
            desc = "Corridas, telemetria, câmeras onboard e replay completo da Fórmula 1";
        } else if ("com.apple.atve.androidtv.appletv".equals(pkg)) {
            eyebrow = "●  STREAMING  •  4K DOLBY VISION";
            desc = "Originais Apple TV+, séries e filmes em qualidade cinema";
        } else if ("com.disney.disneyplus".equals(pkg)) {
            eyebrow = "●  STREAMING  •  4K HDR";
            desc = "Disney, Pixar, Marvel, Star Wars, ESPN e National Geographic";
        } else if ("com.netflix.ninja".equals(pkg)) {
            eyebrow = "●  STREAMING  •  4K ULTRA HD";
            desc = "Séries, filmes, documentários e produções originais";
        } else if ("com.amazon.amazonvideo.livingroom".equals(pkg)) {
            eyebrow = "●  STREAMING  •  4K HDR";
            desc = "Prime Video — séries, filmes e esportes ao vivo";
        } else if ("tv.twitch.android.app".equals(pkg)) {
            eyebrow = "●  TRANSMISSÕES AO VIVO";
            desc = "Lives, torneios e criadores em tempo real";
        } else if ("com.mercadolibre.android.mplay_tv".equals(pkg)) {
            eyebrow = "●  STREAMING GRATUITO";
            desc = "Filmes e séries gratuitos no Mercado Play";
        } else if ("com.google.android.youtube.tv".equals(pkg)) {
            eyebrow = "●  VÍDEOS  •  4K 60FPS";
            desc = "Canais inscritos, transmissões ao vivo e recomendações";
        }

        heroEyebrow.setText(eyebrow);
        heroEyebrow.setTextColor(accent);
        int pillFill = Color.argb(34, Color.red(accent), Color.green(accent), Color.blue(accent));
        int pillStroke = Color.argb(76, Color.red(accent), Color.green(accent), Color.blue(accent));
        heroEyebrow.setBackground(makeRoundedBg(pillFill, pillStroke, 1, 14));
        heroTitle.setText(app.label);
        heroSubtitle.setText(desc);
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setClipChildren(false);
        bar.setClipToPadding(false);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Left: Minimalist tvOS Clock + Weather + Date
        LinearLayout leftInfo = new LinearLayout(this);
        leftInfo.setOrientation(LinearLayout.VERTICAL);
        leftInfo.setGravity(Gravity.START);
        leftInfo.setClipChildren(false);
        leftInfo.setClipToPadding(false);

        LinearLayout timeWeatherRow = new LinearLayout(this);
        timeWeatherRow.setOrientation(LinearLayout.HORIZONTAL);
        timeWeatherRow.setGravity(Gravity.CENTER_VERTICAL);
        timeWeatherRow.setClipChildren(false);
        timeWeatherRow.setClipToPadding(false);

        clockView = new TextView(this);
        clockView.setTextColor(Color.parseColor("#FFFFFF"));
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        clockView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clockView.setLetterSpacing(0.02f);
        clockView.setSingleLine(true);
        timeWeatherRow.addView(clockView);

        weatherView = new TextView(this);
        weatherView.setText("");
        weatherView.setTextColor(Color.parseColor("#CBD5E1"));
        weatherView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        weatherView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        weatherView.setSingleLine(true);
        weatherView.setVisibility(View.GONE);
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wLp.leftMargin = dp(12);
        weatherView.setLayoutParams(wLp);
        timeWeatherRow.addView(weatherView);

        leftInfo.addView(timeWeatherRow);

        dateView = new TextView(this);
        dateView.setTextColor(Color.parseColor("#8A96AD"));
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        dateView.setSingleLine(true);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(2);
        dateView.setLayoutParams(dLp);
        leftInfo.addView(dateView);

        bar.addView(leftInfo);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        bar.addView(spacer);

        // Right: Clean tvOS Glass Capsule (HDMI + Painel + Ajustes)
        LinearLayout controlDock = new LinearLayout(this);
        controlDock.setOrientation(LinearLayout.HORIZONTAL);
        controlDock.setGravity(Gravity.CENTER_VERTICAL);
        controlDock.setClipChildren(false);
        controlDock.setClipToPadding(false);
        controlDock.setPadding(dp(6), dp(5), dp(6), dp(5));
        controlDock.setBackground(makeRoundedBg(Color.parseColor("#10FFFFFF"), Color.parseColor("#1CFFFFFF"), 1, 26));

        networkView = null;
        ramBtn = null;
        sunBtn = null;
        themeBtn = null;

        controlDock.addView(buildTopPill("HDMI", R.drawable.ic_hdmi, v -> openTvInputs()));
        controlDock.addView(buildTopPill("Painel", R.drawable.ic_palette, v -> openSettingsMenu()));

        TextView settingsBtn = buildTopPill("Ajustes", R.drawable.ic_settings, v -> openTvSettingsDirect());
        settingsBtn.setOnLongClickListener(v -> {
            openSettingsMenu();
            return true;
        });
        ((LinearLayout.LayoutParams) settingsBtn.getLayoutParams()).rightMargin = 0;
        controlDock.addView(settingsBtn);

        bar.addView(controlDock);

        return bar;
    }

    private TextView buildTopPill(String text, int iconResId, View.OnClickListener listener) {
        final TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(Color.parseColor("#CBD5E1"));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setGravity(Gravity.CENTER_VERTICAL);
        btn.setFocusable(true);
        btn.setClickable(true);
        btn.setPadding(dp(12), dp(6), dp(13), dp(6));
        btn.setCompoundDrawablePadding(dp(6));

        final Drawable normalIcon = getDrawable(iconResId);
        if (normalIcon != null) normalIcon.mutate().setTint(Color.parseColor("#CBD5E1"));
        final Drawable focusIcon = getDrawable(iconResId);
        if (focusIcon != null) focusIcon.mutate().setTint(Color.parseColor("#060911"));
        btn.setCompoundDrawablesWithIntrinsicBounds(normalIcon, null, null, null);

        final Drawable normalBg = makeRoundedBg(Color.TRANSPARENT, Color.TRANSPARENT, 0, 20);
        final Drawable focusBg = makeRoundedBg(Color.parseColor("#F5F8FF"), Color.parseColor("#FFFFFF"), 1, 20);
        btn.setBackground(normalBg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(2);
        btn.setLayoutParams(lp);

        btn.setOnFocusChangeListener((v, hasFocus) -> {
            btn.setBackground(hasFocus ? focusBg : normalBg);
            btn.setTextColor(hasFocus ? Color.parseColor("#060911") : Color.parseColor("#CBD5E1"));
            btn.setCompoundDrawablesWithIntrinsicBounds(hasFocus ? focusIcon : normalIcon, null, null, null);
            btn.setTranslationZ(hasFocus ? dp(6) : 0f);
            btn.animate().cancel();
            btn.animate()
                    .scaleX(hasFocus ? 1.05f : 1f)
                    .scaleY(hasFocus ? 1.05f : 1f)
                    .setDuration(110)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        });
        btn.setOnClickListener(listener);
        return btn;
    }

    private TextView buildSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#94A3B8"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setLetterSpacing(0.14f);
        return tv;
    }

    private void applyThemeBackground() {
        if (backdropView != null) {
            backdropView.setTheme(currentThemeIndex);
        }
        if (themeBtn != null) {
            themeBtn.setText(THEME_NAMES[currentThemeIndex]);
        }
    }

    private void cycleTheme() {
        currentThemeIndex = (currentThemeIndex + 1) % THEME_NAMES.length;
        prefs.edit().putInt(KEY_THEME_INDEX, currentThemeIndex).apply();
        applyThemeBackground();
        Toast.makeText(this, "Tema: " + THEME_NAMES[currentThemeIndex], Toast.LENGTH_SHORT).show();
    }

    private void updateAmbientGlow(final String packageName) {
        if (backdropView == null) return;
        if (pendingGlowRunnable != null) {
            uiHandler.removeCallbacks(pendingGlowRunnable);
        }
        pendingGlowRunnable = () -> {
            Integer colorObj = APP_GLOW_COLORS.get(packageName);
            int baseColor = (colorObj != null) ? colorObj : Color.parseColor("#38BDF8");
            backdropView.setGlowColor(baseColor);
        };
        uiHandler.postDelayed(pendingGlowRunnable, 150);
    }

    private void cleanRam() {
        try {
            long beforeMb = getAvailableRamMb();
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                for (AppEntry app : allApps) {
                    if (!app.packageName.equals(getPackageName())) {
                        am.killBackgroundProcesses(app.packageName);
                    }
                }
            }
            System.gc();
            uiHandler.postDelayed(() -> {
                long afterMb = getAvailableRamMb();
                updateClockAndSystemInfo();
                Toast.makeText(this, "RAM otimizada: " + afterMb + " MB livres (antes: " + beforeMb + " MB)", Toast.LENGTH_SHORT).show();
            }, 350);
        } catch (Exception e) {
            Toast.makeText(this, "RAM otimizada", Toast.LENGTH_SHORT).show();
        }
    }

    private long getAvailableRamMb() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return 0;
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return mi.availMem / (1024 * 1024);
        } catch (Exception e) {
            return 0;
        }
    }

    private void openTvInputs() {
        try {
            Intent tvIntent = getPackageManager().getLeanbackLaunchIntentForPackage("com.tcl.tvinput");
            if (tvIntent == null) {
                tvIntent = getPackageManager().getLaunchIntentForPackage("com.tcl.tvinput");
            }
            if (tvIntent != null) {
                startActivity(tvIntent);
                return;
            }
            Intent live = new Intent(Intent.ACTION_VIEW, Uri.parse("content://android.media.tv/channel"));
            startActivity(live);
        } catch (Exception e) {
            Toast.makeText(this, "Use o botão Source/HDMI do controle", Toast.LENGTH_SHORT).show();
        }
    }

    private void openTvSettingsDirect() {
        try {
            Intent intent = new Intent();
            intent.setClassName("com.android.tv.settings", "com.android.tv.settings.MainSettings");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            try {
                Intent fallback = new Intent(Settings.ACTION_SETTINGS);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(fallback);
            } catch (Exception ex) {
                Toast.makeText(this, "Não foi possível abrir Ajustes", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void toggleSunBrightness() {
        sunBrightnessEnabled = !sunBrightnessEnabled;
        prefs.edit().putBoolean(KEY_SUN_BRIGHTNESS, sunBrightnessEnabled).apply();
        if (sunBtn != null) {
            sunBtn.setText(sunBrightnessEnabled ? "Auto" : "Manual");
        }
        if (sunBrightnessEnabled) {
            lastAppliedSunBacklight = -1;
            applySunBrightnessIfEnabled();
            Toast.makeText(this, "Brilho Solar Automático: ATIVADO", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Brilho Solar Automático: DESATIVADO", Toast.LENGTH_SHORT).show();
        }
    }

    private void applySunBrightnessIfEnabled() {
        if (!sunBrightnessEnabled) return;
        try {
            Calendar cal = Calendar.getInstance();
            int nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);

            int targetBacklight;
            if (nowMin < sunriseMinutes || nowMin >= sunsetMinutes) {
                targetBacklight = 0;
            } else if (nowMin < sunriseMinutes + 60 || nowMin >= sunsetMinutes - 60) {
                targetBacklight = 55;
            } else {
                targetBacklight = 86;
            }

            if (targetBacklight == lastAppliedSunBacklight) return;
            if (setTclBacklight(targetBacklight)) {
                lastAppliedSunBacklight = targetBacklight;
                Log.i(TAG, "Luz de fundo TCL ajustada para " + targetBacklight);
                return;
            }

            // Fallback for Android TV devices without the TCL picture API.
            if (!Settings.System.canWrite(this)) return;
            int androidBrightness = targetBacklight * 255 / 100;
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, androidBrightness);
            lastAppliedSunBacklight = targetBacklight;
        } catch (Exception e) {
            Log.w(TAG, "Falha ao ajustar a luz de fundo automática", e);
        }
    }

    private boolean setTclBacklight(int value) {
        try {
            Class<?> sdkClass = Class.forName("com.tcl.tv.pq.tvsdk.TvSdkManagerImpl");
            Object sdk = sdkClass.getMethod("getInstance", Context.class).invoke(null, this);
            Object backlight = sdkClass.getMethod("getTvBacklightManager").invoke(sdk);

            Class<?> applyClass = Class.forName("com.tcl.tv.pq.EnApplyType");
            Class<?> actionClass = Class.forName("com.tcl.tv.pq.EnTclActType");
            Object applyCurrent = applyClass.getField("EN_APPLY_CURRENT").get(null);
            Object executeAndSave = actionClass.getField("EN_TCL_ACT_EXEC_SAVE").get(null);
            Object result = backlight.getClass()
                    .getMethod("setBacklight", applyClass, int.class, actionClass)
                    .invoke(backlight, applyCurrent, value, executeAndSave);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            Log.w(TAG, "API de luz de fundo TCL indisponível", e);
            return false;
        }
    }

    private int parseIsoTimeToMinutes(String iso) {
        try {
            int tIdx = iso.indexOf('T');
            if (tIdx >= 0 && iso.length() >= tIdx + 6) {
                String hm = iso.substring(tIdx + 1, tIdx + 6);
                String[] parts = hm.split(":");
                return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    private void openSettingsMenu() {
        long ramMb = getAvailableRamMb();
        String ramLabel = ramMb > 0 ? "Otimizar RAM (" + ramMb + " MB livres)" : "Otimizar RAM";
        String sunLabel = "Brilho Solar: " + (sunBrightnessEnabled ? "Automático" : "Manual");
        String themeLabel = "Tema: " + THEME_NAMES[currentThemeIndex] + " (trocar)";
        String netLabel = "Rede: " + getNetworkStatusString();

        List<String> options = new ArrayList<>();
        options.add(netLabel);
        options.add(ramLabel);
        options.add(sunLabel);
        options.add(themeLabel);
        if (!hiddenPackages.isEmpty()) {
            options.add("Restaurar apps ocultos (" + hiddenPackages.size() + ")");
        }
        options.add("Recarregar lista de apps");
        options.add("Ajustes da TV (Android)");

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Painel Rápido")
                .setItems(options.toArray(new String[0]), (dialog, which) -> {
                    String choice = options.get(which);
                    if (choice.startsWith("Rede:")) {
                        Toast.makeText(this, getNetworkStatusString(), Toast.LENGTH_SHORT).show();
                    } else if (choice.startsWith("Otimizar RAM")) {
                        cleanRam();
                    } else if (choice.startsWith("Brilho Solar")) {
                        toggleSunBrightness();
                    } else if (choice.startsWith("Tema:")) {
                        cycleTheme();
                    } else if (choice.startsWith("Ajustes")) {
                        openTvSettingsDirect();
                    } else if (choice.startsWith("Restaurar")) {
                        hiddenPackages.clear();
                        saveHiddenApps();
                        renderAppSections();
                        Toast.makeText(this, "Todos os apps ocultos foram restaurados", Toast.LENGTH_SHORT).show();
                    } else {
                        reloadApps();
                    }
                })
                .show();
    }

    private void updateClockAndSystemInfo() {
        Date now = new Date();

        setTextIfChanged(clockView, timeFmt.format(now));
        if (dateView != null) {
            String d = dateFmt.format(now);
            setTextIfChanged(dateView, d.substring(0, 1).toUpperCase(ptBrLocale) + d.substring(1));
        }
        setTextIfChanged(networkView, getNetworkStatusString());
        if (ramBtn != null) {
            long mb = getAvailableRamMb();
            setTextIfChanged(ramBtn, mb > 0 ? mb + " MB" : "RAM");
        }
        applySunBrightnessIfEnabled();
    }

    private void setTextIfChanged(TextView tv, String text) {
        if (tv == null || text == null) return;
        CharSequence current = tv.getText();
        if (current == null || !text.equals(current.toString())) {
            tv.setText(text);
        }
    }

    private void fetchWeatherIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastWeatherFetchMs < 30 * 60 * 1000L && weatherView != null && !TextUtils.isEmpty(weatherView.getText())) {
            return;
        }
        lastWeatherFetchMs = now;
        new Thread(() -> {
            try {
                double lat = -23.5505;
                double lon = -46.6333;
                try {
                    String geoJson = httpGet("http://ip-api.com/json/?fields=lat,lon");
                    if (geoJson != null) {
                        JSONObject geo = new JSONObject(geoJson);
                        if (geo.has("lat") && geo.has("lon")) {
                            lat = geo.getDouble("lat");
                            lon = geo.getDouble("lon");
                        }
                    }
                } catch (Exception ignored) {
                }

                String url = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current_weather=true&daily=sunrise,sunset&timezone=auto",
                        lat, lon);
                String wJson = httpGet(url);
                if (wJson != null) {
                    JSONObject obj = new JSONObject(wJson);
                    JSONObject cw = obj.getJSONObject("current_weather");
                    int temp = (int) Math.round(cw.getDouble("temperature"));
                    final String text = temp + "°C";

                    if (obj.has("daily")) {
                        JSONObject daily = obj.getJSONObject("daily");
                        if (daily.has("sunrise") && daily.getJSONArray("sunrise").length() > 0) {
                            int sr = parseIsoTimeToMinutes(daily.getJSONArray("sunrise").getString(0));
                            if (sr >= 0) sunriseMinutes = sr;
                        }
                        if (daily.has("sunset") && daily.getJSONArray("sunset").length() > 0) {
                            int ss = parseIsoTimeToMinutes(daily.getJSONArray("sunset").getString(0));
                            if (ss >= 0) sunsetMinutes = ss;
                        }
                    }

                    uiHandler.post(() -> {
                        if (weatherView != null) {
                            weatherView.setText("·  " + text);
                            weatherView.setVisibility(View.VISIBLE);
                        }
                        applySunBrightnessIfEnabled();
                    });
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    private String httpGet(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setRequestMethod("GET");
            if (conn.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String getNetworkStatusString() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return "Sem rede";
            Network active = cm.getActiveNetwork();
            if (active == null) return "Offline";
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            String type = "Rede";
            if (caps != null) {
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    type = "Cabo";
                } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    type = "Wi-Fi";
                }
            }
            String ip = "";
            LinkProperties lp = cm.getLinkProperties(active);
            if (lp != null) {
                for (LinkAddress la : lp.getLinkAddresses()) {
                    InetAddress addr = la.getAddress();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        ip = addr.getHostAddress();
                        break;
                    }
                }
            }
            if (!TextUtils.isEmpty(ip)) {
                return type + "  ·  " + ip;
            }
            return type;
        } catch (Exception e) {
            return "Rede";
        }
    }

    private void reloadApps() {
        final int gen = ++reloadGeneration;
        appLoaderExecutor.execute(() -> {
            PackageManager pm = getPackageManager();
            Map<String, AppEntry> map = new LinkedHashMap<>();

            Intent leanbackIntent = new Intent(Intent.ACTION_MAIN, null);
            leanbackIntent.addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(leanbackIntent, 0)) {
                addAppToMap(pm, map, ri, true);
            }

            Intent stdIntent = new Intent(Intent.ACTION_MAIN, null);
            stdIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            for (ResolveInfo ri : pm.queryIntentActivities(stdIntent, 0)) {
                addAppToMap(pm, map, ri, false);
            }

            final List<AppEntry> loadedApps = new ArrayList<>(map.values());
            Collections.sort(loadedApps, new Comparator<AppEntry>() {
                @Override
                public int compare(AppEntry a, AppEntry b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });

            uiHandler.post(() -> {
                if (isFinishing() || isDestroyed() || gen != reloadGeneration) return;
                allApps.clear();
                allApps.addAll(loadedApps);
                loadFavoritesAndHidden();
                renderAppSections();
            });
        });
    }

    private void addAppToMap(PackageManager pm, Map<String, AppEntry> map, ResolveInfo ri, boolean isTv) {
        if (ri == null || ri.activityInfo == null) return;
        String pkg = ri.activityInfo.packageName;
        if (pkg == null || pkg.equals(getPackageName())) return;
        if (map.containsKey(pkg)) return;

        Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (launch == null) {
            launch = pm.getLaunchIntentForPackage(pkg);
        }
        if (launch == null) return;

        AppEntry entry = new AppEntry();
        entry.packageName = pkg;
        CharSequence lbl = ri.loadLabel(pm);
        entry.label = lbl != null ? lbl.toString() : pkg;
        entry.launchIntent = launch;
        entry.isTvApp = isTv;

        Resources appRes = null;
        try {
            appRes = pm.getResourcesForApplication(pkg);
        } catch (Exception ignored) {
        }

        // High-DPI (640dpi / DENSITY_XXXHIGH) banner extraction for 4K sharpness
        try {
            int bannerId = ri.activityInfo.banner != 0
                    ? ri.activityInfo.banner
                    : (ri.activityInfo.applicationInfo != null ? ri.activityInfo.applicationInfo.banner : 0);
            if (bannerId != 0 && appRes != null) {
                entry.banner = appRes.getDrawableForDensity(bannerId, DisplayMetrics.DENSITY_XXXHIGH, getTheme());
            }
            if (entry.banner == null) {
                entry.banner = ri.activityInfo.loadBanner(pm);
            }
            if (entry.banner == null) {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                entry.banner = ai.loadBanner(pm);
            }
            if (entry.banner instanceof BitmapDrawable) {
                ((BitmapDrawable) entry.banner).setFilterBitmap(true);
                ((BitmapDrawable) entry.banner).setAntiAlias(true);
            }
        } catch (Exception ignored) {
        }

        // High-DPI icon extraction
        try {
            int iconId = ri.activityInfo.getIconResource();
            if (iconId != 0 && appRes != null) {
                entry.icon = appRes.getDrawableForDensity(iconId, DisplayMetrics.DENSITY_XXXHIGH, getTheme());
            }
            if (entry.icon == null) {
                entry.icon = ri.loadIcon(pm);
            }
            if (entry.icon instanceof BitmapDrawable) {
                ((BitmapDrawable) entry.icon).setFilterBitmap(true);
                ((BitmapDrawable) entry.icon).setAntiAlias(true);
            }
        } catch (Exception ignored) {
        }

        map.put(pkg, entry);
    }

    private void loadFavoritesAndHidden() {
        hiddenPackages.clear();
        Set<String> savedHidden = prefs.getStringSet(KEY_HIDDEN_APPS, null);
        if (savedHidden != null) hiddenPackages.addAll(savedHidden);

        favoriteOrder.clear();
        String raw = prefs.getString(KEY_FAVORITES_ORDER, "");
        if (!TextUtils.isEmpty(raw)) {
            for (String pkg : raw.split(",")) {
                if (!TextUtils.isEmpty(pkg) && !favoriteOrder.contains(pkg)) {
                    favoriteOrder.add(pkg);
                }
            }
        } else {
            for (String hint : DEFAULT_FAVORITE_HINTS) {
                for (AppEntry app : allApps) {
                    if (app.packageName.equals(hint) && !hiddenPackages.contains(hint)) {
                        favoriteOrder.add(hint);
                        break;
                    }
                }
            }
            if (favoriteOrder.isEmpty()) {
                for (int i = 0; i < Math.min(6, allApps.size()); i++) {
                    favoriteOrder.add(allApps.get(i).packageName);
                }
            }
            saveFavorites();
        }

        if (!prefs.getBoolean(KEY_SENTINELTV_PINNED_V1, false)) {
            favoriteOrder.remove("com.gp.sitcomtv");
            boolean hasSentinelTv = false;
            for (AppEntry app : allApps) {
                if ("com.sentineltv.app".equals(app.packageName)) {
                    hasSentinelTv = true;
                    break;
                }
            }
            if (hasSentinelTv && !hiddenPackages.contains("com.sentineltv.app")) {
                favoriteOrder.remove("com.sentineltv.app");
                favoriteOrder.add(0, "com.sentineltv.app");
                saveFavorites();
                prefs.edit().putBoolean(KEY_SENTINELTV_PINNED_V1, true).apply();
            }
        }
    }

    private void saveFavorites() {
        prefs.edit()
                .putBoolean(KEY_FAVORITES_INIT, true)
                .putString(KEY_FAVORITES_ORDER, TextUtils.join(",", favoriteOrder))
                .apply();
    }

    private void saveHiddenApps() {
        prefs.edit()
                .putStringSet(KEY_HIDDEN_APPS, new HashSet<>(hiddenPackages))
                .apply();
    }

    private void showAppContextMenu(final AppEntry app) {
        final boolean isFav = favoriteOrder.contains(app.packageName);
        final int favIdx = favoriteOrder.indexOf(app.packageName);

        List<String> items = new ArrayList<>();
        items.add(isFav ? "Remover dos Favoritos" : "Adicionar aos Favoritos");
        if (isFav && favIdx > 0) {
            items.add("Mover para Esquerda nos Favoritos");
        }
        if (isFav && favIdx < favoriteOrder.size() - 1) {
            items.add("Mover para Direita nos Favoritos");
        }
        items.add("Ocultar aplicativo");
        items.add("Detalhes / Limpar Cache do App");

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(app.label)
                .setItems(items.toArray(new String[0]), (dialog, which) -> {
                    String action = items.get(which);
                    if (action.startsWith("Adicionar")) {
                        favoriteOrder.add(app.packageName);
                        saveFavorites();
                        renderAppSections();
                        Toast.makeText(this, "Adicionado aos Favoritos", Toast.LENGTH_SHORT).show();
                    } else if (action.startsWith("Remover")) {
                        favoriteOrder.remove(app.packageName);
                        saveFavorites();
                        renderAppSections();
                        Toast.makeText(this, "Removido dos Favoritos", Toast.LENGTH_SHORT).show();
                    } else if (action.startsWith("Mover para Esquerda")) {
                        Collections.swap(favoriteOrder, favIdx, favIdx - 1);
                        saveFavorites();
                        renderAppSections();
                    } else if (action.startsWith("Mover para Direita")) {
                        Collections.swap(favoriteOrder, favIdx, favIdx + 1);
                        saveFavorites();
                        renderAppSections();
                    } else if (action.startsWith("Ocultar")) {
                        hiddenPackages.add(app.packageName);
                        favoriteOrder.remove(app.packageName);
                        saveHiddenApps();
                        saveFavorites();
                        renderAppSections();
                        Toast.makeText(this, app.label + " ocultado (segure OK em Ajustes para restaurar)", Toast.LENGTH_SHORT).show();
                    } else if (action.startsWith("Detalhes")) {
                        try {
                            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                            intent.setData(Uri.parse("package:" + app.packageName));
                            startActivity(intent);
                        } catch (Exception e) {
                            Toast.makeText(this, "Não foi possível abrir detalhes", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    private void renderAppSections() {
        View currentFocus = getCurrentFocus();
        String focusedPackage = null;
        boolean focusedInFavorites = false;
        if (currentFocus != null && currentFocus.getTag() instanceof CardTag) {
            CardTag tag = (CardTag) currentFocus.getTag();
            focusedPackage = tag.packageName;
            focusedInFavorites = tag.isFeatured;
        }
        favoritesRow.removeAllViews();
        allAppsGrid.removeAllViews();
        firstFocusableCard = null;

        Map<String, AppEntry> byPkg = new HashMap<>();
        List<AppEntry> visibleApps = new ArrayList<>();
        for (AppEntry app : allApps) {
            if (!hiddenPackages.contains(app.packageName)) {
                visibleApps.add(app);
                byPkg.put(app.packageName, app);
            }
        }

        List<AppEntry> favs = new ArrayList<>();
        for (String pkg : favoriteOrder) {
            AppEntry app = byPkg.get(pkg);
            if (app != null) favs.add(app);
        }

        View firstFocusable = null;
        View restoreFocus = null;
        AppEntry firstEntry = null;
        AppEntry restoreEntry = null;

        if (favs.isEmpty()) {
            favSectionTitle.setVisibility(View.GONE);
            ((View) favoritesRow.getParent()).setVisibility(View.GONE);
        } else {
            favSectionTitle.setVisibility(View.VISIBLE);
            ((View) favoritesRow.getParent()).setVisibility(View.VISIBLE);
            for (AppEntry app : favs) {
                View item = buildAppCard(app, true);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(264), ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = dp(24);
                item.setLayoutParams(lp);
                favoritesRow.addView(item);
                if (focusedInFavorites && app.packageName.equals(focusedPackage)) {
                    restoreFocus = item;
                    restoreEntry = app;
                }
                if (firstFocusable == null) {
                    firstFocusable = item;
                    firstEntry = app;
                }
            }
        }

        allAppsSectionTitle.setText("TODOS OS APLICATIVOS  ·  " + visibleApps.size());

        int cols = 5;
        LinearLayout currentRow = null;
        for (int i = 0; i < visibleApps.size(); i++) {
            if (i % cols == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentRow.setClipChildren(false);
                currentRow.setClipToPadding(false);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.bottomMargin = dp(22);
                currentRow.setLayoutParams(rowLp);
                allAppsGrid.addView(currentRow);
            }

            AppEntry app = visibleApps.get(i);
            View item = buildAppCard(app, false);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cardLp.rightMargin = (i % cols == cols - 1) ? 0 : dp(18);
            item.setLayoutParams(cardLp);
            currentRow.addView(item);
            if (restoreFocus == null && app.packageName.equals(focusedPackage)) {
                restoreFocus = item;
                restoreEntry = app;
            }
            if (firstFocusable == null) {
                firstFocusable = item;
                firstEntry = app;
            }
        }

        if (currentRow != null && visibleApps.size() % cols != 0) {
            int missing = cols - (visibleApps.size() % cols);
            for (int m = 0; m < missing; m++) {
                View empty = new View(this);
                LinearLayout.LayoutParams emptyLp = new LinearLayout.LayoutParams(0, dp(102), 1f);
                emptyLp.rightMargin = (m == missing - 1) ? 0 : dp(18);
                empty.setLayoutParams(emptyLp);
                currentRow.addView(empty);
            }
        }

        if (firstFocusable == null) {
            TextView emptyState = new TextView(this);
            emptyState.setText("Nenhum aplicativo disponível");
            emptyState.setTextColor(Color.parseColor("#AAB5C8"));
            emptyState.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            emptyState.setGravity(Gravity.CENTER);
            emptyState.setPadding(0, dp(28), 0, dp(28));
            allAppsGrid.addView(emptyState);
        }

        firstFocusableCard = firstFocusable;
        if (firstFocusable != null) {
            AppEntry targetEntry = restoreEntry != null ? restoreEntry : firstEntry;
            if (targetEntry != null) updateHeroForApp(targetEntry);
            (restoreFocus != null ? restoreFocus : firstFocusable).requestFocus();
        }
    }

    private View buildAppCard(final AppEntry app, final boolean isFeatured) {
        final LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setFocusable(true);
        container.setClickable(true);
        container.setTag(new CardTag(app.packageName, isFeatured));
        container.setClipChildren(false);
        container.setClipToPadding(false);

        final FrameLayout card = new FrameLayout(this);
        final int cardHeight = isFeatured ? dp(148) : dp(102);
        final int cornerRadiusDp = isFeatured ? 18 : 16;
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, cardHeight);
        card.setLayoutParams(cardLp);
        card.setElevation(dp(3));
        card.setClipToOutline(true);
        card.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(cornerRadiusDp));
            }
        });

        final int accentColor = APP_GLOW_COLORS.containsKey(app.packageName)
                ? APP_GLOW_COLORS.get(app.packageName) : Color.parseColor("#63D8FF");
        if (Build.VERSION.SDK_INT >= 28) {
            card.setOutlineSpotShadowColor(accentColor);
            card.setOutlineAmbientShadowColor(Color.BLACK);
        }

        card.setBackground(makeRoundedBg(Color.parseColor("#0D1321"), Color.parseColor("#1AFFFFFF"), 1, cornerRadiusDp));

        if (app.banner != null) {
            ImageView bannerImg = new ImageView(this);
            Drawable bannerCopy = app.banner.getConstantState() != null
                    ? app.banner.getConstantState().newDrawable(getResources()).mutate()
                    : app.banner;
            if (bannerCopy instanceof BitmapDrawable) {
                ((BitmapDrawable) bannerCopy).setFilterBitmap(true);
                ((BitmapDrawable) bannerCopy).setAntiAlias(true);
            }
            bannerImg.setImageDrawable(bannerCopy);
            bannerImg.setScaleType(ImageView.ScaleType.FIT_XY);
            bannerImg.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            card.addView(bannerImg);
        } else {
            GradientDrawable fallbackBg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[]{Color.parseColor("#162033"), Color.parseColor("#0A0F1A")});
            fallbackBg.setCornerRadius(dp(cornerRadiusDp));
            fallbackBg.setStroke(dp(1), Color.parseColor("#1CFFFFFF"));
            card.setBackground(fallbackBg);

            int plateSize = isFeatured ? dp(82) : dp(62);
            View iconPlate = new View(this);
            iconPlate.setBackground(makeRoundedBg(Color.parseColor("#12FFFFFF"), Color.parseColor("#1AFFFFFF"), 1, 42));
            iconPlate.setLayoutParams(new FrameLayout.LayoutParams(plateSize, plateSize, Gravity.CENTER));
            card.addView(iconPlate);

            ImageView iconImg = new ImageView(this);
            if (app.icon != null) {
                Drawable iconCopy = app.icon.getConstantState() != null
                        ? app.icon.getConstantState().newDrawable(getResources()).mutate()
                        : app.icon;
                if (iconCopy instanceof BitmapDrawable) {
                    ((BitmapDrawable) iconCopy).setFilterBitmap(true);
                    ((BitmapDrawable) iconCopy).setAntiAlias(true);
                }
                iconImg.setImageDrawable(iconCopy);
            }
            iconImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int iconSize = isFeatured ? dp(56) : dp(42);
            FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER);
            iconImg.setLayoutParams(iconLp);
            card.addView(iconImg);
        }

        if (favoriteOrder.contains(app.packageName) && !isFeatured) {
            View favDot = new View(this);
            favDot.setBackground(makeRoundedBg(Color.parseColor("#FACC15"), Color.parseColor("#80000000"), 1, 6));
            FrameLayout.LayoutParams dotLp = new FrameLayout.LayoutParams(dp(8), dp(8), Gravity.TOP | Gravity.END);
            dotLp.topMargin = dp(8);
            dotLp.rightMargin = dp(8);
            favDot.setLayoutParams(dotLp);
            card.addView(favDot);
        }

        // tvOS top-edge specular glass sheen overlay (visible on focus)
        final View sheen = new View(this);
        sheen.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        GradientDrawable sheenBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#2AFFFFFF"), Color.parseColor("#06FFFFFF"), Color.TRANSPARENT});
        sheenBg.setCornerRadius(dp(cornerRadiusDp));
        sheen.setBackground(sheenBg);
        sheen.setAlpha(0f);
        card.addView(sheen);

        // Crisp tvOS white-tinted focus ring
        final View focusRing = new View(this);
        focusRing.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int brightRing = Color.rgb(
                Math.min(255, (Color.red(accentColor) + 255) / 2),
                Math.min(255, (Color.green(accentColor) + 255) / 2),
                Math.min(255, (Color.blue(accentColor) + 255) / 2));
        focusRing.setBackground(makeRoundedBg(Color.TRANSPARENT, brightRing, 2, cornerRadiusDp));
        focusRing.setAlpha(0f);
        card.addView(focusRing);

        container.addView(card);

        final TextView label = new TextView(this);
        label.setText(app.label);
        label.setTextColor(isFeatured ? Color.parseColor("#FFFFFF") : Color.parseColor("#7C8AA3"));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, isFeatured ? 13 : 12);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER_HORIZONTAL);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (isFeatured) {
            label.setAlpha(0f);
            label.setTranslationY(-dp(4));
        }
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(isFeatured ? 10 : 8);
        label.setLayoutParams(labelLp);
        container.addView(label);

        final DecelerateInterpolator focusInterp = new DecelerateInterpolator();
        final float targetScale = isFeatured ? 1.07f : 1.055f;

        container.setOnFocusChangeListener((v, hasFocus) -> {
            card.animate().cancel();
            label.animate().cancel();
            sheen.animate().cancel();
            container.setTranslationZ(hasFocus ? dp(isFeatured ? 14 : 12) : 0f);
            card.setElevation(hasFocus ? dp(isFeatured ? 16 : 12) : dp(3));

            if (hasFocus) {
                focusRing.setAlpha(1f);
                sheen.animate().alpha(1f).setDuration(130).start();
                card.animate()
                        .scaleX(targetScale)
                        .scaleY(targetScale)
                        .setDuration(130)
                        .setInterpolator(focusInterp)
                        .start();
                if (isFeatured) {
                    label.animate().alpha(1f).translationY(0f).setDuration(130).setInterpolator(focusInterp).start();
                    if (favoritesScrollView != null) {
                        int targetX = v.getLeft() - (favoritesScrollView.getWidth() - v.getWidth()) / 2;
                        favoritesScrollView.smoothScrollTo(Math.max(0, targetX), 0);
                    }
                } else {
                    label.setTextColor(Color.parseColor("#FFFFFF"));
                }
                updateHeroForApp(app);
                updateAmbientGlow(app.packageName);
            } else {
                focusRing.setAlpha(0f);
                sheen.animate().alpha(0f).setDuration(110).start();
                card.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(110)
                        .setInterpolator(focusInterp)
                        .start();
                if (isFeatured) {
                    label.animate().alpha(0f).translationY(-dp(4)).setDuration(100).start();
                } else {
                    label.setTextColor(Color.parseColor("#7C8AA3"));
                }
            }
        });

        container.setOnClickListener(v -> {
            try {
                startActivity(app.launchIntent);
            } catch (Exception e) {
                Toast.makeText(this, "Erro ao abrir " + app.label, Toast.LENGTH_SHORT).show();
            }
        });

        container.setOnLongClickListener(v -> {
            showAppContextMenu(app);
            return true;
        });

        container.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_MENU) {
                showAppContextMenu(app);
                return true;
            }
            return false;
        });

        return container;
    }

    private GradientDrawable makeRoundedBg(int fillColor, int strokeColor, int strokeDp, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) gd.setStroke(dp(strokeDp), strokeColor);
        return gd;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
