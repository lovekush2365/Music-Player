package com.example.musicplayer2;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

public class Uttils {


    public static void openSetting(Context context) {
        // Create an Intent to open the Application Details Settings
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        // Define which app's settings to open using the package name
        Uri uri = Uri.fromParts("package", context.getPackageName(), null);
        intent.setData(uri);
        // Start the activity
        context.startActivity(intent);
    }
}
