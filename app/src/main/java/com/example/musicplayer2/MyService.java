package com.example.musicplayer2;

import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

public class MyService extends Service {

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        // This method is called when the app is swiped away
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        manager.cancelAll(); // Or cancel a specific ID using .cancel(NOTIFICATION_ID)
        stopSelf();
    }


    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}