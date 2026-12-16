package com.quantumLimited.SPY;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle state) {
        TestAdsRegistration.register(this);
        super.onCreate(state);
    }
}
