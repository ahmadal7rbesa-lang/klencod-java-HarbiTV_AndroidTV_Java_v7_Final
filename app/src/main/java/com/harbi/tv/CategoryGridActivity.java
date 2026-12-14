package com.harbi.tv;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.harbi.tv.models.MediaItem;
import com.harbi.tv.network.ContentFetcher;
import com.harbi.tv.ui.MediaAdapter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CategoryGridActivity extends AppCompatActivity implements MediaAdapter.OnMediaListener {

    private ContentFetcher fetcher;
    private RecyclerView recyclerGrid;
    private MediaAdapter adapter;
    private final List<MediaItem> allItems = new ArrayList<>();
    private final Set<Integer> seenIds = new HashSet<>();

    private String endpoint;
    private String mediaType;
    private int currentPage = 1;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_category_grid);

        fetcher = new ContentFetcher(this);

        String title = getIntent().getStringExtra("grid_title");
        endpoint = getIntent().getStringExtra("grid_endpoint");
        mediaType = getIntent().getStringExtra("grid_type");
        if (endpoint == null) endpoint = "discover/movie?sort_by=primary_release_date.desc&primary_release_date.lte=2026-12-31&vote_count.gte=15";
        if (mediaType == null) mediaType = "movie";

        TextView txtTitle = findViewById(R.id.txt_grid_title);
        txtTitle.setText(title != null ? title : "استعراض الكل");

        recyclerGrid = findViewById(R.id.recycler_grid);
        recyclerGrid.setLayoutManager(new GridLayoutManager(this, 5));
        adapter = new MediaAdapter(allItems, this, false);
        recyclerGrid.setAdapter(adapter);

        findViewById(R.id.btn_grid_back).setOnClickListener(v -> finish());

        Button btnLoadMore = findViewById(R.id.btn_load_more);
        btnLoadMore.setOnClickListener(v -> loadNextPage());

        loadNextPage();
    }

    private void loadNextPage() {
        if (isLoading) return;
        isLoading = true;
        Toast.makeText(this, "جاري تحميل الصفحة " + currentPage + "...", Toast.LENGTH_SHORT).show();

        fetcher.fetchPage(endpoint, mediaType, currentPage, items -> {
            isLoading = false;
            if (items != null && !items.isEmpty()) {
                int startPos = allItems.size();
                for (MediaItem m : items) {
                    if (seenIds.add(m.id)) {
                        allItems.add(m);
                    }
                }
                adapter.notifyItemRangeInserted(startPos, allItems.size() - startPos);
                if (currentPage == 1) {
                    recyclerGrid.requestFocus();
                }
                currentPage++;
            }
        });
    }

    @Override
    public void onMediaFocused(MediaItem item) {}

    @Override
    public void onMediaClicked(MediaItem item) {
        Intent intent = new Intent(this, DetailsActivity.class);
        intent.putExtra("media_item", item);
        startActivity(intent);
    }
}
