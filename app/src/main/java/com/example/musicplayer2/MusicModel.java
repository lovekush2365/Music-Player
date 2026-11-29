package com.example.musicplayer2;

public class MusicModel {

    public String title;
    public String artist;
    public long duration;
    public String path;
    public long albumId;
    public String albumArtUri;

    public MusicModel() {
    }

    public MusicModel(String title, String artist, long duration, String path, long albumId, String albumArtUri) {
        this.title = title;
        this.artist = artist;
        this.duration = duration;
        this.path = path;
        this.albumId = albumId;
        this.albumArtUri = albumArtUri;
    }
}
