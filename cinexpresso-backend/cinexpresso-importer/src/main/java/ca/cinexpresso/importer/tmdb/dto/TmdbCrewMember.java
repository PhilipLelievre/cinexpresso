package ca.cinexpresso.importer.tmdb.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// TmdbCrewMember : DTO représentant un membre du CREW renvoyé par l’endpoint : GET /movie/{id}/credits
//
// Data Transfer Object (DTO) : représentation brute des données JSON d’une API externe.
// Responsabilités :
//  - Servir d’objet intermédiaire entre la couche API (TmdbClient) et la couche métier.
//  - Ne contient AUCUNE logique métier.
//
// Portée / intention : Objet purement structurel utilisé pour la désérialisation JSON (sans transformation de données).
//
// Notes :
//  - Représente un membre de l’équipe technique (crew) associé à un film.
//  - Fait partie de la liste "crew" dans la réponse TMDB.
//  - Les annotations @JsonProperty permettent de mapper les champs JSON snake_case vers des propriétés Java camelCase.
//  - Le champ "job" correspond au rôle précis (ex: Director, Writer).
//  - Le champ "department" correspond au département (ex: Directing, Writing).
//  - Utilisé pour upsert la table People, résoudre le Job, puis créer la relation Movie <-> Crew.
//  - Conçu comme record (immutable, structure purement descriptive).
//  - Ne contient aucune logique métier ni logique de persistance.
//
// Utilisation typique :
//  	for (TmdbCrewMember cr : credits.crew()) {
//      	long personId = peopleRepo.upsertCrew(conn, cr);
//      	long jobId = jobRepo.getOrCreateJob(conn, cr.job(), cr.department());
//      	crewRepo.insertIfNotExists(conn, movieId, personId, jobId);
//  	}

public record TmdbCrewMember(
        int id,
        String name,
        @JsonProperty("original_name") String originalName,
        Integer gender,
        String job,
        String department,
        @JsonProperty("profile_path") String profilePath,
        @JsonProperty("known_for_department") String knownForDepartment,
        Double popularity
) {}
