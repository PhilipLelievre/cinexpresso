package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbCastMember : DTO représentant un membre du CAST renvoyé par l’endpoint : GET /movie/{id}/credits
//
// Data Transfer Object (DTO) : représentation brute des données JSON d’une API externe.
// Responsabilités :
//  - Servir d’objet intermédiaire entre la couche API (TmdbClient) et la couche métier.
//  - Ne contient AUCUNE logique métier.
//
// Portée / intention : Objet purement structurel utilisé pour la désérialisation JSON (sans transformation de données).
//
// Notes :
//  - Représente un membre du cast (acteur / actrice) associé à un film.
//  - Fait partie de la liste "cast" dans la réponse TMDB.
//  - Les annotations @JsonProperty permettent de mapper les champs JSON snake_case vers des propriétés Java camelCase.
//  - Le champ "order" indique la position au générique (importance relative).
//  - Utilisé pour upsert la table People et créer la relation Movie <-> Cast.
//  - Conçu comme record (immutable, structure purement descriptive).
//  - Ne contient aucune logique métier ni logique de persistance.
//
//	Utilisation typique :
//  	for (TmdbCastMember c : credits.cast()) {
//      	long personId = peopleRepo.upsertCast(conn, c);
//      	castRepo.insertIfNotExists(conn, movieId, personId, c.character(), c.order());
//  	}

public record TmdbCastMember(
        int id,
        String name,
        @JsonProperty("original_name") String originalName,
        Integer gender,
        String character,
        Integer order,
        @JsonProperty("profile_path") String profilePath,
        @JsonProperty("known_for_department") String knownForDepartment,
        Double popularity

) {}
