
package com.tfort.indieboost;

import android.util.Log;
import android.view.View;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.ReactContext;
import com.facebook.react.uimanager.SimpleViewManager;
import com.facebook.react.uimanager.ThemedReactContext;
import com.facebook.react.uimanager.annotations.ReactProp;
import com.facebook.react.uimanager.events.RCTEventEmitter;
import com.facebook.react.common.MapBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class IndieBoostReactNativeBannerManager
        extends SimpleViewManager<IndieBoostBanner> {

    private static final String TAG = "IndieBoost";
    private static final String REACT_CLASS = "RCTIndieBoostBanner";

    private static final Set<IndieBoostBanner> VIEWS =
            Collections.newSetFromMap(new WeakHashMap<>());

    private static final Map<IndieBoostBanner, Boolean> ENABLED =
            new WeakHashMap<>();

    @Override
    public String getName() {
        return REACT_CLASS;
    }

    @Override
    protected IndieBoostBanner createViewInstance(ThemedReactContext context) {
        IndieBoostBanner banner = new IndieBoostBanner(context);

        synchronized (VIEWS) {
            VIEWS.add(banner);
        }

        banner.setOnVisibilityChangeListenerForSdk(visible ->
                dispatchVisibility((ReactContext) context, banner, visible)
        );

        return banner;
    }

    @ReactProp(name = "enabled", defaultBoolean = true)
    public void setEnabled(IndieBoostBanner view, boolean enabled) {
        synchronized (ENABLED) {
            ENABLED.put(view, enabled);
        }

        if (!enabled) {
            view.setVisibility(View.GONE);
            dispatchVisibility((ReactContext) view.getContext(), view, false);
            return;
        }

        if (!IndieBoost.isInitialized()) {
            Log.d(TAG, "Banner load deferred until SDK initialization");
            return;
        }

        view.post(view::load);
    }

    private static void dispatchVisibility(
            ReactContext context,
            IndieBoostBanner banner,
            boolean visible
    ) {
        if (banner.getId() == View.NO_ID) return;

        com.facebook.react.bridge.WritableMap payload = Arguments.createMap();
        payload.putBoolean("visible", visible);

        context.getJSModule(RCTEventEmitter.class)
                .receiveEvent(banner.getId(), "topVisibilityChange", payload);
    }

    @Override
    public Map<String, Object> getExportedCustomDirectEventTypeConstants() {
        return MapBuilder.of(
                "topVisibilityChange",
                MapBuilder.of("registrationName", "onVisibilityChange")
        );
    }

    static void reloadAll() {
        ArrayList<IndieBoostBanner> snapshot;

        synchronized (VIEWS) {
            snapshot = new ArrayList<>(VIEWS);
        }

        if (!IndieBoost.isInitialized()) {
            Log.d(TAG, "Banner reload skipped; SDK not initialized");
            return;
        }

        for (IndieBoostBanner banner : snapshot) {
            boolean enabled;

            synchronized (ENABLED) {
                enabled = Boolean.TRUE.equals(ENABLED.get(banner));
            }

            if (enabled) {
                Log.d(TAG, "Reloading mounted React Native banner");
                banner.post(banner::load);
            }
        }
    }

    static void removeAll() {
        ArrayList<IndieBoostBanner> snapshot;

        synchronized (VIEWS) {
            snapshot = new ArrayList<>(VIEWS);
            VIEWS.clear();
        }

        synchronized (ENABLED) {
            ENABLED.clear();
        }

        for (IndieBoostBanner banner : snapshot) {
            banner.setVisibility(View.GONE);
        }
    }

    @Override
    public void onDropViewInstance(IndieBoostBanner view) {
        synchronized (VIEWS) {
            VIEWS.remove(view);
        }

        synchronized (ENABLED) {
            ENABLED.remove(view);
        }

        view.setOnVisibilityChangeListenerForSdk(null);
        super.onDropViewInstance(view);
    }
}
