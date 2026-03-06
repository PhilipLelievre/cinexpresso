package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbSpokenLanguageDto : DTO représentant la réponse JSON du champ spoken_languages (liste) faisant partie de la réponse 
//						   de l'endpoint : GET /movie/{id}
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
//  - Représente une langue parlée dans un film.
//  - Le champ "iso6391" correspond au code ISO 639-1 (clé de référence stable).
//  - "englishName" correspond au nom anglais standardisé de la langue.
//  - Utilisé pour créer la relation Movie ↔ AudioLanguage.
//  - Ne nécessite généralement pas d’upsert (les langues sont préchargées via /configuration/languages).
//  - Peut être null ou liste vide si aucune langue parlée n’est spécifiée.
//
// Utilisation typique :
//  	for (TmdbSpokenLanguageDto sl : dto.getSpokenLanguages()) {
//      	movieAudioLangRepo.insertIfNotExists(movieId, sl.getIso6391(), primary);
//  	}

public class TmdbSpokenLanguageDto {

    @JsonProperty("iso_639_1")
    private String iso6391;

    @JsonProperty("english_name")
    private String englishName;

    public String getIso6391() { return iso6391; }
    public String getEnglishName() { return englishName; }
}
