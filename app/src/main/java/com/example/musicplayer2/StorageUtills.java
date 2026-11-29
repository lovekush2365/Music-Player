package com.example.musicplayer2;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class StorageUtills {
    interface listeners {
        void fetchMusic(List<MusicModel> list);
    }
    public static void getAllMusic(ContentResolver resolver, listeners listeners) {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<MusicModel> musicList = new ArrayList<>();
            Uri uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;

            String[] projection = {
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.ALBUM_ID
            };

            String selection = MediaStore.Audio.Media.IS_MUSIC + "!= 0";
            String sortOrder = MediaStore.Audio.Media.DATE_ADDED + " DESC"; // MediaStore.Audio.Media.TITLE + " ASC"

            Cursor cursor = resolver.query(uri, projection, selection, null, sortOrder);

            if (cursor != null) {
                while (cursor.moveToNext()) {
                    String path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA));
                    if (path != null && path.toLowerCase().matches(".*\\.(mp3|wav|ogg|acc|flac)$")) {
                        long albumId = cursor.getLong( cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID));
                        String title = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE));
                        String artist = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST));
                        long duration = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION));
                        // Album Art URI
                        String albumArtUri = "content://media/external/audio/albumart/" + albumId;
                        musicList.add(new MusicModel(title, artist, duration, path, albumId, albumArtUri));
                    }
                }
                cursor.close();
            }

            listeners.fetchMusic(musicList);
        });
    }

}
