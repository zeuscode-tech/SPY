# Stage 04: Android test ads

This is a Google **demo-ID-only**, Android-debug prototype. Debug sources contain a
local Capacitor bridge for [Google Mobile Ads](https://developers.google.com/admob/android/quick-start);
no npm bridge is added because this must exclude the SDK and its manifest entirely from release.
Release and web have no ads bridge, demo ID, consent requests or ad entry point.
No release signing or version settings are changed.

1. Install the debug APK on an emulator or test phone. No AdMob account or real ad unit is needed.
2. Open Settings, then select **Включить тестовую рекламу**. The opt-in is in memory and defaults off.
   [Google UMP](https://developers.google.com/admob/android/privacy) determines whether requests
   are allowed. If UMP requires privacy options, the settings screen provides the entry point.
   Missing connectivity, failed consent checks or no fill never prevent a game.
3. Complete three rounds. Use the results screen's main-menu action after round three.
   Only a previously loaded ad can show. No ad appears during play, role reveal,
   timer expiry, replay, or device Back. An unavailable opportunity expires.
4. Confirm the full-screen creative is labelled Test Ad. Frequency: at most every third
   completed round and at least five minutes from the previous shown ad in this session.
   Close the ad; the game remains in the menu. Repeat without internet to verify gameplay.
   No creative is expected on an offline device or if the consent service does not allow ads.

SDK loads are asynchronous and cannot later trigger a display. The bridge checks that the
app has focus and the request is fresh. The policy accepts a verified ad-free entitlement
for a later billing stage; this stage does not provide any entitlement or sell anything.

Before enabling a production build, separately approve real account/ad-unit identifiers,
consent messages and region testing, current advertising and age/audience policies,
Data Safety, privacy policy, and the published Play signing/version path. The Android demo
app ID cannot validate a specific publisher's production UMP message or configuration.
