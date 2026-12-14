package com.harbi.tv;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.harbi.tv.models.MediaItem;
import com.harbi.tv.network.ContentFetcher;
import com.harbi.tv.network.LibraryManager;
import com.harbi.tv.server.LocalPhoneServer;
import com.harbi.tv.ui.MediaAdapter;
import java.util.List;

public class MainActivity extends AppCompatActivity implements MediaAdapter.OnMediaListener, LocalPhoneServer.PhoneCommandListener {

    private ContentFetcher fetcher;
    private LibraryManager libraryManager;
    private LocalPhoneServer phoneServer;

    private LinearLayout sidebarContainer;
    private TextView txtBrandName, txtPhoneIp;
    private Button[] navButtons;
    private final String[] navLabels = {"البحث", "الرئيسية", "الأفلام", "المسلسلات", "أنمي", "مكتبتي", "ربط الهاتف", "الإعدادات"};
    private boolean isSidebarExpanded = true;

    private RecyclerView recyclerRow1, recyclerRow2, recyclerRow3;
    private TextView txtRow1Title, txtRow2Title, txtRow3Title, txtHeroTitle, txtHeroMeta, txtHeroOverview;
    private LinearLayout headerRow3;
    private ImageView imgHeroBackdrop;
    private Button btnHeroWatch, btnHeroLibrary, btnShowAllRow1, btnShowAllRow2, btnShowAllRow3;
    private LinearLayout searchContainer;
    private EditText edtSearch;

    private String row1Endpoint, row1Type, row1GridTitle;
    private String row2Endpoint, row2Type, row2GridTitle;
    private String row3Endpoint, row3Type, row3GridTitle;

    private MediaItem currentHeroItem;

    private static final String EP_RECENT_MOVIES = "discover/movie?sort_by=primary_release_date.desc&primary_release_date.gte=2025-01-01&primary_release_date.lte=2026-12-31&vote_count.gte=20";
    private static final String EP_ALL_MOVIES_NEWEST = "discover/movie?sort_by=primary_release_date.desc&primary_release_date.lte=2026-12-31&vote_count.gte=25";

    private static final String EP_RECENT_SERIES = "discover/tv?sort_by=first_air_date.desc&first_air_date.gte=2025-01-01&first_air_date.lte=2026-12-31&vote_count.gte=15&without_genres=16";
    private static final String EP_ALL_SERIES_NEWEST = "discover/tv?sort_by=first_air_date.desc&first_air_date.lte=2026-12-31&vote_count.gte=20&without_genres=16";

    private static final String EP_RECENT_ANIME = "discover/tv?with_genres=16&with_original_language=ja&sort_by=first_air_date.desc&first_air_date.gte=2025-01-01&first_air_date.lte=2026-12-31&vote_count.gte=5";
    private static final String EP_ALL_ANIME_NEWEST = "discover/tv?with_genres=16&with_original_language=ja&sort_by=first_air_date.desc&first_air_date.lte=2026-12-31&vote_count.gte=10";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        LibraryManager.cleanAppCacheIfNeeded(this);

        fetcher = new ContentFetcher(this);
        libraryManager = new LibraryManager(this);

