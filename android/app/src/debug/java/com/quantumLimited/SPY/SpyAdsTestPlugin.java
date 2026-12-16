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
    private String adLoadState = "idle";
    private long lastShown = Long.MIN_VALUE;
    private int lastAttempt, consentGeneration, settingsGeneration;
    private String lastShowDecision = "not-requested";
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
        result.put("lastShowDecision", lastShowDecision);
        result.put("canRequestAds", enabled && consentVerified && consent().canRequestAds());
        result.put("privacyRequired", privacyRequired());
        result.put("networkValidated", online());
        result.put("consentState", consent().getConsentStatus() == ConsentInformation.ConsentStatus.REQUIRED
            ? "required" : "other");
        result.put("adLoadState", ready != null ? "ready" : adLoadState);
        call.resolve(result);
    }

    @PluginMethod
    public void status(PluginCall call) {
        getActivity().runOnUiThread(() -> report(call));
    }

    private int invalidateConsent() {
        consentVerified = false;
        ready = null;
        return ++consentGeneration;
    }

    @PluginMethod
    public void disable(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            enabled = false;
            invalidateConsent();
            // Preserve the existing cooldown and round attempt fence.
            report(call);
        });
    }

    @PluginMethod
    public void leaveSettings(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            ++settingsGeneration;
            call.resolve();
        });
    }

    private boolean canPresentConsent(Activity activity, int generation, int settings) {
        return enabled && generation == consentGeneration && settings == settingsGeneration
            && focused(activity);
    }

    private void completeConsent(PluginCall call, int generation, boolean approved) {
        consentVerified = enabled && generation == consentGeneration
            && approved && consent().canRequestAds();
        updating = false;
        preload();
        report(call);
    }

    @PluginMethod
    public void prepare(PluginCall call) {
        Activity activity = getActivity();
        activity.runOnUiThread(() -> {
            if (updating) {
                report(call);
                return;
            }
            enabled = true;
            if (!online() || !focused(activity)) {
                report(call);
                return;
            }
            updating = true;
            int generation = invalidateConsent();
            int settings = settingsGeneration;
            consent().requestConsentInfoUpdate(activity, new ConsentRequestParameters.Builder().build(),
                () -> {
                    if (consent().getConsentStatus() != ConsentInformation.ConsentStatus.REQUIRED) {
                        // No dialog is needed. Leaving Settings does not invalidate UMP consent.
                        completeConsent(call, generation, true);
                        return;
                    }
                    if (!canPresentConsent(activity, generation, settings)
                        || !consent().isConsentFormAvailable()) {
                        completeConsent(call, generation, false);
                        return;
                    }
                    // Separate loading from presentation so Settings can be left while loading.
                    UserMessagingPlatform.loadConsentForm(activity, form -> {
                        if (!canPresentConsent(activity, generation, settings)) {
                            completeConsent(call, generation, false);
                            return;
                        }
                        form.show(activity, error -> completeConsent(call, generation, error == null));
                    }, error -> completeConsent(call, generation, false));
                }, error -> completeConsent(call, generation, false));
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
            int generation = invalidateConsent();
            UserMessagingPlatform.showPrivacyOptionsForm(activity, error -> {
                consentVerified = enabled && generation == consentGeneration
                    && error == null && consent().canRequestAds();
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
            String rejected = !enabled ? "disabled"
                : round < 3 || round % 3 != 0 ? "round-not-eligible"
                : round <= lastAttempt ? "duplicate-round"
                : timestamp == 0 ? "timestamp-invalid"
                : age < 0 ? "timestamp-in-future"
                : age > 500 ? "expired-boundary" : null;
            if (rejected != null) {
                lastShowDecision = rejected;
                call.resolve();
                return;
            }
            lastAttempt = round;
            long now = SystemClock.elapsedRealtime();
            rejected = !consentVerified || !consent().canRequestAds() ? "consent-not-verified"
                : !online() ? "network-unvalidated"
                : !focused(activity) ? "activity-not-focused"
                : updating ? "consent-update-pending"
                : showing ? "already-showing"
                : lastShown != Long.MIN_VALUE && now - lastShown < COOLDOWN ? "cooldown" : null;
            if (rejected != null) {
                lastShowDecision = rejected;
                call.resolve();
                return;
            }
            if (ready == null || now - readyAt >= MAX_CACHE_AGE) {
                lastShowDecision = ready == null ? "not-preloaded" : "preload-expired";
                ready = null;
                preload();
                call.resolve();
                return;
            }
            InterstitialAd ad = ready;
            ready = null;
            showing = true;
            lastShowDecision = "sdk-show-invoked";
            ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                @Override public void onAdShowedFullScreenContent() {
                    lastShown = SystemClock.elapsedRealtime();
                    lastShowDecision = "sdk-showed";
                }
                @Override public void onAdDismissedFullScreenContent() { finished(); }
                @Override public void onAdFailedToShowFullScreenContent(@NonNull AdError error) {
                    lastShowDecision = "sdk-show-error";
                    finished();
                }
                private void finished() {
                    showing = false;
                    preload();
                }
            });
            try {
                ad.show(activity);
            } catch (RuntimeException unavailable) {
                lastShowDecision = "sdk-show-exception";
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
        int generation = consentGeneration;
        adLoadState = "loading";
        InterstitialAd.load(getContext(), TEST_UNIT, new AdRequest.Builder().build(),
            new InterstitialAdLoadCallback() {
                @Override public void onAdLoaded(@NonNull InterstitialAd ad) {
                    loading = false;
                    // Never show an ad loaded before the latest privacy choice.
                    if (enabled && generation == consentGeneration && !updating
                        && consentVerified && consent().canRequestAds()) {
                        adLoadState = "loaded";
                        ready = ad;
                        readyAt = SystemClock.elapsedRealtime();
                    } else if (generation != consentGeneration) {
                        preload();
                    }
                }
                @Override public void onAdFailedToLoad(@NonNull LoadAdError error) {
                    loading = false;
                    if (generation != consentGeneration) preload();
                    else adLoadState = error.getCode() == AdRequest.ERROR_CODE_NO_FILL ? "no-fill" : "load-error";
                }
            });
    }
}
