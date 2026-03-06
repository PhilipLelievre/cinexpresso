package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

// TmdbPersonDetailsDto : DTO représentant la réponse JSON de l'endpoint : GET /person/{id}
//												-> https://api.themoviedb.org/3/person/{id}?api_key=...&language=en-US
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
//  - Représente la réponse détaillée d’une personne (acteur, réalisateur, etc.).
//  - Certains champs sont optionnels (birthday, deathday, homepage, biography, etc.).
//  - Le champ "gender" correspond au code TMDB (0 = non spécifié, 1 = female, 2 = male, 3 = non-binary).
//  - "knownForDepartment" indique le département principal (Acting, Directing, Writing, etc.).
//  - "alsoKnownAs" contient les noms alternatifs / alias.
//  - Utilisé pour enrichir les données People (biographie, metadata avancée).
//
// Utilisation typique :
//  	TmdbPersonDetailsDto dto = tmdbClient.fetchPersonById(personId, "en-US");
//  	peopleRepository.updatePersonDetails(dto);

public class TmdbPersonDetailsDto {

    private int id;
    private String name;

    @JsonProperty("original_name")
    private String originalName;

    private Integer gender;

    @JsonProperty("known_for_department")
    private String knownForDepartment;

    private String birthday;
    private String deathday;
    private String biography;

    @JsonProperty("place_of_birth")
    private String placeOfBirth;

    @JsonProperty("profile_path")
    private String profilePath;

    @JsonProperty("also_known_as")
    private List<String> alsoKnownAs;

    private String homepage;
    private Double popularity;

    @JsonProperty("imdb_id")
    private String imdbId;

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getOriginalName() {
        return originalName;
    }

    public Integer getGender() {
        return gender;
    }

    public String getKnownForDepartment() {
        return knownForDepartment;
    }

    public String getBirthday() {
        return birthday;
    }

    public String getDeathday() {
        return deathday;
    }

    public String getBiography() {
        return biography;
    }

    public String getPlaceOfBirth() {
        return placeOfBirth;
    }

    public String getProfilePath() {
        return profilePath;
    }

    public List<String> getAlsoKnownAs() {
        return alsoKnownAs;
    }

    public String getHomepage() {
        return homepage;
    }

    public Double getPopularity() {
        return popularity;
    }

    public String getImdbId() {
        return imdbId;
    }
}
