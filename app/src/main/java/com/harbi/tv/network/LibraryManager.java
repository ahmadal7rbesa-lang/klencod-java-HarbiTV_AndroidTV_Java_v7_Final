package com.harbi.tv.network;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.harbi.tv.models.MediaItem;
import java.io.File;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class LibraryManager {
    private static final String PREF_NAME = "harbi_tv_cloud_lib";
    private static final String KEY_SAVED = "saved_items";
    private static final String KEY_ADDONS = "addon_urls";
    private static final String KEY_TMDB = "tmdb_api_key";
    private static final String KEY_PIN = "phone_pin";

    public static final String DEFAULT_ADDON = "https://v3-cinemeta.strem.io";
    private static final long MAX_CACHE_BYTES = 100L * 1024L * 1024L;

    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public LibraryManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public List<MediaItem> getLibrary() {
        String json = prefs.getString(KEY_SAVED, "[]");
        Type type = new TypeToken<ArrayList<MediaItem>>(){}.getType();
        List<MediaItem> list = gson.fromJson(json, type);
        return list != null ? list : new ArrayList<>();
    }

    public boolean isInLibrary(int id) {
        for (MediaItem item : getLibrary()) {
            if (item.id == id) return true;
        }
        return false;
    }

    public void toggleLibrary(MediaItem item) {
        List<MediaItem> list = getLibrary();
        boolean removed = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == item.id) {
                list.remove(i);
                removed = true;
                break;
            }
        }
        if (!removed) {
            list.add(0, item);
        }
        prefs.edit().putString(KEY_SAVED, gson.toJson(list)).apply();
    }

    public void saveCustomAddon(String url) {
        String cleanUrl = url.trim().replace("/manifest.json", "");
        if (cleanUrl.endsWith("/")) cleanUrl = cleanUrl.substring(0, cleanUrl.length() - 1);
        List<String> addons = getAddons();
        if (!addons.contains(cleanUrl)) {
            addons.add(0, cleanUrl);
            prefs.edit().putString(KEY_ADDONS, gson.toJson(addons)).apply();
        }
    }

    public List<String> getAddons() {
        String json = prefs.getString(KEY_ADDONS, "[]");
        Type type = new TypeToken<ArrayList<String>>(){}.getType();
        List<String> list = gson.fromJson(json, type);
        if (list == null) list = new ArrayList<>();
        if (!list.contains(DEFAULT_ADDON)) list.add(DEFAULT_ADDON);
        return list;
    }

    public void saveTmdbKey(String key) {
        prefs.edit().putString(KEY_TMDB, key.trim()).apply();
    }

    public String getTmdbKey() {
        return prefs.getString(KEY_TMDB, "4ef0d7355d9ffb5151e987764708ce96");
    }

    public String getPhonePin() {
        String pin = prefs.getString(KEY_PIN, "");
        if (pin.isEmpty()) {
            pin = String.format("%04d", new Random().nextInt(10000));
            prefs.edit().putString(KEY_PIN, pin).apply();
        }
        return pin;
    }

    public void savePlaybackPosition(String playbackKey, long positionMs) {
        prefs.edit().putLong("pos_" + playbackKey, positionMs).apply();
    }

    public long getPlaybackPosition(String playbackKey) {
        return prefs.getLong("pos_" + playbackKey, 0L);
    }

    public static void cleanAppCacheIfNeeded(Context context) {
        try {
            File cacheDir = context.getCacheDir();
            if (cacheDir != null && getDirSize(cacheDir) > MAX_CACHE_BYTES) {
                deleteDir(cacheDir);
            }
        } catch (Exception ignored) {}
    }

    private static long getDirSize(File dir) {
        long size = 0;
        if (dir != null && dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    size += f.isDirectory() ? getDirSize(f) : f.length();
                }
            }
        }
        return size;
    }

    private static boolean deleteDir(File dir) {
        if (dir != null && dir.isDirectory()) {
            String[] children = dir.list();
            if (children != null) {
                for (String child : children) {
                    deleteDir(new File(dir, child));
                }
            }
        }
        return dir != null && dir.delete();
    }
}
