package com.harbi.tv.ui;

import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.harbi.tv.R;
import com.harbi.tv.models.MediaItem;
import java.util.List;

public class MediaAdapter extends RecyclerView.Adapter<MediaAdapter.ViewHolder> {
    private final List<MediaItem> items;
    private final OnMediaListener listener;
    private final boolean isHorizontalRow;

    public interface OnMediaListener {
        void onMediaFocused(MediaItem item);
        void onMediaClicked(MediaItem item);
    }

    public MediaAdapter(List<MediaItem> items, OnMediaListener listener) {
        this(items, listener, true);
    }

    public MediaAdapter(List<MediaItem> items, OnMediaListener listener, boolean isHorizontalRow) {
        this.items = items;
        this.listener = listener;
        this.isHorizontalRow = isHorizontalRow;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_poster, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MediaItem item = items.get(position);
        holder.title.setText(item.title);
        holder.year.setText(item.getYear());
        holder.rating.setText(String.format("★ %.1f", item.rating));
        holder.selectedBadge.setVisibility(View.GONE);

        Glide.with(holder.poster.getContext())
                .load(item.getFullPosterUrl())
                .placeholder(R.mipmap.ic_launcher)
                .error(R.mipmap.ic_launcher)
                .centerCrop()
                .into(holder.poster);

        holder.itemView.setOnFocusChangeListener((v, hasFocus) -> {
            v.animate().scaleX(hasFocus ? 1.07f : 1.0f).scaleY(hasFocus ? 1.07f : 1.0f).setDuration(150).start();
            holder.selectedBadge.setVisibility(hasFocus ? View.VISIBLE : View.GONE);
            if (hasFocus && listener != null) {
                listener.onMediaFocused(item);
            }
        });

        // Prevent D-pad RIGHT in RTL horizontal rows from escaping to the sidebar unless on the very first item (pos 0)
        holder.itemView.setOnKeyListener((v, keyCode, event) -> {
            if (isHorizontalRow && event.getAction() == KeyEvent.ACTION_DOWN) {
                int pos = holder.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return false;
                RecyclerView rv = (RecyclerView) v.getParent();
                if (rv == null) return false;

                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && pos > 0) {
                    rv.smoothScrollToPosition(pos - 1);
                    RecyclerView.ViewHolder prev = rv.findViewHolderForAdapterPosition(pos - 1);
                    if (prev != null && prev.itemView != null) {
                        prev.itemView.requestFocus();
                    }
                    return true;
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && pos < items.size() - 1) {
                    rv.smoothScrollToPosition(pos + 1);
                    RecyclerView.ViewHolder next = rv.findViewHolderForAdapterPosition(pos + 1);
                    if (next != null && next.itemView != null) {
                        next.itemView.requestFocus();
                    }
                    return true;
                }
            }
            return false;
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onMediaClicked(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView poster;
        TextView title, year, rating, selectedBadge;

        ViewHolder(View itemView) {
            super(itemView);
            poster = itemView.findViewById(R.id.img_poster);
            title = itemView.findViewById(R.id.txt_title);
            year = itemView.findViewById(R.id.txt_year);
            rating = itemView.findViewById(R.id.txt_rating);
            selectedBadge = itemView.findViewById(R.id.txt_selected_badge);
        }
    }
}
