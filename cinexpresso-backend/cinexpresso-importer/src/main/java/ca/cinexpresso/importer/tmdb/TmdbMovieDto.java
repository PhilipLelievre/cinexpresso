package ca.cinexpresso.importer.tmdb;
import ca.cinexpresso.importer.tmdb.dto.*;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// TmdbMovieDto : DTO représentant la réponse JSON de l'endpoint : GET /movie/{id}
//
// Data Transfer Object (DTO) : représentation brute des données JSON d’une API externe.
// Responsabilités :
//  - Servir d’objet intermédiaire entre la couche API (TmdbClient) et la couche métier.
//  - Ne contient AUCUNE logique métier.
//
// Portée / intention : Objet purement structurel utilisé pour la désérialisation JSON (sans transformation de données).
//
// Notes :
//  - Les annotations @JsonProperty permettent de mapper les champs JSON snake_case vers des propriétés Java camelCase.
//  - Certains champs sont optionnels (peuvent être null).
//  - Les types wrapper (Integer, Long, Double) sont utilisés au lieu de types primitifs pour permettre la gestion 
//    des null.
//  - Le champ "videos" provient de l’option append_to_response=videos.
//
// Utilisation typique :
// 	    TmdbMovieDto dto = tmdbClient.fetchMovieById(id, "en-US");
//		Movie entity = TmdbMovieMapper.toMovieEntity(dto);

public class TmdbMovieDto {

    private int id;
    private String title;

    @JsonProperty("original_title")
    private String originalTitle;

    private String overview;
    private String tagline;

    @JsonProperty("release_date")
    private String releaseDate;   // "YYYY-MM-DD"

    private Integer runtime;
    private Long budget;
    private Long revenue;

    @JsonProperty("poster_path")
    private String posterPath;

    @JsonProperty("backdrop_path")
    private String backdropPath;

    @JsonProperty("original_language")
    private String originalLanguage;

    @JsonProperty("homepage")
    private String homepage;

    @JsonProperty("vote_average")
    private Double voteAverage;

    @JsonProperty("vote_count")
    private Integer voteCount;

    private Double popularity;

    @JsonProperty("belongs_to_collection")
    private TmdbCollectionDto belongsToCollection;

    @JsonProperty("imdb_id")
    private String imdbId;

    private List<TmdbGenreDto> genres;

    @JsonProperty("production_companies")
    private List<TmdbProductionCompanyDto> productionCompanies;

    @JsonProperty("production_countries")
    private List<TmdbProductionCountryDto> productionCountries;

    @JsonProperty("spoken_languages")
    private List<TmdbSpokenLanguageDto> spokenLanguages;

    private TmdbVideoWrapperDto videos;

    // ------------------------------------------------------------------
    // Getters
    // ------------------------------------------------------------------

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getOriginalTitle() { return originalTitle; }
    public String getOverview() { return overview; }
    public String getTagline() { return tagline; }
    public String getReleaseDate() { return releaseDate; }
    public Integer getRuntime() { return runtime; }
    public Long getBudget() { return budget; }
    public Long getRevenue() { return revenue; }
    public String getPosterPath() { return posterPath; }
    public String getBackdropPath() { return backdropPath; }
    public String getOriginalLanguage() { return originalLanguage; }
    public String getHomepage() { return homepage; }
    public Double getVoteAverage() { return voteAverage; }
    public Integer getVoteCount() { return voteCount; }
    public Double getPopularity() { return popularity; }
    public TmdbCollectionDto getBelongsToCollection() { return belongsToCollection; }
    public String getImdbId() { return imdbId; }
    public List<TmdbGenreDto> getGenres() { return genres; }
    public List<TmdbProductionCompanyDto> getProductionCompanies() { return productionCompanies; }
    public List<TmdbProductionCountryDto> getProductionCountries() { return productionCountries; }
    public List<TmdbSpokenLanguageDto> getSpokenLanguages() { return spokenLanguages; }
    public TmdbVideoWrapperDto getVideos() { return videos; }
}

