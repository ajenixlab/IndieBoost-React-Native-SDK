package com.tfort.indieboost;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Internal HTTP and event client. Server remains authoritative for eligibility and rotation. */
final class IndieBoostClient {
    private static final String TAG = "IndieBoost";
    private static final int MAX_QUEUED_EVENTS = 200;

    interface Callback { void onResult(IndieBoostPromotion promotion); }

    private final Context context;
    private final String key;
    private final String baseUrl;
    private final String platform;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final SharedPreferences prefs;

    private boolean flushScheduled;

    IndieBoostClient(Context context, String key, String baseUrl) {
        this(context, key, baseUrl, "android");
    }

    IndieBoostClient(Context context, String key, String baseUrl, String platform) {
        this.context = context.getApplicationContext();
        this.key = key;
        this.baseUrl = trimBase(baseUrl);
        this.platform = platform == null || platform.trim().isEmpty() ? "android" : platform.trim();
        this.prefs = this.context.getSharedPreferences("indie_boost_sdk_v1", Context.MODE_PRIVATE);
        Log.d(TAG, "Client created; package=" + this.context.getPackageName()
                + ", sdk=" + IndieBoostConfig.SDK_VERSION
                + ", apiConfigured=" + !this.baseUrl.isEmpty());
    }

    void requestPromotion(Callback callback) {
        if (callback == null) return;
        // Every banner placement gets a distinct delivery token. Reusing a cached
        // token across AndroidView recreation could create duplicate exposure while
        // the backend correctly counts only one impression.
        executor.execute(() -> performPromotionRequest(callback));
    }

    private void performPromotionRequest(Callback callback) {
        IndieBoostPromotion result = null;
        try {
            JSONObject body = new JSONObject();
            body.put("sdk_version", IndieBoostConfig.SDK_VERSION);
            body.put("package_name", context.getPackageName());
            body.put("platform", platform);
            body.put("platform_version", Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE);
            body.put("request_id", UUID.randomUUID().toString());

            Log.d(TAG, "POST /indie-boost/sdk/promotion; package=" + context.getPackageName());
            JSONObject response = post("/indie-boost/sdk/promotion", body);

            boolean available = response.optBoolean("available", false);
            Log.d(TAG, "Promotion response received; available=" + available);

            if (!available) {
                String reason = response.optString("reason", "not_provided");
                Log.d(TAG, "No promotion available; reason=" + reason);
                enqueueEvent("no_fill", null);
            } else {
                JSONObject p = response.optJSONObject("promotion");
                if (p == null) p = response;

                long promotionId = firstLong(p, "promotion_id", "id");
                long appId = firstLong(p, "app_id", "promoted_app_id");
                String name = firstString(p, "name", "app_name", "title");
                String category = firstString(p, "category");
                String description = firstString(p, "description", "short_description");
                String logoUrl = firstString(p, "logo_url", "icon_url", "image_url", "app_icon_url");
                String storeUrl = firstString(p, "store_url", "play_store_url", "playstore_url", "url");
                long expiresAt = firstLong(p, "expires_at_epoch_ms", "expiry_epoch_ms", "expires_at_ms");
                String deliveryToken = firstString(p, "delivery_token", "token");

                if (promotionId <= 0 || appId <= 0 || name.isEmpty()
                        || storeUrl.isEmpty() || deliveryToken.isEmpty()) {
                    throw new IllegalStateException("Promotion response is missing required fields");
                }

                IndieBoostPromotion promotion = new IndieBoostPromotion(
                        promotionId, appId, name, category, description, logoUrl,
                        storeUrl, expiresAt, deliveryToken
                );
                if (promotion.isExpired()) {
                    throw new IllegalStateException("Server returned an expired promotion");
                }

                enqueueEvent("promotion_received", promotion);
                result = promotion;
                Log.d(TAG, "Promotion parsed successfully; promotionId=" + promotionId);
            }
        } catch (Exception e) {
            Log.e(TAG, "Promotion request failed: " + safeMessage(e), e);
        } finally {
            flushQueuedEvents();
            if (callback != null) {
                IndieBoostPromotion finalResult = result;
                try {
                    callback.onResult(finalResult);
                } catch (Exception e) {
                    Log.e(TAG, "Promotion callback failed", e);
                }
            }
        }
    }

    void report(String eventType, IndieBoostPromotion promotion) {
        enqueueEvent(eventType, promotion);
        flushQueuedEvents();
    }

    void heartbeat() {
        Log.d(TAG, "Queueing SDK heartbeat");
        enqueueEvent("heartbeat", null);
        flushQueuedEvents();
    }

