package id.b860h.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    private LauncherView mView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        mView = new LauncherView(this);
        setContentView(mView);
    }

    @Override
    protected void onResume() {
        super.onResume();
        mView.reloadApps();
        mView.requestFocus();
        mView.applyImmersive();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            mView.applyImmersive();
        }
    }

    @Override
    public void onBackPressed() {
        mView.handleBack();
    }

    static class App {
        final ComponentName component;
        final String label;
        final Bitmap icon;
        Bitmap banner;
        final int color;
        final ResolveInfo info;

        App(ComponentName component, String label, Bitmap icon, ResolveInfo info, int color) {
            this.component = component;
            this.label = label;
            this.icon = icon;
            this.info = info;
            this.color = color;
        }
    }

    static class LauncherView extends View {
        private static final int ICON_SIZE = 144;
        private static final int MAX_DOCK = 6;
        private static final long ANIM_MS = 190L;
        private static final long WALLPAPER_INTERVAL_MS = 30000L;
        private static final long WALLPAPER_FADE_MS = 1500L;
        private static final String PREFS_NAME = "launcher_prefs";
        private static final String KEY_HOME_APPS = "home_packages";
        private static final String[] PREFERRED_DOCK = {
                "com.google.android.youtube.tv",
                "com.netflix.mediaclient",
                "com.vidio.android.tv",
                "com.vuclip.viu.tv",
                "in.startv.hotstar.dplus.tv",
                "com.liskovsoft.videomanager",
                "com.iptv.sbotv",
                "com.itv.android.iptv.tvclient",
                "com.mxtech.videoplayer.ad",
                "com.ktcp.osvideo",
                "com.android.chrome",
                "com.android.tv.settings"
        };

        private final PackageManager mPm;
        private final Handler mHandler = new Handler(Looper.getMainLooper());
        private final Map<String, Bitmap> mIconCache = new HashMap<String, Bitmap>();
        private final Map<String, Bitmap> mBannerCache = new HashMap<String, Bitmap>();
        private final List<App> mApps = new ArrayList<App>();
        private final List<App> mDock = new ArrayList<App>();
        private final Locale mIdLocale = new Locale("id", "ID");
        private final SimpleDateFormat mTimeFormat = new SimpleDateFormat("HH:mm", mIdLocale);
        private final SimpleDateFormat mDateFormat = new SimpleDateFormat("EEEE, d MMMM", mIdLocale);

        private final Paint mBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final List<String> mWallpaperAssets = new ArrayList<String>();
        private Bitmap mWallpaper;
        private Bitmap mWallpaperBlur;
        private Bitmap mNextWallpaper;
        private Bitmap mNextWallpaperBlur;
        private int mWallpaperIndex;
        private long mWallpaperFadeStart;
        private final Paint mGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mDockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mDockStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mTilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mTileStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint mHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mHighlightStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mPanelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mPanelStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mGridHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mGridHighlightStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mGlyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint mClockPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint mDatePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint mTitlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint mHintPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint mDockLabelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint mGridTitlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint mGridLabelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);

        private int mDockIndex;
        private float mAnimFrom;
        private float mAnimTo;
        private long mAnimStart;
        private boolean mShowGrid;
        private boolean mEditHome;
        private int mGridIndex;
        private final List<RectF> mDockRects = new ArrayList<RectF>();
        private final List<RectF> mGridRects = new ArrayList<RectF>();
        private final List<Integer> mGridApps = new ArrayList<Integer>();
        private final RectF mAppsButtonRect = new RectF();
        private final RectF mSettingsButtonRect = new RectF();
        private final RectF mClearButtonRect = new RectF();
        private final RectF mRamRect = new RectF();
        private final RectF mWifiButtonRect = new RectF();
        private final RectF mPowerButtonRect = new RectF();
        private final RectF mEditHomeButtonRect = new RectF();
        private float mRamAvailGb;
        private float mRamTotalGb = 2f;
        private String mWifiLabel = "Wi-Fi";
        private boolean mWifiConnected;
        private int mHoverHeader;
        private int mPressMode;
        private long mLastClickAt = -1000L;
        private boolean mLongPressFired;
        private boolean mKeyLongFired;
        private float mDownX;
        private float mDownY;

        private final Runnable mLongPressRunnable = new Runnable() {
            @Override
            public void run() {
                App app = appAt(mDownX, mDownY);
                if (app != null) {
                    mLongPressFired = true;
                    mPressMode = 0;
                    showAppMenu(app);
                }
            }
        };

        private final Runnable mClockTick = new Runnable() {
            @Override
            public void run() {
                updateStatus();
                invalidate();
                mHandler.postDelayed(this, 5000L);
            }
        };

        private final Runnable mWallpaperTick = new Runnable() {
            @Override
            public void run() {
                advanceWallpaper();
                mHandler.postDelayed(this, WALLPAPER_INTERVAL_MS);
            }
        };

        private static Bitmap makeWallpaperBlur(Bitmap src) {
            if (src == null) {
                return null;
            }
            final int bw = 64;
            final int bh = 36;
            Bitmap small = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(small);
            Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
            float scale = Math.max((float) bw / src.getWidth(), (float) bh / src.getHeight());
            float dw = src.getWidth() * scale;
            float dh = src.getHeight() * scale;
            canvas.drawBitmap(src, null, new RectF((bw - dw) * 0.5f, (bh - dh) * 0.5f,
                    (bw + dw) * 0.5f, (bh + dh) * 0.5f), paint);
            return small;
        }

        private static Bitmap decodeWallpaper(Context context, String assetName) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            options.inSampleSize = 2;
            try (InputStream in = context.getAssets().open(assetName)) {
                return BitmapFactory.decodeStream(in, null, options);
            } catch (Throwable ignored) {
                return null;
            }
        }

        LauncherView(Context context) {
            super(context);
            mPm = context.getPackageManager();
            setFocusable(true);
            setFocusableInTouchMode(true);
            setBackgroundColor(0xFF050608);
            try {
                String[] names = context.getAssets().list("wallpapers");
                if (names != null) {
                    Arrays.sort(names);
                    for (String name : names) {
                        String lower = name.toLowerCase();
                        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                                || lower.endsWith(".png") || lower.endsWith(".webp")) {
                            mWallpaperAssets.add("wallpapers/" + name);
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Fall back to the single built-in wallpaper below.
            }
            if (!mWallpaperAssets.isEmpty()) {
                mWallpaperIndex = 0;
                mWallpaper = decodeWallpaper(context, mWallpaperAssets.get(0));
            }
            if (mWallpaper == null) {
                try {
                    mWallpaper = BitmapFactory.decodeStream(context.getAssets().open("wallpaper.jpg"));
                } catch (Exception ignored) {
                    // Fallback to the solid gradient background.
                }
            }
            mWallpaperBlur = makeWallpaperBlur(mWallpaper);
            mTileStrokePaint.setStyle(Paint.Style.STROKE);
            mDockStrokePaint.setStyle(Paint.Style.STROKE);
            mHighlightStrokePaint.setStyle(Paint.Style.STROKE);
            mPanelStrokePaint.setStyle(Paint.Style.STROKE);
            mGridHighlightStrokePaint.setStyle(Paint.Style.STROKE);
            mClockPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            mClockPaint.setFakeBoldText(true);
            mDatePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            mTitlePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            mHintPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            mDockLabelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            mGridTitlePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            mGridLabelPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            mGlyphPaint.setStrokeCap(Paint.Cap.ROUND);
            mGlyphPaint.setStrokeJoin(Paint.Join.ROUND);
        }

        private static boolean validSsid(String ssid) {
            return ssid != null && ssid.length() > 0 && !ssid.contains("<unknown") && !"0x".equals(ssid);
        }

        private static String stripQuotes(String ssid) {
            if (ssid.length() >= 2 && ssid.startsWith("\"") && ssid.endsWith("\"")) {
                return ssid.substring(1, ssid.length() - 1);
            }
            return ssid;
        }

        void updateStatus() {
            ActivityManager am = (ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                mRamAvailGb = mi.availMem / (1024f * 1024f * 1024f);
                float totalGb = mi.totalMem / (1024f * 1024f * 1024f);
                mRamTotalGb = Math.max(1f, Math.round(totalGb));
            }
            String ssid = null;
            try {
                WifiManager wm = (WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    WifiInfo info = wm.getConnectionInfo();
                    if (info != null) {
                        ssid = info.getSSID();
                    }
                }
            } catch (Throwable ignored) {
            }
            if (!validSsid(ssid)) {
                try {
                    ConnectivityManager cm = (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
                    NetworkInfo ni = cm == null ? null : cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
                    if (ni != null && ni.isConnected()) {
                        String extra = ni.getExtraInfo();
                        if (validSsid(extra)) {
                            ssid = extra;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            if (validSsid(ssid)) {
                mWifiLabel = stripQuotes(ssid);
                mWifiConnected = true;
            } else {
                mWifiLabel = "Wi-Fi";
                mWifiConnected = false;
            }
        }

        void applyImmersive() {
            if (!(getContext() instanceof Activity)) {
                return;
            }
            View decor = ((Activity) getContext()).getWindow().getDecorView();
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            updateStatus();
            mHandler.post(mClockTick);
            mHandler.removeCallbacks(mWallpaperTick);
            mHandler.postDelayed(mWallpaperTick, WALLPAPER_INTERVAL_MS);
            applyImmersive();
        }

        @Override
        protected void onDetachedFromWindow() {
            mHandler.removeCallbacks(mClockTick);
            mHandler.removeCallbacks(mWallpaperTick);
            super.onDetachedFromWindow();
        }

        private void advanceWallpaper() {
            int count = mWallpaperAssets.size();
            if (count < 2) {
                return;
            }
            int nextIndex = (mWallpaperIndex + 1) % count;
            Bitmap next = decodeWallpaper(getContext(), mWallpaperAssets.get(nextIndex));
            if (next == null) {
                return;
            }
            mWallpaperIndex = nextIndex;
            mNextWallpaper = next;
            mNextWallpaperBlur = makeWallpaperBlur(next);
            mWallpaperFadeStart = SystemClock.uptimeMillis();
            invalidate();
        }

        void reloadApps() {
            updateStatus();
            LinkedHashMap<String, App> byKey = new LinkedHashMap<String, App>();
            addAppsForCategory(byKey, Intent.CATEGORY_LAUNCHER);
            addAppsForCategory(byKey, Intent.CATEGORY_LEANBACK_LAUNCHER);

            ArrayList<App> apps = new ArrayList<App>(byKey.values());
            Collections.sort(apps, new Comparator<App>() {
                @Override
                public int compare(App a, App b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });

            String oldDockPackage = null;
            String oldGridPackage = null;
            if (mDockIndex >= 0 && mDockIndex < mDock.size()) {
                oldDockPackage = mDock.get(mDockIndex).component.getPackageName();
            }
            if (mGridIndex >= 0 && mGridIndex < mApps.size()) {
                oldGridPackage = mApps.get(mGridIndex).component.getPackageName();
            }

            mApps.clear();
            mApps.addAll(apps);
            mDock.clear();

            List<String> savedDock = getSavedDockPackages();
            if (savedDock != null) {
                for (int i = 0; i < savedDock.size() && mDock.size() < MAX_DOCK; i++) {
                    App app = findAppByPackage(apps, savedDock.get(i));
                    if (app != null && !mDock.contains(app)) {
                        mDock.add(app);
                    }
                }
            } else {
                for (int i = 0; i < PREFERRED_DOCK.length && mDock.size() < MAX_DOCK; i++) {
                    App app = findAppByPackage(apps, PREFERRED_DOCK[i]);
                    if (app != null && !mDock.contains(app)) {
                        mDock.add(app);
                    }
                }
                for (int i = 0; i < apps.size() && mDock.size() < MAX_DOCK; i++) {
                    App app = apps.get(i);
                    if (!mDock.contains(app)) {
                        mDock.add(app);
                    }
                }
            }

            int newDockIndex = 0;
            if (oldDockPackage != null) {
                for (int i = 0; i < mDock.size(); i++) {
                    if (oldDockPackage.equals(mDock.get(i).component.getPackageName())) {
                        newDockIndex = i;
                        break;
                    }
                }
            }
            mDockIndex = newDockIndex;
            mAnimFrom = mDockIndex;
            mAnimTo = mDockIndex;
            mAnimStart = 0L;
            loadDockBanners();

            mGridIndex = 0;
            if (oldGridPackage != null) {
                for (int i = 0; i < mApps.size(); i++) {
                    if (oldGridPackage.equals(mApps.get(i).component.getPackageName())) {
                        mGridIndex = i;
                        break;
                    }
                }
            }
            invalidate();
        }

        private void addAppsForCategory(Map<String, App> out, String category) {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(category);
            List<ResolveInfo> found = mPm.queryIntentActivities(intent, 0);
            if (found == null) {
                return;
            }
            for (int i = 0; i < found.size(); i++) {
                ResolveInfo info = found.get(i);
                ActivityInfo ai = info.activityInfo;
                if (ai == null || getContext().getPackageName().equals(ai.packageName)) {
                    continue;
                }
                String key = ai.packageName;
                if (out.containsKey(key)) {
                    continue;
                }
                ComponentName component = new ComponentName(ai.packageName, ai.name);
                CharSequence rawLabel = info.loadLabel(mPm);
                String label = rawLabel == null ? ai.packageName : rawLabel.toString().trim();
                if (label.length() == 0) {
                    label = ai.packageName;
                }
                Bitmap icon = mIconCache.get(key);
                if (icon == null) {
                    icon = loadIcon(info);
                    mIconCache.put(key, icon);
                }
                int color = accentColor(averageColor(icon));
                out.put(key, new App(component, label, icon, info, color));
            }
        }

        private List<String> getSavedDockPackages() {
            SharedPreferences prefs = getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            if (!prefs.contains(KEY_HOME_APPS)) {
                return null;
            }
            String raw = prefs.getString(KEY_HOME_APPS, "");
            ArrayList<String> out = new ArrayList<String>();
            if (raw.length() > 0) {
                String[] parts = raw.split("\n");
                for (int i = 0; i < parts.length && out.size() < MAX_DOCK; i++) {
                    if (parts[i].length() > 0) {
                        out.add(parts[i]);
                    }
                }
            }
            return out;
        }

        private void saveDockPackages() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < mDock.size(); i++) {
                if (i > 0) {
                    sb.append('\n');
                }
                sb.append(mDock.get(i).component.getPackageName());
            }
            getContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_HOME_APPS, sb.toString()).apply();
        }

        private boolean isHomeApp(String packageName) {
            for (int i = 0; i < mDock.size(); i++) {
                if (packageName.equals(mDock.get(i).component.getPackageName())) {
                    return true;
                }
            }
            return false;
        }

        private void toggleHomeApp(int appIndex) {
            if (appIndex < 0 || appIndex >= mApps.size()) {
                return;
            }
            App app = mApps.get(appIndex);
            String packageName = app.component.getPackageName();
            int found = -1;
            for (int i = 0; i < mDock.size(); i++) {
                if (packageName.equals(mDock.get(i).component.getPackageName())) {
                    found = i;
                    break;
                }
            }
            if (found >= 0) {
                mDock.remove(found);
            } else {
                if (mDock.size() >= MAX_DOCK) {
                    Toast.makeText(getContext(), "Maksimal 6 aplikasi di Home", Toast.LENGTH_SHORT).show();
                    return;
                }
                mDock.add(app);
                ensureBanner(app);
            }
            saveDockPackages();
            if (mDockIndex >= mDock.size()) {
                mDockIndex = Math.max(0, mDock.size() - 1);
            }
            mAnimFrom = mDockIndex;
            mAnimTo = mDockIndex;
            mAnimStart = 0L;
            invalidate();
        }

        private void closeGrid() {
            mShowGrid = false;
            mEditHome = false;
            mHoverHeader = 0;
            invalidate();
        }

        private App findAppByPackage(List<App> apps, String packageName) {
            for (int i = 0; i < apps.size(); i++) {
                if (packageName.equals(apps.get(i).component.getPackageName())) {
                    return apps.get(i);
                }
            }
            return null;
        }

        private Bitmap loadIcon(ResolveInfo info) {
            Bitmap bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888);
            try {
                Drawable drawable = info.loadIcon(mPm);
                if (drawable != null) {
                    drawable.setBounds(0, 0, ICON_SIZE, ICON_SIZE);
                    drawable.draw(new Canvas(bitmap));
                }
            } catch (Throwable ignored) {
                // A broken app icon must never take Home down.
            }
            return bitmap;
        }

        private void loadDockBanners() {
            mBannerCache.clear();
            for (int i = 0; i < mDock.size(); i++) {
                ensureBanner(mDock.get(i));
            }
        }

        private void ensureBanner(App app) {
            if (app == null || app.banner != null) {
                return;
            }
            String key = app.component.getPackageName();
            if (mBannerCache.containsKey(key)) {
                app.banner = mBannerCache.get(key);
                return;
            }
            Bitmap banner = loadBanner(app.info);
            mBannerCache.put(key, banner);
            app.banner = banner;
        }

        private Bitmap loadBanner(ResolveInfo info) {
            try {
                if (info == null || info.activityInfo == null) {
                    return null;
                }
                Drawable drawable = info.activityInfo.loadBanner(mPm);
                if (drawable == null) {
                    return null;
                }
                int iw = drawable.getIntrinsicWidth();
                int ih = drawable.getIntrinsicHeight();
                if (iw <= 0 || ih <= 0) {
                    iw = 640;
                    ih = 360;
                }
                float scale = Math.min(384f / iw, 216f / ih);
                int bw = Math.max(1, Math.round(iw * scale));
                int bh = Math.max(1, Math.round(ih * scale));
                Bitmap bitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                drawable.setBounds(0, 0, bw, bh);
                drawable.draw(new Canvas(bitmap));
                return bitmap;
            } catch (Throwable ignored) {
                return null;
            }
        }

        private static int averageColor(Bitmap bitmap) {
            if (bitmap == null) {
                return 0xFF4C7DFF;
            }
            long r = 0;
            long g = 0;
            long b = 0;
            long weight = 0;
            for (int y = 2; y < bitmap.getHeight(); y += 5) {
                for (int x = 2; x < bitmap.getWidth(); x += 5) {
                    int pixel = bitmap.getPixel(x, y);
                    int alpha = Color.alpha(pixel);
                    if (alpha < 48) {
                        continue;
                    }
                    r += (long) Color.red(pixel) * alpha;
                    g += (long) Color.green(pixel) * alpha;
                    b += (long) Color.blue(pixel) * alpha;
                    weight += alpha;
                }
            }
            if (weight == 0) {
                return 0xFF4C7DFF;
            }
            return Color.rgb((int) (r / weight), (int) (g / weight), (int) (b / weight));
        }

        private static int accentColor(int color) {
            float[] hsv = new float[3];
            Color.colorToHSV(color, hsv);
            hsv[1] = Math.max(hsv[1], 0.42f);
            hsv[2] = Math.max(hsv[2], 0.72f);
            return Color.HSVToColor(hsv);
        }

        private static int blend(int from, int to, float amount) {
            float inv = 1f - amount;
            return Color.argb(
                    Math.round(Color.alpha(from) * inv + Color.alpha(to) * amount),
                    Math.round(Color.red(from) * inv + Color.red(to) * amount),
                    Math.round(Color.green(from) * inv + Color.green(to) * amount),
                    Math.round(Color.blue(from) * inv + Color.blue(to) * amount));
        }

        private static int withAlpha(int color, int alpha) {
            return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
        }

        private float highlightPosition() {
            long elapsed = SystemClock.uptimeMillis() - mAnimStart;
            if (mAnimStart == 0L || elapsed >= ANIM_MS) {
                mAnimFrom = mDockIndex;
                mAnimTo = mDockIndex;
                return mDockIndex;
            }
            float t = Math.max(0f, elapsed / (float) ANIM_MS);
            t = 1f - (1f - t) * (1f - t) * (1f - t);
            return mAnimFrom + (mAnimTo - mAnimFrom) * t;
        }

        private void moveDock(int delta) {
            if (mDock.isEmpty()) {
                return;
            }
            int next = mDockIndex + delta;
            if (next < 0) {
                next = 0;
            }
            if (next >= mDock.size()) {
                next = mDock.size() - 1;
            }
            if (next == mDockIndex) {
                return;
            }
            mAnimFrom = highlightPosition();
            mDockIndex = next;
            mAnimTo = next;
            mAnimStart = SystemClock.uptimeMillis();
            invalidate();
        }

        private void openGridFromDock() {
            if (mApps.isEmpty()) {
                return;
            }
            mGridIndex = 0;
            if (mDockIndex >= 0 && mDockIndex < mDock.size()) {
                ComponentName selected = mDock.get(mDockIndex).component;
                for (int i = 0; i < mApps.size(); i++) {
                    if (mApps.get(i).component.equals(selected)) {
                        mGridIndex = i;
                        break;
                    }
                }
            }
            mShowGrid = true;
            mEditHome = false;
            invalidate();
        }

        boolean handleBack() {
            if (mShowGrid) {
                closeGrid();
            }
            return mShowGrid;
        }

        private void launchApp(App app) {
            if (app == null) {
                return;
            }
            mShowGrid = false;
            try {
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.setComponent(app.component);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                getContext().startActivity(intent);
            } catch (Throwable error) {
                try {
                    Intent fallback = mPm.getLaunchIntentForPackage(app.component.getPackageName());
                    if (fallback != null) {
                        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        getContext().startActivity(fallback);
                    } else {
                        throw error;
                    }
                } catch (Throwable failed) {
                    Toast.makeText(getContext(), "Tidak bisa membuka " + app.label, Toast.LENGTH_SHORT).show();
                }
            }
            invalidate();
        }

        private void launchFocused() {
            if (mDock.isEmpty()) {
                return;
            }
            if (mShowGrid) {
                if (mEditHome) {
                    toggleHomeApp(mGridIndex);
                } else if (mGridIndex >= 0 && mGridIndex < mApps.size()) {
                    launchApp(mApps.get(mGridIndex));
                }
            } else if (mDockIndex >= 0 && mDockIndex < mDock.size()) {
                launchApp(mDock.get(mDockIndex));
            }
        }

        private void moveGrid(int dx, int dy) {
            if (mApps.isEmpty()) {
                return;
            }
            int columns = 6;
            int rows = (mApps.size() + columns - 1) / columns;
            int index = Math.max(0, Math.min(mApps.size() - 1, mGridIndex));
            int row = index / columns;
            int col = index % columns;
            int nextRow = row + dy;
            if (dy < 0 && nextRow < 0) {
                closeGrid();
                return;
            }
            if (nextRow < 0) {
                nextRow = 0;
            }
            if (nextRow >= rows) {
                nextRow = rows - 1;
            }
            int nextCol = col + dx;
            if (nextCol < 0) {
                nextCol = 0;
            }
            if (nextCol >= columns) {
                nextCol = columns - 1;
            }
            int next = nextRow * columns + nextCol;
            if (next >= mApps.size()) {
                next = mApps.size() - 1;
            }
            if (next != mGridIndex) {
                mGridIndex = next;
                invalidate();
            }
        }

        private int hitDock(float x, float y) {
            for (int i = 0; i < mDockRects.size() && i < mDock.size(); i++) {
                if (mDockRects.get(i).contains(x, y)) {
                    return i;
                }
            }
            return -1;
        }

        private int hitGrid(float x, float y) {
            for (int i = 0; i < mGridRects.size() && i < mGridApps.size(); i++) {
                if (mGridRects.get(i).contains(x, y)) {
                    return mGridApps.get(i);
                }
            }
            return -1;
        }

        private App appAt(float x, float y) {
            if (mShowGrid) {
                int index = hitGrid(x, y);
                if (index >= 0 && index < mApps.size()) {
                    return mApps.get(index);
                }
            } else {
                int index = hitDock(x, y);
                if (index >= 0 && index < mDock.size()) {
                    return mDock.get(index);
                }
            }
            return null;
        }

        private App focusedApp() {
            if (mShowGrid) {
                if (mGridIndex >= 0 && mGridIndex < mApps.size()) {
                    return mApps.get(mGridIndex);
                }
            } else if (mDockIndex >= 0 && mDockIndex < mDock.size()) {
                return mDock.get(mDockIndex);
            }
            return null;
        }

        private static boolean safePackageName(String packageName) {
            return packageName != null && packageName.matches("[A-Za-z0-9_.]+");
        }

        private void showAppMenu(final App app) {
            if (app == null) {
                return;
            }
            final String[] options = {"Buka", "Info aplikasi", "Hentikan paksa", "Bersihkan cache", "Uninstall"};
            AlertDialog dialog = new AlertDialog.Builder(getContext())
                    .setTitle(app.label)
                    .setItems(options, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int which) {
                            String pkg = app.component.getPackageName();
                            if (which == 0) {
                                launchApp(app);
                            } else if (which == 1) {
                                openAppInfo(pkg);
                            } else if (which == 2) {
                                runRootCommand("am force-stop " + pkg, "Aplikasi dihentikan");
                            } else if (which == 3) {
                                if (!safePackageName(pkg)) {
                                    return;
                                }
                                runRootCommand("rm -rf /data/data/" + pkg + "/cache/* /data/data/"
                                                + pkg + "/code_cache/* /sdcard/Android/data/" + pkg
                                                + "/cache/* 2>/dev/null",
                                        "Cache dibersihkan");
                            } else if (which == 4) {
                                openUninstall(pkg);
                            }
                        }
                    })
                    .create();
            dialog.show();
        }

        private void openAppInfo(String packageName) {
            try {
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + packageName));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(intent);
            } catch (Throwable error) {
                Toast.makeText(getContext(), "Info aplikasi tidak tersedia", Toast.LENGTH_SHORT).show();
            }
        }

        private void openUninstall(String packageName) {
            try {
                Intent intent = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + packageName));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(intent);
            } catch (Throwable error) {
                Toast.makeText(getContext(), "Uninstall tidak tersedia", Toast.LENGTH_SHORT).show();
            }
        }

        private void runRootCommand(final String command, final String successMessage) {
            runRootCommand(command, successMessage, null);
        }

        private void runRootCommand(final String command, final String successMessage,
                final String fallbackMessage) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    boolean ok = false;
                    try {
                        Process process = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
                        ok = process.waitFor() == 0;
                    } catch (Throwable ignored) {
                    }
                    final boolean success = ok;
                    mHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (success) {
                                Toast.makeText(getContext(), successMessage, Toast.LENGTH_SHORT).show();
                            } else if (fallbackMessage != null) {
                                Toast.makeText(getContext(), fallbackMessage, Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(getContext(), successMessage + " gagal", Toast.LENGTH_SHORT).show();
                            }
                            updateStatus();
                            invalidate();
                        }
                    });
                }
            }, "root-cmd").start();
        }

        private void focusDock(int index) {
            if (index < 0 || index >= mDock.size() || index == mDockIndex) {
                return;
            }
            mDockIndex = index;
            mAnimFrom = index;
            mAnimTo = index;
            mAnimStart = 0L;
            invalidate();
        }

        private int hitHeader(float x, float y) {
            if (mShowGrid && mEditHomeButtonRect.contains(x, y)) {
                return 5;
            }
            if (mSettingsButtonRect.contains(x, y)) {
                return 2;
            }
            if (mAppsButtonRect.contains(x, y)) {
                return 1;
            }
            if (mClearButtonRect.contains(x, y)) {
                return 3;
            }
            if (mWifiButtonRect.contains(x, y)) {
                return 4;
            }
            if (mPowerButtonRect.contains(x, y)) {
                return 6;
            }
            return 0;
        }

        private void triggerClick(float x, float y) {
            long now = SystemClock.uptimeMillis();
            if (now - mLastClickAt < 350L) {
                return;
            }
            mLastClickAt = now;
            int header = hitHeader(x, y);
            if (header == 6) {
                showPowerMenu();
                return;
            }
            if (header == 3) {
                clearBackgroundApps();
                return;
            }
            if (header == 4) {
                launchWifiSettings();
                return;
            }
            if (header == 2) {
                launchSettings();
                return;
            }
            if (header == 5) {
                mEditHome = !mEditHome;
                invalidate();
                return;
            }
            if (header == 1) {
                if (mShowGrid) {
                    closeGrid();
                } else {
                    openGridFromDock();
                }
                return;
            }
            if (mShowGrid) {
                int app = hitGrid(x, y);
                if (app >= 0 && app < mApps.size()) {
                    mGridIndex = app;
                    if (mEditHome) {
                        toggleHomeApp(app);
                    } else {
                        launchApp(mApps.get(app));
                    }
                }
            } else {
                int dock = hitDock(x, y);
                if (dock >= 0 && dock < mDock.size()) {
                    mDockIndex = dock;
                    launchApp(mDock.get(dock));
                }
            }
        }

        private void handlePointerMove(float x, float y) {
            int header = hitHeader(x, y);
            if (header != mHoverHeader) {
                mHoverHeader = header;
                invalidate();
            }
            if (header != 0) {
                return;
            }
            if (mShowGrid) {
                int app = hitGrid(x, y);
                if (app >= 0 && app < mApps.size() && app != mGridIndex) {
                    mGridIndex = app;
                    invalidate();
                }
            } else {
                focusDock(hitDock(x, y));
            }
        }

        @Override
        public boolean onGenericMotionEvent(MotionEvent event) {
            if ((event.getSource() & InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
                int action = event.getAction();
                if (action == MotionEvent.ACTION_HOVER_MOVE || action == MotionEvent.ACTION_HOVER_ENTER) {
                    handlePointerMove(event.getX(), event.getY());
                    return true;
                }
                if ((action == MotionEvent.ACTION_BUTTON_PRESS || action == MotionEvent.ACTION_BUTTON_RELEASE)
                        && event.getActionButton() == MotionEvent.BUTTON_PRIMARY) {
                    triggerClick(event.getX(), event.getY());
                    return true;
                }
                if (action == MotionEvent.ACTION_BUTTON_PRESS
                        && event.getActionButton() == MotionEvent.BUTTON_SECONDARY) {
                    App app = appAt(event.getX(), event.getY());
                    if (app != null) {
                        showAppMenu(app);
                    }
                    return true;
                }
                if (action == MotionEvent.ACTION_SCROLL) {
                    float scroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL);
                    if (scroll != 0f) {
                        if (mShowGrid) {
                            moveGrid(0, scroll < 0f ? 1 : -1);
                        } else {
                            moveDock(scroll < 0f ? 1 : -1);
                        }
                    }
                    return true;
                }
            }
            return super.onGenericMotionEvent(event);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mPressMode = 1;
                    mLongPressFired = false;
                    mDownX = x;
                    mDownY = y;
                    mHandler.removeCallbacks(mLongPressRunnable);
                    mHandler.postDelayed(mLongPressRunnable, 550L);
                    handlePointerMove(x, y);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(x - mDownX) > 24f || Math.abs(y - mDownY) > 24f) {
                        mHandler.removeCallbacks(mLongPressRunnable);
                    }
                    handlePointerMove(x, y);
                    return true;
                case MotionEvent.ACTION_UP:
                    mHandler.removeCallbacks(mLongPressRunnable);
                    boolean wasLong = mLongPressFired;
                    mLongPressFired = false;
                    boolean pressed = mPressMode != 0;
                    mPressMode = 0;
                    if (pressed && !wasLong) {
                        triggerClick(x, y);
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    mHandler.removeCallbacks(mLongPressRunnable);
                    mLongPressFired = false;
                    mPressMode = 0;
                    return true;
                default:
                    return true;
            }
        }

        @Override
        public boolean onKeyDown(int keyCode, KeyEvent event) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    if (mShowGrid) {
                        moveGrid(-1, 0);
                    } else {
                        moveDock(-1);
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (mShowGrid) {
                        moveGrid(1, 0);
                    } else {
                        moveDock(1);
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    if (mShowGrid) {
                        moveGrid(0, -1);
                    } else {
                        openGridFromDock();
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    if (mShowGrid) {
                        moveGrid(0, 1);
                    } else {
                        openGridFromDock();
                    }
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_BUTTON_A:
                case KeyEvent.KEYCODE_SPACE:
                    if (event.getRepeatCount() == 0) {
                        mKeyLongFired = false;
                        event.startTracking();
                    } else if (!mKeyLongFired) {
                        App app = focusedApp();
                        if (app != null) {
                            mKeyLongFired = true;
                            showAppMenu(app);
                        }
                    }
                    return true;
                case KeyEvent.KEYCODE_MENU:
                    launchSettings();
                    return true;
                case KeyEvent.KEYCODE_ESCAPE:
                    if (mShowGrid) {
                        closeGrid();
                    }
                    return true;
                default:
                    return super.onKeyDown(keyCode, event);
            }
        }

        @Override
        public boolean onKeyLongPress(int keyCode, KeyEvent event) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_BUTTON_A:
                case KeyEvent.KEYCODE_SPACE:
                    App app = focusedApp();
                    if (app != null) {
                        mKeyLongFired = true;
                        showAppMenu(app);
                        return true;
                    }
                    return false;
                default:
                    return super.onKeyLongPress(keyCode, event);
            }
        }

        @Override
        public boolean onKeyUp(int keyCode, KeyEvent event) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_BUTTON_A:
                case KeyEvent.KEYCODE_SPACE:
                    if (mKeyLongFired) {
                        mKeyLongFired = false;
                        return true;
                    }
                    launchFocused();
                    return true;
                default:
                    return super.onKeyUp(keyCode, event);
            }
        }

        private void clearBackgroundApps() {
            ActivityManager am = (ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                List<ActivityManager.RunningAppProcessInfo> processes = am.getRunningAppProcesses();
                if (processes != null) {
                    HashSet<String> packages = new HashSet<String>();
                    String self = getContext().getPackageName();
                    for (int i = 0; i < processes.size(); i++) {
                        String[] names = processes.get(i).pkgList;
                        if (names == null) {
                            continue;
                        }
                        for (int j = 0; j < names.length; j++) {
                            String pkg = names[j];
                            if (pkg == null || self.equals(pkg) || "android".equals(pkg)
                                    || "com.android.systemui".equals(pkg)) {
                                continue;
                            }
                            packages.add(pkg);
                        }
                    }
                    for (String pkg : packages) {
                        try {
                            am.killBackgroundProcesses(pkg);
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
            updateStatus();
            invalidate();
            runRootCommand("am kill-all; pm trim-caches 999999999999",
                    "Background & cache dibersihkan", "Background dibersihkan");
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    updateStatus();
                    invalidate();
                }
            }, 700L);
        }

        private void showPowerMenu() {
            final String[] options = {"Shutdown", "Reboot", "Batal"};
            AlertDialog dialog = new AlertDialog.Builder(getContext())
                    .setTitle("Pilihan Daya")
                    .setItems(options, new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int which) {
                            if (which == 0) {
                                runPowerCommand("reboot -p", "Mematikan...");
                            } else if (which == 1) {
                                runPowerCommand("reboot", "Reboot...");
                            }
                        }
                    })
                    .create();
            dialog.show();
        }

        private void runPowerCommand(final String command, final String message) {
            Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Process process = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
                        process.waitFor();
                    } catch (Throwable error) {
                        try {
                            Runtime.getRuntime().exec(new String[]{"su", "0", command}).waitFor();
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }, "power-cmd").start();
        }

        private void launchWifiSettings() {
            try {
                Intent intent = new Intent();
                intent.setComponent(new ComponentName("com.android.tv.settings",
                        "com.android.tv.settings.connectivity.NetworkActivity"));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(intent);
                return;
            } catch (Throwable ignored) {
            }
            try {
                Intent intent = new Intent(Settings.ACTION_WIFI_SETTINGS);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(intent);
                return;
            } catch (Throwable ignored) {
            }
            launchSettings();
        }

        private void launchSettings() {
            try {
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.setComponent(new ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings"));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(intent);
            } catch (Throwable ignored) {
                try {
                    Intent intent = new Intent("android.settings.SETTINGS");
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(intent);
                } catch (Throwable ignoredAgain) {
                    // Settings are also in the app grid.
                }
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            drawBackground(canvas, w, h);
            drawHeader(canvas, w, h);
            if (mShowGrid) {
                drawGrid(canvas, w, h);
            } else {
                drawHome(canvas, w, h);
            }
        }

        private void drawWallpaperBitmap(Canvas canvas, Bitmap bitmap, int w, int h, int alpha) {
            if (bitmap == null || alpha <= 0) {
                return;
            }
            float scale = Math.max((float) w / bitmap.getWidth(), (float) h / bitmap.getHeight());
            float dw = bitmap.getWidth() * scale;
            float dh = bitmap.getHeight() * scale;
            float left = (w - dw) * 0.5f;
            float top = (h - dh) * 0.5f;
            mBgPaint.setShader(null);
            mBgPaint.setColor(0xFFFFFFFF);
            mBgPaint.setAlpha(alpha);
            canvas.drawBitmap(bitmap, null, new RectF(left, top, left + dw, top + dh), mBgPaint);
            mBgPaint.setAlpha(255);
        }

        private void drawBackground(Canvas canvas, int w, int h) {
            if (mNextWallpaper != null) {
                long elapsed = SystemClock.uptimeMillis() - mWallpaperFadeStart;
                float t = Math.min(1f, elapsed / (float) WALLPAPER_FADE_MS);
                float eased = t * t * (3f - 2f * t);
                drawWallpaperBitmap(canvas, mWallpaper, w, h, 255);
                drawWallpaperBitmap(canvas, mNextWallpaper, w, h, Math.round(eased * 255f));
                if (t >= 1f) {
                    mWallpaper = mNextWallpaper;
                    mWallpaperBlur = mNextWallpaperBlur;
                    mNextWallpaper = null;
                    mNextWallpaperBlur = null;
                } else {
                    postInvalidateOnAnimation();
                }
            } else {
                drawWallpaperBitmap(canvas, mWallpaper, w, h, 255);
            }
            mBgPaint.setShader(new LinearGradient(0f, 0f, 0f, h,
                    mWallpaper != null ? 0x44000000 : 0xFF0B0C11,
                    mWallpaper != null ? 0x77000000 : 0xFF040507,
                    Shader.TileMode.CLAMP));
            canvas.drawRect(0f, 0f, w, h, mBgPaint);
            mBgPaint.setShader(null);
        }

        private void drawButtonBackground(Canvas canvas, RectF rect, boolean hovered) {
            float radius = rect.height() * 0.5f;
            drawGlassSurface(canvas, rect, radius,
                    hovered ? 0x590C111A : 0x4D0B0F17,
                    hovered ? 0x99080C14 : 0x8C070A10,
                    hovered ? 0x47FFFFFF : 0x2EFFFFFF,
                    0, 0f);
            mHighlightPaint.setColor(hovered ? 0x24FFFFFF : 0x0CFFFFFF);
            canvas.drawRoundRect(rect, radius, radius, mHighlightPaint);
            mHighlightStrokePaint.setColor(hovered ? 0xD9FFFFFF : 0x66FFFFFF);
            mHighlightStrokePaint.setStrokeWidth(Math.max(1.5f, rect.height() * 0.025f));
            canvas.drawRoundRect(rect, radius, radius, mHighlightStrokePaint);
        }

        private void drawEditHomeIcon(Canvas canvas, RectF rect, boolean active) {
            float s = rect.height() * 0.40f;
            float cx = rect.centerX();
            float cy = rect.centerY();
            mGlyphPaint.setColor(0xFFFFFFFF);
            mGlyphPaint.setStrokeWidth(Math.max(2f, s * 0.14f));
            mGlyphPaint.setStrokeCap(Paint.Cap.ROUND);
            mGlyphPaint.setStrokeJoin(Paint.Join.ROUND);
            mGlyphPaint.setStyle(Paint.Style.STROKE);
            if (active) {
                Path check = new Path();
                check.moveTo(cx - s * 0.46f, cy + s * 0.02f);
                check.lineTo(cx - s * 0.12f, cy + s * 0.36f);
                check.lineTo(cx + s * 0.48f, cy - s * 0.34f);
                canvas.drawPath(check, mGlyphPaint);
                return;
            }
            int save = canvas.save();
            canvas.rotate(-42f, cx, cy);
            Path pencil = new Path();
            pencil.moveTo(cx - s * 0.20f, cy - s * 0.56f);
            pencil.lineTo(cx + s * 0.20f, cy - s * 0.56f);
            pencil.lineTo(cx + s * 0.20f, cy + s * 0.26f);
            pencil.lineTo(cx, cy + s * 0.58f);
            pencil.lineTo(cx - s * 0.20f, cy + s * 0.26f);
            pencil.close();
            canvas.drawPath(pencil, mGlyphPaint);
            canvas.drawLine(cx - s * 0.20f, cy + s * 0.10f, cx + s * 0.20f, cy + s * 0.10f, mGlyphPaint);
            canvas.restoreToCount(save);
        }

        private void drawAppsButton(Canvas canvas, RectF rect, boolean hovered) {
            drawButtonBackground(canvas, rect, hovered);
            float s = rect.height() * 0.44f;
            float cx = rect.centerX();
            float cy = rect.centerY();
            mGlyphPaint.setStyle(Paint.Style.STROKE);
            mGlyphPaint.setColor(hovered ? 0xFFFFFFFF : 0xE6FFFFFF);
            mGlyphPaint.setStrokeWidth(Math.max(2f, s * 0.11f));
            if (mShowGrid) {
                float d = s * 0.34f;
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, mGlyphPaint);
                canvas.drawLine(cx - d, cy + d, cx + d, cy - d, mGlyphPaint);
                return;
            }
            float cell = s * 0.36f;
            float gap = s * 0.14f;
            float radius = cell * 0.24f;
            for (int row = 0; row < 2; row++) {
                for (int col = 0; col < 2; col++) {
                    float left = cx + (col == 0 ? -cell - gap * 0.5f : gap * 0.5f);
                    float top = cy + (row == 0 ? -cell - gap * 0.5f : gap * 0.5f);
                    canvas.drawRoundRect(new RectF(left, top, left + cell, top + cell), radius, radius, mGlyphPaint);
                }
            }
        }

        private void drawSettingsButton(Canvas canvas, RectF rect, boolean hovered) {
            drawButtonBackground(canvas, rect, hovered);
            float s = rect.height() * 0.44f;
            float cx = rect.centerX();
            float cy = rect.centerY();
            mGlyphPaint.setStyle(Paint.Style.STROKE);
            mGlyphPaint.setColor(hovered ? 0xFFFFFFFF : 0xE6FFFFFF);
            mGlyphPaint.setStrokeWidth(Math.max(2f, s * 0.10f));
            canvas.drawCircle(cx, cy, s * 0.27f, mGlyphPaint);
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4.0;
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);
                canvas.drawLine(cx + cos * s * 0.36f, cy + sin * s * 0.36f,
                        cx + cos * s * 0.52f, cy + sin * s * 0.52f, mGlyphPaint);
            }
        }

        private void drawPowerButton(Canvas canvas, RectF rect, boolean hovered) {
            drawButtonBackground(canvas, rect, hovered);
            float s = rect.height() * 0.46f;
            float cx = rect.centerX();
            float cy = rect.centerY();
            mGlyphPaint.setStyle(Paint.Style.STROKE);
            mGlyphPaint.setColor(hovered ? 0xFFFFFFFF : 0xE6FFFFFF);
            mGlyphPaint.setStrokeWidth(Math.max(2f, s * 0.11f));
            float r = s * 0.42f;
            RectF oval = new RectF(cx - r, cy - r * 0.86f, cx + r, cy + r * 1.14f);
            canvas.drawArc(oval, 300f, 300f, false, mGlyphPaint);
            canvas.drawLine(cx, cy - s * 0.56f, cx, cy - s * 0.04f, mGlyphPaint);
        }

        private void drawClearButton(Canvas canvas, RectF rect, boolean hovered) {
            drawButtonBackground(canvas, rect, hovered);
            float s = rect.height() * 0.44f;
            float cx = rect.centerX();
            float cy = rect.centerY();
            mGlyphPaint.setStyle(Paint.Style.STROKE);
            mGlyphPaint.setColor(hovered ? 0xFFFFFFFF : 0xE6FFFFFF);
            mGlyphPaint.setStrokeWidth(Math.max(2f, s * 0.065f));
            float lidY = cy - s * 0.22f;
            canvas.drawLine(cx - s * 0.42f, lidY, cx + s * 0.42f, lidY, mGlyphPaint);
            canvas.drawLine(cx - s * 0.14f, cy - s * 0.36f, cx + s * 0.14f, cy - s * 0.36f, mGlyphPaint);
            canvas.drawLine(cx - s * 0.14f, cy - s * 0.36f, cx - s * 0.14f, lidY, mGlyphPaint);
            canvas.drawLine(cx + s * 0.14f, cy - s * 0.36f, cx + s * 0.14f, lidY, mGlyphPaint);
            Path body = new Path();
            body.moveTo(cx - s * 0.30f, lidY + s * 0.08f);
            body.lineTo(cx - s * 0.24f, cy + s * 0.42f);
            body.lineTo(cx + s * 0.24f, cy + s * 0.42f);
            body.lineTo(cx + s * 0.30f, lidY + s * 0.08f);
            canvas.drawPath(body, mGlyphPaint);
            canvas.drawLine(cx - s * 0.10f, cy - s * 0.02f, cx - s * 0.07f, cy + s * 0.28f, mGlyphPaint);
            canvas.drawLine(cx + s * 0.10f, cy - s * 0.02f, cx + s * 0.07f, cy + s * 0.28f, mGlyphPaint);
        }

        private void drawWifiGlyph(Canvas canvas, float cx, float cy, float size, int color) {
            float dotY = cy + size * 0.30f;
            mGlyphPaint.setColor(color);
            mGlyphPaint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, dotY, size * 0.085f, mGlyphPaint);
            mGlyphPaint.setStyle(Paint.Style.STROKE);
            mGlyphPaint.setStrokeWidth(Math.max(2f, size * 0.09f));
            float[] radii = {0.30f, 0.53f, 0.76f};
            for (int i = 0; i < radii.length; i++) {
                float r = size * radii[i];
                RectF oval = new RectF(cx - r, dotY - r, cx + r, dotY + r);
                canvas.drawArc(oval, 225f, 90f, false, mGlyphPaint);
            }
        }

        private void drawWifiButton(Canvas canvas, RectF rect, boolean hovered) {
            drawButtonBackground(canvas, rect, hovered);
            float hgt = rect.height();
            int color = hovered ? 0xFFFFFFFF : (mWifiConnected ? 0xE6FFFFFF : 0x99FFFFFF);
            float iconSize = hgt * 0.44f;
            drawWifiGlyph(canvas, rect.left + hgt * 0.43f, rect.centerY(), iconSize, color);
            mHintPaint.setTextSize(hgt * 0.32f);
            mHintPaint.setColor(color);
            mHintPaint.setTextAlign(Paint.Align.LEFT);
            float textLeft = rect.left + hgt * 0.74f;
            float maxW = Math.max(0f, rect.right - textLeft - hgt * 0.26f);
            String label = TextUtils.ellipsize(mWifiLabel, mHintPaint, maxW, TextUtils.TruncateAt.END).toString();
            float baseline = rect.centerY() - (mHintPaint.ascent() + mHintPaint.descent()) * 0.5f;
            canvas.drawText(label, textLeft, baseline, mHintPaint);
        }

        private void drawRamStatus(Canvas canvas, RectF rect) {
            float radius = rect.height() * 0.39f;
            float cx = rect.left + radius + rect.height() * 0.06f;
            float cy = rect.centerY();
            float stroke = Math.max(3f, rect.height() * 0.115f);
            mGlyphPaint.setStyle(Paint.Style.STROKE);
            mGlyphPaint.setStrokeCap(Paint.Cap.ROUND);
            mGlyphPaint.setStrokeWidth(stroke);
            mGlyphPaint.setColor(0x33FFFFFF);
            canvas.drawCircle(cx, cy, radius, mGlyphPaint);
            float ratio = mRamTotalGb > 0f ? Math.max(0f, Math.min(1f, mRamAvailGb / mRamTotalGb)) : 0f;
            if (ratio > 0.005f) {
                mGlyphPaint.setColor(0xFF7CE7D8);
                RectF oval = new RectF(cx - radius, cy - radius, cx + radius, cy + radius);
                canvas.drawArc(oval, -90f, Math.max(ratio * 360f, 8f), false, mGlyphPaint);
            }
            mHintPaint.setTextSize(rect.height() * 0.30f);
            mHintPaint.setColor(0xE6FFFFFF);
            mHintPaint.setTextAlign(Paint.Align.LEFT);
            String label = String.format(mIdLocale, "%.1f/%d GB", mRamAvailGb, Math.round(mRamTotalGb));
            float textLeft = cx + radius + rect.height() * 0.18f;
            float maxW = Math.max(0f, rect.right - textLeft);
            label = TextUtils.ellipsize(label, mHintPaint, maxW, TextUtils.TruncateAt.END).toString();
            float baseline = cy - (mHintPaint.ascent() + mHintPaint.descent()) * 0.5f;
            canvas.drawText(label, textLeft, baseline, mHintPaint);
        }

        private void drawHeader(Canvas canvas, int w, int h) {
            Calendar now = Calendar.getInstance();
            String time = mTimeFormat.format(now.getTime());
            String date = mDateFormat.format(now.getTime());
            float margin = w * 0.055f;

            mClockPaint.setTextSize(h * 0.104f);
            mClockPaint.setColor(0xFFFFFFFF);
            mClockPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(time, margin, h * 0.158f, mClockPaint);

            mDatePaint.setTextSize(h * 0.036f);
            mDatePaint.setColor(0xE6FFFFFF);
            mDatePaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(date, margin, h * 0.212f, mDatePaint);

            float btnH = h * 0.070f;
            float btnTop = h * 0.060f;
            float btnBottom = btnTop + btnH;
            float settingsW = btnH;
            float appsW = btnH;
            float wifiW = w * 0.150f;
            float ramW = w * 0.125f;
            float shortGap = w * 0.010f;
            mSettingsButtonRect.set(w - margin - settingsW, btnTop, w - margin, btnBottom);
            mAppsButtonRect.set(mSettingsButtonRect.left - shortGap - appsW, btnTop,
                    mSettingsButtonRect.left - shortGap, btnBottom);
            mWifiButtonRect.set(mAppsButtonRect.left - shortGap - wifiW, btnTop,
                    mAppsButtonRect.left - shortGap, btnBottom);
            mRamRect.set(mWifiButtonRect.left - shortGap - ramW, btnTop,
                    mWifiButtonRect.left - shortGap, btnBottom);
            mClearButtonRect.set(mRamRect.left - shortGap - btnH, btnTop,
                    mRamRect.left - shortGap, btnBottom);
            mPowerButtonRect.set(mClearButtonRect.left - shortGap - btnH, btnTop,
                    mClearButtonRect.left - shortGap, btnBottom);
            drawAppsButton(canvas, mAppsButtonRect, mHoverHeader == 1);
            drawSettingsButton(canvas, mSettingsButtonRect, mHoverHeader == 2);
            drawClearButton(canvas, mClearButtonRect, mHoverHeader == 3);
            drawWifiButton(canvas, mWifiButtonRect, mHoverHeader == 4);
            drawPowerButton(canvas, mPowerButtonRect, mHoverHeader == 6);
            drawRamStatus(canvas, mRamRect);
        }

        private void drawHome(Canvas canvas, int w, int h) {
            mDockRects.clear();
            if (mDock.isEmpty()) {
                mTitlePaint.setTextSize(h * 0.048f);
                mTitlePaint.setColor(0xCCFFFFFF);
                mTitlePaint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText("Tidak ada aplikasi", w * 0.5f, h * 0.52f, mTitlePaint);
                return;
            }
            float cardH = h * 0.162f;
            float cardsBottom = h * 0.940f;
            float cardsTop = cardsBottom - cardH;
            float barPad = h * 0.016f;
            float cardsLeft = w * 0.035f;
            float cardsRight = w * 0.965f;
            int count = mDock.size();
            float gap = w * 0.007f;
            float innerW = cardsRight - cardsLeft - barPad * 2f;
            float cardW = (innerW - gap * (count - 1)) / count;
            if (cardW > w * 0.19f) {
                cardW = w * 0.19f;
            }
            float totalW = cardW * count + gap * (count - 1);
            float startX = (cardsLeft + cardsRight) * 0.5f - totalW * 0.5f;
            float pos = highlightPosition();

            int focusedIdx = Math.max(0, Math.min(count - 1, mDockIndex));
            App focused = mDock.get(focusedIdx);
            drawAmbientGlow(canvas, w, h, focused.color);

            mTitlePaint.setTextSize(h * 0.058f);
            mTitlePaint.setColor(0xFFFFFFFF);
            mTitlePaint.setTextAlign(Paint.Align.LEFT);
            String title = TextUtils.ellipsize(focused.label, mTitlePaint,
                    w * 0.55f, TextUtils.TruncateAt.END).toString();
            canvas.drawText(title, cardsLeft + barPad, cardsTop - barPad - h * 0.034f, mTitlePaint);

            RectF bar = new RectF(cardsLeft, cardsTop - barPad, cardsRight, cardsBottom + barPad);
            float barRadius = bar.height() * 0.26f;
            drawGlassBar(canvas, bar, barRadius, w, h);

            for (int i = 0; i < count; i++) {
                float distance = Math.abs(i - pos);
                float focus = Math.max(0f, 1f - distance);
                float left = startX + i * (cardW + gap);
                float cx = left + cardW * 0.5f;
                float cy = cardsTop + cardH * 0.5f - h * 0.008f * focus;
                float scale = 1f + 0.035f * focus;
                float cw = cardW * scale;
                float ch = cardH * scale;
                RectF rect = new RectF(cx - cw * 0.5f, cy - ch * 0.5f, cx + cw * 0.5f, cy + ch * 0.5f);
                float radius = ch * 0.22f;
                App app = mDock.get(i);

                mDockPaint.setShader(new LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                        blend(withAlpha(app.color, 0xCC), 0xFFFFFFFF, 0.16f + 0.22f * focus),
                        blend(withAlpha(app.color, 0xCC), 0xFF000000, 0.52f - 0.22f * focus),
                        Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, radius, radius, mDockPaint);
                mDockPaint.setShader(null);

                Bitmap cardImage = app.banner != null ? app.banner : app.icon;
                if (cardImage != null) {
                    int save = canvas.save();
                    Path clip = new Path();
                    clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
                    canvas.clipPath(clip);
                    float iw = cardImage.getWidth();
                    float ih = cardImage.getHeight();
                    if (app.banner != null) {
                        float cover = Math.max(cw / iw, ch / ih);
                        float dw = iw * cover;
                        float dh = ih * cover;
                        canvas.drawBitmap(cardImage,
                                null, new RectF(cx - dw * 0.5f, cy - dh * 0.5f,
                                        cx + dw * 0.5f, cy + dh * 0.5f), mIconPaint);
                    } else {
                        float fit = Math.min(cw / iw, ch / ih) * 0.92f;
                        float dw = iw * fit;
                        float dh = ih * fit;
                        canvas.drawBitmap(cardImage,
                                null, new RectF(cx - dw * 0.5f, cy - dh * 0.5f,
                                        cx + dw * 0.5f, cy + dh * 0.5f), mIconPaint);
                    }
                    canvas.restoreToCount(save);
                }

                if (focus > 0.01f) {
                    mHighlightPaint.setColor(Color.argb((int) (0x1A * focus), 255, 255, 255));
                    canvas.drawRoundRect(rect, radius, radius, mHighlightPaint);
                }
                mDockStrokePaint.setColor(Color.argb((int) (0x40 + 0x9F * focus), 255, 255, 255));
                mDockStrokePaint.setStrokeWidth(Math.max(1.5f, h * (0.0014f + 0.0018f * focus)));
                canvas.drawRoundRect(rect, radius, radius, mDockStrokePaint);

                mDockRects.add(new RectF(left, cardsTop, left + cardW, cardsBottom));
            }

            long elapsed = SystemClock.uptimeMillis() - mAnimStart;
            if (mAnimStart != 0L && elapsed < ANIM_MS) {
                postInvalidateOnAnimation();
            }
        }

        private void drawGlassBar(Canvas canvas, RectF bar, float radius, int w, int h) {
            drawGlassSurface(canvas, bar, radius, 0x590A0E15, 0x8C070A10,
                    0x38FFFFFF, 0x7AFFFFFF, Math.max(1.5f, h * 0.0016f));
        }

        private void drawGlassSurface(Canvas canvas, RectF rect, float radius,
                int topTint, int bottomTint, int sheenColor, int borderColor, float borderWidth) {
            int w = canvas.getWidth();
            int h = canvas.getHeight();
            int save = canvas.save();
            Path clip = new Path();
            clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
            canvas.clipPath(clip);
            Bitmap blur = mWallpaperBlur;
            boolean blurred = false;
            if (blur != null && w > 0 && h > 0) {
                float scale = Math.max((float) w / blur.getWidth(), (float) h / blur.getHeight());
                float dw = blur.getWidth() * scale;
                float dh = blur.getHeight() * scale;
                float offX = (w - dw) * 0.5f;
                float offY = (h - dh) * 0.5f;
                float sx = (rect.left - offX) / scale;
                float sy = (rect.top - offY) / scale;
                float ex = (rect.right - offX) / scale;
                float ey = (rect.bottom - offY) / scale;
                if (ex > 0f && ey > 0f && sx < blur.getWidth() && sy < blur.getHeight()) {
                    Rect src = new Rect(
                            Math.max(0, (int) Math.floor(sx)),
                            Math.max(0, (int) Math.floor(sy)),
                            Math.min(blur.getWidth(), (int) Math.ceil(ex)),
                            Math.min(blur.getHeight(), (int) Math.ceil(ey)));
                    if (src.width() > 0 && src.height() > 0) {
                        mBgPaint.setShader(null);
                        mBgPaint.setAlpha(255);
                        canvas.drawBitmap(blur, src, rect, mBgPaint);
                        blurred = true;
                    }
                }
            }
            if (!blurred) {
                mPanelPaint.setShader(null);
                mPanelPaint.setColor(bottomTint);
                canvas.drawRect(rect, mPanelPaint);
            }
            mPanelPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left, rect.bottom,
                    topTint, bottomTint, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, radius, radius, mPanelPaint);
            if (Color.alpha(sheenColor) > 0) {
                mPanelPaint.setShader(new LinearGradient(rect.left, rect.top, rect.left,
                        rect.top + rect.height() * 0.46f, sheenColor,
                        sheenColor & 0x00FFFFFF, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, radius, radius, mPanelPaint);
            }
            mPanelPaint.setShader(null);
            canvas.restoreToCount(save);
            if (Color.alpha(borderColor) > 0 && borderWidth > 0f) {
                mPanelStrokePaint.setColor(borderColor);
                mPanelStrokePaint.setStrokeWidth(borderWidth);
                canvas.drawRoundRect(rect, radius, radius, mPanelStrokePaint);
            }
        }

        private void drawAmbientGlow(Canvas canvas, int w, int h, int accent) {
            int glowColor = Color.argb(135, Color.red(accent), Color.green(accent), Color.blue(accent));
            int midColor = Color.argb(42, Color.red(accent), Color.green(accent), Color.blue(accent));
            mGlowPaint.setShader(new RadialGradient(
                    w * 0.5f, h * 0.38f, w * 0.58f,
                    new int[]{glowColor, midColor, 0x00000000},
                    new float[]{0f, 0.46f, 1f},
                    Shader.TileMode.CLAMP));
            canvas.drawRect(0f, 0f, w, h, mGlowPaint);
            mGlowPaint.setShader(null);
        }

        private void drawGrid(Canvas canvas, int w, int h) {
            mGridRects.clear();
            mGridApps.clear();
            float panelLeft = w * 0.05f;
            float panelRight = w * 0.95f;
            float panelTop = h * 0.195f;
            float panelBottom = h * 0.952f;
            float radius = h * 0.042f;
            RectF panel = new RectF(panelLeft, panelTop, panelRight, panelBottom);
            drawGlassSurface(canvas, panel, radius, 0x660C1018, 0x99090C13,
                    0x33FFFFFF, 0x7AFFFFFF, Math.max(1.5f, h * 0.0016f));

            float pad = w * 0.036f;
            float headerH = h * 0.115f;
            float gridLeft = panelLeft + pad;
            float gridRight = panelRight - pad;

            mGridTitlePaint.setTextSize(h * 0.040f);
            mGridTitlePaint.setColor(0xFFFFFFFF);
            mGridTitlePaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("Semua Aplikasi", gridLeft, panelTop + h * 0.072f, mGridTitlePaint);

            float editSize = h * 0.060f;
            mEditHomeButtonRect.set(gridRight - editSize, panelTop + h * 0.028f,
                    gridRight, panelTop + h * 0.028f + editSize);
            drawButtonBackground(canvas, mEditHomeButtonRect, mEditHome || mHoverHeader == 5);
            if (mEditHome) {
                mHighlightPaint.setColor(0x553DDC84);
                canvas.drawRoundRect(mEditHomeButtonRect, mEditHomeButtonRect.height() * 0.5f,
                        mEditHomeButtonRect.height() * 0.5f, mHighlightPaint);
            }
            drawEditHomeIcon(canvas, mEditHomeButtonRect, mEditHome);

            if (mApps.isEmpty()) {
                mDatePaint.setTextSize(h * 0.027f);
                mDatePaint.setColor(0x99FFFFFF);
                mDatePaint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText("Belum ada aplikasi", (panelLeft + panelRight) * 0.5f, (panelTop + panelBottom) * 0.5f, mDatePaint);
                return;
            }

            int columns = 6;
            int rows = (mApps.size() + columns - 1) / columns;
            float availableH = panelBottom - panelTop - headerH - h * 0.035f;
            float cellH = h * 0.126f;
            int visibleRows = Math.max(1, (int) Math.floor(availableH / cellH));
            if (visibleRows > 5) {
                visibleRows = 5;
            }
            float cellW = (gridRight - gridLeft) / columns;
            int selected = Math.max(0, Math.min(mApps.size() - 1, mGridIndex));
            int selectedRow = selected / columns;
            int selectedCol = selected % columns;
            int startRow = 0;
            if (rows > visibleRows) {
                startRow = Math.max(0, Math.min(rows - visibleRows, selectedRow - visibleRows / 2));
            }
            float gridTop = panelTop + headerH;

            for (int i = 0; i < mApps.size(); i++) {
                int row = i / columns;
                int col = i % columns;
                int visibleRow = row - startRow;
                if (visibleRow < 0 || visibleRow >= visibleRows) {
                    continue;
                }
                float cellLeft = gridLeft + col * cellW;
                float cellTop = gridTop + visibleRow * cellH;
                float centerX = cellLeft + cellW * 0.5f;
                float tileCy = cellTop + cellH * 0.39f;
                float tileSize = cellH * 0.67f;
                mGridRects.add(new RectF(cellLeft, cellTop, cellLeft + cellW, cellTop + cellH));
                mGridApps.add(i);

                if (i == selected) {
                    RectF focusRect = new RectF(cellLeft + cellW * 0.08f, cellTop + cellH * 0.06f,
                            cellLeft + cellW * 0.92f, cellTop + cellH * 0.94f);
                    mGridHighlightPaint.setColor(0x22FFFFFF);
                    canvas.drawRoundRect(focusRect, cellH * 0.22f, cellH * 0.22f, mGridHighlightPaint);
                    mGridHighlightStrokePaint.setColor(0x55FFFFFF);
                    mGridHighlightStrokePaint.setStrokeWidth(Math.max(1.5f, h * 0.0015f));
                    canvas.drawRoundRect(focusRect, cellH * 0.22f, cellH * 0.22f, mGridHighlightStrokePaint);
                }

                drawAppTile(canvas, mApps.get(i), centerX, tileCy, tileSize, i == selected ? 1.06f : 1f);

                mGridLabelPaint.setTextSize(h * 0.020f);
                mGridLabelPaint.setColor(i == selected ? 0xFFFFFFFF : 0xA6FFFFFF);
                mGridLabelPaint.setTextAlign(Paint.Align.CENTER);
                String label = TextUtils.ellipsize(mApps.get(i).label, mGridLabelPaint,
                        cellW * 0.84f, TextUtils.TruncateAt.END).toString();
                canvas.drawText(label, centerX, cellTop + cellH * 0.87f, mGridLabelPaint);

                if (isHomeApp(mApps.get(i).component.getPackageName())) {
                    float bx = centerX + tileSize * 0.40f;
                    float by = tileCy - tileSize * 0.40f;
                    float br = h * 0.013f;
                    mGlyphPaint.setStyle(Paint.Style.FILL);
                    mGlyphPaint.setColor(0xFF3DDC84);
                    canvas.drawCircle(bx, by, br, mGlyphPaint);
                    mGlyphPaint.setStyle(Paint.Style.STROKE);
                    mGlyphPaint.setColor(0xFF0B1A12);
                    mGlyphPaint.setStrokeWidth(Math.max(1.8f, br * 0.28f));
                    canvas.drawLine(bx - br * 0.42f, by + br * 0.02f, bx - br * 0.10f, by + br * 0.34f, mGlyphPaint);
                    canvas.drawLine(bx - br * 0.10f, by + br * 0.34f, bx + br * 0.46f, by - br * 0.32f, mGlyphPaint);
                }
            }

            if (rows > visibleRows) {
                int lastVisible = Math.min(rows, startRow + visibleRows);
                float y = panelBottom - h * 0.022f;
                mPanelPaint.setColor(0x1FFFFFFF);
                canvas.drawRect(gridLeft, y, gridRight, y + h * 0.004f, mPanelPaint);
                float progress = (startRow + visibleRows) / (float) rows;
                mPanelPaint.setColor(0x66FFFFFF);
                canvas.drawRect(gridLeft, y, gridLeft + (gridRight - gridLeft) * progress, y + h * 0.004f, mPanelPaint);
            }
        }

        private void drawAppTile(Canvas canvas, App app, float centerX, float centerY, float size, float scale) {
            float actual = size * scale;
            float half = actual * 0.5f;
            float left = centerX - half;
            float top = centerY - half;
            float right = centerX + half;
            float bottom = centerY + half;
            float radius = actual * 0.24f;
            RectF rect = new RectF(left, top, right, bottom);

            mShadowPaint.setColor(0x4D000000);
            RectF shadow = new RectF(left + actual * 0.015f, top + actual * 0.075f,
                    right + actual * 0.015f, bottom + actual * 0.085f);
            canvas.drawRoundRect(shadow, radius, radius, mShadowPaint);

            mTilePaint.setShader(new LinearGradient(left, top, right, bottom,
                    blend(app.color, 0xFFFFFFFF, 0.16f),
                    blend(app.color, 0xFF000000, 0.52f),
                    Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, radius, radius, mTilePaint);
            mTilePaint.setShader(null);

            mTileStrokePaint.setColor(0x33FFFFFF);
            mTileStrokePaint.setStrokeWidth(Math.max(1.2f, actual * 0.012f));
            canvas.drawRoundRect(rect, radius, radius, mTileStrokePaint);

            if (app.icon != null) {
                float iconSize = actual * 0.78f;
                float iconHalf = iconSize * 0.5f;
                RectF destination = new RectF(centerX - iconHalf, centerY - iconHalf,
                        centerX + iconHalf, centerY + iconHalf);
                canvas.drawBitmap(app.icon, null, destination, mIconPaint);
            }
        }
    }

    public static class BootReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
                return;
            }
            try {
                Runtime.getRuntime().exec(new String[]{"su", "-c",
                        "settings put global adb_enabled 0; "
                                + "setprop persist.sys.usb.config mtp; "
                                + "setprop persist.adb.tcp.port 5555; "
                                + "setprop service.adb.tcp.port 5555; "
                                + "setprop sys.usb.config mtp; sleep 1; start adbd"});
            } catch (Throwable ignored) {
            }
        }
    }
}
