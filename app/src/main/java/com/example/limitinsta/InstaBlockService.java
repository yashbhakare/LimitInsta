package com.example.limitinsta;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.view.accessibility.AccessibilityEvent;

public class InstaBlockService extends AccessibilityService {

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;

        String packageName = event.getPackageName().toString();

        // If Instagram is opened during block period
        if ("com.instagram.android".equals(packageName) && BlockManager.isBlockPeriod) {
            Intent intent = new Intent(this, OverlayService.class);
            intent.putExtra("forceBlock", true);
            startService(intent);
        }
    }

    @Override
    public void onInterrupt() {}
}
