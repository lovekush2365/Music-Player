package com.example.musicplayer2;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.audiofx.BassBoost;
import android.media.audiofx.LoudnessEnhancer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.support.v4.media.session.MediaSessionCompat;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.example.musicplayer2.databinding.ActivityMainBinding;
import com.google.android.material.bottomsheet.BottomSheetBehavior;

import java.io.File;
import java.io.IOException;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

public class MainActivity extends AppCompatActivity {
    private boolean autoMute100 = false;
    private ActivityMainBinding binding;
    private BroadcastReceiver uiReceiver;
    private NotificationCompat.Builder notificationBuilder;
    private MusicListAdapter musicListAdapter;
    private RecentPlayedAdapter recentPlayedAdapter;
    private boolean isShuffled = false;
    private boolean isBackgroundPlayOn = true;
    private MediaSessionCompat mediaSession;
    private BottomSheetBehavior<View> bottomSheetBehavior;
    private MediaPlayer mediaPlayer;
    private Handler handler,handler2;
    private boolean isRepeat = false;
    private DBHelper dbHelper;
    private int curPos = -1;
    private boolean is2X = false;
    private boolean isBoostEnabled = false;
    private BassBoost bassBoost;
    private GestureDetector gestureDetector;
    private AudioManager audioManager;
    private int maxVolume, currentVolume;
    private Runnable runnable;
    private int totalPlayedTime = 0;
    private boolean isMute = false;
    private boolean isGrid = false;
    private final Runnable muteRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                autoMute100 = !autoMute100;
                if (autoMute100) mediaPlayer.setVolume(0f, 0f);
                else mediaPlayer.setVolume(1f, 1f);
            }
            handler.postDelayed(this, 200);   // repeat every 100ms
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        init();
        listeners();
    }

    private void stopPlayingFromList() {
        musicListAdapter.resetPrevBg();
        musicListAdapter.playingIndex = -1;
    }

    private void playFromRecent(int pos) {
        String path = recentPlayedAdapter.mData.get(pos).path;
        if (path != null) {
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                MusicModel musicModel = new MusicModel();
                retriever.setDataSource(path);
                musicModel.title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
                musicModel.artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
                musicModel.duration = Long.parseLong(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                initPlayer(musicModel);
                binding.bottomSheet.setVisibility(View.VISIBLE);
                bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);

            } catch (Exception ignored) {} // ignored
        } else showToast("file not found! try again.");
    }


    private void showToast(String s) {Toast.makeText(this, s, Toast.LENGTH_SHORT).show();}

    private void initRecent(List<RecentModel> list) {
        recentPlayedAdapter = new RecentPlayedAdapter(this, list, pos -> {
            if (musicListAdapter.playingIndex != -1) stopPlayingFromList();
            if (curPos == pos) showToast("Playing..");
            else {
                playFromRecent(pos);
                curPos = pos;
            }
            /*
            if (mediaPlayer != null) {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                    mediaPlayer.reset();
                }
            }

             */
        });
        binding.rrv.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        binding.rrv.setAdapter(recentPlayedAdapter);
    }

    @SuppressLint("SetTextI18n")
    private void setPlaybackSpeed(float f) {
        PlaybackParams params = new PlaybackParams();
        params.setSpeed(f); // 2.0f for 2x speed
        // Apply parameters to the player
        if (mediaPlayer != null) {
            boolean wasPlaying = mediaPlayer.isPlaying();
            mediaPlayer.setPlaybackParams(params);
            if (!wasPlaying) mediaPlayer.pause();
            binding.fullPlayer.speed.setText((f == 1f ? "1" : "2") + ".0x");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        int new_vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (currentVolume != new_vol) {
            currentVolume = new_vol;
            updateVolumeUI();
        }
        if (mediaPlayer != null && mediaPlayer.isPlaying()) startUpdatingProgress();
    }

    private void skipTo(int sec) {
        if (mediaPlayer != null) {
            try {
                int current = mediaPlayer.getCurrentPosition();
                int target = current + sec;
                target = Math.max(target, 0);
                mediaPlayer.seekTo(target);
            } catch (IllegalStateException ignored) {}
        }
    }

    private void initGes() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(@NonNull MotionEvent e) {
                float x = e.getX();  // Get the X coordinate relative to the view
                int viewWidth = binding.fullPlayer.image.getWidth();  // Get the total width of the view
                // Click effect
                binding.fullPlayer.image.animate().alpha(0.5f).setDuration(100).withEndAction(() ->
                        binding.fullPlayer.image.animate().alpha(1f).setDuration(100));

                if (x < viewWidth / 2) skipTo(-5000);
                else skipTo(5000);
                return true;
            }

            @Override
            public boolean onDown(MotionEvent e) {return true;} // Must return true to allow subsequent events like double tap

        });
    }

    private void init() {
        dbHelper = new DBHelper(this);
        initGes();

        if (!PermissionUtils.isAudioPermissionGranted(this)) {
            PermissionRequester.requestAudioPermission(this);
            binding.mrv.setVisibility(View.GONE);
            binding.recentLayout.setVisibility(View.GONE);
            binding.noPer.getRoot().setVisibility(View.VISIBLE);
        } else fetchAndLoad();  // Permission already granted → fetch music

        mediaPlayer = new MediaPlayer();
        handler = new Handler();
        handler = new Handler(Looper.getMainLooper());
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        binding.fullPlayer.volumeBar.volumeBar.setMax(maxVolume);
        binding.fullPlayer.volumeBar.volumeBar.setProgress(currentVolume);
        bottomSheetBehavior = BottomSheetBehavior.from(binding.bottomSheet);
        bottomSheetBehavior.setPeekHeight(dpToPx(70));

        // Start collapsed (like YouTube mini player)
        bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);

        // Optional: allow full expand
        bottomSheetBehavior.setFitToContents(false);
        bottomSheetBehavior.setHalfExpandedRatio(0.5f);
        setupListener();
        checkBluetooth();

        initNotification();
        initBroadcastReceiver();
        // Start the service to monitor when the app is closed
        startService(new Intent(this, MyService.class));

        initMediaSession();
    }

    private void initMediaSession() {
        mediaSession = new MediaSessionCompat(getApplicationContext(), "PlayerService");

        mediaSession.setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS | MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS);

        mediaSession.setCallback(new MediaSessionCompat.Callback() {
            @Override
            public boolean onMediaButtonEvent(Intent intent) {
                if (intent == null || !Intent.ACTION_MEDIA_BUTTON.equals(intent.getAction()))
                    return false;

                KeyEvent event = intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                if (event == null || event.getAction() != KeyEvent.ACTION_DOWN)
                    return false;

                switch (event.getKeyCode()) {
                    case KeyEvent.KEYCODE_MEDIA_NEXT:
                        playNext();
                        return true;
                    case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                        playPre();
                        return true;
                }
                return false;
            }
        });
        mediaSession.setActive(true); // Activate only when needed
    }


    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private void initBroadcastReceiver() {
        // Listen for updates from notification
        uiReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {

                String action = intent.getAction();
                switch (action) {
                    case "PLAY_PAUSE":
                        if (mediaPlayer != null ) {
                            if (mediaPlayer.isPlaying()) {
                                pauseMusic();
                                updateNotification(false);
                            } else {
                                resume();
                                updateNotification(true);
                            }
                        }
                        break;
                    case "PLAY_NEXT":
                        playNext();
                        break;
                }
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction("PLAY_PAUSE");
        filter.addAction("PLAY_NEXT");
        registerReceiver(uiReceiver, filter);
    }


    private void checkBluetooth() {
        checkAudioDevices();
        audioManager.registerAudioDeviceCallback(audioCallback, null);
    }

    private void checkAudioDevices() {
        AudioDeviceInfo[] devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        if (devices.length == 0) return; // binding.bluetooth.setText("No audio device connected");

        for (AudioDeviceInfo device : devices) {
            switch (device.getType()) {
                case AudioDeviceInfo.TYPE_WIRED_HEADPHONES:
                case AudioDeviceInfo.TYPE_WIRED_HEADSET:
                    setBlueDevice(R.drawable.baseline_headphones_24, "Wired Headset");
                    return;

                case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
                case AudioDeviceInfo.TYPE_BLUETOOTH_SCO:
                    setBlueDevice(R.drawable.baseline_bluetooth_24, device.getProductName().toString());
                    return;

                case AudioDeviceInfo.TYPE_USB_DEVICE:
                    setBlueDevice(R.drawable.baseline_usb_24, "USB Audio Connected");
                    return;

                case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:  // binding.bluetooth.setText("Phone Speaker");
                    break;
            }
        }
    }

    private void setBlueDevice(int dra, String s) {
        binding.bluetooth.setCompoundDrawablesRelativeWithIntrinsicBounds(ContextCompat.getDrawable(this, dra), null, null, null);
        binding.bluetooth.setText(s);
        binding.bluetooth.setVisibility(View.VISIBLE);
        binding.fullPlayer.bluetooth.setCompoundDrawablesRelativeWithIntrinsicBounds(ContextCompat.getDrawable(this, dra), null, null, null);
        binding.fullPlayer.bluetooth.setText(s);
        binding.fullPlayer.bluetooth.setVisibility(View.VISIBLE);
    }


    // 🔥 Real-time callback (fixes your issue)
    private final AudioDeviceCallback audioCallback = new AudioDeviceCallback() {
        @Override
        public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
            checkAudioDevices();
        }
        @Override
        public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
            // checkAudioDevices(); // 🔥 this ensures "Disconnected" shows
            binding.bluetooth.setVisibility(View.GONE);
            binding.fullPlayer.bluetooth.setVisibility(View.GONE);
        }
    };


    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        boolean handled = super.onKeyDown(keyCode, event);
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            updateVolumeUI();
        }
        return handled;
    }

    private void updateVolumeUI() {
        binding.fullPlayer.volumeBar.getRoot().setVisibility(View.VISIBLE);
        binding.fullPlayer.volumeBar.volumeBar.setProgress(currentVolume);
        binding.fullPlayer.volumeBar.volumeBar.postDelayed(() -> binding.fullPlayer.volumeBar.getRoot().setVisibility(View.GONE), 3000);
        if (currentVolume != 0)
            binding.fullPlayer.volumeBar.mute.setImageResource(R.drawable.baseline_volume_up_24);
        else binding.fullPlayer.volumeBar.mute.setImageResource(R.drawable.baseline_volume_off_24);
    }

    private void increaseVolume() {
        if (currentVolume < maxVolume) {
            currentVolume++;
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, currentVolume, 0);
            updateVolumeUI();
        }
    }

    private void decreaseVolume() {
        if (currentVolume > 0) {
            currentVolume--;
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, currentVolume, 0);
            updateVolumeUI();
        }
    }

    private void setRadioClickability(boolean flag) {
        binding.radioGroup.setEnabled(flag);
        binding.radioGroup.setAlpha(flag ? 1.0f : 0.5f);
    }


    @SuppressLint("SetTextI18n")
    private void fetchAndLoad() {
        StorageUtills.getAllMusic(getContentResolver(), list -> {
            if (list.isEmpty()) {
                setRadioClickability(false);
                binding.mrv.setVisibility(View.GONE);
                binding.empty.getRoot().setVisibility(View.VISIBLE);
            } else {
                setRadioClickability(true);
                initAdapter(list);
                binding.empty.getRoot().setVisibility(View.GONE);
                binding.mrv.setVisibility(View.VISIBLE);
                binding.s1.append(" (" + list.size() + ")");
                binding.fullPlayer.size.setText("/" + list.size());
                getRecentMusic();
            }
        });
    }

    private void getRecentMusic() {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<RecentModel> list = dbHelper.fetchRecents();
            if (list != null && !list.isEmpty()) {
                initRecent(list);
                binding.recentLayout.setVisibility(recentPlayedAdapter.getItemCount() > 0 ? View.VISIBLE : View.GONE);
                binding.totalTrack.setText(list.size() + " Tracks Played");
                binding.trackCount.setText("12 minutes");
            } else binding.recentLayout.setVisibility(View.GONE);
        });
    }

    private void initAdapter(List<MusicModel> list) {
        musicListAdapter = new MusicListAdapter(binding.mrv, this, list, pos -> playSong(pos));
        binding.mrv.setLayoutManager(new LinearLayoutManager(this));
        binding.mrv.setAdapter(musicListAdapter);
    }

    private void playSong(int pos) {
        if (pos != -1) {
            if (curPos == -1) {
                // playing first time
                curPos = pos;
                binding.bottomSheet.setVisibility(View.VISIBLE);
                bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                initPlayer(musicListAdapter.mData.get(pos));

            } else if (curPos != pos) {
                // play different
                if (mediaPlayer != null) {
                    if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                    mediaPlayer.reset(); // Release resources
                    curPos = pos;
                    initPlayer(musicListAdapter.mData.get(pos));
                }

            } else showToast("Already playing..");
        }
    }


    private void initPlayer(MusicModel item) {
        String path = item.path;
        if (path != null) {
            retrieveData(item);
            try {
                mediaPlayer.setDataSource(path);
                mediaPlayer.prepareAsync();
               // mediaPlayer.prepare();
                mediaPlayer.setOnPreparedListener(mp -> {
                    binding.fullPlayer.seekbar.setProgress(0);
                    binding.miniPlayer.seekbar.setProgress(0);
                    binding.fullPlayer.seekbar.setMax(mediaPlayer.getDuration());
                    binding.miniPlayer.seekbar.setMax(mediaPlayer.getDuration());
                    resume();
                    notificationBuilder.setContentTitle(item.title);
                    if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                        return;

                    NotificationManagerCompat.from(this).notify(1, notificationBuilder.build());
                    Executors.newSingleThreadExecutor().execute(() -> dbHelper.upsertUser(path));
                    // add in recent played
                });

                runnable = new Runnable() {
                    @Override
                    public void run() {
                        int curr = mediaPlayer.getCurrentPosition();
                        binding.fullPlayer.seekbar.setProgress(curr);
                        binding.miniPlayer.seekbar.setProgress(curr);
                        binding.fullPlayer.currTime.setText(formatDuration(curr));
                        handler.postDelayed(this, 200);
                        totalPlayedTime++;
                    }
                };

                mediaPlayer.setOnCompletionListener(mp -> {
                    if (isRepeat) restart();
                    else {
                        binding.fullPlayer.currTime.setText("00:00");
                        binding.fullPlayer.status.setText("Stopped.");
                        binding.fullPlayer.name.setSelected(false);
                        binding.miniPlayer.name.setSelected(false);
                        binding.fullPlayer.playPause.setImageResource(R.drawable.baseline_play_arrow_24);
                        binding.miniPlayer.playPause.setImageResource(R.drawable.baseline_play_arrow_24);
                        stopUpdatingProgress();
                        playNext();
                    }
                });

                mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                    // recover or skip track
                    playNext();
                    return true;
                });

                handler.post(runnable);

            } catch (IOException e) {
                e.printStackTrace();
            }
        } else showToast("File not found! play again.");
    }


    // 📱 App goes to background
    @Override
    protected void onPause() {
        super.onPause();
        stopUpdatingProgress(); // IMPORTANT
        if (mediaPlayer != null && mediaPlayer.isPlaying() && !isBackgroundPlayOn) pauseMusic(); // or stop()
    }


    private void startUpdatingProgress() {
        handler.post(runnable);
    }

    private void stopUpdatingProgress() {
        handler.removeCallbacks(runnable);
    }

    private void loadUri(ImageView view, Uri uri) {
        Glide.with(this)
                .load(uri)
                .centerCrop()
                .sizeMultiplier(0.4f) // Load 40% of the size
                .apply(new RequestOptions()
                        .encodeQuality(40) // Use 40% compression quality
                        .diskCacheStrategy(DiskCacheStrategy.ALL))
                .placeholder(R.drawable.baseline_music_note_24)
                .into(view);
    }

    private void setViewClickable(boolean flag, View... views) {
        for (View v : views) {
            v.setAlpha(flag ? 1f : 0.5f);
            v.setClickable(flag);
            v.setEnabled(flag);
        }
    }

    @SuppressLint("SetTextI18n")
    private void retrieveData(MusicModel music) {
        String name = curPos + 1 + ". " + (music.title != null ? music.title : "Unknown");
        binding.fullPlayer.name.setText(name);
        binding.miniPlayer.name.setText(name);
        String artist = music.artist != null ? music.artist : "Unknown";
        binding.fullPlayer.artist.setText(artist);
        binding.miniPlayer.artist.setText(artist);
        binding.fullPlayer.serial.setText(String.valueOf(curPos + 1));
        Uri uri = Uri.parse(music.albumArtUri);
        loadUri(binding.fullPlayer.image, uri);
        loadUri(binding.miniPlayer.image, uri);

        if (is2X) {
            binding.fullPlayer.speed.setText("1.0x");
            is2X = false;
        }

        if (isBoostEnabled) {
            isBoostEnabled = false;
            binding.fullPlayer.boost.setText("Off");
        }

        long durationMs = Long.parseLong(String.valueOf(music.duration));
        binding.fullPlayer.totalTime.setText(formatDuration(durationMs));
        checkNextTrack();
    }

   private final AudioManager.OnAudioFocusChangeListener focusChangeListener = focusChange -> {
        switch (focusChange) {
            case AudioManager.AUDIOFOCUS_LOSS:
                // Permanent loss of audio focus; stop playback and release resources
                pauseMusic();
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                // Temporary loss; pause playback
                pauseMusic();
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                // Lower volume (duck) but keep playing if needed
                decreaseVolume();
                break;
            case AudioManager.AUDIOFOCUS_GAIN:
                // Focus regained; resume playback or restore volume
                resume();
                break;
        }
    };



    private void checkNextTrack() {
        boolean is_next_available = curPos + 1 < musicListAdapter.getItemCount();
        setViewClickable(is_next_available, binding.fullPlayer.next, binding.miniPlayer.next);
        setViewClickable(curPos - 1 >= 0, binding.fullPlayer.pre);

        if (!isShuffled && !isRepeat) {
            if (is_next_available) setNextTrack("🎵 " + musicListAdapter.mData.get(curPos + 1).title);
            else setNextTrack("Not available");
        } else if (isShuffled) setNextTrack("Will be a random.");
        else if (isRepeat) setNextTrack("This track is on loop");
        else setNextTrack("Ignore this");
    }

    private void setNextTrack(String name) {
        binding.fullPlayer.nextSong.setText("Next track • " + name);
    }

    private void restart() {
        if (mediaPlayer != null) {
            mediaPlayer.seekTo(0);
            mediaPlayer.start();
        }
    }


    private String formatDuration(long duration) {
        long minutes = (duration / 1000) / 60;
        long seconds = (duration / 1000) % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }


    private void setupListener() {
        bottomSheetBehavior.addBottomSheetCallback(
                new BottomSheetBehavior.BottomSheetCallback() {
                    @Override
                    public void onStateChanged(View bottomSheet, int newState) {
                        if (newState == BottomSheetBehavior.STATE_EXPANDED) {
                            binding.fullPlayer.getRoot().setVisibility(View.VISIBLE);
                            binding.miniPlayer.getRoot().setVisibility(View.GONE);
                            // Full screen player
                        } else if (newState == BottomSheetBehavior.STATE_COLLAPSED) {
                            binding.fullPlayer.getRoot().setVisibility(View.GONE);
                            binding.miniPlayer.getRoot().setVisibility(View.VISIBLE);
                            // Mini player
                        }
                    }
                    @Override
                    public void onSlide(View bottomSheet, float slideOffset) {
                        // Animate UI (like YouTube)
                        binding.miniPlayer.getRoot().setAlpha(1 - slideOffset); // fade out mini player
                    }
                }
        );
    }


    @Override
    public void onBackPressed() {
        if (bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED)
            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        else super.onBackPressed();
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) { // Trigger your long press logic here
            playPre();
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            playNext();
            return true;
        }
        return super.onKeyLongPress(keyCode, event);
    }

    private int dpToPx(int dp) {return (int) (dp * getResources().getDisplayMetrics().density);}

    private void clearRecent() {
        recentPlayedAdapter.mData.clear();
        dbHelper.deleteAllRows();
        binding.recentLayout.setVisibility(View.GONE);
    }

    private void shortRecToday() {

    }

    private void sortRecYes() {
        Executors.newSingleThreadExecutor().execute(() -> {
            recentPlayedAdapter.mData.sort((i1, i2) -> {
                boolean t1 = isToday(i1.time);
                boolean t2 = isToday(i2.time);
                if (t1 && !t2) return -1; // i1 first
                if (!t1 && t2) return 1;  // i2 first
                return Long.compare(i2.time, i1.time); // optional: newest first
            });
            runOnUiThread(() -> recentPlayedAdapter.notifyDataSetChanged());
        });
    }

    boolean isToday(long timeMillis) {
        Calendar today = Calendar.getInstance();
        Calendar itemDate = Calendar.getInstance();
        itemDate.setTimeInMillis(timeMillis);

        return today.get(Calendar.YEAR) == itemDate.get(Calendar.YEAR) &&
                today.get(Calendar.DAY_OF_YEAR) == itemDate.get(Calendar.DAY_OF_YEAR);
    }

    private void sortRecFreq() {
        if (recentPlayedAdapter != null && recentPlayedAdapter.getItemCount() > 0) {
            Executors.newSingleThreadExecutor().execute(() -> {
                Collections.sort(recentPlayedAdapter.mData, (p1, p2) -> Integer.compare(p2.count, p1.count)); // descending
                runOnUiThread(() -> recentPlayedAdapter.notifyDataSetChanged());
            });
        }
    }


    private void sortByType(String type) {
        // Sort: age == 18 first
        if (musicListAdapter.getItemCount() > 0) {
            Executors.newSingleThreadExecutor().execute(() -> {
                musicListAdapter.mData.sort((p1, p2) -> {
                    if (p1.path.endsWith(type) && !p2.path.endsWith(type)) return -1;
                    if (!p1.path.endsWith(type) && p2.path.endsWith(type)) return 1;
                    return 0; // keep relative order otherwise
                });
                runOnUiThread(() -> musicListAdapter.notifyDataSetChanged());
            });

        }
    }

    private void setHideOrShow(int v, String s) {
        binding.rrv.setVisibility(v);
        binding.totalTrack.setVisibility(v);
        binding.trackCount.setVisibility(v);
        binding.hide.setText(s);
        binding.sortrec.setEnabled(v == View.VISIBLE);
    }

    @SuppressLint("NotifyDataSetChanged")
    private void sortAlphabetically() {
        if (musicListAdapter.getItemCount() > 0) {
            Executors.newSingleThreadExecutor().execute(() -> {
                musicListAdapter.mData.sort(Comparator.comparing(p -> p.title.toLowerCase()));
                runOnUiThread(() -> musicListAdapter.notifyDataSetChanged());
            });
        }
    }

    private void initNotification() {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_IMMUTABLE);

        notificationBuilder = new NotificationCompat.Builder(this, "media_channel")
                .setContentTitle("My Song")
                .setContentIntent(pendingIntent)
                .setColor(Color.parseColor("#121212")) // 🎨 your color
                .setColorized(true) // 🔥 important for media style
                .setStyle(new androidx.media.app.NotificationCompat.MediaStyle())
                .setSmallIcon(R.drawable.baseline_music_note_24)
                .setOngoing(true)        // 🔒 prevents swipe dismiss
                .setAutoCancel(false)    // ❌ disables tap-to-remove
                .setOnlyAlertOnce(true);
    }


    private void updateNotification(boolean isPlaying) {
        Intent action1Intent = new Intent(this, NotificationActionReceiver.class);
        action1Intent.setAction("PLAY_PAUSE");

        PendingIntent action1 = PendingIntent.getBroadcast(
                this, 1, action1Intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent action2Intent = new Intent(this, NotificationActionReceiver.class);
        action2Intent.setAction("PLAY_NEXT");

        PendingIntent action2 = PendingIntent.getBroadcast(
                this, 2, action2Intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );


        int icon = isPlaying ? R.drawable.baseline_pause_24 : R.drawable.baseline_play_arrow_24;
        String title = isPlaying ? "Pause" : "Play";

        // Update only changed parts
        notificationBuilder
                .setContentText(isPlaying ? "Playing" : "Paused")
                .clearActions() // remove old buttons
                .addAction(icon, title, action1)
                .addAction(R.drawable.baseline_skip_next_24, "Play Next", action2);

        if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        NotificationManagerCompat.from(this).notify(1, notificationBuilder.build());
    }

    private void toggleLayoutManager() {
        if (musicListAdapter != null) {
            setLayoutManager(isGrid);
            isGrid = !isGrid;
            musicListAdapter.setGrid(isGrid);
        }
    }

    public void mainMenu(View v) {
        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenuInflater().inflate(R.menu.main_menu, popup.getMenu());
        Menu menu = popup.getMenu();
        menu.findItem(R.id.i1).setTitle(isGrid ? "List View" : "Grid View");
        popup.show();

        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (recentPlayedAdapter != null && recentPlayedAdapter.getItemCount() > 0)
                if (id == R.id.i1) toggleLayoutManager();
            return false;
        });
    }

    public void openPlayerMenu(View v) {
        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenuInflater().inflate(R.menu.main_player_menu, popup.getMenu());
        Menu menu = popup.getMenu();
        menu.findItem(R.id.i1).setTitle(bassBoost != null && bassBoost.getEnabled() ? "Disable Bass":"Enable Bass");
        menu.findItem(R.id.i2).setTitle("Background play o" + (isBackgroundPlayOn ? "n" : "ff"));
        // Register the click listener
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (recentPlayedAdapter != null && recentPlayedAdapter.getItemCount() > 0) {
                switch (id) {
                    case R.id.i1:
                        toggleBassBoost();
                        break;
                    case R.id.i2:
                        isBackgroundPlayOn = !isBackgroundPlayOn;  // disable background play
                        setBgPlayState("Background play • O" + (isBackgroundPlayOn ? "n": "ff"));
                        break;
                }
            }
            return false;
        });
        popup.show();
    }

    private void toggleBassBoost() {
        if (mediaPlayer == null) return;
        try {
            if (bassBoost == null) {
                bassBoost = new BassBoost(0, mediaPlayer.getAudioSessionId());
                if (bassBoost.getStrengthSupported()) bassBoost.setStrength((short) 1000);
            }
            bassBoost.setEnabled(!bassBoost.getEnabled());

        } catch (Exception e) {
            if (bassBoost != null) {
                bassBoost.release();
                bassBoost = null;
            }
        }
    }

    private void setBgPlayState(String s) {
        binding.fullPlayer.bgState.setVisibility(View.VISIBLE);
        binding.fullPlayer.bgState.setText(s);
    }

    @SuppressLint("NonConstantResourceId")
    public void openRecSortMenu(View v) {
        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenuInflater().inflate(R.menu.rec_sort_menu, popup.getMenu());
        // Register the click listener
        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (recentPlayedAdapter != null && recentPlayedAdapter.getItemCount() > 0) {
                switch (id) {
                    case R.id.i1:
                        shortRecToday();
                        break;
                    case R.id.i2:
                        sortRecYes();
                        break;
                    case R.id.i3:
                        sortRecFreq();
                        break;
                    case R.id.i4:
                        sortRecFreq();
                        break;
                    case R.id.i5:
                        clearRecent();
                        break;
                }
            }
            return false;
        });
        popup.show();
    }


    private void setRecentVis(int vis, String s) {
        setHideOrShow(vis, s);
        binding.sortrec.setVisibility(vis);
    }

    private void setLayoutManager(boolean isGrid) {
        if (!isGrid) binding.mrv.setLayoutManager(new GridLayoutManager(this, 3));
        else binding.mrv.setLayoutManager(new LinearLayoutManager(this));
    }

    private String getPlayedTime() {
        if (totalPlayedTime != 0) {
            int min = totalPlayedTime / 60;
            int sec = totalPlayedTime % 60;
            return (min != 0) ? min + " min" : "" + sec + " sec";
        }
        return "0 sec";
    }

    @SuppressLint({"ClickableViewAccessibility", "NonConstantResourceId"})
    private void listeners() {
        binding.trackCount.setOnClickListener(v -> binding.trackCount.setText(getPlayedTime()));
        binding.fullPlayer.f5.setOnClickListener(v -> skipTo(5000));
        binding.fullPlayer.r5.setOnClickListener(v -> skipTo(-5000));
        binding.autoToggler.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // start effect
                handler.post(muteRunnable);
            }
        });
        binding.fullPlayer.like.setOnClickListener(new View.OnClickListener() {
            private boolean isLiked = false;
            @Override
            public void onClick(View v) {
                binding.fullPlayer.like.setImageResource(isLiked ? R.drawable.baseline_thumb_up_off_alt_24 : R.drawable.baseline_thumb_up_24);
                isLiked = !isLiked;
            }
        });

        binding.fullPlayer.shuff.setOnClickListener(v -> {
            if (isShuffled) v.setBackgroundResource(0);
            else v.setBackgroundResource(R.drawable.circular_bg);

            isShuffled = !isShuffled;
            if (isRepeat) {
                binding.fullPlayer.restart.setBackgroundResource(0);
                isRepeat = false;
            }
            checkNextTrack();
        });

        binding.noPer.allow.setOnClickListener(v -> Uttils.openSetting(this));

        binding.hide.setOnClickListener(new View.OnClickListener() {
            private boolean isHide = false;
            @Override
            public void onClick(View v) {
                if (isHide) setRecentVis(View.VISIBLE, "• Hide all");
                else setRecentVis(View.GONE, "•  Show all");
                isHide = !isHide;
            }
        });

        binding.radioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            int selectedId = group.getCheckedRadioButtonId();
            if (musicListAdapter != null && musicListAdapter.getItemCount() > 0) {
                switch (selectedId) {
                    case R.id.s0:
                        sortAlphabetically();
                        break;
                    case R.id.s1:
                        // Sort by Recently added
                        break;
                    case R.id.s2:
                        sortDownloads();
                        break;
                    case R.id.s3:
                        sortByType(".mp3");
                        break;
                    case R.id.s4:
                        sortByType(".wav");
                        break;
                    case R.id.s5:
                        sortByType(".ogg");
                        break;
                    case R.id.s6:
                        sortByType(".flac");
                        break;
                    case R.id.s7:
                        sortByType(".aac");
                        break;
                    default: sortAlphabetically();
                }
            } else showToast("No music or audio file found.");

        });

        binding.fullPlayer.speed.setOnClickListener(v -> {
            setPlaybackSpeed(is2X ? 1.0f : 2.0f);
            is2X = !is2X;
        });

        binding.fullPlayer.mutee.setOnClickListener(v -> {
            if (isMute) setMute(1, R.drawable.baseline_volume_up_24);
            else setMute(0, R.drawable.baseline_volume_off_24);
            isMute = !isMute;
        });

        binding.fullPlayer.image.setOnTouchListener((v, event) -> gestureDetector.onTouchEvent(event));

        binding.miniPlayer.next.setOnClickListener(v -> playNext());

        binding.fullPlayer.boost.setOnClickListener(new View.OnClickListener() {
            private LoudnessEnhancer loudnessEnhancer = new LoudnessEnhancer(mediaPlayer.getAudioSessionId());

            @Override
            public void onClick(View v) {
                if (isBoostEnabled) {
                    if (loudnessEnhancer != null) {
                        loudnessEnhancer.setEnabled(false);
                        isBoostEnabled = false;
                    }
                    binding.fullPlayer.boost.setText("Off");
                } else {
                    if (loudnessEnhancer == null) {
                        int sessionId = mediaPlayer.getAudioSessionId();
                        loudnessEnhancer = new LoudnessEnhancer(sessionId);
                        loudnessEnhancer.setEnabled(false);
                    }

                    loudnessEnhancer.setTargetGain(1200); // +12 dB
                    loudnessEnhancer.setEnabled(true);
                    isBoostEnabled = true;
                    binding.fullPlayer.boost.setText("On");
                }
            }
        });
        binding.fullPlayer.back.setOnClickListener(v -> bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED));

        binding.miniPlayer.getRoot().setOnClickListener(v -> bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED));
        binding.fullPlayer.playPause.setOnClickListener(v -> playToggle());
        binding.miniPlayer.playPause.setOnClickListener(v -> playToggle());
        binding.fullPlayer.restart.setOnClickListener(v -> {
            if (!isRepeat) v.setBackgroundResource(R.drawable.circular_bg);
            else v.setBackgroundResource(0);
            isRepeat = !isRepeat;

            if (isShuffled) {
                binding.fullPlayer.shuff.setBackgroundResource(0);
                isShuffled = false;
            }

            checkNextTrack();
        });
        binding.fullPlayer.seekbar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) mediaPlayer.seekTo(progress);
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                binding.fullPlayer.fastforwardhint.setVisibility(View.VISIBLE);
            }
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                binding.fullPlayer.fastforwardhint.setVisibility(View.GONE);
            }
        });

        binding.miniPlayer.seekbar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) mediaPlayer.seekTo(progress);
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        binding.fullPlayer.next.setOnClickListener(v -> playNext());
        binding.fullPlayer.pre.setOnClickListener(v -> playPre());
    }


    @SuppressLint("NotifyDataSetChanged")
    private void sortDownloads() {
        if (musicListAdapter != null && musicListAdapter.getItemCount() > 0) {
            Executors.newSingleThreadExecutor().execute(() -> {
                File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                String downloadsPath = downloadsDir.getAbsolutePath();
                Collections.sort(musicListAdapter.mData, (a1, a2) -> {
                    boolean isA1Download = a1.path.startsWith(downloadsPath);
                    boolean isA2Download = a2.path.startsWith(downloadsPath);
                    // Downloads first
                    if (isA1Download && !isA2Download) return -1;
                    if (!isA1Download && isA2Download) return 1;
                    // If both same category → sort by name
                    return a1.title.compareToIgnoreCase(a2.title);
                });
                runOnUiThread(() -> musicListAdapter.notifyDataSetChanged());
            });
        }
    }

    private void setMute(int f, int dra) {
        if (mediaPlayer != null) {
            mediaPlayer.setVolume(f, f);
            binding.fullPlayer.mutee.setImageResource(dra);
        }
    }

    private void playIndex(int newPos) {
        musicListAdapter.resetPrevBg();
        musicListAdapter.playingIndex = newPos;
        musicListAdapter.setNextBg();
        curPos = newPos;
        mediaPlayer.reset();
        initPlayer(musicListAdapter.mData.get(newPos));
    }

    private void playNext() {
        if (curPos != -1) {
            if (!isShuffled) {
                int newPos = curPos + 1;
                if (newPos < musicListAdapter.getItemCount()) playIndex(newPos); // Position + 1 is available
                else showToast("You have reached the last track.");
            } else playRandom();
        }
    }

    private void playRandom() {
        int randomIndex = ThreadLocalRandom.current().nextInt(0, musicListAdapter.getItemCount());
        playIndex(randomIndex);
    }

    private void playPre() {
        if (curPos != -1) {
            if (!isShuffled) {
                int newPos = curPos - 1;
                if (newPos >= 0) playIndex(newPos); // Position - 1 is available
            } else playRandom();
        }
    }

    @Override
    protected void onDestroy() {
        stopUpdatingProgress();
        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.release();
            mediaPlayer = null;
            audioManager.abandonAudioFocus(focusChangeListener);
            mediaSession.release();
            mediaSession = null;
        }
        audioManager.unregisterAudioDeviceCallback(audioCallback);
        unregisterReceiver(uiReceiver);
        // stop callbacks
        handler2.removeCallbacks(muteRunnable);
        // release player
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
        super.onDestroy();
    }

    private void pauseMusic() {
        mediaPlayer.pause();
        updateNotification(false);
        binding.fullPlayer.equalizer.setVisibility(View.GONE);
        binding.fullPlayer.name.setSelected(false);
        binding.miniPlayer.name.setSelected(false);
        binding.fullPlayer.playPause.setImageResource(R.drawable.baseline_play_arrow_24);
        binding.miniPlayer.playPause.setImageResource(R.drawable.baseline_play_arrow_24);
        binding.fullPlayer.status.setText("Paused");
        mediaSession.setActive(false); // when stopped
    }

    @SuppressLint("SetTextI18n")
    private void resume() {
        if (requestFocus()) {
            mediaPlayer.start();
            mediaPlayer.start();
            updateNotification(true);
            binding.fullPlayer.playPause.setImageResource(R.drawable.baseline_pause_24);
            binding.miniPlayer.playPause.setImageResource(R.drawable.baseline_pause_24);
            binding.fullPlayer.name.setSelected(true);
            binding.miniPlayer.name.setSelected(true);
            binding.fullPlayer.equalizer.setVisibility(View.VISIBLE);
            binding.fullPlayer.status.setText("Now Playing");
            mediaSession.setActive(true);  // when playback starts
        }
    }

    private void playToggle() {
        if (!mediaPlayer.isPlaying()) resume();
        else pauseMusic();
    }

    private void isPerAllowed(boolean flag) {
        if (flag) {
            binding.mrv.setVisibility(View.VISIBLE);
            binding.noPer.getRoot().setVisibility(View.GONE);
            binding.mrv.setVisibility(View.VISIBLE);
            fetchAndLoad();
        } else {
            binding.mrv.setVisibility(View.GONE);
            binding.noPer.getRoot().setVisibility(View.VISIBLE);
            binding.mrv.setVisibility(View.GONE);
        }
    }

    private boolean requestFocus() {
        int result;
        AudioFocusRequest focusRequest;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build();

            result = audioManager.requestAudioFocus(focusRequest);
        } else result = audioManager.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);

        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PermissionRequester.REQUEST_CODE) isPerAllowed(grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED);
    }
}