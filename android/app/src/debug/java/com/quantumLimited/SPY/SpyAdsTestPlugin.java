package com.quantumLimited.SPY;

import android.app.Activity;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.SystemClock;
import androidx.annotation.NonNull;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

@CapacitorPlugin(name = "SpyAdsTest")
public class SpyAdsTestPlugin extends Plugin {
    private static final String TEST_UNIT = "ca-app-pub-3940256099942544/1033173712";
    private static final long COOLDOWN = 300_000;
    private static final long MAX_CACHE_AGE = 50 * 60_000;
    private boolean enabled, updating, consentVerified, initialising, initialised, loading, showing;
    private long readyAt;
    private long lastShown = Long.MIN_VALUE;
    private int lastAttempt;
    private InterstitialAd ready;

    private ConsentInformation consent() {
        return UserMessagingPlatform.getConsentInformation(getContext());
    }

    private boolean online() {
        ConnectivityManager manager = (ConnectivityManager)
            getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) return false;
        NetworkCapabilities network = manager.getNetworkCapabilities(manager.getActiveNetwork());
        return network != null && network.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private boolean focused(Activity activity) {
        return !activity.isFinishing() && !activity.isDestroyed() && activity.hasWindowFocus();
    }

    private boolean privacyRequired() {
        return consent().getPrivacyOptionsRequirementStatus()
            == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED;
    }

    private void report(PluginCall call) {
        JSObject result = new JSObject();
        result.put("enabled", enabled);
        result.put("canRequestAds", consentVerified && consent().canRequestAds());
        result.put("privacyRequired", privacyRequired());
        call.resolve(result);
    }

    @PluginMethod
    public void status(PluginCall call) {
        getActivity().runOnUiThread(() -> report(call));
    }

    @PluginMethod
    public void prepare(PluginCall call) {
        Activity activity = getActivity();
        activity.runOnUiThread(() -> {
            enabled = true;
            if (updating || !online() || !focused(activity)) {
                report(call);
                return;
            }
            updating = true;
            consentVerified = false;
            ready = null;
            consent().requestConsentInfoUpdate(activity, new ConsentRequestParameters.Builder().build(),
                () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, error -> {
                    consentVerified = error == null && consent().canRequestAds();
                    updating = false;
                    preload();
                    report(call);
                }), error -> {
                    updating = false;
                    report(call);
                });
        });
    }

    @PluginMethod
    public void privacyOptions(PluginCall call) {
        Activity activity = getActivity();
        activity.runOnUiThread(() -> {
            if (updating || showing || !online() || !focused(activity) || !privacyRequired()) {
                report(call);
                return;
            }
            updating = true;
            consentVerified = false;
            ready = null;
            UserMessagingPlatform.showPrivacyOptionsForm(activity, error -> {
                consentVerified = error == null && consent().canRequestAds();
                updating = false;
                preload();
                report(call);
            });
        });
    }

    @PluginMethod
    public void tryShow(PluginCall call) {
        Activity activity = getActivity();
        activity.runOnUiThread(() -> {
            int round = call.getInt("round", 0);
            long timestamp = call.getLong("timestamp", 0L);
            long age = System.currentTimeMillis() - timestamp;
            if (!enabled || round < 3 || round % 3 != 0 || round <= lastAttempt
                || age < 0 || age > 500) {
                call.resolve();
                return;
            }
            lastAttempt = round;
            long now = SystemClock.elapsedRealtime();
            if (!consentVerified || !consent().canRequestAds() || !online()
                || !focused(activity) || updating || showing
                || (lastShown != Long.MIN_VALUE && now - lastShown < COOLDOWN)) {
                call.resolve();
                return;
            }
            if (ready == null || now - readyAt >= MAX_CACHE_AGE) {
                ready = null;
                preload();
                call.resolve();
                return;
            }
            InterstitialAd ad = ready;
            ready = null;
            showing = true;
            ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override public void onAdShowedFullScreenContent() {
                    lastShown = SystemClock.elapsedRealtime();
                }
                @Override public void onAdDismissedFullScreenContent() { finished(); }
                @Override public void onAdFailedToShowFullScreenContent(@NonNull AdError error) { finished(); }
                private void finished() {
                    showing = false;
                    preload();
                }
            });
            try {
                ad.show(activity);
            } catch (RuntimeException unavailable) {
                showing = false;
            }
            // Game transitions never wait for an SDK dismissal or callback.
            call.resolve();
        });
    }

    private void preload() {
        if (!enabled || updating || showing || loading || ready != null
            || !consentVerified || !consent().canRequestAds() || !online()) return;
        if (!initialised) {
            if (initialising) return;
            initialising = true;
            MobileAds.initialize(getContext(), value -> getActivity().runOnUiThread(() -> {
                initialising = false;
                initialised = true;
                preload();
            }));
            return;
        }
        loading = true;
        InterstitialAd.load(getContext(), TEST_UNIT, new AdRequest.Builder().build(),
            new InterstitialAdLoadCallback() {
                @Override public void onAdLoaded(@NonNull InterstitialAd ad) {
                    loading = false;
                    if (!updating && consentVerified && consent().canRequestAds()) {
                        ready = ad;
                        readyAt = SystemClock.elapsedRealtime();
                    }
                }
                @Override public void onAdFailedToLoad(@NonNull LoadAdError error) { loading = false; }
            });
    }
}
