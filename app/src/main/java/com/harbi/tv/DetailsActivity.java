package com.harbi.tv;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.harbi.tv.models.MediaItem;
import com.harbi.tv.models.StreamSource;
import com.harbi.tv.network.ContentFetcher;
import com.harbi.tv.network.LibraryManager;

public class DetailsActivity extends AppCompatActivity {

    private MediaItem item;
    private LibraryManager libraryManager;
    private ContentFetcher fetcher;

    private int selectedSeason = 1;
    private int selectedEpisode = 1;
    private int totalSeasons = 1;

    private Button btnSeason, btnEpisode;
    private LinearLayout streamsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_details);

        item = (MediaItem) getIntent().getSerializableExtra("media_item");
        if (item == null) {
            finish();
            return;
        }

        libraryManager = new LibraryManager(this);
        fetcher = new ContentFetcher(this);

        ImageView imgPoster = findViewById(R.id.img_detail_poster);
        TextView txtTitle = findViewById(R.id.txt_detail_title);
        TextView txtMeta = findViewById(R.id.txt_detail_meta);
        TextView txtOverview = findViewById(R.id.txt_detail_overview);
        Button btnLib = findViewById(R.id.btn_detail_lib);
        LinearLayout epLayout = findViewById(R.id.layout_episode_selector);
        btnSeason = findViewById(R.id.btn_season);
        btnEpisode = findViewById(R.id.btn_episode);
        streamsContainer = findViewById(R.id.streams_container);

        txtTitle.setText(item.title);
        txtMeta.setText(String.format("★ %.1f  |  %s", item.rating, item.releaseDate));
        txtOverview.setText(item.overview);

        Glide.with(this)
                .load(item.getFullPosterUrl())
                .placeholder(R.mipmap.ic_launcher)
                .error(R.mipmap.ic_launcher)
                .into(imgPoster);

        btnLib.setText(libraryManager.isInLibrary(item.id) ? R.string.remove_library : R.string.add_library);
        btnLib.setOnClickListener(v -> {
            libraryManager.toggleLibrary(item);
            btnLib.setText(libraryManager.isInLibrary(item.id) ? R.string.remove_library : R.string.add_library);
            Toast.makeText(this, "تم التحديث في مكتبتي", Toast.LENGTH_SHORT).show();
        });

        if ("tv".equals(item.mediaType)) {
            epLayout.setVisibility(View.VISIBLE);
            fetcher.fetchTvSeasonsCount(item.id, count -> totalSeasons = count);

            btnSeason.setOnClickListener(v -> showNumberPicker("اختر الموسم", totalSeasons, num -> {
                selectedSeason = num;
                selectedEpisode = 1;
                btnSeason.setText("الموسم " + selectedSeason);
                btnEpisode.setText("الحلقة 1");
                loadStreams();
            }));

            btnEpisode.setOnClickListener(v -> showNumberPicker("اختر الحلقة", 30, num -> {
                selectedEpisode = num;
                btnEpisode.setText("الحلقة " + selectedEpisode);
                loadStreams();
            }));
            btnSeason.requestFocus();
        } else {
            btnLib.requestFocus();
        }

        loadStreams();
    }

    private interface OnNumberPicked {
        void onPicked(int number);
    }

    private void showNumberPicker(String title, int max, OnNumberPicked callback) {
        String[] options = new String[max];
        for (int i = 0; i < max; i++) {
            options[i] = String.valueOf(i + 1);
        }
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(options, (d, which) -> callback.onPicked(which + 1))
                .show();
    }

    private void loadStreams() {
        streamsContainer.removeAllViews();
        TextView loading = new TextView(this);
        loading.setText("جاري جلب السيرفرات السحابية...");
        loading.setTextColor(Color.parseColor("#A0AEC0"));
        loading.setPadding(12, 12, 12, 12);
        streamsContainer.addView(loading);

        fetcher.resolveStreams(item, selectedSeason, selectedEpisode, streams -> {
            streamsContainer.removeAllViews();
            float density = getResources().getDisplayMetrics().density;

            for (StreamSource s : streams) {
                Button streamBtn = new Button(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        (int) (54 * density)
                );
                lp.bottomMargin = (int) (10 * density);
                streamBtn.setLayoutParams(lp);
                streamBtn.setBackgroundResource(R.drawable.btn_secondary_selector);
                streamBtn.setTextColor(Color.WHITE);
                streamBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                streamBtn.setPadding((int) (18 * density), 0, (int) (18 * density), 0);
                streamBtn.setText("▶   " + s.name + "   [" + s.title + "]");
                streamBtn.setFocusable(true);

                streamBtn.setOnClickListener(v -> {
                    String playbackKey = "tv".equals(item.mediaType)
                            ? (item.id + "_s" + selectedSeason + "_e" + selectedEpisode)
                            : ("movie_" + item.id);

                    Intent intent = new Intent(this, PlayerActivity.class);
                    intent.putExtra("stream_url", s.url);
                    intent.putExtra("playback_key", playbackKey);
                    startActivity(intent);
                });

                streamsContainer.addView(streamBtn);
            }
        });
    }
}
