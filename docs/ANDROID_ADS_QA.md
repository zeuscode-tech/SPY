# Android test ads: independent acceptance

Use a disposable Debug APK and synthetic game data. Do not install over a
personal game or sign a release. Play, web, and release ads stay disabled.

## Android smoke, network off

The CI run starts the app and runs the regular smoke with ads opted out.
A separate run on a fresh emulator/app install can opt in while offline:

```sh
adb shell pm clear com.quantumLimited.SPY
adb shell am start -W -n com.quantumLimited.SPY/.MainActivity
SPY_TEST_OFFLINE_ADS=1 node scripts/smoke-android-webview.mjs
```

**Warning:** `pm clear` erases the chosen device's app data. Use it only on a
disposable dedicated test emulator. The script saves PNG and JSON evidence in
`smoke-artifacts/`; preserve the first run's folder before running it again.
With the flag set, the test must assert the actual Debug adapter reports
no ad requests and the game can start another round after the third
completed round's **В главное меню**. It checks the real Android activity
rather than accepting only a still-alive WebView.

## Online test impression: separate, not an offline-pass criterion

1. Start the same Debug APK on an internet-connected test emulator or phone.
   Confirm no ad appears on launch. Opt in in Settings and use the Google
   test consent flow where shown. Never use a production ad unit for this test.
2. Finish round 1 and round 2; use **В главное меню**. Neither exit should
   show an interstitial. Changing roles or pressing Android Back must not
   show one. Keep the app foregrounded and stable between rounds.
3. Finish round 3, confirm the results remain visible, then tap
   **В главное меню**. Do not repeatedly trigger requests. A ready Google
   test interstitial should appear only after this tap, never after a
   late asynchronous callback during the next game. Screenshot the
   **Test Ad** label and record the before/after native foreground activity.
4. Dismiss the ad using its close control. Start another complete game.
   If a test impression was confirmed, repeat through round 6 within
   five minutes and verify no second impression. Replay stays ad-free.
5. If no labeled test ad was observed, record either confirmed SDK no-fill
   (only with a corresponding SDK outcome), consent/network unavailable,
   or `NOT_TESTED: no impression observed; cause unknown`. A no-fill result
   can verify graceful continuation, not successful ad display. Do not
   substitute a mocked ad, a screenshot from another build, or app setup
   remaining visible as evidence of a real impression.

Keep test app identity, commit, APK build type, emulator API/device, Google
consent outcome, screenshots and native foreground evidence in the report.
Don't capture account identifiers or real player names.
