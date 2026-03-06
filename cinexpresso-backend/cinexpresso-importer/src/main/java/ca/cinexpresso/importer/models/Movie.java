package ca.cinexpresso.importer.models;


public class Movie {

    private Integer movieId;          // INT		PK	AUTO_INCREMENT
    private Integer tmdbId;           // INT 			UNIQUE
    private String releaseDate;       // DATE			"YYYY-MM-DD"
    private Integer runtime;          // SMALLINT
    private Long budget;              // BIGINT
    private Long revenue;             // BIGINT
    private String posterPath;        // VARCHAR(255)
    private String backdropPath;      // VARCHAR(255)
    private String trailerYoutubeKey; // VARCHAR(20)
    // --- v2 additions ---
    private String homepage;          // VARCHAR(255)
    private Double voteAverage;       // DECIMAL(4,2)
    private Integer voteCount;        // INT UNSIGNED
    private Double popularity;        // DECIMAL(8,3)
    private Integer collectionId;     // FK -> Collections.collection_id
    private String imdbId;            // CHAR(9)
    

    public Integer getMovieId() {
        return movieId;
    }

    public Integer getTmdbId() {
        return tmdbId;
    }

    public void setTmdbId(Integer tmdbId) {
        this.tmdbId = tmdbId;
    }

    public String getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(String releaseDate) {
        this.releaseDate = releaseDate;
    }

    public Integer getRuntime() {
        return runtime;
    }

    public void setRuntime(Integer runtime) {
        this.runtime = runtime;
    }

    public Long getBudget() {
        return budget;
    }

    public void setBudget(Long budget) {
        this.budget = budget;
    }

    public Long getRevenue() {
        return revenue;
    }

    public void setRevenue(Long revenue) {
        this.revenue = revenue;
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

    public String getTrailerYoutubeKey() {
        return trailerYoutubeKey;
    }

    public void setTrailerYoutubeKey(String trailerYoutubeKey) {
        this.trailerYoutubeKey = trailerYoutubeKey;
    }
    public String getHomepage() {
        return homepage;
    }

    public void setHomepage(String homepage) {
        this.homepage = homepage;
    }

    public Double getVoteAverage() {
        return voteAverage;
    }

    public void setVoteAverage(Double voteAverage) {
        this.voteAverage = voteAverage;
    }

    public Integer getVoteCount() {
        return voteCount;
    }

    public void setVoteCount(Integer voteCount) {
        this.voteCount = voteCount;
    }

    public Double getPopularity() {
        return popularity;
    }

    public void setPopularity(Double popularity) {
        this.popularity = popularity;
    }

    public Integer getCollectionId() {
        return collectionId;
    }

    public void setCollectionId(Integer collectionId) {
        this.collectionId = collectionId;
    }

    public String getImdbId() {
        return imdbId;
    }

    public void setImdbId(String imdbId) {
        this.imdbId = imdbId;
    }
}
