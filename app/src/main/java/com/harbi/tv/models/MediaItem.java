package com.harbi.tv.models;

import java.io.Serializable;

public class MediaItem implements Serializable {
    public int id;
    public String imdbId;
    public String title;
    public String overview;
    public String posterPath;
    public String backdropPath;
    public double rating;
    public String releaseDate;
    public String mediaType;

    public String getYear() {
        if (releaseDate != null && releaseDate.length() >= 4) {
            return releaseDate.substring(0, 4);
        }
        return "2026";
    }

    public String getFullPosterUrl() {
        if (posterPath == null || posterPath.isEmpty() || "null".equalsIgnoreCase(posterPath)) return "";
        if (posterPath.startsWith("http")) return posterPath;
        return "https://image.tmdb.org/t/p/w500" + posterPath;
    }

    public String getFullBackdropUrl() {
        if (backdropPath == null || backdropPath.isEmpty() || "null".equalsIgnoreCase(backdropPath)) return getFullPosterUrl();
        if (backdropPath.startsWith("http")) return backdropPath;
        return "https://image.tmdb.org/t/p/w1280" + backdropPath;
    }
}
