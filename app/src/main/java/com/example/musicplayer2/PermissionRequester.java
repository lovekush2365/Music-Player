package com.example.musicplayer2;

import android.app.Activity;
import android.os.Build;

import androidx.core.app.ActivityCompat;

public class PermissionRequester {

    public static final int REQUEST_CODE = 100;

    public static void requestAudioPermission(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                    activity,
                    new String[]{android.Manifest.permission.READ_MEDIA_AUDIO},
                    REQUEST_CODE
            );
        } else {
            ActivityCompat.requestPermissions(
                    activity,
                    new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE},
                    REQUEST_CODE
            );
        }
    }
}