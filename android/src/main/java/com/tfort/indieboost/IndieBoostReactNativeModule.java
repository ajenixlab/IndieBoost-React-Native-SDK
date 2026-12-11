
package com.tfort.indieboost;

import com.facebook.react.bridge.Promise;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;

public final class IndieBoostReactNativeModule extends ReactContextBaseJavaModule {

    public IndieBoostReactNativeModule(ReactApplicationContext context) {
        super(context);
    }

    @Override
    public String getName() {
        return "IndieBoost";
    }

    @ReactMethod
    public void initialize(String appKey, String apiBaseUrl, Promise promise) {
        try {
            ReactApplicationContext context = getReactApplicationContext();

            IndieBoost.initializeForPlatform(
                context,
                appKey,
                apiBaseUrl,
                "react-native"
            );

            IndieBoostReactNativeBannerManager.reloadAll();

            promise.resolve(true);

        } catch (Exception error) {
            promise.reject(
                "INDIE_BOOST_INIT_FAILED",
                error.getMessage(),
                error
            );
        }
    }

    @ReactMethod
    public void isInitialized(Promise promise) {
        promise.resolve(IndieBoost.isInitialized());
    }

    @ReactMethod
    public void reloadBanner() {
        IndieBoostReactNativeBannerManager.reloadAll();
    }

    @ReactMethod
    public void shutdown(Promise promise) {
        try {
            IndieBoostReactNativeBannerManager.removeAll();
            IndieBoost.shutdown();
            promise.resolve(true);

        } catch (Exception error) {
            promise.reject(
                "INDIE_BOOST_SHUTDOWN_FAILED",
                error.getMessage(),
                error
            );
        }
    }
}
