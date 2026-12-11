package com.tfort.indieboost;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class IndieBoostBanner extends LinearLayout {

    private static final String TAG = "IndieBoost";

    private static final ExecutorService IMAGE_EXECUTOR =
            Executors.newFixedThreadPool(2);

    private final Runnable impressionCheck =
            this::checkAndReportImpression;

    private IndieBoostPromotion current;

    private boolean loaded;
    private boolean impressionReported;
    private long visibleSinceElapsedMs = 0L;
    private boolean darkTheme;

    private VisibilityListener visibilityListener;

    private int titleColor;
    private int descriptionColor;
    private int accentColor;
    private int iconBackgroundColor;

    public interface VisibilityListener {
        void onVisibilityChanged(boolean visible);
    }

    public void setOnVisibilityChangeListenerForSdk(
            VisibilityListener listener
    ) {
        visibilityListener = listener;
    }

    private void notifySdkVisibility(boolean visible) {
        if (visibilityListener != null) {
            visibilityListener.onVisibilityChanged(visible);
        }
    }

    public IndieBoostBanner(Context context) {
        this(context, null);
    }

    public IndieBoostBanner(
            Context context,
            android.util.AttributeSet attrs
    ) {
        this(context, attrs, 0);
    }

    public IndieBoostBanner(
            Context context,
            android.util.AttributeSet attrs,
            int defStyleAttr
    ) {
        super(context, attrs, defStyleAttr);

        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setVisibility(View.GONE);
        setClipToOutline(true);

        // React Native view manager starts loading when the enabled prop is applied.
    }

    // ---------------------------------------------------------
    // PROMOTION LOADING
    // ---------------------------------------------------------

    public void load() {

        Log.d(TAG, "Banner placement created; requesting promotion");

        setVisibility(View.GONE);

        loaded = false;
        impressionReported = false;

        removeCallbacks(impressionCheck);

        try {

            IndieBoost.requireClient().requestPromotion(promotion ->
                    post(() -> {

                        if (promotion == null || promotion.isExpired()) {

                            Log.d(TAG, "Banner remains collapsed: no valid promotion");

                            current = null;

                            removeAllViews();

                            setVisibility(View.GONE);

                            notifySdkVisibility(false);

                            return;
                        }

                        current = promotion;

                        render(promotion);
                    })
            );

        } catch (Exception e) {

            Log.e(TAG, "Could not request promotion from SDK client", e);

            current = null;

            removeAllViews();

            setVisibility(View.GONE);

            notifySdkVisibility(false);
        }
    }

    // ---------------------------------------------------------
    // RENDER
    // ---------------------------------------------------------

    private void render(IndieBoostPromotion promotion) {

        removeAllViews();

        configureTheme();
        configureCardBackground();

        setPadding(
                dp(11),
                dp(7),
                dp(11),
                dp(7)
        );

        setClickable(true);
        setFocusable(true);

        setContentDescription(
                "Open " + safeText(promotion.name, "app")
                        + " on Google Play"
        );

        setOnClickListener(v -> openPromotion(promotion));

        addAppIcon(promotion);

        addDivider();

        addPromotionText(promotion);

        addArrow();

        loaded = true;

        setVisibility(View.VISIBLE);

        Log.d(
                TAG,
                "Banner rendered; promotionId=" + promotion.promotionId
        );

        notifySdkVisibility(true);

        scheduleImpressionCheck();
    }

    // ---------------------------------------------------------
    // THEME
    // ---------------------------------------------------------

    private void configureTheme() {

        int nightMode =
                getResources().getConfiguration().uiMode
                        & Configuration.UI_MODE_NIGHT_MASK;

        darkTheme = nightMode == Configuration.UI_MODE_NIGHT_YES;

        if (darkTheme) {

            titleColor = 0xFFF7F7FF;
            descriptionColor = 0xFFB9C1DC;
            accentColor = 0xFFC3A4FF;
            iconBackgroundColor = 0xFF25264B;

        } else {

            titleColor = 0xFF171B3A;
            descriptionColor = 0xFF626982;
            accentColor = 0xFF6546D8;
            iconBackgroundColor = 0xFFF0EDFF;
        }
    }

    private void configureCardBackground() {

        int[] colors = darkTheme
                ? new int[]{
                    0xFF111A3B,
                    0xFF17133D,
                    0xFF211448
                }
                : new int[]{
                    0xFFFFFFFF,
                    0xFFFBFAFF,
                    0xFFF3F0FF
                };

        GradientDrawable card = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                colors
        );

        card.setCornerRadius(dp(19));

        card.setStroke(
                dp(1),
                darkTheme ? 0xFF7650D8 : 0xFFD5CDF5
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {

            GradientDrawable mask = new GradientDrawable();

            mask.setColor(0xFFFFFFFF);
            mask.setCornerRadius(dp(19));

            RippleDrawable ripple = new RippleDrawable(
                    ColorStateList.valueOf(
                            darkTheme ? 0x33B68CFF : 0x226546D8
                    ),
                    card,
                    mask
            );

            setBackground(ripple);

            setElevation(dp(darkTheme ? 4 : 3));

        } else {

            setBackground(card);
        }
    }

    // ---------------------------------------------------------
    // APP ICON
    // ---------------------------------------------------------

    private void addAppIcon(IndieBoostPromotion promotion) {

        ImageView icon = new ImageView(getContext());

        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);

        icon.setContentDescription(
                safeText(promotion.name, "App") + " app icon"
        );

        icon.setPadding(
                dp(2),
                dp(2),
                dp(2),
                dp(2)
        );

        GradientDrawable background = new GradientDrawable();

        background.setColor(iconBackgroundColor);
        background.setCornerRadius(dp(13));

        background.setStroke(
                dp(1),
                darkTheme ? 0xFF51418E : 0xFFE0DAFA
        );

        icon.setBackground(background);

        LayoutParams params = new LayoutParams(
                dp(50),
                dp(50)
        );

        params.rightMargin = dp(10);

        addView(icon, params);

        if (promotion.logoUrl != null
                && !promotion.logoUrl.trim().isEmpty()) {

            loadImage(promotion.logoUrl, icon);
        }
    }

    // ---------------------------------------------------------
    // DIVIDER
    // ---------------------------------------------------------

    private void addDivider() {

        View divider = new View(getContext());

        divider.setBackgroundColor(
                darkTheme ? 0x557E79B5 : 0x443F3B78
        );

        LayoutParams params = new LayoutParams(
                dp(1),
                dp(45)
        );

        params.rightMargin = dp(10);

        addView(divider, params);
    }

    // ---------------------------------------------------------
    // TITLE AND DESCRIPTION
    // ---------------------------------------------------------

    private void addPromotionText(IndieBoostPromotion promotion) {

        LinearLayout container = new LinearLayout(getContext());

        container.setOrientation(VERTICAL);
        container.setGravity(Gravity.CENTER_VERTICAL);

        LayoutParams containerParams = new LayoutParams(
                0,
                LayoutParams.WRAP_CONTENT,
                1f
        );

        addView(container, containerParams);

        // TITLE

        TextView title = new TextView(getContext());

        title.setText(
                safeText(promotion.name, "Discover this app")
        );

        title.setTextColor(titleColor);

        title.setTypeface(
                Typeface.DEFAULT,
                Typeface.BOLD
        );

        title.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                14
        );

        title.setMaxLines(2);

        title.setIncludeFontPadding(false);

        title.setLineSpacing(dp(1), 1f);

        title.setEllipsize(TextUtils.TruncateAt.END);

        container.addView(
                title,
                new LayoutParams(
                        LayoutParams.MATCH_PARENT,
                        LayoutParams.WRAP_CONTENT
                )
        );

        // DESCRIPTION

        TextView description = new TextView(getContext());

        description.setText(
                safeText(
                        promotion.description,
                        "Discover this indie app"
                )
        );

        description.setTextColor(descriptionColor);

        description.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                11
        );

        description.setMaxLines(2);

        description.setIncludeFontPadding(false);

        description.setLineSpacing(dp(1), 1f);

        description.setEllipsize(TextUtils.TruncateAt.END);

        LayoutParams descriptionParams = new LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
        );

        descriptionParams.topMargin = dp(4);

        container.addView(
                description,
                descriptionParams
        );
    }

    // ---------------------------------------------------------
    // SIMPLE CHEVRON - NO CIRCLE OR BUTTON
    // ---------------------------------------------------------

    private void addArrow() {

        TextView arrow = new TextView(getContext());

        // Unicode escape prevents text-encoding corruption.
	arrow.setText("\u203A");

        arrow.setGravity(Gravity.CENTER);

        arrow.setTextColor(
                darkTheme
                        ? 0xFFC3A4FF
                        : 0xFF6546D8
        );

        arrow.setTypeface(
                Typeface.DEFAULT,
                Typeface.BOLD
        );

        arrow.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                32
        );

        arrow.setIncludeFontPadding(false);

        LayoutParams params = new LayoutParams(
                dp(20),
                LayoutParams.MATCH_PARENT
        );

        params.leftMargin = dp(6);

        addView(arrow, params);
    }

    // ---------------------------------------------------------
    // CLICK
    // ---------------------------------------------------------

    private void openPromotion(IndieBoostPromotion promotion) {

        if (promotion == null || promotion.isExpired()) {
            return;
        }

        Log.d(
                TAG,
                "Promotion clicked; promotionId=" + promotion.promotionId
        );

        try {

            IndieBoost.requireClient().report("click", promotion);

            IndieBoostClient.openStore(
                    getContext(),
                    promotion.storeUrl
            );

        } catch (Exception e) {

            Log.e(TAG, "Could not process promotion click", e);
        }
    }

    // ---------------------------------------------------------
    // IMAGE LOADING
    // ---------------------------------------------------------

    private void loadImage(String imageUrl, ImageView target) {

        IMAGE_EXECUTOR.execute(() -> {

            HttpURLConnection connection = null;

            try {

                URL url = new URL(imageUrl);

                if (!"https".equalsIgnoreCase(url.getProtocol())) {
                    return;
                }

                connection = (HttpURLConnection) url.openConnection();

                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                connection.setInstanceFollowRedirects(true);

                try (InputStream input = connection.getInputStream()) {

                    Bitmap bitmap = BitmapFactory.decodeStream(input);

                    if (bitmap != null) {

                        target.post(() -> {

                            if (target.getParent() != null) {
                                target.setImageBitmap(bitmap);
                            }
                        });
                    }
                }

            } catch (Exception e) {

                Log.w(
                        TAG,
                        "Optional promotion image could not be loaded: "
                                + e.getClass().getSimpleName()
                );

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    // ---------------------------------------------------------
    // IMPRESSION TRACKING
    // ---------------------------------------------------------

    private void scheduleImpressionCheck() {

        removeCallbacks(impressionCheck);

        postDelayed(impressionCheck, 1000L);
    }

    private void checkAndReportImpression() {

        IndieBoostPromotion promotion = current;

        if (!loaded || promotion == null || promotion.isExpired()
                || impressionReported) {
            visibleSinceElapsedMs = 0L;
            return;
        }

        if (isActuallyViewable()) {

            long now = android.os.SystemClock.elapsedRealtime();

            if (visibleSinceElapsedMs == 0L) {
                visibleSinceElapsedMs = now;
            }

            long visibleDuration = now - visibleSinceElapsedMs;

            if (visibleDuration >= 10000L) {

                impressionReported = true;

                Log.d(TAG,
                        "10-second viewable impression confirmed; promotionId="
                                + promotion.promotionId);

                try {
                    IndieBoost.requireClient().report("impression", promotion);
                } catch (Exception e) {
                    Log.e(TAG, "Could not report impression", e);
                }

                return;
            }

        } else {
            // Visibility must be continuous. Restart after any hidden interval.
            visibleSinceElapsedMs = 0L;
        }

        if (isAttachedToWindow()) {
            postDelayed(impressionCheck, 1000L);
        }
    }

    private boolean isActuallyViewable() {

        if (!isShown()
                || getWindowVisibility() != View.VISIBLE
                || getAlpha() <= 0f) {

            return false;
        }

        Rect visible = new Rect();

        if (!getGlobalVisibleRect(visible)) {
            return false;
        }

        long fullArea =
                (long) getWidth() * getHeight();

        long visibleArea =
                (long) visible.width() * visible.height();

        if (fullArea <= 0 || visibleArea * 2L < fullArea) {
            return false;
        }

        return !isMostlyCoveredByLaterSibling(visible);
    }

    private boolean isMostlyCoveredByLaterSibling(Rect bannerRect) {

        View node = this;

        ViewParent parent = node.getParent();

        while (parent instanceof ViewGroup) {

            ViewGroup group = (ViewGroup) parent;

            int index = group.indexOfChild(node);

            long bannerArea =
                    (long) bannerRect.width() * bannerRect.height();

            for (int i = index + 1;
                 i < group.getChildCount();
                 i++) {

                View sibling = group.getChildAt(i);

                if (sibling.getVisibility() != View.VISIBLE
                        || sibling.getAlpha() <= 0f) {

                    continue;
                }

                if (sibling.getZ() < node.getZ()) {
                    continue;
                }

                Rect siblingRect = new Rect();

                if (!sibling.getGlobalVisibleRect(siblingRect)) {
                    continue;
                }

                Rect overlap = new Rect(bannerRect);

                if (overlap.intersect(siblingRect)) {

                    long overlapArea =
                            (long) overlap.width() * overlap.height();

                    if (overlapArea * 2L >= bannerArea) {
                        return true;
                    }
                }
            }

            node = group;

            parent = group.getParent();
        }

        return false;
    }

    // ---------------------------------------------------------
    // VIEW LIFECYCLE
    // ---------------------------------------------------------

    @Override
    protected void onAttachedToWindow() {

        super.onAttachedToWindow();

        if (loaded && !impressionReported) {
            scheduleImpressionCheck();
        }
    }

    @Override
    protected void onDetachedFromWindow() {

        visibleSinceElapsedMs = 0L;
        removeCallbacks(impressionCheck);

        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {

        super.onWindowVisibilityChanged(visibility);

        if (visibility != View.VISIBLE) {
            visibleSinceElapsedMs = 0L;
            removeCallbacks(impressionCheck);
        } else if (loaded && !impressionReported) {
            scheduleImpressionCheck();
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {

        super.onVisibilityChanged(changedView, visibility);

        if (visibility != View.VISIBLE) {
            visibleSinceElapsedMs = 0L;
            removeCallbacks(impressionCheck);
        } else if (loaded && !impressionReported) {
            scheduleImpressionCheck();
        }
    }

    public boolean hasPromotion() {

        return loaded
                && current != null
                && !current.isExpired();
    }

    // ---------------------------------------------------------
    // HELPERS
    // ---------------------------------------------------------

    private String safeText(String value, String fallback) {

        return value == null || value.trim().isEmpty()
                ? fallback
                : value.trim();
    }

    private int dp(int value) {

        return (int) (
                value * getResources().getDisplayMetrics().density
                        + 0.5f
        );
    }
}