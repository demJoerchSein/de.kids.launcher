package de.kids.launcher;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class MainActivity extends Activity {

    private static final String STANDARD_LAUNCHER_PACKAGE = "com.android.launcher3";
    private static final String STANDARD_LAUNCHER_ACTIVITY =
            "com.android.launcher3.uioverrides.QuickstepLauncher";
    private static final String OPEN_PHOTO_FRAME_PACKAGE = "io.github.micw.openphotoframe";

    // Hidden parent gesture: 5 quick taps in the invisible top-right corner within 3 seconds
    private static final int REQUIRED_SECRET_TAPS = 5;
    private static final long SECRET_TAP_WINDOW_MS = 3000L;

    private static final class AppSpec {
        final String packageName;
        final String label;
        final int cardColor;
        final int borderColor;
        final int badgeColor;
        final int rippleColor;

        AppSpec(String packageName, String label, int cardColor, int borderColor,
                int badgeColor, int rippleColor) {
            this.packageName = packageName;
            this.label = label;
            this.cardColor = cardColor;
            this.borderColor = borderColor;
            this.badgeColor = badgeColor;
            this.rippleColor = rippleColor;
        }
    }

    private static final AppSpec[] ALLOWED_APPS = new AppSpec[] {
            new AppSpec(
                    "de.kika.kikaplayer",
                    "KiKA",
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#9FE3C4"),
                    Color.parseColor("#DFF9EE"),
                    Color.parseColor("#3322A86E")
            ),
            new AppSpec(
                    "dev.jdtech.jellyfin",
                    "Findroid",
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#C5B9FF"),
                    Color.parseColor("#ECE8FF"),
                    Color.parseColor("#336C4CF5")
            ),
            new AppSpec(
                    "io.github.micw.openphotoframe",
                    "Open Photo Frame",
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#A7D6FF"),
                    Color.parseColor("#E3F2FF"),
                    Color.parseColor("#332688EA")
            ),
            new AppSpec(
                    "com.tigermedia.TigerAudio",
                    "tigertones",
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#F8C991"),
                    Color.parseColor("#FFF0DC"),
                    Color.parseColor("#33E68619")
            ),
            new AppSpec(
                    "com.likhithpraveenk.storii",
                    "Storii",
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#F4B8CC"),
                    Color.parseColor("#FFE8F0"),
                    Color.parseColor("#33DC4A7E")
            )
    };

    private TextView greetingView;
    private LinearLayout rowTop;
    private LinearLayout rowBottom;

    private final List<Long> secretTapTimestamps = new ArrayList<>();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable greetingRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            updateGreeting();
            uiHandler.postDelayed(this, 60_000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        greetingView = findViewById(R.id.greetingText);
        rowTop = findViewById(R.id.rowTop);
        rowBottom = findViewById(R.id.rowBottom);

        setupHiddenGesture();
        buildAppCards();
        updateGreeting();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resetSecretTaps();
        updateGreeting();
        buildAppCards();
        uiHandler.removeCallbacks(greetingRefreshRunnable);
        uiHandler.postDelayed(greetingRefreshRunnable, 60_000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        uiHandler.removeCallbacks(greetingRefreshRunnable);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        resetSecretTaps();
    }

    @Override
    public void onBackPressed() {
        // Intentionally disabled so children cannot accidentally leave the kids launcher.
    }

    private void setupHiddenGesture() {
        View hotspot = findViewById(R.id.hiddenSwitchHotspot);
        hotspot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long now = SystemClock.elapsedRealtime();
                // Drop taps outside the sliding time window
                while (!secretTapTimestamps.isEmpty()
                        && (now - secretTapTimestamps.get(0)) > SECRET_TAP_WINDOW_MS) {
                    secretTapTimestamps.remove(0);
                }
                secretTapTimestamps.add(now);

                if (secretTapTimestamps.size() >= REQUIRED_SECRET_TAPS) {
                    resetSecretTaps();
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    switchToStandardLauncher();
                }
            }
        });
    }

    private void resetSecretTaps() {
        secretTapTimestamps.clear();
    }

    private void updateGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        final String greeting;
        if (hour >= 5 && hour < 11) {
            greeting = "Guten Morgen!";
        } else if (hour >= 11 && hour < 18) {
            greeting = "Guten Tag!";
        } else if (hour >= 18 && hour < 22) {
            greeting = "Guten Abend!";
        } else {
            greeting = "Gute Nacht!";
        }
        greetingView.setText(greeting);
    }

    private void buildAppCards() {
        rowTop.removeAllViews();
        rowBottom.removeAllViews();

        PackageManager pm = getPackageManager();
        int cardHorizontalMargin = dp(10);

        // Top row: first 3 apps (equal weight = 1 each, weightSum = 3)
        for (int i = 0; i < 3; i++) {
            View card = createAppCard(pm, ALLOWED_APPS[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(cardHorizontalMargin, 0, cardHorizontalMargin, 0);
            rowTop.addView(card, lp);
        }

        // Bottom row: 2 centered apps with identical width (0.5 + 1 + 1 + 0.5 = 3)
        Space leftSpacer = new Space(this);
        rowBottom.addView(leftSpacer, new LinearLayout.LayoutParams(0, 1, 0.5f));

        for (int i = 3; i < ALLOWED_APPS.length; i++) {
            View card = createAppCard(pm, ALLOWED_APPS[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(cardHorizontalMargin, 0, cardHorizontalMargin, 0);
            rowBottom.addView(card, lp);
        }

        Space rightSpacer = new Space(this);
        rowBottom.addView(rightSpacer, new LinearLayout.LayoutParams(0, 1, 0.5f));
    }

    private View createAppCard(PackageManager pm, final AppSpec spec) {
        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(14), dp(14), dp(14), dp(12));
        card.setClickable(true);
        card.setFocusable(true);
        card.setElevation(dp(6));

        GradientDrawable surface = new GradientDrawable();
        surface.setShape(GradientDrawable.RECTANGLE);
        surface.setCornerRadius(dp(26));
        surface.setColor(spec.cardColor);
        surface.setStroke(dp(3), spec.borderColor);

        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setCornerRadius(dp(26));
        mask.setColor(Color.WHITE);

        RippleDrawable ripple = new RippleDrawable(
                ColorStateList.valueOf(spec.rippleColor), surface, mask);
        card.setBackground(ripple);

        // Soft tinted badge holding the rounded app icon
        FrameLayout iconContainer = new FrameLayout(this);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setShape(GradientDrawable.RECTANGLE);
        badgeBg.setCornerRadius(dp(24));
        badgeBg.setColor(spec.badgeColor);
        iconContainer.setBackground(badgeBg);

        int badgeSize = dp(92);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(badgeSize, badgeSize);
        badgeLp.gravity = Gravity.CENTER_HORIZONTAL;

        ImageView iconView = new ImageView(this);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iconView.setAdjustViewBounds(true);

        final int iconRadius = dp(18);
        iconView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), iconRadius);
            }
        });
        iconView.setClipToOutline(true);

        Drawable appIcon = loadAppIcon(pm, spec.packageName);
        if (appIcon != null) {
            iconView.setImageDrawable(appIcon);
        } else {
            iconView.setImageResource(R.drawable.ic_launcher);
            card.setAlpha(0.55f);
        }

        int iconSize = dp(76);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(iconSize, iconSize);
        iconLp.gravity = Gravity.CENTER;
        iconContainer.addView(iconView, iconLp);

        card.addView(iconContainer, badgeLp);

        TextView labelView = new TextView(this);
        labelView.setText(spec.label);
        labelView.setTextColor(Color.parseColor("#1C2E42"));
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        labelView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        labelView.setGravity(Gravity.CENTER);
        labelView.setSingleLine(true);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setIncludeFontPadding(false);

        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(12);
        card.addView(labelView, labelLp);

        // Tactile bounce animation on press
        card.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        v.animate()
                                .scaleX(0.94f)
                                .scaleY(0.94f)
                                .setDuration(90)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(190)
                                .setInterpolator(new OvershootInterpolator(1.6f))
                                .start();
                        break;
                    default:
                        break;
                }
                return false;
            }
        });

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                launchAllowedApp(spec);
            }
        });

        return card;
    }

    private Drawable loadAppIcon(PackageManager pm, String packageName) {
        try {
            return pm.getApplicationIcon(packageName);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private void launchAllowedApp(AppSpec spec) {
        PackageManager pm = getPackageManager();
        Intent launchIntent = pm.getLaunchIntentForPackage(spec.packageName);
        if (launchIntent == null) {
            Toast.makeText(
                    this,
                    getString(R.string.app_not_installed, spec.label),
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(launchIntent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(
                    this,
                    getString(R.string.app_open_error, spec.label),
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void switchToStandardLauncher() {
        // 1) Directly launch LineageOS Trebuchet / QuickstepLauncher
        Intent explicit = new Intent(Intent.ACTION_MAIN);
        explicit.addCategory(Intent.CATEGORY_HOME);
        explicit.setComponent(new ComponentName(
                STANDARD_LAUNCHER_PACKAGE, STANDARD_LAUNCHER_ACTIVITY));
        explicit.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);

        try {
            Toast.makeText(this, R.string.switching_launcher, Toast.LENGTH_SHORT).show();
            startActivity(explicit);
            return;
        } catch (ActivityNotFoundException | SecurityException ignored) {
            // Fall through to dynamic lookup
        }

        // 2) Fallback: first HOME activity that is neither this launcher nor Open Photo Frame
        PackageManager pm = getPackageManager();
        Intent homeQuery = new Intent(Intent.ACTION_MAIN);
        homeQuery.addCategory(Intent.CATEGORY_HOME);
        List<ResolveInfo> candidates = pm.queryIntentActivities(homeQuery, 0);
        String ownPkg = getPackageName();

        for (ResolveInfo info : candidates) {
            String pkg = info.activityInfo.packageName;
            if (!ownPkg.equals(pkg)
                    && !OPEN_PHOTO_FRAME_PACKAGE.equals(pkg)
                    && !"com.android.settings".equals(pkg)) {
                Intent fallback = new Intent(Intent.ACTION_MAIN);
                fallback.addCategory(Intent.CATEGORY_HOME);
                fallback.setComponent(new ComponentName(pkg, info.activityInfo.name));
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                startActivity(fallback);
                return;
            }
        }

        Toast.makeText(this, R.string.no_fallback_launcher, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }
}
