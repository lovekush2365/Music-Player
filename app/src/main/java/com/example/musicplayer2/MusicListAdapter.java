package com.example.musicplayer2;

import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.example.musicplayer2.databinding.MusicItemBinding;
import com.example.musicplayer2.databinding.MusicItemGridBinding;

import java.io.File;
import java.util.List;
import java.util.zip.Inflater;

public class MusicListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    public List<MusicModel> mData;
    private boolean isPlaying = false;
    public int playingIndex = -1;
    private Context context;
    private RecyclerView rv;
    public interface OnItemClick { void onClick(int pos);}

    private OnItemClick listener;
    private static final int VIEW_TYPE_LIST = 1;
    private static final int VIEW_TYPE_GRID = 2;
    private boolean isGrid = false;
    public void setGrid(boolean isGrid) {
        this.isGrid = isGrid;
        rv.setPadding(0,0,isGrid ? 6 : 0,0);
        notifyDataSetChanged();
    }

    public MusicListAdapter(RecyclerView rv, Context context, List<MusicModel> data, OnItemClick listener) {
        this.rv = rv;
        this.context = context;
        this.mData = data;
        this.listener = listener;
    }

    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        LayoutInflater layoutInflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_GRID) return new MyGridViewHolder(MusicItemGridBinding.inflate(layoutInflater, parent, false));
        else return new MyViewHolder(MusicItemBinding.inflate(layoutInflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        MusicModel item = mData.get(position);
        if (holder.getItemViewType() == VIEW_TYPE_GRID)
            ((MyGridViewHolder) holder).setData(item);
        else ((MyViewHolder) holder).setData(item);
    }

    @Override
    public int getItemViewType(int position) {return isGrid ? VIEW_TYPE_GRID : VIEW_TYPE_LIST;}

    @Override
    public int getItemCount() {
        return mData.size();
    }

    public void resetPrevBg() {
        if (playingIndex != -1) {
            RecyclerView.ViewHolder holder = rv.findViewHolderForAdapterPosition(playingIndex);
            if (holder != null) {
                ((MyViewHolder) holder).setBg(R.color.white_black);
                ((MyViewHolder) holder).binding.equalizer.setVisibility(View.GONE);
            }
        }
    }

    public void setNextBg() {
        if (playingIndex != -1) {
            RecyclerView.ViewHolder holder = rv.findViewHolderForAdapterPosition(playingIndex);
            if (holder != null) {
                ((MyViewHolder) holder).setBg(R.color.clickedColor);
                ((MyViewHolder) holder).binding.equalizer.setVisibility(View.VISIBLE);
            }
        }
    }

    public class MyGridViewHolder extends RecyclerView.ViewHolder {
        private MusicItemGridBinding binding;

        public MyGridViewHolder(MusicItemGridBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
        private void setBg(int color) {
            binding.getRoot().setBackgroundColor(ContextCompat.getColor(context, color));
        }

        private String setType(String path) {
            if (path.endsWith(".mp3")) return "MP3";
            else if (path.endsWith(".wav")) return "WAV";
            else if (path.endsWith(".aac")) return "AAC";
            else if (path.endsWith(".flac")) return "FLAC";
            else return "Other";
        }

        private void setImage(String path) {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            Bitmap albumArt = null;
            try {
                retriever.setDataSource(path);
                byte[] artBytes = retriever.getEmbeddedPicture(); // album image
                if (artBytes != null) albumArt = BitmapFactory.decodeByteArray(artBytes, 0, artBytes.length);

            } catch (Exception e) {

            } finally {
                Glide.with(binding.image.getContext())
                        .load(albumArt)
                        .centerCrop()
                        .sizeMultiplier(0.4f) // Load 40% of the size
                        .apply(new RequestOptions()
                                .encodeQuality(40) // Use 40% compression quality
                                .diskCacheStrategy(DiskCacheStrategy.ALL))
                        .placeholder(R.drawable.baseline_music_note_24)
                        .into(binding.image);
            }
        }

        private void setData(MusicModel musicModel) {
            binding.name.setText(musicModel.title.toString());
            setImage(musicModel.path);

            binding.type.setText(setType(musicModel.path));

            binding.det.setText(musicModel.artist);

            binding.getRoot().setOnClickListener(v -> {
                if (playingIndex != getAdapterPosition()) {
                    setBg(R.color.clickedColor);
                    binding.equalizer.setVisibility(View.VISIBLE);
                    listener.onClick(getAdapterPosition());
                    resetPrevBg();
                    playingIndex = getAdapterPosition();
                } else {
                    Toast.makeText(context, "Playing..", Toast.LENGTH_SHORT).show();
                }
            });
        }

    }

    public class MyViewHolder extends RecyclerView.ViewHolder {
        private MusicItemBinding binding;

        public MyViewHolder(MusicItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }


        private void setBg(int color) {
            binding.getRoot().setBackgroundColor(ContextCompat.getColor(context, color));
        }

        private String setType(String path) {
            if (path.endsWith(".mp3")) return "MP3";
            else if (path.endsWith(".wav")) return "WAV";
            else if (path.endsWith(".aac")) return "AAC";
            else if (path.endsWith(".flac")) return "FLAC";
            else return "Other";
        }

        private void setImage(String path) {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            Bitmap albumArt = null;
            try {
                retriever.setDataSource(path);
                byte[] artBytes = retriever.getEmbeddedPicture(); // album image
                if (artBytes != null) albumArt = BitmapFactory.decodeByteArray(artBytes, 0, artBytes.length);

            } catch (Exception e) {

            } finally {
                Glide.with(binding.image.getContext())
                        .load(albumArt)
                        .centerCrop()
                        .sizeMultiplier(0.4f) // Load 40% of the size
                        .apply(new RequestOptions()
                                .encodeQuality(40) // Use 40% compression quality
                                .diskCacheStrategy(DiskCacheStrategy.ALL))
                        .placeholder(R.drawable.baseline_music_note_24)
                        .into(binding.image);
            }
        }


        private void setData(MusicModel musicModel) {
            binding.name.setText(musicModel.title.toString());
            setImage(musicModel.path);

            binding.type.setText(setType(musicModel.path));

            binding.det.setText(musicModel.artist);

            binding.getRoot().setOnClickListener(v -> {
                if (playingIndex != getAdapterPosition()) {
                    setBg(R.color.clickedColor);
                    binding.equalizer.setVisibility(View.VISIBLE);
                    listener.onClick(getAdapterPosition());
                    resetPrevBg();
                    playingIndex = getAdapterPosition();
                } else {
                    Toast.makeText(context, "Playing..", Toast.LENGTH_SHORT).show();
                }
            });

        }
    }

}
