package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbProductionCountryDto : DTO représentant la réponse JSON du champ production_countries (liste) faisant partie de la  
//							  réponse de l'endpoint : GET /movie/{id}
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
//  - Représente un pays de production associé à un film.
//  - Le champ "iso31661" correspond au code ISO 3166-1 (clé de référence stable).
//  - "englishName" correspond au nom anglais standardisé du pays.
//  - Utilisé uniquement pour créer la relation Movie <-> Country.
//  - N’implique pas nécessairement un upsert (les pays sont préchargés via /configuration/countries).
//  - Peut être null ou liste vide si aucun pays n’est spécifié.
//
// Utilisation typique :
//  	for (TmdbProductionCountryDto c : dto.getProductionCountries()) {
//      	movieCountryRTRepo.insertIfNotExists(movieId, c.getIso31661(), false);
//  	}

public class TmdbProductionCountryDto {

    @JsonProperty("iso_3166_1")
    private String iso31661;

    @JsonProperty("english_name")
    private String englishName;

    public String getIso31661() { return iso31661; }
    public String getEnglishName() { return englishName; }
}
