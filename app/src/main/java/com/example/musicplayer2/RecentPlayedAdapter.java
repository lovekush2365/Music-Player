package com.example.musicplayer2;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.example.musicplayer2.databinding.MusicItemBinding;
import com.example.musicplayer2.databinding.RecetnPlayedItemBinding;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public class RecentPlayedAdapter extends RecyclerView.Adapter<RecentPlayedAdapter.MyViewHolder> {
    public List<RecentModel> mData;
    private boolean isPlaying = false;
    private int playingIndex = -1;
    private Context context;
    public interface OnItemClick { void onClick(int pos);}
    private OnItemClick listener;

    public RecentPlayedAdapter(Context context, List<RecentModel> data, OnItemClick listener) {
        this.context = context;
        this.mData = data;
        this.listener = listener;
    }

    @Override
    public MyViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        return new MyViewHolder(RecetnPlayedItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(MyViewHolder holder, int position) {
        RecentModel item = mData.get(position);
        holder.setData(item);
    }

    @Override
    public int getItemCount() {
        return mData.size();
    }

    public class MyViewHolder extends RecyclerView.ViewHolder {
        private RecetnPlayedItemBinding binding;

        public MyViewHolder(RecetnPlayedItemBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        private String setTime(int timestampMillis) {
            if (DateUtils.isToday(timestampMillis)) return "Today";
            else if (DateUtils.isToday(timestampMillis + DateUtils.DAY_IN_MILLIS)) return "Yesterday";
            else return "Older";
        }

        private void setData(RecentModel musicModel) {
            if (musicModel.count > 1) {
                binding.count.setVisibility(View.VISIBLE);
                binding.count.setText(String.valueOf(musicModel.count));
            }
            binding.time.setText(setTime(musicModel.time));
            String fileName = musicModel.path.substring(musicModel.path.lastIndexOf("/") + 1, musicModel.path.lastIndexOf("."));
            binding.name.setText(fileName != null ? fileName : "Unknown");
            retrieveData(musicModel.path);

            binding.getRoot().setOnClickListener(v -> {
                if (musicModel.path != null) listener.onClick(getAdapterPosition());
                else Toast.makeText(context, "File not found bro", Toast.LENGTH_SHORT).show();
            });


            binding.getRoot().setOnLongClickListener(v -> {
                showDeleteDialog(getAdapterPosition());
                return false;
            });
        }


        private void playPause(int pos, int pad) {

        }

        private void retrieveData(String path) {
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
    }

    private void showDeleteDialog(int pos) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("Confirm ?")
                .setMessage("Are you sure to delete this from recent ?")
                .setPositiveButton("Delete", (d, id) -> {
                    if (new DBHelper(context).deleteRecord(mData.get(pos).path)) notifyItemRemoved(pos);
                    d.dismiss();
                })
                .setNegativeButton("Cancel", (d, id) -> d.dismiss());
        AlertDialog dialog = builder.create();
        dialog.show();
    }

}
