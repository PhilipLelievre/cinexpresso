package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbCountryDto : DTO représentant la réponse JSON de l'endpoint : GET /configuration/countries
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
//  - Représente un pays supporté par TMDB (format ISO 3166-1).
//  - Utilisé principalement pour précharger ou synchroniser la table Countries.
//  - Peut servir de référence pour les relations Movie -> Country.
//
// Utilisation typique :
//		List<TmdbCountryDto> countries = tmdbClient.fetchConfigurationCountries();
//  	for (TmdbCountryDto c : countries) {
//      	countryRepository.upsertFromTmdb(c);
//  	}

public class TmdbCountryDto {

    @JsonProperty("iso_3166_1")
    private String iso31661;

    @JsonProperty("english_name")
    private String englishName;

    public String getIso31661() {
        return iso31661;
    }

    public String getEnglishName() {
        return englishName;
    }
}

