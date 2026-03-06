package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbLanguageDto : DTO représentant la réponse JSON de l'endpoint : GET /configuration/languages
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
//  - Représente une langue supportée par TMDB (format ISO 639-1).
//  - Utilisé principalement pour précharger ou synchroniser la table Languages.
//  - Peut servir de référence pour les relations Movie <-> AudioLanguage.
//  - Le champ englishName correspond au nom anglais standardisé de la langue.
//
// Utilisation typique :
//  	List<TmdbLanguageDto> langs = tmdbClient.fetchConfigurationLanguages();
//  	for (TmdbLanguageDto l : langs) {
//      	languageRepository.upsertFromTmdb(l);
// 	 	}

public class TmdbLanguageDto {

    @JsonProperty("iso_639_1")
    private String iso6391;

    @JsonProperty("english_name")
    private String englishName;

    public String getIso6391() {
        return iso6391;
    }

    public String getEnglishName() {
        return englishName;
    }
}
