# Indie Boost for React Native

TforT Indie Boost is a native Android promotion banner for React Native applications. This package embeds the existing Indie Boost Android SDK core and exposes it through a React Native native module and native view manager. Promotion selection, HTTPS requests, event queuing, click handling, caching and impression validation remain native; JavaScript only initializes the SDK and places the banner.

**Platform support: Android only.** iOS currently returns no banner component and `initialize()` rejects with an explicit unsupported-platform error. Do not install this package expecting iOS support.

## Requirements

- React Native 0.70 or later (New Architecture disabled or enabled through the legacy native-module interop layer)
- Android minSdk 21+
- Android Gradle Plugin compatible with the host React Native project
- Java 17 toolchain

## Install

From npm when published:

```bash
npm install indie-boost-react-native
```

Or install from a local folder while developing:

```bash
npm install ../indie_boost/react-native
```

Autolinking registers the Android native module and banner view. Rebuild the Android application after installation; Metro reload/hot reload alone is not sufficient.

```bash
cd android
./gradlew clean
cd ..
npx react-native run-android
```

On Windows PowerShell use `gradlew.bat clean` from the `android` folder.

## Plug-and-play setup

Generate an App SDK Key for the exact Android application in the TforT Indie Boost dashboard. Initialize once near the application root:

```tsx
import React, {useEffect} from 'react';
import {View} from 'react-native';
import {initialize, IndieBoostBanner} from 'indie-boost-react-native';

const INDIE_BOOST_APP_KEY = 'YOUR_APP_SDK_KEY';

export default function App() {
  useEffect(() => {
    initialize({appKey: INDIE_BOOST_APP_KEY}).catch(error => {
      // Log a generic integration error; never print the app key.
      console.warn('Indie Boost initialization failed:', error.message);
    });
  }, []);

  return (
    <View style={{flex: 1}}>
      {/* Your app screens */}
      <View style={{flex: 1}} />
      <IndieBoostBanner />
    </View>
  );
}
```

The banner component is collapsed to zero height while loading and when the server returns no eligible promotion. When a valid promotion is available, it expands to its default 88 dp height. It renders the existing native banner design and opens the promotion's HTTPS store link after a user tap.

Optional placement height and styling:

```tsx
<IndieBoostBanner height={96} style={{marginHorizontal: 12}} />
```

Disable a placement:

```tsx
<IndieBoostBanner enabled={false} />
```

## API

### `initialize({ appKey, apiBaseUrl? })`

Initializes the SDK once. `apiBaseUrl` defaults to `https://api.tfort.cloud`. The native SDK identifies requests and events as `react-native`, not `android`.

### `<IndieBoostBanner height? enabled? style? />`

Native Android banner placement. Add it once in the screen/layout where the banner should appear. The placement collapses when no promotion is available.

### `reloadBanner()`

Reloads all currently mounted placements.

### `isInitialized()`

Returns whether the native SDK has initialized.

### `shutdown()`

For tests or controlled app teardown only. Do not call during ordinary screen navigation.

## Backend contract

The SDK uses the existing endpoints:

- `POST /indie-boost/sdk/promotion`
- `POST /indie-boost/sdk/events`

Authentication uses `X-Indie-Boost-Key`. Requests include the host Android package name, platform `react-native`, SDK version and Android release. Events are queued locally and retried after delivery failure. The server remains authoritative for eligibility, validation and exchange credits.

The native banner reports an impression only after it has been continuously visible for at least 10 seconds and at least 50% of its area is visible, with best-effort sibling occlusion checks. A promotion response alone is not an impression. Clicks are reported only after a user tap.

## Android permissions and privacy

The SDK requires only `android.permission.INTERNET`. It does not request location, contacts, phone state, advertising ID, usage access, overlay, or app-inventory permissions.

## Troubleshooting

**`Native module IndieBoost is unavailable`**

- Confirm the package is installed in the app workspace.
- Confirm Android autolinking sees the package (`npx react-native config`).
- Fully rebuild the native Android app; a Metro reload is insufficient.

**Banner remains collapsed**

- Confirm the App Key belongs to this exact Android package/application ID.
- Confirm the app is enabled for Indie Boost and eligible published promotions exist.
- Confirm the device can reach `https://api.tfort.cloud`.
- Inspect Android Logcat using the `IndieBoost` tag. The SDK never logs the App Key or delivery token.

**No iOS banner**

Expected: this release is Android-only. iOS support is not included in this package.

## Version

React Native package `0.2.1`; embedded native Indie Boost core `0.2.1`.
