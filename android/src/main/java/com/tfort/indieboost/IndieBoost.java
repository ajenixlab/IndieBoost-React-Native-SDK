package com.tfort.indieboost;

import android.content.Context;

/** Public entry point for the TforT Indie Boost Android SDK. */
public final class IndieBoost {
    private static volatile IndieBoostClient client;
    private IndieBoost() {}

    public static synchronized void initialize(Context context, String clientKey) {
        initialize(context, clientKey, IndieBoostConfig.DEFAULT_API_BASE_URL);
    }

    public static synchronized void initialize(Context context, String clientKey, String apiBaseUrl) {
        initializeInternal(context, clientKey, apiBaseUrl, "android");
    }

    public static synchronized void initializeForPlatform(Context context, String clientKey, String apiBaseUrl, String platform) {
        initializeInternal(context, clientKey, apiBaseUrl, platform);
    }

    private static void initializeInternal(Context context, String clientKey, String apiBaseUrl, String platform) {
        if (context == null) throw new IllegalArgumentException("context is required");
        if (clientKey == null || clientKey.trim().isEmpty()) throw new IllegalArgumentException("clientKey is required");
        String base = apiBaseUrl == null || apiBaseUrl.trim().isEmpty() ? IndieBoostConfig.DEFAULT_API_BASE_URL : apiBaseUrl.trim();
        if (!base.startsWith("https://") && !base.startsWith("http://10.0.2.2")) {
            throw new IllegalArgumentException("Use HTTPS for the Indie Boost API URL");
        }
        if (client != null) return;
        client = new IndieBoostClient(context, clientKey.trim(), base, platform);
        client.heartbeat();
    }

    static IndieBoostClient requireClient() {
        IndieBoostClient c = client;
        if (c == null) throw new IllegalStateException("Call IndieBoost.initialize() before adding IndieBoostBanner");
        return c;
    }

    public static boolean isInitialized() { return client != null; }

    /** Intended for tests and controlled SDK teardown, not normal app lifecycle. */
    public static synchronized void shutdown() {
        IndieBoostClient c = client;
        client = null;
        if (c != null) c.shutdown();
    }
}