    private void enqueueEvent(String eventType, IndieBoostPromotion promotion) {
        try {
            JSONObject event = new JSONObject();
            event.put("event_id", UUID.randomUUID().toString());
            event.put("event_type", eventType);
            event.put("promotion_id", promotion == null ? 0L : promotion.promotionId);
            if (promotion != null) event.put("delivery_token", promotion.deliveryToken);
            event.put("sdk_version", IndieBoostConfig.SDK_VERSION);
            event.put("package_name", context.getPackageName());
            event.put("platform", platform);
            event.put("platform_version", Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE);

            synchronized (prefs) {
                JSONArray queue = new JSONArray(prefs.getString("event_queue", "[]"));
                if (queue.length() >= MAX_QUEUED_EVENTS) queue.remove(0);
                queue.put(event);
                prefs.edit().putString("event_queue", queue.toString()).apply();
            }
            Log.d(TAG, "Event queued: " + eventType);
        } catch (Exception e) {
            Log.e(TAG, "Could not queue event " + eventType, e);
        }
    }

    private void flushQueuedEvents() {
        synchronized (this) {
            if (flushScheduled || executor.isShutdown()) return;
            flushScheduled = true;
        }
        executor.execute(() -> {
            try {
                JSONArray queue;
                synchronized (prefs) {
                    queue = new JSONArray(prefs.getString("event_queue", "[]"));
                }
                if (queue.length() == 0) return;

                Log.d(TAG, "Sending queued SDK events; count=" + queue.length());
                JSONArray remaining = new JSONArray();
                boolean stopAfterFailure = false;
                for (int i = 0; i < queue.length(); i++) {
                    JSONObject event = queue.optJSONObject(i);
                    if (event == null) continue;
                    String type = event.optString("event_type", "unknown");
                    if (!stopAfterFailure) {
                        try {
                            post("/indie-boost/sdk/events", event);
                            Log.d(TAG, "Event accepted by server: " + type);
                            continue;
                        } catch (Exception e) {
                            Log.e(TAG, "Event delivery failed: " + type + "; " + safeMessage(e));
                            stopAfterFailure = true;
                        }
                    }
                    remaining.put(event);
                }
                synchronized (prefs) {
                    prefs.edit().putString("event_queue", remaining.toString()).apply();
                }
                Log.d(TAG, "Event flush finished; remaining=" + remaining.length());
            } catch (Exception e) {
                Log.e(TAG, "Event queue processing failed", e);
            } finally {
                synchronized (this) { flushScheduled = false; }
            }
        });
    }

    static void openStore(Context context, String storeUrl) {
        try {
            Uri uri = Uri.parse(storeUrl);
            String scheme = uri.getScheme();
            if (!"https".equalsIgnoreCase(scheme) && !"market".equalsIgnoreCase(scheme)) {
                Log.w(TAG, "Blocked non-store URL scheme");
                return;
            }
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Could not open promotion store URL", e);
        }
    }

    private JSONObject post(String path, JSONObject body) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(baseUrl + path);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout((int) IndieBoostConfig.DEFAULT_TIMEOUT_MS);
            connection.setReadTimeout((int) IndieBoostConfig.DEFAULT_TIMEOUT_MS);
            connection.setDoOutput(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("X-Indie-Boost-Key", key);
            connection.setRequestProperty("X-Indie-Boost-SDK", IndieBoostConfig.SDK_VERSION);

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            Log.d(TAG, "HTTP POST " + path + " (" + payload.length + " bytes)");
            try (OutputStream out = connection.getOutputStream()) { out.write(payload); }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String response = "";
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    StringBuilder text = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) text.append(line);
                    response = text.toString();
                }
            }
            Log.d(TAG, "HTTP " + status + " for " + path + "; responseBytes=" + response.length());
            if (status < 200 || status >= 300) {
                // Do not log response bodies: server error details may contain sensitive data.
                throw new IllegalStateException("Indie Boost HTTP " + status + " at " + path);
            }
            if (response.isEmpty()) throw new IllegalStateException("Empty response from " + path);
            return new JSONObject(response);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static long firstLong(JSONObject json, String... keys) {
        for (String key : keys) {
            Object value = json.opt(key);
            if (value instanceof Number) return ((Number) value).longValue();
            if (value != null) {
                try { return Long.parseLong(String.valueOf(value)); }
                catch (NumberFormatException ignored) { }
            }
        }
        return 0L;
    }

    private static String firstString(JSONObject json, String... keys) {
        for (String key : keys) {
            String value = json.optString(key, "");
            if (!value.isEmpty() && !"null".equalsIgnoreCase(value)) return value;
        }
        return "";
    }

    private static String trimBase(String value) {
        String base = value == null ? "" : value.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base;
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null ? e.getClass().getSimpleName() : message;
    }

    void shutdown() {
        Log.d(TAG, "Shutting down SDK client");
        executor.shutdown();
    }
}