        initViews();
        setupAutoCollapseSidebar();
        setupNavigation();
        startPhoneBridgeServer();
        loadHomeContent();
    }

    private void initViews() {
        sidebarContainer = findViewById(R.id.sidebar_container);
        txtBrandName = findViewById(R.id.txt_brand_name);
        txtPhoneIp = findViewById(R.id.txt_phone_ip);

        navButtons = new Button[]{
            findViewById(R.id.nav_search),
            findViewById(R.id.nav_home),
            findViewById(R.id.nav_movies),
            findViewById(R.id.nav_series),
            findViewById(R.id.nav_anime),
            findViewById(R.id.nav_library),
            findViewById(R.id.nav_phone),
            findViewById(R.id.nav_settings)
        };

        recyclerRow1 = findViewById(R.id.recycler_row1);
        recyclerRow2 = findViewById(R.id.recycler_row2);
        recyclerRow3 = findViewById(R.id.recycler_row3);
        recyclerRow1.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        recyclerRow2.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        recyclerRow3.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));

        txtRow1Title = findViewById(R.id.txt_row1_title);
        txtRow2Title = findViewById(R.id.txt_row2_title);
        txtRow3Title = findViewById(R.id.txt_row3_title);
        headerRow3 = findViewById(R.id.header_row3);

        btnShowAllRow1 = findViewById(R.id.btn_show_all_row1);
        btnShowAllRow2 = findViewById(R.id.btn_show_all_row2);
        btnShowAllRow3 = findViewById(R.id.btn_show_all_row3);

        btnShowAllRow1.setOnClickListener(v -> openCategoryGrid(row1GridTitle, row1Endpoint, row1Type));
        btnShowAllRow2.setOnClickListener(v -> openCategoryGrid(row2GridTitle, row2Endpoint, row2Type));
        btnShowAllRow3.setOnClickListener(v -> openCategoryGrid(row3GridTitle, row3Endpoint, row3Type));

        txtHeroTitle = findViewById(R.id.txt_hero_title);
        txtHeroMeta = findViewById(R.id.txt_hero_meta);
        txtHeroOverview = findViewById(R.id.txt_hero_overview);
        imgHeroBackdrop = findViewById(R.id.img_hero_backdrop);

        btnHeroWatch = findViewById(R.id.btn_hero_watch);
        btnHeroLibrary = findViewById(R.id.btn_hero_library);
        searchContainer = findViewById(R.id.search_container);
        edtSearch = findViewById(R.id.edt_search);

        btnHeroWatch.setOnClickListener(v -> {
            if (currentHeroItem != null) openDetails(currentHeroItem);
        });

        btnHeroLibrary.setOnClickListener(v -> {
            if (currentHeroItem != null) {
                libraryManager.toggleLibrary(currentHeroItem);
                updateHeroLibraryButton();
                Toast.makeText(this, "تم تحديث مكتبتي السحابية", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btn_do_search).setOnClickListener(v -> executeSearch(edtSearch.getText().toString()));
        edtSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                executeSearch(edtSearch.getText().toString());
                return true;
            }
            return false;
        });
    }

    private void openCategoryGrid(String title, String endpoint, String type) {
        Intent intent = new Intent(this, CategoryGridActivity.class);
        intent.putExtra("grid_title", title);
        intent.putExtra("grid_endpoint", endpoint);
        intent.putExtra("grid_type", type);
        startActivity(intent);
    }

    private void setupAutoCollapseSidebar() {
        View.OnFocusChangeListener sidebarFocusListener = (v, hasFocus) -> {
            sidebarContainer.post(() -> {
                boolean anyNavFocused = false;
                for (Button b : navButtons) {
                    if (b.hasFocus()) {
                        anyNavFocused = true;
                        break;
                    }
                }
                setSidebarExpanded(anyNavFocused);
            });
        };
        for (Button b : navButtons) {
            b.setOnFocusChangeListener(sidebarFocusListener);
        }
        setSidebarExpanded(false);
    }

    private void setSidebarExpanded(boolean expand) {
        if (isSidebarExpanded == expand) return;
        isSidebarExpanded = expand;
        float density = getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams lp = sidebarContainer.getLayoutParams();
        lp.width = (int) ((expand ? 205 : 64) * density);
        sidebarContainer.setLayoutParams(lp);

        txtBrandName.setVisibility(expand ? View.VISIBLE : View.GONE);
        txtPhoneIp.setVisibility(expand ? View.VISIBLE : View.GONE);
        for (int i = 0; i < navButtons.length; i++) {
            navButtons[i].setText(expand ? navLabels[i] : "");
        }
    }

    private void setupNavigation() {
        findViewById(R.id.nav_home).setOnClickListener(v -> {
            searchContainer.setVisibility(View.GONE);
            loadHomeContent();
        });

        findViewById(R.id.nav_search).setOnClickListener(v -> {
            searchContainer.setVisibility(View.VISIBLE);
            edtSearch.requestFocus();
        });

        findViewById(R.id.nav_movies).setOnClickListener(v -> {
            searchContainer.setVisibility(View.GONE);
            headerRow3.setVisibility(View.VISIBLE);
            recyclerRow3.setVisibility(View.VISIBLE);

            txtRow1Title.setText("أحدث الأفلام (2025 - 2026)");
            row1GridTitle = "جميع الأفلام (من الأحدث للأقدم)";
            row1Endpoint = EP_ALL_MOVIES_NEWEST;
            row1Type = "movie";

            txtRow2Title.setText("أفلام أكشن وإثارة حديثة");
            row2GridTitle = "جميع أفلام الأكشن والإثارة (من الأحدث للأقدم)";
            row2Endpoint = "discover/movie?with_genres=28,53&sort_by=primary_release_date.desc&primary_release_date.lte=2026-12-31&vote_count.gte=15";
            row2Type = "movie";

            txtRow3Title.setText("أفلام خيال علمي ورعب حديثة");
            row3GridTitle = "جميع أفلام الخيال العلمي والرعب (من الأحدث للأقدم)";
            row3Endpoint = "discover/movie?with_genres=878,27&sort_by=primary_release_date.desc&primary_release_date.lte=2026-12-31&vote_count.gte=15";
            row3Type = "movie";

            fetcher.fetchCategory(EP_RECENT_MOVIES, "movie", true, items -> setRowData(recyclerRow1, items, true));
            fetcher.fetchCategory(row2Endpoint, "movie", true, items -> setRowData(recyclerRow2, items, false));
            fetcher.fetchCategory(row3Endpoint, "movie", true, items -> setRowData(recyclerRow3, items, false));
        });

        findViewById(R.id.nav_series).setOnClickListener(v -> {
            searchContainer.setVisibility(View.GONE);
            headerRow3.setVisibility(View.VISIBLE);
            recyclerRow3.setVisibility(View.VISIBLE);

            txtRow1Title.setText("أحدث المسلسلات (2025 - 2026)");
            row1GridTitle = "جميع المسلسلات (من الأحدث للأقدم)";
            row1Endpoint = EP_ALL_SERIES_NEWEST;
            row1Type = "tv";

            txtRow2Title.setText("مسلسلات جريمة وغموض حديثة");
            row2GridTitle = "جميع مسلسلات الجريمة والغموض (من الأحدث للأقدم)";
            row2Endpoint = "discover/tv?with_genres=80,9648&without_genres=16&sort_by=first_air_date.desc&first_air_date.lte=2026-12-31&vote_count.gte=10";
            row2Type = "tv";

            txtRow3Title.setText("مسلسلات خيال علمي وأكشن حديثة");
            row3GridTitle = "جميع مسلسلات الخيال العلمي والأكشن (من الأحدث للأقدم)";
            row3Endpoint = "discover/tv?with_genres=10765,10759&without_genres=16&sort_by=first_air_date.desc&first_air_date.lte=2026-12-31&vote_count.gte=10";
            row3Type = "tv";

            fetcher.fetchCategory(EP_RECENT_SERIES, "tv", true, items -> setRowData(recyclerRow1, items, true));
            fetcher.fetchCategory(row2Endpoint, "tv", true, items -> setRowData(recyclerRow2, items, false));
            fetcher.fetchCategory(row3Endpoint, "tv", true, items -> setRowData(recyclerRow3, items, false));
        });

        findViewById(R.id.nav_anime).setOnClickListener(v -> {
            searchContainer.setVisibility(View.GONE);
            headerRow3.setVisibility(View.GONE);
            recyclerRow3.setVisibility(View.GONE);

            txtRow1Title.setText("أحدث مسلسلات الأنمي (2025 - 2026)");
            row1GridTitle = "جميع مسلسلات الأنمي (من الأحدث للأقدم)";
            row1Endpoint = EP_ALL_ANIME_NEWEST;
            row1Type = "tv";

            txtRow2Title.setText("أحدث أفلام الأنمي");
            row2GridTitle = "جميع أفلام الأنمي (من الأحدث للأقدم)";
            row2Endpoint = "discover/movie?with_genres=16&with_original_language=ja&sort_by=primary_release_date.desc&primary_release_date.lte=2026-12-31&vote_count.gte=5";
            row2Type = "movie";

            fetcher.fetchCategory(EP_RECENT_ANIME, "tv", true, items -> setRowData(recyclerRow1, items, true));
            fetcher.fetchCategory(row2Endpoint, "movie", true, items -> setRowData(recyclerRow2, items, false));
        });

        findViewById(R.id.nav_library).setOnClickListener(v -> {
            searchContainer.setVisibility(View.GONE);
            headerRow3.setVisibility(View.GONE);
            recyclerRow3.setVisibility(View.GONE);

            List<MediaItem> saved = libraryManager.getLibrary();
            txtRow1Title.setText("مكتبتي المحفوظة (" + saved.size() + ")");
            row1GridTitle = "جميع الأفلام (من الأحدث للأقدم)";
            row1Endpoint = EP_ALL_MOVIES_NEWEST;
            row1Type = "movie";

            txtRow2Title.setText("أحدث الإصدارات المقترحة");
            row2GridTitle = "جميع المسلسلات (من الأحدث للأقدم)";
            row2Endpoint = EP_ALL_SERIES_NEWEST;
            row2Type = "tv";

            setRowData(recyclerRow1, saved, !saved.isEmpty());
            fetcher.fetchCategory(EP_RECENT_MOVIES, "movie", true, items -> setRowData(recyclerRow2, items, saved.isEmpty()));
        });

        findViewById(R.id.nav_phone).setOnClickListener(v -> showPhoneLinkDialog());
        findViewById(R.id.nav_settings).setOnClickListener(v -> showSettingsDialog());
    }

    private void loadHomeContent() {
        headerRow3.setVisibility(View.VISIBLE);
        recyclerRow3.setVisibility(View.VISIBLE);

        txtRow1Title.setText("أفلام حديثة (2025 - 2026)");
        row1GridTitle = "جميع الأفلام (من الأحدث للأقدم)";
        row1Endpoint = EP_ALL_MOVIES_NEWEST;
        row1Type = "movie";

        txtRow2Title.setText("مسلسلات حديثة (2025 - 2026)");
        row2GridTitle = "جميع المسلسلات (من الأحدث للأقدم)";
        row2Endpoint = EP_ALL_SERIES_NEWEST;
        row2Type = "tv";

        txtRow3Title.setText("أنمي حديث (2025 - 2026)");
        row3GridTitle = "جميع الأنمي (من الأحدث للأقدم)";
        row3Endpoint = EP_ALL_ANIME_NEWEST;
        row3Type = "tv";

        fetcher.fetchCategory(EP_RECENT_MOVIES, "movie", true, items -> setRowData(recyclerRow1, items, true));
        fetcher.fetchCategory(EP_RECENT_SERIES, "tv", true, items -> setRowData(recyclerRow2, items, false));
        fetcher.fetchCategory(EP_RECENT_ANIME, "tv", true, items -> setRowData(recyclerRow3, items, false));
    }

    private void executeSearch(String query) {
        if (query == null || query.trim().isEmpty()) return;
        txtRow1Title.setText("نتائج البحث عن: " + query);
        fetcher.searchMulti(query.trim(), items -> setRowData(recyclerRow1, items, true));
    }

    private void setRowData(RecyclerView recycler, List<MediaItem> items, boolean updateHero) {
        recycler.setAdapter(new MediaAdapter(items, this, true));
        if (updateHero && items != null && !items.isEmpty()) {
            onMediaFocused(items.get(0));
            btnHeroWatch.requestFocus();
        }
    }

    @Override
    public void onMediaFocused(MediaItem item) {
        currentHeroItem = item;
        txtHeroTitle.setText(item.title);
        String typeLabel = "tv".equals(item.mediaType) ? "مسلسل" : "فيلم";
        txtHeroMeta.setText(String.format("★ %.1f  |  %s  |  %s", item.rating, typeLabel, item.releaseDate));
        txtHeroOverview.setText(item.overview);
        updateHeroLibraryButton();

        Glide.with(this)
                .load(item.getFullBackdropUrl())
                .centerCrop()
                .into(imgHeroBackdrop);
    }

    private void updateHeroLibraryButton() {
        if (currentHeroItem == null) return;
        boolean saved = libraryManager.isInLibrary(currentHeroItem.id);
        btnHeroLibrary.setText(saved ? R.string.remove_library : R.string.add_library);
    }

    @Override
    public void onMediaClicked(MediaItem item) {
        openDetails(item);
    }

    private void openDetails(MediaItem item) {
        Intent intent = new Intent(this, DetailsActivity.class);
        intent.putExtra("media_item", item);
        startActivity(intent);
    }

    private void startPhoneBridgeServer() {
        String pin = libraryManager.getPhonePin();
        phoneServer = new LocalPhoneServer(pin, this);
        phoneServer.start();
        String ip = LocalPhoneServer.getDeviceIpAddress();
        txtPhoneIp.setText("http://" + ip + ":" + LocalPhoneServer.PORT + "\nPIN: " + pin);
    }

    private Bitmap generateQrCodeBitmap(String text, int size) {
        try {
            BitMatrix bitMatrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size);
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    bmp.setPixel(x, y, bitMatrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private void showPhoneLinkDialog() {
        String ip = LocalPhoneServer.getDeviceIpAddress();
        String pin = libraryManager.getPhonePin();
        String url = "http://" + ip + ":" + LocalPhoneServer.PORT;

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(36, 28, 36, 16);

        Bitmap qrBmp = generateQrCodeBitmap(url, 420);
        if (qrBmp != null) {
            ImageView qrView = new ImageView(this);
            qrView.setImageBitmap(qrBmp);
            qrView.setPadding(12, 12, 12, 12);
            qrView.setBackgroundColor(Color.WHITE);
            LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(340, 340);
            qrLp.bottomMargin = 18;
            qrView.setLayoutParams(qrLp);
            layout.addView(qrView);
        }

        TextView msgView = new TextView(this);
        msgView.setGravity(Gravity.CENTER);
        msgView.setTextColor(Color.WHITE);
        msgView.setTextSize(15f);
        msgView.setText("امسح الباركود بكاميرا جوالك أو افتح الرابط:\n" + url +
                        "\n\n🔐 رمز الحماية (PIN): " + pin);
        layout.addView(msgView);

        new AlertDialog.Builder(this)
                .setTitle("📱 ربط الهاتف مع Harbi TV")
                .setView(layout)
                .setPositiveButton("حسناً", null)
                .show();
    }

    private void showSettingsDialog() {
        EditText input = new EditText(this);
        input.setHint("أدخل مفتاح TMDB API الخاص بك (اختياري)");
        input.setText(libraryManager.getTmdbKey());

        new AlertDialog.Builder(this)
                .setTitle("⚙️ إعدادات Harbi TV")
                .setMessage("عدد الإضافات السحابية المفعلة: " + libraryManager.getAddons().size() + "\nلتحديث مفتاح TMDB API:")
                .setView(input)
                .setPositiveButton("حفظ", (d, w) -> {
                    String newKey = input.getText().toString().trim();
                    if (!newKey.isEmpty()) {
                        libraryManager.saveTmdbKey(newKey);
                        Toast.makeText(this, "تم حفظ مفتاح TMDB بنجاح", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    @Override
    public void onSearchFromPhone(String query) {
        runOnUiThread(() -> {
            searchContainer.setVisibility(View.VISIBLE);
            edtSearch.setText(query);
            executeSearch(query);
        });
    }

    @Override
    public void onPlayUrlFromPhone(String url) {
        runOnUiThread(() -> {
            Intent intent = new Intent(this, PlayerActivity.class);
            intent.putExtra("stream_url", url);
            intent.putExtra("playback_key", "direct_" + url.hashCode());
            startActivity(intent);
        });
    }

    @Override
    public void onAddonAddedFromPhone(String addonUrl) {
        runOnUiThread(() -> {
            libraryManager.saveCustomAddon(addonUrl);
            Toast.makeText(this, "تمت إضافة المصدر السحابي من الهاتف بنجاح!", Toast.LENGTH_LONG).show();
        });
    }

    @Override
    public void onTmdbKeyUpdatedFromPhone(String apiKey) {
        runOnUiThread(() -> {
            if (apiKey != null && !apiKey.isEmpty()) {
                libraryManager.saveTmdbKey(apiKey);
                Toast.makeText(this, "تم تحديث مفتاح TMDB من الهاتف!", Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (phoneServer != null) phoneServer.stop();
    }
}