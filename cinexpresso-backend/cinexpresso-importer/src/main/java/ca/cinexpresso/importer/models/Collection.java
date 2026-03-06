package ca.cinexpresso.importer.models;

public class Collection {
	
    // --- v2 additions ---
    private Integer collectionId;   // INT PK AUTO_INCREMENT
    private Integer tmdbId;         // INT UNIQUE
    private String name;            // VARCHAR(150)
    private String overview;        // TEXT
    private String posterPath;      // VARCHAR(255)
    private String backdropPath;    // VARCHAR(255)

    // --- getters/setters ---
    public Integer getCollectionId() {
        return collectionId;
    }

    public Integer getTmdbId() {
        return tmdbId;
    }

    public void setTmdbId(Integer tmdbId) {
        this.tmdbId = tmdbId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getOverview() {
        return overview;
    }

    public void setOverview(String overview) {
        this.overview = overview;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public void setPosterPath(String posterPath) {
        this.posterPath = posterPath;
    }

    public String getBackdropPath() {
        return backdropPath;
    }

    public void setBackdropPath(String backdropPath) {
        this.backdropPath = backdropPath;
    }
}

