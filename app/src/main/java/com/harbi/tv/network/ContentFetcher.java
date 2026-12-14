package com.harbi.tv.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import com.harbi.tv.models.MediaItem;
import com.harbi.tv.models.StreamSource;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ContentFetcher {
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();
    private final LibraryManager libraryManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface MediaCallback {
        void onResult(List<MediaItem> items);
        default void onError(String error) {}
    }

    public interface StreamCallback {
        void onStreamsFound(List<StreamSource> streams);
    }

    public interface SeasonCountCallback {
        void onSeasonsLoaded(int numberOfSeasons);
    }

    public ContentFetcher(Context context) {
        this.libraryManager = new LibraryManager(context);
    }

    private String safeString(JSONObject obj, String key, String fallback) {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return fallback;
        String val = obj.optString(key, fallback);
        return "null".equalsIgnoreCase(val) ? fallback : val;
    }

    private List<MediaItem> fetchSinglePageSync(String endpoint, String defaultType, int page) throws Exception {
        String apiKey = libraryManager.getTmdbKey();
        String sep = endpoint.contains("?") ? "&" : "?";
        String url = "https://api.themoviedb.org/3/" + endpoint + sep + "api_key=" + apiKey + "&language=ar-SA&page=" + page;

        Request request = new Request.Builder().url(url).build();
        List<MediaItem> items = new ArrayList<>();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) return items;

            JSONObject root = new JSONObject(response.body().string());
            JSONArray results = root.getJSONArray("results");

            for (int i = 0; i < results.length(); i++) {
                JSONObject obj = results.getJSONObject(i);
                String mType = safeString(obj, "media_type", defaultType);
                if ("person".equalsIgnoreCase(mType)) continue;

                MediaItem item = new MediaItem();
                item.id = obj.getInt("id");
                item.mediaType = mType;
                item.title = obj.has("title") ? safeString(obj, "title", "") : safeString(obj, "name", "");
                if (item.title.isEmpty()) continue;

                item.posterPath = safeString(obj, "poster_path", "");
                if (item.posterPath.isEmpty()) continue;

                item.overview = safeString(obj, "overview", "");
                if (item.overview.isEmpty()) {
                    item.overview = "اضغط للمشاهدة واستعراض السيرفرات السحابية المتاحة.";
                }
                item.backdropPath = safeString(obj, "backdrop_path", "");
                item.rating = obj.optDouble("vote_average", 0.0);
                item.releaseDate = obj.has("release_date")
                        ? safeString(obj, "release_date", "")
                        : safeString(obj, "first_air_date", "");
                items.add(item);
            }
        }
        return items;
    }

    public void fetchCategory(String endpoint, String defaultType, boolean sortByNewest, MediaCallback callback) {
        new Thread(() -> {
            try {
                List<MediaItem> combined = new ArrayList<>();
                Set<Integer> seenIds = new HashSet<>();

                for (int p = 1; p <= 2; p++) {
                    for (MediaItem m : fetchSinglePageSync(endpoint, defaultType, p)) {
                        if (seenIds.add(m.id)) {
                            combined.add(m);
                        }
                    }
                }

                if (sortByNewest) {
                    Collections.sort(combined, (a, b) -> {
                        String dA = a.releaseDate != null ? a.releaseDate : "";
                        String dB = b.releaseDate != null ? b.releaseDate : "";
                        return dB.compareTo(dA);
                    });
                }

                mainHandler.post(() -> callback.onResult(combined));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    public void fetchPage(String endpoint, String defaultType, int page, MediaCallback callback) {
        new Thread(() -> {
            try {
                List<MediaItem> items = fetchSinglePageSync(endpoint, defaultType, page);
                mainHandler.post(() -> callback.onResult(items));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    public void searchMulti(String query, MediaCallback callback) {
        try {
            String encoded = URLEncoder.encode(query, "UTF-8");
            fetchCategory("search/multi?query=" + encoded, "movie", false, callback);
        } catch (Exception e) {
            mainHandler.post(() -> callback.onError(e.getMessage()));
        }
    }

    public void fetchTvSeasonsCount(int tvId, SeasonCountCallback callback) {
        new Thread(() -> {
            int seasons = 1;
            try {
                String apiKey = libraryManager.getTmdbKey();
                String url = "https://api.themoviedb.org/3/tv/" + tvId + "?api_key=" + apiKey;
                try (Response res = client.newCall(new Request.Builder().url(url).build()).execute()) {
                    if (res.isSuccessful() && res.body() != null) {
                        JSONObject json = new JSONObject(res.body().string());
                        seasons = Math.max(1, json.optInt("number_of_seasons", 1));
                    }
                }
            } catch (Exception ignored) {}
            int finalSeasons = seasons;
            mainHandler.post(() -> callback.onSeasonsLoaded(finalSeasons));
        }).start();
    }

    public void resolveStreams(MediaItem item, int season, int episode, StreamCallback callback) {
        new Thread(() -> {
            List<StreamSource> foundStreams = new ArrayList<>();
            try {
                String apiKey = libraryManager.getTmdbKey();
                String pathType = "tv".equals(item.mediaType) ? "tv" : "movie";
                String extUrl = "https://api.themoviedb.org/3/" + pathType + "/" + item.id + "/external_ids?api_key=" + apiKey;

                String imdbId = "";
                try (Response res = client.newCall(new Request.Builder().url(extUrl).build()).execute()) {
                    if (res.isSuccessful() && res.body() != null) {
                        JSONObject extJson = new JSONObject(res.body().string());
                        imdbId = safeString(extJson, "imdb_id", "");
                    }
                }

                if (!imdbId.isEmpty()) {
                    String streamType = "tv".equals(item.mediaType) ? "series" : "movie";
                    String streamId = "tv".equals(item.mediaType)
                            ? (imdbId + ":" + season + ":" + episode)
                            : imdbId;

                    for (String addonBase : libraryManager.getAddons()) {
                        if (addonBase.contains("cinemeta")) continue;
                        String streamEndpoint = addonBase + "/stream/" + streamType + "/" + streamId + ".json";
                        try (Response sRes = client.newCall(new Request.Builder().url(streamEndpoint).build()).execute()) {
                            if (sRes.isSuccessful() && sRes.body() != null) {
                                JSONObject sJson = new JSONObject(sRes.body().string());
                                JSONArray streamsArr = sJson.optJSONArray("streams");
                                if (streamsArr != null) {
                                    for (int i = 0; i < streamsArr.length(); i++) {
                                        JSONObject sObj = streamsArr.getJSONObject(i);
                                        String directUrl = safeString(sObj, "url", "");
                                        if (!directUrl.isEmpty()) {
                                            String name = safeString(sObj, "name", "سيرفر سحابي");
                                            String title = safeString(sObj, "title", "جودة عالية HD");
                                            foundStreams.add(new StreamSource(name, title, directUrl, "HD"));
                                        }
                                    }
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                }
            } catch (Exception ignored) {}

            if (foundStreams.isEmpty()) {
                foundStreams.add(new StreamSource(
                    "مشغل Harbi TV التجريبي (سيرفر مباشر)",
                    "بث تجريبي 1080p - أرسل رابط Addon أو M3U من جوالك",
                    "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    "1080p HLS"
                ));
            }

            mainHandler.post(() -> callback.onStreamsFound(foundStreams));
        }).start();
    }
}
