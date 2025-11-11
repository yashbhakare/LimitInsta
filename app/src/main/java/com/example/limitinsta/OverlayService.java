package com.example.limitinsta;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

public class OverlayService extends Service {

    private WindowManager windowManager;
    private View overlayView;
    private Handler handler = new Handler();

    // Example timings (you can pass these dynamically)
    private long blockDuration = 30 * 1000; // 30 sec
    private long allowDuration = 15 * 1000; // 15 sec

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null; // Not binding
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        // --------- Foreground service setup ----------
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    "block_channel",
                    "Instagram Blocker",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }

            Notification notification = new NotificationCompat.Builder(this, "block_channel")
                    .setContentTitle("Insta Blocker Running")
                    .setContentText("Blocking Instagram according to timer")
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .build();

            startForeground(1, notification);
        }
        // ---------------------------------------------

        if (intent != null && intent.getBooleanExtra("forceBlock", false)) {
            showOverlay(); // immediately block
            return START_STICKY;
        }

        // Start block/allow cycle
        startCycle(true);

        return START_STICKY; // restart if killed
    }

    private void startCycle(boolean blockFirst) {
        if (blockFirst) {
            showOverlay();
            handler.postDelayed(() -> {
                removeOverlay();
                startCycle(false);
            }, blockDuration);
        } else {
            removeOverlay();
            handler.postDelayed(() -> {
                showOverlay();
                startCycle(true);
            }, allowDuration);
        }
    }

    private void showOverlay() {
        if (overlayView != null) return;

        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_block, null);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY :
                        WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_FULLSCREEN,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.CENTER;

        windowManager.addView(overlayView, params);
    }

    private void removeOverlay() {
        if (overlayView != null) {
            windowManager.removeView(overlayView);
            overlayView = null;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        removeOverlay();
        handler.removeCallbacksAndMessages(null);
    }
}
