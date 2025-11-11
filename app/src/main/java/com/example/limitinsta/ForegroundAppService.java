package com.example.limitinsta;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;

public class ForegroundAppService extends Service {

    @Override
    public IBinder onBind(Intent intent) {
        // We don’t use binding, so return null
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d("ForegroundAppService", "Service started");
        // You’ll add logic here later (to check which app is in foreground)
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d("ForegroundAppService", "Service destroyed");
    }
}
