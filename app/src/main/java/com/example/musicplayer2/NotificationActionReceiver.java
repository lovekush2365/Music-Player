package com.example.musicplayer2;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.util.Log;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public class NotificationActionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {

        String action = intent.getAction();

        if ("PLAY_PAUSE".equals(action)) {

            // Send update to Activity
            Intent updateIntent = new Intent("PLAY_PAUSE");
            context.sendBroadcast(updateIntent);

            // Update notification icon
           // updateNotification(context, true);

        } else if ("PLAY_NEXT".equals(action)) {

            Intent updateIntent = new Intent("PLAY_NEXT");
            context.sendBroadcast(updateIntent);

            //updateNotification(context, false);
        }
    }

    private void updateNotification(Context context, boolean isFirst) {

        String channelId = "my_channel_id";

        int icon1 = isFirst ? R.drawable.baseline_play_arrow_24 : R.drawable.baseline_pause_24;
        int icon2 = isFirst ? R.drawable.baseline_skip_next_24 : R.drawable.baseline_headphones_24;

        Intent intent1 = new Intent(context, NotificationActionReceiver.class);
        intent1.setAction("ACTION_ONE");

        PendingIntent pi1 = PendingIntent.getBroadcast(
                context, 1, intent1,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent intent2 = new Intent(context, NotificationActionReceiver.class);
        intent2.setAction("ACTION_TWO");

        PendingIntent pi2 = PendingIntent.getBroadcast(
                context, 2, intent2,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(context, channelId)
                        .setSmallIcon(R.drawable.baseline_music_note_24)
                        .setContentTitle("Updated Title")
                        .setContentText("Action Clicked")
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .addAction(icon1, "Action 1", pi1)
                        .addAction(icon2, "Action 2", pi2)
                        .setAutoCancel(true);

        if (ActivityCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            // TODO: Consider calling
            //    ActivityCompat#requestPermissions
            // here to request the missing permissions, and then overriding
            //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
            //                                          int[] grantResults)
            // to handle the case where the user grants the permission. See the documentation
            // for ActivityCompat#requestPermissions for more details.
            return;
        }
        NotificationManagerCompat.from(context).notify(1001, builder.build());
    }
}