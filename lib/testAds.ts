import { Capacitor, registerPlugin } from "@capacitor/core";
import { isRoundAdOpportunity } from "./adCadence";

export type TestAdsStatus = { enabled: boolean; canRequestAds: boolean; privacyRequired: boolean };
interface TestAdsBridge {
  status(): Promise<TestAdsStatus>;
  prepare(): Promise<TestAdsStatus>;
  disable(): Promise<TestAdsStatus>;
  leaveSettings(): Promise<void>;
  privacyOptions(): Promise<TestAdsStatus>;
  tryShow(request: { round: number; timestamp: number }): Promise<void>;
}

const name = "SpyAdsTest";
export const testAds = registerPlugin<TestAdsBridge>(name);

export function isDebugAdsAvailable(): boolean {
  return Capacitor.getPlatform() === "android" && Capacitor.isPluginAvailable(name);
}

export function maybeShowRoundTestAd(round: number, hasVerifiedAdFree = false): void {
  if (!isDebugAdsAvailable() || !isRoundAdOpportunity(round, hasVerifiedAdFree)) return;
  if (document.visibilityState !== "visible" || navigator.onLine === false) return;
  void testAds.tryShow({ round, timestamp: Date.now() }).catch(() => {
    // The user has already left the round; test ads never own gameplay navigation.
  });
}
