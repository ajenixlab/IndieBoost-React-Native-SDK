# Android native implementation

This module is autolinked by React Native through `react-native.config.js`.

It contains the existing Indie Boost Android core Java implementation plus:
- `IndieBoostReactNativeModule` for initialization and lifecycle methods.
- `IndieBoostReactNativeBannerManager` for the native banner view and visibility events.
- `IndieBoostReactNativePackage` for React Native package registration.

The adapter initializes the shared client with platform `react-native`. Do not replace this with `android`; backend platform attribution depends on it.

The host app must rebuild its Android binary after package installation. No manual `MainApplication` registration is required when React Native autolinking is working.
