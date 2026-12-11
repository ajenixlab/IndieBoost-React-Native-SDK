import React, {useCallback, useState} from 'react';
import {
  NativeModules,
  Platform,
  requireNativeComponent,
  StyleProp,
  ViewStyle,
  NativeSyntheticEvent,
} from 'react-native';

export type IndieBoostOptions = {
  /** App-specific SDK key generated in the TforT Indie Boost dashboard. */
  appKey: string;
  /** Defaults to https://api.tfort.cloud. */
  apiBaseUrl?: string;
};

type NativeVisibilityEvent = NativeSyntheticEvent<{visible: boolean}>;
type NativeBannerProps = {
  enabled?: boolean;
  onVisibilityChange?: (event: NativeVisibilityEvent) => void;
  style?: StyleProp<ViewStyle>;
};

const NativeBanner = Platform.OS === 'android'
  ? requireNativeComponent<NativeBannerProps>('RCTIndieBoostBanner')
  : null;

const NativeIndieBoost = NativeModules.IndieBoost as {
  initialize(appKey: string, apiBaseUrl: string): Promise<boolean>;
  isInitialized(): Promise<boolean>;
  reloadBanner(): void;
  shutdown(): Promise<boolean>;
} | undefined;

let initialized = false;

/** Initialize once near application startup. Android only. */
export async function initialize(options: IndieBoostOptions): Promise<void> {
  if (Platform.OS !== 'android') {
    throw new Error('Indie Boost React Native currently supports Android only.');
  }
  if (!options?.appKey?.trim()) {
    throw new Error('Indie Boost appKey is required.');
  }
  if (!NativeIndieBoost) {
    throw new Error('Indie Boost native module is unavailable. Rebuild the Android app after installing the package.');
  }
  if (initialized) return;
  await NativeIndieBoost.initialize(options.appKey.trim(), options.apiBaseUrl?.trim() || 'https://api.tfort.cloud');
  initialized = true;
}

export async function isInitialized(): Promise<boolean> {
  if (Platform.OS !== 'android' || !NativeIndieBoost) return false;
  return initialized || NativeIndieBoost.isInitialized();
}

/** Reload every mounted Indie Boost placement. */
export function reloadBanner(): void {
  if (Platform.OS === 'android' && NativeIndieBoost) NativeIndieBoost.reloadBanner();
}

/** Intended for tests or controlled teardown, not normal screen navigation. */
export async function shutdown(): Promise<void> {
  if (Platform.OS === 'android' && NativeIndieBoost) await NativeIndieBoost.shutdown();
  initialized = false;
}

export type IndieBoostBannerProps = {
  /** Placement height in dp while a promotion is available. Defaults to 88. */
  height?: number;
  /** Set false to disable this placement. */
  enabled?: boolean;
  /** Optional container styling. Width defaults to 100%. */
  style?: StyleProp<ViewStyle>;
};

/** Collapses to zero height when no promotion is available. */
export function IndieBoostBanner({height = 88, enabled = true, style}: IndieBoostBannerProps): React.JSX.Element | null {
  const [visible, setVisible] = useState(false);
  const onVisibilityChange = useCallback((event: NativeVisibilityEvent) => {
    setVisible(Boolean(event.nativeEvent?.visible));
  }, []);

  if (Platform.OS !== 'android' || !NativeBanner) return null;

  return (
    <NativeBanner
      enabled={enabled}
      onVisibilityChange={onVisibilityChange}
      style={[{width: '100%', height: enabled && visible ? height : 0, overflow: 'hidden'}, style, {height: enabled && visible ? height : 0}]}
    />
  );
}
