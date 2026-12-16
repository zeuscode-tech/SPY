package com.quantumLimited.SPY;

final class TestAdsRegistration {
    private TestAdsRegistration() {}
    static void register(MainActivity activity) {
        activity.registerPlugin(SpyAdsTestPlugin.class);
    }
}
