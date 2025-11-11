package com.example.limitinsta;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    // UI Elements
    private SeekBar allowedTimeSeekBar, blockTimeSeekBar;
    private TextView allowedTimeLabel, blockTimeLabel, timerDisplay;
    private Button btnStart;

    // Timer & state variables
    private static MainActivity instance;
    private int allowedTime = 5; // minutes
    private int blockTime = 120; // minutes
    private CountDownTimer currentTimer;
    private boolean allowedTimeFinished = false;

    // Overlay
    private WindowManager windowManager;
    private View overlayView;

    // Handler for foreground app check
    private Handler handler = new Handler();

    // SharedPreferences keys
    private static final String PREFS_NAME = "InstaLimitPrefs";
    private static final String KEY_ALLOWED_END = "allowed_end_time";
    private static final String KEY_BLOCK_END = "block_end_time";
    private long allowedEndTime = 0;
    private long blockEndTime = 0;

    public static MainActivity getInstance() {
        return instance;
    }

    public boolean isAllowedTimeFinished() {
        return allowedTimeFinished;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        instance = this;
        setContentView(R.layout.activity_main);

        allowedTimeSeekBar = findViewById(R.id.allowedTimeSeekBar);
        blockTimeSeekBar = findViewById(R.id.blockTimeSeekBar);
        allowedTimeLabel = findViewById(R.id.allowedTimeLabel);
        blockTimeLabel = findViewById(R.id.blockTimeLabel);
        timerDisplay = findViewById(R.id.timerDisplay);
        btnStart = findViewById(R.id.btnStart);

        // Usage permission
        if (!hasUsageStatsPermission()) {
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        }

        // Overlay permission
        if (!Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, 100);
        }

        loadSavedTimers();

        // SeekBar listeners
        allowedTimeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                allowedTime = Math.max(1, progress);
                allowedTimeLabel.setText("Allowed Time: " + allowedTime + " min");
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        blockTimeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                blockTime = Math.max(1, progress);
                blockTimeLabel.setText("Block Duration: " + blockTime + " min");
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnStart.setOnClickListener(v -> startRecurringTimer());
        startForegroundAppCheck();
    }

    // ======================= RECURRING TIMER LOGIC =======================
    private void startRecurringTimer() {
        startAllowedTime();
    }

    private void startAllowedTime() {
        allowedTimeFinished = false;
        if (currentTimer != null) currentTimer.cancel();

        allowedEndTime = System.currentTimeMillis() + allowedTime * 60 * 1000;
        saveTimers();

        long millis = allowedTime * 60 * 1000;
        currentTimer = new CountDownTimer(millis, 1000) {
            @Override
            public void onTick(long l) {
                int minutes = (int) (l / 1000) / 60;
                int seconds = (int) (l / 1000) % 60;
                timerDisplay.setText(String.format(Locale.getDefault(), "Allowed: %02d:%02d", minutes, seconds));
            }

            @Override
            public void onFinish() {
                allowedTimeFinished = true;
                startBlockTimeRecurring();
            }
        }.start();
    }

    private void startBlockTimeRecurring() {
        showOverlay();
        if (currentTimer != null) currentTimer.cancel();

        blockEndTime = System.currentTimeMillis() + blockTime * 60 * 1000;
        saveTimers();

        long millis = blockTime * 60 * 1000;
        currentTimer = new CountDownTimer(millis, 1000) {
            @Override
            public void onTick(long l) {
                int minutes = (int) (l / 1000) / 60;
                int seconds = (int) (l / 1000) % 60;
                timerDisplay.setText(String.format(Locale.getDefault(), "Blocked: %02d:%02d", minutes, seconds));
            }

            @Override
            public void onFinish() {
                removeOverlay();
                allowedTimeFinished = false;
                startAllowedTime(); // start next allowed period automatically
            }
        }.start();
    }
    // ======================= OVERLAY LOGIC =======================
    public void showOverlay() {
        runOnUiThread(() -> {
            if (overlayView != null) return; // already showing
            if (!Settings.canDrawOverlays(MainActivity.this)) return;

            windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
            LayoutInflater inflater = LayoutInflater.from(MainActivity.this);
            overlayView = inflater.inflate(R.layout.overlay_layout, null);

            int overlayType = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE;

            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    overlayType,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    android.graphics.PixelFormat.TRANSLUCENT
            );

            params.gravity = Gravity.TOP | Gravity.START;

            overlayView.setOnTouchListener((v, event) -> true); // block all touches

            if (windowManager != null) {
                windowManager.addView(overlayView, params);
            }
        });
    }

    public void removeOverlay() {
        runOnUiThread(() -> {
            try {
                if (overlayView != null && windowManager != null) {
                    windowManager.removeView(overlayView);
                    overlayView = null;
                }
            } catch (Exception e) {
                e.printStackTrace();
                overlayView = null;
            }
        });
    }

    // ======================= USAGE STATS =======================
    private void startForegroundAppCheck() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                String foregroundApp = getForegroundApp();
                if ("com.instagram.android".equals(foregroundApp) && allowedTimeFinished) {
                    showOverlay();
                } else if (!"com.instagram.android".equals(foregroundApp)) {
                    removeOverlay();
                }
                handler.postDelayed(this, 1000);
            }
        }, 1000);
    }

    private boolean hasUsageStatsPermission() {
        try {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
            long time = System.currentTimeMillis();
            List<UsageStats> appList = usm.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY, time - 1000 * 10, time);
            return appList != null && !appList.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    private String getForegroundApp() {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        long time = System.currentTimeMillis();
        UsageEvents events = usm.queryEvents(time - 1000 * 10, time);
        UsageEvents.Event event = new UsageEvents.Event();
        String currentApp = null;

        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                currentApp = event.getPackageName();
            }
        }
        return currentApp;
    }

    // ======================= SHARED PREFERENCES =======================
    private void saveTimers() {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putLong(KEY_ALLOWED_END, allowedEndTime)
                .putLong(KEY_BLOCK_END, blockEndTime)
                .apply();
    }

    private void loadSavedTimers() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        allowedEndTime = prefs.getLong(KEY_ALLOWED_END, 0);
        blockEndTime = prefs.getLong(KEY_BLOCK_END, 0);

        long currentTime = System.currentTimeMillis();

        if (allowedEndTime > currentTime) {
            startAllowedTimeFromMillis(allowedEndTime - currentTime);
        } else if (blockEndTime > currentTime) {
            allowedTimeFinished = true;
            startBlockTimeFromMillis(blockEndTime - currentTime);
        }
    }

    private void startAllowedTimeFromMillis(long millis) {
        allowedTimeFinished = false;
        if (currentTimer != null) currentTimer.cancel();

        currentTimer = new CountDownTimer(millis, 1000) {
            @Override
            public void onTick(long l) {
                int minutes = (int) (l / 1000) / 60;
                int seconds = (int) (l / 1000) % 60;
                timerDisplay.setText(String.format(Locale.getDefault(), "Allowed: %02d:%02d", minutes, seconds));
            }

            @Override
            public void onFinish() {
                allowedTimeFinished = true;
                startBlockTimeRecurring();
            }
        }.start();
    }

    private void startBlockTimeFromMillis(long millis) {
        showOverlay();
        if (currentTimer != null) currentTimer.cancel();

        currentTimer = new CountDownTimer(millis, 1000) {
            @Override
            public void onTick(long l) {
                int minutes = (int) (l / 1000) / 60;
                int seconds = (int) (l / 1000) % 60;
                timerDisplay.setText(String.format(Locale.getDefault(), "Blocked: %02d:%02d", minutes, seconds));
            }

            @Override
            public void onFinish() {
                removeOverlay();
                allowedTimeFinished = false;
                startAllowedTime(); // start next allowed cycle
            }
        }.start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 100) {
            if (Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Overlay permission granted!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Overlay permission NOT granted!", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
